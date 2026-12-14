<script setup lang="ts">
import { CircleAlert, CircleCheck, Info, TriangleAlert, X } from 'lucide-vue-next'

import { dismissToast, toasts, type ToastTone } from '@/stores/toasts'

const ICONS: Record<ToastTone, typeof Info> = {
	info: Info,
	success: CircleCheck,
	warning: TriangleAlert,
	danger: CircleAlert,
}
</script>

<template>
	<div class="toasts" aria-live="polite">
		<TransitionGroup name="toast">
			<div
				v-for="item in toasts"
				:key="item.id"
				class="toast"
				:class="`toast--${item.tone}`"
				:role="item.tone === 'danger' ? 'alert' : 'status'"
			>
				<component :is="ICONS[item.tone]" class="toast__icon" aria-hidden="true" />
				<div class="toast__body">
					<div class="toast__title">{{ item.title }}</div>
					<div v-if="item.text" class="toast__text k-selectable">{{ item.text }}</div>
					<button
						v-if="item.action"
						type="button"
						class="toast__action"
						@click="
							() => {
								item.action!.run()
								dismissToast(item.id)
							}
						"
					>
						{{ item.action.label }}
					</button>
				</div>
				<button
					type="button"
					class="toast__close"
					aria-label="Dismiss"
					@click="dismissToast(item.id)"
				>
					<X />
				</button>
			</div>
		</TransitionGroup>
	</div>
</template>

<style scoped>
.toasts {
	position: fixed;
	right: 16px;
	bottom: 16px;
	z-index: 90;
	display: flex;
	flex-direction: column;
	gap: 8px;
	width: min(380px, calc(100vw - 32px));
	pointer-events: none;
}
.toast {
	display: flex;
	gap: 10px;
	padding: 12px;
	border: 1px solid var(--k-border);
	border-left: 3px solid var(--tone);
	border-radius: var(--k-radius-sm);
	background: var(--k-surface);
	box-shadow: var(--k-shadow);
	pointer-events: auto;
}
.toast--info {
	--tone: var(--k-info);
}
.toast--success {
	--tone: var(--k-success);
}
.toast--warning {
	--tone: var(--k-warning);
}
.toast--danger {
	--tone: var(--k-danger);
}
.toast__icon {
	width: 18px;
	height: 18px;
	flex-shrink: 0;
	color: var(--tone);
	margin-top: 1px;
}
.toast__body {
	flex: 1;
	min-width: 0;
}
.toast__title {
	font-weight: 700;
}
.toast__text {
	margin-top: 2px;
	color: var(--k-muted);
	font-size: 0.92em;
	overflow-wrap: anywhere;
	white-space: pre-wrap;
	max-height: 8em;
	overflow-y: auto;
}
.toast__action {
	margin-top: 8px;
	padding: 0;
	border: 0;
	background: none;
	color: var(--k-accent);
	font: inherit;
	font-weight: 700;
	cursor: pointer;
}
.toast__close {
	align-self: flex-start;
	display: grid;
	place-items: center;
	width: 22px;
	height: 22px;
	border: 0;
	border-radius: 50%;
	background: transparent;
	color: var(--k-faint);
	cursor: pointer;
}
.toast__close:hover {
	background: var(--k-raised);
	color: var(--k-text);
}
.toast__close svg {
	width: 14px;
	height: 14px;
}
.toast-enter-active,
.toast-leave-active {
	transition: all 180ms var(--k-ease);
}
.toast-enter-from,
.toast-leave-to {
	opacity: 0;
	transform: translateX(16px);
}
</style>
