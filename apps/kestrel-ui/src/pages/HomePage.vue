<script setup lang="ts">
import {
	Compass,
	Download,
	Boxes,
	LayoutGrid,
	Plus,
	Settings,
	Sparkles,
	Timer,
} from 'lucide-vue-next'
import { computed, onMounted, ref, watch } from 'vue'

import HomeFeed from '@/components/HomeFeed.vue'
import InstanceCard from '@/components/InstanceCard.vue'
import InstanceIcon from '@/components/InstanceIcon.vue'
import PlayButton from '@/components/PlayButton.vue'
import { modrinth } from '@/engine/api'
import type { SearchHit } from '@/engine/types'
import { formatCount, formatDuration, formatRelative, instanceSummary } from '@/lib/format'
import { prefs } from '@/prefs/store'
import { content } from '@/stores/content'
import { activeAccount } from '@/stores/accounts'
import { activeJobs, jobFraction, jobTitle } from '@/stores/jobs'
import {
	findInstance,
	instanceList,
	playTime,
	recentInstances,
	runningIds,
	stop,
} from '@/stores/library'
import { openCreateInstance } from '@/stores/ui'
import { KButton, KEmpty, KProgress } from '@/ui'

const widgets = computed(() =>
	prefs.layout.homeWidgets.filter((widget) => widget.visible).map((widget) => widget.id),
)
const featured = computed(() => recentInstances.value[0])
const others = computed(() => recentInstances.value.slice(1, 7))
const running = computed(() =>
	runningIds.value.map((id) => findInstance(id)).filter((i) => i !== undefined),
)
const totalTime = computed(() =>
	instanceList.value.reduce((sum, instance) => sum + playTime(instance), 0),
)
const mostPlayed = computed(
	() => [...instanceList.value].sort((a, b) => playTime(b) - playTime(a))[0],
)

const greeting = computed(() => {
	const hour = new Date().getHours()
	const part =
		hour < 5
			? 'Up late'
			: hour < 12
				? 'Good morning'
				: hour < 18
					? 'Good afternoon'
					: 'Good evening'
	return activeAccount.value ? `${part}, ${activeAccount.value.profile.name}` : part
})

const discover = ref<SearchHit[]>([])
// The admin app can pick projects to show here; otherwise the most-followed modpacks show.
const picked = computed(() => content.value.featuredProjects)
async function loadDiscover(): Promise<void> {
	if (!widgets.value.includes('discover')) return
	const facets = picked.value.length
		? JSON.stringify([picked.value.map((id) => `project_id:${id}`)])
		: '[["project_type:modpack"]]'
	try {
		const result = await modrinth.search(
			`?limit=6&index=follows&facets=${encodeURIComponent(facets)}`,
		)
		discover.value = result?.result.hits ?? []
	} catch {
		discover.value = []
	}
}
onMounted(loadDiscover)
watch(picked, loadDiscover)
</script>

<template>
	<div class="k-page home">
		<header class="k-page-header">
			<h1>{{ greeting }}</h1>
			<KButton variant="ghost" size="sm" to="/settings/layout"><Settings /> Customise</KButton>
		</header>
		<HomeFeed />

		<template v-for="widget in widgets" :key="widget">
			<section v-if="widget === 'continue'" class="k-stack" aria-labelledby="w-continue">
				<h2 id="w-continue" class="k-section-title">Jump back in</h2>
				<div v-if="featured" class="hero">
					<InstanceIcon :instance="featured" :size="96" />
					<div class="k-grow k-stack hero__text">
						<RouterLink :to="`/instance/${encodeURIComponent(featured.id)}`" class="hero__name">{{
							featured.name
						}}</RouterLink>
						<span class="k-muted">
							{{ instanceSummary(featured) }} · played {{ formatRelative(featured.last_played) }}
						</span>
					</div>
					<PlayButton :instance="featured" size="lg" />
				</div>
				<KEmpty
					v-else
					:icon="LayoutGrid"
					title="Make your first instance"
					text="Pick a Minecraft version and a mod loader, or start from a modpack."
				>
					<KButton variant="primary" @click="openCreateInstance"><Plus /> New instance</KButton>
					<KButton to="/browse/modpack"><Compass /> Browse modpacks</KButton>
				</KEmpty>
				<div v-if="others.length" class="home-grid">
					<InstanceCard v-for="instance in others" :key="instance.id" :instance="instance" />
				</div>
			</section>

			<section
				v-else-if="widget === 'running' && running.length"
				class="k-card k-stack"
				aria-labelledby="w-running"
			>
				<h2 id="w-running" class="k-section-title">Playing now</h2>
				<div v-for="instance in running" :key="instance!.id" class="k-row">
					<InstanceIcon :instance="instance" :size="36" />
					<RouterLink
						class="k-grow k-truncate"
						:to="`/instance/${encodeURIComponent(instance!.id)}/logs`"
						>{{ instance!.name }}</RouterLink
					>
					<KButton size="sm" variant="danger" @click="stop(instance!.id)">Stop</KButton>
				</div>
			</section>

			<section
				v-else-if="widget === 'downloads' && activeJobs.length"
				class="k-card k-stack"
				aria-labelledby="w-downloads"
			>
				<h2 id="w-downloads" class="k-section-title">
					<Download class="inline-icon" /> Downloading
				</h2>
				<div v-for="job in activeJobs" :key="job.job_id" class="k-stack" style="gap: 6px">
					<span class="k-truncate">{{ jobTitle(job) }}</span>
					<KProgress :value="jobFraction(job)" :label="jobTitle(job)" />
				</div>
			</section>

			<section
				v-else-if="widget === 'playtime' && instanceList.length"
				class="tiles"
				aria-label="Play time"
			>
				<div class="k-card tile">
					<Timer aria-hidden="true" />
					<span class="tile__value k-tabular">{{ formatDuration(totalTime) }}</span>
					<span class="k-muted k-small">played in total</span>
				</div>
				<div class="k-card tile">
					<LayoutGrid aria-hidden="true" />
					<span class="tile__value k-tabular">{{ instanceList.length }}</span>
					<span class="k-muted k-small">instances</span>
				</div>
				<RouterLink v-if="mostPlayed && playTime(mostPlayed) > 0" to="/stats" class="k-card tile">
					<Sparkles aria-hidden="true" />
					<span class="tile__value k-truncate">{{ mostPlayed.name }}</span>
					<span class="k-muted k-small"
						>most played · {{ formatDuration(playTime(mostPlayed)) }}</span
					>
				</RouterLink>
			</section>

			<section v-else-if="widget === 'quick'" class="quick" aria-label="Shortcuts">
				<button type="button" class="k-card quick__item" @click="openCreateInstance">
					<Plus /> New instance
				</button>
				<RouterLink to="/browse/mod" class="k-card quick__item"><Compass /> Find mods</RouterLink>
				<RouterLink to="/browse/modpack" class="k-card quick__item"
					><Boxes /> Find modpacks</RouterLink
				>
				<RouterLink to="/settings/appearance" class="k-card quick__item"
					><Sparkles /> Change theme</RouterLink
				>
			</section>

			<section
				v-else-if="widget === 'discover' && discover.length"
				class="k-stack"
				aria-labelledby="w-discover"
			>
				<div class="k-row">
					<h2 id="w-discover" class="k-section-title k-grow">
						{{ picked.length ? 'Picked for you' : 'Popular modpacks' }}
					</h2>
					<KButton size="sm" variant="ghost" to="/browse/modpack">See all</KButton>
				</div>
				<div class="home-grid">
					<RouterLink
						v-for="hit in discover"
						:key="hit.project_id"
						:to="`/project/${hit.project_id}`"
						class="k-card discover"
					>
						<img v-if="hit.icon_url" :src="hit.icon_url" alt="" class="discover__icon" />
						<div class="k-grow" style="min-width: 0">
							<div class="k-truncate" style="font-weight: 700">{{ hit.title }}</div>
							<div class="k-muted k-small discover__desc">{{ hit.description }}</div>
							<div class="k-faint k-small">{{ formatCount(hit.downloads) }} downloads</div>
						</div>
					</RouterLink>
				</div>
			</section>
		</template>
	</div>
</template>

<style scoped>
.hero {
	display: flex;
	align-items: center;
	gap: calc(var(--k-gap) * 1.5);
	padding: calc(var(--k-pad) * 1.25);
	border-radius: var(--k-radius);
	border: 1px solid var(--k-border);
	background:
		radial-gradient(120% 140% at 0% 0%, var(--k-accent-soft), transparent 60%), var(--k-card);
}
.hero__name {
	font-size: 1.6em;
	font-weight: 800;
	color: var(--k-text);
	text-decoration: none;
}
.hero__name:hover {
	text-decoration: underline;
}
.home-grid {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
	gap: var(--k-gap);
}
.tiles {
	display: grid;
	grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
	gap: var(--k-gap);
}
.tile {
	display: flex;
	flex-direction: column;
	gap: 2px;
	color: inherit;
	text-decoration: none;
}
.tile svg {
	width: 18px;
	height: 18px;
	color: var(--k-accent);
	margin-bottom: 6px;
}
.tile__value {
	font-size: 1.5em;
	font-weight: 800;
}
.quick {
	display: grid;
	grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
	gap: var(--k-gap);
}
.quick__item {
	display: flex;
	align-items: center;
	gap: 10px;
	color: var(--k-text);
	font: inherit;
	font-weight: 650;
	text-decoration: none;
	cursor: pointer;
	text-align: left;
}
.quick__item:hover {
	border-color: var(--k-accent);
}
.quick__item svg {
	width: 18px;
	height: 18px;
	color: var(--k-accent);
}
.discover {
	display: flex;
	gap: 12px;
	color: inherit;
	text-decoration: none;
}
.discover:hover {
	border-color: var(--k-accent);
}
.discover__icon {
	width: 52px;
	height: 52px;
	border-radius: calc(var(--k-radius) * 0.6);
	object-fit: cover;
	flex-shrink: 0;
}
.discover__desc {
	display: -webkit-box;
	-webkit-line-clamp: 2;
	line-clamp: 2;
	-webkit-box-orient: vertical;
	overflow: hidden;
}
.inline-icon {
	width: 12px;
	height: 12px;
	vertical-align: -1px;
}
</style>
