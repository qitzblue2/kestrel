// Kestrel sponsor statistics: counts how often each sponsor is shown, clicked and joined.
// Runs on Cloudflare Workers with a D1 database. See README.md for setup.

const EVENTS = new Set(['view', 'click', 'join'])
const PLACES = new Set(['home', 'sets', 'servers', 'start'])
/** How often one player can add to one sponsor's count per day. */
const LIMITS = { view: 1, click: 5, join: 3 }
const CONTENT_TTL_MS = 10 * 60 * 1000
const MAX_DAYS = 120

let contentCache = { at: 0, ids: null }

function cors(extra = {}) {
	return {
		'Access-Control-Allow-Origin': '*',
		'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
		'Access-Control-Allow-Headers': 'Content-Type, Authorization',
		...extra,
	}
}

function json(body, status = 200) {
	return new Response(JSON.stringify(body), {
		status,
		headers: cors({ 'Content-Type': 'application/json', 'Cache-Control': 'no-store' }),
	})
}

export function today(now = new Date()) {
	return now.toISOString().slice(0, 10)
}

export function daysAgo(n, now = new Date()) {
	return today(new Date(now.getTime() - n * 86400000))
}

/** The sponsor ids published in content.json, so made-up ids are never counted. */
async function sponsorIds(env, fetcher = fetch) {
	if (contentCache.ids && Date.now() - contentCache.at < CONTENT_TTL_MS) return contentCache.ids
	try {
		const response = await fetcher(env.CONTENT_URL, { cf: { cacheTtl: 300 } })
		if (!response.ok) throw new Error(`HTTP ${response.status}`)
		const content = await response.json()
		const ids = new Set(
			(Array.isArray(content.sponsors) ? content.sponsors : [])
				.map((s) => (s && typeof s.id === 'string' ? s.id.toLowerCase() : null))
				.filter(Boolean),
		)
		contentCache = { at: Date.now(), ids }
		return ids
	} catch {
		// Keep counting against the last good list if GitHub is briefly unreachable.
		return contentCache.ids ?? new Set()
	}
}

async function sha256(text) {
	const bytes = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text))
	return [...new Uint8Array(bytes)].map((b) => b.toString(16).padStart(2, '0')).join('')
}

/** Checks a /hit body; returns the cleaned event or null. */
export function parseHit(body) {
	if (!body || typeof body !== 'object') return null
	const sponsor = typeof body.sponsor === 'string' ? body.sponsor.toLowerCase() : ''
	const event = typeof body.event === 'string' ? body.event : ''
	const place = typeof body.place === 'string' ? body.place : ''
	if (!/^[a-z0-9][a-z0-9-]{0,39}$/.test(sponsor)) return null
	if (!EVENTS.has(event) || !PLACES.has(place)) return null
	return { sponsor, event, place }
}

async function hit(request, env, fetcher) {
	let body
	try {
		const text = await request.text()
		if (text.length > 512) return new Response(null, { status: 413, headers: cors() })
		body = JSON.parse(text)
	} catch {
		return new Response(null, { status: 400, headers: cors() })
	}
	const parsed = parseHit(body)
	if (!parsed) return new Response(null, { status: 400, headers: cors() })
	if (!(await sponsorIds(env, fetcher)).has(parsed.sponsor)) {
		return new Response(null, { status: 404, headers: cors() })
	}
	const day = today()
	const address = request.headers.get('CF-Connecting-IP') ?? ''
	const agent = request.headers.get('User-Agent') ?? ''
	const key = await sha256(
		[env.SALT ?? '', day, address, agent, parsed.sponsor, parsed.event, parsed.place].join('|'),
	)
	const seen = await env.DB.prepare(
		'INSERT INTO seen (key, day, n) VALUES (?1, ?2, 1) ON CONFLICT(key) DO UPDATE SET n = n + 1 RETURNING n',
	)
		.bind(key, day)
		.first()
	if ((seen?.n ?? 1) > LIMITS[parsed.event]) return new Response(null, { status: 204, headers: cors() })
	await env.DB.prepare(
		'INSERT INTO counts (day, sponsor, event, place, n) VALUES (?1, ?2, ?3, ?4, 1) ON CONFLICT(day, sponsor, event, place) DO UPDATE SET n = n + 1',
	)
		.bind(day, parsed.sponsor, parsed.event, parsed.place)
		.run()
	return new Response(null, { status: 204, headers: cors() })
}

/** Constant-time comparison, so the token can't be guessed one character at a time. */
function sameToken(a, b) {
	if (typeof a !== 'string' || typeof b !== 'string' || a.length !== b.length || !b) return false
	let diff = 0
	for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i)
	return diff === 0
}

async function stats(request, env) {
	const auth = request.headers.get('Authorization') ?? ''
	if (!sameToken(auth.replace(/^Bearer\s+/i, ''), env.ADMIN_TOKEN ?? '')) {
		return json({ error: 'wrong token' }, 401)
	}
	const url = new URL(request.url)
	const days = Math.min(MAX_DAYS, Math.max(1, Number.parseInt(url.searchParams.get('days') ?? '30', 10) || 30))
	const from = daysAgo(days - 1)
	const { results } = await env.DB.prepare(
		'SELECT day, sponsor, event, place, n FROM counts WHERE day >= ?1 ORDER BY day',
	)
		.bind(from)
		.all()
	return json({ from, to: today(), rows: results ?? [] })
}

export default {
	async fetch(request, env, ctx, fetcher = fetch) {
		const { pathname } = new URL(request.url)
		if (request.method === 'OPTIONS') return new Response(null, { status: 204, headers: cors() })
		if (pathname === '/hit' && request.method === 'POST') return hit(request, env, fetcher)
		if (pathname === '/stats' && request.method === 'GET') return stats(request, env)
		if (pathname === '/' && request.method === 'GET') {
			return json({ service: 'Kestrel sponsor statistics', ok: true })
		}
		return new Response('Not found', { status: 404, headers: cors() })
	},

	/** Daily clean-up: forget the anti-spam keys after two days. */
	async scheduled(event, env) {
		await env.DB.prepare('DELETE FROM seen WHERE day < ?1').bind(daysAgo(2)).run()
	},
}

/** For tests. */
export function resetCache() {
	contentCache = { at: 0, ids: null }
}
