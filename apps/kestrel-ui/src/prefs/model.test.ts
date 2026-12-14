import { describe, expect, it } from 'vitest'

import {
	BUILT_IN_THEMES,
	defaultPrefs,
	NAV_ITEMS,
	isSafeImageSource,
	sanitizePrefs,
	sanitizeTheme,
} from './model'

describe('sanitizePrefs', () => {
	it('turns sidebar labels on once for preferences saved before they were the default', () => {
		const old = sanitizePrefs({ version: 1, layout: { sidebarLabels: false } })
		expect(old.version).toBe(2)
		expect(old.layout.sidebarLabels).toBe(true)
		expect(
			sanitizePrefs({ version: 2, layout: { sidebarLabels: false } }).layout.sidebarLabels,
		).toBe(false)
	})

	it('keeps quiet while playing on unless it was turned off', () => {
		expect(sanitizePrefs({ version: 2, layout: {} }).layout.quietWhilePlaying).toBe(true)
		expect(
			sanitizePrefs({ version: 2, layout: { quietWhilePlaying: false } }).layout.quietWhilePlaying,
		).toBe(false)
	})

	it('falls back to defaults for junk', () => {
		expect(sanitizePrefs(null)).toEqual(defaultPrefs())
		expect(sanitizePrefs('nope')).toEqual(defaultPrefs())
	})

	it('keeps valid choices and repairs the rest', () => {
		const prefs = sanitizePrefs({
			themeId: 'grove',
			layout: {
				sidebar: 'top',
				recentInSidebar: 99,
				nav: [{ id: 'stats', visible: false }, { id: 'bogus' }],
				startPage: 'https://evil',
			},
			customCss: 'body{}',
		})
		expect(prefs.themeId).toBe('grove')
		expect(prefs.layout.sidebar).toBe('top')
		expect(prefs.layout.recentInSidebar).toBe(8)
		expect(prefs.layout.nav[0]).toEqual({ id: 'stats', visible: false })
		expect(prefs.layout.nav).toHaveLength(NAV_ITEMS.length)
		expect(prefs.layout.startPage).toBe('/')
		expect(prefs.customCss).toBe('body{}')
	})

	it('drops an unknown theme id but keeps a plugin theme id', () => {
		expect(sanitizePrefs({ themeId: 'missing' }).themeId).toBe('kestrel')
		expect(sanitizePrefs({ themeId: 'plugin-sunset-warm' }).themeId).toBe('plugin-sunset-warm')
	})

	it('will not let a custom theme replace a built-in one', () => {
		const prefs = sanitizePrefs({
			customThemes: [
				{ id: 'kestrel', name: 'Fake' },
				{ id: 'mine', name: 'Mine' },
			],
		})
		expect(prefs.customThemes.map((t) => t.id)).toEqual(['mine'])
	})
})

describe('sanitizeTheme', () => {
	it('rejects colours that could break out of a CSS value', () => {
		const theme = sanitizeTheme({
			colors: { accent: 'red; } body { display: none', text: '#123456' },
		})
		expect(theme.colors.accent).toBe(BUILT_IN_THEMES[0]!.colors.accent)
		expect(theme.colors.text).toBe('#123456')
	})

	it('only accepts web or launcher images as a background', () => {
		expect(
			sanitizeTheme({ background: { image: 'file:///C:/secret.png' } }).background.image,
		).toBeNull()
		expect(
			sanitizeTheme({ background: { image: 'https://example.com/a.png' } }).background.image,
		).toBe('https://example.com/a.png')
		expect(isSafeImageSource('http://asset.localhost/C%3A%2Fx.png')).toBe(true)
		expect(isSafeImageSource('javascript:alert(1)')).toBe(false)
	})

	it('clamps numbers', () => {
		const theme = sanitizeTheme({ radius: 500, fontSize: -3, glass: 5 })
		expect(theme.radius).toBe(28)
		expect(theme.fontSize).toBe(11)
		expect(theme.glass).toBe(0.9)
	})
})
