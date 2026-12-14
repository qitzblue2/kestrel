<script setup lang="ts">
import { CornerDownLeft, Play, Settings2 } from 'lucide-vue-next'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch, type Component } from 'vue'
import { useRouter } from 'vue-router'

import { prefs } from '@/prefs/store'
import { SETTINGS_INDEX, SETTINGS_SECTIONS } from '@/pages/settings/sections'
import { pluginPages } from '@/plugins/registry'
import { instanceList, play } from '@/stores/library'
import { Puzzle } from 'lucide-vue-next'

import { NAV } from './nav'
import { closePalette, matchScore, paletteOpen } from './palette'

interface Entry {
	id: string
	label: string
	hint: string
	icon: Component
	run: () => void
	/** Extra words that find this entry but are not shown. */
	keywords?: string
}

const router = useRouter()
const query = ref('')
const selected = ref(0)
const input = ref<HTMLInputElement | null>(null)

const entries = computed<Entry[]>(() => {
	const go = (to: string) => () => void router.push(to)
	const list: Entry[] = prefs.layout.nav.map(({ id }) => ({
		id: `nav-${id}`,
		label: NAV[id].label,
		hint: 'Page',
		icon: NAV[id].icon,
		run: go(NAV[id].to),
	}))
	for (const section of SETTINGS_SECTIONS) {
		list.push({
			id: `settings-${section.id}`,
			label: `Settings: ${section.label}`,
			hint: 'Settings',
			icon: section.icon ?? Settings2,
			run: go(`/settings/${section.id}`),
		})
	}
	for (const entry of SETTINGS_INDEX) {
		const section = SETTINGS_SECTIONS.find((s) => s.id === entry.section)!
		list.push({
			id: `setting-${entry.label}`,
			label: entry.label,
			hint: `Settings: ${section.label}`,
			icon: section.icon,
			run: go(`/settings/${section.id}`),
			keywords: entry.words,
		})
	}
	for (const page of pluginPages.value) {
		list.push({
			id: `plugin-${page.id}`,
			label: page.label,
			hint: 'Plugin',
			icon: Puzzle,
			run: go(`/plugin/${page.id}`),
		})
	}
	for (const instance of instanceList.value) {
		list.push({
			id: `open-${instance.id}`,
			label: instance.name,
			hint: `${instance.loader} ${instance.game_version}`,
			icon: CornerDownLeft,
			run: go(`/instance/${encodeURIComponent(instance.id)}`),
		})
		if (instance.install_stage === 'installed') {
			list.push({
				id: `play-${instance.id}`,
				label: `Play ${instance.name}`,
				hint: 'Launch',
				icon: Play,
				run: () => void play(instance.id),
			})
		}
	}
	return list
})

const results = computed(() =>
	entries.value
		.map((entry) => ({
			entry,
			score: matchScore(`${entry.label} ${entry.hint} ${entry.keywords ?? ''}`, query.value),
		}))
		.filter((item) => item.score > 0)
		.sort((a, b) => b.score - a.score)
		.slice(0, 12)
		.map((item) => item.entry),
)

watch(results, () => (selected.value = 0))
watch(paletteOpen, async (open) => {
	if (!open) return
	query.value = ''
	await nextTick()
	input.value?.focus()
})

function run(entry: Entry | undefined): void {
	if (!entry) return
	closePalette()
	entry.run()
}

function onKey(event: KeyboardEvent): void {
	if (event.key === 'ArrowDown') {
		event.preventDefault()
		selected.value = Math.min(results.value.length - 1, selected.value + 1)
	} else if (event.key === 'ArrowUp') {
		event.preventDefault()
		selected.value = Math.max(0, selected.value - 1)
	} else if (event.key === 'Enter') {
		event.preventDefault()
		run(results.value[selected.value])
	} else if (event.key === 'Escape') {
		closePalette()
	}
}

function onGlobalKey(event: KeyboardEvent): void {
	if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
		event.preventDefault()
		paletteOpen.value = !paletteOpen.value
	}
}

onMounted(() => window.addEventListener('keydown', onGlobalKey))
onBeforeUnmount(() => window.removeEventListener('keydown', onGlobalKey))
</script>

<template>
	<div v-if="paletteOpen" class="palette" @mousedown.self="closePalette">
		<div class="palette__panel" role="dialog" aria-label="Search">
			<input
				ref="input"
				v-model="query"
				class="palette__input"
				placeholder="Type a page, setting or instance…"
				aria-label="Search"
				@keydown="onKey"
			/>
			<ul class="palette__list" role="listbox">
				<li
					v-for="(entry, index) in results"
					:key="entry.id"
					role="option"
					class="palette__item"
					:aria-selected="index === selected"
					@mousemove="selected = index"
					@click="run(entry)"
				>
					<component :is="entry.icon" aria-hidden="true" />
					<span class="k-grow k-truncate">{{ entry.label }}</span>
					<span class="k-faint k-small">{{ entry.hint }}</span>
				</li>
				<li v-if="results.length === 0" class="palette__none k-muted">
					Nothing matches “{{ query }}”.
				</li>
			</ul>
		</div>
	</div>
</template>

<style scoped>
.palette {
	position: fixed;
	inset: 0;
	z-index: 100;
	display: flex;
	justify-content: center;
	align-items: flex-start;
	padding-top: 12vh;
	background: rgb(0 0 0 / 0.45);
}
.palette__panel {
	width: min(620px, 92vw);
	background: var(--k-surface);
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius);
	box-shadow: var(--k-shadow);
	overflow: hidden;
	animation: k-rise var(--k-medium) var(--k-ease);
}
.palette__input {
	width: 100%;
	padding: 16px 18px;
	border: 0;
	border-bottom: 1px solid var(--k-border);
	background: transparent;
	font-size: 1.1em;
	outline: none;
}
.palette__list {
	list-style: none;
	margin: 0;
	padding: 6px;
	max-height: 50vh;
	overflow-y: auto;
}
.palette__item {
	display: flex;
	align-items: center;
	gap: 10px;
	padding: 9px 12px;
	border-radius: var(--k-radius-sm);
	cursor: pointer;
}
.palette__item[aria-selected='true'] {
	background: var(--k-accent-soft);
}
.palette__item svg {
	width: 16px;
	height: 16px;
	color: var(--k-muted);
}
.palette__none {
	padding: 14px;
}
</style>
