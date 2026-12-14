<script setup lang="ts">
const model = defineModel<number>({ required: true })
withDefaults(
	defineProps<{ min: number; max: number; step?: number; label: string; unit?: string }>(),
	{ step: 1, unit: '' },
)
</script>

<template>
	<div class="k-slider">
		<input
			v-model.number="model"
			type="range"
			:min="min"
			:max="max"
			:step="step"
			:aria-label="label"
			:style="{ '--fill': `${((model - min) / (max - min || 1)) * 100}%` }"
		/>
		<output class="k-slider__value k-tabular">{{ model }}{{ unit }}</output>
	</div>
</template>

<style scoped>
.k-slider {
	display: flex;
	align-items: center;
	gap: 12px;
	min-width: 220px;
}
input {
	flex: 1;
	appearance: none;
	height: 6px;
	border-radius: 999px;
	background: linear-gradient(to right, var(--k-accent) var(--fill), var(--k-overlay) var(--fill));
	cursor: pointer;
}
input::-webkit-slider-thumb {
	appearance: none;
	width: 18px;
	height: 18px;
	border-radius: 50%;
	background: var(--k-text);
	border: 3px solid var(--k-accent);
}
.k-slider__value {
	min-width: 64px;
	text-align: right;
	color: var(--k-muted);
}
</style>
