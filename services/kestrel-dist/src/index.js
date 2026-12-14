// Serves what players' launchers download from the KestrelLauncher repository (content.json, its
// pictures, latest.json and the installers), so that repository can be private.
//
// With the GITHUB_TOKEN secret set it reads through the GitHub API, which also works for a private
// repository. Without it, it reads the public GitHub addresses, which only works while the
// repository is public.

const API = 'https://api.github.com'
const CONTENT_TTL = 60
const FILE_TTL = 60 * 60
const STALE_TTL = 7 * 24 * 60 * 60

const TYPES = {
	webp: 'image/webp',
	png: 'image/png',
	jpg: 'image/jpeg',
	jpeg: 'image/jpeg',
	gif: 'image/gif',
	svg: 'image/svg+xml',
}

class HttpError extends Error {
	constructor(status) {
		super(`GitHub answered ${status}`)
		this.status = status
	}
}

export default {
	async fetch(request, env, ctx) {
		if (request.method !== 'GET' && request.method !== 'HEAD') {
			return text('Method not allowed\n', 405, { Allow: 'GET, HEAD' })
		}
		const url = new URL(request.url)
		const path = url.pathname
		const repo = repoOf(env)
		const origin = url.origin
		try {
			if (path === '/') return text('Kestrel Launcher downloads.\n', 200)
			if (path === '/content.json') {
				return await cached(url, ctx, CONTENT_TTL, () => contentJson(repo, env, origin))
			}
			if (path === '/latest.json') {
				return await cached(url, ctx, CONTENT_TTL, async () =>
					json(await latestJson(repo, env, origin)),
				)
			}
			if (path.startsWith('/files/')) {
				const file = filePath(path.slice('/files/'.length))
				if (!file) return notFound()
				return await cached(url, ctx, FILE_TTL, () => repoFile(repo, env, file))
			}
			if (path === '/download/latest') {
				const latest = JSON.parse(await latestJson(repo, env, origin))
				const installer = latest?.platforms?.['windows-x86_64']?.url
				if (typeof installer !== 'string') return notFound()
				return redirect(installer)
			}
			const match = path.match(/^\/download\/([^/]+)\/([^/]+)$/)
			if (match) {
				const tag = safeName(match[1])
				const name = safeName(match[2])
				if (!tag || !name) return notFound()
				return await download(repo, env, tag, name)
			}
			return notFound()
		} catch (error) {
			if (error instanceof HttpError && error.status === 404) return notFound()
			return text('GitHub could not be reached. Try again in a minute.\n', 502)
		}
	},
}

function repoOf(env) {
	return {
		owner: env.OWNER || 'qitzblue2',
		repo: env.REPO || 'KestrelLauncher',
		branch: env.BRANCH || 'main',
	}
}

/** Only pictures the admin app uploads can be read, nothing else in the repository. */
export function filePath(raw) {
	let path
	try {
		path = decodeURIComponent(raw)
	} catch {
		return null
	}
	return /^images\/[A-Za-z0-9_-][A-Za-z0-9._-]*$/.test(path) ? path : null
}

function safeName(raw) {
	let name
	try {
		name = decodeURIComponent(raw)
	} catch {
		return null
	}
	return /^[A-Za-z0-9_-][A-Za-z0-9._-]*$/.test(name) ? name : null
}

function escape(text) {
	return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

/** Points the repository's raw picture addresses in content.json at this Worker. */
export function rewriteContent(textValue, repo, origin) {
	const raw = new RegExp(
		`https://raw\\.githubusercontent\\.com/${escape(repo.owner)}/${escape(repo.repo)}/${escape(repo.branch)}/`,
		'gi',
	)
	return textValue.replace(raw, `${origin}/files/`)
}

/** Points the installer address in latest.json at this Worker. */
export function rewriteLatest(textValue, repo, origin) {
	const releases = new RegExp(
		`https://github\\.com/${escape(repo.owner)}/${escape(repo.repo)}/releases/download/`,
		'gi',
	)
	return textValue.replace(releases, `${origin}/download/`)
}

async function api(env, path, accept = 'application/vnd.github+json', redirectMode = 'follow') {
	const response = await fetch(`${API}${path}`, {
		headers: {
			Accept: accept,
			Authorization: `Bearer ${env.GITHUB_TOKEN}`,
			'User-Agent': 'kestrel-dist',
			'X-GitHub-Api-Version': '2022-11-28',
		},
		redirect: redirectMode,
	})
	if (response.status >= 300 && response.status < 400 && redirectMode === 'manual') return response
	if (!response.ok) throw new HttpError(response.status)
	return response
}

async function plain(address) {
	const response = await fetch(address, { headers: { 'User-Agent': 'kestrel-dist' } })
	if (!response.ok) throw new HttpError(response.status)
	return response
}

function repoPath(repo) {
	return `/repos/${encodeURIComponent(repo.owner)}/${encodeURIComponent(repo.repo)}`
}

async function readFile(repo, env, path) {
	if (env.GITHUB_TOKEN) {
		const response = await api(
			env,
			`${repoPath(repo)}/contents/${path}?ref=${encodeURIComponent(repo.branch)}`,
			'application/vnd.github.raw+json',
		)
		return response.arrayBuffer()
	}
	const response = await plain(
		`https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/${repo.branch}/${path}`,
	)
	return response.arrayBuffer()
}

async function contentJson(repo, env, origin) {
	const body = new TextDecoder().decode(await readFile(repo, env, 'content.json'))
	return json(rewriteContent(body, repo, origin))
}

async function repoFile(repo, env, path) {
	const body = await readFile(repo, env, path)
	const type = TYPES[path.split('.').pop().toLowerCase()] ?? 'application/octet-stream'
	return new Response(body, { headers: { 'Content-Type': type } })
}

/** The address GitHub hands out for one release file: a short-lived signed link when private. */
async function assetLocation(repo, env, release, name) {
	const asset = release.assets?.find((item) => item.name === name)
	if (!asset) throw new HttpError(404)
	const response = await api(
		env,
		`${repoPath(repo)}/releases/assets/${asset.id}`,
		'application/octet-stream',
		'manual',
	)
	const location = response.headers.get('Location')
	if (!location) throw new HttpError(502)
	return location
}

async function latestJson(repo, env, origin) {
	let body
	if (env.GITHUB_TOKEN) {
		const release = await (await api(env, `${repoPath(repo)}/releases/latest`)).json()
		body = await (await plain(await assetLocation(repo, env, release, 'latest.json'))).text()
	} else {
		body = await (
			await plain(`https://github.com/${repo.owner}/${repo.repo}/releases/latest/download/latest.json`)
		).text()
	}
	return rewriteLatest(body, repo, origin)
}

async function download(repo, env, tag, name) {
	if (!env.GITHUB_TOKEN) {
		return redirect(`https://github.com/${repo.owner}/${repo.repo}/releases/download/${tag}/${name}`)
	}
	const release = await (
		await api(env, `${repoPath(repo)}/releases/tags/${encodeURIComponent(tag)}`)
	).json()
	return redirect(await assetLocation(repo, env, release, name))
}

/**
 * Keeps answers for `ttl` seconds, and a week-old copy to fall back on when GitHub is down,
 * so launchers keep their content through an outage.
 */
async function cached(url, ctx, ttl, make) {
	const cache = typeof caches === 'undefined' ? null : caches.default
	const key = new Request(url.origin + url.pathname)
	const staleKey = new Request(`${url.origin}${url.pathname}?stale`)
	if (cache) {
		const hit = await cache.match(key)
		if (hit) return hit
	}
	let response
	try {
		response = await make()
	} catch (error) {
		const stale = cache && (await cache.match(staleKey))
		if (stale) return stale
		throw error
	}
	response = new Response(response.body, response)
	response.headers.set('Cache-Control', `public, max-age=${ttl}`)
	if (cache) {
		const stale = new Response(response.clone().body, response)
		stale.headers.set('Cache-Control', `public, max-age=${STALE_TTL}`)
		ctx.waitUntil(Promise.all([cache.put(key, response.clone()), cache.put(staleKey, stale)]))
	}
	return response
}

function json(body) {
	return new Response(body, { headers: { 'Content-Type': 'application/json; charset=utf-8' } })
}

function text(body, status, headers = {}) {
	return new Response(body, {
		status,
		headers: { 'Content-Type': 'text/plain; charset=utf-8', ...headers },
	})
}

function redirect(location) {
	return new Response(null, { status: 302, headers: { Location: location, 'Cache-Control': 'no-store' } })
}

function notFound() {
	return text('Not found\n', 404)
}
