<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'

import type { MenuItem } from './types'

defineProps<{ items: MenuItem[]; label: string; align?: 'left' | 'right' }>()
const open = ref(false)
const root = ref<HTMLElement | null>(null)

function onDocument(event: MouseEvent): void {
	if (root.value && !root.value.contains(event.target as Node)) open.value = false
}
function toggle(): void {
	open.value = !open.value
	if (open.value) document.addEventListener('mousedown', onDocument)
	else document.removeEventListener('mousedown', onDocument)
}
function run(item: MenuItem): void {
	open.value = false
	document.removeEventListener('mousedown', onDocument)
	item.action()
}
onBeforeUnmount(() => document.removeEventListener('mousedown', onDocument))
</script>

<template>
	<div ref="root" class="k-menu" @keydown.esc="open = false">
		<span @click="toggle"><slot :open="open" /></span>
		<div
			v-if="open"
			class="k-menu__list"
			:class="`k-menu__list--${align ?? 'right'}`"
			role="menu"
			:aria-label="label"
		>
			<button
				v-for="item in items"
				:key="item.label"
				type="button"
				role="menuitem"
				class="k-menu__item"
				:class="{ 'k-menu__item--danger': item.danger }"
				:disabled="item.disabled"
				@click="run(item)"
			>
				<component :is="item.icon" v-if="item.icon" aria-hidden="true" />
				{{ item.label }}
			</button>
		</div>
	</div>
</template>

<style scoped>
.k-menu {
	position: relative;
	display: inline-flex;
}
.k-menu__list {
	position: absolute;
	top: calc(100% + 6px);
	z-index: 50;
	min-width: 210px;
	padding: 6px;
	display: flex;
	flex-direction: column;
	background: var(--k-surface);
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm);
	box-shadow: var(--k-shadow);
	animation: k-rise var(--k-medium) var(--k-ease);
}
.k-menu__list--right {
	right: 0;
}
.k-menu__list--left {
	left: 0;
}
.k-menu__item {
	display: flex;
	align-items: center;
	gap: 10px;
	padding: 8px 10px;
	border: 0;
	border-radius: var(--k-radius-xs);
	background: transparent;
	text-align: left;
	font-weight: 550;
	cursor: pointer;
}
.k-menu__item:hover:not(:disabled) {
	background: var(--k-raised);
}
.k-menu__item:disabled {
	opacity: 0.5;
	cursor: not-allowed;
}
.k-menu__item svg {
	width: 16px;
	height: 16px;
	color: var(--k-muted);
}
.k-menu__item--danger,
.k-menu__item--danger svg {
	color: var(--k-danger);
}
</style>
