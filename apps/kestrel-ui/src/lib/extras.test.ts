import { describe, expect, it, vi } from 'vitest'

vi.mock('@/engine/api', () => ({ instances: {}, launcher: {} }))
vi.mock('@/stores/library', () => ({ findInstance: () => undefined, refreshInstances: () => {} }))
vi.mock('@/stores/toasts', () => ({ showError: () => {}, toast: () => {} }))

const { MOD_SETS, modSet, setInstalled } = await import('./extras')

describe('mod sets', () => {
	it('puts Boost FPS first', () => {
		expect(MOD_SETS[0]?.id).toBe('boost')
	})

	it('uses Modrinth project ids, not slugs', () => {
		for (const set of MOD_SETS) {
			for (const mod of [...set.mods, ...set.helpers]) expect(mod.id).toMatch(/^[A-Za-z0-9]{8}$/)
		}
	})

	it('counts a set as added only when every mod is there', () => {
		const boost = modSet('boost')
		const all = new Set(boost.mods.map((mod) => mod.id))
		expect(setInstalled(boost, all)).toBe(true)
		all.delete(boost.mods[0]!.id)
		expect(setInstalled(boost, all)).toBe(false)
		expect(setInstalled(boost, all, 'some-instance')).toBe(false)
	})
})
