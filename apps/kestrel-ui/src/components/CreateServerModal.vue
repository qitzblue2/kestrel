<script setup lang="ts">
import { openUrl } from '@tauri-apps/plugin-opener'
import { computed, ref, watch } from 'vue'

import { type HostedServer, hosted, java, type ServerSoftware } from '@/engine/api'
import { memoryLabel, memoryLimit, SOFTWARE, suggestedMemory } from '@/lib/hostedServers'
import { showError } from '@/stores/toasts'
import { KButton, KInput, KModal, KSegmented, KSelect, KSlider, KSpinner, KToggle } from '@/ui'

const open = defineModel<boolean>('open', { default: false })
const emit = defineEmits<{ created: [server: HostedServer] }>()

const EULA_URL = 'https://aka.ms/MinecraftEULA'

const name = ref('')
const software = ref<ServerSoftware>('vanilla')
const versions = ref<string[]>([])
const version = ref('')
const loadingVersions = ref(false)
const systemMb = ref(8192)
const memory = ref(2048)
const eula = ref(false)
const creating = ref(false)

const maxMemory = computed(() => memoryLimit(systemMb.value))
const canCreate = computed(
	() => name.value.trim().length > 0 && !!version.value && eula.value && !creating.value,
)

async function loadVersions(): Promise<void> {
	loadingVersions.value = true
	const wanted = software.value
	try {
		const list = await hosted.versions(wanted)
		if (software.value !== wanted) return
		versions.value = list
		if (!list.includes(version.value)) version.value = list[0] ?? ''
	} catch (error) {
		versions.value = []
		version.value = ''
		showError(error, 'Could not load Minecraft versions')
	} finally {
		loadingVersions.value = false
	}
}

watch(software, loadVersions)
watch(open, async (value) => {
	if (!value) return
	name.value = ''
	eula.value = false
	void loadVersions()
	try {
		systemMb.value = Math.floor((await java.maxMemory()) / 1024) || 8192
	} catch {
		systemMb.value = 8192
	}
	memory.value = Math.min(suggestedMemory(systemMb.value), maxMemory.value)
})

async function create(): Promise<void> {
	if (!canCreate.value) return
	creating.value = true
	try {
		const server = await hosted.create(
			name.value.trim(),
			software.value,
			version.value,
			memory.value,
			eula.value,
		)
		open.value = false
		emit('created', server)
	} catch (error) {
		showError(error, 'Could not make the server')
	} finally {
		creating.value = false
	}
}
</script>

<template>
	<KModal v-model:open="open" title="New server" width="560px" :dismissible="!creating">
		<form class="k-stack" @submit.prevent="create">
			<KInput v-model="name" label="Name" placeholder="Our survival world" />

			<div class="k-stack">
				<span class="k-section-title">Type</span>
				<KSegmented
					v-model="software"
					label="Server type"
					:options="
						(Object.keys(SOFTWARE) as ServerSoftware[]).map((value) => ({
							value,
							label: SOFTWARE[value].label,
						}))
					"
				/>
				<p class="k-muted k-small">{{ SOFTWARE[software].text }}</p>
			</div>

			<label class="k-stack">
				<span class="k-section-title">Minecraft version</span>
				<div v-if="loadingVersions" class="k-row k-muted k-small">
					<KSpinner /> Loading versions…
				</div>
				<KSelect
					v-else
					v-model="version"
					label="Minecraft version"
					:options="versions.map((value) => ({ value, label: value }))"
				/>
			</label>

			<div class="k-stack">
				<span class="k-section-title">Memory: {{ memoryLabel(memory) }}</span>
				<KSlider
					v-model="memory"
					:min="1024"
					:max="Math.max(1024, maxMemory)"
					:step="512"
					label="Server memory"
					unit=" MB"
				/>
				<p class="k-faint k-small">2 GB is plenty for a few friends. More helps with mods.</p>
			</div>

			<label class="create-server__eula">
				<KToggle v-model="eula" label="I agree to the Minecraft EULA" />
				<span class="k-small">
					I agree to the
					<a href="#" @click.prevent="openUrl(EULA_URL)">Minecraft End User License Agreement</a>.
					Mojang requires this to run a server.
				</span>
			</label>

			<p v-if="creating" class="k-row k-muted k-small">
				<KSpinner /> Downloading the server. This can take a minute…
			</p>

			<div class="create-server__footer">
				<KButton variant="ghost" :disabled="creating" @click="open = false">Cancel</KButton>
				<KButton variant="primary" type="submit" :disabled="!canCreate" :loading="creating">
					Make server
				</KButton>
			</div>
		</form>
	</KModal>
</template>

<style scoped>
.create-server__eula {
	display: flex;
	align-items: center;
	gap: 12px;
	padding: 12px;
	border-radius: var(--k-radius-md, 10px);
	background: var(--k-surface-2, rgba(127, 127, 127, 0.08));
}
.create-server__eula a {
	color: var(--k-accent);
}
.create-server__footer {
	display: flex;
	justify-content: flex-end;
	gap: 8px;
}
</style>
