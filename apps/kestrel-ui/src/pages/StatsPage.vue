<script setup lang="ts">
import { BarChart3 } from 'lucide-vue-next'
import { computed, ref } from 'vue'

import InstanceIcon from '@/components/InstanceIcon.vue'
import { formatDuration, formatRelative, instanceSummary, loaderName } from '@/lib/format'
import { instanceList, playTime } from '@/stores/library'
import { KEmpty, KSegmented } from '@/ui'

const group = ref<'instance' | 'loader' | 'version'>('instance')

const played = computed(() =>
	instanceList.value
		.filter((instance) => playTime(instance) > 0)
		.sort((a, b) => playTime(b) - playTime(a)),
)
const total = computed(() => played.value.reduce((sum, instance) => sum + playTime(instance), 0))
const sessions = computed(
	() => instanceList.value.filter((instance) => instance.last_played).length,
)
const lastPlayed = computed(
	() =>
		[...instanceList.value]
			.filter((i) => i.last_played)
			.sort((a, b) => b.last_played!.localeCompare(a.last_played!))[0],
)

interface Row {
	key: string
	label: string
	detail: string
	seconds: number
	instance?: (typeof played.value)[number]
}

const rows = computed<Row[]>(() => {
	if (group.value === 'instance') {
		return played.value.map((instance) => ({
			key: instance.id,
			label: instance.name,
			detail: instanceSummary(instance),
			seconds: playTime(instance),
			instance,
		}))
	}
	const sums = new Map<string, number>()
	for (const instance of played.value) {
		const key = group.value === 'loader' ? loaderName(instance.loader) : instance.game_version
		sums.set(key, (sums.get(key) ?? 0) + playTime(instance))
	}
	return [...sums.entries()]
		.sort((a, b) => b[1] - a[1])
		.map(([key, seconds]) => ({ key, label: key, detail: '', seconds }))
})

const maxSeconds = computed(() => Math.max(1, ...rows.value.map((row) => row.seconds)))

function share(seconds: number): string {
	return total.value ? `${Math.round((seconds / total.value) * 100)}%` : '0%'
}
</script>

<template>
	<div class="k-page">
		<header class="k-page-header"><h1>Stats</h1></header>
		<KEmpty
			v-if="played.length === 0"
			:icon="BarChart3"
			title="No play time yet"
			text="Play an instance and your time shows up here."
		/>
		<template v-else>
			<div class="tiles">
				<div class="k-card tile">
					<span class="k-muted k-small">Total play time</span>
					<span class="tile__value k-tabular">{{ formatDuration(total) }}</span>
				</div>
				<div class="k-card tile">
					<span class="k-muted k-small">Instances played</span>
					<span class="tile__value k-tabular"
						>{{ sessions }} <span class="k-muted tile__of">of {{ instanceList.length }}</span></span
					>
				</div>
				<div class="k-card tile">
					<span class="k-muted k-small">Favourite</span>
					<span class="tile__value k-truncate">{{ played[0]!.name }}</span>
				</div>
				<div v-if="lastPlayed" class="k-card tile">
					<span class="k-muted k-small">Last played</span>
					<span class="tile__value k-truncate">{{ formatRelative(lastPlayed.last_played) }}</span>
				</div>
			</div>
			<section class="k-card k-stack">
				<div class="k-row">
					<h2 class="k-grow">Play time</h2>
					<KSegmented
						v-model="group"
						label="Group by"
						:options="[
							{ value: 'instance', label: 'Instance' },
							{ value: 'loader', label: 'Loader' },
							{ value: 'version', label: 'Version' },
						]"
					/>
				</div>
				<table class="bars">
					<caption class="k-visually-hidden">
						Play time by
						{{
							group
						}}
					</caption>
					<thead class="k-visually-hidden">
						<tr>
							<th scope="col">Name</th>
							<th scope="col">Share</th>
							<th scope="col">Time</th>
						</tr>
					</thead>
					<tbody>
						<tr
							v-for="row in rows"
							:key="row.key"
							class="bars__row"
							:title="`${row.label}: ${formatDuration(row.seconds)} (${share(row.seconds)})`"
						>
							<th scope="row" class="bars__label">
								<InstanceIcon v-if="row.instance" :instance="row.instance" :size="28" />
								<span class="k-truncate">
									<RouterLink
										v-if="row.instance"
										:to="`/instance/${encodeURIComponent(row.instance.id)}`"
										>{{ row.label }}</RouterLink
									>
									<template v-else>{{ row.label }}</template>
									<span v-if="row.detail" class="k-faint k-small"> · {{ row.detail }}</span>
								</span>
							</th>
							<td class="bars__track">
								<span
									class="bars__fill"
									:style="{ width: `${(row.seconds / maxSeconds) * 100}%` }"
								/>
							</td>
							<td class="bars__value k-tabular">
								{{ formatDuration(row.seconds) }}
								<span class="k-faint">{{ share(row.seconds) }}</span>
							</td>
						</tr>
					</tbody>
				</table>
			</section>
		</template>
	</div>
</template>

<style scoped>
.tiles {
	display: grid;
	grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
	gap: var(--k-gap);
}
.tile {
	display: flex;
	flex-direction: column;
	gap: 4px;
	min-width: 0;
}
.tile__value {
	font-size: 1.6em;
	font-weight: 800;
}
.tile__of {
	font-size: 0.55em;
	font-weight: 600;
}
.bars {
	width: 100%;
	border-collapse: separate;
	border-spacing: 0 4px;
}
.bars__row:hover {
	background: var(--k-raised);
}
.bars__row th,
.bars__row td {
	padding: 6px 8px;
}
.bars__row > :first-child {
	border-radius: var(--k-radius-sm) 0 0 var(--k-radius-sm);
}
.bars__row > :last-child {
	border-radius: 0 var(--k-radius-sm) var(--k-radius-sm) 0;
}
.bars__label {
	display: flex;
	align-items: center;
	gap: 10px;
	width: 34%;
	max-width: 340px;
	font-weight: 600;
	text-align: left;
}
.bars__label a {
	color: var(--k-text);
	text-decoration: none;
}
.bars__label a:hover {
	text-decoration: underline;
}
.bars__track {
	width: 50%;
}
.bars__fill {
	display: block;
	height: 10px;
	min-width: 4px;
	border-radius: 0 4px 4px 0;
	background: var(--k-accent);
}
.bars__value {
	white-space: nowrap;
	text-align: right;
	font-weight: 650;
}
.bars__value .k-faint {
	display: inline-block;
	width: 3.5em;
	font-weight: 500;
}
</style>
