<script setup lang="ts">
import { Box } from 'lucide-vue-next'
import { computed, ref, watch } from 'vue'

import type { Instance } from '@/engine/types'
import { instanceIcon } from '@/lib/format'

const props = withDefaults(
	defineProps<{ instance: Instance | null | undefined; size?: number }>(),
	{ size: 48 },
)
const failed = ref(false)
const src = computed(() => (failed.value ? null : instanceIcon(props.instance)))
watch(
	() => props.instance?.icon_path,
	() => (failed.value = false),
)
</script>

<template>
	<span class="instance-icon" :style="{ width: `${size}px`, height: `${size}px` }">
		<img v-if="src" :src="src" alt="" @error="failed = true" />
		<Box
			v-else
			aria-hidden="true"
			:style="{ width: `${size * 0.45}px`, height: `${size * 0.45}px` }"
		/>
	</span>
</template>

<style scoped>
.instance-icon {
	display: grid;
	place-items: center;
	flex-shrink: 0;
	border-radius: calc(var(--k-radius) * 0.7);
	background: linear-gradient(145deg, var(--k-overlay), var(--k-raised));
	color: var(--k-faint);
	overflow: hidden;
}
.instance-icon img {
	width: 100%;
	height: 100%;
	object-fit: cover;
	image-rendering: auto;
}
</style>
