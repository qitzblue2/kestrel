/** Colours a theme sets. Every value is a CSS colour. */
export interface ThemeColors {
	background: string
	surface: string
	raised: string
	overlay: string
	border: string
	text: string
	muted: string
	faint: string
	accent: string
	onAccent: string
	danger: string
	warning: string
	success: string
	info: string
}

export type ThemeMode = 'dark' | 'light'
export type Density = 'compact' | 'cozy' | 'roomy'

export interface Theme {
	id: string
	name: string
	mode: ThemeMode
	colors: ThemeColors
	/** Corner rounding in pixels for cards; controls and chips scale from it. */
	radius: number
	font: string
	/** Base text size in pixels. */
	fontSize: number
	density: Density
	background: {
		/** An image URL, or a file the launcher copied into its backgrounds folder. */
		image: string | null
		blur: number
		/** How much the page darkens or lightens over the image, from 0 to 1. */
		dim: number
	}
	/** How see-through cards are over a background image, from 0 (solid) to 0.9. */
	glass: number
}

export type SidebarPosition = 'left' | 'right' | 'top'
export type CardSize = 'small' | 'medium' | 'large'

export const HOME_WIDGETS = [
	'continue',
	'running',
	'downloads',
	'playtime',
	'quick',
	'discover',
] as const
export type HomeWidgetId = (typeof HOME_WIDGETS)[number]

export const NAV_ITEMS = [
	'home',
	'library',
	'browse',
	'servers',
	'host',
	'skins',
	'screenshots',
	'stats',
	'plugins',
] as const
export type NavItemId = (typeof NAV_ITEMS)[number]

export interface Layout {
	sidebar: SidebarPosition
	sidebarLabels: boolean
	recentInSidebar: number
	nav: { id: NavItemId; visible: boolean }[]
	libraryView: 'grid' | 'list'
	cardSize: CardSize
	homeWidgets: { id: HomeWidgetId; visible: boolean }[]
	startPage: string
	animations: boolean
	/** While a game runs: minimise the launcher and stop its animations so the game gets the computer. */
	quietWhilePlaying: boolean
	showPlayTime: boolean
}

export interface PluginGrant {
	enabled: boolean
	permissions: string[]
}

export interface UiPrefs {
	/** 2: sidebar labels became the default, so older saved preferences turn them on once. */
	version: 2
	themeId: string
	customThemes: Theme[]
	layout: Layout
	customCss: string
	customCssEnabled: boolean
	plugins: Record<string, PluginGrant>
}

const base = {
	radius: 14,
	font: 'Inter, "Segoe UI", system-ui, sans-serif',
	fontSize: 14,
	density: 'cozy' as Density,
	background: { image: null, blur: 0, dim: 0.4 },
	glass: 0,
}

export const BUILT_IN_THEMES: Theme[] = [
	{
		...base,
		id: 'kestrel',
		name: 'Kestrel',
		mode: 'dark',
		colors: {
			background: '#141417',
			surface: '#1c1c21',
			raised: '#26262c',
			overlay: '#303037',
			border: '#34343c',
			text: '#ececef',
			muted: '#a9a9b3',
			faint: '#6f6f7a',
			accent: '#f07b2a',
			onAccent: '#1a0f06',
			danger: '#f2555a',
			warning: '#f2b84b',
			success: '#46c37b',
			info: '#5ea3f2',
		},
	},
	{
		...base,
		id: 'midnight',
		name: 'Midnight',
		mode: 'dark',
		colors: {
			background: '#0d1117',
			surface: '#131a24',
			raised: '#1b2431',
			overlay: '#243042',
			border: '#263243',
			text: '#e6edf6',
			muted: '#9fb0c4',
			faint: '#63748a',
			accent: '#3fc8c0',
			onAccent: '#04201e',
			danger: '#f2555a',
			warning: '#f2b84b',
			success: '#46c37b',
			info: '#6aa8ff',
		},
	},
	{
		...base,
		id: 'grove',
		name: 'Grove',
		mode: 'dark',
		colors: {
			background: '#111512',
			surface: '#171d19',
			raised: '#1f2722',
			overlay: '#29332c',
			border: '#2c3830',
			text: '#e7efe9',
			muted: '#a3b5a8',
			faint: '#69796d',
			accent: '#7ccf5b',
			onAccent: '#0d1f06',
			danger: '#f2555a',
			warning: '#e9c46a',
			success: '#7ccf5b',
			info: '#68b6d8',
		},
	},
	{
		...base,
		id: 'amethyst',
		name: 'Amethyst',
		mode: 'dark',
		colors: {
			background: '#141220',
			surface: '#1b1829',
			raised: '#242036',
			overlay: '#2e2944',
			border: '#332d4b',
			text: '#ece9f7',
			muted: '#b1a9cc',
			faint: '#766e94',
			accent: '#b48cff',
			onAccent: '#1a0d33',
			danger: '#ff6b8a',
			warning: '#f2b84b',
			success: '#5fd39a',
			info: '#7fb2ff',
		},
	},
	{
		...base,
		id: 'daylight',
		name: 'Daylight',
		mode: 'light',
		colors: {
			background: '#f3f2ef',
			surface: '#ffffff',
			raised: '#f7f6f3',
			overlay: '#ebe9e4',
			border: '#dedbd4',
			text: '#1d1c1a',
			muted: '#5d5a54',
			faint: '#8f8b83',
			accent: '#d9621a',
			onAccent: '#ffffff',
			danger: '#c9302c',
			warning: '#a86b00',
			success: '#1d8a4c',
			info: '#1f6fc2',
		},
	},
	{
		...base,
		id: 'ocean',
		name: 'Ocean',
		mode: 'dark',
		colors: {
			background: '#0b1420',
			surface: '#101c2c',
			raised: '#172639',
			overlay: '#203249',
			border: '#1f3149',
			text: '#e4eef9',
			muted: '#9bb3cc',
			faint: '#5f7790',
			accent: '#38a3ff',
			onAccent: '#04162a',
			danger: '#ff6b6b',
			warning: '#f2b84b',
			success: '#3fd18a',
			info: '#7cc4ff',
		},
	},
	{
		...base,
		id: 'ember',
		name: 'Ember',
		mode: 'dark',
		colors: {
			background: '#170f0f',
			surface: '#201515',
			raised: '#2b1c1c',
			overlay: '#372424',
			border: '#3a2626',
			text: '#f5e9e7',
			muted: '#c4aaa6',
			faint: '#86706c',
			accent: '#ff5a45',
			onAccent: '#2a0905',
			danger: '#ff5a6e',
			warning: '#ffb648',
			success: '#5bcf86',
			info: '#6fa8ff',
		},
	},
	{
		...base,
		id: 'sakura',
		name: 'Sakura',
		mode: 'dark',
		colors: {
			background: '#171217',
			surface: '#20181f',
			raised: '#2a1f29',
			overlay: '#352734',
			border: '#3a2a38',
			text: '#f7eaf3',
			muted: '#c9aec1',
			faint: '#8a7184',
			accent: '#ff7ab8',
			onAccent: '#2e0a1d',
			danger: '#ff6b6b',
			warning: '#f5bd5b',
			success: '#62d39b',
			info: '#88b8ff',
		},
	},
	{
		...base,
		id: 'honey',
		name: 'Honey',
		mode: 'dark',
		colors: {
			background: '#15120c',
			surface: '#1d1912',
			raised: '#272118',
			overlay: '#322a1f',
			border: '#372e21',
			text: '#f4eddf',
			muted: '#c2b398',
			faint: '#857862',
			accent: '#ffb627',
			onAccent: '#2a1c00',
			danger: '#f2555a',
			warning: '#ffb627',
			success: '#7fcf63',
			info: '#6cb2e8',
		},
	},
	{
		...base,
		id: 'slate',
		name: 'Slate',
		mode: 'dark',
		colors: {
			background: '#121417',
			surface: '#191c20',
			raised: '#22262b',
			overlay: '#2c3137',
			border: '#30353c',
			text: '#e8ebef',
			muted: '#a7afb9',
			faint: '#6d7580',
			accent: '#7c9cff',
			onAccent: '#0b1433',
			danger: '#f2555a',
			warning: '#f2b84b',
			success: '#46c37b',
			info: '#7c9cff',
		},
	},
	{
		...base,
		id: 'nether',
		name: 'Nether',
		mode: 'dark',
		colors: {
			background: '#140a0b',
			surface: '#1d0f11',
			raised: '#281518',
			overlay: '#331b1f',
			border: '#3a1f23',
			text: '#f6e6e3',
			muted: '#c8a19b',
			faint: '#8a6560',
			accent: '#e8473b',
			onAccent: '#ffffff',
			danger: '#ff6f61',
			warning: '#ffa53d',
			success: '#4fcf8a',
			info: '#f08a5d',
		},
	},
	{
		...base,
		id: 'mint',
		name: 'Mint',
		mode: 'light',
		colors: {
			background: '#eef6f3',
			surface: '#ffffff',
			raised: '#f4faf8',
			overlay: '#e3efeb',
			border: '#d3e3dd',
			text: '#15201c',
			muted: '#4f6159',
			faint: '#86978f',
			accent: '#119c7a',
			onAccent: '#ffffff',
			danger: '#c9302c',
			warning: '#a86b00',
			success: '#118a53',
			info: '#1f6fc2',
		},
	},
	{
		...base,
		id: 'lavender',
		name: 'Lavender',
		mode: 'light',
		colors: {
			background: '#f3f1f8',
			surface: '#ffffff',
			raised: '#f8f7fc',
			overlay: '#e9e5f3',
			border: '#dcd6ec',
			text: '#1c1828',
			muted: '#5b5470',
			faint: '#8e88a3',
			accent: '#7b4fe0',
			onAccent: '#ffffff',
			danger: '#c9302c',
			warning: '#a86b00',
			success: '#1d8a4c',
			info: '#2d6fd1',
		},
	},
	{
		...base,
		id: 'contrast',
		name: 'High contrast',
		mode: 'dark',
		radius: 6,
		colors: {
			background: '#000000',
			surface: '#0b0b0b',
			raised: '#151515',
			overlay: '#202020',
			border: '#6b6b6b',
			text: '#ffffff',
			muted: '#e0e0e0',
			faint: '#b5b5b5',
			accent: '#ffd400',
			onAccent: '#000000',
			danger: '#ff5c5c',
			warning: '#ffd400',
			success: '#4dff88',
			info: '#5cc8ff',
		},
	},
]

export const DEFAULT_LAYOUT: Layout = {
	sidebar: 'left',
	sidebarLabels: true,
	recentInSidebar: 3,
	nav: NAV_ITEMS.map((id) => ({ id, visible: true })),
	libraryView: 'grid',
	cardSize: 'medium',
	homeWidgets: HOME_WIDGETS.map((id) => ({ id, visible: true })),
	startPage: '/',
	animations: true,
	quietWhilePlaying: true,
	showPlayTime: true,
}

export function defaultPrefs(): UiPrefs {
	return {
		version: 2,
		themeId: 'kestrel',
		customThemes: [],
		layout: structuredClone(DEFAULT_LAYOUT),
		customCss: '',
		customCssEnabled: true,
		plugins: {},
	}
}

const COLOR_KEYS = Object.keys(BUILT_IN_THEMES[0]!.colors) as (keyof ThemeColors)[]

function isRecord(value: unknown): value is Record<string, unknown> {
	return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function clamp(value: unknown, min: number, max: number, fallback: number): number {
	const number = typeof value === 'number' && Number.isFinite(value) ? value : fallback
	return Math.min(max, Math.max(min, number))
}

function pick<T extends string>(value: unknown, allowed: readonly T[], fallback: T): T {
	return allowed.includes(value as T) ? (value as T) : fallback
}

function text(value: unknown, fallback: string, max = 200): string {
	return typeof value === 'string' && value.trim() ? value.slice(0, max) : fallback
}

/** A colour the browser accepts; anything else falls back so a typo cannot break the page. */
export function isColor(value: unknown): value is string {
	if (typeof value !== 'string' || !value.trim() || value.length > 80) return false
	if (/[;{}<>]/.test(value)) return false
	if (typeof CSS !== 'undefined' && CSS.supports) return CSS.supports('color', value)
	return /^(#[0-9a-f]{3,8}|(rgb|hsl)a?\([^)]*\)|[a-z]+)$/i.test(value.trim())
}

/** Repairs a theme from untrusted JSON, filling anything missing from `fallback`. */
export function sanitizeTheme(value: unknown, fallback: Theme = BUILT_IN_THEMES[0]!): Theme {
	const raw = isRecord(value) ? value : {}
	const rawColors = isRecord(raw.colors) ? raw.colors : {}
	const colors = { ...fallback.colors }
	for (const key of COLOR_KEYS) {
		if (isColor(rawColors[key])) colors[key] = (rawColors[key] as string).trim()
	}
	const background = isRecord(raw.background) ? raw.background : {}
	const image =
		typeof background.image === 'string' && background.image.trim() ? background.image.trim() : null
	return {
		id: text(raw.id, fallback.id, 64).replace(/[^a-z0-9_-]/gi, '-'),
		name: text(raw.name, fallback.name, 60),
		mode: pick(raw.mode, ['dark', 'light'] as const, fallback.mode),
		colors,
		radius: clamp(raw.radius, 0, 28, fallback.radius),
		font: text(raw.font, fallback.font, 200).replace(/[;{}<>]/g, ''),
		fontSize: clamp(raw.fontSize, 11, 20, fallback.fontSize),
		density: pick(raw.density, ['compact', 'cozy', 'roomy'] as const, fallback.density),
		background: {
			image: image && isSafeImageSource(image) ? image : null,
			blur: clamp(background.blur, 0, 40, fallback.background.blur),
			dim: clamp(background.dim, 0, 1, fallback.background.dim),
		},
		glass: clamp(raw.glass, 0, 0.9, fallback.glass),
	}
}

/** Only web images and files from the launcher's own folders may be used as backgrounds. */
export function isSafeImageSource(source: string): boolean {
	return /^(https:\/\/|asset:\/\/|http:\/\/asset\.localhost\/)/i.test(source)
}

function sanitizeOrdered<T extends string>(
	value: unknown,
	all: readonly T[],
): { id: T; visible: boolean }[] {
	const seen = new Set<T>()
	const out: { id: T; visible: boolean }[] = []
	if (Array.isArray(value)) {
		for (const entry of value) {
			if (!isRecord(entry) || !all.includes(entry.id as T) || seen.has(entry.id as T)) continue
			seen.add(entry.id as T)
			out.push({ id: entry.id as T, visible: entry.visible !== false })
		}
	}
	for (const id of all) if (!seen.has(id)) out.push({ id, visible: true })
	return out
}

/** Repairs saved preferences from untrusted JSON, keeping everything that is valid. */
export function sanitizePrefs(value: unknown): UiPrefs {
	const defaults = defaultPrefs()
	if (!isRecord(value)) return defaults
	const customThemes = Array.isArray(value.customThemes)
		? value.customThemes
				.slice(0, 50)
				.map((theme) => sanitizeTheme(theme))
				.filter((theme) => !BUILT_IN_THEMES.some((builtIn) => builtIn.id === theme.id))
		: []
	const themeIds = [...BUILT_IN_THEMES, ...customThemes].map((theme) => theme.id)
	const layout = isRecord(value.layout) ? value.layout : {}
	const plugins: Record<string, PluginGrant> = {}
	if (isRecord(value.plugins)) {
		for (const [id, grant] of Object.entries(value.plugins)) {
			if (!isRecord(grant)) continue
			plugins[id] = {
				enabled: grant.enabled === true,
				permissions: Array.isArray(grant.permissions)
					? grant.permissions.filter((p): p is string => typeof p === 'string')
					: [],
			}
		}
	}
	const upgraded = value.version !== 2
	return {
		version: 2,
		// Plugin themes load later, so a `plugin-` id is kept even though it is not known yet.
		themeId:
			themeIds.includes(value.themeId as string) ||
			(typeof value.themeId === 'string' && /^plugin-[a-z0-9_-]{1,120}$/.test(value.themeId))
				? (value.themeId as string)
				: defaults.themeId,
		customThemes,
		layout: {
			sidebar: pick(layout.sidebar, ['left', 'right', 'top'] as const, DEFAULT_LAYOUT.sidebar),
			sidebarLabels: upgraded || layout.sidebarLabels !== false,
			recentInSidebar: clamp(layout.recentInSidebar, 0, 8, DEFAULT_LAYOUT.recentInSidebar),
			nav: sanitizeOrdered(layout.nav, NAV_ITEMS),
			libraryView: pick(layout.libraryView, ['grid', 'list'] as const, DEFAULT_LAYOUT.libraryView),
			cardSize: pick(
				layout.cardSize,
				['small', 'medium', 'large'] as const,
				DEFAULT_LAYOUT.cardSize,
			),
			homeWidgets: sanitizeOrdered(layout.homeWidgets, HOME_WIDGETS),
			startPage:
				typeof layout.startPage === 'string' &&
				layout.startPage.startsWith('/') &&
				!layout.startPage.startsWith('/curseforge')
					? layout.startPage
					: '/',
			animations: layout.animations !== false,
			quietWhilePlaying: layout.quietWhilePlaying !== false,
			showPlayTime: layout.showPlayTime !== false,
		},
		customCss: typeof value.customCss === 'string' ? value.customCss.slice(0, 200_000) : '',
		customCssEnabled: value.customCssEnabled !== false,
		plugins,
	}
}

export function findTheme(prefs: UiPrefs, id = prefs.themeId): Theme {
	return (
		[...BUILT_IN_THEMES, ...prefs.customThemes].find((theme) => theme.id === id) ??
		BUILT_IN_THEMES[0]!
	)
}
