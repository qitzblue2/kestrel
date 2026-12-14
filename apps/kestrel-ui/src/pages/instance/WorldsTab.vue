<script setup lang="ts">
import { convertFileSrc } from '@tauri-apps/api/core'
import { Globe, Play, Server } from 'lucide-vue-next'
import { ref, watch } from 'vue'

import { gameWorlds } from '@/engine/api'
import type { Instance, World } from '@/engine/types'
import { formatRelative } from '@/lib/format'
import { isRunning, refreshProcesses } from '@/stores/library'
import { showError } from '@/stores/toasts'
import { KButton, KChip, KEmpty, KSpinner } from '@/ui'

const props = defineProps<{ instance: Instance }>()
const worlds = ref<World[]>([])
const loading = ref(true)

watch(
	() => props.instance.id,
	async () => {
		loading.value = true
		try {
			worlds.value = await gameWorlds.list(props.instance.id)
		} catch (error) {
			showError(error, 'Could not list worlds')
		} finally {
			loading.value = false
		}
	},
	{ immediate: true },
)

function icon(world: World): string | null {
	if (!world.icon) return null
	return /^(data:|https?:)/.test(world.icon) ? world.icon : convertFileSrc(world.icon)
}

async function join(world: World): Promise<void> {
	try {
		if (world.type === 'singleplayer') await gameWorlds.joinWorld(props.instance.id, world.path)
		else await gameWorlds.joinServer(props.instance.id, world.address)
		await refreshProcesses()
	} catch (error) {
		showError(error, 'Could not start the game')
	}
}
</script>

<template>
	<section class="k-stack">
		<div v-if="loading" class="k-row" style="justify-content: center; padding: 32px">
			<KSpinner />
		</div>
		<KEmpty
			v-else-if="worlds.length === 0"
			:icon="Globe"
			title="No worlds yet"
			text="Worlds and servers you add in game show up here."
		/>
		<ul v-else class="worlds">
			<li
				v-for="world in worlds"
				:key="world.type === 'server' ? `s${world.index}` : world.path"
				class="worlds__item"
			>
				<img v-if="icon(world)" :src="icon(world)!" alt="" class="worlds__icon" />
				<span v-else class="worlds__icon worlds__icon--empty">
					<Server v-if="world.type === 'server'" aria-hidden="true" />
					<Globe v-else aria-hidden="true" />
				</span>
				<div class="k-grow" style="min-width: 0">
					<div class="k-row" style="gap: 8px">
						<span class="k-truncate" style="font-weight: 650">{{ world.name }}</span>
						<KChip v-if="world.type === 'server'" tone="info">Server</KChip>
						<KChip v-else-if="world.hardcore" tone="danger">Hardcore</KChip>
						<KChip v-else>{{ world.game_mode }}</KChip>
					</div>
					<div class="k-faint k-small k-truncate">
						<template v-if="world.type === 'server'">{{ world.address }}</template>
						<template v-else>Played {{ formatRelative(world.last_played) }}</template>
					</div>
				</div>
				<KButton
					size="sm"
					variant="primary"
					:disabled="isRunning(instance.id) || instance.install_stage !== 'installed'"
					@click="join(world)"
				>
					<Play /> {{ world.type === 'server' ? 'Join' : 'Play' }}
				</KButton>
			</li>
		</ul>
	</section>
</template>

<style scoped>
.worlds {
	list-style: none;
	margin: 0;
	padding: 0;
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
	gap: 8px;
}
.worlds__item {
	display: flex;
	align-items: center;
	gap: 12px;
	padding: 10px 12px;
	border-radius: var(--k-radius);
	background: var(--k-card);
	border: 1px solid var(--k-border);
}
.worlds__icon {
	width: 48px;
	height: 48px;
	border-radius: var(--k-radius-sm);
	object-fit: cover;
	image-rendering: pixelated;
	flex-shrink: 0;
}
.worlds__icon--empty {
	display: grid;
	place-items: center;
	background: var(--k-raised);
	color: var(--k-faint);
}
.worlds__icon--empty svg {
	width: 20px;
	height: 20px;
}
</style>
