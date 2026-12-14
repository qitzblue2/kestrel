<script setup lang="ts" generic="T extends string | number | null">
import { ChevronDown } from 'lucide-vue-next'

const model = defineModel<T>({ required: true })
defineProps<{
	options: { value: T; label: string; disabled?: boolean }[]
	label?: string
}>()
</script>

<template>
	<label class="k-select">
		<select v-model="model" :aria-label="label">
			<option
				v-for="option in options"
				:key="String(option.value)"
				:value="option.value"
				:disabled="option.disabled"
			>
				{{ option.label }}
			</option>
		</select>
		<ChevronDown class="k-select__chevron" aria-hidden="true" />
	</label>
</template>

<style scoped>
.k-select {
	position: relative;
	display: inline-flex;
	min-width: 140px;
}
select {
	appearance: none;
	width: 100%;
	height: var(--k-control-h);
	padding: 0 34px 0 calc(12px * var(--k-space));
	background: var(--k-card-raised);
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm);
	cursor: pointer;
	outline: none;
}
select:focus-visible {
	border-color: var(--k-accent);
}
option {
	background: var(--k-surface);
	color: var(--k-text);
}
.k-select__chevron {
	position: absolute;
	right: 10px;
	top: 50%;
	width: 16px;
	height: 16px;
	transform: translateY(-50%);
	color: var(--k-faint);
	pointer-events: none;
}
</style>
