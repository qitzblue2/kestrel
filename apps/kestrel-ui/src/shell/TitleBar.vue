<script setup lang="ts">
import { getCurrentWindow } from '@tauri-apps/api/window'
import { platform } from '@tauri-apps/plugin-os'
import { ArrowLeft, ArrowRight, CircleStop, Copy, Minus, Search, Square, X } from 'lucide-vue-next'
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { flushPrefs } from '@/prefs/store'
import { findInstance, runningIds, stop } from '@/stores/library'

import JobsTray from './JobsTray.vue'
import KestrelMark from './KestrelMark.vue'
import { openPalette } from './palette'

const router = useRouter()
const isMac = ref(false)
const maximized = ref(false)
const win = getCurrentWindow()

const running = computed(() =>
	runningIds.value.map((id) => ({ id, name: findInstance(id)?.name ?? 'Minecraft' })),
)

onMounted(async () => {
	try {
		isMac.value = platform() === 'macos'
	} catch {
		isMac.value = false
	}
	maximized.value = await win.isMaximized().catch(() => false)
	await win.onResized(async () => {
		maximized.value = await win.isMaximized().catch(() => false)
	})
})

async function close(): Promise<void> {
	await flushPrefs().catch(() => undefined)
	await win.close()
}
</script>

<template>
	<header class="titlebar" :class="{ 'titlebar--mac': isMac }" data-tauri-drag-region>
		<div class="titlebar__brand" data-tauri-drag-region>
			<KestrelMark :size="24" />
			<span class="titlebar__name" data-tauri-drag-region>Kestrel</span>
		</div>
		<div class="titlebar__nav">
			<button
				type="button"
				class="titlebar__icon"
				aria-label="Back"
				title="Back"
				@click="router.back()"
			>
				<ArrowLeft />
			</button>
			<button
				type="button"
				class="titlebar__icon"
				aria-label="Forward"
				title="Forward"
				@click="router.forward()"
			>
				<ArrowRight />
			</button>
		</div>
		<button type="button" class="titlebar__search" @click="openPalette()">
			<Search aria-hidden="true" />
			<span>Search or jump to…</span>
			<kbd>Ctrl K</kbd>
		</button>
		<div class="titlebar__spacer" data-tauri-drag-region />
		<div class="titlebar__status">
			<button
				v-for="game in running"
				:key="game.id"
				type="button"
				class="titlebar__running"
				:title="`Stop ${game.name}`"
				@click="stop(game.id)"
			>
				<span class="titlebar__dot" aria-hidden="true" />
				{{ game.name }}
				<CircleStop class="titlebar__stop" aria-hidden="true" />
			</button>
			<JobsTray />
		</div>
		<div v-if="!isMac" class="titlebar__window">
			<button type="button" aria-label="Minimise" @click="win.minimize()"><Minus /></button>
			<button
				type="button"
				:aria-label="maximized ? 'Restore' : 'Maximise'"
				@click="win.toggleMaximize()"
			>
				<Copy v-if="maximized" class="titlebar__restore" />
				<Square v-else />
			</button>
			<button type="button" class="titlebar__close" aria-label="Close" @click="close"><X /></button>
		</div>
	</header>
</template>

<style scoped>
.titlebar {
	display: flex;
	align-items: center;
	gap: 8px;
	height: var(--k-titlebar-h);
	padding-left: 12px;
	background: color-mix(
		in srgb,
		var(--k-background) calc((1 - var(--k-glass)) * 100%),
		transparent
	);
	border-bottom: 1px solid color-mix(in srgb, var(--k-border) 60%, transparent);
}
.titlebar--mac {
	padding-left: 84px;
}
.titlebar__brand {
	display: flex;
	align-items: center;
	gap: 8px;
	padding-right: 6px;
}
.titlebar__name {
	font-weight: 800;
	font-size: 1.05em;
	letter-spacing: -0.01em;
}
.titlebar__nav {
	display: flex;
	gap: 2px;
}
.titlebar__icon,
.titlebar__window button {
	display: grid;
	place-items: center;
	border: 0;
	background: transparent;
	color: var(--k-muted);
	cursor: pointer;
}
.titlebar__icon {
	width: 30px;
	height: 30px;
	border-radius: 50%;
}
.titlebar__icon:hover {
	background: var(--k-raised);
	color: var(--k-text);
}
.titlebar svg {
	width: 16px;
	height: 16px;
}
.titlebar__search {
	display: flex;
	align-items: center;
	gap: 8px;
	width: min(360px, 32vw);
	height: 30px;
	margin-left: 8px;
	padding: 0 10px;
	border: 1px solid var(--k-border);
	border-radius: 999px;
	background: var(--k-card);
	color: var(--k-faint);
	cursor: pointer;
	text-align: left;
}
.titlebar__search span {
	flex: 1;
}
.titlebar__search:hover {
	color: var(--k-muted);
	border-color: var(--k-faint);
}
kbd {
	font-family: inherit;
	font-size: 0.75em;
	padding: 1px 6px;
	border-radius: 6px;
	background: var(--k-raised);
	color: var(--k-muted);
}
.titlebar__spacer {
	flex: 1;
	align-self: stretch;
}
.titlebar__status {
	display: flex;
	align-items: center;
	gap: 6px;
}
.titlebar__running {
	display: flex;
	align-items: center;
	gap: 7px;
	height: 28px;
	padding: 0 10px;
	border-radius: 999px;
	border: 1px solid color-mix(in srgb, var(--k-success) 40%, transparent);
	background: color-mix(in srgb, var(--k-success) 12%, transparent);
	color: var(--k-text);
	font-weight: 600;
	cursor: pointer;
	max-width: 220px;
}
.titlebar__dot {
	width: 8px;
	height: 8px;
	border-radius: 50%;
	background: var(--k-success);
	box-shadow: 0 0 0 3px color-mix(in srgb, var(--k-success) 25%, transparent);
}
.titlebar__stop {
	width: 12px !important;
	height: 12px !important;
	color: var(--k-muted);
}
.titlebar__running:hover .titlebar__stop {
	color: var(--k-danger);
}
.titlebar__window {
	display: flex;
	align-self: stretch;
}
.titlebar__window button {
	width: 46px;
	height: 100%;
}
.titlebar__window button:hover {
	background: var(--k-raised);
	color: var(--k-text);
}
.titlebar__window .titlebar__close:hover {
	background: #e81123;
	color: #fff;
}
.titlebar__restore {
	transform: scaleX(-1);
}
</style>
