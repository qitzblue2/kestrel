<script setup lang="ts">
import { convertFileSrc } from '@tauri-apps/api/core'
import { open as openFile } from '@tauri-apps/plugin-dialog'
import { ArrowDownToLine, Box, FolderSearch, RefreshCw, Settings2 } from 'lucide-vue-next'
import { computed, onMounted, ref } from 'vue'

import { jobs, launcher, type ModrinthAppInstance, type ModrinthAppSettings } from '@/engine/api'
import { errorMessage } from '@/engine/ipc'
import { instanceList } from '@/stores/library'
import { showError, toast } from '@/stores/toasts'
import ImportGameOptions from '@/components/ImportGameOptions.vue'
import { KButton, KEmpty, KSetting, KSpinner } from '@/ui'

const LOADERS: Record<string, string> = {
	vanilla: 'Vanilla',
	fabric: 'Fabric',
	quilt: 'Quilt',
	forge: 'Forge',
	neoforge: 'NeoForge',
}

const path = ref<string | null>(null)
const loading = ref(true)
const problem = ref('')
const found = ref<ModrinthAppInstance[]>([])
const settings = ref<ModrinthAppSettings | null>(null)
const chosen = ref<Set<string>>(new Set())
const importing = ref(false)
const copyingSettings = ref(false)
const brokenIcons = ref<Set<string>>(new Set())

const kestrelNames = computed(() => new Set(instanceList.value.map((i) => i.name.toLowerCase())))
const chosenCount = computed(() => found.value.filter((i) => chosen.value.has(i.folder)).length)

const settingsLines = computed(() => {
	const s = settings.value
	if (!s) return []
	const lines: string[] = []
	if (s.memory_mb) lines.push(`Memory: ${s.memory_mb} MB`)
	if (s.resolution) lines.push(`Window: ${s.resolution[0]} × ${s.resolution[1]}`)
	if (s.force_fullscreen) lines.push('Fullscreen: on')
	if (s.extra_launch_args?.length) lines.push(`Java arguments: ${s.extra_launch_args.join(' ')}`)
	if (s.custom_env_vars?.length) lines.push(`${s.custom_env_vars.length} environment variables`)
	if (s.hook_pre_launch || s.hook_wrapper || s.hook_post_exit) lines.push('Launch hooks')
	return lines
})

async function scan(): Promise<void> {
	loading.value = true
	problem.value = ''
	found.value = []
	settings.value = null
	try {
		if (!path.value) path.value = await launcher.modrinthAppPath()
		if (!path.value) return
		const [instances, appSettings] = await Promise.all([
			launcher.modrinthAppInstances(path.value),
			launcher.modrinthAppSettings(path.value).catch(() => null),
		])
		found.value = instances
		settings.value = appSettings
		// Everything not already in Kestrel is ticked to start with.
		chosen.value = new Set(
			instances.filter((i) => !kestrelNames.value.has(i.name.toLowerCase())).map((i) => i.folder),
		)
	} catch (error) {
		problem.value = errorMessage(error)
	} finally {
		loading.value = false
	}
}

async function chooseFolder(): Promise<void> {
	const picked = await openFile({
		directory: true,
		title: "Choose the Modrinth App's data folder (it has app.db in it)",
	})
	if (typeof picked !== 'string') return
	path.value = picked
	await scan()
}

function toggle(folder: string): void {
	const next = new Set(chosen.value)
	if (next.has(folder)) next.delete(folder)
	else next.add(folder)
	chosen.value = next
}

function selectAll(on: boolean): void {
	chosen.value = new Set(on ? found.value.map((i) => i.folder) : [])
}

function icon(instance: ModrinthAppInstance): string | null {
	if (!instance.icon_path || brokenIcons.value.has(instance.folder)) return null
	return convertFileSrc(instance.icon_path)
}

function describe(instance: ModrinthAppInstance): string {
	const loader = LOADERS[instance.loader] ?? instance.loader
	return instance.loader === 'vanilla'
		? `Minecraft ${instance.game_version}`
		: `${loader} ${instance.game_version}`
}

async function importChosen(): Promise<void> {
	if (!path.value) return
	importing.value = true
	let started = 0
	for (const instance of found.value) {
		if (!chosen.value.has(instance.folder)) continue
		try {
			await jobs.importInstance('ModrinthApp', path.value, instance.folder)
			started++
		} catch (error) {
			showError(error, `Could not import ${instance.name}`)
		}
	}
	importing.value = false
	if (started) {
		toast({
			title: started === 1 ? 'Importing 1 instance' : `Importing ${started} instances`,
			text: 'They appear in your Library as soon as they are copied. Progress is in the downloads list.',
		})
		chosen.value = new Set()
	}
}

async function copySettings(): Promise<void> {
	if (!path.value) return
	copyingSettings.value = true
	try {
		const copied = await launcher.modrinthAppImportSettings(path.value)
		toast({
			title: 'Settings copied',
			text: copied.length ? copied.join(' · ') : 'Your Modrinth App settings were the defaults.',
		})
	} catch (error) {
		showError(error, 'Could not copy the settings')
	} finally {
		copyingSettings.value = false
	}
}

onMounted(scan)
</script>

<template>
	<div class="k-stack import">
		<p class="k-muted">
			Copies your instances from the Modrinth App into Kestrel: the Minecraft version and loader,
			mods, configs, your options and keybinds, worlds, resource packs and shaders. Nothing in the
			Modrinth App is changed or removed.
		</p>

		<div v-if="loading" class="k-row import__loading" role="status">
			<KSpinner /> Looking for the Modrinth App…
		</div>

		<template v-else-if="!path">
			<KEmpty
				:icon="FolderSearch"
				title="The Modrinth App was not found"
				text="If it is installed somewhere else, choose its data folder: the one with app.db in it."
			>
				<KButton variant="primary" @click="chooseFolder"><FolderSearch /> Choose folder…</KButton>
			</KEmpty>
		</template>

		<template v-else>
			<div class="k-row import__where">
				<span class="k-muted k-small k-grow k-truncate">From {{ path }}</span>
				<KButton size="sm" variant="ghost" @click="chooseFolder"
					><FolderSearch /> Other folder…</KButton
				>
				<KButton size="sm" variant="ghost" @click="scan"><RefreshCw /> Look again</KButton>
			</div>

			<p v-if="problem" class="import__problem" role="alert">{{ problem }}</p>

			<section class="k-stack" aria-labelledby="import-instances">
				<div class="k-row">
					<h2 id="import-instances" class="k-section-title k-grow">
						Instances ({{ found.length }})
					</h2>
					<template v-if="found.length">
						<KButton size="sm" variant="ghost" @click="selectAll(true)">Select all</KButton>
						<KButton size="sm" variant="ghost" @click="selectAll(false)">Select none</KButton>
					</template>
				</div>
				<p v-if="!found.length && !problem" class="k-muted">
					The Modrinth App has no instances to import.
				</p>
				<ul v-else class="import__list">
					<li v-for="instance in found" :key="instance.folder">
						<label class="k-card import__row" :class="{ 'is-on': chosen.has(instance.folder) }">
							<input
								type="checkbox"
								:checked="chosen.has(instance.folder)"
								@change="toggle(instance.folder)"
							/>
							<span class="import__icon">
								<img
									v-if="icon(instance)"
									:src="icon(instance)!"
									alt=""
									@error="brokenIcons = new Set([...brokenIcons, instance.folder])"
								/>
								<Box v-else aria-hidden="true" />
							</span>
							<span class="k-grow import__text">
								<strong class="k-truncate">{{ instance.name }}</strong>
								<span class="k-muted k-small">{{ describe(instance) }}</span>
							</span>
							<span v-if="kestrelNames.has(instance.name.toLowerCase())" class="import__tag k-small"
								>Already in Kestrel</span
							>
						</label>
					</li>
				</ul>
				<KButton
					v-if="found.length"
					variant="primary"
					class="import__go"
					:loading="importing"
					:disabled="!chosenCount"
					@click="importChosen"
					><ArrowDownToLine />
					{{ chosenCount === 1 ? 'Import 1 instance' : `Import ${chosenCount} instances` }}</KButton
				>
			</section>

			<ImportGameOptions v-if="found.length && path" :key="path" :path="path" :instances="found" />

			<section v-if="settings" class="k-stack" aria-labelledby="import-settings">
				<h2 id="import-settings" class="k-section-title">Launcher settings</h2>
				<KSetting
					title="Copy the Modrinth App's launcher settings"
					:description="
						settingsLines.length
							? settingsLines.join(' · ')
							: 'Its settings are the defaults, so there is little to copy.'
					"
				>
					<KButton :loading="copyingSettings" @click="copySettings"
						><Settings2 /> Copy settings</KButton
					>
				</KSetting>
			</section>
		</template>
	</div>
</template>

<style scoped>
.import__loading {
	gap: 10px;
}
.import__where {
	gap: 8px;
}
.import__problem {
	margin: 0;
	color: var(--k-danger);
}
.import__list {
	display: grid;
	gap: 8px;
	margin: 0;
	padding: 0;
	list-style: none;
}
.import__row {
	display: flex;
	align-items: center;
	gap: 12px;
	padding: 10px 14px;
	cursor: pointer;
	border: 1px solid transparent;
	transition: border-color var(--k-fast, 0.15s);
}
.import__row.is-on {
	border-color: var(--k-accent);
}
.import__row input {
	width: 18px;
	height: 18px;
	accent-color: var(--k-accent);
}
.import__icon {
	display: grid;
	place-items: center;
	width: 40px;
	height: 40px;
	flex-shrink: 0;
	overflow: hidden;
	border-radius: var(--k-radius-sm);
	background: var(--k-surface);
	color: var(--k-muted);
}
.import__icon img {
	width: 100%;
	height: 100%;
	object-fit: cover;
}
.import__icon svg {
	width: 20px;
	height: 20px;
}
.import__text {
	display: grid;
	gap: 2px;
	min-width: 0;
}
.import__tag {
	padding: 2px 8px;
	border-radius: var(--k-radius-xs);
	background: var(--k-surface);
	color: var(--k-muted);
}
.import__go {
	justify-self: start;
}
</style>
