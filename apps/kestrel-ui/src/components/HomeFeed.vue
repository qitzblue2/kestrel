<script setup lang="ts">
import { openUrl } from '@tauri-apps/plugin-opener'
import { Copy, ExternalLink, Megaphone, Play, Server, X } from 'lucide-vue-next'
import { computed } from 'vue'

import { sponsorsFor } from '@/content/schema'
import { gameWorlds } from '@/engine/api'
import { announcementsFor, content, dismissAnnouncement } from '@/stores/content'
import { recentInstances, refreshProcesses } from '@/stores/library'
import { showError, toast } from '@/stores/toasts'
import { KButton, KMenu, type MenuItem } from '@/ui'

import SponsorCard from './SponsorCard.vue'

const announcements = announcementsFor('home')
const sponsors = computed(() => sponsorsFor(content.value, 'home'))
const servers = computed(() => content.value.servers.filter((server) => server.active).slice(0, 6))

function open(url: string): void {
	if (url.startsWith('https://')) void openUrl(url)
}

async function copy(address: string): Promise<void> {
	await navigator.clipboard.writeText(address).catch(() => undefined)
	toast({ title: 'Address copied', text: address })
}

async function join(instanceId: string, address: string): Promise<void> {
	try {
		await gameWorlds.joinServer(instanceId, address)
		await refreshProcesses()
	} catch (error) {
		showError(error, 'Could not start the game')
	}
}

function playMenu(address: string): MenuItem[] {
	return recentInstances.value.slice(0, 8).map((instance) => ({
		label: instance.name,
		action: () => void join(instance.id, address),
	}))
}
</script>

<template>
	<div v-if="announcements.length || sponsors.length || servers.length" class="feed">
		<div
			v-for="note in announcements"
			:key="note.id"
			class="k-card feed__note"
			:class="`feed__note--${note.tone}`"
			role="status"
		>
			<Megaphone class="feed__note-icon" aria-hidden="true" />
			<div class="k-grow">
				<strong>{{ note.title }}</strong>
				<p v-if="note.text" class="k-muted feed__text">{{ note.text }}</p>
			</div>
			<KButton v-if="note.url" size="sm" @click="open(note.url)"
				><ExternalLink /> {{ note.button }}</KButton
			>
			<KButton
				icon-only
				size="sm"
				variant="ghost"
				label="Close"
				@click="dismissAnnouncement(note.id)"
				><X
			/></KButton>
		</div>

		<SponsorCard
			v-for="sponsor in sponsors"
			:key="sponsor.id"
			:sponsor="sponsor"
			:play-items="sponsor.server ? playMenu(sponsor.server) : []"
			place="home"
			@copy="(address) => toast({ title: 'Address copied', text: address })"
		/>

		<section v-if="servers.length" class="k-stack" aria-labelledby="feed-servers">
			<h2 id="feed-servers" class="k-section-title">Featured servers</h2>
			<ul class="feed__servers">
				<li v-for="server in servers" :key="server.id" class="k-card feed__server">
					<Server class="feed__server-icon" aria-hidden="true" />
					<div class="k-grow feed__server-text">
						<strong class="k-truncate">{{ server.name || server.address }}</strong>
						<span v-if="server.sponsored" class="feed__tag">Sponsored</span>
						<span class="k-muted k-small k-truncate">{{ server.text || server.address }}</span>
					</div>
					<KButton
						icon-only
						size="sm"
						variant="ghost"
						label="Copy address"
						@click="copy(server.address)"
						><Copy
					/></KButton>
					<KMenu v-if="recentInstances.length" :items="playMenu(server.address)" label="Play with">
						<KButton size="sm" variant="primary"><Play /> Play</KButton>
					</KMenu>
				</li>
			</ul>
		</section>
	</div>
</template>

<style scoped>
.feed {
	display: grid;
	gap: var(--k-gap);
}
.feed__note {
	display: flex;
	align-items: center;
	gap: 12px;
	border-left: 3px solid var(--k-info);
}
.feed__note--success {
	border-left-color: var(--k-success);
}
.feed__note--warning {
	border-left-color: var(--k-warning);
}
.feed__note-icon {
	width: 20px;
	height: 20px;
	color: var(--k-accent);
	flex-shrink: 0;
}
.feed__text {
	margin: 2px 0 0;
}
.feed__tag {
	justify-self: start;
	width: fit-content;
	padding: 1px 6px;
	border-radius: 4px;
	background: color-mix(in srgb, var(--k-text) 12%, transparent);
	color: var(--k-muted);
	font-size: 0.75em;
}
.feed__servers {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
	gap: var(--k-gap);
	margin: 0;
	padding: 0;
	list-style: none;
}
.feed__server {
	display: flex;
	align-items: center;
	gap: 10px;
	padding: 12px;
}
.feed__server-icon {
	width: 22px;
	height: 22px;
	color: var(--k-accent);
	flex-shrink: 0;
}
.feed__server-text {
	display: grid;
	gap: 2px;
	min-width: 0;
}
</style>
