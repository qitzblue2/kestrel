<script setup lang="ts">
import { Box, LogIn, LogOut, Plus, Settings, UserRound } from 'lucide-vue-next'
import { computed } from 'vue'
import { useRoute } from 'vue-router'

import { instanceIcon, instanceSummary } from '@/lib/format'
import { pluginPages } from '@/plugins/registry'
import { prefs } from '@/prefs/store'
import {
	accountInitial,
	accountList,
	activeAccount,
	removeAccount,
	signIn,
	signingIn,
	switchAccount,
} from '@/stores/accounts'
import { isRunning, recentInstances } from '@/stores/library'
import { openCreateInstance } from '@/stores/ui'
import { KMenu, type MenuItem } from '@/ui'
import { Puzzle } from 'lucide-vue-next'

import { NAV } from './nav'

const route = useRoute()
const horizontal = computed(() => prefs.layout.sidebar === 'top')
const labels = computed(() => prefs.layout.sidebarLabels || horizontal.value)

const items = computed(() => [
	...prefs.layout.nav
		.filter((item) => item.visible)
		.map((item) => ({ key: item.id, ...NAV[item.id] })),
	...pluginPages.value.map((page) => ({
		key: `plugin-${page.key}`,
		label: page.label,
		to: `/plugin/${encodeURIComponent(page.key)}`,
		icon: Puzzle,
	})),
])

const recent = computed(() => recentInstances.value.slice(0, prefs.layout.recentInSidebar))

function isActive(to: string): boolean {
	if (to === '/') return route.path === '/'
	const base = to.split('/').slice(0, 2).join('/')
	return route.path === to || route.path.startsWith(`${base}/`) || route.path === base
}

const accountMenu = computed<MenuItem[]>(() => [
	...accountList.value
		.filter((account) => account.profile.id !== activeAccount.value?.profile.id)
		.map((account) => ({
			label: `Switch to ${account.profile.name}`,
			icon: UserRound,
			action: () => void switchAccount(account.profile.id),
		})),
	{ label: 'Add another account', icon: LogIn, action: () => void signIn() },
	...(activeAccount.value
		? [
				{
					label: `Sign out ${activeAccount.value.profile.name}`,
					icon: LogOut,
					danger: true,
					action: () => void removeAccount(activeAccount.value!.profile.id),
				},
			]
		: []),
])
</script>

<template>
	<nav
		class="sidebar"
		:class="{
			'sidebar--labels': labels,
			'sidebar--top': horizontal,
			[`sidebar--${prefs.layout.sidebar}`]: true,
		}"
		aria-label="Main"
	>
		<div class="sidebar__group">
			<RouterLink
				v-for="item in items"
				:key="item.key"
				:to="item.to"
				class="sidebar__item"
				:class="{ 'sidebar__item--active': isActive(item.to) }"
				:title="labels ? undefined : item.label"
				:aria-label="labels ? undefined : item.label"
			>
				<component :is="item.icon" aria-hidden="true" />
				<span v-if="labels" class="sidebar__label">{{ item.label }}</span>
			</RouterLink>
		</div>

		<template v-if="recent.length && !horizontal">
			<div class="sidebar__divider" />
			<div class="sidebar__group" aria-label="Recent instances">
				<RouterLink
					v-for="instance in recent"
					:key="instance.id"
					:to="`/instance/${encodeURIComponent(instance.id)}`"
					class="sidebar__item sidebar__instance"
					:class="{ 'sidebar__item--active': route.params.id === instance.id }"
					:title="`${instance.name} · ${instanceSummary(instance)}`"
					:aria-label="labels ? undefined : instance.name"
				>
					<span class="sidebar__icon">
						<img v-if="instanceIcon(instance)" :src="instanceIcon(instance)!" alt="" />
						<Box v-else aria-hidden="true" />
						<span v-if="isRunning(instance.id)" class="sidebar__live" aria-label="Running" />
					</span>
					<span v-if="labels" class="sidebar__label">{{ instance.name }}</span>
				</RouterLink>
			</div>
		</template>

		<div class="sidebar__spacer" />

		<div class="sidebar__group">
			<button
				type="button"
				class="sidebar__item sidebar__create"
				:title="labels ? undefined : 'New instance'"
				:aria-label="labels ? undefined : 'New instance'"
				@click="openCreateInstance"
			>
				<Plus aria-hidden="true" />
				<span v-if="labels" class="sidebar__label">New instance</span>
			</button>
			<RouterLink
				to="/settings"
				class="sidebar__item"
				:class="{ 'sidebar__item--active': route.path.startsWith('/settings') }"
				:title="labels ? undefined : 'Settings'"
				:aria-label="labels ? undefined : 'Settings'"
			>
				<Settings aria-hidden="true" />
				<span v-if="labels" class="sidebar__label">Settings</span>
			</RouterLink>
			<KMenu
				v-if="activeAccount"
				:items="accountMenu"
				label="Account"
				:align="prefs.layout.sidebar === 'right' ? 'right' : 'left'"
			>
				<button
					type="button"
					class="sidebar__item"
					:title="activeAccount.profile.name"
					:aria-label="labels ? undefined : `Account: ${activeAccount.profile.name}`"
				>
					<span class="sidebar__avatar" aria-hidden="true">{{
						accountInitial(activeAccount)
					}}</span>
					<span v-if="labels" class="sidebar__label">{{ activeAccount.profile.name }}</span>
				</button>
			</KMenu>
			<button
				v-else
				type="button"
				class="sidebar__item"
				:disabled="signingIn"
				:title="labels ? undefined : 'Sign in'"
				:aria-label="labels ? undefined : 'Sign in with Microsoft'"
				@click="signIn"
			>
				<LogIn aria-hidden="true" />
				<span v-if="labels" class="sidebar__label">{{
					signingIn ? 'Signing in…' : 'Sign in'
				}}</span>
			</button>
		</div>
	</nav>
</template>

<style scoped>
.sidebar {
	display: flex;
	flex-direction: column;
	gap: 6px;
	padding: 10px 8px;
	width: 64px;
	background: color-mix(
		in srgb,
		var(--k-background) calc((1 - var(--k-glass)) * 100%),
		transparent
	);
	overflow-y: auto;
	overflow-x: hidden;
}
.sidebar--left {
	border-right: 1px solid color-mix(in srgb, var(--k-border) 60%, transparent);
}
.sidebar--right {
	border-left: 1px solid color-mix(in srgb, var(--k-border) 60%, transparent);
}
.sidebar--labels {
	width: 220px;
}
.sidebar--top {
	flex-direction: row;
	align-items: center;
	width: auto;
	padding: 6px 12px;
	overflow-x: auto;
	border-bottom: 1px solid color-mix(in srgb, var(--k-border) 60%, transparent);
}
.sidebar__group {
	display: flex;
	flex-direction: column;
	gap: 4px;
}
.sidebar--top .sidebar__group {
	flex-direction: row;
}
.sidebar__divider {
	height: 1px;
	margin: 4px 8px;
	background: var(--k-border);
}
.sidebar__spacer {
	flex: 1;
}
.sidebar__item {
	position: relative;
	display: flex;
	align-items: center;
	gap: 12px;
	width: 100%;
	height: 46px;
	padding: 0 12px;
	border: 0;
	border-radius: var(--k-radius);
	background: transparent;
	color: var(--k-muted);
	font: inherit;
	font-weight: 600;
	text-decoration: none;
	cursor: pointer;
	transition:
		background var(--k-fast) var(--k-ease),
		color var(--k-fast) var(--k-ease);
}
.sidebar:not(.sidebar--labels) .sidebar__item {
	justify-content: center;
	padding: 0;
}
.sidebar--top .sidebar__item {
	width: auto;
	height: 36px;
	padding: 0 14px;
	border-radius: 999px;
}
.sidebar__item:hover {
	background: var(--k-raised);
	color: var(--k-text);
}
.sidebar__item--active {
	background: var(--k-accent-soft);
	color: var(--k-accent);
}
.sidebar__item--active::before {
	content: '';
	position: absolute;
	left: -8px;
	top: 12px;
	bottom: 12px;
	width: 3px;
	border-radius: 0 3px 3px 0;
	background: var(--k-accent);
}
.sidebar--right .sidebar__item--active::before {
	left: auto;
	right: -8px;
	border-radius: 3px 0 0 3px;
}
.sidebar--top .sidebar__item--active::before {
	display: none;
}
.sidebar__item > svg {
	width: 22px;
	height: 22px;
	flex-shrink: 0;
}
.sidebar--top .sidebar__item > svg {
	width: 18px;
	height: 18px;
}
.sidebar__label {
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}
.sidebar__create {
	color: var(--k-accent);
}
.sidebar__icon {
	position: relative;
	display: grid;
	place-items: center;
	width: 34px;
	height: 34px;
	flex-shrink: 0;
	border-radius: calc(var(--k-radius) * 0.6);
	background: var(--k-raised);
	overflow: visible;
}
.sidebar__icon img {
	width: 100%;
	height: 100%;
	object-fit: cover;
	border-radius: inherit;
}
.sidebar__icon svg {
	width: 18px;
	height: 18px;
}
.sidebar__live {
	position: absolute;
	right: -3px;
	bottom: -3px;
	width: 11px;
	height: 11px;
	border-radius: 50%;
	background: var(--k-success);
	border: 2px solid var(--k-background);
}
.sidebar__avatar {
	display: grid;
	place-items: center;
	width: 30px;
	height: 30px;
	flex-shrink: 0;
	border-radius: 50%;
	background: var(--k-accent);
	color: var(--k-on-accent);
	font-weight: 800;
}
</style>
