<script setup lang="ts">
import { CircleCheck, Globe2, TriangleAlert } from 'lucide-vue-next'
import { ref, watch } from 'vue'

import type { Instance } from '@/engine/types'
import { E4MC_ID, type HostSetup, setUpHosting } from '@/lib/hosting'
import { showError } from '@/stores/toasts'
import { KButton, KModal } from '@/ui'

const open = defineModel<boolean>('open', { default: false })
const props = defineProps<{ instance: Instance; installed: Set<string> }>()
const emit = defineEmits<{ changed: [] }>()

const working = ref(false)
const result = ref<HostSetup | null>(null)

watch(open, (value) => {
	if (value)
		result.value = props.installed.has(E4MC_ID) ? { state: 'ready', untested: false } : null
})

async function setUp(): Promise<void> {
	working.value = true
	try {
		result.value = await setUpHosting(props.instance)
		emit('changed')
	} catch (error) {
		showError(error, 'Could not set up hosting')
	} finally {
		working.value = false
	}
}
</script>

<template>
	<KModal v-model:open="open" title="Host a world for friends" width="560px">
		<div class="k-stack host">
			<p class="k-muted">
				Friends anywhere can join your singleplayer world, with no port forwarding. Kestrel adds
				<strong>e4mc</strong>, a free open-source mod that gives your world a public address while
				it is open to LAN.
			</p>

			<div v-if="result?.state === 'unsupported'" class="host__note host__note--warn">
				<TriangleAlert aria-hidden="true" /> {{ result.reason }}
			</div>
			<div v-else-if="result?.state === 'ready'" class="host__note host__note--ok">
				<CircleCheck aria-hidden="true" />
				<span>
					Hosting is set up in {{ instance.name }}.
					<template v-if="result.untested">
						The mod isn't listed for Minecraft {{ instance.game_version }} yet, so Kestrel added the
						newest build for 26.x. If the game won't start, remove e4mc in Content.
					</template>
				</span>
			</div>

			<ol class="host__steps">
				<li>
					<strong>Start a world</strong> in {{ instance.name }}, press <kbd>Esc</kbd> and choose
					<em>Open to LAN</em>, then <em>Start LAN World</em>.
				</li>
				<li>
					A line in chat shows your address, like <code>funny-words.eu.e4mc.link</code>. With
					Kestrel Menu it is copied for you; otherwise click it to copy it.
				</li>
				<li>
					Send it to your friends. In Minecraft they choose
					<em>Multiplayer → Direct Connection</em> and paste it, or in Kestrel they paste it on the
					<em>Servers</em> page.
				</li>
			</ol>
			<p class="k-faint k-small">
				Anyone with the address can join while your world is open, and friends need the same
				Minecraft version and mods. Leaving the world closes it. e4mc is run by its own team, not by
				Kestrel.
			</p>
			<p class="k-faint k-small">
				Want a server that keeps running without you in the game?
				<RouterLink to="/host" @click="open = false">Make one in My servers</RouterLink>.
			</p>
		</div>
		<template #footer>
			<KButton variant="ghost" @click="open = false">Close</KButton>
			<KButton
				v-if="result?.state !== 'ready'"
				variant="primary"
				:loading="working"
				:disabled="result?.state === 'unsupported'"
				@click="setUp"
			>
				<Globe2 aria-hidden="true" /> Set up hosting
			</KButton>
		</template>
	</KModal>
</template>

<style scoped>
.host__steps {
	display: grid;
	gap: 10px;
	margin: 0;
	padding-left: 1.3em;
}
.host__steps code,
.host kbd {
	padding: 1px 5px;
	border-radius: 4px;
	background: var(--k-raised);
	font-size: 0.9em;
}
.host__note {
	display: flex;
	gap: 10px;
	align-items: flex-start;
	padding: 10px 12px;
	border-radius: var(--k-radius-sm);
}
.host__note svg {
	flex: none;
	width: 18px;
	height: 18px;
	margin-top: 2px;
}
.host__note--ok {
	background: color-mix(in srgb, var(--k-success) 14%, transparent);
}
.host__note--ok svg {
	color: var(--k-success);
}
.host__note--warn {
	background: color-mix(in srgb, var(--k-warning) 14%, transparent);
}
.host__note--warn svg {
	color: var(--k-warning);
}
</style>
