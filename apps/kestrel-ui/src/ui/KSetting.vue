<script setup lang="ts">
defineProps<{ title: string; description?: string; stacked?: boolean }>()
</script>

<template>
	<div class="k-setting" :class="{ 'k-setting--stacked': stacked }">
		<div class="k-setting__text">
			<div class="k-setting__title">{{ title }}</div>
			<p v-if="description" class="k-setting__description">{{ description }}</p>
			<slot name="extra" />
		</div>
		<div class="k-setting__control"><slot /></div>
	</div>
</template>

<style scoped>
.k-setting {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: calc(var(--k-gap) * 2);
	padding: calc(12px * var(--k-space)) 0;
	border-bottom: 1px solid color-mix(in srgb, var(--k-border) 60%, transparent);
}
.k-setting:last-child {
	border-bottom: 0;
}
.k-setting--stacked {
	flex-direction: column;
	align-items: stretch;
	gap: 10px;
}
.k-setting__text {
	min-width: 0;
}
.k-setting__title {
	font-weight: 650;
}
.k-setting__description {
	color: var(--k-muted);
	font-size: 0.92em;
	max-width: 62ch;
}
.k-setting__control {
	display: flex;
	align-items: center;
	gap: 8px;
	flex-shrink: 0;
}
.k-setting--stacked .k-setting__control {
	flex-shrink: 1;
}
</style>
