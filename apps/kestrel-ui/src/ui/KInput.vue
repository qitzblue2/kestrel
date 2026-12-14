<script setup lang="ts">
import type { Component } from 'vue'

const model = defineModel<string | number>({ default: '' })
withDefaults(
	defineProps<{
		icon?: Component
		placeholder?: string
		type?: string
		label?: string
		multiline?: boolean
		rows?: number
		monospace?: boolean
		min?: number
		max?: number
		step?: number
	}>(),
	{
		type: 'text',
		rows: 4,
		icon: undefined,
		placeholder: undefined,
		label: undefined,
		min: undefined,
		max: undefined,
		step: undefined,
	},
)
</script>

<template>
	<label class="k-input" :class="{ 'k-input--multiline': multiline, 'k-input--mono': monospace }">
		<component :is="icon" v-if="icon" class="k-input__icon" aria-hidden="true" />
		<textarea
			v-if="multiline"
			v-model="model"
			:rows="rows"
			:placeholder="placeholder"
			:aria-label="label ?? placeholder"
			spellcheck="false"
		/>
		<input
			v-else
			v-model="model"
			:type="type"
			:placeholder="placeholder"
			:aria-label="label ?? placeholder"
			:min="min"
			:max="max"
			:step="step"
			autocomplete="off"
			spellcheck="false"
		/>
		<slot name="end" />
	</label>
</template>

<style scoped>
.k-input {
	display: flex;
	align-items: center;
	gap: 8px;
	min-height: var(--k-control-h);
	padding: 0 calc(12px * var(--k-space));
	background: var(--k-card-raised);
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm);
	transition: border-color var(--k-fast);
}
.k-input:focus-within {
	border-color: var(--k-accent);
}
/* The box itself shows focus, so the text field inside does not draw a second ring. */
.k-input input:focus-visible,
.k-input textarea:focus-visible {
	box-shadow: none;
}
.k-input--multiline {
	align-items: stretch;
	padding: calc(8px * var(--k-space)) calc(12px * var(--k-space));
}
.k-input__icon {
	width: 1.1em;
	height: 1.1em;
	color: var(--k-faint);
	flex-shrink: 0;
}
input,
textarea {
	flex: 1;
	min-width: 0;
	background: transparent;
	border: 0;
	outline: none;
	resize: vertical;
}
input::placeholder,
textarea::placeholder {
	color: var(--k-faint);
}
.k-input--mono input,
.k-input--mono textarea {
	font-family: ui-monospace, 'Cascadia Code', Consolas, monospace;
	font-size: 0.92em;
}
</style>
