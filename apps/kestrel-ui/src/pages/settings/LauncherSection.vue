<script setup lang="ts">
import { onMounted, ref } from 'vue'

import { engineSettings, launcher, type PowerSource } from '@/engine/api'
import type { EngineSettings, GameGpu, GamePriority, KestrelSettings } from '@/engine/types'
import { launcherSettings, loadLauncherSettings, updateLauncherSettings } from '@/stores/launcher'
import { showError } from '@/stores/toasts'
import { KSegmented, KSetting, KToggle } from '@/ui'

const engine = ref<EngineSettings | null>(null)
const power = ref<PowerSource | null>(null)
const priorities: { value: GamePriority; label: string }[] = [
	{ value: 'high', label: 'Most FPS' },
	{ value: 'above_normal', label: 'Balanced' },
	{ value: 'normal', label: 'Normal' },
]
const gpus: { value: GameGpu; label: string }[] = [
	{ value: 'fast', label: 'Fastest card' },
	{ value: 'saving', label: 'Power saving' },
	{ value: 'windows', label: 'Let Windows pick' },
]

onMounted(async () => {
	if (!launcherSettings.value) await loadLauncherSettings()
	engine.value = await engineSettings.get().catch(() => null)
	power.value = await launcher.powerSource().catch(() => null)
})

function set<K extends keyof KestrelSettings>(name: K, value: KestrelSettings[K]): void {
	void updateLauncherSettings({ [name]: value } as Partial<KestrelSettings>)
}

async function setEngine(
	name: 'hide_on_process_start' | 'refocus_on_game_close',
	value: boolean,
): Promise<void> {
	try {
		const latest = await engineSettings.get()
		await engineSettings.set({ ...latest, [name]: value })
		engine.value = { ...latest, [name]: value }
	} catch (error) {
		showError(error, 'Could not save')
	}
}
</script>

<template>
	<section v-if="launcherSettings" class="k-stack">
		<div class="k-card">
			<h3 class="k-section-title">Game speed</h3>
			<p v-if="power?.on_battery" class="speed__battery">
				Your laptop is on battery. Plug it in for the most FPS: on battery, laptops hold their
				graphics card back whatever these settings say.
			</p>
			<KSetting
				title="Give the game more of your computer"
				description="Windows puts the game ahead of other programs, so frames stay smoother. This starts once Minecraft has loaded, so your computer stays usable while it opens. Pick Normal if other programs feel slow while you play."
				stacked
			>
				<KSegmented
					:model-value="launcherSettings.game_priority"
					label="Game priority"
					:options="priorities"
					@update:model-value="set('game_priority', $event)"
				/>
			</KSetting>
			<KSetting
				title="Graphics card"
				description="Laptops often have two. Fastest card runs the game on the strong one, which can double your FPS."
				stacked
			>
				<KSegmented
					:model-value="launcherSettings.game_gpu"
					label="Graphics card"
					:options="gpus"
					@update:model-value="set('game_gpu', $event)"
				/>
			</KSetting>
			<KSetting
				title="Full power while playing"
				description="Switches Windows to Best performance while a game runs and back when you stop. Helps some computers, but many laptops share power between the processor and graphics card and lose FPS with it, so try it both ways."
			>
				<KToggle
					:model-value="launcherSettings.max_power_mode"
					label="Full power while playing"
					@update:model-value="set('max_power_mode', $event)"
				/>
			</KSetting>
			<KSetting
				title="Never slow the game down to save power"
				description="Stops Windows from throttling the game, for example on battery or when another window is in front."
			>
				<KToggle
					:model-value="launcherSettings.no_power_throttling"
					label="Never slow the game down to save power"
					@update:model-value="set('no_power_throttling', $event)"
				/>
			</KSetting>
			<KSetting
				title="Tuned Java"
				description="Memory settings for fewer stutters, the same ones Minecraft's own launcher uses. Skipped for instances with their own garbage collector."
			>
				<KToggle
					:model-value="launcherSettings.tuned_java"
					label="Tuned Java"
					@update:model-value="set('tuned_java', $event)"
				/>
			</KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">When a game starts</h3>
			<KSetting
				title="Close the launcher"
				description="Quits the launcher once the game is running."
			>
				<KToggle
					:model-value="launcherSettings.close_on_launch"
					label="Close the launcher"
					@update:model-value="set('close_on_launch', $event)"
				/>
			</KSetting>
			<KSetting
				v-if="engine"
				title="Hide the launcher"
				description="Hides the window while you play and brings it back afterwards."
			>
				<KToggle
					:model-value="engine.hide_on_process_start"
					label="Hide the launcher"
					@update:model-value="setEngine('hide_on_process_start', $event)"
				/>
			</KSetting>
			<KSetting v-if="engine" title="Come back when the game closes">
				<KToggle
					:model-value="engine.refocus_on_game_close"
					label="Come back when the game closes"
					@update:model-value="setEngine('refocus_on_game_close', $event)"
				/>
			</KSetting>
			<KSetting title="Open the log" description="Shows the game's log as soon as it starts.">
				<KToggle
					:model-value="launcherSettings.open_logs_on_launch"
					label="Open the log"
					@update:model-value="set('open_logs_on_launch', $event)"
				/>
			</KSetting>
			<KSetting
				title="Allow more than one game at once"
				description="Off stops you from starting a second instance while one is running."
			>
				<KToggle
					:model-value="launcherSettings.allow_parallel_instances"
					label="Allow more than one game at once"
					@update:model-value="set('allow_parallel_instances', $event)"
				/>
			</KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">System tray</h3>
			<KSetting title="Show a tray icon">
				<KToggle
					:model-value="launcherSettings.show_tray_icon"
					label="Show a tray icon"
					@update:model-value="set('show_tray_icon', $event)"
				/>
			</KSetting>
			<KSetting
				title="Close to the tray"
				description="The close button hides the launcher instead of quitting."
			>
				<KToggle
					:model-value="launcherSettings.close_to_tray"
					:disabled="!launcherSettings.show_tray_icon"
					label="Close to the tray"
					@update:model-value="set('close_to_tray', $event)"
				/>
			</KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Sponsors</h3>
			<KSetting
				title="Help sponsors with anonymous counts"
				description="Counts how often sponsors are shown and clicked, so they know Kestrel is worth supporting. Only the sponsor, what happened and where is sent: no name, account or computer id."
			>
				<KToggle
					:model-value="launcherSettings.share_sponsor_stats"
					label="Help sponsors with anonymous counts"
					@update:model-value="set('share_sponsor_stats', $event)"
				/>
			</KSetting>
		</div>
	</section>
</template>

<style scoped>
.speed__battery {
	margin: 0 0 12px;
	padding: 10px 12px;
	border-radius: var(--k-radius-sm);
	background: color-mix(in srgb, var(--k-warning, #f2b84b) 16%, transparent);
	color: var(--k-text);
	font-size: 13px;
	line-height: 1.4;
}
</style>
