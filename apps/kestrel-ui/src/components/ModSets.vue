<script setup lang="ts">
import {
	Backpack,
	Check,
	Film,
	Footprints,
	Gamepad2,
	Gauge,
	Hammer,
	Lightbulb,
	Map as MapIcon,
	Mic,
	Mountain,
	Package,
	Plus,
	Sparkles,
	Sun,
	Volume2,
} from 'lucide-vue-next'
import { type Component, computed } from 'vue'

import type { Instance } from '@/engine/types'
import { sponsorsFor } from '@/content/schema'
import { allModSets, type ModSetId, setInstalled } from '@/lib/extras'
import { content } from '@/stores/content'
import { KButton } from '@/ui'

import SponsorCard from './SponsorCard.vue'

defineProps<{
	instance: Instance
	installed: Set<string>
	busy: ModSetId | null
	disabled?: boolean
}>()
const emit = defineEmits<{ add: [id: ModSetId] }>()

const ICONS: Record<string, Component> = {
	boost: Gauge,
	shaders: Sparkles,
	maps: MapIcon,
	handy: Lightbulb,
	looks: Sun,
	voice: Mic,
	animations: Footprints,
	sounds: Volume2,
	building: Hammer,
	inventory: Backpack,
	far: Mountain,
	replays: Film,
	controller: Gamepad2,
}

const sets = computed(() => allModSets(content.value))
const sponsors = computed(() => sponsorsFor(content.value, 'sets'))
</script>

<template>
	<section class="sets" aria-labelledby="sets-title">
		<h2 id="sets-title" class="k-section-title">Mod sets</h2>
		<ul class="sets__list">
			<li
				v-for="set in sets"
				:key="set.id"
				class="k-card sets__card"
				:class="{ 'sets__card--boost': set.id === 'boost' }"
			>
				<div class="sets__head">
					<component :is="ICONS[set.id] ?? Package" class="sets__icon" aria-hidden="true" />
					<strong class="k-grow">{{ set.name }}</strong>
					<span v-if="set.sponsor" class="sets__sponsored" :title="`Sponsored by ${set.sponsor}`"
						>Sponsored</span
					>
				</div>
				<p class="k-muted k-small sets__text">{{ set.text }}</p>
				<p class="k-faint k-small sets__mods">{{ set.mods.map((mod) => mod.name).join(' · ') }}</p>
				<KButton
					v-if="setInstalled(set, installed, instance.id)"
					size="sm"
					disabled
					:label="`${set.name} is already added`"
					><Check /> Added</KButton
				>
				<KButton
					v-else
					size="sm"
					:variant="set.id === 'boost' ? 'primary' : undefined"
					:loading="busy === set.id"
					:disabled="disabled || (busy !== null && busy !== set.id)"
					@click="emit('add', set.id)"
					><Plus /> Add</KButton
				>
			</li>
			<li v-for="sponsor in sponsors" :key="sponsor.id" class="sets__sponsor">
				<SponsorCard :sponsor="sponsor" size="compact" place="sets" />
			</li>
		</ul>
	</section>
</template>

<style scoped>
.sets {
	display: grid;
	gap: 8px;
}
.sets__list {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
	gap: var(--k-gap);
	margin: 0;
	padding: 0;
	list-style: none;
}
.sets__card {
	display: flex;
	flex-direction: column;
	gap: 6px;
	padding: 14px;
	transition:
		transform var(--k-slow, 0.3s) var(--k-ease, ease),
		border-color var(--k-slow, 0.3s) var(--k-ease, ease);
}
.sets__card:hover {
	transform: translateY(-2px);
}
.sets__card--boost {
	border-color: color-mix(in srgb, var(--k-accent) 55%, var(--k-border));
	background: color-mix(in srgb, var(--k-accent) 10%, var(--k-card));
}
.sets__head {
	display: flex;
	align-items: center;
	gap: 8px;
}
.sets__sponsor {
	display: grid;
	grid-column: span 2;
}
.sets__sponsored {
	padding: 1px 6px;
	border-radius: 4px;
	background: color-mix(in srgb, var(--k-text) 12%, transparent);
	color: var(--k-muted);
	font-size: 0.75em;
}
.sets__icon {
	width: 18px;
	height: 18px;
	color: var(--k-accent);
}
.sets__text,
.sets__mods {
	margin: 0;
}
.sets__mods {
	flex: 1;
}
.sets__card :deep(.k-btn) {
	align-self: flex-start;
}
</style>
