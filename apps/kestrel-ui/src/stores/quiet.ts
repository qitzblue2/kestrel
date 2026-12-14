import { getCurrentWindow } from '@tauri-apps/api/window'
import { computed, watch } from 'vue'

import { prefs } from '@/prefs/store'

import { runningIds } from './library'

/** True while a game runs and "Quiet while playing" is on. */
export const quiet = computed(() => prefs.layout.quietWhilePlaying && runningIds.value.length > 0)

/**
 * While a game runs, the launcher gets out of the way: it minimises once when the game starts and
 * stops its animations, so the game has the graphics card to itself.
 */
export function connectQuietMode(): void {
	watch(quiet, (now, before) => {
		if (now) {
			document.documentElement.dataset.quiet = ''
			if (!before) {
				getCurrentWindow()
					.minimize()
					.catch((error) => console.warn('Could not minimise the launcher', error))
			}
		} else {
			delete document.documentElement.dataset.quiet
		}
	})
}
