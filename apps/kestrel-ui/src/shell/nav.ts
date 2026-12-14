import {
	BarChart3,
	Compass,
	House,
	Images,
	LayoutGrid,
	Puzzle,
	Server,
	ServerCog,
	Shirt,
} from 'lucide-vue-next'
import type { Component } from 'vue'

import type { NavItemId } from '@/prefs/model'

export const NAV: Record<NavItemId, { label: string; to: string; icon: Component }> = {
	home: { label: 'Home', to: '/', icon: House },
	library: { label: 'Library', to: '/library', icon: LayoutGrid },
	browse: { label: 'Browse', to: '/browse/mod', icon: Compass },
	servers: { label: 'Servers', to: '/servers', icon: Server },
	host: { label: 'My servers', to: '/host', icon: ServerCog },
	skins: { label: 'Skins', to: '/skins', icon: Shirt },
	screenshots: { label: 'Screenshots', to: '/screenshots', icon: Images },
	stats: { label: 'Stats', to: '/stats', icon: BarChart3 },
	plugins: { label: 'Plugins', to: '/plugins', icon: Puzzle },
}
