// The content file published by the Kestrel admin app and read by every launcher.
// It is data only: everything is checked and trimmed here before the launcher shows it, so a
// mistake in the admin app (or a broken file) can never break the launcher.

export const CONTENT_VERSION = 1

export type Placement = 'home' | 'start' | 'servers' | 'sets'
export const PLACEMENTS: { id: Placement; label: string }[] = [
	{ id: 'home', label: 'Launcher home page' },
	{ id: 'sets', label: 'Mod sets' },
	{ id: 'servers', label: 'Server lists' },
	{ id: 'start', label: 'In-game start screen' },
]

export type SponsorStyle = 'card' | 'banner' | 'spotlight'
export const SPONSOR_STYLES: { id: SponsorStyle; label: string; text: string }[] = [
	{ id: 'card', label: 'Card', text: 'Logo, text and buttons side by side.' },
	{
		id: 'banner',
		label: 'Banner',
		text: 'The picture fills the card, with the text on top of it.',
	},
	{
		id: 'spotlight',
		label: 'Spotlight',
		text: 'A big picture on top, then everything else under it.',
	},
]

export interface SponsorLink {
	label: string
	/** https only. */
	url: string
}

export interface Sponsor {
	id: string
	active: boolean
	name: string
	/** One short line under the name. */
	text: string
	/** A few sentences; line breaks are kept. */
	description: string
	/** Opened in the browser by the main button. https only. */
	url: string
	/** The main button's text. */
	button: string
	/** Up to three more buttons, such as Discord or a shop. */
	links: SponsorLink[]
	/** A Minecraft server players can join straight from the sponsor. */
	server: string
	/** A square logo. https only. */
	logo: string
	/** A wide picture. https only. */
	image: string
	style: SponsorStyle
	/** The accent: stripe, main button and tag. */
	color: string
	/** The card's own background colour, or empty for the theme's. */
	background: string
	/** Shown from this day on (YYYY-MM-DD), or empty. */
	startsAt: string
	/** Shown up to and including this day (YYYY-MM-DD), or empty. */
	endsAt: string
	placements: Placement[]
}

export interface ContentMod {
	id: string
	name: string
}

export interface ContentModSet {
	id: string
	active: boolean
	name: string
	text: string
	mods: ContentMod[]
	helpers: ContentMod[]
	/** Shown with a Sponsored label and listed first. */
	sponsor: string
}

export interface ContentServer {
	id: string
	active: boolean
	name: string
	address: string
	text: string
	sponsored: boolean
}

export type AnnouncementPlace = 'bar' | 'home' | 'start'
export const ANNOUNCEMENT_PLACES: { id: AnnouncementPlace; label: string }[] = [
	{ id: 'bar', label: 'Bar on every launcher page' },
	{ id: 'home', label: 'Launcher home page' },
	{ id: 'start', label: 'In-game start screen' },
]

export interface Announcement {
	id: string
	active: boolean
	title: string
	text: string
	url: string
	/** The link button's text. */
	button: string
	tone: 'info' | 'success' | 'warning'
	/** Where it shows; files from before this option show it on the home page. */
	places: AnnouncementPlace[]
	/** Shown from this day on (YYYY-MM-DD), or empty. */
	startsAt: string
	/** Shown up to and including this day (YYYY-MM-DD), or empty. */
	endsAt: string
}

export interface Review {
	id: string
	active: boolean
	/** The reviewer's name, shown under the quote. */
	name: string
	/** An optional label under the name, e.g. "Server owner". */
	role: string
	/** 0-5 stars; 0 hides the stars. */
	rating: number
	text: string
}

export interface KestrelContent {
	version: number
	updatedAt: string
	announcements: Announcement[]
	reviews: Review[]
	sponsors: Sponsor[]
	modSets: ContentModSet[]
	servers: ContentServer[]
	tips: string[]
	start: { title: string; subtitle: string }
	/** Modrinth project ids shown as "Picked for you" on the home page. */
	featuredProjects: string[]
	/** Turns built-in mod sets off by id. */
	hiddenSets: string[]
	/** Where launchers send anonymous sponsor counts (the Cloudflare Worker), or empty. */
	statsUrl: string
}

export function emptyContent(): KestrelContent {
	return {
		version: CONTENT_VERSION,
		updatedAt: '',
		announcements: [],
		reviews: [],
		sponsors: [],
		modSets: [],
		servers: [],
		tips: [],
		start: { title: '', subtitle: '' },
		featuredProjects: [],
		hiddenSets: [],
		statsUrl: '',
	}
}

const MAX_ITEMS = 30
const MODRINTH_ID = /^[A-Za-z0-9]{8}$/
const SLUG = /^[a-z0-9][a-z0-9-]{0,39}$/

function obj(value: unknown): Record<string, unknown> {
	return value && typeof value === 'object' && !Array.isArray(value)
		? (value as Record<string, unknown>)
		: {}
}

function list(value: unknown): unknown[] {
	return Array.isArray(value) ? value.slice(0, MAX_ITEMS) : []
}

function str(value: unknown, max = 200, keepLines = false): string {
	if (typeof value !== 'string') return ''
	// Strip control characters and Minecraft's colour-code sign; line breaks only where asked.
	const text = keepLines
		? value.replace(/\r\n?/g, '\n').replace(/[\u0000-\u0009\u000b-\u001f\u007f§]/g, '')
		: value.replace(/[\u0000-\u001f\u007f§]/g, '')
	return text.trim().slice(0, max)
}

function day(value: unknown): string {
	const text = str(value, 10)
	return /^\d{4}-\d{2}-\d{2}$/.test(text) ? text : ''
}

function bool(value: unknown, fallback: boolean): boolean {
	return typeof value === 'boolean' ? value : fallback
}

/** Only https links (and pictures) are kept. */
export function safeUrl(value: unknown): string {
	const text = str(value, 500)
	try {
		const url = new URL(text)
		return url.protocol === 'https:' ? url.toString() : ''
	} catch {
		return ''
	}
}

function color(value: unknown): string {
	const text = str(value, 7)
	return /^#[0-9a-fA-F]{6}$/.test(text) ? text.toLowerCase() : '#f07b2a'
}

function id(value: unknown, fallback: string): string {
	const text = str(value, 40).toLowerCase()
	return SLUG.test(text) ? text : fallback
}

function mods(value: unknown): ContentMod[] {
	return list(value)
		.map((entry) => {
			// A plain project id is accepted too, for content written by hand.
			const o = typeof entry === 'string' ? { id: entry } : obj(entry)
			const projectId = str(o.id, 8)
			return { id: projectId, name: str(o.name, 60) || projectId }
		})
		.filter((mod) => MODRINTH_ID.test(mod.id))
}

/** A valid server address: host, optional port, no spaces or schemes. */
export function validAddress(value: string): boolean {
	return /^[A-Za-z0-9.-]{1,253}(:\d{1,5})?$/.test(value)
}

export function sanitizeContent(raw: unknown): KestrelContent {
	const root = obj(raw)
	const out = emptyContent()
	out.updatedAt = str(root.updatedAt, 40)
	out.announcements = list(root.announcements)
		.map((entry, i) => {
			const o = obj(entry)
			const tone = o.tone === 'success' || o.tone === 'warning' ? o.tone : 'info'
			const places = Array.isArray(o.places)
				? list(o.places).filter((p): p is AnnouncementPlace =>
						ANNOUNCEMENT_PLACES.some((known) => known.id === p),
					)
				: (['home'] as AnnouncementPlace[])
			return {
				id: id(o.id, `announcement-${i + 1}`),
				active: bool(o.active, true),
				title: str(o.title, 80),
				text: str(o.text, 400),
				url: safeUrl(o.url),
				button: str(o.button, 30) || 'Open',
				tone,
				places: [...new Set(places)],
				startsAt: day(o.startsAt),
				endsAt: day(o.endsAt),
			} satisfies Announcement
		})
		.filter((a) => a.title)
	out.reviews = list(root.reviews)
		.map((entry, i) => {
			const o = obj(entry)
			const rating = Math.round(Number(o.rating))
			return {
				id: id(o.id, `review-${i + 1}`),
				active: bool(o.active, true),
				name: str(o.name, 60),
				role: str(o.role, 60),
				rating: Number.isFinite(rating) ? Math.max(0, Math.min(5, rating)) : 0,
				text: str(o.text, 400, true),
			} satisfies Review
		})
		.filter((r) => r.text)
	out.sponsors = list(root.sponsors)
		.map((entry, i) => {
			const o = obj(entry)
			const placements = list(o.placements).filter((p): p is Placement =>
				PLACEMENTS.some((known) => known.id === p),
			)
			return {
				id: id(o.id, `sponsor-${i + 1}`),
				active: bool(o.active, true),
				name: str(o.name, 60),
				text: str(o.text, 200),
				description: str(o.description, 600, true),
				url: safeUrl(o.url),
				button: str(o.button, 30) || 'Visit',
				links: list(o.links)
					.slice(0, 3)
					.map((link) => {
						const l = obj(link)
						return { label: str(l.label, 30), url: safeUrl(l.url) }
					})
					.filter((link) => link.label && link.url),
				server: validAddress(str(o.server, 120)) ? str(o.server, 120) : '',
				logo: safeUrl(o.logo),
				image: safeUrl(o.image),
				style: SPONSOR_STYLES.some((known) => known.id === o.style)
					? (o.style as SponsorStyle)
					: 'card',
				color: color(o.color),
				background: o.background ? color(o.background) : '',
				startsAt: day(o.startsAt),
				endsAt: day(o.endsAt),
				placements: [...new Set(placements)],
			} satisfies Sponsor
		})
		.filter((s) => s.name)
	out.modSets = list(root.modSets)
		.map((entry, i) => {
			const o = obj(entry)
			return {
				id: id(o.id, `set-${i + 1}`),
				active: bool(o.active, true),
				name: str(o.name, 40),
				text: str(o.text, 160),
				mods: mods(o.mods),
				helpers: mods(o.helpers),
				sponsor: str(o.sponsor, 60),
			} satisfies ContentModSet
		})
		.filter((set) => set.name && set.mods.length)
	out.servers = list(root.servers)
		.map((entry, i) => {
			const o = obj(entry)
			return {
				id: id(o.id, `server-${i + 1}`),
				active: bool(o.active, true),
				name: str(o.name, 60),
				address: str(o.address, 120),
				text: str(o.text, 160),
				sponsored: bool(o.sponsored, false),
			} satisfies ContentServer
		})
		.filter((server) => validAddress(server.address))
	out.tips = list(root.tips)
		.map((tip) => str(tip, 160))
		.filter(Boolean)
	const start = obj(root.start)
	out.start = { title: str(start.title, 24), subtitle: str(start.subtitle, 60) }
	out.featuredProjects = list(root.featuredProjects)
		.map((p) => str(p, 8))
		.filter((p) => MODRINTH_ID.test(p))
	out.statsUrl = safeUrl(root.statsUrl).replace(/\/+$/, '')
	out.hiddenSets = list(root.hiddenSets)
		.map((s) => id(s, ''))
		.filter(Boolean)
	return out
}

/** Today as YYYY-MM-DD in the player's own time zone. */
export function today(now = new Date()): string {
	const pad = (n: number) => String(n).padStart(2, '0')
	return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

/** Switched on, and today is within its start and end days. */
export function sponsorLive(
	sponsor: { active: boolean; startsAt: string; endsAt: string },
	on = today(),
): boolean {
	return (
		sponsor.active &&
		(!sponsor.startsAt || sponsor.startsAt <= on) &&
		(!sponsor.endsAt || on <= sponsor.endsAt)
	)
}

/** What players see: only items that are switched on. */
export function liveContent(content: KestrelContent): KestrelContent {
	return {
		...content,
		announcements: content.announcements.filter((a) => sponsorLive(a)),
		reviews: content.reviews.filter((r) => r.active),
		sponsors: content.sponsors.filter((s) => sponsorLive(s)),
		modSets: content.modSets.filter((s) => s.active),
		servers: content.servers.filter((s) => s.active),
	}
}

export function sponsorsFor(content: KestrelContent, place: Placement): Sponsor[] {
	return content.sponsors.filter(
		(s) => sponsorLive(s) && (s.placements.length === 0 || s.placements.includes(place)),
	)
}
