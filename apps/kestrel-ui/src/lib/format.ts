import { convertFileSrc } from '@tauri-apps/api/core'

import type { Instance } from '@/engine/types'

const LOADER_NAMES: Record<string, string> = {
	vanilla: 'Vanilla',
	forge: 'Forge',
	fabric: 'Fabric',
	quilt: 'Quilt',
	neoforge: 'NeoForge',
}

export function loaderName(loader: string): string {
	return LOADER_NAMES[loader] ?? loader.charAt(0).toUpperCase() + loader.slice(1)
}

export function instanceSummary(instance: Instance): string {
	return `${loaderName(instance.loader)} ${instance.game_version}`
}

/** An instance's icon as a URL the interface can show, or null for the default icon. */
export function instanceIcon(instance: Instance | undefined | null): string | null {
	if (!instance?.icon_path) return null
	if (/^https?:\/\//.test(instance.icon_path)) return instance.icon_path
	return convertFileSrc(instance.icon_path)
}

const compact = new Intl.NumberFormat(undefined, { notation: 'compact', maximumFractionDigits: 1 })

export function formatCount(value: number): string {
	return compact.format(value)
}

export function formatBytes(bytes: number): string {
	if (bytes < 1024) return `${bytes} B`
	const units = ['KB', 'MB', 'GB', 'TB']
	let value = bytes / 1024
	let unit = 0
	while (value >= 1024 && unit < units.length - 1) {
		value /= 1024
		unit += 1
	}
	return `${value.toFixed(value < 10 ? 1 : 0)} ${units[unit]}`
}

/** Play time as "3 h 20 min", "12 min" or "under a minute". */
export function formatDuration(seconds: number): string {
	if (seconds < 60) return seconds > 0 ? 'under a minute' : '0 min'
	const minutes = Math.floor(seconds / 60)
	const hours = Math.floor(minutes / 60)
	if (hours === 0) return `${minutes} min`
	const rest = minutes % 60
	return rest ? `${hours} h ${rest} min` : `${hours} h`
}

const relative = new Intl.RelativeTimeFormat(undefined, { numeric: 'auto' })

export function formatRelative(iso: string | null | undefined): string {
	if (!iso) return 'never'
	const then = new Date(iso).getTime()
	if (Number.isNaN(then)) return 'never'
	const seconds = Math.round((then - Date.now()) / 1000)
	const steps: [Intl.RelativeTimeFormatUnit, number][] = [
		['year', 31_536_000],
		['month', 2_592_000],
		['week', 604_800],
		['day', 86_400],
		['hour', 3600],
		['minute', 60],
	]
	for (const [unit, size] of steps) {
		if (Math.abs(seconds) >= size) return relative.format(Math.round(seconds / size), unit)
	}
	return 'just now'
}

export function formatDate(iso: string): string {
	const date = new Date(iso)
	return Number.isNaN(date.getTime())
		? ''
		: date.toLocaleDateString(undefined, { dateStyle: 'medium' })
}
