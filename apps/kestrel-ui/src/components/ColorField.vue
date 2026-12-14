<script setup lang="ts">
import { computed } from 'vue'

import { isColor } from '@/prefs/model'

const model = defineModel<string>({ required: true })
defineProps<{ label: string }>()

/** The native picker only understands #rrggbb. */
const hex = computed(() => (/^#[0-9a-f]{6}$/i.test(model.value) ? model.value : '#000000'))
const valid = computed(() => isColor(model.value))

function onText(event: Event): void {
	const value = (event.target as HTMLInputElement).value.trim()
	if (isColor(value)) model.value = value
}
</script>

<template>
	<div class="color" :class="{ 'color--bad': !valid }">
		<input
			type="color"
			:value="hex"
			:aria-label="`${label} picker`"
			@input="model = ($event.target as HTMLInputElement).value"
		/>
		<input type="text" :value="model" :aria-label="label" spellcheck="false" @change="onText" />
	</div>
</template>

<style scoped>
.color {
	display: flex;
	align-items: center;
	gap: 6px;
	height: var(--k-control-h);
	padding: 0 6px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
}
.color--bad {
	border-color: var(--k-danger);
}
.color input[type='color'] {
	width: 26px;
	height: 26px;
	padding: 0;
	border: 0;
	border-radius: 50%;
	background: none;
	cursor: pointer;
}
.color input[type='color']::-webkit-color-swatch-wrapper {
	padding: 0;
}
.color input[type='color']::-webkit-color-swatch {
	border: 1px solid var(--k-border);
	border-radius: 50%;
}
.color input[type='text'] {
	width: 96px;
	border: 0;
	background: transparent;
	color: var(--k-text);
	font-family: ui-monospace, Consolas, monospace;
	font-size: 0.9em;
	outline: none;
}
</style>
