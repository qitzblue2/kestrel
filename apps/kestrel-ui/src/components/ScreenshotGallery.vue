<script setup lang="ts">
import { save } from '@tauri-apps/plugin-dialog'
import { confirm } from '@/lib/dialog'
import {
	ChevronLeft,
	ChevronRight,
	Copy,
	Download,
	FolderOpen,
	Image as ImageIcon,
	Trash2,
	X,
} from 'lucide-vue-next'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import { screenshots as shotApi, type Screenshot, type ScreenshotKey } from '@/engine/api'
import { formatRelative } from '@/lib/format'
import { showError, toast } from '@/stores/toasts'
import { KButton, KEmpty, KSpinner } from '@/ui'

const props = defineProps<{ instanceId?: string }>()

const list = ref<Screenshot[]>([])
const loading = ref(true)
const open = ref<number | null>(null)

const shown = computed(() =>
	[...list.value].sort((a, b) => b.created_at.localeCompare(a.created_at)),
)
const current = computed(() => (open.value == null ? null : (shown.value[open.value] ?? null)))

function keyOf(shot: Screenshot): ScreenshotKey {
	return { instance_id: shot.instance_id, file_name: shot.file_name }
}

async function load(): Promise<void> {
	loading.value = true
	try {
		list.value = props.instanceId ? await shotApi.list(props.instanceId) : await shotApi.all()
	} catch (error) {
		showError(error, 'Could not load screenshots')
	} finally {
		loading.value = false
	}
}

function step(by: number): void {
	if (open.value == null || shown.value.length === 0) return
	open.value = (open.value + by + shown.value.length) % shown.value.length
}

async function copy(shot: Screenshot): Promise<void> {
	try {
		const blob = await (await fetch(shot.url)).blob()
		await navigator.clipboard.write([new ClipboardItem({ 'image/png': blob })])
		toast({
			title: 'Screenshot copied',
			text: 'Paste it into a chat or a picture editor.',
			tone: 'success',
		})
	} catch (error) {
		showError(error, 'Could not copy the screenshot')
	}
}

async function remove(shot: Screenshot): Promise<void> {
	const ok = await confirm(`Delete ${shot.file_name}? It is removed from this computer.`, {
		title: 'Delete screenshot',
		kind: 'warning',
		okLabel: 'Delete',
	})
	if (!ok) return
	try {
		await shotApi.remove([keyOf(shot)])
		const index = list.value.findIndex((item) => item.id === shot.id)
		if (index >= 0) list.value.splice(index, 1)
		if (open.value != null && open.value >= shown.value.length) {
			open.value = shown.value.length ? shown.value.length - 1 : null
		}
	} catch (error) {
		showError(error, 'Could not delete the screenshot')
	}
}

async function exportAll(): Promise<void> {
	const path = await save({
		title: 'Save screenshots',
		defaultPath: 'screenshots.zip',
		filters: [{ name: 'Zip file', extensions: ['zip'] }],
	})
	if (!path) return
	try {
		await shotApi.exportZip(shown.value.map(keyOf), path)
		toast({ title: 'Screenshots saved', text: path, tone: 'success' })
	} catch (error) {
		showError(error, 'Could not save the screenshots')
	}
}

function onKey(event: KeyboardEvent): void {
	if (open.value == null) return
	if (event.key === 'Escape') open.value = null
	else if (event.key === 'ArrowRight') step(1)
	else if (event.key === 'ArrowLeft') step(-1)
	else return
	event.preventDefault()
}

onMounted(() => {
	void load()
	window.addEventListener('keydown', onKey)
})
onBeforeUnmount(() => window.removeEventListener('keydown', onKey))
watch(() => props.instanceId, load)
</script>

<template>
	<div class="k-stack">
		<div v-if="loading" class="shots__loading"><KSpinner /></div>
		<KEmpty
			v-else-if="shown.length === 0"
			:icon="ImageIcon"
			title="No screenshots yet"
			text="Press F2 in Minecraft and your screenshots show up here."
		/>
		<template v-else>
			<div class="k-row">
				<span class="k-grow k-muted k-small">
					{{ shown.length }} screenshot{{ shown.length === 1 ? '' : 's' }}
				</span>
				<KButton size="sm" variant="ghost" @click="exportAll">
					<Download aria-hidden="true" /> Save all as zip
				</KButton>
			</div>
			<div class="shots">
				<button
					v-for="(shot, index) in shown"
					:key="shot.id"
					type="button"
					class="shot"
					:title="shot.file_name"
					@click="open = index"
				>
					<img :src="shot.url" :alt="shot.file_name" loading="lazy" decoding="async" />
					<span class="shot__meta k-small">
						<span v-if="!instanceId" class="k-truncate">{{ shot.instance_name }}</span>
						<span class="k-faint">{{ formatRelative(shot.created_at) }}</span>
					</span>
				</button>
			</div>
		</template>

		<Teleport to="body">
			<div
				v-if="current"
				class="viewer"
				role="dialog"
				aria-modal="true"
				:aria-label="current.file_name"
				@click.self="open = null"
			>
				<div class="viewer__bar">
					<span class="k-grow k-truncate">
						<strong>{{ current.instance_name }}</strong>
						<span class="k-faint"> · {{ current.file_name }}</span>
					</span>
					<KButton size="sm" @click="copy(current)"><Copy aria-hidden="true" /> Copy</KButton>
					<KButton size="sm" @click="shotApi.reveal(keyOf(current)).catch(showError)">
						<FolderOpen aria-hidden="true" /> Show in folder
					</KButton>
					<KButton size="sm" variant="danger" @click="remove(current)">
						<Trash2 aria-hidden="true" /> Delete
					</KButton>
					<KButton size="sm" variant="ghost" icon-only label="Close" @click="open = null">
						<X aria-hidden="true" />
					</KButton>
				</div>
				<div class="viewer__stage" @click.self="open = null">
					<button
						v-if="shown.length > 1"
						type="button"
						class="viewer__nav"
						aria-label="Previous screenshot"
						@click="step(-1)"
					>
						<ChevronLeft aria-hidden="true" />
					</button>
					<img :src="current.url" :alt="current.file_name" />
					<button
						v-if="shown.length > 1"
						type="button"
						class="viewer__nav viewer__nav--next"
						aria-label="Next screenshot"
						@click="step(1)"
					>
						<ChevronRight aria-hidden="true" />
					</button>
				</div>
			</div>
		</Teleport>
	</div>
</template>

<style scoped>
.shots__loading {
	display: grid;
	place-items: center;
	padding: 60px;
}
.shots {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
	gap: var(--k-gap);
}
.shot {
	display: flex;
	flex-direction: column;
	gap: 6px;
	padding: 0;
	border: none;
	background: none;
	color: inherit;
	text-align: left;
	cursor: zoom-in;
	min-width: 0;
}
.shot img {
	width: 100%;
	aspect-ratio: 16 / 9;
	object-fit: cover;
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
	transition: transform 0.15s ease;
}
.shot:hover img,
.shot:focus-visible img {
	transform: scale(1.02);
}
.shot__meta {
	display: flex;
	justify-content: space-between;
	gap: 8px;
	min-width: 0;
}
.viewer {
	position: fixed;
	inset: 0;
	z-index: 1000;
	display: flex;
	flex-direction: column;
	background: color-mix(in srgb, black 88%, transparent);
	color: #fff;
}
.viewer__bar {
	display: flex;
	align-items: center;
	gap: 8px;
	padding: 12px 16px;
}
.viewer__stage {
	position: relative;
	flex: 1;
	display: grid;
	place-items: center;
	padding: 0 64px 24px;
	min-height: 0;
}
.viewer__stage img {
	max-width: 100%;
	max-height: 100%;
	object-fit: contain;
	border-radius: var(--k-radius-sm);
}
.viewer__nav {
	position: absolute;
	left: 12px;
	top: 50%;
	transform: translateY(-50%);
	display: grid;
	place-items: center;
	width: 40px;
	height: 40px;
	border: none;
	border-radius: 50%;
	background: color-mix(in srgb, white 12%, transparent);
	color: inherit;
	cursor: pointer;
}
.viewer__nav:hover {
	background: color-mix(in srgb, white 22%, transparent);
}
.viewer__nav--next {
	left: auto;
	right: 12px;
}
</style>
