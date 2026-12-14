import { reactive } from 'vue'

import { errorMessage } from '@/engine/ipc'

export type ToastTone = 'info' | 'success' | 'warning' | 'danger'

export interface Toast {
	id: number
	title: string
	text?: string
	tone: ToastTone
	action?: { label: string; run: () => void }
}

export const toasts = reactive<Toast[]>([])
let nextId = 1

export function dismissToast(id: number): void {
	const index = toasts.findIndex((toast) => toast.id === id)
	if (index >= 0) toasts.splice(index, 1)
}

export function toast(
	input: Omit<Toast, 'id' | 'tone'> & { tone?: ToastTone; duration?: number },
): number {
	const id = nextId++
	toasts.push({
		id,
		tone: input.tone ?? 'info',
		title: input.title,
		text: input.text,
		action: input.action,
	})
	if (toasts.length > 5) toasts.shift()
	const duration = input.duration ?? (input.tone === 'danger' ? 9000 : 5000)
	if (duration > 0) setTimeout(() => dismissToast(id), duration)
	return id
}

/** Shows an error as a toast; returns nothing so it can be used in `.catch(showError)`. */
export function showError(error: unknown, title = 'Something went wrong'): void {
	console.error(error)
	toast({ title, text: errorMessage(error), tone: 'danger' })
}
