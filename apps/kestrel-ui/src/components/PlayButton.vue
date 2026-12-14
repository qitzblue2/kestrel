<script setup lang="ts">
import { CircleStop, Download, Play } from 'lucide-vue-next'
import { computed } from 'vue'

import type { Instance } from '@/engine/types'
import { isRunning, isStarting, play, stop } from '@/stores/library'
import { KButton } from '@/ui'

const props = withDefaults(
	defineProps<{ instance: Instance; size?: 'sm' | 'md' | 'lg'; iconOnly?: boolean }>(),
	{
		size: 'md',
	},
)
const running = computed(() => isRunning(props.instance.id))
const installed = computed(() => props.instance.install_stage === 'installed')
</script>

<template>
	<KButton
		v-if="running"
		variant="danger"
		:size="size"
		:icon-only="iconOnly"
		label="Stop"
		@click.stop.prevent="stop(instance.id)"
	>
		<CircleStop />
		<template v-if="!iconOnly">Stop</template>
	</KButton>
	<KButton
		v-else-if="installed"
		variant="primary"
		:size="size"
		:icon-only="iconOnly"
		label="Play"
		:loading="isStarting(instance.id)"
		:disabled="instance.launch_blocked"
		@click.stop.prevent="play(instance.id)"
	>
		<Play />
		<template v-if="!iconOnly">Play</template>
	</KButton>
	<KButton v-else :size="size" :icon-only="iconOnly" label="Installing" disabled>
		<Download />
		<template v-if="!iconOnly">Installing</template>
	</KButton>
</template>
