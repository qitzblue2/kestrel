<script setup lang="ts">
import type { Component } from 'vue'

defineProps<{ icon?: Component; title: string; text?: string }>()
</script>

<template>
	<div class="k-empty">
		<component :is="icon" v-if="icon" class="k-empty__icon" aria-hidden="true" />
		<h3>{{ title }}</h3>
		<p v-if="text" class="k-muted">{{ text }}</p>
		<div v-if="$slots.default" class="k-row"><slot /></div>
	</div>
</template>

<style scoped>
.k-empty {
	display: flex;
	flex-direction: column;
	align-items: center;
	text-align: center;
	gap: 8px;
	padding: calc(var(--k-pad) * 2.5) var(--k-pad);
	border: 1px dashed var(--k-border);
	border-radius: var(--k-radius);
}
.k-empty__icon {
	width: 40px;
	height: 40px;
	color: var(--k-faint);
	margin-bottom: 4px;
}
p {
	max-width: 46ch;
}
</style>
