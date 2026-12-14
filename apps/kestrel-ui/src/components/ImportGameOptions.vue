<script setup lang="ts">
import { Gamepad2, Monitor, Server, Volume2 } from 'lucide-vue-next'
import { computed, ref, watch } from 'vue'

import {
	launcher,
	type ModrinthAppInstance,
	type ModrinthAppInstanceOptions,
	type OptionGroup,
} from '@/engine/api'
import { instanceList } from '@/stores/library'
import { showError, toast } from '@/stores/toasts'
import { KButton, KSelect, KToggle } from '@/ui'

const props = defineProps<{ path: string; instances: ModrinthAppInstance[] }>()

const source = ref(props.instances[0]?.folder ?? '')
const info = ref<ModrinthAppInstanceOptions | null>(null)
const loading = ref(false)
const picks = ref<Record<OptionGroup | 'servers', boolean>>({
	controls: true,
	video: true,
	sound: true,
	servers: true,
})
const targets = ref<Set<string>>(new Set(instanceList.value.map((i) => i.id)))
const copying = ref(false)

const GROUPS: {
	id: OptionGroup | 'servers'
	label: string
	text: string
	icon: typeof Gamepad2
}[] = [
	{
		id: 'controls',
		label: 'Controls',
		text: 'Keybinds, mouse sensitivity, toggle sprint and sneak',
		icon: Gamepad2,
	},
	{
		id: 'video',
		label: 'Video and game',
		text: 'Render distance, FOV, GUI scale, brightness, chat and more',
		icon: Monitor,
	},
	{
		id: 'sound',
		label: 'Sound',
		text: 'Volume for music, blocks, players and the rest',
		icon: Volume2,
	},
	{
		id: 'servers',
		label: 'Server list',
		text: 'Adds its saved servers; ones you already have are kept',
		icon: Server,
	},
]

function amount(id: OptionGroup | 'servers'): string {
	if (!info.value) return ''
	const n = id === 'servers' ? info.value.servers : info.value.counts[id]
	if (id === 'servers') return n === 1 ? '1 server' : `${n} servers`
	return n === 1 ? '1 setting' : `${n} settings`
}

function has(id: OptionGroup | 'servers'): boolean {
	if (!info.value) return false
	return (id === 'servers' ? info.value.servers : info.value.counts[id]) > 0
}

async function load(): Promise<void> {
	info.value = null
	if (!source.value) return
	loading.value = true
	try {
		info.value = await launcher.modrinthAppInstanceOptions(props.path, source.value)
	} catch (error) {
		showError(error, 'Could not read its settings')
	} finally {
		loading.value = false
	}
}
watch(source, load, { immediate: true })

const groups = computed(() =>
	(['controls', 'video', 'sound'] as OptionGroup[]).filter((g) => picks.value[g] && has(g)),
)
const copyServers = computed(() => picks.value.servers && has('servers'))
const chosenTargets = computed(() => instanceList.value.filter((i) => targets.value.has(i.id)))
const canCopy = computed(
	() =>
		!!info.value &&
		chosenTargets.value.length > 0 &&
		(groups.value.length > 0 || copyServers.value),
)

function toggleTarget(id: string): void {
	const next = new Set(targets.value)
	if (next.has(id)) next.delete(id)
	else next.add(id)
	targets.value = next
}

async function copy(): Promise<void> {
	if (!canCopy.value) return
	copying.value = true
	try {
		const result = await launcher.modrinthAppImportOptions(
			props.path,
			source.value,
			chosenTargets.value.map((i) => i.id),
			groups.value,
			copyServers.value,
		)
		const parts: string[] = []
		if (result.settings) parts.push(`${result.settings} settings`)
		if (result.servers) parts.push(result.servers === 1 ? '1 server' : `${result.servers} servers`)
		toast({
			title: result.instances
				? `Copied into ${result.instances === 1 ? '1 instance' : `${result.instances} instances`}`
				: 'Nothing needed changing',
			text: [
				parts.join(' and '),
				...result.skipped.map((s) => `Skipped: ${s}. Close it and copy again.`),
			]
				.filter(Boolean)
				.join(' · '),
			tone: result.skipped.length ? undefined : 'success',
		})
	} catch (error) {
		showError(error, 'Could not copy the settings')
	} finally {
		copying.value = false
	}
}
</script>

<template>
	<section class="k-stack" aria-labelledby="import-options">
		<h2 id="import-options" class="k-section-title">Minecraft settings</h2>
		<p class="k-muted k-small">
			Copies the settings you set inside Minecraft from one Modrinth App instance into your Kestrel
			instances. If you use “Sync game settings” in the Modrinth App, any instance has them.
		</p>

		<label class="k-stack">
			<span class="k-small k-muted">Copy from</span>
			<KSelect
				v-model="source"
				label="Modrinth App instance to copy from"
				:options="
					instances.map((i) => ({ value: i.folder, label: `${i.name} (${i.game_version})` }))
				"
			/>
		</label>

		<div class="options__groups">
			<label
				v-for="group in GROUPS"
				:key="group.id"
				class="k-card options__group"
				:class="{ 'is-off': info && !has(group.id) }"
			>
				<component :is="group.icon" class="options__icon" aria-hidden="true" />
				<span class="k-grow options__text">
					<strong>{{ group.label }}</strong>
					<span class="k-muted k-small">{{ group.text }}</span>
					<span class="k-faint k-small">{{
						loading
							? 'Reading…'
							: info && !has(group.id)
								? 'None in this instance'
								: amount(group.id)
					}}</span>
				</span>
				<KToggle
					v-model="picks[group.id]"
					:label="`Copy ${group.label}`"
					:disabled="!!info && !has(group.id)"
				/>
			</label>
		</div>

		<div class="k-stack">
			<div class="k-row">
				<span class="k-small k-muted k-grow">Copy into</span>
				<KButton size="sm" variant="ghost" @click="targets = new Set(instanceList.map((i) => i.id))"
					>All</KButton
				>
				<KButton size="sm" variant="ghost" @click="targets = new Set()">None</KButton>
			</div>
			<p v-if="!instanceList.length" class="k-muted k-small">
				You have no Kestrel instances yet. Import or make one first.
			</p>
			<div v-else class="options__targets">
				<button
					v-for="instance in instanceList"
					:key="instance.id"
					type="button"
					class="options__target"
					:aria-pressed="targets.has(instance.id)"
					@click="toggleTarget(instance.id)"
				>
					{{ instance.name }}
				</button>
			</div>
		</div>

		<KButton
			variant="primary"
			class="options__go"
			:disabled="!canCopy"
			:loading="copying"
			@click="copy"
		>
			Copy settings into
			{{ chosenTargets.length === 1 ? '1 instance' : `${chosenTargets.length} instances` }}
		</KButton>
		<p class="k-faint k-small">
			Only what you pick is changed. Close Minecraft first: running instances are skipped.
		</p>
	</section>
</template>

<style scoped>
.options__groups {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
	gap: 8px;
}
.options__group {
	display: flex;
	align-items: center;
	gap: 12px;
	padding: 12px 14px;
}
.options__group.is-off {
	opacity: 0.55;
}
.options__icon {
	width: 20px;
	height: 20px;
	color: var(--k-accent);
	flex: none;
}
.options__text {
	display: grid;
	gap: 2px;
	min-width: 0;
}
.options__targets {
	display: flex;
	flex-wrap: wrap;
	gap: 6px;
}
.options__target {
	padding: 6px 12px;
	border-radius: 999px;
	border: 1px solid var(--k-border);
	background: var(--k-surface);
	color: var(--k-muted);
	font: inherit;
	cursor: pointer;
}
.options__target[aria-pressed='true'] {
	border-color: var(--k-accent);
	background: var(--k-accent-soft);
	color: var(--k-text);
}
.options__go {
	justify-self: start;
}
</style>
