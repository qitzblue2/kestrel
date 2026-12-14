<script setup lang="ts">
import { LayoutGrid, List, Plus, Search, Upload } from 'lucide-vue-next'
import { computed, ref } from 'vue'

import InstanceCard from '@/components/InstanceCard.vue'
import type { Loader } from '@/engine/types'
import { loaderName } from '@/lib/format'
import { prefs } from '@/prefs/store'
import { instanceList, libraryLoaded, playTime } from '@/stores/library'
import { openCreateInstance } from '@/stores/ui'
import { KButton, KEmpty, KInput, KSegmented, KSelect, KSpinner } from '@/ui'

type Sort = 'recent' | 'name' | 'version' | 'playtime' | 'created'

const query = ref('')
const loader = ref<Loader | 'all'>('all')
const sort = ref<Sort>('recent')

const loaders = computed(() => {
	const used = new Set(instanceList.value.map((instance) => instance.loader))
	return [
		{ value: 'all' as const, label: 'All loaders' },
		...[...used].map((value) => ({ value, label: loaderName(value) })),
	]
})

function compareVersions(a: string, b: string): number {
	return b.localeCompare(a, undefined, { numeric: true })
}

const shown = computed(() => {
	const needle = query.value.trim().toLowerCase()
	const list = instanceList.value.filter(
		(instance) =>
			(loader.value === 'all' || instance.loader === loader.value) &&
			(!needle ||
				`${instance.name} ${instance.game_version} ${instance.loader}`
					.toLowerCase()
					.includes(needle)),
	)
	const sorters: Record<Sort, (a: (typeof list)[number], b: (typeof list)[number]) => number> = {
		recent: (a, b) => (b.last_played ?? b.created).localeCompare(a.last_played ?? a.created),
		name: (a, b) => a.name.localeCompare(b.name),
		version: (a, b) => compareVersions(a.game_version, b.game_version),
		playtime: (a, b) => playTime(b) - playTime(a),
		created: (a, b) => b.created.localeCompare(a.created),
	}
	return list.sort(sorters[sort.value])
})

const gridMin = computed(
	() => ({ small: '190px', medium: '230px', large: '280px' })[prefs.layout.cardSize],
)
</script>

<template>
	<div class="k-page">
		<header class="k-page-header">
			<h1>Library</h1>
			<div class="k-row">
				<KButton variant="ghost" to="/browse/modpack"><Upload /> Get a modpack</KButton>
				<KButton variant="primary" @click="openCreateInstance"><Plus /> New instance</KButton>
			</div>
		</header>
		<div class="k-row k-wrap">
			<KInput v-model="query" class="k-grow" :icon="Search" placeholder="Search your instances" />
			<KSelect v-model="loader" label="Loader" :options="loaders" />
			<KSelect
				v-model="sort"
				label="Sort by"
				:options="[
					{ value: 'recent', label: 'Recently played' },
					{ value: 'name', label: 'Name' },
					{ value: 'version', label: 'Game version' },
					{ value: 'playtime', label: 'Play time' },
					{ value: 'created', label: 'Newest' },
				]"
			/>
			<KSegmented
				v-model="prefs.layout.libraryView"
				label="View"
				icon-only
				:options="[
					{ value: 'grid', label: 'Grid', icon: LayoutGrid },
					{ value: 'list', label: 'List', icon: List },
				]"
			/>
		</div>
		<div v-if="!libraryLoaded" class="k-row" style="justify-content: center; padding: 48px">
			<KSpinner />
		</div>
		<KEmpty
			v-else-if="instanceList.length === 0"
			:icon="LayoutGrid"
			title="No instances yet"
			text="An instance is a Minecraft install with its own version, mods and settings."
		>
			<KButton variant="primary" @click="openCreateInstance"><Plus /> New instance</KButton>
			<KButton to="/browse/modpack">Browse modpacks</KButton>
		</KEmpty>
		<KEmpty
			v-else-if="shown.length === 0"
			:icon="Search"
			title="Nothing matches"
			text="Try another search or loader."
		/>
		<div
			v-else
			:class="prefs.layout.libraryView === 'grid' ? 'library-grid' : 'k-stack'"
			:style="{ '--min': gridMin }"
		>
			<InstanceCard
				v-for="instance in shown"
				:key="instance.id"
				:instance="instance"
				:view="prefs.layout.libraryView"
			/>
		</div>
	</div>
</template>

<style scoped>
.library-grid {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(var(--min), 1fr));
	gap: var(--k-gap);
}
.k-stack {
	gap: 6px;
}
</style>
