<script setup lang="ts">
import { Check, Plus, Search } from 'lucide-vue-next'
import { computed, ref, watch } from 'vue'

import InstanceIcon from '@/components/InstanceIcon.vue'
import { instances } from '@/engine/api'
import { instanceSummary } from '@/lib/format'
import { fits, installInto } from '@/lib/install'
import { instanceList } from '@/stores/library'
import { installRequest, openCreateInstance } from '@/stores/ui'
import { KButton, KEmpty, KInput, KModal, KToggle } from '@/ui'

const open = computed({
	get: () => installRequest.value !== null,
	set: (value) => {
		if (!value) installRequest.value = null
	},
})
const query = ref('')
const showAll = ref(false)
const installed = ref(new Set<string>())
const busy = ref<string | null>(null)

watch(installRequest, async (request) => {
	query.value = ''
	installed.value = new Set()
	if (!request) return
	const found = new Set<string>()
	await Promise.all(
		instanceList.value.map(async (instance) => {
			const ids = await instances.installedProjectIds(instance.id).catch((): string[] => [])
			if (ids.includes(request.projectId)) found.add(instance.id)
		}),
	)
	installed.value = found
})

const candidates = computed(() => {
	const request = installRequest.value
	if (!request) return []
	const needle = query.value.trim().toLowerCase()
	return instanceList.value
		.filter((instance) => instance.install_stage === 'installed' && !instance.content_locked)
		.filter((instance) => showAll.value || fits(request, instance))
		.filter((instance) => !needle || instance.name.toLowerCase().includes(needle))
})

function newInstance(): void {
	open.value = false
	openCreateInstance()
}

async function install(id: string): Promise<void> {
	const request = installRequest.value
	const instance = instanceList.value.find((item) => item.id === id)
	if (!request || !instance) return
	busy.value = id
	if (await installInto(request, instance)) installed.value = new Set([...installed.value, id])
	busy.value = null
}
</script>

<template>
	<KModal
		v-model:open="open"
		:title="installRequest ? `Add ${installRequest.title}` : 'Add'"
		width="560px"
	>
		<div v-if="installRequest" class="k-stack">
			<KInput v-model="query" :icon="Search" placeholder="Search instances" />
			<label class="k-row" style="gap: 8px">
				<KToggle v-model="showAll" label="Show every instance" />
				<span class="k-small k-muted">Show instances it may not work with</span>
			</label>
			<KEmpty
				v-if="candidates.length === 0"
				title="No instance fits"
				:text="`It needs ${installRequest.loaders.join(', ') || 'any loader'} on ${installRequest.gameVersions.slice(0, 4).join(', ')}${installRequest.gameVersions.length > 4 ? '…' : ''}.`"
			>
				<KButton variant="primary" @click="newInstance"><Plus /> New instance</KButton>
			</KEmpty>
			<ul v-else class="targets">
				<li v-for="instance in candidates" :key="instance.id" class="targets__item">
					<InstanceIcon :instance="instance" :size="36" />
					<div class="k-grow" style="min-width: 0">
						<div class="k-truncate" style="font-weight: 650">{{ instance.name }}</div>
						<div class="k-faint k-small">{{ instanceSummary(instance) }}</div>
					</div>
					<KButton v-if="installed.has(instance.id)" size="sm" disabled><Check /> Added</KButton>
					<KButton
						v-else
						size="sm"
						variant="primary"
						:loading="busy === instance.id"
						@click="install(instance.id)"
						><Plus /> Add</KButton
					>
				</li>
			</ul>
		</div>
	</KModal>
</template>

<style scoped>
.targets {
	list-style: none;
	margin: 0;
	padding: 0;
	max-height: 50vh;
	overflow-y: auto;
	display: flex;
	flex-direction: column;
	gap: 4px;
}
.targets__item {
	display: flex;
	align-items: center;
	gap: 12px;
	padding: 8px;
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
}
</style>
