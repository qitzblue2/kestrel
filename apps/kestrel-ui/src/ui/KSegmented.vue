<script setup lang="ts" generic="T extends string | number">
import type { Component } from 'vue'

const model = defineModel<T>({ required: true })
defineProps<{
	options: { value: T; label: string; icon?: Component }[]
	label: string
	iconOnly?: boolean
}>()
</script>

<template>
	<div class="k-seg" role="radiogroup" :aria-label="label">
		<button
			v-for="option in options"
			:key="String(option.value)"
			type="button"
			role="radio"
			class="k-seg__option"
			:aria-checked="model === option.value"
			:aria-label="iconOnly ? option.label : undefined"
			:title="iconOnly ? option.label : undefined"
			@click="model = option.value"
		>
			<component :is="option.icon" v-if="option.icon" aria-hidden="true" />
			<span v-if="!iconOnly">{{ option.label }}</span>
		</button>
	</div>
</template>

<style scoped>
.k-seg {
	display: inline-flex;
	padding: 3px;
	gap: 2px;
	background: var(--k-card-raised);
	border: 1px solid var(--k-border);
	border-radius: calc(var(--k-radius-sm) + 3px);
}
.k-seg__option {
	display: inline-flex;
	align-items: center;
	gap: 6px;
	height: calc(var(--k-control-h) - 8px);
	padding: 0 12px;
	border: 0;
	border-radius: var(--k-radius-sm);
	background: transparent;
	color: var(--k-muted);
	font-weight: 600;
	cursor: pointer;
}
.k-seg__option[aria-checked='true'] {
	background: var(--k-overlay);
	color: var(--k-text);
}
.k-seg__option svg {
	width: 16px;
	height: 16px;
}
</style>
