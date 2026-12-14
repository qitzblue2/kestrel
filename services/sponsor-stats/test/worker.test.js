import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { DatabaseSync } from 'node:sqlite'
import { beforeEach, test } from 'node:test'

import worker, { parseHit, resetCache } from '../src/index.js'

/** A small stand-in for Cloudflare D1 on top of SQLite. */
function fakeD1() {
	const db = new DatabaseSync(':memory:')
	db.exec(readFileSync(new URL('../schema.sql', import.meta.url), 'utf8'))
	return {
		raw: db,
		prepare(sql) {
			let args = []
			const statement = db.prepare(sql.replace(/\?(\d+)/g, '?'))
			return {
				bind(...values) {
					args = values
					return this
				},
				async first() {
					return statement.get(...args) ?? null
				},
				async run() {
					statement.run(...args)
					return { success: true }
				},
				async all() {
					return { results: statement.all(...args) }
				},
			}
		},
	}
}

const CONTENT = { sponsors: [{ id: 'forsaken-smp' }, { id: 'other' }] }
const fetcher = async () => new Response(JSON.stringify(CONTENT))
let env

beforeEach(() => {
	resetCache()
	env = { DB: fakeD1(), ADMIN_TOKEN: 'secret-token-123', SALT: 'salt', CONTENT_URL: 'https://example.com/content.json' }
})

function hit(body, ip = '1.2.3.4') {
	return worker.fetch(
		new Request('https://stats.example.workers.dev/hit', {
			method: 'POST',
			body: JSON.stringify(body),
			headers: { 'CF-Connecting-IP': ip, 'User-Agent': 'KestrelLauncher' },
		}),
		env,
		{},
		fetcher,
	)
}

function stats(token) {
	return worker.fetch(
		new Request('https://stats.example.workers.dev/stats?days=7', {
			headers: token ? { Authorization: `Bearer ${token}` } : {},
		}),
		env,
		{},
		fetcher,
	)
}

test('checks events strictly', () => {
	assert.deepEqual(parseHit({ sponsor: 'Forsaken-SMP', event: 'view', place: 'home' }), {
		sponsor: 'forsaken-smp',
		event: 'view',
		place: 'home',
	})
	assert.equal(parseHit({ sponsor: 'x', event: 'hover', place: 'home' }), null)
	assert.equal(parseHit({ sponsor: 'x', event: 'view', place: 'moon' }), null)
	assert.equal(parseHit({ sponsor: '../etc', event: 'view', place: 'home' }), null)
	assert.equal(parseHit(null), null)
})

test('counts views once a day per player, clicks up to five', async () => {
	for (let i = 0; i < 4; i++) assert.equal((await hit({ sponsor: 'forsaken-smp', event: 'view', place: 'home' })).status, 204)
	await hit({ sponsor: 'forsaken-smp', event: 'view', place: 'home' }, '5.6.7.8')
	for (let i = 0; i < 9; i++) await hit({ sponsor: 'forsaken-smp', event: 'click', place: 'start' })
	const rows = env.DB.raw.prepare('SELECT event, place, n FROM counts ORDER BY event').all()
	assert.deepEqual(rows.map((r) => ({ ...r })), [
		{ event: 'click', place: 'start', n: 5 },
		{ event: 'view', place: 'home', n: 2 },
	])
})

test('ignores sponsors that are not published and junk bodies', async () => {
	assert.equal((await hit({ sponsor: 'made-up', event: 'view', place: 'home' })).status, 404)
	assert.equal((await hit({ nope: true })).status, 400)
	assert.equal(env.DB.raw.prepare('SELECT COUNT(*) AS c FROM counts').get().c, 0)
})

test('never stores addresses', async () => {
	await hit({ sponsor: 'other', event: 'join', place: 'servers' }, '203.0.113.9')
	const dump = JSON.stringify(env.DB.raw.prepare('SELECT * FROM seen').all())
	assert.ok(!dump.includes('203.0.113.9'))
	assert.ok(!dump.includes('KestrelLauncher'))
})

test('statistics need the admin token', async () => {
	await hit({ sponsor: 'other', event: 'view', place: 'sets' })
	assert.equal((await stats()).status, 401)
	assert.equal((await stats('wrong-token-1234')).status, 401)
	const response = await stats('secret-token-123')
	assert.equal(response.status, 200)
	const body = await response.json()
	assert.equal(body.rows.length, 1)
	assert.equal(body.rows[0].sponsor, 'other')
})

test('the daily clean-up forgets old keys', async () => {
	env.DB.raw.prepare("INSERT INTO seen (key, day, n) VALUES ('old', '2020-01-01', 1)").run()
	await hit({ sponsor: 'other', event: 'view', place: 'home' })
	await worker.scheduled({}, env)
	const days = env.DB.raw.prepare('SELECT day FROM seen').all().map((r) => r.day)
	assert.ok(!days.includes('2020-01-01'))
	assert.equal(days.length, 1)
})
