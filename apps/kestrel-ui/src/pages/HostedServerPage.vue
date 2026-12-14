<script setup lang="ts">
import { confirm } from '@tauri-apps/plugin-dialog'
import {
	ArrowLeft,
	Copy,
	FolderOpen,
	OctagonX,
	Play,
	RotateCw,
	Save,
	SendHorizontal,
	Square,
	Trash2,
	Users,
} from 'lucide-vue-next'
import { computed, nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { gameWorlds, type HostedServer, hosted, java, system } from '@/engine/api'
import {
	isBusy,
	joinAddress,
	lineTone,
	memoryLabel,
	memoryLimit,
	PROPERTY_DEFAULTS,
	PROPERTY_FIELDS,
	SOFTWARE,
	STATE_LABEL,
	STATE_TONE,
} from '@/lib/hostedServers'
import { recentInstances, refreshProcesses } from '@/stores/library'
import { showError, toast } from '@/stores/toasts'
import {
	KButton,
	KChip,
	KEmpty,
	KInput,
	KMenu,
	type MenuItem,
	KSelect,
	KSetting,
	KSlider,
	KSpinner,
	KTabs,
	KToggle,
} from '@/ui'

const MAX_LINES = 3000

const route = useRoute()
const router = useRouter()
const id = computed(() => String(route.params.id))

const server = ref<HostedServer | null>(null)
const missing = ref(false)
const lan = ref<string | null>(null)
const tab = ref<'console' | 'settings'>('console')

// Console
const lines = ref<{ seq: number; text: string }[]>([])
const after = ref(0)
const consoleBox = ref<HTMLElement | null>(null)
const stickToBottom = ref(true)
const commandText = ref('')
const history: string[] = []
let historyAt = -1
let timer: ReturnType<typeof setInterval> | undefined
let polling = false
let restarting = false

async function loadServer(): Promise<void> {
	try {
		server.value = await hosted.get(id.value)
	} catch {
		missing.value = true
	}
}

async function poll(): Promise<void> {
	if (polling || !server.value) return
	polling = true
	try {
		const result = await hosted.console(id.value, after.value)
		if (result.lines.length) {
			lines.value.push(...result.lines)
			if (lines.value.length > MAX_LINES) lines.value.splice(0, lines.value.length - MAX_LINES)
			if (stickToBottom.value) void nextTick(scrollToBottom)
		}
		after.value = result.next
		const wasStopped = server.value.state === 'stopped'
		server.value.state = result.state
		server.value.players = result.players
		if (restarting && result.state === 'stopped' && !wasStopped) {
			restarting = false
			await start()
		}
	} catch (error) {
		console.warn('Could not read the console', error)
	} finally {
		polling = false
	}
}

function scrollToBottom(): void {
	const box = consoleBox.value
	if (box) box.scrollTop = box.scrollHeight
}

function onScroll(): void {
	const box = consoleBox.value
	if (box) stickToBottom.value = box.scrollHeight - box.scrollTop - box.clientHeight < 40
}

async function start(): Promise<void> {
	try {
		await hosted.start(id.value)
		if (server.value) server.value.state = 'starting'
	} catch (error) {
		showError(error, 'Could not start the server')
	}
	void poll()
}

async function stop(): Promise<void> {
	try {
		await hosted.stop(id.value)
		if (server.value) server.value.state = 'stopping'
	} catch (error) {
		showError(error, 'Could not stop the server')
	}
}

async function restart(): Promise<void> {
	restarting = true
	await stop()
}

async function forceStop(): Promise<void> {
	const ok = await confirm(
		'Close the server now without saving? Recent changes to the world may be lost.',
		{
			title: 'Force stop',
			kind: 'warning',
		},
	)
	if (!ok) return
	restarting = false
	await hosted.kill(id.value).catch((error) => showError(error, 'Could not stop the server'))
}

async function send(): Promise<void> {
	const text = commandText.value.trim()
	if (!text) return
	try {
		await hosted.command(id.value, text)
		history.unshift(text)
		history.splice(50)
		historyAt = -1
		commandText.value = ''
		stickToBottom.value = true
		void poll()
	} catch (error) {
		showError(error, 'Could not send the command')
	}
}

function onCommandKey(event: KeyboardEvent): void {
	if (event.key === 'ArrowUp' && historyAt < history.length - 1) {
		historyAt += 1
		commandText.value = history[historyAt] ?? ''
		event.preventDefault()
	} else if (event.key === 'ArrowDown') {
		historyAt = Math.max(-1, historyAt - 1)
		commandText.value = historyAt >= 0 ? (history[historyAt] ?? '') : ''
		event.preventDefault()
	}
}

// Joining
const addresses = computed(() => {
	if (!server.value) return []
	const port = server.value.port
	const list = [{ label: 'This computer', address: joinAddress('localhost', port) }]
	if (lan.value)
		list.push({ label: 'Friends on your Wi-Fi', address: joinAddress(lan.value, port) })
	return list
})

async function copy(address: string): Promise<void> {
	await navigator.clipboard.writeText(address).catch(() => undefined)
	toast({ title: 'Address copied', text: address })
}

function playMenu(): MenuItem[] {
	const address = addresses.value[0]?.address ?? 'localhost'
	return recentInstances.value.slice(0, 10).map((instance) => ({
		label: instance.name,
		action: async () => {
			try {
				await gameWorlds.joinServer(instance.id, address)
				await refreshProcesses()
				toast({
					title: 'Starting Minecraft',
					text: `It joins ${server.value?.name} when it has loaded.`,
				})
			} catch (error) {
				showError(error, 'Could not start the game')
			}
		},
	}))
}

// Settings
const systemMb = ref(8192)
const form = reactive({ name: '', memory: 2048 })
const values = reactive<Record<string, string>>({})
const savedProps = ref<Record<string, string>>({})
const saving = ref(false)

async function loadSettings(): Promise<void> {
	if (!server.value) return
	form.name = server.value.name
	form.memory = server.value.memory_mb
	try {
		systemMb.value = Math.floor((await java.maxMemory()) / 1024) || 8192
	} catch {
		systemMb.value = 8192
	}
	try {
		const list = await hosted.properties(id.value)
		const loaded: Record<string, string> = { ...PROPERTY_DEFAULTS }
		for (const { key, value } of list) loaded[key] = value
		savedProps.value = loaded
		for (const field of PROPERTY_FIELDS) values[field.key] = loaded[field.key] ?? ''
	} catch (error) {
		showError(error, 'Could not read the server settings')
	}
}

const changedProps = computed(() =>
	PROPERTY_FIELDS.map((field) => ({ key: field.key, value: values[field.key] ?? '' })).filter(
		(change) => change.value !== (savedProps.value[change.key] ?? ''),
	),
)
const dirty = computed(
	() =>
		!!server.value &&
		(form.name.trim() !== server.value.name ||
			form.memory !== server.value.memory_mb ||
			changedProps.value.length > 0),
)

async function saveSettings(): Promise<void> {
	if (!server.value) return
	saving.value = true
	try {
		const changes = changedProps.value
		if (form.name.trim() !== server.value.name || form.memory !== server.value.memory_mb)
			server.value = await hosted.update(id.value, form.name.trim(), form.memory)
		if (changes.length) await hosted.setProperties(id.value, changes)
		await loadServer()
		await loadSettings()
		toast({
			title: 'Settings saved',
			text: server.value.state === 'stopped' ? undefined : 'Restart the server to use them.',
			tone: 'success',
		})
	} catch (error) {
		showError(error, 'Could not save the settings')
	} finally {
		saving.value = false
	}
}

async function remove(): Promise<void> {
	if (!server.value) return
	const ok = await confirm(
		`Delete ${server.value.name}? Its world, mods and settings are removed from this computer.`,
		{ title: 'Delete server', kind: 'warning' },
	)
	if (!ok) return
	try {
		await hosted.remove(id.value)
		toast({ title: 'Server deleted', text: server.value.name })
		await router.push('/host')
	} catch (error) {
		showError(error, 'Could not delete the server')
	}
}

watch(tab, (value) => {
	if (value === 'settings') void loadSettings()
	else void nextTick(scrollToBottom)
})

onMounted(async () => {
	await loadServer()
	if (!server.value) return
	lan.value = await hosted.lanAddress().catch(() => null)
	await poll()
	void nextTick(scrollToBottom)
	timer = setInterval(poll, 700)
})
onUnmounted(() => clearInterval(timer))
</script>

<template>
	<div class="k-page">
		<KEmpty v-if="missing" title="This server is gone" text="It may have been deleted.">
			<KButton to="/host"><ArrowLeft aria-hidden="true" /> My servers</KButton>
		</KEmpty>
		<div v-else-if="!server" class="k-row k-muted"><KSpinner /> Loading…</div>

		<template v-else>
			<header class="k-page-header hs-header">
				<div class="hs-title">
					<RouterLink to="/host" class="k-muted k-small hs-back"
						><ArrowLeft aria-hidden="true" /> My servers</RouterLink
					>
					<h1>{{ server.name }}</h1>
					<div class="k-row k-small k-muted">
						<KChip :tone="STATE_TONE[server.state]">{{ STATE_LABEL[server.state] }}</KChip>
						<span>{{ SOFTWARE[server.software].label }} {{ server.game_version }}</span>
						<span>· {{ memoryLabel(server.memory_mb) }}</span>
						<span v-if="server.state === 'running'" class="k-row hs-players">
							· <Users aria-hidden="true" /> {{ server.players.length }} online
						</span>
					</div>
				</div>
				<div class="k-row">
					<KButton variant="ghost" @click="system.openPath(server.folder)"
						><FolderOpen aria-hidden="true" /> Folder</KButton
					>
					<template v-if="server.state === 'stopped'">
						<KButton variant="success" @click="start"><Play aria-hidden="true" /> Start</KButton>
					</template>
					<template v-else>
						<KButton v-if="server.state === 'stopping'" variant="danger" @click="forceStop"
							><OctagonX aria-hidden="true" /> Force stop</KButton
						>
						<KButton v-else variant="secondary" @click="restart"
							><RotateCw aria-hidden="true" /> Restart</KButton
						>
						<KButton variant="secondary" :disabled="isBusy(server)" @click="stop"
							><Square aria-hidden="true" /> Stop</KButton
						>
					</template>
				</div>
			</header>

			<section class="k-card hs-join">
				<div v-for="entry in addresses" :key="entry.label" class="hs-join__item">
					<span class="k-faint k-small">{{ entry.label }}</span>
					<button
						type="button"
						class="hs-join__address"
						:title="'Copy ' + entry.address"
						@click="copy(entry.address)"
					>
						<code>{{ entry.address }}</code> <Copy aria-hidden="true" />
					</button>
				</div>
				<div class="hs-join__item hs-join__help">
					<span class="k-faint k-small">Friends anywhere else</span>
					<span class="k-small k-muted">
						Forward port <strong>{{ server.port }}</strong> (TCP) on your router to this computer,
						then share your public IP address.
					</span>
				</div>
				<KMenu v-if="recentInstances.length" :items="playMenu()" label="Play with" align="right">
					<KButton variant="primary" :disabled="server.state !== 'running'"
						><Play aria-hidden="true" /> Join</KButton
					>
				</KMenu>
			</section>

			<KTabs
				v-model="tab"
				label="Server"
				:tabs="[
					{ id: 'console', label: 'Console' },
					{ id: 'settings', label: 'Settings' },
				]"
			/>

			<section v-if="tab === 'console'" class="hs-console">
				<div ref="consoleBox" class="hs-console__log" role="log" aria-live="off" @scroll="onScroll">
					<p v-if="!lines.length" class="k-faint">
						{{
							server.state === 'stopped'
								? 'Press Start. The first start makes the world, which takes a little longer.'
								: 'Waiting for the server…'
						}}
					</p>
					<div
						v-for="line in lines"
						:key="line.seq"
						class="hs-console__line"
						:data-tone="lineTone(line.text)"
					>
						{{ line.text }}
					</div>
				</div>
				<form class="hs-console__input" @submit.prevent="send">
					<KInput
						v-model="commandText"
						class="k-grow"
						monospace
						label="Command"
						:placeholder="
							server.state === 'stopped'
								? 'Start the server to type commands'
								: 'Type a command, like: say hello  ·  op YourName  ·  time set day'
						"
						@keydown="onCommandKey"
					/>
					<KButton
						type="submit"
						variant="primary"
						:disabled="server.state === 'stopped' || !commandText.trim()"
						><SendHorizontal aria-hidden="true" /> Send</KButton
					>
				</form>
			</section>

			<section v-else class="hs-settings">
				<div class="k-card k-stack">
					<h3 class="k-section-title">Server</h3>
					<KSetting title="Name" stacked>
						<KInput v-model="form.name" label="Name" />
					</KSetting>
					<KSetting :title="`Memory: ${memoryLabel(form.memory)}`" stacked>
						<KSlider
							v-model="form.memory"
							:min="1024"
							:max="Math.max(1024, memoryLimit(systemMb), server.memory_mb)"
							:step="512"
							label="Server memory"
							unit=" MB"
						/>
					</KSetting>
					<p v-if="SOFTWARE[server.software].addons" class="k-muted k-small">
						Put {{ SOFTWARE[server.software].addons }} in the
						<code>{{ SOFTWARE[server.software].addons }}</code> folder (press Folder above), then
						restart. The folder appears after the first start.
					</p>
				</div>

				<div class="k-card k-stack">
					<h3 class="k-section-title">Game</h3>
					<KSetting
						v-for="field in PROPERTY_FIELDS"
						:key="field.key"
						:title="field.label"
						:description="field.help"
					>
						<KToggle
							v-if="field.kind === 'toggle'"
							:model-value="values[field.key] === 'true'"
							:label="field.label"
							@update:model-value="values[field.key] = String($event)"
						/>
						<KSelect
							v-else-if="field.kind === 'choice'"
							:model-value="values[field.key] ?? ''"
							:label="field.label"
							:options="
								field.options.map((value) => ({
									value,
									label: value.charAt(0).toUpperCase() + value.slice(1),
								}))
							"
							@update:model-value="values[field.key] = String($event)"
						/>
						<KInput
							v-else-if="field.kind === 'number'"
							v-model="values[field.key]"
							type="number"
							:min="field.min"
							:max="field.max"
							:label="field.label"
							class="hs-number"
						/>
						<KInput v-else v-model="values[field.key]" :label="field.label" class="hs-text" />
					</KSetting>
				</div>

				<div class="hs-save k-row">
					<span v-if="server.state !== 'stopped'" class="k-faint k-small"
						>Changes apply after a restart.</span
					>
					<KButton variant="primary" :disabled="!dirty" :loading="saving" @click="saveSettings"
						><Save aria-hidden="true" /> Save</KButton
					>
				</div>

				<div class="k-card k-stack">
					<h3 class="k-section-title">Delete</h3>
					<KSetting
						title="Delete this server"
						description="Removes its world and files from this computer. Stop the server first."
					>
						<KButton variant="danger" :disabled="server.state !== 'stopped'" @click="remove"
							><Trash2 aria-hidden="true" /> Delete</KButton
						>
					</KSetting>
				</div>
			</section>
		</template>
	</div>
</template>

<style scoped>
.hs-header {
	align-items: flex-end;
}
.hs-title h1 {
	margin: 4px 0;
}
.hs-back {
	display: inline-flex;
	align-items: center;
	gap: 4px;
	text-decoration: none;
}
.hs-back svg,
.hs-players svg {
	width: 14px;
	height: 14px;
}
.hs-players {
	gap: 4px;
}
.hs-join {
	display: flex;
	flex-wrap: wrap;
	align-items: center;
	gap: 12px 28px;
}
.hs-join__item {
	display: flex;
	flex-direction: column;
	gap: 2px;
}
.hs-join__help {
	flex: 1;
	min-width: 220px;
}
.hs-join__address {
	display: inline-flex;
	align-items: center;
	gap: 6px;
	padding: 0;
	border: 0;
	background: none;
	color: var(--k-text);
	cursor: pointer;
	font: inherit;
}
.hs-join__address code {
	font-size: 15px;
}
.hs-join__address svg {
	width: 14px;
	height: 14px;
	color: var(--k-muted);
}
.hs-console {
	display: flex;
	flex-direction: column;
	gap: 8px;
	min-height: 0;
}
.hs-console__log {
	height: min(56vh, 560px);
	overflow: auto;
	padding: 12px 14px;
	border-radius: var(--k-radius);
	border: 1px solid var(--k-border);
	background: color-mix(in srgb, var(--k-background) 80%, black);
	font-family: ui-monospace, 'Cascadia Mono', Consolas, monospace;
	font-size: 12.5px;
	line-height: 1.5;
	user-select: text;
}
.hs-console__log p {
	margin: 0;
}
.hs-console__line {
	white-space: pre-wrap;
	word-break: break-word;
	color: var(--k-text);
}
.hs-console__line[data-tone='warn'] {
	color: var(--k-warning);
}
.hs-console__line[data-tone='error'] {
	color: var(--k-danger);
}
.hs-console__line[data-tone='kestrel'] {
	color: var(--k-accent);
}
.hs-console__line[data-tone='command'] {
	color: var(--k-info);
}
.hs-console__input {
	display: flex;
	gap: 8px;
	align-items: flex-end;
}
.hs-settings {
	display: grid;
	gap: var(--k-gap);
}
.hs-save {
	justify-content: flex-end;
}
.hs-number {
	width: 110px;
}
.hs-text {
	width: 260px;
}
</style>
