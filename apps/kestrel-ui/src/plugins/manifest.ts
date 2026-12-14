import { sanitizeTheme, type Theme } from '@/prefs/model'

/** What a plugin may ask the launcher to do. The user grants each one when enabling a plugin. */
export const PERMISSIONS = {
	'instances:read': 'See your instances and which games are running',
	'instances:launch': 'Start and stop games',
	notify: 'Show notifications',
	navigate: 'Open pages in the launcher',
} as const
export type Permission = keyof typeof PERMISSIONS

export interface PluginPage {
	id: string
	label: string
	/** An HTML file inside the plugin folder. */
	entry: string
}

export interface PluginManifest {
	name: string
	version: string
	author: string | null
	description: string | null
	/** Themes the plugin adds to the theme picker. They are data only and need no permission. */
	themes: Theme[]
	/** A CSS file inside the plugin folder, applied to the whole launcher while enabled. */
	css: string | null
	/** Pages shown in the sidebar, each running in a sandboxed frame. */
	pages: PluginPage[]
	permissions: Permission[]
}

function isRecord(value: unknown): value is Record<string, unknown> {
	return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function text(value: unknown, max: number): string | null {
	return typeof value === 'string' && value.trim() ? value.trim().slice(0, max) : null
}

/** A path inside the plugin folder: no absolute paths, drive letters, `..` or backslashes. */
export function isSafeRelativePath(path: string): boolean {
	if (!path || path.length > 200) return false
	if (/^[/\\]|[\\:]|%/.test(path)) return false
	return path.split('/').every((part) => part !== '' && part !== '.' && part !== '..')
}

const ID = /^[a-z0-9_-]{1,40}$/

/** Checks a plugin's `manifest.json`. Returns the manifest or a message saying what is wrong. */
export function parseManifest(
	pluginId: string,
	value: unknown,
): { manifest: PluginManifest } | { error: string } {
	if (!isRecord(value)) return { error: 'manifest.json must hold a JSON object' }
	const name = text(value.name, 60)
	if (!name) return { error: 'manifest.json needs a "name"' }

	const themes: Theme[] = []
	if (Array.isArray(value.themes)) {
		for (const raw of value.themes.slice(0, 20)) {
			if (!isRecord(raw) || !ID.test(String(raw.id ?? ''))) {
				return { error: 'Each theme needs an "id" of lowercase letters, digits, - or _' }
			}
			const theme = sanitizeTheme(raw)
			themes.push({ ...theme, id: `plugin-${pluginId}-${String(raw.id)}` })
		}
	}

	let css: string | null = null
	if (value.css !== undefined && value.css !== null) {
		if (
			typeof value.css !== 'string' ||
			!isSafeRelativePath(value.css) ||
			!value.css.endsWith('.css')
		) {
			return { error: '"css" must be the path of a .css file inside the plugin folder' }
		}
		css = value.css
	}

	const pages: PluginPage[] = []
	if (Array.isArray(value.pages)) {
		for (const raw of value.pages.slice(0, 10)) {
			if (!isRecord(raw)) return { error: 'Each page must be an object' }
			const id = String(raw.id ?? '')
			const label = text(raw.label, 40)
			const entry = typeof raw.entry === 'string' ? raw.entry : ''
			if (!ID.test(id))
				return { error: 'Each page needs an "id" of lowercase letters, digits, - or _' }
			if (!label) return { error: `Page "${id}" needs a "label"` }
			if (!isSafeRelativePath(entry) || !/\.html?$/.test(entry)) {
				return { error: `Page "${id}" needs an "entry" .html file inside the plugin folder` }
			}
			if (pages.some((page) => page.id === id)) return { error: `Two pages use the id "${id}"` }
			pages.push({ id, label, entry })
		}
	}

	const permissions: Permission[] = []
	if (Array.isArray(value.permissions)) {
		for (const permission of value.permissions) {
			if (typeof permission !== 'string' || !(permission in PERMISSIONS)) {
				return { error: `Unknown permission "${String(permission)}"` }
			}
			if (!permissions.includes(permission as Permission))
				permissions.push(permission as Permission)
		}
	}

	return {
		manifest: {
			name,
			version: text(value.version, 30) ?? '0.0.0',
			author: text(value.author, 60),
			description: text(value.description, 400),
			themes,
			css,
			pages,
			permissions,
		},
	}
}
