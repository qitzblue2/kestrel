<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, type RouteLocationRaw } from 'vue-router'

const props = withDefaults(
	defineProps<{
		variant?: 'primary' | 'secondary' | 'ghost' | 'danger' | 'success'
		size?: 'sm' | 'md' | 'lg'
		to?: RouteLocationRaw
		disabled?: boolean
		loading?: boolean
		iconOnly?: boolean
		label?: string
		type?: 'button' | 'submit'
	}>(),
	{ variant: 'secondary', size: 'md', type: 'button', to: undefined, label: undefined },
)

const tag = computed(() => (props.to && !props.disabled ? RouterLink : 'button'))
</script>

<template>
	<component
		:is="tag"
		:to="to"
		:type="to ? undefined : type"
		class="k-btn"
		:class="[`k-btn--${variant}`, `k-btn--${size}`, { 'k-btn--icon': iconOnly }]"
		:disabled="disabled || loading || undefined"
		:aria-label="label"
		:title="iconOnly ? label : undefined"
		:aria-busy="loading || undefined"
	>
		<span v-if="loading" class="k-btn__spinner" aria-hidden="true" />
		<slot />
	</component>
</template>

<style scoped>
.k-btn {
	display: inline-flex;
	align-items: center;
	justify-content: center;
	gap: 0.5em;
	height: var(--k-control-h);
	padding: 0 calc(14px * var(--k-space));
	border-radius: var(--k-radius-sm);
	border: 1px solid transparent;
	font-weight: 650;
	white-space: nowrap;
	cursor: pointer;
	text-decoration: none;
	transition:
		background var(--k-fast) var(--k-ease),
		filter var(--k-fast) var(--k-ease),
		transform var(--k-fast) var(--k-ease);
}
.k-btn:hover {
	text-decoration: none;
}
.k-btn:active:not(:disabled) {
	transform: translateY(1px) scale(0.985);
}
.k-btn:disabled {
	opacity: 0.5;
	cursor: not-allowed;
}
.k-btn :deep(svg) {
	width: 1.15em;
	height: 1.15em;
	flex-shrink: 0;
}
.k-btn--sm {
	height: calc(var(--k-control-h) * 0.8);
	padding: 0 calc(10px * var(--k-space));
	font-size: 0.92em;
}
.k-btn--lg {
	height: calc(var(--k-control-h) * 1.2);
	padding: 0 calc(20px * var(--k-space));
	font-size: 1.05em;
}
.k-btn--icon {
	width: var(--k-control-h);
	padding: 0;
}
.k-btn--icon.k-btn--sm {
	width: calc(var(--k-control-h) * 0.8);
}
.k-btn--icon.k-btn--lg {
	width: calc(var(--k-control-h) * 1.2);
}
.k-btn--primary {
	background: var(--k-accent);
	color: var(--k-on-accent);
}
.k-btn--primary:hover:not(:disabled) {
	filter: brightness(1.08);
}
.k-btn--secondary {
	background: var(--k-card-raised);
	border-color: var(--k-border);
	color: var(--k-text);
}
.k-btn--secondary:hover:not(:disabled) {
	background: var(--k-overlay);
}
.k-btn--ghost {
	background: transparent;
	color: var(--k-muted);
}
.k-btn--ghost:hover:not(:disabled) {
	background: var(--k-card-raised);
	color: var(--k-text);
}
.k-btn--danger {
	background: color-mix(in srgb, var(--k-danger) 16%, transparent);
	color: var(--k-danger);
}
.k-btn--danger:hover:not(:disabled) {
	background: var(--k-danger);
	color: #fff;
}
.k-btn--success {
	background: var(--k-success);
	color: #06140b;
}
.k-btn__spinner {
	width: 1em;
	height: 1em;
	border-radius: 50%;
	border: 2px solid currentColor;
	border-right-color: transparent;
	animation: k-spin 0.7s linear infinite;
}
</style>
