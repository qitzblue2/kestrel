<script setup lang="ts">
import { X } from 'lucide-vue-next'
import { nextTick, ref, watch } from 'vue'

const open = defineModel<boolean>('open', { default: false })
const props = withDefaults(
	defineProps<{ title: string; width?: string; dismissible?: boolean }>(),
	{ width: '520px', dismissible: true },
)
const emit = defineEmits<{ close: [] }>()
const dialog = ref<HTMLDialogElement | null>(null)

watch(
	open,
	async (value) => {
		await nextTick()
		if (!dialog.value) return
		if (value && !dialog.value.open) dialog.value.showModal()
		if (!value && dialog.value.open) dialog.value.close()
	},
	{ immediate: true },
)

function close(): void {
	if (!props.dismissible) return
	open.value = false
	emit('close')
}

function onCancel(event: Event): void {
	event.preventDefault()
	close()
}

function onBackdrop(event: MouseEvent): void {
	if (event.target === dialog.value) close()
}
</script>

<template>
	<dialog
		ref="dialog"
		class="k-modal"
		:style="{ '--width': width }"
		:aria-label="title"
		@cancel="onCancel"
		@mousedown="onBackdrop"
	>
		<div v-if="open" class="k-modal__panel">
			<header class="k-modal__header">
				<h2>{{ title }}</h2>
				<button
					v-if="dismissible"
					class="k-modal__close"
					type="button"
					aria-label="Close"
					@click="close"
				>
					<X />
				</button>
			</header>
			<div class="k-modal__body">
				<slot />
			</div>
			<footer v-if="$slots.footer" class="k-modal__footer">
				<slot name="footer" />
			</footer>
		</div>
	</dialog>
</template>

<style scoped>
.k-modal {
	padding: 0;
	border: 0;
	background: transparent;
	color: inherit;
	max-width: calc(100vw - 48px);
	max-height: calc(100vh - 48px);
}
.k-modal::backdrop {
	background: rgb(0 0 0 / 0.55);
	backdrop-filter: blur(3px);
	animation: k-fade var(--k-medium) var(--k-ease);
}
.k-modal__panel {
	width: var(--width);
	max-width: 100%;
	max-height: calc(100vh - 48px);
	display: flex;
	flex-direction: column;
	background: var(--k-surface);
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius);
	box-shadow: var(--k-shadow);
	animation: k-rise var(--k-medium) var(--k-ease);
}
.k-modal__header {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 12px;
	padding: var(--k-pad) var(--k-pad) 0;
}
.k-modal__close {
	display: grid;
	place-items: center;
	width: 32px;
	height: 32px;
	border-radius: 50%;
	border: 0;
	background: var(--k-raised);
	color: var(--k-muted);
	cursor: pointer;
}
.k-modal__close:hover {
	color: var(--k-text);
	background: var(--k-overlay);
}
.k-modal__close svg {
	width: 16px;
	height: 16px;
}
.k-modal__body {
	padding: var(--k-pad);
	overflow-y: auto;
	display: flex;
	flex-direction: column;
	gap: var(--k-gap);
}
.k-modal__footer {
	display: flex;
	justify-content: flex-end;
	gap: 8px;
	padding: 0 var(--k-pad) var(--k-pad);
}
</style>
