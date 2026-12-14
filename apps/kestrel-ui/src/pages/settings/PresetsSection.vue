<script setup lang="ts">
import { Plus, Save, SlidersHorizontal, Trash2 } from 'lucide-vue-next'
import { computed, onMounted, reactive, ref } from 'vue'

import KeyValueEditor from '@/components/KeyValueEditor.vue'
import type { GameSettingsPreset } from '@/engine/types'
import { joinArgs, splitArgs } from '@/lib/args'
import { launcherSettings, loadLauncherSettings, updateLauncherSettings } from '@/stores/launcher'
import { toast } from '@/stores/toasts'
import { KButton, KEmpty, KInput, KSetting, KToggle } from '@/ui'

onMounted(() => {
	if (!launcherSettings.value) void loadLauncherSettings()
})
const presets = computed(() => launcherSettings.value?.presets ?? [])
const selectedId = ref<string | null>(null)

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
})

function select(preset: GameSettingsPreset): void {
	selectedId.value = preset.id
	Object.assign(form, {
		name: preset.name,
		javaOn: preset.java_path !== null,
		javaPath: preset.java_path ?? '',
		memoryOn: preset.memory_max !== null,
		memory: preset.memory_max ?? 4096,
		argsOn: preset.extra_launch_args !== null,
		args: joinArgs(preset.extra_launch_args),
		envOn: preset.custom_env_vars !== null,
		env: (preset.custom_env_vars ?? []).map((pair) => [...pair]),
		windowOn: preset.game_resolution !== null || preset.force_fullscreen !== null,
		fullscreen: preset.force_fullscreen ?? false,
		width: preset.game_resolution?.[0] ?? 1280,
		height: preset.game_resolution?.[1] ?? 720,
	})
}

function toPreset(id: string): GameSettingsPreset {
	return {
		id,
		name: form.name.trim() || 'Preset',
		java_path: form.javaOn && form.javaPath.trim() ? form.javaPath.trim() : null,
		memory_max: form.memoryOn ? Math.round(form.memory) : null,
		extra_launch_args: form.argsOn ? splitArgs(form.args) : null,
		custom_env_vars: form.envOn ? form.env.filter(([key]) => key.trim()) : null,
		game_resolution: form.windowOn ? [Math.round(form.width), Math.round(form.height)] : null,
		force_fullscreen: form.windowOn ? form.fullscreen : null,
		hooks: null,
	}
}

async function create(): Promise<void> {
	const preset: GameSettingsPreset = {
		id: crypto.randomUUID(),
		name: `Preset ${presets.value.length + 1}`,
		java_path: null,
		memory_max: 4096,
		extra_launch_args: null,
		custom_env_vars: null,
		game_resolution: null,
		force_fullscreen: null,
		hooks: null,
	}
	if (await updateLauncherSettings({ presets: [...presets.value, preset] })) select(preset)
}

async function save(): Promise<void> {
	if (!selectedId.value) return
	const next = presets.value.map((p) => (p.id === selectedId.value ? toPreset(p.id) : p))
	if (await updateLauncherSettings({ presets: next }))
		toast({ title: 'Preset saved', tone: 'success' })
}

async function remove(): Promise<void> {
	if (!selectedId.value) return
	if (
		await updateLauncherSettings({
			presets: presets.value.filter((p) => p.id !== selectedId.value),
		})
	)
		selectedId.value = null
}
</script>

<template>
	<section class="k-stack">
		<p class="k-muted" style="margin: 0">
			A preset is a set of game settings you can apply to any instance from its Settings tab, such
			as "Low memory" or "Streaming".
		</p>
		<div class="presets">
			<div class="k-stack presets__list">
				<button
					v-for="preset in presets"
					:key="preset.id"
					type="button"
					class="presets__item"
					:aria-pressed="preset.id === selectedId"
					@click="select(preset)"
				>
					<SlidersHorizontal aria-hidden="true" /> {{ preset.name }}
				</button>
				<KButton @click="create"><Plus /> New preset</KButton>
			</div>
			<div v-if="selectedId" class="k-card k-grow">
				<KSetting title="Name"><KInput v-model="form.name" style="width: 240px" /></KSetting>
				<KSetting title="Java path"
					><KToggle v-model="form.javaOn" label="Set Java path"
				/></KSetting>
				<KSetting v-if="form.javaOn" title="Path" stacked
					><KInput v-model="form.javaPath" monospace
				/></KSetting>
				<KSetting title="Memory"><KToggle v-model="form.memoryOn" label="Set memory" /></KSetting>
				<KSetting v-if="form.memoryOn" title="Maximum memory (MB)"
					><KInput
						v-model.number="form.memory"
						type="number"
						:min="512"
						:step="256"
						style="width: 120px"
				/></KSetting>
				<KSetting title="Launch arguments"
					><KToggle v-model="form.argsOn" label="Set launch arguments"
				/></KSetting>
				<KSetting v-if="form.argsOn" title="Arguments" stacked
					><KInput v-model="form.args" monospace
				/></KSetting>
				<KSetting title="Environment variables"
					><KToggle v-model="form.envOn" label="Set environment variables"
				/></KSetting>
				<KSetting v-if="form.envOn" title="Variables" stacked
					><KeyValueEditor v-model="form.env"
				/></KSetting>
				<KSetting title="Window"><KToggle v-model="form.windowOn" label="Set window" /></KSetting>
				<template v-if="form.windowOn">
					<KSetting title="Fullscreen"
						><KToggle v-model="form.fullscreen" label="Fullscreen"
					/></KSetting>
					<KSetting title="Size">
						<KInput v-model.number="form.width" type="number" style="width: 110px" />
						<span class="k-muted">×</span>
						<KInput v-model.number="form.height" type="number" style="width: 110px" />
					</KSetting>
				</template>
				<div class="k-row" style="justify-content: flex-end; margin-top: 12px">
					<KButton variant="danger" @click="remove"><Trash2 /> Delete</KButton>
					<KButton variant="primary" @click="save"><Save /> Save</KButton>
				</div>
			</div>
			<KEmpty
				v-else
				class="k-grow"
				:icon="SlidersHorizontal"
				:title="presets.length ? 'Choose a preset to edit' : 'No presets yet'"
			/>
		</div>
	</section>
</template>

<style scoped>
.presets {
	display: flex;
	gap: var(--k-gap);
	align-items: flex-start;
}
.presets__list {
	width: 220px;
	flex-shrink: 0;
	gap: 4px;
}
.presets__item {
	display: flex;
	align-items: center;
	gap: 8px;
	height: 38px;
	padding: 0 12px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm);
	background: var(--k-card);
	color: var(--k-text);
	font: inherit;
	font-weight: 600;
	text-align: left;
	cursor: pointer;
}
.presets__item[aria-pressed='true'] {
	border-color: var(--k-accent);
	background: var(--k-accent-soft);
}
.presets__item svg {
	width: 16px;
	height: 16px;
	color: var(--k-muted);
}
</style>
