import { describe, expect, it } from 'vitest'

import { motdText, parseMotd } from './motd'

describe('server descriptions', () => {
	it('reads § colour codes', () => {
		const runs = parseMotd('§aGreen §lBold§r plain')
		expect(runs).toEqual([
			{ text: 'Green ', color: '#55ff55', bold: false },
			{ text: 'Bold', color: '#55ff55', bold: true },
			{ text: ' plain', color: null, bold: false },
		])
	})

	it('reads chat components with extra parts and named colours', () => {
		const motd = {
			text: '',
			extra: [
				{ text: 'Hello ', color: 'gold' },
				{ text: 'world', color: '#123ABC', bold: true },
				'\n§cline two',
			],
		}
		expect(motdText(motd)).toBe('Hello world\nline two')
		const runs = parseMotd(motd)
		expect(runs[0]!.color).toBe('#ffaa00')
		expect(runs[1]).toEqual({ text: 'world', color: '#123abc', bold: true })
		expect(runs.find((run) => run.text === 'line two')?.color).toBe('#ff5555')
	})

	it('ignores junk and stops at a sane length', () => {
		expect(motdText(null)).toBe('')
		expect(motdText({ color: 'nope', text: 5 })).toBe('')
		expect(motdText('x'.repeat(5000))).toHaveLength(300)
		const deep: Record<string, unknown> = { text: 'a' }
		let node = deep
		for (let i = 0; i < 100; i++) {
			const child = { text: 'a' }
			node.extra = [child]
			node = child
		}
		expect(motdText(deep).length).toBeLessThanOrEqual(22)
	})
})
