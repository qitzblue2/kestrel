<script setup lang="ts">
import { Box } from 'lucide-vue-next'
import { ref, watch } from 'vue'

const props = withDefaults(
	defineProps<{ src?: string | null; size?: number; alt?: string; round?: boolean }>(),
	{
		src: null,
		size: 48,
		alt: '',
	},
)
const failed = ref(false)
watch(
	() => props.src,
	() => (failed.value = false),
)
</script>

<template>
	<span
		class="k-avatar"
		:class="{ 'k-avatar--round': round }"
		:style="{ width: `${size}px`, height: `${size}px` }"
	>
		<img
			v-if="src && !failed"
			:src="src"
			:alt="alt"
			loading="lazy"
			draggable="false"
			@error="failed = true"
		/>
		<Box v-else aria-hidden="true" />
	</span>
</template>

<style scoped>
.k-avatar {
	display: inline-grid;
	place-items: center;
	flex-shrink: 0;
	overflow: hidden;
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
	border: 1px solid var(--k-border);
	color: var(--k-faint);
}
.k-avatar--round {
	border-radius: 50%;
}
img {
	width: 100%;
	height: 100%;
	object-fit: cover;
	image-rendering: auto;
}
svg {
	width: 50%;
	height: 50%;
}
</style>
