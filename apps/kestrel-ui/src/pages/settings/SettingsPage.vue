<script setup lang="ts">
import { ChevronLeft, ChevronRight, Search } from 'lucide-vue-next'
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'

import { KInput } from '@/ui'

import AboutSection from './AboutSection.vue'
import AccountsSection from './AccountsSection.vue'
import AppearanceSection from './AppearanceSection.vue'
import CssSection from './CssSection.vue'
import GameSection from './GameSection.vue'
import ImportSection from './ImportSection.vue'
import LauncherSection from './LauncherSection.vue'
import LayoutSection from './LayoutSection.vue'
import PluginsSection from './PluginsSection.vue'
import PresetsSection from './PresetsSection.vue'
import { searchSettings, SETTINGS_SECTIONS, type SettingsSectionId } from './sections'

const props = defineProps<{ section?: string }>()
const router = useRouter()

/** No section means the settings home, with a tile for each section and a search box. */
const current = computed<SettingsSectionId | null>(() =>
	SETTINGS_SECTIONS.some((s) => s.id === props.section)
		? (props.section as SettingsSectionId)
		: null,
)
const query = ref('')
const results = computed(() => searchSettings(query.value))

function open(section: SettingsSectionId): void {
	query.value = ''
	void router.push(`/settings/${section}`)
}

function sectionOf(id: SettingsSectionId) {
	return SETTINGS_SECTIONS.find((s) => s.id === id)!
}
const COMPONENTS = {
	appearance: AppearanceSection,
	layout: LayoutSection,
	css: CssSection,
	plugins: PluginsSection,
	game: GameSection,
	presets: PresetsSection,
	import: ImportSection,
	launcher: LauncherSection,
	accounts: AccountsSection,
	about: AboutSection,
}
</script>

<template>
	<div v-if="!current" class="k-page settings-home">
		<header class="settings-home__head">
			<h1>Settings</h1>
			<p class="k-muted">What do you want to change? Pick a box, or type a word.</p>
			<KInput
				v-model="query"
				:icon="Search"
				label="Search settings"
				placeholder="Try “dark mode”, “memory” or “plugins”"
			/>
		</header>
		<div v-if="query.trim()" class="settings-home__results" role="list">
			<button
				v-for="result in results"
				:key="result.label"
				type="button"
				role="listitem"
				class="settings-home__result k-card"
				@click="open(result.section)"
			>
				<span
					class="settings-home__badge settings-home__badge--small"
					:style="{ '--tile': sectionOf(result.section).color }"
				>
					<component :is="sectionOf(result.section).icon" aria-hidden="true" />
				</span>
				<span class="k-grow">
					<strong>{{ result.label }}</strong>
					<span class="k-muted k-small"> in {{ sectionOf(result.section).label }}</span>
				</span>
				<ChevronRight aria-hidden="true" />
			</button>
			<p v-if="results.length === 0" class="k-muted">Nothing found. Try another word.</p>
		</div>
		<div v-else class="settings-home__tiles">
			<button
				v-for="item in SETTINGS_SECTIONS"
				:key="item.id"
				type="button"
				class="settings-home__tile k-card"
				:style="{ '--tile': item.color }"
				@click="open(item.id)"
			>
				<span class="settings-home__badge"><component :is="item.icon" aria-hidden="true" /></span>
				<strong>{{ item.label }}</strong>
				<span class="k-muted k-small">{{ item.description }}</span>
			</button>
		</div>
	</div>
	<div v-else class="k-page settings">
		<nav class="settings__nav" aria-label="Settings sections">
			<button type="button" class="settings__back" @click="router.push('/settings')">
				<ChevronLeft aria-hidden="true" /> All settings
			</button>
			<h1 class="settings__title">Settings</h1>
			<button
				v-for="item in SETTINGS_SECTIONS"
				:key="item.id"
				type="button"
				class="settings__link"
				:aria-current="current === item.id ? 'page' : undefined"
				@click="router.replace(`/settings/${item.id}`)"
			>
				<component :is="item.icon" aria-hidden="true" />
				{{ item.label }}
			</button>
		</nav>
		<div class="settings__body">
			<h2 class="settings__heading">
				{{ sectionOf(current).label }}
			</h2>
			<component :is="COMPONENTS[current]" />
		</div>
	</div>
</template>

<style scoped>
.settings-home {
	max-width: 1100px;
}
.settings-home__head {
	display: grid;
	gap: 10px;
	max-width: 640px;
}
.settings-home__head p {
	margin: 0;
	font-size: 1.1em;
}
.settings-home__tiles {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
	gap: var(--k-gap);
}
.settings-home__tile {
	display: grid;
	justify-items: start;
	align-content: start;
	gap: 8px;
	min-height: 150px;
	color: inherit;
	font: inherit;
	text-align: left;
	cursor: pointer;
	transition:
		transform var(--k-medium) var(--k-ease),
		border-color var(--k-medium) var(--k-ease),
		box-shadow var(--k-medium) var(--k-ease);
}
.settings-home__tile strong {
	font-size: 1.15em;
}
.settings-home__tile:hover,
.settings-home__tile:focus-visible {
	transform: translateY(-3px);
	border-color: color-mix(in srgb, var(--tile) 60%, var(--k-border));
	box-shadow: var(--k-shadow);
}
.settings-home__badge {
	display: grid;
	place-items: center;
	width: 48px;
	height: 48px;
	border-radius: 14px;
	background: color-mix(in srgb, var(--tile) 20%, transparent);
	color: var(--tile);
}
.settings-home__badge svg {
	width: 26px;
	height: 26px;
}
.settings-home__badge--small {
	width: 36px;
	height: 36px;
	border-radius: 10px;
}
.settings-home__badge--small svg {
	width: 20px;
	height: 20px;
}
.settings-home__results {
	display: grid;
	gap: 8px;
	max-width: 640px;
}
.settings-home__result {
	display: flex;
	align-items: center;
	gap: 12px;
	color: inherit;
	font: inherit;
	text-align: left;
	cursor: pointer;
	transition: border-color var(--k-fast) var(--k-ease);
}
.settings-home__result:hover {
	border-color: var(--k-accent);
}
.settings__back {
	display: flex;
	align-items: center;
	gap: 6px;
	height: 34px;
	padding: 0 10px;
	margin-bottom: 6px;
	border: 0;
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
	color: var(--k-text);
	font: inherit;
	font-weight: 600;
	cursor: pointer;
}
.settings__back svg {
	width: 18px;
	height: 18px;
}
.settings {
	flex-direction: row;
	align-items: flex-start;
	max-width: 1200px;
}
.settings__nav {
	position: sticky;
	top: calc(var(--k-pad) * 1.5);
	display: flex;
	flex-direction: column;
	gap: 2px;
	width: 210px;
	flex-shrink: 0;
}
.settings__title {
	margin-bottom: 12px;
}
.settings__link {
	display: flex;
	align-items: center;
	gap: 10px;
	height: 38px;
	padding: 0 12px;
	border: 0;
	border-radius: var(--k-radius-sm);
	background: transparent;
	color: var(--k-muted);
	font: inherit;
	font-weight: 600;
	text-align: left;
	cursor: pointer;
}
.settings__link:hover {
	background: var(--k-raised);
	color: var(--k-text);
}
.settings__link[aria-current='page'] {
	background: var(--k-accent-soft);
	color: var(--k-accent);
}
.settings__link svg {
	width: 18px;
	height: 18px;
}
.settings__body {
	flex: 1;
	min-width: 0;
	display: flex;
	flex-direction: column;
	gap: var(--k-gap);
}
.settings__heading {
	font-size: 1.5em;
	margin-top: 4px;
}
@media (max-width: 820px) {
	.settings {
		flex-direction: column;
	}
	.settings__nav {
		position: static;
		flex-direction: row;
		flex-wrap: wrap;
		width: auto;
	}
	.settings__title {
		width: 100%;
	}
}
</style>
