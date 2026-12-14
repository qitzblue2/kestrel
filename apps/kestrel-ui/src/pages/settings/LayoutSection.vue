<script setup lang="ts">
import { RotateCcw } from 'lucide-vue-next'

import OrderedList from '@/components/OrderedList.vue'
import { DEFAULT_LAYOUT, type HomeWidgetId, type NavItemId } from '@/prefs/model'
import { prefs } from '@/prefs/store'
import { NAV } from '@/shell/nav'
import { KButton, KSegmented, KSelect, KSetting, KSlider, KToggle } from '@/ui'

const NAV_LABELS = Object.fromEntries(
	Object.entries(NAV).map(([id, item]) => [id, item.label]),
) as Record<NavItemId, string>
const WIDGET_LABELS: Record<HomeWidgetId, string> = {
	continue: 'Jump back in',
	running: 'Playing now',
	downloads: 'Downloads',
	playtime: 'Play time',
	quick: 'Shortcuts',
	discover: 'Popular modpacks',
}
const START_PAGES = [
	{ value: '/', label: 'Home' },
	{ value: '/library', label: 'Library' },
	{ value: '/browse/mod', label: 'Browse' },
	{ value: '/stats', label: 'Stats' },
]

function reset(): void {
	prefs.layout = structuredClone(DEFAULT_LAYOUT)
}
</script>

<template>
	<section class="k-stack">
		<div class="k-card">
			<h3 class="k-section-title">Navigation</h3>
			<KSetting title="Sidebar position">
				<KSegmented
					v-model="prefs.layout.sidebar"
					label="Sidebar position"
					:options="[
						{ value: 'left', label: 'Left' },
						{ value: 'right', label: 'Right' },
						{ value: 'top', label: 'Top' },
					]"
				/>
			</KSetting>
			<KSetting title="Show labels" description="Show names next to the sidebar icons.">
				<KToggle
					v-model="prefs.layout.sidebarLabels"
					label="Show labels"
					:disabled="prefs.layout.sidebar === 'top'"
				/>
			</KSetting>
			<KSetting title="Recent instances in the sidebar" stacked>
				<KSlider
					v-model="prefs.layout.recentInSidebar"
					:min="0"
					:max="8"
					label="Recent instances in the sidebar"
				/>
			</KSetting>
			<KSetting title="Pages" description="Choose which pages appear and in what order." stacked>
				<OrderedList v-model="prefs.layout.nav" :labels="NAV_LABELS" label="Pages" />
			</KSetting>
			<KSetting title="Start on">
				<KSelect v-model="prefs.layout.startPage" label="Start on" :options="START_PAGES" />
			</KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Home</h3>
			<KSetting
				title="Sections"
				description="Choose what the home page shows and in what order."
				stacked
			>
				<OrderedList
					v-model="prefs.layout.homeWidgets"
					:labels="WIDGET_LABELS"
					label="Home sections"
				/>
			</KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Library</h3>
			<KSetting title="View">
				<KSegmented
					v-model="prefs.layout.libraryView"
					label="Library view"
					:options="[
						{ value: 'grid', label: 'Grid' },
						{ value: 'list', label: 'List' },
					]"
				/>
			</KSetting>
			<KSetting title="Card size">
				<KSegmented
					v-model="prefs.layout.cardSize"
					label="Card size"
					:options="[
						{ value: 'small', label: 'Small' },
						{ value: 'medium', label: 'Medium' },
						{ value: 'large', label: 'Large' },
					]"
				/>
			</KSetting>
			<KSetting title="Show play time on cards">
				<KToggle v-model="prefs.layout.showPlayTime" label="Show play time on cards" />
			</KSetting>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Motion</h3>
			<KSetting title="Animations" description="Page transitions and hover effects.">
				<KToggle v-model="prefs.layout.animations" label="Animations" />
			</KSetting>
			<KSetting
				title="Quiet while playing"
				description="When a game starts, the launcher minimises and stops its animations, so the game runs faster."
			>
				<KToggle v-model="prefs.layout.quietWhilePlaying" label="Quiet while playing" />
			</KSetting>
		</div>
		<div>
			<KButton variant="ghost" @click="reset"><RotateCcw /> Reset layout</KButton>
		</div>
	</section>
</template>
