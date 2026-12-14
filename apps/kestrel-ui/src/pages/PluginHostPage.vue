<script setup lang="ts">
import { Puzzle } from 'lucide-vue-next'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { handleBridgeRequest, isBridgeRequest, themeMessage } from '@/plugins/bridge'
import { findPluginPage, installedPlugins } from '@/plugins/registry'
import { activeTheme } from '@/prefs/store'
import { KButton, KEmpty } from '@/ui'

const props = defineProps<{ id: string }>()
const router = useRouter()
const frame = ref<HTMLIFrameElement | null>(null)
const page = computed(() => findPluginPage(props.id))

function post(message: unknown): void {
	// The frame is sandboxed without same-origin, so its origin is "null" and "*" is the only target.
	frame.value?.contentWindow?.postMessage(message, '*')
}

async function onMessage(event: MessageEvent): Promise<void> {
	const current = page.value
	if (!current || !frame.value || event.source !== frame.value.contentWindow) return
	if (!isBridgeRequest(event.data)) return
	const request = event.data
	try {
		const result = await handleBridgeRequest(current.pluginId, request, {
			router,
			theme: () => activeTheme.value,
			pluginName: current.pluginName,
		})
		post({ kestrel: 1, id: request.id, result })
	} catch (error) {
		post({
			kestrel: 1,
			id: request.id,
			error: error instanceof Error ? error.message : String(error),
		})
	}
}

onMounted(() => window.addEventListener('message', onMessage))
onBeforeUnmount(() => window.removeEventListener('message', onMessage))
watch(activeTheme, (theme) => post(themeMessage(theme)), { deep: true })
</script>

<template>
	<div v-if="page" class="plugin-host">
		<iframe
			ref="frame"
			:key="page.url"
			:src="page.url"
			:title="page.label"
			sandbox="allow-scripts allow-forms"
			referrerpolicy="no-referrer"
			class="plugin-host__frame"
			@load="post(themeMessage(activeTheme))"
		/>
	</div>
	<div v-else class="k-page">
		<KEmpty
			:icon="Puzzle"
			title="This plugin page is not available"
			:text="
				installedPlugins.length
					? 'The plugin may be turned off or removed.'
					: 'Plugins are still loading.'
			"
		>
			<KButton to="/plugins">Plugins</KButton>
		</KEmpty>
	</div>
</template>

<style scoped>
.plugin-host {
	height: 100%;
	display: flex;
}
.plugin-host__frame {
	flex: 1;
	border: 0;
	background: var(--k-background);
	/* A matching colour scheme keeps browsers from painting an opaque white backdrop. */
	color-scheme: normal;
}
</style>
