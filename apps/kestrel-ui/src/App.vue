<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { engine } from '@/engine/api'
import { onEngineEvent, startEngine } from '@/engine/events'
import { errorMessage } from '@/engine/ipc'
import { loadPrefs, prefs } from '@/prefs/store'
import CreateInstanceModal from '@/components/CreateInstanceModal.vue'
import InstallModal from '@/components/InstallModal.vue'
import CommandPalette from '@/shell/CommandPalette.vue'
import KestrelMark from '@/shell/KestrelMark.vue'
import Sidebar from '@/shell/Sidebar.vue'
import TitleBar from '@/shell/TitleBar.vue'
import Toasts from '@/shell/Toasts.vue'
import AnnouncementBar from '@/shell/AnnouncementBar.vue'
import UpdateBar from '@/shell/UpdateBar.vue'
import { connectPlugins } from '@/plugins/registry'
import { connectAccounts } from '@/stores/accounts'
import { connectJobs } from '@/stores/jobs'
import { keepContentFresh, loadContent } from '@/stores/content'
import { launcherSettings, loadLauncherSettings } from '@/stores/launcher'
import { connectLibrary } from '@/stores/library'
import { connectQuietMode } from '@/stores/quiet'
import { watchForUpdates } from '@/stores/update'
import { KButton } from '@/ui'

const router = useRouter()
const state = ref<'starting' | 'ready' | 'failed'>('starting')
const failure = ref('')
const layoutClass = computed(() => `app--sidebar-${prefs.layout.sidebar}`)

async function showWindow(): Promise<void> {
	await engine.showWindow().catch((error) => console.error('Could not show the window', error))
}

async function boot(): Promise<void> {
	state.value = 'starting'
	try {
		await startEngine()
		await loadPrefs()
		await loadLauncherSettings()
		connectLibrary()
		connectJobs()
		connectAccounts()
		connectPlugins()
		connectQuietMode()
		void loadContent()
		keepContentFresh()
		watchForUpdates()
		onEngineEvent('process', (payload) => {
			if (payload.event.tag === 'launched' && launcherSettings.value?.open_logs_on_launch) {
				void router.push(`/instance/${encodeURIComponent(payload.instance_id)}/logs`)
			}
		})
		state.value = 'ready'
		if (router.currentRoute.value.path === '/' && prefs.layout.startPage !== '/') {
			void router.replace(prefs.layout.startPage)
		}
	} catch (error) {
		failure.value = errorMessage(error)
		state.value = 'failed'
	}
}

onMounted(async () => {
	await showWindow()
	await boot()
})
</script>

<template>
	<div class="k-backdrop" aria-hidden="true" />
	<div v-if="state !== 'ready'" class="app-start" data-tauri-drag-region>
		<KestrelMark :size="72" />
		<template v-if="state === 'starting'">
			<p class="k-muted" role="status">Starting Kestrel Launcher…</p>
		</template>
		<template v-else>
			<h2>Kestrel Launcher could not start</h2>
			<p class="app-start__error k-selectable">{{ failure }}</p>
			<KButton variant="primary" @click="boot">Try again</KButton>
		</template>
	</div>
	<div v-else class="app" :class="layoutClass">
		<TitleBar class="app__titlebar" />
		<Sidebar class="app__sidebar" />
		<main id="main" class="app__main">
			<AnnouncementBar class="app__bar" />
			<RouterView v-slot="{ Component, route }">
				<Transition name="page" mode="out-in">
					<component :is="Component" :key="route.path" />
				</Transition>
			</RouterView>
		</main>
		<Toasts />
		<UpdateBar />
		<CommandPalette />
		<CreateInstanceModal />
		<InstallModal />
	</div>
</template>

<style scoped>
.app__bar {
	max-width: calc(1400px - var(--k-pad) * 3);
	margin: calc(var(--k-pad) * 1.5) auto calc(var(--k-pad) * -0.5);
	width: calc(100% - var(--k-pad) * 3);
}
.app {
	display: grid;
	height: 100%;
	grid-template-rows: var(--k-titlebar-h) 1fr;
}
.app--sidebar-left {
	grid-template-columns: auto 1fr;
	grid-template-areas:
		'titlebar titlebar'
		'sidebar main';
}
.app--sidebar-right {
	grid-template-columns: 1fr auto;
	grid-template-areas:
		'titlebar titlebar'
		'main sidebar';
}
.app--sidebar-top {
	grid-template-rows: var(--k-titlebar-h) auto 1fr;
	grid-template-columns: 1fr;
	grid-template-areas:
		'titlebar'
		'sidebar'
		'main';
}
.app__titlebar {
	grid-area: titlebar;
}
.app__sidebar {
	grid-area: sidebar;
}
.app__main {
	grid-area: main;
	overflow-y: auto;
	overflow-x: hidden;
	min-width: 0;
	position: relative;
}
.app-start {
	height: 100%;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	gap: 14px;
	text-align: center;
	padding: 32px;
}
.app-start__error {
	max-width: 60ch;
	color: var(--k-muted);
	white-space: pre-wrap;
}
.page-enter-active {
	transition:
		opacity var(--k-medium) var(--k-ease),
		transform var(--k-medium) var(--k-ease);
}
.page-leave-active {
	transition:
		opacity 160ms ease-out,
		transform 160ms ease-out;
}
.page-enter-from {
	opacity: 0;
	transform: translateY(12px);
}
.page-leave-to {
	opacity: 0;
	transform: translateY(-4px);
}
</style>
