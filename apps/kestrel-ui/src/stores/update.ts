import { ref } from 'vue'

import { launcher, type LauncherUpdate } from '@/engine/api'
import { errorMessage } from '@/engine/ipc'

const CHECK_EVERY_MS = 3 * 60 * 60 * 1000

/** A newer launcher that can be installed, if one was found. */
export const update = ref<LauncherUpdate | null>(null)
export const installing = ref(false)
export const installError = ref('')
/** Closed for this session only; it comes back next time the launcher starts. */
export const hidden = ref(false)

async function check(): Promise<void> {
	try {
		update.value = await launcher.updateCheck()
	} catch (error) {
		console.warn('Could not look for a launcher update', error)
	}
}

/** Looks for a launcher update now and every few hours. */
export function watchForUpdates(): void {
	void check()
	window.setInterval(() => void check(), CHECK_EVERY_MS)
}

export async function installUpdate(): Promise<void> {
	installing.value = true
	installError.value = ''
	try {
		// The launcher closes and opens again on success.
		const started = await launcher.updateInstall()
		if (!started) update.value = null
	} catch (error) {
		installError.value = errorMessage(error)
	} finally {
		installing.value = false
	}
}
