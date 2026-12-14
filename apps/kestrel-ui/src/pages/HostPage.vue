<script setup lang="ts">
import { Play, Plus, ServerCog, Square, Users } from 'lucide-vue-next'
import { onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import CreateServerModal from '@/components/CreateServerModal.vue'
import { type HostedServer, hosted } from '@/engine/api'
import {
	isBusy,
	joinAddress,
	memoryLabel,
	SOFTWARE,
	STATE_LABEL,
	STATE_TONE,
} from '@/lib/hostedServers'
import { showError } from '@/stores/toasts'
import { KButton, KChip, KEmpty, KSpinner } from '@/ui'

const router = useRouter()
const servers = ref<HostedServer[] | null>(null)
const lan = ref<string | null>(null)
const creating = ref(false)
let timer: ReturnType<typeof setInterval> | undefined

async function refresh(): Promise<void> {
	try {
		servers.value = await hosted.list()
	} catch (error) {
		servers.value ??= []
		console.warn('Could not list servers', error)
	}
}

async function toggle(server: HostedServer): Promise<void> {
	try {
		if (server.state === 'stopped') await hosted.start(server.id)
		else await hosted.stop(server.id)
	} catch (error) {
		showError(error, server.state === 'stopped' ? 'Could not start' : 'Could not stop')
	}
	await refresh()
}

function created(server: HostedServer): void {
	void router.push(`/host/${server.id}`)
}

onMounted(async () => {
	await refresh()
	lan.value = await hosted.lanAddress().catch(() => null)
	timer = setInterval(refresh, 2000)
})
onUnmounted(() => clearInterval(timer))
</script>

<template>
	<div class="k-page">
		<header class="k-page-header">
			<h1>My servers</h1>
			<KButton variant="primary" @click="creating = true"
				><Plus aria-hidden="true" /> New server</KButton
			>
		</header>

		<p class="k-muted host-intro">
			Run a Minecraft server on this computer. It keeps going while you do other things, and you
			control it from a console here.
		</p>

		<div v-if="servers === null" class="k-row k-muted"><KSpinner /> Loading…</div>

		<KEmpty
			v-else-if="!servers.length"
			:icon="ServerCog"
			title="No servers yet"
			text="Make one in a minute: pick Vanilla, Fabric or Paper and a Minecraft version."
		>
			<KButton variant="primary" @click="creating = true"
				><Plus aria-hidden="true" /> New server</KButton
			>
		</KEmpty>

		<ul v-else class="host-list">
			<li v-for="server in servers" :key="server.id" class="k-card host-card">
				<RouterLink :to="`/host/${server.id}`" class="host-card__main">
					<span class="host-card__icon" :data-state="server.state">
						<ServerCog aria-hidden="true" />
					</span>
					<span class="host-card__text">
						<strong>{{ server.name }}</strong>
						<span class="k-muted k-small">
							{{ SOFTWARE[server.software].label }} {{ server.game_version }} ·
							{{ memoryLabel(server.memory_mb) }}
							<template v-if="lan"> · {{ joinAddress(lan, server.port) }}</template>
						</span>
					</span>
				</RouterLink>
				<span v-if="server.state === 'running'" class="k-row k-muted k-small host-card__players">
					<Users aria-hidden="true" /> {{ server.players.length }}
				</span>
				<KChip :tone="STATE_TONE[server.state]">{{ STATE_LABEL[server.state] }}</KChip>
				<KButton
					:variant="server.state === 'stopped' ? 'success' : 'secondary'"
					:disabled="isBusy(server)"
					:loading="isBusy(server)"
					@click="toggle(server)"
				>
					<template v-if="server.state === 'stopped'"><Play aria-hidden="true" /> Start</template>
					<template v-else><Square aria-hidden="true" /> Stop</template>
				</KButton>
			</li>
		</ul>

		<p v-if="servers?.length" class="k-faint k-small">
			Quitting Kestrel saves and stops your servers. To keep them running with the window closed,
			turn on “Show a tray icon” and “Close to the tray” in Settings → Launcher.
		</p>

		<CreateServerModal v-model:open="creating" @created="created" />
	</div>
</template>

<style scoped>
.host-intro {
	max-width: 640px;
	margin: 0;
}
.host-list {
	list-style: none;
	margin: 0;
	padding: 0;
	display: grid;
	gap: var(--k-gap);
}
.host-card {
	display: flex;
	align-items: center;
	gap: var(--k-gap);
}
.host-card__main {
	flex: 1;
	min-width: 0;
	display: flex;
	align-items: center;
	gap: 12px;
	color: inherit;
	text-decoration: none;
}
.host-card__text {
	display: flex;
	flex-direction: column;
	min-width: 0;
}
.host-card__text strong {
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}
.host-card__icon {
	display: grid;
	place-items: center;
	width: 40px;
	height: 40px;
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
	color: var(--k-muted);
	flex: none;
}
.host-card__icon[data-state='running'] {
	background: color-mix(in srgb, var(--k-success) 18%, transparent);
	color: var(--k-success);
}
.host-card__icon[data-state='starting'],
.host-card__icon[data-state='stopping'] {
	background: color-mix(in srgb, var(--k-warning) 18%, transparent);
	color: var(--k-warning);
}
.host-card__players svg {
	width: 16px;
	height: 16px;
}
</style>
