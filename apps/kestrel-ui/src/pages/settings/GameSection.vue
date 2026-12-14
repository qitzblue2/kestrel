<script setup lang="ts">
import { open as openFile } from '@tauri-apps/plugin-dialog'
import { CloudDownload, FolderSearch, Save, Search } from 'lucide-vue-next'
import { onMounted, reactive, ref } from 'vue'

import KeyValueEditor from '@/components/KeyValueEditor.vue'
import { engineSettings, java } from '@/engine/api'
import type { EngineSettings, JavaInstall } from '@/engine/types'
import { joinArgs, splitArgs } from '@/lib/args'
import { showError, toast } from '@/stores/toasts'
import { KButton, KInput, KSetting, KSlider, KSpinner, KToggle } from '@/ui'

const JAVA_MAJORS = [8, 17, 21, 25]

const settings = ref<EngineSettings | null>(null)
const maxMemory = ref(16384)
const args = ref('')
const javas = reactive<Record<number, JavaInstall | null>>({})
const javaBusy = ref<number | null>(null)
const saving = ref(false)

onMounted(async () => {
	try {
		const [loaded, memory, installs] = await Promise.all([
			engineSettings.get(),
			java.maxMemory(),
			java.installs(),
		])
		settings.value = loaded
		args.value = joinArgs(loaded.extra_launch_args)
		maxMemory.value = Math.max(1024, Math.floor(memory / 1024))
		for (const major of JAVA_MAJORS) javas[major] = installs[String(major)] ?? null
	} catch (error) {
		showError(error, 'Could not load game settings')
	}
})

async function save(): Promise<void> {
	if (!settings.value) return
	saving.value = true
	try {
		// Read the latest copy first so a change made elsewhere is not lost.
		const latest = await engineSettings.get()
		const s = settings.value
		await engineSettings.set({
			...latest,
			memory: { maximum: Math.round(s.memory.maximum) },
			game_resolution: [Math.round(s.game_resolution[0]), Math.round(s.game_resolution[1])],
			force_fullscreen: s.force_fullscreen,
			extra_launch_args: splitArgs(args.value),
			custom_env_vars: s.custom_env_vars.filter(([key]) => key.trim()),
			hooks: {
				pre_launch: s.hooks.pre_launch || null,
				wrapper: s.hooks.wrapper || null,
				post_exit: s.hooks.post_exit || null,
			},
			max_concurrent_downloads: Math.round(s.max_concurrent_downloads),
			discord_rpc: s.discord_rpc,
			// Kestrel never sends usage data; keep the engine's flag off too.
			telemetry: false,
		})
		toast({ title: 'Saved', tone: 'success' })
	} catch (error) {
		showError(error, 'Could not save')
	} finally {
		saving.value = false
	}
}

async function useJava(major: number, path: string): Promise<void> {
	const found = await java.inspect(path)
	if (found.parsed_version !== major) {
		toast({
			title: `That is Java ${found.parsed_version}`,
			text: `Choose a Java ${major} install for this slot.`,
			tone: 'warning',
		})
		return
	}
	await java.setInstall(found)
	javas[major] = found
	toast({ title: `Java ${major} set`, text: found.path, tone: 'success' })
}

async function detect(major: number): Promise<void> {
	javaBusy.value = major
	try {
		const list = await java.find(major)
		if (list[0]) await useJava(major, list[0].path)
		else
			toast({
				title: `No Java ${major} found`,
				text: 'Download it or browse for it.',
				tone: 'warning',
			})
	} catch (error) {
		showError(error, 'Could not search for Java')
	} finally {
		javaBusy.value = null
	}
}

async function download(major: number): Promise<void> {
	javaBusy.value = major
	try {
		const path = await java.autoInstall(major)
		await useJava(major, path)
	} catch (error) {
		showError(error, `Could not download Java ${major}`)
	} finally {
		javaBusy.value = null
	}
}

async function browse(major: number): Promise<void> {
	const picked = await openFile({ multiple: false })
	if (typeof picked !== 'string') return
	await useJava(major, picked).catch((error) => showError(error, 'That is not a Java program'))
}
</script>

<template>
	<div v-if="!settings" class="k-row" style="justify-content: center; padding: 48px">
		<KSpinner />
	</div>
	<section v-else class="k-stack">
		<p class="k-muted" style="margin: 0">
			These apply to every instance unless the instance sets its own.
		</p>
		<div class="k-card">
			<h3 class="k-section-title">Java</h3>
			<KSetting
				v-for="major in JAVA_MAJORS"
				:key="major"
				:title="`Java ${major}`"
				:description="
					javas[major]?.path ?? 'Not set: the launcher downloads it when a game needs it.'
				"
			>
				<KSpinner v-if="javaBusy === major" :size="16" />
				<KButton size="sm" :disabled="javaBusy !== null" @click="detect(major)"
					><Search /> Find</KButton
				>
				<KButton size="sm" :disabled="javaBusy !== null" @click="download(major)"
					><CloudDownload /> Download</KButton
				>
				<KButton size="sm" :disabled="javaBusy !== null" @click="browse(major)"
					><FolderSearch /> Browse…</KButton
				>
			</KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Memory and arguments</h3>
			<KSetting title="Maximum memory" stacked>
				<KSlider
					v-model="settings.memory.maximum"
					:min="512"
					:max="maxMemory"
					:step="256"
					unit=" MB"
					label="Maximum memory"
				/>
			</KSetting>
			<KSetting title="Launch arguments" stacked
				><KInput v-model="args" monospace placeholder="-XX:+UseG1GC"
			/></KSetting>
			<KSetting title="Environment variables" stacked
				><KeyValueEditor v-model="settings.custom_env_vars"
			/></KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Window</h3>
			<KSetting title="Fullscreen"
				><KToggle v-model="settings.force_fullscreen" label="Fullscreen"
			/></KSetting>
			<KSetting title="Window size">
				<KInput
					v-model.number="settings.game_resolution[0]"
					type="number"
					:min="320"
					style="width: 110px"
				/>
				<span class="k-muted">×</span>
				<KInput
					v-model.number="settings.game_resolution[1]"
					type="number"
					:min="240"
					style="width: 110px"
				/>
			</KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Launch hooks</h3>
			<KSetting title="Before launch" stacked
				><KInput v-model="settings.hooks.pre_launch as string" monospace
			/></KSetting>
			<KSetting title="Wrapper" stacked
				><KInput v-model="settings.hooks.wrapper as string" monospace
			/></KSetting>
			<KSetting title="After exit" stacked
				><KInput v-model="settings.hooks.post_exit as string" monospace
			/></KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Downloads and Discord</h3>
			<KSetting title="Downloads at once" stacked>
				<KSlider
					v-model="settings.max_concurrent_downloads"
					:min="1"
					:max="20"
					label="Downloads at once"
				/>
			</KSetting>
			<KSetting
				title="Discord status"
				description="Shows what you are playing on Discord. Needs a Discord app ID set when the launcher is built."
			>
				<KToggle v-model="settings.discord_rpc" label="Discord status" />
			</KSetting>
		</div>
		<div class="save-bar">
			<KButton variant="primary" :loading="saving" @click="save"><Save /> Save</KButton>
		</div>
	</section>
</template>

<style scoped>
.save-bar {
	position: sticky;
	bottom: 12px;
	display: flex;
	justify-content: flex-end;
	padding: 10px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius);
	background: var(--k-surface);
	box-shadow: var(--k-shadow);
}
</style>
