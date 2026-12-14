import type { HostedServer, HostedServerState, ServerSoftware } from '@/engine/api'

export const SOFTWARE: Record<
	ServerSoftware,
	{ label: string; text: string; addons: string | null }
> = {
	vanilla: {
		label: 'Vanilla',
		text: 'Plain Minecraft, exactly like the game.',
		addons: null,
	},
	fabric: {
		label: 'Fabric',
		text: 'Add Fabric server mods. Players need the same mods if the mods add blocks or items.',
		addons: 'mods',
	},
	paper: {
		label: 'Paper',
		text: 'Faster, with plugins like EssentialsX and WorldEdit. Anyone with plain Minecraft can join.',
		addons: 'plugins',
	},
}

export const STATE_LABEL: Record<HostedServerState, string> = {
	stopped: 'Stopped',
	starting: 'Starting…',
	running: 'Online',
	stopping: 'Stopping…',
}

export const STATE_TONE: Record<HostedServerState, 'neutral' | 'warning' | 'success'> = {
	stopped: 'neutral',
	starting: 'warning',
	running: 'success',
	stopping: 'warning',
}

/** An address with the port left off when it is Minecraft's default. */
export function joinAddress(host: string, port: number): string {
	return port === 25565 ? host : `${host}:${port}`
}

/** Memory to suggest for a new server: 2 GB, or 4 GB on a computer with 16 GB or more. */
export function suggestedMemory(systemMb: number): number {
	return systemMb >= 16384 ? 4096 : 2048
}

/** The most memory a server may use: leave room for Windows and the game itself. */
export function memoryLimit(systemMb: number): number {
	return Math.max(1024, Math.floor((systemMb - 2048) / 512) * 512)
}

export function memoryLabel(mb: number): string {
	return mb % 1024 === 0 ? `${mb / 1024} GB` : `${(mb / 1024).toFixed(1)} GB`
}

export function isBusy(server: Pick<HostedServer, 'state'>): boolean {
	return server.state === 'starting' || server.state === 'stopping'
}

/** The settings shown as a form. Everything else is still in server.properties. */
export type PropertyField =
	| { key: string; label: string; kind: 'text'; help?: string }
	| { key: string; label: string; kind: 'number'; min: number; max: number; help?: string }
	| { key: string; label: string; kind: 'toggle'; help?: string }
	| { key: string; label: string; kind: 'choice'; options: string[]; help?: string }

export const PROPERTY_FIELDS: PropertyField[] = [
	{ key: 'motd', label: 'Message in the server list', kind: 'text' },
	{
		key: 'gamemode',
		label: 'Game mode',
		kind: 'choice',
		options: ['survival', 'creative', 'adventure', 'spectator'],
	},
	{
		key: 'difficulty',
		label: 'Difficulty',
		kind: 'choice',
		options: ['peaceful', 'easy', 'normal', 'hard'],
	},
	{ key: 'max-players', label: 'Most players at once', kind: 'number', min: 1, max: 200 },
	{ key: 'pvp', label: 'Players can hurt each other', kind: 'toggle' },
	{ key: 'hardcore', label: 'Hardcore', kind: 'toggle', help: 'Players are banned when they die.' },
	{
		key: 'white-list',
		label: 'Only allowed players',
		kind: 'toggle',
		help: 'Add players with the console: whitelist add <name>',
	},
	{
		key: 'online-mode',
		label: 'Check Minecraft accounts',
		kind: 'toggle',
		help: 'Keep this on. Off lets anyone join with any name.',
	},
	{ key: 'allow-flight', label: 'Allow flying', kind: 'toggle', help: 'Needed by some mods.' },
	{ key: 'view-distance', label: 'View distance (chunks)', kind: 'number', min: 3, max: 32 },
	{ key: 'spawn-protection', label: 'Spawn protection (blocks)', kind: 'number', min: 0, max: 64 },
	{ key: 'level-seed', label: 'World seed', kind: 'text', help: 'Only used for a new world.' },
	{ key: 'server-port', label: 'Port', kind: 'number', min: 1024, max: 65535 },
]

/** Minecraft's own defaults, for keys a brand-new server hasn't written yet. */
export const PROPERTY_DEFAULTS: Record<string, string> = {
	gamemode: 'survival',
	difficulty: 'easy',
	'max-players': '20',
	pvp: 'true',
	hardcore: 'false',
	'white-list': 'false',
	'online-mode': 'true',
	'allow-flight': 'false',
	'view-distance': '10',
	'spawn-protection': '16',
	'level-seed': '',
	'server-port': '25565',
}

/** Which console lines to colour. */
export function lineTone(text: string): 'error' | 'warn' | 'kestrel' | 'command' | null {
	if (text.startsWith('[Kestrel]')) return 'kestrel'
	if (text.startsWith('> ')) return 'command'
	if (/\/(ERROR|FATAL)\]|^\s*at |Exception|^Caused by:/.test(text)) return 'error'
	if (/\/WARN\]/.test(text)) return 'warn'
	return null
}
