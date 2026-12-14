import { computed, reactive, shallowRef, watch } from 'vue'

import { launcher } from '@/engine/api'
import type { KestrelSettings } from '@/engine/types'

import { applyCustomCss, applyTheme, setAnimations } from './apply'
import { BUILT_IN_THEMES, findTheme, sanitizePrefs, type Theme, type UiPrefs } from './model'

const SAVE_DELAY_MS = 400

export const prefs = reactive<UiPrefs>(sanitizePrefs(null))
/** Themes enabled plugins add. They are not saved with the preferences. */
const extraThemes = shallowRef<Theme[]>([])
export const allThemes = computed<Theme[]>(() => [
	...BUILT_IN_THEMES,
	...prefs.customThemes,
	...extraThemes.value,
])
export const activeTheme = computed<Theme>(
	() => allThemes.value.find((theme) => theme.id === prefs.themeId) ?? findTheme(prefs),
)

export function setExtraThemes(themes: Theme[]): void {
	extraThemes.value = themes
}

let loaded = false
let saveTimer: ReturnType<typeof setTimeout> | undefined
let saving: Promise<void> = Promise.resolve()

/** Writes preferences into the launcher settings without touching its other fields. */
async function persist(): Promise<void> {
	const current: KestrelSettings = await launcher.settings()
	await launcher.saveSettings({ ...current, ui: JSON.parse(JSON.stringify(prefs)) })
}

function scheduleSave(): void {
	if (!loaded) return
	clearTimeout(saveTimer)
	saveTimer = setTimeout(() => {
		saving = saving
			.then(persist)
			.catch((error) => console.error('Saving preferences failed', error))
	}, SAVE_DELAY_MS)
}

/** Saves now instead of after the short delay, for example before the window closes. */
export function flushPrefs(): Promise<void> {
	if (saveTimer) {
		clearTimeout(saveTimer)
		saveTimer = undefined
		saving = saving.then(persist)
	}
	return saving
}

function applyAll(): void {
	applyTheme(activeTheme.value)
	applyCustomCss(prefs.customCss, prefs.customCssEnabled)
	setAnimations(prefs.layout.animations)
}

/** Loads saved preferences and starts applying and saving them. */
export async function loadPrefs(): Promise<void> {
	try {
		const settings = await launcher.settings()
		Object.assign(prefs, sanitizePrefs(settings.ui))
	} catch (error) {
		console.error('Loading preferences failed; using defaults', error)
	}
	applyAll()
	watch(
		prefs,
		() => {
			applyAll()
			scheduleSave()
		},
		{ deep: true },
	)
	// A plugin theme may only appear once plugins load, so apply again when the list changes.
	watch(activeTheme, () => applyTheme(activeTheme.value))
	loaded = true
}

/** Replaces every preference, for importing or resetting. */
export function replacePrefs(next: unknown): void {
	Object.assign(prefs, sanitizePrefs(next))
}
