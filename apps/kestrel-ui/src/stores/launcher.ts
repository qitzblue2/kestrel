import { ref } from 'vue'

import { launcher } from '@/engine/api'
import type { KestrelSettings } from '@/engine/types'

import { showError } from './toasts'

export const launcherSettings = ref<KestrelSettings | null>(null)

export async function loadLauncherSettings(): Promise<KestrelSettings | null> {
	try {
		launcherSettings.value = await launcher.settings()
	} catch (error) {
		showError(error, 'Could not load launcher settings')
	}
	return launcherSettings.value
}

/** Saves a change to the launcher settings, reading the latest copy first so nothing is lost. */
export async function updateLauncherSettings(patch: Partial<KestrelSettings>): Promise<boolean> {
	try {
		const current = await launcher.settings()
		const next = { ...current, ...patch }
		await launcher.saveSettings(next)
		launcherSettings.value = await launcher.settings()
		return true
	} catch (error) {
		showError(error, 'Could not save')
		return false
	}
}
