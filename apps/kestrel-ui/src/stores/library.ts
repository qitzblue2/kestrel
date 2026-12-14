import { computed, reactive, ref } from 'vue'

import { instances as instanceApi, launcher, processes as processApi } from '@/engine/api'
import { onEngineEvent } from '@/engine/events'
import type { Instance, ProcessInfo } from '@/engine/types'

import { showError, toast } from './toasts'

export const instanceList = ref<Instance[]>([])
export const libraryLoaded = ref(false)
const running = reactive(new Map<string, ProcessInfo[]>())
const starting = reactive(new Set<string>())

export const runningIds = computed(() =>
	[...running.keys()].filter((id) => (running.get(id)?.length ?? 0) > 0),
)

export function isRunning(instanceId: string): boolean {
	return (running.get(instanceId)?.length ?? 0) > 0
}

export function isStarting(instanceId: string): boolean {
	return starting.has(instanceId)
}

export function findInstance(instanceId: string): Instance | undefined {
	return instanceList.value.find((instance) => instance.id === instanceId)
}

/** Total play time in seconds. */
export function playTime(instance: Instance): number {
	return (instance.recent_time_played ?? 0) + (instance.submitted_time_played ?? 0)
}

export const recentInstances = computed(() =>
	[...instanceList.value]
		.filter((instance) => instance.install_stage === 'installed')
		.sort((a, b) => (b.last_played ?? b.created).localeCompare(a.last_played ?? a.created)),
)

let refreshing: Promise<void> | null = null

export function refreshInstances(): Promise<void> {
	refreshing ??= instanceApi
		.list()
		.then((list) => {
			instanceList.value = list
			libraryLoaded.value = true
		})
		.catch((error) => showError(error, 'Could not load your instances'))
		.finally(() => (refreshing = null))
	return refreshing
}

export async function refreshProcesses(): Promise<void> {
	try {
		const all = await processApi.all()
		running.clear()
		for (const process of all) {
			const list = running.get(process.instance_id) ?? []
			list.push(process)
			running.set(process.instance_id, list)
		}
	} catch (error) {
		console.error('Could not list running games', error)
	}
}

export async function play(instanceId: string, server: string | null = null): Promise<void> {
	if (starting.has(instanceId)) return
	starting.add(instanceId)
	try {
		await instanceApi.run(instanceId, server)
		void warnOnBattery()
		await refreshProcesses()
	} catch (error) {
		showError(error, 'Could not start the game')
	} finally {
		starting.delete(instanceId)
	}
}

/**
 * On battery, most laptops cut the graphics card's power whatever the settings say, which can
 * halve the frame rate. Say so when a game starts, at most once every half hour.
 */
let lastBatteryWarning = 0
async function warnOnBattery(): Promise<void> {
	if (Date.now() - lastBatteryWarning < 30 * 60 * 1000) return
	try {
		const power = await launcher.powerSource()
		if (!power.on_battery) return
		lastBatteryWarning = Date.now()
		toast({
			title: 'Plug in your laptop for full FPS',
			text: 'On battery, laptops hold their graphics card back. Plugged in, the game can run much faster.',
			tone: 'warning',
			duration: 9000,
		})
	} catch (error) {
		console.warn('Could not read the power source', error)
	}
}

export async function stop(instanceId: string): Promise<void> {
	try {
		await instanceApi.kill(instanceId)
	} catch (error) {
		showError(error, 'Could not stop the game')
	} finally {
		await refreshProcesses()
	}
}

let refreshTimer: ReturnType<typeof setTimeout> | undefined
function refreshSoon(): void {
	clearTimeout(refreshTimer)
	refreshTimer = setTimeout(() => void refreshInstances(), 150)
}

export function connectLibrary(): void {
	onEngineEvent('instance', () => refreshSoon())
	onEngineEvent('process', () => {
		void refreshProcesses()
		refreshSoon()
	})
	void refreshInstances()
	void refreshProcesses()
}
