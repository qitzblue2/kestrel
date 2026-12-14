<script setup lang="ts">
import { confirm } from '@tauri-apps/plugin-dialog'
import {
	Copy,
	EllipsisVertical,
	FolderOpen,
	Globe,
	Globe2,
	Images,
	Share2,
	Package,
	ScrollText,
	Settings,
	Trash2,
	Wrench,
	Hammer,
	Check,
	Gauge,
	SquareMenu,
} from 'lucide-vue-next'
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import InstanceIcon from '@/components/InstanceIcon.vue'
import ModSets from '@/components/ModSets.vue'
import PlayButton from '@/components/PlayButton.vue'
import { instances, jobs, system } from '@/engine/api'
import {
	addKestrelMenu,
	addModSet,
	boostSupported,
	menuSupported,
	modSet,
	type ModSetId,
	setInstalled,
} from '@/lib/extras'
import { formatDuration, formatRelative, instanceSummary } from '@/lib/format'
import {
	findInstance,
	isRunning,
	libraryLoaded,
	playTime,
	refreshInstances,
} from '@/stores/library'
import { showError, toast } from '@/stores/toasts'
import { KButton, KChip, KEmpty, KMenu, KSpinner, KTabs, type MenuItem } from '@/ui'

import ScreenshotGallery from '@/components/ScreenshotGallery.vue'
import HostModal from '@/components/HostModal.vue'
import ShareModal from '@/components/ShareModal.vue'
import { hostingSupported } from '@/lib/hosting'

import ContentTab from './ContentTab.vue'
import LogsTab from './LogsTab.vue'
import SettingsTab from './SettingsTab.vue'
import ToolsTab from './ToolsTab.vue'
import WorldsTab from './WorldsTab.vue'

type Tab = 'content' | 'worlds' | 'screenshots' | 'logs' | 'settings' | 'tools'
const TABS: Tab[] = ['content', 'worlds', 'screenshots', 'logs', 'settings', 'tools']

const props = defineProps<{ id: string; tab?: string }>()
const router = useRouter()
const instance = computed(() => findInstance(props.id))
const tab = computed<Tab>({
	get: () => (TABS.includes(props.tab as Tab) ? (props.tab as Tab) : 'content'),
	set: (value) => void router.replace(`/instance/${encodeURIComponent(props.id)}/${value}`),
})

onMounted(() => {
	if (!libraryLoaded.value) void refreshInstances()
})
watch(
	() => instance.value?.install_stage,
	(stage, before) => {
		if (before && before !== 'installed' && stage === 'installed')
			toast({ title: `${instance.value?.name} is ready`, tone: 'success' })
	},
)

const addingSet = ref<ModSetId | null>(null)
const addingMenu = ref(false)
const installedIds = ref(new Set<string>())

async function loadInstalled(): Promise<void> {
	installedIds.value = new Set(await instances.installedProjectIds(props.id).catch(() => []))
}
watch(
	() => [props.id, instance.value?.install_stage],
	() => void loadInstalled(),
	{ immediate: true },
)

const boosted = computed(() => setInstalled(modSet('boost'), installedIds.value, props.id))

async function addSet(id: ModSetId): Promise<void> {
	if (!instance.value || addingSet.value) return
	addingSet.value = id
	try {
		await addModSet(instance.value, id)
	} finally {
		addingSet.value = null
		await loadInstalled()
	}
}

async function addMenu(): Promise<void> {
	if (!instance.value) return
	addingMenu.value = true
	try {
		await addKestrelMenu(instance.value)
	} finally {
		addingMenu.value = false
	}
}

async function openFolder(): Promise<void> {
	try {
		await system.openPath(await instances.folder(props.id))
	} catch (error) {
		showError(error, 'Could not open the folder')
	}
}

async function remove(): Promise<void> {
	const name = instance.value?.name ?? 'this instance'
	const ok = await confirm(
		`Delete ${name}? Its worlds, mods and settings are removed from this computer.`,
		{
			title: 'Delete instance',
			kind: 'warning',
			okLabel: 'Delete',
		},
	)
	if (!ok) return
	try {
		await instances.remove(props.id)
		toast({ title: `Deleted ${name}` })
		await router.push('/library')
	} catch (error) {
		showError(error, 'Could not delete the instance')
	}
}

const sharing = ref(false)
const hosting = ref(false)

const menu = computed<MenuItem[]>(() => [
	{ label: 'Share…', icon: Share2, action: () => (sharing.value = true) },
	...(hostingSupported(instance.value?.loader ?? 'vanilla')
		? [{ label: 'Host for friends…', icon: Globe2, action: () => (hosting.value = true) }]
		: []),
	{ label: 'Open folder', icon: FolderOpen, action: () => void openFolder() },
	{
		label: 'Duplicate',
		icon: Copy,
		action: () =>
			void jobs
				.duplicate(props.id)
				.then(() => toast({ title: 'Duplicating', text: instance.value?.name }))
				.catch((error) => showError(error, 'Could not duplicate')),
	},
	{
		label: 'Repair',
		icon: Hammer,
		disabled: isRunning(props.id),
		action: () =>
			void jobs
				.repair(props.id)
				.then(() => toast({ title: 'Repairing', text: instance.value?.name }))
				.catch((error) => showError(error, 'Could not repair')),
	},
	{
		label: 'Delete',
		icon: Trash2,
		danger: true,
		disabled: isRunning(props.id),
		action: () => void remove(),
	},
])
</script>

<template>
	<div v-if="!instance" class="k-page">
		<div v-if="!libraryLoaded" class="k-row" style="justify-content: center; padding: 48px">
			<KSpinner />
		</div>
		<KEmpty v-else title="This instance no longer exists" text="It may have been deleted.">
			<KButton to="/library">Back to library</KButton>
		</KEmpty>
	</div>
	<div v-else class="k-page">
		<header class="instance-head">
			<InstanceIcon :instance="instance" :size="84" />
			<div class="k-grow k-stack" style="gap: 4px; min-width: 0">
				<h1 class="k-truncate">{{ instance.name }}</h1>
				<div class="k-row k-wrap" style="gap: 8px">
					<KChip>{{ instanceSummary(instance) }}</KChip>
					<KChip v-if="isRunning(instance.id)" tone="success">Running</KChip>
					<KChip v-if="instance.install_stage !== 'installed'" tone="warning">Installing</KChip>
					<KChip v-if="instance.link" tone="info">Modpack</KChip>
					<span class="k-faint k-small">
						Played {{ formatRelative(instance.last_played) }}
						<template v-if="playTime(instance) > 0">
							· {{ formatDuration(playTime(instance)) }} in total</template
						>
					</span>
				</div>
			</div>
			<div v-if="boostSupported(instance.loader)" class="instance-extras">
				<KButton v-if="boosted" size="lg" variant="success" disabled><Check /> FPS boosted</KButton>
				<KButton
					v-else
					size="lg"
					variant="primary"
					:loading="addingSet === 'boost'"
					:disabled="isRunning(instance.id) || addingSet !== null"
					title="Adds Sodium, Lithium and other mods that make the game run faster"
					@click="addSet('boost')"
					><Gauge /> Boost FPS</KButton
				>
				<KButton
					v-if="menuSupported(instance.loader, instance.game_version)"
					size="lg"
					:loading="addingMenu"
					:disabled="isRunning(instance.id)"
					title="Adds the in-game menu. Press Right Shift in a world to open it."
					@click="addMenu"
					><SquareMenu /> Add Kestrel Menu</KButton
				>
			</div>
			<KButton
				v-if="hostingSupported(instance.loader)"
				size="lg"
				title="Let friends anywhere join your world"
				@click="hosting = true"
				><Globe2 /> Host</KButton
			>
			<PlayButton :instance="instance" size="lg" />
			<KMenu :items="menu" label="More actions">
				<KButton icon-only label="More actions" size="lg"><EllipsisVertical /></KButton>
			</KMenu>
		</header>
		<ShareModal v-model:open="sharing" :instance="instance" />
		<HostModal
			v-model:open="hosting"
			:instance="instance"
			:installed="installedIds"
			@changed="loadInstalled"
		/>
		<KTabs
			v-model="tab"
			label="Instance sections"
			:tabs="[
				{ id: 'content', label: 'Content', icon: Package },
				{ id: 'worlds', label: 'Worlds', icon: Globe },
				{ id: 'screenshots', label: 'Screenshots', icon: Images },
				{ id: 'logs', label: 'Logs', icon: ScrollText },
				{ id: 'settings', label: 'Settings', icon: Settings },
				{ id: 'tools', label: 'Tools', icon: Wrench },
			]"
		/>
		<ModSets
			v-if="tab === 'content' && boostSupported(instance.loader)"
			:instance="instance"
			:installed="installedIds"
			:busy="addingSet"
			:disabled="isRunning(instance.id)"
			@add="addSet"
		/>
		<ContentTab v-if="tab === 'content'" :instance="instance" />
		<WorldsTab v-else-if="tab === 'worlds'" :instance="instance" />
		<ScreenshotGallery v-else-if="tab === 'screenshots'" :instance-id="instance.id" />
		<LogsTab v-else-if="tab === 'logs'" :instance="instance" />
		<SettingsTab v-else-if="tab === 'settings'" :instance="instance" />
		<ToolsTab v-else :instance="instance" />
	</div>
</template>

<style scoped>
.instance-extras {
	display: flex;
	gap: 8px;
	flex-wrap: wrap;
	justify-content: flex-end;
}
.instance-head {
	display: flex;
	align-items: center;
	gap: calc(var(--k-gap) * 1.25);
}
</style>
