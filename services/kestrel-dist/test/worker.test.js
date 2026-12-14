import assert from 'node:assert/strict'
import { afterEach, test } from 'node:test'

import worker, { filePath, rewriteContent, rewriteLatest } from '../src/index.js'

const ORIGIN = 'https://kestrel-dist.example.workers.dev'
const REPO = { owner: 'qitzblue2', repo: 'KestrelLauncher', branch: 'main' }
const ctx = { waitUntil() {} }
const realFetch = globalThis.fetch
let calls

/** Answers fetches from a table of address -> response factory. */
function fakeGitHub(routes) {
	calls = []
	globalThis.fetch = async (input, init = {}) => {
		const address = typeof input === 'string' ? input : input.url
		calls.push({ address, headers: init.headers ?? {}, redirect: init.redirect })
		const make = routes[address]
		return make ? make() : new Response('missing', { status: 404 })
	}
}

afterEach(() => {
	globalThis.fetch = realFetch
})

function get(path, env = {}) {
	return worker.fetch(new Request(ORIGIN + path), env, ctx)
}

const CONTENT = JSON.stringify({
	sponsors: [
		{
			logo: 'https://raw.githubusercontent.com/qitzblue2/kestrelLauncher/main/images/1-logo.webp',
			url: 'https://discord.gg/x',
		},
	],
})

const LATEST = JSON.stringify({
	version: '1.0.29',
	platforms: {
		'windows-x86_64': {
			signature: 'sig',
			url: 'https://github.com/qitzblue2/KestrelLauncher/releases/download/v1.0.29/Kestrel-Launcher-1.0.29-setup.exe',
		},
	},
})

test('picture addresses in content.json point at the Worker, whatever their case', () => {
	const out = JSON.parse(rewriteContent(CONTENT, REPO, ORIGIN))
	assert.equal(out.sponsors[0].logo, `${ORIGIN}/files/images/1-logo.webp`)
	assert.equal(out.sponsors[0].url, 'https://discord.gg/x')
})

test('the installer address in latest.json points at the Worker', () => {
	const out = JSON.parse(rewriteLatest(LATEST, REPO, ORIGIN))
	assert.equal(
		out.platforms['windows-x86_64'].url,
		`${ORIGIN}/download/v1.0.29/Kestrel-Launcher-1.0.29-setup.exe`,
	)
	assert.equal(out.platforms['windows-x86_64'].signature, 'sig')
})

test('only uploaded pictures can be read', () => {
	assert.equal(filePath('images/1-logo.webp'), 'images/1-logo.webp')
	for (const bad of ['images/..', 'images/../README.md', '..%2FREADME.md', 'README.md', 'images/a/b.png', 'images/.x', '%E0%A4%A']) {
		assert.equal(filePath(bad), null, bad)
	}
})

test('without a token it reads the public addresses', async () => {
	fakeGitHub({
		'https://raw.githubusercontent.com/qitzblue2/KestrelLauncher/main/content.json': () =>
			new Response(CONTENT),
		'https://github.com/qitzblue2/KestrelLauncher/releases/latest/download/latest.json': () =>
			new Response(LATEST),
	})
	const content = await get('/content.json')
	assert.equal(content.status, 200)
	assert.match(content.headers.get('Content-Type'), /application\/json/)
	assert.equal(content.headers.get('Cache-Control'), 'public, max-age=60')
	assert.match(await content.text(), /kestrel-dist\.example\.workers\.dev\/files\/images\/1-logo\.webp/)

	const latest = await get('/download/latest')
	assert.equal(latest.status, 302)
	assert.equal(latest.headers.get('Location'), `${ORIGIN}/download/v1.0.29/Kestrel-Launcher-1.0.29-setup.exe`)

	const file = await get('/download/v1.0.29/Kestrel-Launcher-1.0.29-setup.exe')
	assert.equal(file.status, 302)
	assert.equal(
		file.headers.get('Location'),
		'https://github.com/qitzblue2/KestrelLauncher/releases/download/v1.0.29/Kestrel-Launcher-1.0.29-setup.exe',
	)
})

test('with a token it reads through the API and hands out signed links', async () => {
	const release = { tag_name: 'v1.0.29', assets: [
		{ id: 11, name: 'latest.json' },
		{ id: 12, name: 'Kestrel-Launcher-1.0.29-setup.exe' },
	] }
	const signed = (id) => () => new Response(null, { status: 302, headers: { Location: `https://objects.example/${id}?sig=1` } })
	fakeGitHub({
		'https://api.github.com/repos/qitzblue2/KestrelLauncher/contents/content.json?ref=main': () => new Response(CONTENT),
		'https://api.github.com/repos/qitzblue2/KestrelLauncher/contents/images/1-logo.webp?ref=main': () => new Response('webp-bytes'),
		'https://api.github.com/repos/qitzblue2/KestrelLauncher/releases/latest': () => Response.json(release),
		'https://api.github.com/repos/qitzblue2/KestrelLauncher/releases/tags/v1.0.29': () => Response.json(release),
		'https://api.github.com/repos/qitzblue2/KestrelLauncher/releases/assets/11': signed(11),
		'https://api.github.com/repos/qitzblue2/KestrelLauncher/releases/assets/12': signed(12),
		'https://objects.example/11?sig=1': () => new Response(LATEST),
	})
	const env = { GITHUB_TOKEN: 'test-token' }

	const content = await get('/content.json', env)
	assert.equal(content.status, 200)
	assert.match(await content.text(), /\/files\/images\/1-logo\.webp/)
	assert.equal(calls[0].headers.Authorization, 'Bearer test-token')

	const picture = await get('/files/images/1-logo.webp', env)
	assert.equal(picture.headers.get('Content-Type'), 'image/webp')
	assert.equal(await picture.text(), 'webp-bytes')

	const latest = await get('/latest.json', env)
	assert.equal(JSON.parse(await latest.text()).platforms['windows-x86_64'].url,
		`${ORIGIN}/download/v1.0.29/Kestrel-Launcher-1.0.29-setup.exe`)
	// The signed link is fetched without the token.
	assert.equal(calls.at(-1).address, 'https://objects.example/11?sig=1')
	assert.equal(calls.at(-1).headers.Authorization, undefined)

	const installer = await get('/download/v1.0.29/Kestrel-Launcher-1.0.29-setup.exe', env)
	assert.equal(installer.status, 302)
	assert.equal(installer.headers.get('Location'), 'https://objects.example/12?sig=1')
})

test('unknown paths, missing files and other methods are refused', async () => {
	fakeGitHub({})
	assert.equal((await get('/README.md')).status, 404)
	assert.equal((await get('/files/README.md')).status, 404)
	assert.equal((await get('/download/v1/../../x')).status, 404)
	assert.equal((await get('/content.json')).status, 404)
	const post = await worker.fetch(new Request(`${ORIGIN}/content.json`, { method: 'POST' }), {}, ctx)
	assert.equal(post.status, 405)
})

test('a GitHub outage is a 502, not a crash', async () => {
	fakeGitHub({
		'https://raw.githubusercontent.com/qitzblue2/KestrelLauncher/main/content.json': () =>
			new Response('down', { status: 503 }),
	})
	assert.equal((await get('/content.json')).status, 502)
})
