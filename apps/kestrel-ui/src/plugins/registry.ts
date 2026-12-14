import { convertFileSrc } from '@tauri-apps/api/core'
import { computed, ref, watch } from 'vue'

import { launcher } from '@/engine/api'
import { prefs, setExtraThemes } from '@/prefs/store'
import { showError } from '@/stores/toasts'

import { parseManifest, type Permission, type PluginManifest, type PluginPage } from './manifest'

export interface LoadedPlugin {
	id: string
	folder: string
	manifest: PluginManifest | null
	error: string | null
}

export const installedPlugins = ref<LoadedPlugin[]>([])
export const pluginsLoading = ref(false)

export function isEnabled(plugin: LoadedPlugin): boolean {
	return plugin.manifest !== null && prefs.plugins[plugin.id]?.enabled === true
}

export function hasPermission(pluginId: string, permission: Permission): boolean {
	const grant = prefs.plugins[pluginId]
	return grant?.enabled === true && grant.permissions.includes(permission)
}

/** Enables a plugin, granting exactly the permissions its manifest asks for. */
export function enablePlugin(plugin: LoadedPlugin): void {
	if (!plugin.manifest) return
	prefs.plugins[plugin.id] = { enabled: true, permissions: [...plugin.manifest.permissions] }
}

export function disablePlugin(plugin: LoadedPlugin): void {
	prefs.plugins[plugin.id] = { enabled: false, permissions: [] }
}

export const enabledPlugins = computed(() => installedPlugins.value.filter(isEnabled))

export interface PluginPageRef extends PluginPage {
	/** `<plugin id>:<page id>`, used in the page's address. */
	key: string
	pluginId: string
	pluginName: string
	url: string
}

/**
 * A file inside a plugin folder as a URL the interface can load. The folder is encoded as one
 * piece the way Tauri expects, and the file's own path keeps real slashes, so relative links
 * inside a plugin page (`style.css`, `img/logo.png`) resolve inside the plugin folder.
 */
export function pluginFileUrl(plugin: LoadedPlugin, relative: string): string {
	const folder = plugin.folder.replace(/[\\/]+$/, '')
	return `${convertFileSrc(folder)}/${relative.split('/').map(encodeURIComponent).join('/')}`
}

export const pluginPages = computed<PluginPageRef[]>(() =>
	enabledPlugins.value.flatMap((plugin) =>
		(plugin.manifest?.pages ?? []).map((page) => ({
			...page,
			key: `${plugin.id}:${page.id}`,
			label: page.label,
			pluginId: plugin.id,
			pluginName: plugin.manifest?.name ?? plugin.id,
			url: pluginFileUrl(plugin, page.entry),
		})),
	),
)

export function findPluginPage(key: string): PluginPageRef | undefined {
	return pluginPages.value.find((page) => page.key === key)
}

/** Reads the plugins folder again. */
export async function refreshPlugins(): Promise<void> {
	pluginsLoading.value = true
	try {
		const list = await launcher.plugins()
		installedPlugins.value = list.map((entry) => {
			if (entry.error || entry.manifest === null) {
				return {
					id: entry.id,
					folder: entry.folder,
					manifest: null,
					error: entry.error ?? 'No manifest',
				}
			}
			const parsed = parseManifest(entry.id, entry.manifest)
			return 'manifest' in parsed
				? { id: entry.id, folder: entry.folder, manifest: parsed.manifest, error: null }
				: { id: entry.id, folder: entry.folder, manifest: null, error: parsed.error }
		})
	} catch (error) {
		showError(error, 'Could not read the plugins folder')
	} finally {
		pluginsLoading.value = false
	}
}

const styleCache = new Map<string, string>()

async function pluginCss(plugin: LoadedPlugin): Promise<string> {
	const url = pluginFileUrl(plugin, plugin.manifest!.css!)
	const cached = styleCache.get(url)
	if (cached !== undefined) return cached
	const response = await fetch(url)
	if (!response.ok) throw new Error(`${plugin.manifest!.css} could not be read`)
	const css = await response.text()
	styleCache.set(url, css)
	return css
}

/** Puts each enabled plugin's stylesheet on the page and removes the others. */
async function applyPluginStyles(): Promise<void> {
	const wanted = enabledPlugins.value.filter((plugin) => plugin.manifest?.css)
	const ids = new Set(wanted.map((plugin) => `kestrel-plugin-css-${plugin.id}`))
	for (const element of document.querySelectorAll<HTMLStyleElement>('style[data-kestrel-plugin]')) {
		if (!ids.has(element.id)) element.remove()
	}
	for (const plugin of wanted) {
		const id = `kestrel-plugin-css-${plugin.id}`
		try {
			const css = await pluginCss(plugin)
			let element = document.getElementById(id) as HTMLStyleElement | null
			if (!element) {
				element = document.createElement('style')
				element.id = id
				element.dataset.kestrelPlugin = plugin.id
				// Plugin styles come before the user's own CSS so the user always has the last word.
				const custom = document.getElementById('kestrel-custom-css')
				document.head.insertBefore(element, custom)
			}
			if (element.textContent !== css) element.textContent = css
		} catch (error) {
			showError(error, `${plugin.manifest?.name ?? plugin.id}: stylesheet failed`)
		}
	}
}

export function reloadPluginStyles(): Promise<void> {
	styleCache.clear()
	return applyPluginStyles()
}

export function connectPlugins(): void {
	watch(
		enabledPlugins,
		(list) => {
			setExtraThemes(list.flatMap((plugin) => plugin.manifest?.themes ?? []))
			void applyPluginStyles()
		},
		{ immediate: true },
	)
	void refreshPlugins()
}
