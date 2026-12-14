<script setup lang="ts" generic="T extends string">
import type { Component } from 'vue'

const model = defineModel<T>({ required: true })
defineProps<{ tabs: { id: T; label: string; icon?: Component; count?: number }[]; label: string }>()
</script>

<template>
	<div class="k-tabs" role="tablist" :aria-label="label">
		<button
			v-for="tab in tabs"
			:key="tab.id"
			type="button"
			role="tab"
			class="k-tabs__tab"
			:aria-selected="model === tab.id"
			@click="model = tab.id"
		>
			<component :is="tab.icon" v-if="tab.icon" aria-hidden="true" />
			{{ tab.label }}
			<span v-if="tab.count !== undefined" class="k-tabs__count">{{ tab.count }}</span>
		</button>
	</div>
</template>

<style scoped>
.k-tabs {
	display: inline-flex;
	flex-wrap: wrap;
	gap: 4px;
	padding: 4px;
	background: var(--k-card);
	border: 1px solid var(--k-border);
	border-radius: calc(var(--k-radius-sm) + 4px);
}
.k-tabs__tab {
	display: inline-flex;
	align-items: center;
	gap: 6px;
	height: calc(var(--k-control-h) * 0.85);
	padding: 0 calc(12px * var(--k-space));
	border: 0;
	border-radius: var(--k-radius-sm);
	background: transparent;
	color: var(--k-muted);
	font-weight: 650;
	cursor: pointer;
	transition:
		background var(--k-fast),
		color var(--k-fast);
}
.k-tabs__tab:hover {
	color: var(--k-text);
}
.k-tabs__tab[aria-selected='true'] {
	background: var(--k-accent-soft);
	color: var(--k-accent);
}
.k-tabs__tab svg {
	width: 1.05em;
	height: 1.05em;
}
.k-tabs__count {
	font-size: 0.8em;
	padding: 1px 7px;
	border-radius: 999px;
	background: var(--k-overlay);
	color: var(--k-muted);
}
</style>
