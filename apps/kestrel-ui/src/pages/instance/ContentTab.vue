<script setup lang="ts">
import { open as openFile } from '@tauri-apps/plugin-dialog'
import {
	ArrowUpCircle,
	Compass,
	FilePlus2,
	Package,
	RefreshCw,
	Search,
	Trash2,
} from 'lucide-vue-next'
import { computed, ref, watch } from 'vue'

import { instances } from '@/engine/api'
import { onEngineEvent } from '@/engine/events'
import type { ContentItem, Instance, ProjectType } from '@/engine/types'
import { formatBytes } from '@/lib/format'
import { showError, toast } from '@/stores/toasts'
import { KButton, KChip, KEmpty, KInput, KSegmented, KSpinner, KToggle } from '@/ui'

const props = defineProps<{ instance: Instance }>()

const items = ref<ContentItem[]>([])
const loading = ref(true)
const query = ref('')
const kind = ref<ProjectType | 'all'>('all')
const busy = ref(new Set<string>())

const KIND_LABELS: Record<ProjectType, string> = {
	mod: 'Mods',
	resourcepack: 'Resource packs',
	shaderpack: 'Shaders',
	datapack: 'Data packs',
}
const BROWSE_TYPE: Record<ProjectType, string> = {
	mod: 'mod',
	resourcepack: 'resourcepack',
	shaderpack: 'shader',
	datapack: 'datapack',
}

async function load(): Promise<void> {
	try {
		items.value = await instances.content(props.instance.id)
	} catch (error) {
		showError(error, 'Could not list content')
	} finally {
		loading.value = false
	}
}

watch(
	() => props.instance.id,
	() => {
		loading.value = true
		void load()
	},
	{ immediate: true },
)

let timer: ReturnType<typeof setTimeout> | undefined
onEngineEvent('instance', (payload) => {
	if (payload.instance_id !== props.instance.id) return
	clearTimeout(timer)
	timer = setTimeout(() => void load(), 200)
})

const kinds = computed(() => {
	const present = new Set(items.value.map((item) => item.project_type))
	return [
		{ value: 'all' as const, label: `All ${items.value.length}` },
		...(Object.keys(KIND_LABELS) as ProjectType[])
			.filter((value) => present.has(value))
			.map((value) => ({ value, label: KIND_LABELS[value] })),
	]
})

const shown = computed(() => {
	const needle = query.value.trim().toLowerCase()
	return items.value
		.filter((item) => kind.value === 'all' || item.project_type === kind.value)
		.filter(
			(item) =>
				!needle || `${item.project?.title ?? ''} ${item.file_name}`.toLowerCase().includes(needle),
		)
		.sort((a, b) =>
			(a.project?.title ?? a.file_name).localeCompare(b.project?.title ?? b.file_name),
		)
})
const updates = computed(() => items.value.filter((item) => item.has_update))

async function withBusy(
	item: ContentItem,
	run: () => Promise<unknown>,
	failure: string,
): Promise<void> {
	busy.value.add(item.file_path)
	try {
		await run()
	} catch (error) {
		showError(error, failure)
	} finally {
		busy.value.delete(item.file_path)
		await load()
	}
}

const toggle = (item: ContentItem, enabled: boolean) =>
	withBusy(
		item,
		() => instances.setEnabled(props.instance.id, item.file_path, enabled),
		'Could not change it',
	)
const remove = (item: ContentItem) =>
	withBusy(
		item,
		() => instances.removeContent(props.instance.id, item.file_path),
		'Could not remove it',
	)
const update = (item: ContentItem) =>
	withBusy(
		item,
		() => instances.updateContent(props.instance.id, item.file_path),
		'Could not update it',
	)

async function updateAll(): Promise<void> {
	for (const item of updates.value) await update(item)
	toast({ title: 'Updates installed', tone: 'success' })
}

const checking = ref(false)
async function checkUpdates(): Promise<void> {
	checking.value = true
	try {
		await instances.refreshUpdates(props.instance.id)
		await load()
	} catch (error) {
		showError(error, 'Could not check for updates')
	} finally {
		checking.value = false
	}
}

async function addFiles(): Promise<void> {
	const picked = await openFile({
		multiple: true,
		filters: [{ name: 'Mods and packs', extensions: ['jar', 'zip', 'litemod'] }],
	})
	const files = Array.isArray(picked) ? picked : picked ? [picked] : []
	for (const file of files) {
		await instances
			.addFile(props.instance.id, file)
			.catch((error) => showError(error, `Could not add ${file}`))
	}
	if (files.length) await load()
}

const browseLink = computed(() => {
	const type = kind.value === 'all' ? 'mod' : BROWSE_TYPE[kind.value]
	return `/browse/${type}?instance=${encodeURIComponent(props.instance.id)}`
})
</script>

<template>
	<section class="k-stack">
		<div class="k-row k-wrap">
			<KInput
				v-model="query"
				class="k-grow"
				:icon="Search"
				placeholder="Search installed content"
			/>
			<KButton :loading="checking" @click="checkUpdates"><RefreshCw /> Check for updates</KButton>
			<KButton v-if="updates.length" variant="success" @click="updateAll"
				><ArrowUpCircle /> Update {{ updates.length }}</KButton
			>
			<KButton @click="addFiles"><FilePlus2 /> Add files</KButton>
			<KButton variant="primary" :to="browseLink" :disabled="instance.content_locked"
				><Compass /> Find more</KButton
			>
		</div>
		<KSegmented v-if="kinds.length > 2" v-model="kind" label="Content type" :options="kinds" />
		<div v-if="loading" class="k-row" style="justify-content: center; padding: 32px">
			<KSpinner />
		</div>
		<KEmpty
			v-else-if="items.length === 0"
			:icon="Package"
			title="Nothing installed yet"
			:text="
				instance.loader === 'vanilla'
					? 'Add resource packs, shaders or data packs.'
					: 'Add mods, resource packs or shaders.'
			"
		>
			<KButton variant="primary" :to="browseLink"><Compass /> Browse</KButton>
		</KEmpty>
		<KEmpty v-else-if="shown.length === 0" :icon="Search" title="Nothing matches" />
		<ul v-else class="content">
			<li
				v-for="item in shown"
				:key="item.file_path"
				class="content__item"
				:class="{ 'content__item--off': !item.enabled }"
			>
				<img
					v-if="item.project?.icon_url"
					:src="item.project.icon_url"
					alt=""
					class="content__icon"
				/>
				<span v-else class="content__icon content__icon--empty"
					><Package aria-hidden="true"
				/></span>
				<div class="k-grow" style="min-width: 0">
					<div class="k-row" style="gap: 8px">
						<RouterLink
							v-if="item.project"
							:to="`/project/${item.project.id}`"
							class="content__name k-truncate"
							>{{ item.project.title }}</RouterLink
						>
						<span v-else class="content__name k-truncate">{{ item.file_name }}</span>
						<KChip v-if="item.has_update" tone="success">Update</KChip>
					</div>
					<div class="k-faint k-small k-truncate">
						{{ item.version?.version_number ?? item.file_name }}
						<template v-if="item.owner"> · by {{ item.owner.name }}</template>
						· {{ formatBytes(item.size) }}
					</div>
				</div>
				<KSpinner v-if="busy.has(item.file_path)" :size="16" />
				<KButton
					v-if="item.has_update"
					size="sm"
					variant="ghost"
					icon-only
					label="Update"
					:disabled="item.locked"
					@click="update(item)"
					><ArrowUpCircle
				/></KButton>
				<KToggle
					:model-value="item.enabled"
					:label="item.enabled ? 'Turn off' : 'Turn on'"
					:disabled="item.locked || busy.has(item.file_path)"
					@update:model-value="toggle(item, $event)"
				/>
				<KButton
					size="sm"
					variant="ghost"
					icon-only
					label="Remove"
					:disabled="item.locked"
					@click="remove(item)"
					><Trash2
				/></KButton>
			</li>
		</ul>
	</section>
</template>

<style scoped>
.content {
	list-style: none;
	margin: 0;
	padding: 0;
	display: flex;
	flex-direction: column;
	gap: 4px;
}
.content__item {
	display: flex;
	align-items: center;
	gap: 12px;
	padding: 8px 12px;
	border-radius: var(--k-radius-sm);
	background: var(--k-card);
	border: 1px solid transparent;
}
.content__item:hover {
	border-color: var(--k-border);
}
.content__item--off .content__icon,
.content__item--off .content__name {
	opacity: 0.5;
}
.content__icon {
	width: 40px;
	height: 40px;
	border-radius: var(--k-radius-sm);
	object-fit: cover;
	flex-shrink: 0;
}
.content__icon--empty {
	display: grid;
	place-items: center;
	background: var(--k-raised);
	color: var(--k-faint);
}
.content__icon--empty svg {
	width: 18px;
	height: 18px;
}
.content__name {
	font-weight: 650;
	color: var(--k-text);
	text-decoration: none;
}
a.content__name:hover {
	text-decoration: underline;
}
</style>
