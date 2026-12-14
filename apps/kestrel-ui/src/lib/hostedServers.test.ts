import { describe, expect, it } from 'vitest'

import { joinAddress, lineTone, memoryLabel, memoryLimit, suggestedMemory } from './hostedServers'

describe('hosted servers', () => {
	it('leaves the default port off addresses', () => {
		expect(joinAddress('192.168.1.20', 25565)).toBe('192.168.1.20')
		expect(joinAddress('192.168.1.20', 25566)).toBe('192.168.1.20:25566')
	})

	it('suggests sensible memory', () => {
		expect(suggestedMemory(8192)).toBe(2048)
		expect(suggestedMemory(32768)).toBe(4096)
		expect(memoryLimit(8192)).toBe(6144)
		expect(memoryLimit(2048)).toBe(1024)
		expect(memoryLabel(2048)).toBe('2 GB')
		expect(memoryLabel(1536)).toBe('1.5 GB')
	})

	it('colours console lines', () => {
		expect(lineTone('[Kestrel] Starting')).toBe('kestrel')
		expect(lineTone('> say hi')).toBe('command')
		expect(lineTone("[12:00:00] [Server thread/WARN]: Can't keep up!")).toBe('warn')
		expect(lineTone('[12:00:00] [Server thread/ERROR]: Oh no')).toBe('error')
		expect(lineTone('[12:00:00] [Server thread/INFO]: Steve joined the game')).toBeNull()
	})
})
