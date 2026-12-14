<script setup lang="ts">
defineProps<{ tone?: 'neutral' | 'accent' | 'success' | 'warning' | 'danger' | 'info' }>()
</script>

<template>
	<span class="k-chip" :class="`k-chip--${tone ?? 'neutral'}`"><slot /></span>
</template>

<style scoped>
.k-chip {
	display: inline-flex;
	align-items: center;
	gap: 4px;
	height: 22px;
	padding: 0 8px;
	border-radius: 999px;
	font-size: 0.8em;
	font-weight: 650;
	white-space: nowrap;
	background: var(--k-overlay);
	color: var(--k-muted);
}
.k-chip :deep(svg) {
	width: 12px;
	height: 12px;
}
.k-chip--accent {
	background: var(--k-accent-soft);
	color: var(--k-accent);
}
.k-chip--success {
	background: color-mix(in srgb, var(--k-success) 16%, transparent);
	color: var(--k-success);
}
.k-chip--warning {
	background: color-mix(in srgb, var(--k-warning) 16%, transparent);
	color: var(--k-warning);
}
.k-chip--danger {
	background: color-mix(in srgb, var(--k-danger) 16%, transparent);
	color: var(--k-danger);
}
.k-chip--info {
	background: color-mix(in srgb, var(--k-info) 16%, transparent);
	color: var(--k-info);
}
</style>
