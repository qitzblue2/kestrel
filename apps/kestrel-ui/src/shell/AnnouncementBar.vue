<script setup lang="ts">
import { openUrl } from '@tauri-apps/plugin-opener'
import { ExternalLink, Megaphone, X } from 'lucide-vue-next'
import { computed } from 'vue'

import { announcementsFor, dismissAnnouncement } from '@/stores/content'
import { KButton } from '@/ui'

const bar = announcementsFor('bar')
const note = computed(() => bar.value[0] ?? null)

function open(url: string): void {
	if (url.startsWith('https://')) void openUrl(url)
}
</script>

<template>
	<Transition name="bar">
		<div v-if="note" :key="note.id" class="bar" :class="`bar--${note.tone}`" role="status">
			<Megaphone class="bar__icon" aria-hidden="true" />
			<p class="k-grow bar__text">
				<strong>{{ note.title }}</strong>
				<span v-if="note.text" class="k-muted bar__more"> {{ note.text }}</span>
			</p>
			<KButton v-if="note.url" size="sm" @click="open(note.url)"
				><ExternalLink aria-hidden="true" /> {{ note.button }}</KButton
			>
			<KButton
				icon-only
				size="sm"
				variant="ghost"
				label="Close"
				@click="dismissAnnouncement(note.id)"
				><X aria-hidden="true"
			/></KButton>
		</div>
	</Transition>
</template>

<style scoped>
.bar {
	display: flex;
	align-items: center;
	gap: 10px;
	padding: 8px 10px 8px 14px;
	border-radius: var(--k-radius);
	background: color-mix(in srgb, var(--k-info) 14%, var(--k-surface));
	border: 1px solid color-mix(in srgb, var(--k-info) 40%, transparent);
}
.bar--success {
	background: color-mix(in srgb, var(--k-success) 14%, var(--k-surface));
	border-color: color-mix(in srgb, var(--k-success) 40%, transparent);
}
.bar--warning {
	background: color-mix(in srgb, var(--k-warning) 14%, var(--k-surface));
	border-color: color-mix(in srgb, var(--k-warning) 40%, transparent);
}
.bar__icon {
	flex: none;
	width: 18px;
	height: 18px;
	color: var(--k-accent);
}
.bar__text {
	margin: 0;
	min-width: 0;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}
.bar__more {
	margin-left: 8px;
}
.bar-enter-active,
.bar-leave-active {
	transition:
		opacity 0.2s ease,
		transform 0.2s ease;
}
.bar-enter-from,
.bar-leave-to {
	opacity: 0;
	transform: translateY(-6px);
}
</style>
