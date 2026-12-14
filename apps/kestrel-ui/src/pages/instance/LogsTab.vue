<script setup lang="ts">
import { ArrowDownToLine, Copy, Search, Trash2 } from 'lucide-vue-next'
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

import { gameLogs } from '@/engine/api'
import type { Instance } from '@/engine/types'
import { toast } from '@/stores/toasts'
import { KButton, KInput, KToggle } from '@/ui'

const props = defineProps<{ instance: Instance }>()
const MAX_CHARS = 2_000_000

const text = ref('')
const query = ref('')
const follow = ref(true)
const wrap = ref(true)
const box = ref<HTMLElement | null>(null)
let cursor = 0
let timer: ReturnType<typeof setInterval> | undefined
let polling = false

async function poll(): Promise<void> {
	if (polling) return
	polling = true
	try {
		const result = await gameLogs.latest(props.instance.id, cursor)
		if (result.new_file) text.value = ''
		cursor = result.cursor
		if (result.output) {
			text.value += result.output
			if (text.value.length > MAX_CHARS) text.value = text.value.slice(-MAX_CHARS)
			if (follow.value) {
				await nextTick()
				box.value?.scrollTo({ top: box.value.scrollHeight })
			}
		}
	} catch {
		// The log file does not exist until the game has run once.
	} finally {
		polling = false
	}
}

watch(
	() => props.instance.id,
	() => {
		text.value = ''
		cursor = 0
		clearInterval(timer)
		void poll()
		timer = setInterval(() => void poll(), 1000)
	},
	{ immediate: true },
)
onBeforeUnmount(() => clearInterval(timer))

interface Line {
	n: number
	text: string
	level: 'error' | 'warn' | 'info'
}

const lines = computed<Line[]>(() => {
	const needle = query.value.trim().toLowerCase()
	const out: Line[] = []
	text.value.split('\n').forEach((line, index) => {
		if (needle && !line.toLowerCase().includes(needle)) return
		const level = /\b(ERROR|FATAL|SEVERE)\b|Exception/.test(line)
			? 'error'
			: /\bWARN(ING)?\b/.test(line)
				? 'warn'
				: 'info'
		out.push({ n: index + 1, text: line, level })
	})
	return out.slice(-5000)
})

async function copyAll(): Promise<void> {
	await navigator.clipboard.writeText(text.value)
	toast({ title: 'Log copied', tone: 'success' })
}

function jumpToEnd(): void {
	follow.value = true
	box.value?.scrollTo({ top: box.value.scrollHeight })
}

function onScroll(): void {
	const el = box.value
	if (!el) return
	follow.value = el.scrollHeight - el.scrollTop - el.clientHeight < 40
}
</script>

<template>
	<section class="k-stack">
		<div class="k-row k-wrap">
			<KInput v-model="query" class="k-grow" :icon="Search" placeholder="Filter lines" />
			<label class="k-row" style="gap: 8px"
				><KToggle v-model="wrap" label="Wrap lines" />
				<span class="k-small k-muted">Wrap</span></label
			>
			<KButton icon-only label="Jump to the end" @click="jumpToEnd"><ArrowDownToLine /></KButton>
			<KButton icon-only label="Copy log" @click="copyAll"><Copy /></KButton>
			<KButton icon-only label="Clear view" @click="text = ''"><Trash2 /></KButton>
		</div>
		<div ref="box" class="logs k-selectable" :class="{ 'logs--wrap': wrap }" @scroll="onScroll">
			<p v-if="!text" class="k-faint">No log yet. Start the game and its output shows up here.</p>
			<div
				v-for="line in lines"
				:key="line.n"
				class="logs__line"
				:class="`logs__line--${line.level}`"
			>
				{{ line.text }}
			</div>
		</div>
	</section>
</template>

<style scoped>
.logs {
	height: calc(100vh - 330px);
	min-height: 260px;
	overflow: auto;
	padding: 12px 14px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius);
	background: color-mix(in srgb, var(--k-background) 80%, black);
	font-family: 'JetBrains Mono', 'Cascadia Mono', Consolas, monospace;
	font-size: 0.85em;
	line-height: 1.5;
}
.logs__line {
	white-space: pre;
}
.logs--wrap .logs__line {
	white-space: pre-wrap;
	overflow-wrap: anywhere;
}
.logs__line--warn {
	color: var(--k-warning);
}
.logs__line--error {
	color: var(--k-danger);
}
</style>
