<script setup lang="ts">
import { open as openFile } from '@tauri-apps/plugin-dialog'
import { FolderSearch, ImagePlus, RotateCcw, Save, SlidersHorizontal } from 'lucide-vue-next'
import { computed, onMounted, reactive, ref, watch } from 'vue'

import KeyValueEditor from '@/components/KeyValueEditor.vue'
import { engineSettings, instances, java } from '@/engine/api'
import type { EngineSettings, GameSettingsPreset, Instance, InstanceEdit } from '@/engine/types'
import { joinArgs, splitArgs } from '@/lib/args'
import { launcherSettings, loadLauncherSettings } from '@/stores/launcher'
import { refreshInstances } from '@/stores/library'
import { showError, toast } from '@/stores/toasts'
import { KButton, KInput, KSelect, KSetting, KSlider, KToggle } from '@/ui'

const props = defineProps<{ instance: Instance }>()

const defaults = ref<EngineSettings | null>(null)
const maxMemory = ref(16384)

/** The form keeps each override with an "on" switch; off means the launcher default is used. */
const form = reactive({
	name: '',
	javaOn: false,
	javaPath: '',
	memoryOn: false,
	memory: 4096,
	argsOn: false,
	args: '',
	envOn: false,
	env: [] as [string, string][],
	windowOn: false,
	fullscreen: false,
	width: 1280,
	height: 720,
	hooksOn: false,
	preLaunch: '',
	wrapper: '',
	postExit: '',
})

function load(instance: Instance): void {
	form.name = instance.name
	form.javaOn = instance.java_path !== null
	form.javaPath = instance.java_path ?? ''
	form.memoryOn = instance.memory !== null
	form.memory = instance.memory?.maximum ?? defaults.value?.memory.maximum ?? 4096
	form.argsOn = instance.extra_launch_args !== null
	form.args = joinArgs(instance.extra_launch_args)
	form.envOn = instance.custom_env_vars !== null
	form.env = instance.custom_env_vars
		? instance.custom_env_vars.map((pair) => [...pair] as [string, string])
		: []
	form.windowOn = instance.force_fullscreen !== null || instance.game_resolution !== null
	form.fullscreen = instance.force_fullscreen ?? false
	form.width = instance.game_resolution?.[0] ?? defaults.value?.game_resolution[0] ?? 1280
	form.height = instance.game_resolution?.[1] ?? defaults.value?.game_resolution[1] ?? 720
	const hooks = instance.hooks ?? {}
	form.hooksOn = Boolean(hooks.pre_launch || hooks.wrapper || hooks.post_exit)
	form.preLaunch = hooks.pre_launch ?? ''
	form.wrapper = hooks.wrapper ?? ''
	form.postExit = hooks.post_exit ?? ''
}

onMounted(async () => {
	try {
		;[defaults.value, maxMemory.value] = await Promise.all([engineSettings.get(), java.maxMemory()])
		// The engine reports system memory in KiB.
		maxMemory.value = Math.max(1024, Math.floor(maxMemory.value / 1024) || 16384)
	} catch (error) {
		console.error(error)
	}
	if (!launcherSettings.value) await loadLauncherSettings()
	load(props.instance)
})
watch(
	() => props.instance.id,
	() => load(props.instance),
)

function edit(): InstanceEdit {
	const blank = (value: string) => (value.trim() ? value.trim() : null)
	return {
		name: form.name.trim() || props.instance.name,
		java_path: form.javaOn ? blank(form.javaPath) : null,
		memory: form.memoryOn ? { maximum: Math.round(form.memory) } : null,
		extra_launch_args: form.argsOn ? splitArgs(form.args) : null,
		custom_env_vars: form.envOn ? form.env.filter(([key]) => key.trim()) : null,
		force_fullscreen: form.windowOn ? form.fullscreen : null,
		game_resolution: form.windowOn ? [Math.round(form.width), Math.round(form.height)] : null,
		hooks: form.hooksOn
			? {
					pre_launch: blank(form.preLaunch),
					wrapper: blank(form.wrapper),
					post_exit: blank(form.postExit),
				}
			: { pre_launch: null, wrapper: null, post_exit: null },
	}
}

const saving = ref(false)
async function save(): Promise<void> {
	saving.value = true
	try {
		await instances.edit(props.instance.id, edit())
		await refreshInstances()
		toast({ title: 'Saved', tone: 'success' })
	} catch (error) {
		showError(error, 'Could not save')
	} finally {
		saving.value = false
	}
}

async function pickIcon(): Promise<void> {
	const picked = await openFile({
		multiple: false,
		filters: [{ name: 'Image', extensions: ['png', 'jpg', 'jpeg', 'webp', 'gif'] }],
	})
	if (typeof picked !== 'string') return
	await instances
		.setIcon(props.instance.id, picked)
		.catch((error) => showError(error, 'Could not change the icon'))
	await refreshInstances()
}

async function resetIcon(): Promise<void> {
	await instances
		.setIcon(props.instance.id, null)
		.catch((error) => showError(error, 'Could not reset the icon'))
	await refreshInstances()
}

async function pickJava(): Promise<void> {
	const picked = await openFile({ multiple: false })
	if (typeof picked !== 'string') return
	try {
		const found = await java.inspect(picked)
		form.javaPath = found.path
		toast({ title: `Java ${found.version}`, text: found.path, tone: 'success' })
	} catch (error) {
		showError(error, 'That is not a Java program')
	}
}

const presets = computed<GameSettingsPreset[]>(() => launcherSettings.value?.presets ?? [])
const presetId = ref('')

function applyPreset(): void {
	const preset = presets.value.find((item) => item.id === presetId.value)
	if (!preset) return
	if (preset.java_path !== null) Object.assign(form, { javaOn: true, javaPath: preset.java_path })
	if (preset.memory_max !== null) Object.assign(form, { memoryOn: true, memory: preset.memory_max })
	if (preset.extra_launch_args !== null)
		Object.assign(form, { argsOn: true, args: joinArgs(preset.extra_launch_args) })
	if (preset.custom_env_vars !== null)
		Object.assign(form, { envOn: true, env: preset.custom_env_vars.map((p) => [...p]) })
	if (preset.force_fullscreen !== null || preset.game_resolution !== null) {
		form.windowOn = true
		if (preset.force_fullscreen !== null) form.fullscreen = preset.force_fullscreen
		if (preset.game_resolution) [form.width, form.height] = preset.game_resolution
	}
	if (preset.hooks) {
		Object.assign(form, {
			hooksOn: true,
			preLaunch: preset.hooks.pre_launch ?? '',
			wrapper: preset.hooks.wrapper ?? '',
			postExit: preset.hooks.post_exit ?? '',
		})
	}
	toast({ title: `Applied ${preset.name}`, text: 'Save to keep these settings.' })
}
</script>

<template>
	<section class="k-stack">
		<div class="k-card">
			<KSetting title="Name">
				<KInput v-model="form.name" style="width: 280px" />
			</KSetting>
			<KSetting title="Icon">
				<KButton @click="pickIcon"><ImagePlus /> Choose…</KButton>
				<KButton v-if="instance.icon_path" variant="ghost" @click="resetIcon"
					><RotateCcw /> Reset</KButton
				>
			</KSetting>
			<KSetting
				v-if="presets.length"
				title="Apply a preset"
				description="Fills in the settings below from a preset. Nothing changes until you save."
			>
				<KSelect
					v-model="presetId"
					label="Preset"
					:options="[
						{ value: '', label: 'Choose a preset' },
						...presets.map((p) => ({ value: p.id, label: p.name })),
					]"
				/>
				<KButton :disabled="!presetId" @click="applyPreset"><SlidersHorizontal /> Apply</KButton>
			</KSetting>
		</div>

		<div class="k-card">
			<h2 class="k-section-title">Java and memory</h2>
			<KSetting
				title="Custom Java"
				description="Use a specific Java instead of the one the launcher picks."
			>
				<KToggle v-model="form.javaOn" label="Custom Java" />
			</KSetting>
			<KSetting v-if="form.javaOn" title="Java path" stacked>
				<div class="k-row">
					<KInput
						v-model="form.javaPath"
						class="k-grow"
						monospace
						placeholder="C:\Program Files\Java\bin\javaw.exe"
					/>
					<KButton @click="pickJava"><FolderSearch /> Browse…</KButton>
				</div>
			</KSetting>
			<KSetting
				title="Custom memory"
				:description="`Launcher default: ${defaults?.memory.maximum ?? '…'} MB`"
			>
				<KToggle v-model="form.memoryOn" label="Custom memory" />
			</KSetting>
			<KSetting v-if="form.memoryOn" title="Maximum memory" stacked>
				<KSlider
					v-model="form.memory"
					:min="512"
					:max="maxMemory"
					:step="256"
					unit=" MB"
					label="Maximum memory"
				/>
			</KSetting>
			<KSetting
				title="Custom launch arguments"
				description="Extra arguments for Java, such as -XX:+UseG1GC."
			>
				<KToggle v-model="form.argsOn" label="Custom launch arguments" />
			</KSetting>
			<KSetting v-if="form.argsOn" title="Arguments" stacked>
				<KInput v-model="form.args" monospace multiline :rows="2" placeholder="-XX:+UseG1GC" />
			</KSetting>
			<KSetting title="Custom environment variables">
				<KToggle v-model="form.envOn" label="Custom environment variables" />
			</KSetting>
			<KSetting v-if="form.envOn" title="Variables" stacked>
				<KeyValueEditor v-model="form.env" />
			</KSetting>
		</div>

		<div class="k-card">
			<h2 class="k-section-title">Window</h2>
			<KSetting title="Custom window size">
				<KToggle v-model="form.windowOn" label="Custom window size" />
			</KSetting>
			<template v-if="form.windowOn">
				<KSetting title="Fullscreen">
					<KToggle v-model="form.fullscreen" label="Fullscreen" />
				</KSetting>
				<KSetting
					title="Size"
					:description="form.fullscreen ? 'Used when you leave fullscreen.' : undefined"
				>
					<KInput v-model.number="form.width" type="number" :min="320" style="width: 110px" />
					<span class="k-muted">×</span>
					<KInput v-model.number="form.height" type="number" :min="240" style="width: 110px" />
				</KSetting>
			</template>
		</div>

		<div class="k-card">
			<h2 class="k-section-title">Launch hooks</h2>
			<KSetting
				title="Custom launch hooks"
				description="Commands that run before the game starts, wrap it, or run after it exits."
			>
				<KToggle v-model="form.hooksOn" label="Custom launch hooks" />
			</KSetting>
			<template v-if="form.hooksOn">
				<KSetting title="Before launch" stacked
					><KInput v-model="form.preLaunch" monospace
				/></KSetting>
				<KSetting title="Wrapper" stacked
					><KInput v-model="form.wrapper" monospace placeholder="e.g. prime-run"
				/></KSetting>
				<KSetting title="After exit" stacked><KInput v-model="form.postExit" monospace /></KSetting>
			</template>
		</div>

		<div class="save-bar">
			<KButton variant="ghost" @click="load(instance)"><RotateCcw /> Undo changes</KButton>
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
	gap: 8px;
	padding: 10px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius);
	background: var(--k-surface);
	box-shadow: var(--k-shadow);
}
</style>
