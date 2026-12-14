<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{ value: number | null; max?: number; label: string }>()
const percent = computed(() =>
	props.value === null ? null : Math.max(0, Math.min(100, (props.value / (props.max || 1)) * 100)),
)
</script>

<template>
	<div
		class="k-progress"
		role="progressbar"
		:aria-label="label"
		:aria-valuenow="percent === null ? undefined : Math.round(percent)"
		aria-valuemin="0"
		aria-valuemax="100"
		:class="{ 'k-progress--busy': percent === null }"
	>
		<div class="k-progress__fill" :style="{ width: percent === null ? '35%' : `${percent}%` }" />
	</div>
</template>

<style scoped>
.k-progress {
	height: 6px;
	border-radius: 999px;
	background: var(--k-overlay);
	overflow: hidden;
}
.k-progress__fill {
	height: 100%;
	border-radius: 999px;
	background: var(--k-accent);
	transition: width 300ms var(--k-ease);
}
.k-progress--busy .k-progress__fill {
	animation: k-busy 1.2s ease-in-out infinite;
}
@keyframes k-busy {
	from {
		transform: translateX(-100%);
	}
	to {
		transform: translateX(300%);
	}
}
</style>
