import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
	{ path: '/', name: 'home', component: () => import('@/pages/HomePage.vue') },
	{ path: '/library', name: 'library', component: () => import('@/pages/LibraryPage.vue') },
	{
		path: '/instance/:id/:tab?',
		name: 'instance',
		component: () => import('@/pages/instance/InstancePage.vue'),
		props: true,
	},
	{
		path: '/browse/:type?',
		name: 'browse',
		component: () => import('@/pages/BrowsePage.vue'),
		props: true,
	},
	{
		path: '/project/:id',
		name: 'project',
		component: () => import('@/pages/ProjectPage.vue'),
		props: true,
	},
	{ path: '/servers', name: 'servers', component: () => import('@/pages/ServersPage.vue') },
	{ path: '/host', name: 'host', component: () => import('@/pages/HostPage.vue') },
	{
		path: '/host/:id',
		name: 'host-server',
		component: () => import('@/pages/HostedServerPage.vue'),
	},
	{ path: '/skins', name: 'skins', component: () => import('@/pages/SkinsPage.vue') },
	{
		path: '/screenshots',
		name: 'screenshots',
		component: () => import('@/pages/ScreenshotsPage.vue'),
	},
	{ path: '/stats', name: 'stats', component: () => import('@/pages/StatsPage.vue') },
	{ path: '/plugins', name: 'plugins', component: () => import('@/pages/PluginsPage.vue') },
	{
		path: '/plugin/:id',
		name: 'plugin',
		component: () => import('@/pages/PluginHostPage.vue'),
		props: true,
	},
	{
		path: '/settings/:section?',
		name: 'settings',
		component: () => import('@/pages/settings/SettingsPage.vue'),
		props: true,
	},
	{ path: '/:pathMatch(.*)*', redirect: '/' },
]

export const router = createRouter({
	history: createWebHistory(),
	routes,
	scrollBehavior: () => ({ top: 0 }),
})
