<script setup lang="ts">
import { confirm } from '@tauri-apps/plugin-dialog'
import { BookOpen, FolderOpen, Puzzle, RefreshCw, TriangleAlert } from 'lucide-vue-next'
import { onMounted } from 'vue'

import { launcher, system } from '@/engine/api'
import { PERMISSIONS } from '@/plugins/manifest'
import {
	disablePlugin,
	enablePlugin,
	installedPlugins,
	isEnabled,
	pluginsLoading,
	refreshPlugins,
	reloadPluginStyles,
	type LoadedPlugin,
} from '@/plugins/registry'
import { showError } from '@/stores/toasts'
import { KButton, KChip, KEmpty, KToggle } from '@/ui'

onMounted(refreshPlugins)

async function openFolder(): Promise<void> {
	try {
		await system.openPath(await launcher.pluginsFolder())
	} catch (error) {
		showError(error, 'Could not open the plugins folder')
	}
}

async function reload(): Promise<void> {
	await refreshPlugins()
	await reloadPluginStyles()
}

async function setEnabled(plugin: LoadedPlugin, enabled: boolean): Promise<void> {
	if (!enabled) return disablePlugin(plugin)
	const manifest = plugin.manifest!
	const asks = manifest.permissions.map((permission) => `• ${PERMISSIONS[permission]}`)
	const runs = manifest.pages.length > 0 || manifest.css !== null
	if (runs || asks.length) {
		const lines = [
			`Turn on ${manifest.name}?`,
			'',
			runs
				? 'It adds its own pages or styles to the launcher. Only turn on plugins you trust.'
				: '',
			asks.length ? `\nIt may:\n${asks.join('\n')}` : '',
		]
		const ok = await confirm(lines.filter(Boolean).join('\n'), {
			title: 'Turn on plugin',
			okLabel: 'Turn on',
		})
		if (!ok) return
	}
	enablePlugin(plugin)
}
</script>

<template>
	<div class="k-page">
		<header class="k-page-header">
			<h1>Plugins</h1>
			<div class="k-row">
				<KButton :loading="pluginsLoading" @click="reload"><RefreshCw /> Reload</KButton>
				<KButton variant="primary" @click="openFolder"><FolderOpen /> Open plugins folder</KButton>
			</div>
		</header>
		<p class="k-muted" style="margin: 0; max-width: 72ch">
			A plugin is a folder with a <code>manifest.json</code>. It can add themes, a stylesheet, and
			its own pages, which run in a sandbox and only reach the launcher through the permissions you
			allow. Put plugin folders in the plugins folder, then press Reload.
		</p>
		<KEmpty
			v-if="installedPlugins.length === 0 && !pluginsLoading"
			:icon="Puzzle"
			title="No plugins installed"
		>
			<KButton @click="openFolder"><FolderOpen /> Open plugins folder</KButton>
			<KButton to="/settings/about"><BookOpen /> How to make one</KButton>
		</KEmpty>
		<div v-else class="plugins">
			<article v-for="plugin in installedPlugins" :key="plugin.id" class="k-card plugin">
				<div class="k-row">
					<div class="k-grow" style="min-width: 0">
						<div class="k-row" style="gap: 8px">
							<h3 class="k-truncate">{{ plugin.manifest?.name ?? plugin.id }}</h3>
							<span v-if="plugin.manifest" class="k-faint k-small">{{
								plugin.manifest.version
							}}</span>
						</div>
						<div v-if="plugin.manifest?.author" class="k-faint k-small">
							by {{ plugin.manifest.author }}
						</div>
					</div>
					<KToggle
						v-if="plugin.manifest"
						:model-value="isEnabled(plugin)"
						:label="`Turn ${plugin.manifest.name} on or off`"
						@update:model-value="setEnabled(plugin, $event)"
					/>
				</div>
				<p v-if="plugin.error" class="plugin__error">
					<TriangleAlert class="icon" /> {{ plugin.error }}
				</p>
				<template v-else-if="plugin.manifest">
					<p v-if="plugin.manifest.description" class="k-muted" style="margin: 0">
						{{ plugin.manifest.description }}
					</p>
					<div class="k-row k-wrap" style="gap: 6px">
						<KChip v-if="plugin.manifest.themes.length" tone="accent"
							>{{ plugin.manifest.themes.length }} themes</KChip
						>
						<KChip v-if="plugin.manifest.css" tone="info">Stylesheet</KChip>
						<KChip v-for="page in plugin.manifest.pages" :key="page.id" tone="success"
							>Page: {{ page.label }}</KChip
						>
						<KChip
							v-for="permission in plugin.manifest.permissions"
							:key="permission"
							tone="warning"
							>{{ PERMISSIONS[permission] }}</KChip
						>
					</div>
				</template>
				<div class="k-faint k-small k-truncate k-selectable">{{ plugin.folder }}</div>
			</article>
		</div>
	</div>
</template>

<style scoped>
.plugins {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(360px, 1fr));
	gap: var(--k-gap);
}
.plugin {
	display: flex;
	flex-direction: column;
	gap: 10px;
}
.plugin__error {
	margin: 0;
	color: var(--k-danger);
}
.icon {
	width: 14px;
	height: 14px;
	vertical-align: -2px;
}
code {
	padding: 1px 5px;
	border-radius: var(--k-radius-xs);
	background: var(--k-raised);
}
</style>
