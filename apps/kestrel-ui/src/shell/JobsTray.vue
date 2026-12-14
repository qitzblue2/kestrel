<script setup lang="ts">
import { Download, RotateCcw, X } from 'lucide-vue-next'
import { computed, onBeforeUnmount, ref } from 'vue'

import type { InstallJob } from '@/engine/types'
import {
	activeJobs,
	cancelJob,
	dismissJob,
	jobFraction,
	jobList,
	jobTitle,
	retryJob,
} from '@/stores/jobs'
import { KButton, KProgress } from '@/ui'

const open = ref(false)
const root = ref<HTMLElement | null>(null)

const overall = computed(() => {
	const fractions = activeJobs.value.map(jobFraction)
	if (fractions.length === 0 || fractions.some((value) => value === null)) return null
	return fractions.reduce<number>((sum, value) => sum + (value ?? 0), 0) / fractions.length
})

const STATUS: Record<InstallJob['status'], string> = {
	queued: 'Waiting',
	running: 'Installing',
	succeeded: 'Done',
	failed: 'Failed',
	interrupted: 'Interrupted',
	canceled: 'Cancelled',
}

function onDocument(event: MouseEvent): void {
	if (root.value && !root.value.contains(event.target as Node)) close()
}
function close(): void {
	open.value = false
	document.removeEventListener('mousedown', onDocument)
}
function toggle(): void {
	if (open.value) return close()
	open.value = true
	document.addEventListener('mousedown', onDocument)
}
onBeforeUnmount(() => document.removeEventListener('mousedown', onDocument))

function phase(job: InstallJob): string {
	if (job.status === 'failed') return job.error?.message ?? 'Failed'
	if (job.status !== 'running') return STATUS[job.status]
	const fraction = jobFraction(job)
	const label = job.phase ? job.phase.replace(/_/g, ' ') : 'Installing'
	return fraction === null ? label : `${label} · ${Math.round(fraction * 100)}%`
}
</script>

<template>
	<div v-if="jobList.length" ref="root" class="jobs" @keydown.esc="close">
		<button
			type="button"
			class="jobs__button"
			:class="{ 'jobs__button--busy': activeJobs.length }"
			:aria-expanded="open"
			:aria-label="activeJobs.length ? `${activeJobs.length} downloads in progress` : 'Downloads'"
			:title="activeJobs.length ? `${activeJobs.length} downloading` : 'Downloads'"
			@click="toggle"
		>
			<Download aria-hidden="true" />
			<span v-if="activeJobs.length" class="jobs__count">{{ activeJobs.length }}</span>
			<span
				v-if="activeJobs.length"
				class="jobs__bar"
				:style="{ width: overall === null ? '100%' : `${overall * 100}%` }"
				:class="{ 'jobs__bar--busy': overall === null }"
			/>
		</button>
		<div v-if="open" class="jobs__panel" role="dialog" aria-label="Downloads">
			<div class="jobs__head k-section-title">Downloads</div>
			<ul class="jobs__list">
				<li v-for="job in jobList.slice(0, 20)" :key="job.job_id" class="jobs__item">
					<div class="k-row">
						<div class="k-grow">
							<div class="k-truncate jobs__title">{{ jobTitle(job) }}</div>
							<div
								class="k-small k-truncate"
								:class="job.status === 'failed' ? 'jobs__error' : 'k-muted'"
								:title="phase(job)"
							>
								{{ phase(job) }}
							</div>
						</div>
						<KButton
							v-if="job.can_cancel && (job.status === 'running' || job.status === 'queued')"
							size="sm"
							variant="ghost"
							icon-only
							label="Cancel"
							@click="cancelJob(job)"
						>
							<X />
						</KButton>
						<KButton
							v-if="job.status === 'failed' || job.status === 'interrupted'"
							size="sm"
							variant="ghost"
							icon-only
							label="Try again"
							@click="retryJob(job)"
						>
							<RotateCcw />
						</KButton>
						<KButton
							v-if="job.status !== 'running' && job.status !== 'queued'"
							size="sm"
							variant="ghost"
							icon-only
							label="Clear"
							@click="dismissJob(job)"
						>
							<X />
						</KButton>
					</div>
					<KProgress
						v-if="job.status === 'running' || job.status === 'queued'"
						:value="jobFraction(job)"
						:label="jobTitle(job)"
					/>
				</li>
			</ul>
		</div>
	</div>
</template>

<style scoped>
.jobs {
	position: relative;
}
.jobs__button {
	position: relative;
	display: flex;
	align-items: center;
	gap: 6px;
	height: 30px;
	padding: 0 10px;
	border: 1px solid var(--k-border);
	border-radius: 999px;
	background: var(--k-surface);
	color: var(--k-muted);
	font: inherit;
	font-weight: 700;
	cursor: pointer;
	overflow: hidden;
}
.jobs__button--busy {
	color: var(--k-accent);
}
.jobs__button svg {
	width: 16px;
	height: 16px;
}
.jobs__bar {
	position: absolute;
	left: 0;
	bottom: 0;
	height: 2px;
	background: var(--k-accent);
	transition: width 300ms var(--k-ease);
}
.jobs__bar--busy {
	opacity: 0.5;
}
.jobs__panel {
	position: absolute;
	right: 0;
	top: calc(100% + 8px);
	z-index: 50;
	width: 360px;
	max-height: 60vh;
	overflow-y: auto;
	padding: 10px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius);
	background: var(--k-surface);
	box-shadow: var(--k-shadow);
	animation: k-rise var(--k-medium) var(--k-ease);
}
.jobs__head {
	padding: 4px 6px 8px;
}
.jobs__list {
	list-style: none;
	margin: 0;
	padding: 0;
	display: flex;
	flex-direction: column;
	gap: 4px;
}
.jobs__item {
	display: flex;
	flex-direction: column;
	gap: 6px;
	padding: 8px;
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
}
.jobs__title {
	font-weight: 650;
}
.jobs__error {
	color: var(--k-danger);
}
</style>
