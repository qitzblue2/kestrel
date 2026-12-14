import { computed, ref } from 'vue'

import { jobs as jobApi } from '@/engine/api'
import { onEngineEvent } from '@/engine/events'
import type { InstallJob } from '@/engine/types'

import { runQueuedExtras } from '@/lib/extras'

import { refreshInstances } from './library'
import { showError, toast } from './toasts'

export const jobList = ref<InstallJob[]>([])
export const activeJobs = computed(() =>
	jobList.value.filter((job) => job.status === 'queued' || job.status === 'running'),
)

const seen = new Map<string, string>()

export function jobTitle(job: InstallJob): string {
	return job.display?.title || job.kind.replace(/_/g, ' ')
}

export function jobFraction(job: InstallJob): number | null {
	if (!job.progress || !job.progress.total) return null
	return job.progress.current / job.progress.total
}

export async function refreshJobs(): Promise<void> {
	try {
		const list = await jobApi.list(true)
		for (const job of list) {
			const before = seen.get(job.job_id)
			if (before && before !== job.status) {
				if (job.status === 'succeeded') {
					toast({ title: 'Ready to play', text: jobTitle(job), tone: 'success' })
					void refreshInstances()
				} else if (job.status === 'failed') {
					toast({
						title: 'Install failed',
						text: job.error?.message ?? jobTitle(job),
						tone: 'danger',
					})
				}
			}
			seen.set(job.job_id, job.status)
			// Checked on every refresh, not only on a change, so it also works after a restart.
			if (job.finished) void runQueuedExtras(job)
		}
		jobList.value = list.sort((a, b) => b.created.localeCompare(a.created))
	} catch (error) {
		console.error('Could not list downloads', error)
	}
}

export async function cancelJob(job: InstallJob): Promise<void> {
	await jobApi.cancel(job.job_id).catch((error) => showError(error, 'Could not cancel'))
	await refreshJobs()
}

export async function retryJob(job: InstallJob): Promise<void> {
	await jobApi.retry(job.job_id).catch((error) => showError(error, 'Could not retry'))
	await refreshJobs()
}

export async function dismissJob(job: InstallJob): Promise<void> {
	await jobApi.dismiss(job.job_id).catch((error) => showError(error, 'Could not clear'))
	await refreshJobs()
}

let timer: ReturnType<typeof setTimeout> | undefined
let last = 0

/** Install events arrive many times a second; refresh at most about four times a second. */
function refreshThrottled(): void {
	const wait = Math.max(0, 250 - (Date.now() - last))
	clearTimeout(timer)
	timer = setTimeout(() => {
		last = Date.now()
		void refreshJobs()
	}, wait)
}

export function connectJobs(): void {
	onEngineEvent('install_job', refreshThrottled)
	void refreshJobs()
}
