<script setup lang="ts">
import { Clock } from 'lucide-vue-next'
import { computed } from 'vue'

import type { Instance } from '@/engine/types'
import { formatDuration, formatRelative, instanceSummary } from '@/lib/format'
import { prefs } from '@/prefs/store'
import { isRunning, playTime } from '@/stores/library'

import InstanceIcon from './InstanceIcon.vue'
import PlayButton from './PlayButton.vue'

const props = defineProps<{ instance: Instance; view?: 'grid' | 'list' }>()
const sizes = { small: 44, medium: 64, large: 96 }
const iconSize = computed(() => (props.view === 'list' ? 40 : sizes[prefs.layout.cardSize]))
</script>

<template>
	<RouterLink
		:to="`/instance/${encodeURIComponent(instance.id)}`"
		class="card"
		:class="[
			`card--${view ?? 'grid'}`,
			`card--${prefs.layout.cardSize}`,
			{ 'card--running': isRunning(instance.id) },
		]"
	>
		<InstanceIcon :instance="instance" :size="iconSize" />
		<div class="card__text">
			<div class="card__name k-truncate">{{ instance.name }}</div>
			<div class="card__meta k-truncate">{{ instanceSummary(instance) }}</div>
			<div v-if="prefs.layout.showPlayTime" class="card__meta card__time k-truncate">
				<Clock aria-hidden="true" />
				{{ instance.last_played ? formatRelative(instance.last_played) : 'Not played yet' }}
				<template v-if="playTime(instance) > 0">
					· {{ formatDuration(playTime(instance)) }}</template
				>
			</div>
		</div>
		<div class="card__play">
			<PlayButton :instance="instance" size="sm" :icon-only="view !== 'list'" />
		</div>
	</RouterLink>
</template>

<style scoped>
.card {
	position: relative;
	display: flex;
	gap: 12px;
	padding: 12px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius);
	background: var(--k-card);
	color: inherit;
	text-decoration: none;
	transition:
		border-color var(--k-fast) var(--k-ease),
		transform var(--k-fast) var(--k-ease),
		background var(--k-fast) var(--k-ease);
}
.card:hover {
	border-color: color-mix(in srgb, var(--k-accent) 50%, var(--k-border));
	background: var(--k-card-raised);
}
.card--grid {
	flex-direction: column;
}
.card--grid:hover {
	transform: translateY(-2px);
}
.card--list {
	align-items: center;
	padding: 8px 12px;
}
.card--running {
	border-color: color-mix(in srgb, var(--k-success) 60%, var(--k-border));
}
.card__text {
	min-width: 0;
	flex: 1;
	display: flex;
	flex-direction: column;
	gap: 2px;
}
.card--list .card__text {
	flex-direction: row;
	align-items: center;
	gap: 16px;
}
.card--list .card__name {
	flex: 1;
}
.card__name {
	font-weight: 700;
}
.card__meta {
	color: var(--k-muted);
	font-size: 0.88em;
}
.card__time {
	display: flex;
	align-items: center;
	gap: 4px;
	color: var(--k-faint);
}
.card__time svg {
	width: 12px;
	height: 12px;
	flex-shrink: 0;
}
.card--grid .card__play {
	position: absolute;
	top: 12px;
	right: 12px;
	opacity: 0;
	transition: opacity var(--k-fast) var(--k-ease);
}
.card--grid:hover .card__play,
.card--grid:focus-within .card__play,
.card--running .card__play {
	opacity: 1;
}
</style>
