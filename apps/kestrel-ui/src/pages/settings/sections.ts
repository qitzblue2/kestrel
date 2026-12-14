import {
	ArrowDownToLine,
	Brush,
	Code,
	Info,
	LayoutPanelLeft,
	Play,
	Puzzle,
	Rocket,
	SlidersHorizontal,
	UserRound,
} from 'lucide-vue-next'
import type { Component } from 'vue'

export const SETTINGS_SECTIONS = [
	{
		id: 'appearance',
		label: 'Colours and themes',
		description: 'Light or dark, colours, background picture, text size.',
		icon: Brush,
		color: '#f07b2a',
	},
	{
		id: 'layout',
		label: 'Layout and motion',
		description: 'Sidebar, cards, home page, animations, quiet while playing.',
		icon: LayoutPanelLeft,
		color: '#5ea3f2',
	},
	{
		id: 'game',
		label: 'Game',
		description: 'Memory, Java, window size, and what happens when you play.',
		icon: Play,
		color: '#46c37b',
	},
	{
		id: 'launcher',
		label: 'Launcher',
		description: 'Hide or close the launcher while playing, tray icon, game speed.',
		icon: Rocket,
		color: '#f2b84b',
	},
	{
		id: 'accounts',
		label: 'Accounts',
		description: 'Sign in with Microsoft and switch accounts.',
		icon: UserRound,
		color: '#4cd6d6',
	},
	{
		id: 'plugins',
		label: 'Plugins',
		description: 'Turn plugins on and off and see what each one may do.',
		icon: Puzzle,
		color: '#b48cff',
	},
	{
		id: 'import',
		label: 'Import from Modrinth',
		description: 'Bring your instances, mods, worlds and settings over from the Modrinth App.',
		icon: ArrowDownToLine,
		color: '#1bd96a',
	},
	{
		id: 'presets',
		label: 'Presets',
		description: 'Saved game settings you can put on any instance.',
		icon: SlidersHorizontal,
		color: '#ff6fb5',
	},
	{
		id: 'css',
		label: 'Custom CSS',
		description: 'For experts: your own stylesheet.',
		icon: Code,
		color: '#8a8a96',
	},
	{
		id: 'about',
		label: 'About',
		description: 'Version, licences, and how to make plugins.',
		icon: Info,
		color: '#8a8a96',
	},
] as const satisfies readonly {
	id: string
	label: string
	description: string
	icon: Component
	color: string
}[]

export type SettingsSectionId = (typeof SETTINGS_SECTIONS)[number]['id']

/** Plain words people search for, and which settings section has them. */
export const SETTINGS_INDEX: { words: string; label: string; section: SettingsSectionId }[] = [
	{ label: 'Light or dark mode', words: 'dark light mode night', section: 'appearance' },
	{ label: 'Theme and colours', words: 'theme colour color accent', section: 'appearance' },
	{
		label: 'Background picture',
		words: 'background image picture wallpaper photo',
		section: 'appearance',
	},
	{ label: 'Text size and font', words: 'text size font big small zoom', section: 'appearance' },
	{
		label: 'Corner rounding and spacing',
		words: 'round corners spacing density',
		section: 'appearance',
	},
	{ label: 'Sidebar labels', words: 'sidebar labels names icons menu', section: 'layout' },
	{ label: 'Sidebar position', words: 'sidebar left right top position', section: 'layout' },
	{ label: 'Pages in the sidebar', words: 'pages sidebar hide show order', section: 'layout' },
	{ label: 'Home page widgets', words: 'home widgets start page', section: 'layout' },
	{ label: 'Card size', words: 'card size grid list library', section: 'layout' },
	{ label: 'Animations', words: 'animations motion smooth effects', section: 'layout' },
	{
		label: 'Quiet while playing',
		words: 'quiet fps lag performance minimise playing',
		section: 'layout',
	},
	{ label: 'Memory (RAM)', words: 'memory ram lag performance', section: 'game' },
	{ label: 'Java', words: 'java jre jdk runtime', section: 'game' },
	{
		label: 'Game window size and fullscreen',
		words: 'window size fullscreen resolution',
		section: 'game',
	},
	{ label: 'Launch arguments', words: 'arguments jvm flags wrapper environment', section: 'game' },
	{ label: 'Downloads at once', words: 'downloads speed parallel', section: 'game' },
	{ label: 'Discord status', words: 'discord status presence', section: 'game' },
	{ label: 'Hide the launcher while playing', words: 'hide launcher playing', section: 'launcher' },
	{
		label: 'Close the launcher when the game starts',
		words: 'close quit launcher start',
		section: 'launcher',
	},
	{ label: 'Tray icon', words: 'tray icon background', section: 'launcher' },
	{
		label: 'Several games at once',
		words: 'parallel several games instances at once',
		section: 'launcher',
	},
	{ label: 'Game priority', words: 'priority fps speed faster smooth lag', section: 'launcher' },
	{
		label: 'Graphics card',
		words: 'gpu graphics card nvidia amd laptop fps dedicated',
		section: 'launcher',
	},
	{ label: 'Power throttling', words: 'power throttling battery fps slow', section: 'launcher' },
	{
		label: 'Full power while playing',
		words: 'laptop power mode battery performance plan fps boost',
		section: 'launcher',
	},
	{
		label: 'Help sponsors with anonymous counts',
		words: 'sponsor statistics counts analytics privacy tracking',
		section: 'launcher',
	},
	{
		label: 'Tuned Java',
		words: 'java jvm gc garbage stutter flags arguments',
		section: 'launcher',
	},
	{ label: 'Sign in', words: 'sign in login microsoft account', section: 'accounts' },
	{ label: 'Plugins', words: 'plugins extensions add-ons addons', section: 'plugins' },
	{ label: 'Presets', words: 'presets saved settings', section: 'presets' },
	{
		label: 'Import from the Modrinth App',
		words: 'import modrinth app move transfer copy instances mods worlds settings',
		section: 'import',
	},
	{ label: 'Custom CSS', words: 'css style stylesheet code', section: 'css' },
	{
		label: 'Version and licences',
		words: 'version about licence license update',
		section: 'about',
	},
]

export function searchSettings(query: string): typeof SETTINGS_INDEX {
	const words = query.toLowerCase().trim().split(/\s+/).filter(Boolean)
	if (!words.length) return []
	return SETTINGS_INDEX.filter((entry) => {
		const haystack = `${entry.label} ${entry.words}`.toLowerCase()
		return words.every((word) => haystack.includes(word))
	})
}
