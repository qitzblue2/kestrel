<script setup lang="ts">
import { open as openFile } from '@tauri-apps/plugin-dialog'
import { ArrowDownToLine, FileArchive, ImagePlus, X } from 'lucide-vue-next'
import { convertFileSrc } from '@tauri-apps/api/core'
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { jobs, versions } from '@/engine/api'
import type { GameVersionCatalog, Loader, LoaderManifest } from '@/engine/types'
import {
	boostSupported,
	MENU_GAME_VERSIONS,
	allModSets,
	menuSupported,
	modSet,
	type ModSetId,
	queueExtras,
} from '@/lib/extras'
import { loaderName } from '@/lib/format'
import { showError, toast } from '@/stores/toasts'
import { content } from '@/stores/content'
import { createInstanceOpen } from '@/stores/ui'
import { KButton, KInput, KModal, KSegmented, KSelect, KToggle } from '@/ui'

const LOADERS: Loader[] = ['vanilla', 'fabric', 'quilt', 'forge', 'neoforge']

const name = ref('')
// Fabric by default: it runs the FPS mods and Kestrel Menu.
const loader = ref<Loader>('fabric')
const gameVersion = ref('')
const loaderVersion = ref('stable')
const showSnapshots = ref(false)
const iconPath = ref<string | null>(null)
const catalog = ref<GameVersionCatalog | null>(null)
const manifests = ref<Partial<Record<Loader, LoaderManifest>>>({})
const busy = ref(false)
const addMenu = ref(true)
const addBoost = ref(true)
const extraSets = ref<ModSetId[]>([])
const OTHER_SETS = computed(() => allModSets(content.value).filter((set) => set.id !== 'boost'))

function toggleSet(id: ModSetId): void {
	extraSets.value = extraSets.value.includes(id)
		? extraSets.value.filter((other) => other !== id)
		: [...extraSets.value, id]
}

watch(createInstanceOpen, async (open) => {
	if (!open) return
	name.value = ''
	iconPath.value = null
	loaderVersion.value = 'stable'
	try {
		catalog.value ??= await versions.game()
		gameVersion.value ||= catalog.value.latest.release
	} catch (error) {
		showError(error, 'Could not load Minecraft versions')
	}
})

watch(
	loader,
	async (value) => {
		loaderVersion.value = 'stable'
		if (value === 'vanilla' || manifests.value[value]) return
		try {
			manifests.value[value] = await versions.loader(value)
		} catch (error) {
			showError(error, `Could not load ${loaderName(value)} versions`)
		}
	},
	{ immediate: true },
)

const canAddMenu = computed(() => menuSupported(loader.value, gameVersion.value))
const canBoost = computed(() => boostSupported(loader.value))

const PLACEHOLDER = '${modrinth.gameVersion}'

/** Forge and NeoForge list loader versions per game version; Fabric and Quilt use one list for all. */
function loaderEntry(manifest: LoaderManifest | undefined, game: string) {
	if (!manifest) return undefined
	const exact = manifest.gameVersions.find((entry) => entry.id === game)
	if (exact?.loaders.length) return exact
	return manifest.gameVersions.find((entry) => entry.id === PLACEHOLDER)
}

const supportedGameVersions = computed(() => {
	if (!catalog.value) return []
	const manifest = manifests.value[loader.value]
	let supported: Set<string> | null = null
	if (loader.value !== 'vanilla' && manifest) {
		// Fabric and Quilt list every supported game version with one shared loader list.
		const shared = manifest.gameVersions.some((entry) => entry.id === PLACEHOLDER)
		supported = new Set(
			manifest.gameVersions
				.filter((entry) => entry.id !== PLACEHOLDER && (shared || entry.loaders.length > 0))
				.map((entry) => entry.id),
		)
	}
	return catalog.value.versions.filter(
		(version) =>
			(showSnapshots.value || version.type === 'release') &&
			(!supported || supported.has(version.id)),
	)
})

watch(supportedGameVersions, (list) => {
	if (list.length && !list.some((version) => version.id === gameVersion.value))
		gameVersion.value = list[0]!.id
})

const loaderVersionOptions = computed(() => {
	const entry = loaderEntry(manifests.value[loader.value], gameVersion.value)
	const list = entry?.loaders ?? []
	return [
		{ value: 'stable', label: 'Recommended' },
		{ value: 'latest', label: 'Newest' },
		...list
			.slice(0, 60)
			.map((item) => ({ value: item.id, label: item.stable ? item.id : `${item.id} (beta)` })),
	]
})

const placeholderName = computed(() =>
	loader.value === 'vanilla'
		? `Minecraft ${gameVersion.value}`
		: `${loaderName(loader.value)} ${gameVersion.value}`,
)

async function pickIcon(): Promise<void> {
	const picked = await openFile({
		multiple: false,
		filters: [{ name: 'Image', extensions: ['png', 'jpg', 'jpeg', 'webp', 'gif'] }],
	})
	if (typeof picked === 'string') iconPath.value = picked
}

async function create(): Promise<void> {
	if (!gameVersion.value) return
	busy.value = true
	try {
		const job = await jobs.createInstance({
			name: name.value.trim() || placeholderName.value,
			gameVersion: gameVersion.value,
			loader: loader.value,
			loaderVersion: loader.value === 'vanilla' ? null : loaderVersion.value,
			iconPath: iconPath.value,
		})
		queueExtras(job.job_id, {
			menu: canAddMenu.value && addMenu.value,
			boost: canBoost.value && addBoost.value,
			sets: canBoost.value ? extraSets.value : [],
		})
		toast({ title: 'Installing', text: name.value.trim() || placeholderName.value })
		createInstanceOpen.value = false
	} catch (error) {
		showError(error, 'Could not create the instance')
	} finally {
		busy.value = false
	}
}

const router = useRouter()

function importFromModrinth(): void {
	createInstanceOpen.value = false
	void router.push('/settings/import')
}

async function importPack(): Promise<void> {
	const picked = await openFile({
		multiple: false,
		filters: [{ name: 'Modpack', extensions: ['mrpack', 'zip'] }],
	})
	if (typeof picked !== 'string') return
	try {
		await jobs.installModpackFile(picked)
		toast({ title: 'Importing modpack', text: picked.split(/[\\/]/).pop() })
		createInstanceOpen.value = false
	} catch (error) {
		showError(error, 'Could not import the modpack')
	}
}
</script>

<template>
	<KModal v-model:open="createInstanceOpen" title="New instance" width="560px">
		<form class="k-stack" @submit.prevent="create">
			<div class="k-row">
				<button
					type="button"
					class="create__icon"
					:aria-label="iconPath ? 'Change icon' : 'Choose icon'"
					@click="pickIcon"
				>
					<img v-if="iconPath" :src="convertFileSrc(iconPath)" alt="" />
					<ImagePlus v-else aria-hidden="true" />
				</button>
				<div class="k-grow k-stack">
					<KInput v-model="name" label="Name" :placeholder="placeholderName" />
					<KButton v-if="iconPath" size="sm" variant="ghost" @click="iconPath = null"
						><X /> Remove icon</KButton
					>
				</div>
			</div>
			<div class="k-stack">
				<span class="k-section-title">Loader</span>
				<KSegmented
					v-model="loader"
					label="Loader"
					:options="LOADERS.map((value) => ({ value, label: loaderName(value) }))"
				/>
			</div>
			<div class="create__grid">
				<label class="k-stack">
					<span class="k-section-title">Minecraft version</span>
					<KSelect
						v-model="gameVersion"
						label="Minecraft version"
						:options="
							supportedGameVersions.map((version) => ({ value: version.id, label: version.id }))
						"
					/>
				</label>
				<label v-if="loader !== 'vanilla'" class="k-stack">
					<span class="k-section-title">{{ loaderName(loader) }} version</span>
					<KSelect
						v-model="loaderVersion"
						:label="`${loaderName(loader)} version`"
						:options="loaderVersionOptions"
					/>
				</label>
			</div>
			<div class="k-row">
				<KToggle v-model="showSnapshots" label="Show snapshots" />
				<span class="k-muted k-small">Show snapshots and old versions</span>
			</div>
			<div v-if="canBoost" class="create__extras">
				<label class="create__extra">
					<KToggle v-model="addBoost" label="Boost FPS" />
					<span>
						<strong>Boost FPS</strong>
						<span class="k-muted k-small"
							>{{ modSet('boost').text }} Adds Sodium, Lithium and more.</span
						>
					</span>
				</label>
				<label class="create__extra" :class="{ 'create__extra--off': !canAddMenu }">
					<KToggle v-model="addMenu" label="Kestrel Menu" :disabled="!canAddMenu" />
					<span>
						<strong>Kestrel Menu</strong>
						<span class="k-muted k-small">{{
							canAddMenu
								? 'An in-game menu for FPS, keystrokes, zoom and more. Press Right Shift to open it.'
								: `Works with Fabric on Minecraft ${MENU_GAME_VERSIONS.join(' and ')}.`
						}}</span>
					</span>
				</label>
				<div class="create__sets">
					<span class="k-muted k-small">Also add</span>
					<button
						v-for="set in OTHER_SETS"
						:key="set.id"
						type="button"
						class="create__set"
						:aria-pressed="extraSets.includes(set.id)"
						:title="set.text"
						@click="toggleSet(set.id)"
					>
						{{ set.name }}
						<span v-if="set.sponsor" class="create__sponsored">Sponsored</span>
					</button>
				</div>
			</div>
			<div class="create__footer">
				<KButton variant="ghost" @click="importPack"
					><FileArchive /> Import a modpack file…</KButton
				>
				<KButton variant="ghost" @click="importFromModrinth"
					><ArrowDownToLine /> From the Modrinth App…</KButton
				>
				<div class="k-grow" />
				<KButton @click="createInstanceOpen = false">Cancel</KButton>
				<KButton type="submit" variant="primary" :loading="busy" :disabled="!gameVersion"
					>Create</KButton
				>
			</div>
		</form>
	</KModal>
</template>

<style scoped>
.create__icon {
	display: grid;
	place-items: center;
	width: 88px;
	height: 88px;
	flex-shrink: 0;
	border: 1px dashed var(--k-border);
	border-radius: var(--k-radius);
	background: var(--k-raised);
	color: var(--k-muted);
	cursor: pointer;
	overflow: hidden;
}
.create__icon img {
	width: 100%;
	height: 100%;
	object-fit: cover;
}
.create__icon svg {
	width: 28px;
	height: 28px;
}
.create__grid {
	display: grid;
	grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
	gap: var(--k-gap);
}
.create__extras {
	display: grid;
	gap: 8px;
}
.create__extra {
	display: flex;
	align-items: center;
	gap: 12px;
	padding: 10px 12px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm, 10px);
	background: var(--k-raised);
}
.create__extra > span {
	display: grid;
	gap: 2px;
}
.create__sets {
	display: flex;
	flex-wrap: wrap;
	align-items: center;
	gap: 6px;
}
.create__set {
	padding: 5px 12px;
	border: 1px solid var(--k-border);
	border-radius: 999px;
	background: var(--k-raised);
	color: var(--k-text);
	font: inherit;
	font-size: 0.9em;
	cursor: pointer;
	transition:
		background var(--k-medium, 0.2s) var(--k-ease, ease),
		border-color var(--k-medium, 0.2s) var(--k-ease, ease),
		color var(--k-medium, 0.2s) var(--k-ease, ease);
}
.create__set[aria-pressed='true'] {
	border-color: var(--k-accent);
	background: var(--k-accent);
	color: var(--k-on-accent);
}
.create__extra--off {
	opacity: 0.6;
}
.create__footer {
	display: flex;
	align-items: center;
	gap: 8px;
	flex-wrap: wrap;
	padding-top: 8px;
}
.create__sponsored {
	margin-left: 0.35rem;
	padding: 0 0.3rem;
	border-radius: var(--k-radius-xs);
	background: var(--k-surface);
	color: var(--k-muted);
	font-size: 0.7rem;
}
</style>
