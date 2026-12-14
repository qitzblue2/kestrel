import { describe, expect, it } from 'vitest'

import { isSafeRelativePath, parseManifest } from './manifest'

describe('parseManifest', () => {
	it('accepts a full manifest', () => {
		const result = parseManifest('sunset', {
			name: 'Sunset',
			version: '1.0.0',
			themes: [{ id: 'warm', name: 'Warm', colors: { accent: '#ff8800' } }],
			css: 'style.css',
			pages: [{ id: 'stats', label: 'Stats', entry: 'pages/index.html' }],
			permissions: ['instances:read', 'notify'],
		})
		expect('manifest' in result).toBe(true)
		if (!('manifest' in result)) return
		expect(result.manifest.themes[0]!.id).toBe('plugin-sunset-warm')
		expect(result.manifest.themes[0]!.colors.accent).toBe('#ff8800')
		expect(result.manifest.pages[0]!.entry).toBe('pages/index.html')
	})

	it('needs a name', () => {
		expect(parseManifest('x', {})).toEqual({ error: 'manifest.json needs a "name"' })
	})

	it('refuses files outside the plugin folder', () => {
		expect('error' in parseManifest('x', { name: 'X', css: '../other/style.css' })).toBe(true)
		expect(
			'error' in
				parseManifest('x', { name: 'X', pages: [{ id: 'a', label: 'A', entry: 'C:\\evil.html' }] }),
		).toBe(true)
		expect(
			'error' in
				parseManifest('x', { name: 'X', pages: [{ id: 'a', label: 'A', entry: '/etc/a.html' }] }),
		).toBe(true)
	})

	it('refuses unknown permissions', () => {
		expect(parseManifest('x', { name: 'X', permissions: ['fs:write'] })).toEqual({
			error: 'Unknown permission "fs:write"',
		})
	})
})

describe('isSafeRelativePath', () => {
	it.each([
		['a.html', true],
		['dir/a.html', true],
		['./a.html', false],
		['dir/../a.html', false],
		['a%2e%2e/b', false],
		['', false],
	])('%s → %s', (path, ok) => expect(isSafeRelativePath(path)).toBe(ok))
})
