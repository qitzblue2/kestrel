import type { Router } from 'vue-router'

import type { Theme } from '@/prefs/model'
import { instanceList, isRunning, play, playTime, stop } from '@/stores/library'
import { toast } from '@/stores/toasts'

import { hasPermission } from './registry'
import type { Permission } from './manifest'

/**
 * The messages a plugin page can send with `parent.postMessage`. Each needs the permission
 * listed; the launcher answers with `{ kestrel: 1, id, result }` or `{ kestrel: 1, id, error }`.
 */
const METHODS: Record<string, Permission | null> = {
	'theme.get': null,
	'instances.list': 'instances:read',
	'instances.launch': 'instances:launch',
	'instances.stop': 'instances:launch',
	notify: 'notify',
	navigate: 'navigate',
}

export interface BridgeRequest {
	kestrel: 1
	id: number | string
	method: string
	params?: unknown
}

export function isBridgeRequest(value: unknown): value is BridgeRequest {
	if (typeof value !== 'object' || value === null) return false
	const v = value as Record<string, unknown>
	return (
		v.kestrel === 1 &&
		(typeof v.id === 'number' || typeof v.id === 'string') &&
		typeof v.method === 'string'
	)
}

export function themeMessage(theme: Theme): unknown {
	return {
		kestrel: 1,
		event: 'theme',
		data: { mode: theme.mode, colors: { ...theme.colors }, radius: theme.radius, font: theme.font },
	}
}

function stringParam(params: unknown, key: string): string {
	const value =
		typeof params === 'object' && params !== null
			? (params as Record<string, unknown>)[key]
			: undefined
	if (typeof value !== 'string' || !value || value.length > 500)
		throw new Error(`"${key}" must be a string`)
	return value
}

/** Runs one request from a plugin and returns what to send back. */
export async function handleBridgeRequest(
	pluginId: string,
	request: BridgeRequest,
	context: { router: Router; theme: () => Theme; pluginName: string },
): Promise<unknown> {
	if (!(request.method in METHODS)) throw new Error(`Unknown method "${request.method}"`)
	const permission = METHODS[request.method]
	if (permission && !hasPermission(pluginId, permission)) {
		throw new Error(`This plugin does not have the "${permission}" permission`)
	}
	switch (request.method) {
		case 'theme.get':
			return (themeMessage(context.theme()) as { data: unknown }).data
		case 'instances.list':
			return instanceList.value.map((instance) => ({
				id: instance.id,
				name: instance.name,
				gameVersion: instance.game_version,
				loader: instance.loader,
				installed: instance.install_stage === 'installed',
				running: isRunning(instance.id),
				lastPlayed: instance.last_played,
				playTimeSeconds: playTime(instance),
			}))
		case 'instances.launch': {
			const id = stringParam(request.params, 'id')
			if (!instanceList.value.some((instance) => instance.id === id))
				throw new Error('No such instance')
			await play(id)
			return true
		}
		case 'instances.stop': {
			const id = stringParam(request.params, 'id')
			await stop(id)
			return true
		}
		case 'notify': {
			const title = stringParam(request.params, 'title').slice(0, 120)
			const params = request.params as Record<string, unknown>
			const text = typeof params.text === 'string' ? params.text.slice(0, 400) : undefined
			toast({ title: `${context.pluginName}: ${title}`, text })
			return true
		}
		case 'navigate': {
			const path = stringParam(request.params, 'path')
			if (!path.startsWith('/') || path.startsWith('//'))
				throw new Error('"path" must start with /')
			await context.router.push(path)
			return true
		}
	}
	return null
}
