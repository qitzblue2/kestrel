<script setup lang="ts">
withDefaults(defineProps<{ size?: number; label?: string }>(), { size: 20, label: 'Loading' })
</script>

<template>
	<span class="k-spinner" role="status" :style="{ width: `${size}px`, height: `${size}px` }">
		<span class="k-visually-hidden">{{ label }}</span>
	</span>
</template>

<style scoped>
.k-spinner {
	display: inline-block;
	border-radius: 50%;
	border: 2.5px solid var(--k-overlay);
	border-top-color: var(--k-accent);
	animation: k-spin 0.8s linear infinite;
}
</style>
