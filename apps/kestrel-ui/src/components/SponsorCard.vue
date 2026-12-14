<script setup lang="ts">
import { openUrl } from '@tauri-apps/plugin-opener'
import { Copy, ExternalLink, Play, Server } from 'lucide-vue-next'
import { computed, onMounted } from 'vue'

import type { Sponsor } from '@/content/schema'
import { countSponsor } from '@/lib/sponsorStats'
import type { SponsorPlace } from '@/engine/api'
import { KButton, KMenu, type MenuItem } from '@/ui'

const props = withDefaults(
	defineProps<{
		sponsor: Sponsor
		/** Compact fits next to mod sets; full is for the home page. */
		size?: 'full' | 'compact'
		/** In the admin app: looks the same, but nothing opens. */
		preview?: boolean
		/** Instances to start the sponsor's server with. */
		playItems?: MenuItem[]
		/** Where the card is shown, for the sponsor's anonymous counts. */
		place?: SponsorPlace
	}>(),
	{ size: 'full', preview: false, playItems: () => [], place: undefined },
)
const emit = defineEmits<{ copy: [address: string] }>()

/** Dark text on light colours, light text on dark ones. */
function inkFor(hex: string): string {
	const n = Number.parseInt(hex.slice(1), 16)
	const [r, g, b] = [(n >> 16) & 255, (n >> 8) & 255, n & 255].map((v) => {
		const c = v / 255
		return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
	}) as [number, number, number]
	return 0.2126 * r + 0.7152 * g + 0.0722 * b > 0.4 ? '#141418' : '#ffffff'
}

const style = computed(() => {
	const s = props.sponsor
	const vars: Record<string, string> = {
		'--sponsor': s.color,
		'--sponsor-ink': inkFor(s.color),
	}
	if (s.background) {
		vars['--sponsor-bg'] = s.background
		vars['--sponsor-text'] = inkFor(s.background)
	}
	return vars
})
const layout = computed(() => (props.size === 'compact' ? 'compact' : props.sponsor.style))
const pictureBehind = computed(() => layout.value === 'banner' && !!props.sponsor.image)

function track(event: 'view' | 'click' | 'join'): void {
	if (!props.preview && props.place) countSponsor(props.sponsor.id, event, props.place)
}

onMounted(() => track('view'))

function open(url: string): void {
	if (props.preview || !url.startsWith('https://')) return
	track('click')
	void openUrl(url)
}

/** The play menu, counting a join when an instance is picked. */
const playMenu = computed<MenuItem[]>(() =>
	props.playItems.map((item) => ({
		...item,
		action: () => {
			track('join')
			item.action()
		},
	})),
)

async function copy(): Promise<void> {
	if (props.preview) return
	track('join')
	await navigator.clipboard.writeText(props.sponsor.server).catch(() => undefined)
	emit('copy', props.sponsor.server)
}
</script>

<template>
	<article
		class="k-card sponsor"
		:class="[
			`sponsor--${layout}`,
			{ 'sponsor--tinted': sponsor.background, 'sponsor--behind': pictureBehind },
		]"
		:style="style"
		:aria-label="`Sponsored: ${sponsor.name}`"
	>
		<img
			v-if="sponsor.image && layout !== 'card' && layout !== 'compact'"
			:src="sponsor.image"
			alt=""
			class="sponsor__picture"
		/>
		<img
			v-else-if="sponsor.image && layout === 'card'"
			:src="sponsor.image"
			alt=""
			class="sponsor__side-picture"
		/>
		<div class="sponsor__body">
			<div class="sponsor__head">
				<img v-if="sponsor.logo" :src="sponsor.logo" alt="" class="sponsor__logo" />
				<div class="sponsor__titles">
					<span class="sponsor__tag">Sponsored</span>
					<strong class="sponsor__name">{{ sponsor.name }}</strong>
					<span v-if="sponsor.text" class="sponsor__line">{{ sponsor.text }}</span>
				</div>
			</div>
			<p v-if="sponsor.description && layout !== 'compact'" class="sponsor__description">
				{{ sponsor.description }}
			</p>
			<div v-if="sponsor.url || sponsor.links.length || sponsor.server" class="sponsor__actions">
				<button v-if="sponsor.url" type="button" class="sponsor__main" @click="open(sponsor.url)">
					{{ sponsor.button || 'Visit' }} <ExternalLink aria-hidden="true" />
				</button>
				<template v-if="layout !== 'compact'">
					<KButton
						v-for="link in sponsor.links"
						:key="link.url"
						size="sm"
						@click="open(link.url)"
						>{{ link.label }}</KButton
					>
				</template>
				<span v-if="sponsor.server" class="sponsor__server">
					<Server aria-hidden="true" />
					<span class="k-truncate">{{ sponsor.server }}</span>
					<KButton icon-only size="sm" variant="ghost" label="Copy address" @click="copy"
						><Copy
					/></KButton>
					<KMenu v-if="playItems.length && !preview" :items="playMenu" label="Play with">
						<KButton size="sm" variant="primary"><Play /> Play</KButton>
					</KMenu>
				</span>
			</div>
		</div>
	</article>
</template>

<style scoped>
.sponsor {
	position: relative;
	display: flex;
	overflow: hidden;
	padding: 0;
	border-left: 4px solid var(--sponsor);
}
.sponsor--tinted {
	background: var(--sponsor-bg);
	color: var(--sponsor-text);
}
.sponsor--tinted .sponsor__line,
.sponsor--tinted .sponsor__description {
	color: inherit;
	opacity: 0.8;
}
.sponsor__body {
	position: relative;
	display: grid;
	gap: 10px;
	flex: 1;
	min-width: 0;
	padding: 16px 18px;
}
.sponsor__head {
	display: flex;
	align-items: center;
	gap: 14px;
	min-width: 0;
}
.sponsor__logo {
	width: 56px;
	height: 56px;
	flex-shrink: 0;
	object-fit: cover;
	border-radius: var(--k-radius-sm);
	background: var(--k-surface);
}
.sponsor__titles {
	display: grid;
	gap: 3px;
	min-width: 0;
}
.sponsor__tag {
	justify-self: start;
	padding: 1px 6px;
	border-radius: var(--k-radius-xs);
	background: color-mix(in srgb, var(--sponsor) 25%, transparent);
	font-size: 0.72em;
	font-weight: 600;
	letter-spacing: 0.02em;
}
.sponsor__name {
	font-size: 1.2em;
	line-height: 1.2;
}
.sponsor__line {
	color: var(--k-muted);
}
.sponsor__description {
	margin: 0;
	color: var(--k-muted);
	white-space: pre-line;
	line-height: 1.5;
}
.sponsor__actions {
	display: flex;
	flex-wrap: wrap;
	align-items: center;
	gap: 8px;
}
.sponsor__main {
	display: inline-flex;
	align-items: center;
	gap: 6px;
	min-height: 32px;
	padding: 0 14px;
	border: 0;
	border-radius: var(--k-radius-sm);
	background: var(--sponsor);
	color: var(--sponsor-ink);
	font: inherit;
	font-weight: 600;
	cursor: pointer;
	transition: filter var(--k-fast, 0.15s);
}
.sponsor__main svg {
	width: 14px;
	height: 14px;
}
.sponsor__main:hover {
	filter: brightness(1.1);
}
.sponsor__server {
	display: inline-flex;
	align-items: center;
	gap: 6px;
	min-width: 0;
	padding: 2px 4px 2px 10px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm);
	font-family: var(--k-font-mono, monospace);
	font-size: 0.9em;
}
.sponsor__server > svg {
	width: 14px;
	height: 14px;
	flex-shrink: 0;
}

/* Card: an optional picture on the left, the rest beside it. */
.sponsor__side-picture {
	width: 32%;
	max-width: 260px;
	object-fit: cover;
	flex-shrink: 0;
}

/* Spotlight: a big picture on top. */
.sponsor--spotlight {
	flex-direction: column;
}
.sponsor--spotlight .sponsor__picture {
	width: 100%;
	height: 200px;
	object-fit: cover;
}
.sponsor--spotlight .sponsor__logo {
	width: 72px;
	height: 72px;
}
.sponsor--spotlight .sponsor__name {
	font-size: 1.4em;
}

/* Banner: the picture fills the card and the text sits on a dark fade. */
.sponsor--banner {
	min-height: 200px;
}
.sponsor--banner.sponsor--behind {
	color: #fff;
}
.sponsor--behind .sponsor__picture {
	position: absolute;
	inset: 0;
	width: 100%;
	height: 100%;
	object-fit: cover;
}
.sponsor--behind .sponsor__body {
	align-content: end;
	background: linear-gradient(90deg, rgb(0 0 0 / 0.78), rgb(0 0 0 / 0.35) 70%, transparent);
}
.sponsor--behind .sponsor__line,
.sponsor--behind .sponsor__description {
	color: rgb(255 255 255 / 0.85);
	opacity: 1;
}
.sponsor--behind .sponsor__description {
	max-width: 60ch;
}
.sponsor--behind .sponsor__server {
	border-color: rgb(255 255 255 / 0.35);
}

/* Compact: small, for lists. */
.sponsor--compact .sponsor__body {
	padding: 12px 14px;
	gap: 8px;
}
.sponsor--compact .sponsor__logo {
	width: 36px;
	height: 36px;
}
.sponsor--compact .sponsor__name {
	font-size: 1em;
}
.sponsor--compact .sponsor__line {
	font-size: 0.85em;
}
</style>
