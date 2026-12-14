<script setup lang="ts">
const model = defineModel<boolean>({ default: false })
defineProps<{ label: string; disabled?: boolean }>()
</script>

<template>
	<button
		type="button"
		role="switch"
		class="k-toggle"
		:aria-checked="model"
		:aria-label="label"
		:disabled="disabled"
		@click="model = !model"
	>
		<span class="k-toggle__knob" />
	</button>
</template>

<style scoped>
.k-toggle {
	position: relative;
	flex-shrink: 0;
	width: 42px;
	height: 24px;
	border-radius: 999px;
	border: 1px solid var(--k-border);
	background: var(--k-overlay);
	cursor: pointer;
	transition: background var(--k-fast) var(--k-ease);
}
.k-toggle[aria-checked='true'] {
	background: var(--k-accent);
	border-color: transparent;
}
.k-toggle:disabled {
	opacity: 0.5;
	cursor: not-allowed;
}
.k-toggle__knob {
	position: absolute;
	top: 3px;
	left: 3px;
	width: 16px;
	height: 16px;
	border-radius: 50%;
	background: var(--k-text);
	transition: transform var(--k-fast) var(--k-ease);
}
.k-toggle[aria-checked='true'] .k-toggle__knob {
	transform: translateX(18px);
	background: var(--k-on-accent);
}
</style>
