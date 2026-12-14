<script setup lang="ts">
import { Copy, ListPlus, Play, RefreshCw, Server, Signal, Users } from 'lucide-vue-next'
import { computed, onMounted, reactive, ref } from 'vue'

import { validAddress } from '@/content/schema'
import { gameWorlds, type ServerStatus } from '@/engine/api'
import { parseMotd } from '@/lib/motd'
import { content } from '@/stores/content'
import { instanceList, recentInstances, refreshProcesses } from '@/stores/library'
import { showError, toast } from '@/stores/toasts'
import { KButton, KEmpty, KInput, KMenu, type MenuItem } from '@/ui'

interface Entry {
	key: string
	name: string
	address: string
	text: string
	sponsored: boolean
	/** The instances whose in-game list already has this server. */
	savedIn: string[]
}

type Status = { state: 'loading' } | { state: 'offline' } | ({ state: 'online' } & ServerStatus)

const statuses = reactive<Record<string, Status>>({})
const saved = ref<Entry[]>([])
const typed = ref('')

const featured = computed<Entry[]>(() =>
	[...content.value.servers]
		.sort((a, b) => Number(b.sponsored) - Number(a.sponsored))
		.map((server) => ({
			key: `featured:${server.id}`,
			name: server.name || server.address,
			address: server.address,
			text: server.text,
			sponsored: server.sponsored,
			savedIn: [],
		})),
)

function normal(address: string): string {
	return address
		.trim()
		.toLowerCase()
		.replace(/:25565$/, '')
}

/** Servers from every instance's in-game list, each address once. */
async function loadSaved(): Promise<void> {
	const byAddress = new Map<string, Entry>()
	const featuredAddresses = new Set(featured.value.map((entry) => normal(entry.address)))
	await Promise.all(
		instanceList.value.map(async (instance) => {
			try {
				for (const world of await gameWorlds.list(instance.id)) {
					if (world.type !== 'server' || !validAddress(world.address.trim())) continue
					const key = normal(world.address)
					if (featuredAddresses.has(key)) continue
					const entry = byAddress.get(key) ?? {
						key: `saved:${key}`,
						name: world.name || world.address,
						address: world.address.trim(),
						text: '',
						sponsored: false,
						savedIn: [],
					}
					entry.savedIn.push(instance.name)
					byAddress.set(key, entry)
				}
			} catch (error) {
				console.warn('Could not read servers of', instance.name, error)
			}
		}),
	)
	saved.value = [...byAddress.values()].sort((a, b) => a.name.localeCompare(b.name))
}

async function ping(address: string): Promise<void> {
	statuses[normal(address)] = { state: 'loading' }
	try {
		const status = await gameWorlds.status(address)
		statuses[normal(address)] = { state: 'online', ...status }
	} catch {
		statuses[normal(address)] = { state: 'offline' }
	}
}

function status(address: string): Status {
	return statuses[normal(address)] ?? { state: 'loading' }
}

async function refresh(): Promise<void> {
	await loadSaved()
	const addresses = new Set([...featured.value, ...saved.value].map((entry) => entry.address))
	// A few at a time, so a long list doesn't open dozens of connections at once.
	const queue = [...addresses]
	await Promise.all(
		Array.from({ length: 4 }, async () => {
			for (let next = queue.shift(); next; next = queue.shift()) await ping(next)
		}),
	)
}

async function join(instanceId: string, address: string): Promise<void> {
	try {
		await gameWorlds.joinServer(instanceId, address)
		await refreshProcesses()
		toast({ title: 'Starting Minecraft', text: `It joins ${address} when it has loaded.` })
	} catch (error) {
		showError(error, 'Could not start the game')
	}
}

async function addTo(instanceId: string, entry: Entry): Promise<void> {
	try {
		await gameWorlds.addServer(instanceId, entry.name, entry.address)
		const name = instanceList.value.find((i) => i.id === instanceId)?.name ?? 'the instance'
		toast({
			title: 'Server added',
			text: `${entry.name} is in ${name}'s server list.`,
			tone: 'success',
		})
		await loadSaved()
	} catch (error) {
		showError(error, 'Could not add the server')
	}
}

function playMenu(address: string): MenuItem[] {
	return recentInstances.value.slice(0, 10).map((instance) => ({
		label: instance.name,
		action: () => void join(instance.id, address),
	}))
}

function addMenu(entry: Entry): MenuItem[] {
	return instanceList.value.slice(0, 20).map((instance) => ({
		label: instance.name,
		action: () => void addTo(instance.id, entry),
	}))
}

async function copy(address: string): Promise<void> {
	await navigator.clipboard.writeText(address).catch(() => undefined)
	toast({ title: 'Address copied', text: address })
}

const typedValid = computed(() => validAddress(typed.value.trim()))
const typedEntry = computed<Entry>(() => ({
	key: 'typed',
	name: typed.value.trim(),
	address: typed.value.trim(),
	text: '',
	sponsored: false,
	savedIn: [],
}))

function checkTyped(): void {
	if (typedValid.value) void ping(typed.value.trim())
}

function pingClass(ms: number | undefined): string {
	if (ms == null) return ''
	return ms < 80 ? 'good' : ms < 180 ? 'ok' : 'slow'
}

const sections = computed(() =>
	[
		{ id: 'featured', title: 'Featured servers', items: featured.value },
		{ id: 'saved', title: 'From your instances', items: saved.value },
	].filter((section) => section.items.length),
)

onMounted(refresh)
// Addresses typed by the player are only contacted when they ask for it.
const typedStatus = computed(() => (typedValid.value ? statuses[normal(typed.value)] : undefined))

function favicon(address: string): string | undefined {
	const s = status(address)
	return s.state === 'online' && s.favicon?.startsWith('data:image/') ? s.favicon : undefined
}
</script>

<template>
	<div class="k-page">
		<header class="k-page-header">
			<h1>Servers</h1>
			<KButton variant="ghost" @click="refresh"><RefreshCw aria-hidden="true" /> Refresh</KButton>
		</header>

		<section class="k-card k-row servers__join">
			<Server class="servers__join-icon" aria-hidden="true" />
			<KInput
				v-model="typed"
				class="k-grow"
				label="Server address"
				placeholder="Join any server: play.example.com"
				@keydown.enter="checkTyped"
			/>
			<KButton :disabled="!typedValid" @click="checkTyped">Check</KButton>
			<KMenu v-if="recentInstances.length" :items="playMenu(typed.trim())" label="Play with">
				<KButton variant="primary" :disabled="!typedValid"
					><Play aria-hidden="true" /> Play</KButton
				>
			</KMenu>
		</section>
		<p v-if="typedStatus && typedStatus.state !== 'loading'" class="k-small servers__typed">
			<template v-if="typedStatus.state === 'online'">
				<span class="dot dot--on" /> Online · {{ typedStatus.players?.online ?? '?' }}/{{
					typedStatus.players?.max ?? '?'
				}}
				players · {{ typedStatus.ping ?? '?' }} ms
				<span v-if="typedStatus.version" class="k-faint">· {{ typedStatus.version.name }}</span>
				<KMenu :items="addMenu(typedEntry)" label="Add to instance">
					<KButton size="sm" variant="ghost"><ListPlus aria-hidden="true" /> Save</KButton>
				</KMenu>
			</template>
			<template v-else><span class="dot" /> No answer from this address.</template>
		</p>

		<KEmpty
			v-if="sections.length === 0"
			:icon="Server"
			title="No servers yet"
			text="Featured servers and the servers saved in your instances show up here."
		/>

		<section v-for="section in sections" :key="section.id" class="k-stack">
			<h2 class="k-section-title">{{ section.title }}</h2>
			<ul class="servers">
				<li
					v-for="entry in section.items"
					:key="entry.key"
					class="k-card server"
					:class="{ 'server--sponsored': entry.sponsored }"
				>
					<img
						v-if="favicon(entry.address)"
						:src="favicon(entry.address)"
						class="server__icon"
						alt=""
					/>
					<span v-else class="server__icon server__icon--blank"><Server aria-hidden="true" /></span>

					<div class="k-grow server__body">
						<div class="k-row server__title">
							<strong class="k-truncate">{{ entry.name }}</strong>
							<span v-if="entry.sponsored" class="server__tag">Sponsored</span>
							<span class="k-faint k-small k-truncate">{{ entry.address }}</span>
						</div>
						<template v-for="s in [status(entry.address)]" :key="s.state">
							<p v-if="s.state === 'online' && s.description" class="server__motd">
								<span
									v-for="(run, i) in parseMotd(s.description)"
									:key="i"
									:style="{ color: run.color ?? undefined, fontWeight: run.bold ? 700 : undefined }"
									>{{ run.text }}</span
								>
							</p>
							<p v-else-if="entry.text" class="k-muted k-small">{{ entry.text }}</p>
							<p class="k-small server__facts">
								<template v-if="s.state === 'loading'"
									><span class="dot dot--wait" /> Checking…</template
								>
								<template v-else-if="s.state === 'offline'"
									><span class="dot" /> Offline or not answering</template
								>
								<template v-else>
									<span class="dot dot--on" />
									<span
										><Users aria-hidden="true" class="fact-icon" />
										{{ s.players?.online ?? '?' }}/{{ s.players?.max ?? '?' }}</span
									>
									<span :class="`ping--${pingClass(s.ping)}`"
										><Signal aria-hidden="true" class="fact-icon" /> {{ s.ping ?? '?' }} ms</span
									>
									<span v-if="s.version" class="k-faint k-truncate">{{ s.version.name }}</span>
								</template>
								<span v-if="entry.savedIn.length" class="k-faint k-truncate"
									>· in {{ entry.savedIn.join(', ') }}</span
								>
							</p>
						</template>
					</div>

					<div class="k-row server__actions">
						<KButton
							icon-only
							size="sm"
							variant="ghost"
							label="Copy address"
							@click="copy(entry.address)"
							><Copy aria-hidden="true"
						/></KButton>
						<KMenu v-if="instanceList.length" :items="addMenu(entry)" label="Add to instance">
							<KButton icon-only size="sm" variant="ghost" label="Add to an instance's server list"
								><ListPlus aria-hidden="true"
							/></KButton>
						</KMenu>
						<KMenu v-if="recentInstances.length" :items="playMenu(entry.address)" label="Play with">
							<KButton size="sm" variant="primary"><Play aria-hidden="true" /> Play</KButton>
						</KMenu>
					</div>
				</li>
			</ul>
		</section>
	</div>
</template>

<style scoped>
.servers__join-icon {
	width: 22px;
	height: 22px;
	color: var(--k-accent);
	flex: none;
}
.servers__typed {
	display: flex;
	align-items: center;
	gap: 6px;
	margin: calc(var(--k-gap) * -0.75) 0 0 4px;
}
.servers {
	display: grid;
	gap: 8px;
	list-style: none;
	margin: 0;
	padding: 0;
}
.server {
	display: flex;
	align-items: center;
	gap: 14px;
}
.server--sponsored {
	border-left: 3px solid var(--k-accent);
}
.server__icon {
	flex: none;
	width: 48px;
	height: 48px;
	border-radius: var(--k-radius-sm);
	image-rendering: pixelated;
}
.server__icon--blank {
	display: grid;
	place-items: center;
	background: var(--k-raised);
	color: var(--k-faint);
}
.server__body {
	display: flex;
	flex-direction: column;
	gap: 3px;
	min-width: 0;
}
.server__title {
	gap: 8px;
	min-width: 0;
}
.server__tag {
	padding: 1px 6px;
	border-radius: 999px;
	background: var(--k-accent-soft);
	color: var(--k-accent);
	font-size: 0.72em;
	font-weight: 700;
}
.server__motd {
	margin: 0;
	padding: 4px 8px;
	border-radius: var(--k-radius-sm);
	background: color-mix(in srgb, black 55%, transparent);
	color: #aaaaaa;
	font-family: var(--k-font-mono, monospace);
	font-size: 0.82em;
	white-space: pre-wrap;
	overflow: hidden;
	max-height: 3.2em;
}
.server__facts {
	display: flex;
	align-items: center;
	gap: 10px;
	margin: 0;
	min-width: 0;
}
.fact-icon {
	width: 13px;
	height: 13px;
	vertical-align: -2px;
}
.ping--good {
	color: var(--k-success);
}
.ping--ok {
	color: var(--k-warning);
}
.ping--slow {
	color: var(--k-danger);
}
.server__actions {
	gap: 4px;
	flex: none;
}
.dot {
	display: inline-block;
	width: 8px;
	height: 8px;
	border-radius: 50%;
	background: var(--k-faint);
}
.dot--on {
	background: var(--k-success);
}
.dot--wait {
	background: var(--k-warning);
	animation: blink 1s ease-in-out infinite;
}
@keyframes blink {
	50% {
		opacity: 0.3;
	}
}
</style>
