<script setup lang="ts">
import { Bug, CircleCheck, CircleX, Play, Square } from 'lucide-vue-next'
import { onMounted, ref, watch } from 'vue'

import { launcher } from '@/engine/api'
import type { BisectStatus, Instance } from '@/engine/types'
import { isRunning, play } from '@/stores/library'
import { showError, toast } from '@/stores/toasts'
import { KButton, KChip, KProgress } from '@/ui'

const props = defineProps<{ instance: Instance }>()
const status = ref<BisectStatus | null>(null)
const busy = ref(false)

async function load(): Promise<void> {
	try {
		status.value = await launcher.bisectStatus(props.instance.id)
	} catch (error) {
		showError(error, 'Could not read the mod finder')
	}
}
onMounted(load)
watch(() => props.instance.id, load)

async function run(action: () => Promise<BisectStatus | void>): Promise<void> {
	busy.value = true
	try {
		const result = await action()
		status.value = result ?? null
		if (!result) await load()
	} catch (error) {
		showError(error)
	} finally {
		busy.value = false
	}
}

const start = () => run(() => launcher.bisectStart(props.instance.id))
const answer = (stillBroken: boolean) =>
	run(() => launcher.bisectAnswer(props.instance.id, stillBroken))
async function finish(keepCulpritDisabled: boolean): Promise<void> {
	await run(() => launcher.bisectStop(props.instance.id, keepCulpritDisabled))
	toast({
		title: 'Mod finder finished',
		text: 'Your mods are back the way they were.',
		tone: 'success',
	})
}
</script>

<template>
	<section class="k-stack">
		<div class="k-card k-stack">
			<div class="k-row">
				<Bug class="tool-icon" aria-hidden="true" />
				<div class="k-grow">
					<h2>Find a broken mod</h2>
					<p class="k-muted">
						Turns off half your mods at a time. Start the game after each step and say whether the
						problem is still there; a few rounds find the mod causing it.
					</p>
				</div>
			</div>

			<template v-if="!status">
				<div>
					<KButton
						variant="primary"
						:loading="busy"
						:disabled="isRunning(instance.id)"
						@click="start"
						>Start</KButton
					>
				</div>
			</template>

			<template v-else-if="status.culprit">
				<div class="result">
					<CircleCheck aria-hidden="true" />
					<div class="k-grow">
						<div style="font-weight: 700">Found it: {{ status.culprit.name }}</div>
						<div class="k-muted k-small k-selectable">{{ status.culprit.path }}</div>
					</div>
				</div>
				<div class="k-row k-wrap">
					<KButton variant="primary" :loading="busy" @click="finish(true)"
						>Keep it turned off and finish</KButton
					>
					<KButton :loading="busy" @click="finish(false)">Turn everything back on</KButton>
				</div>
			</template>

			<template v-else-if="status.stuck">
				<p class="k-muted">
					The problem happens even with every suspect turned off, so it is likely not caused by one
					mod alone.
				</p>
				<div><KButton :loading="busy" @click="finish(false)">Turn all mods back on</KButton></div>
			</template>

			<template v-else>
				<div class="k-row k-wrap" style="gap: 8px">
					<KChip tone="accent">Round {{ status.round }}</KChip>
					<KChip>{{ status.suspects.length }} suspects left</KChip>
					<KChip>About {{ status.rounds_left }} rounds to go</KChip>
				</div>
				<KProgress
					:value="status.total_mods - status.suspects.length"
					:max="Math.max(1, status.total_mods - 1)"
					label="Progress"
				/>
				<p>
					{{ status.disabled.length }} mods are turned off for this round. Start the game and check
					whether the problem still happens.
				</p>
				<div class="k-row k-wrap">
					<KButton :disabled="isRunning(instance.id)" @click="play(instance.id)"
						><Play /> Start the game</KButton
					>
					<div class="k-grow" />
					<KButton
						variant="danger"
						:loading="busy"
						:disabled="isRunning(instance.id)"
						@click="answer(true)"
						><CircleX /> Still broken</KButton
					>
					<KButton
						variant="success"
						:loading="busy"
						:disabled="isRunning(instance.id)"
						@click="answer(false)"
						><CircleCheck /> Works now</KButton
					>
				</div>
				<div>
					<KButton variant="ghost" size="sm" :disabled="busy" @click="finish(false)"
						><Square /> Stop and turn all mods back on</KButton
					>
				</div>
			</template>
		</div>
	</section>
</template>

<style scoped>
.tool-icon {
	width: 32px;
	height: 32px;
	color: var(--k-accent);
	align-self: flex-start;
}
.result {
	display: flex;
	align-items: center;
	gap: 12px;
	padding: 12px;
	border-radius: var(--k-radius-sm);
	background: color-mix(in srgb, var(--k-success) 14%, transparent);
}
.result svg {
	width: 24px;
	height: 24px;
	color: var(--k-success);
}
</style>
