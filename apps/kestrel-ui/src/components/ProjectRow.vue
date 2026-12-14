<script setup lang="ts">
import { Download, Heart, RefreshCw } from 'lucide-vue-next'

import { formatCount, formatRelative } from '@/lib/format'

defineProps<{
	to?: string
	title: string
	author?: string
	description: string
	iconUrl: string | null
	downloads: number
	follows?: number
	updated?: string
	tags?: string[]
}>()
</script>

<template>
	<article class="project">
		<img v-if="iconUrl" :src="iconUrl" alt="" class="project__icon" loading="lazy" />
		<span v-else class="project__icon project__icon--empty" aria-hidden="true">{{
			title.charAt(0)
		}}</span>
		<div class="project__body">
			<div class="project__title-row">
				<RouterLink v-if="to" :to="to" class="project__title">{{ title }}</RouterLink>
				<span v-else class="project__title">{{ title }}</span>
				<span v-if="author" class="k-faint k-small">by {{ author }}</span>
			</div>
			<p class="project__desc k-muted">{{ description }}</p>
			<div class="project__meta k-faint k-small">
				<span><Download aria-hidden="true" /> {{ formatCount(downloads) }}</span>
				<span v-if="follows !== undefined"
					><Heart aria-hidden="true" /> {{ formatCount(follows) }}</span
				>
				<span v-if="updated"><RefreshCw aria-hidden="true" /> {{ formatRelative(updated) }}</span>
				<span v-for="tag in (tags ?? []).slice(0, 4)" :key="tag" class="project__tag">{{
					tag
				}}</span>
			</div>
		</div>
		<div class="project__actions"><slot /></div>
	</article>
</template>

<style scoped>
.project {
	display: flex;
	align-items: center;
	gap: 14px;
	padding: 12px 14px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius);
	background: var(--k-card);
}
.project:hover {
	border-color: color-mix(in srgb, var(--k-accent) 40%, var(--k-border));
}
.project__icon {
	width: 72px;
	height: 72px;
	flex-shrink: 0;
	border-radius: calc(var(--k-radius) * 0.7);
	object-fit: cover;
	background: var(--k-raised);
}
.project__icon--empty {
	display: grid;
	place-items: center;
	font-size: 1.6em;
	font-weight: 800;
	color: var(--k-faint);
}
.project__body {
	flex: 1;
	min-width: 0;
	display: flex;
	flex-direction: column;
	gap: 4px;
}
.project__title-row {
	display: flex;
	align-items: baseline;
	gap: 8px;
	min-width: 0;
}
.project__title {
	font-size: 1.1em;
	font-weight: 750;
	color: var(--k-text);
	text-decoration: none;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}
a.project__title:hover {
	text-decoration: underline;
}
.project__desc {
	margin: 0;
	display: -webkit-box;
	-webkit-line-clamp: 2;
	line-clamp: 2;
	-webkit-box-orient: vertical;
	overflow: hidden;
}
.project__meta {
	display: flex;
	flex-wrap: wrap;
	gap: 12px;
}
.project__meta span {
	display: inline-flex;
	align-items: center;
	gap: 4px;
}
.project__meta svg {
	width: 13px;
	height: 13px;
}
.project__tag {
	padding: 0 6px;
	border-radius: 999px;
	background: var(--k-raised);
	text-transform: capitalize;
}
.project__actions {
	display: flex;
	flex-direction: column;
	gap: 6px;
	align-items: flex-end;
}
</style>
