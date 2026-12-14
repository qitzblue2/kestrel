<script setup lang="ts">
import {
	Check,
	ChevronLeft,
	ChevronRight,
	Compass,
	Download,
	Plus,
	Search,
	X,
} from 'lucide-vue-next'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import ProjectRow from '@/components/ProjectRow.vue'
import { instances, modrinth, versions } from '@/engine/api'
import type { GameVersion, SearchHit } from '@/engine/types'
import { instanceSummary } from '@/lib/format'
import { fits, installInto, installModpack } from '@/lib/install'
import { findInstance } from '@/stores/library'
import { showError } from '@/stores/toasts'
import { openInstall, type InstallRequest } from '@/stores/ui'
import { KButton, KEmpty, KInput, KSelect, KSpinner, KTabs } from '@/ui'

const TYPES = [
	{ id: 'mod', label: 'Mods' },
	{ id: 'modpack', label: 'Modpacks' },
	{ id: 'resourcepack', label: 'Resource packs' },
	{ id: 'shader', label: 'Shaders' },
	{ id: 'datapack', label: 'Data packs' },
] as const
type BrowseType = (typeof TYPES)[number]['id']

const props = defineProps<{ type?: string }>()
const route = useRoute()
const router = useRouter()
const PAGE = 20

const type = computed<BrowseType>({
	get: () => (TYPES.some((t) => t.id === props.type) ? (props.type as BrowseType) : 'mod'),
	set: (value) => void router.replace({ path: `/browse/${value}`, query: route.query }),
})
const instance = computed(() => {
	const id = route.query.instance
	return typeof id === 'string' ? findInstance(id) : undefined
})

const query = ref('')
const loader = ref('')
const gameVersion = ref('')
const sort = ref('relevance')
const page = ref(0)
const hits = ref<SearchHit[]>([])
const total = ref(0)
const loading = ref(false)
const gameVersions = ref<GameVersion[]>([])
const added = ref(new Set<string>())

onMounted(async () => {
	gameVersions.value =
		(await versions.game().catch(() => null))?.versions.filter((v) => v.type === 'release') ?? []
})

// Projects already in the chosen instance show as Installed instead of Add.
watch(
	() => instance.value?.id,
	async (id) => {
		added.value = new Set()
		if (!id) return
		const ids = await instances.installedProjectIds(id).catch((): string[] => [])
		if (instance.value?.id === id) added.value = new Set(ids)
	},
	{ immediate: true },
)

watch(
	instance,
	(value) => {
		if (!value) return
		gameVersion.value = value.game_version
		loader.value = value.loader === 'vanilla' ? '' : value.loader
	},
	{ immediate: true },
)

function facets(): string {
	const groups: string[][] = [[`project_type:${type.value}`]]
	if (gameVersion.value) groups.push([`versions:${gameVersion.value}`])
	if (loader.value && (type.value === 'mod' || type.value === 'modpack'))
		groups.push([`categories:${loader.value}`])
	return JSON.stringify(groups)
}

let token = 0
async function search(): Promise<void> {
	const mine = ++token
	loading.value = true
	const params = new URLSearchParams({
		query: query.value.trim(),
		limit: String(PAGE),
		offset: String(page.value * PAGE),
		index: sort.value,
		facets: facets(),
	})
	try {
		const result = await modrinth.search(`?${params.toString()}`)
		if (mine !== token) return
		hits.value = result?.result.hits ?? []
		total.value = result?.result.total_hits ?? 0
	} catch (error) {
		if (mine === token) showError(error, 'Search failed')
	} finally {
		if (mine === token) loading.value = false
	}
}

let debounce: ReturnType<typeof setTimeout> | undefined
watch(query, () => {
	clearTimeout(debounce)
	debounce = setTimeout(() => {
		page.value = 0
		void search()
	}, 300)
})
watch([type, loader, gameVersion, sort], () => {
	page.value = 0
	void search()
})
watch(page, () => void search())
onMounted(search)

const pages = computed(() => Math.max(1, Math.ceil(Math.min(total.value, 10_000) / PAGE)))

function request(hit: SearchHit): InstallRequest {
	return {
		projectId: hit.project_id,
		title: hit.title,
		iconUrl: hit.icon_url || null,
		projectType: hit.project_type,
		versionId: null,
		gameVersions: hit.versions,
		loaders: hit.display_categories.filter((c) =>
			['fabric', 'forge', 'quilt', 'neoforge'].includes(c),
		),
	}
}

const installing = ref<string | null>(null)
async function install(hit: SearchHit): Promise<void> {
	if (hit.project_type === 'modpack') {
		installing.value = hit.project_id
		await installModpack(request(hit))
		installing.value = null
		return
	}
	if (!instance.value) return openInstall(request(hit))
	installing.value = hit.project_id
	if (await installInto(request(hit), instance.value))
		added.value = new Set([...added.value, hit.project_id])
	installing.value = null
}
</script>

<template>
	<div class="k-page">
		<header class="k-page-header">
			<h1>Browse</h1>
			<div v-if="instance" class="target">
				<span class="k-muted">Adding to</span>
				<RouterLink :to="`/instance/${encodeURIComponent(instance.id)}`" style="font-weight: 700">{{
					instance.name
				}}</RouterLink>
				<span class="k-faint k-small">{{ instanceSummary(instance) }}</span>
				<KButton
					size="sm"
					variant="ghost"
					icon-only
					label="Stop adding to this instance"
					@click="router.replace({ path: route.path })"
					><X
				/></KButton>
			</div>
		</header>
		<KTabs v-model="type" label="Content type" :tabs="TYPES.map((t) => ({ ...t }))" />
		<div class="k-row k-wrap">
			<KInput
				v-model="query"
				class="k-grow"
				:icon="Search"
				:placeholder="`Search ${TYPES.find((t) => t.id === type)!.label.toLowerCase()}`"
			/>
			<KSelect
				v-if="type === 'mod' || type === 'modpack'"
				v-model="loader"
				label="Loader"
				:options="[
					{ value: '', label: 'Any loader' },
					{ value: 'fabric', label: 'Fabric' },
					{ value: 'quilt', label: 'Quilt' },
					{ value: 'forge', label: 'Forge' },
					{ value: 'neoforge', label: 'NeoForge' },
				]"
			/>
			<KSelect
				v-model="gameVersion"
				label="Game version"
				:options="[
					{ value: '', label: 'Any version' },
					...gameVersions.map((v) => ({ value: v.id, label: v.id })),
				]"
			/>
			<KSelect
				v-model="sort"
				label="Sort by"
				:options="[
					{ value: 'relevance', label: 'Relevance' },
					{ value: 'downloads', label: 'Downloads' },
					{ value: 'follows', label: 'Follows' },
					{ value: 'newest', label: 'Newest' },
					{ value: 'updated', label: 'Recently updated' },
				]"
			/>
		</div>
		<div
			v-if="loading && hits.length === 0"
			class="k-row"
			style="justify-content: center; padding: 48px"
		>
			<KSpinner />
		</div>
		<KEmpty
			v-else-if="hits.length === 0"
			:icon="Compass"
			title="Nothing found"
			text="Try other words or fewer filters."
		/>
		<div v-else class="k-stack" :style="{ opacity: loading ? 0.6 : 1 }">
			<ProjectRow
				v-for="hit in hits"
				:key="hit.project_id"
				:to="`/project/${hit.project_id}${instance ? `?instance=${encodeURIComponent(instance.id)}` : ''}`"
				:title="hit.title"
				:author="hit.author"
				:description="hit.description"
				:icon-url="hit.icon_url || null"
				:downloads="hit.downloads"
				:follows="hit.follows"
				:updated="hit.date_modified"
				:tags="hit.display_categories"
			>
				<KButton v-if="added.has(hit.project_id)" disabled><Check /> Installed</KButton>
				<KButton
					v-else
					variant="primary"
					:loading="installing === hit.project_id"
					:disabled="!!instance && !fits(request(hit), instance)"
					:title="
						instance && !fits(request(hit), instance)
							? 'Does not support this instance\'s version or loader'
							: undefined
					"
					@click="install(hit)"
				>
					<Download v-if="hit.project_type === 'modpack'" /><Plus v-else />
					{{ hit.project_type === 'modpack' ? 'Install' : instance ? 'Add' : 'Add to…' }}
				</KButton>
			</ProjectRow>
			<div class="k-row" style="justify-content: center">
				<KButton icon-only label="Previous page" :disabled="page === 0" @click="page--"
					><ChevronLeft
				/></KButton>
				<span class="k-muted k-tabular">Page {{ page + 1 }} of {{ pages }}</span>
				<KButton icon-only label="Next page" :disabled="page + 1 >= pages" @click="page++"
					><ChevronRight
				/></KButton>
			</div>
		</div>
	</div>
</template>

<style scoped>
.target {
	display: flex;
	align-items: center;
	gap: 8px;
	padding: 6px 6px 6px 14px;
	border-radius: 999px;
	background: var(--k-accent-soft);
}
.target a {
	color: var(--k-text);
}
</style>
