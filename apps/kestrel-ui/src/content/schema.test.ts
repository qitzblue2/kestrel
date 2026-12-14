import { describe, expect, it } from 'vitest'

import { liveContent, sanitizeContent, sponsorLive, sponsorsFor, validAddress } from './schema'

describe('content from the admin app', () => {
	it('turns anything that is not an object into empty content', () => {
		for (const raw of [null, 'x', 3, [], undefined]) {
			const content = sanitizeContent(raw)
			expect(content.sponsors).toEqual([])
			expect(content.modSets).toEqual([])
		}
	})

	it('keeps only https links and pictures', () => {
		const content = sanitizeContent({
			sponsors: [
				{ name: 'A', url: 'javascript:alert(1)', image: 'http://x.test/a.png' },
				{ name: 'B', url: 'https://b.test/', image: 'https://b.test/b.png' },
			],
		})
		expect(content.sponsors[0]?.url).toBe('')
		expect(content.sponsors[0]?.image).toBe('')
		expect(content.sponsors[1]?.url).toBe('https://b.test/')
	})

	it('drops mods that are not Modrinth project ids and sets with no mods', () => {
		const content = sanitizeContent({
			modSets: [
				{ name: 'Good', mods: [{ id: 'AANobbMI', name: 'Sodium' }, { id: '../../x' }] },
				{ name: 'Empty', mods: [{ id: 'nope' }] },
			],
		})
		expect(content.modSets).toHaveLength(1)
		expect(content.modSets[0]?.mods).toEqual([{ id: 'AANobbMI', name: 'Sodium' }])
	})

	it('accepts plain project ids in a set', () => {
		const content = sanitizeContent({ modSets: [{ name: 'Map', mods: ['NcUtCpym', 'bad'] }] })
		expect(content.modSets[0]?.mods).toEqual([{ id: 'NcUtCpym', name: 'NcUtCpym' }])
	})

	it('checks server addresses', () => {
		expect(validAddress('play.example.com')).toBe(true)
		expect(validAddress('127.0.0.1:25565')).toBe(true)
		expect(validAddress('bad address')).toBe(false)
		expect(validAddress('https://example.com')).toBe(false)
	})

	it('removes colour codes and control characters from text', () => {
		const content = sanitizeContent({ tips: ['§cRed\u0007 tip'] })
		expect(content.tips).toEqual(['cRed tip'])
	})

	it('hides switched-off items and places sponsors', () => {
		const content = liveContent(
			sanitizeContent({
				sponsors: [
					{ name: 'Home', placements: ['home'] },
					{ name: 'Off', active: false, placements: ['home'] },
					{ name: 'Everywhere' },
				],
			}),
		)
		expect(sponsorsFor(content, 'home').map((s) => s.name)).toEqual(['Home', 'Everywhere'])
		expect(sponsorsFor(content, 'start').map((s) => s.name)).toEqual(['Everywhere'])
	})

	it('keeps the rich sponsor fields and checks them', () => {
		const content = sanitizeContent({
			sponsors: [
				{
					name: 'Forsaken SMP',
					description: 'Line one\r\nLine two',
					button: 'Join now',
					links: [
						{ label: 'Discord', url: 'https://discord.gg/x' },
						{ label: 'Bad', url: 'http://x' },
					],
					server: 'play.example.com:25565',
					logo: 'javascript:alert(1)',
					style: 'banner',
					background: '#112233',
					startsAt: '2026-01-01',
					endsAt: 'soon',
				},
			],
		})
		const sponsor = content.sponsors[0]
		expect(sponsor?.description).toBe('Line one\nLine two')
		expect(sponsor?.button).toBe('Join now')
		expect(sponsor?.links).toEqual([{ label: 'Discord', url: 'https://discord.gg/x' }])
		expect(sponsor?.server).toBe('play.example.com:25565')
		expect(sponsor?.logo).toBe('')
		expect(sponsor?.style).toBe('banner')
		expect(sponsor?.background).toBe('#112233')
		expect(sponsor?.startsAt).toBe('2026-01-01')
		expect(sponsor?.endsAt).toBe('')
	})

	it('shows sponsors only between their start and end days', () => {
		const sponsor = sanitizeContent({
			sponsors: [{ name: 'S', startsAt: '2026-12-01', endsAt: '2026-12-31' }],
		}).sponsors[0]!
		expect(sponsorLive(sponsor, '2026-11-30')).toBe(false)
		expect(sponsorLive(sponsor, '2026-12-01')).toBe(true)
		expect(sponsorLive(sponsor, '2026-12-31')).toBe(true)
		expect(sponsorLive(sponsor, '2027-01-01')).toBe(false)
	})
})

describe('announcements', () => {
	it('keeps old files on the home page and checks places and days', () => {
		const content = sanitizeContent({
			announcements: [
				{ id: 'old', title: 'Old style' },
				{
					id: 'new',
					title: 'Event',
					places: ['bar', 'start', 'bogus', 'bar'],
					startsAt: '2026-12-01',
					endsAt: '2026-12-31',
					button: 'Join',
					url: 'http://insecure.example',
				},
				{ id: 'later', title: 'Later', startsAt: '2027-01-01' },
			],
		})
		const [old, event] = content.announcements
		expect(old!.places).toEqual(['home'])
		expect(old!.button).toBe('Open')
		expect(event!.places).toEqual(['bar', 'start'])
		expect(event!.url).toBe('')
		expect(event!.button).toBe('Join')
		const live = liveContent(content).announcements.map((a) => a.id)
		expect(live).toContain('old')
		expect(liveContent(content).announcements.every((a) => sponsorLive(a))).toBe(true)
		expect(sponsorLive(content.announcements[2]!, '2026-12-11')).toBe(false)
		expect(sponsorLive(event!, '2026-12-11')).toBe(true)
		expect(sponsorLive(event!, '2027-01-01')).toBe(false)
	})
})
