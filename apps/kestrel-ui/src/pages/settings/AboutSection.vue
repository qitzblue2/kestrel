<script setup lang="ts">
import { getVersion } from '@tauri-apps/api/app'
import { openUrl } from '@tauri-apps/plugin-opener'
import { ExternalLink, FolderOpen } from 'lucide-vue-next'
import { onMounted, ref } from 'vue'

import { system } from '@/engine/api'
import KestrelMark from '@/shell/KestrelMark.vue'
import { showError } from '@/stores/toasts'
import { KButton } from '@/ui'

const version = ref('')
onMounted(async () => {
	version.value = await getVersion().catch(() => '')
})
</script>

<template>
	<section class="k-stack">
		<div class="k-card about">
			<KestrelMark :size="64" />
			<div>
				<h3>Kestrel Launcher</h3>
				<p class="k-muted" style="margin: 0">Version {{ version || 'unknown' }}</p>
			</div>
		</div>
		<div class="k-card k-stack">
			<h3 class="k-section-title">Licence and credits</h3>
			<p style="margin: 0">
				Kestrel Launcher is free software under the GNU General Public License, version 3. You can
				share and change it under the same licence.
			</p>
			<p class="k-muted" style="margin: 0">
				Its game engine (installing, launching and managing Minecraft) is built on the open-source
				engine of the Modrinth App by Rinth, Inc., also licensed under GPL-3.0. The interface is
				Kestrel's own. Kestrel is not made by or affiliated with Modrinth, Mojang or Microsoft.
				Minecraft is a trademark of Mojang.
			</p>
			<div class="k-row k-wrap">
				<KButton size="sm" @click="openUrl('https://github.com/qitzblue2/kestrel-launcher')"
					><ExternalLink /> Source code</KButton
				>
				<KButton size="sm" @click="openUrl('https://www.gnu.org/licenses/gpl-3.0.html')"
					><ExternalLink /> GPL-3.0</KButton
				>
				<KButton size="sm" @click="openUrl('https://github.com/modrinth/code')"
					><ExternalLink /> Modrinth engine</KButton
				>
			</div>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Troubleshooting</h3>
			<div class="k-row" style="margin-top: 8px">
				<KButton @click="system.showLauncherLogs().catch((e) => showError(e))"
					><FolderOpen /> Open launcher logs</KButton
				>
			</div>
		</div>
	</section>
</template>

<style scoped>
.about {
	display: flex;
	align-items: center;
	gap: 16px;
}
</style>
