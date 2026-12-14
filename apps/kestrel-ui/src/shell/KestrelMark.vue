<script setup lang="ts">
withDefaults(defineProps<{ size?: number }>(), { size: 28 })
</script>

<template>
	<svg
		class="kestrel-mark"
		viewBox="64 64 896 896"
		:width="size"
		:height="size"
		role="img"
		aria-label="Kestrel Launcher"
	>
		<rect x="64" y="64" width="896" height="896" rx="200" class="kestrel-mark__tile" />
		<path d="M232 560 L512 300 L792 560 L652 520 L512 740 L372 520 Z" class="kestrel-mark__wings" />
		<path d="M512 300 L572 520 L512 740 L452 520 Z" class="kestrel-mark__body" />
	</svg>
</template>

<style scoped>
.kestrel-mark {
	flex-shrink: 0;
}
.kestrel-mark__tile {
	fill: var(--k-accent);
}
.kestrel-mark__wings {
	fill: color-mix(in srgb, var(--k-on-accent) 12%, #fffaf3);
}
.kestrel-mark__body {
	fill: color-mix(in srgb, var(--k-accent) 35%, #fffaf3);
}
</style>
