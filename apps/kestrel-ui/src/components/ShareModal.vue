<script setup lang="ts">
import { save } from '@tauri-apps/plugin-dialog'
import { File, Folder, Share2 } from 'lucide-vue-next'
import { computed, ref, watch } from 'vue'

import { type ExportCandidate, instances as instanceApi, system } from '@/engine/api'
import type { Instance } from '@/engine/types'
import { showError, toast } from '@/stores/toasts'
import { KButton, KInput, KModal, KSpinner } from '@/ui'

const open = defineModel<boolean>('open', { default: false })
const props = defineProps<{ instance: Instance }>()

const candidates = ref<ExportCandidate[]>([])
const chosen = ref<Set<string>>(new Set())
const loading = ref(false)
const saving = ref(false)
const name = ref('')
const version = ref('1.0.0')
const description = ref('')

/** Folders that are about the player, not the pack: left out unless they are ticked. */
const PRIVATE = /^(saves|screenshots|logs|crash-reports|\.?cache|options\.txt$|servers\.dat)/

const note = computed(() => {
	const picked = [...chosen.value]
	if (picked.some((path) => path.startsWith('saves')))
		return 'Your worlds are included, so the file can be big.'
	return ''
})

async function load(): Promise<void> {
	loading.value = true
	name.value = props.instance.name
	try {
		candidates.value = (await instanceApi.exportCandidates(props.instance.id)).filter(
			(candidate) => !candidate.disabled,
		)
		chosen.value = new Set(
			candidates.value
				.filter((candidate) => candidate.defaultSelected && !PRIVATE.test(candidate.path))
				.map((candidate) => candidate.path),
		)
	} catch (error) {
		showError(error, 'Could not read the instance')
	} finally {
		loading.value = false
	}
}

function toggle(path: string): void {
	const next = new Set(chosen.value)
	if (next.has(path)) next.delete(path)
	else next.add(path)
	chosen.value = next
}

function describe(candidate: ExportCandidate): string {
	if (candidate.type === 'directory') {
		return candidate.count == null
			? ''
			: `${candidate.count} item${candidate.count === 1 ? '' : 's'}`
	}
	if (candidate.size == null) return ''
	return candidate.size > 1024 * 1024
		? `${(candidate.size / 1024 / 1024).toFixed(1)} MB`
		: `${Math.max(1, Math.round(candidate.size / 1024))} KB`
}

async function share(): Promise<void> {
	const safeName = (name.value.trim() || props.instance.name).replace(/[\\/:*?"<>|]+/g, '-')
	const path = await save({
		title: 'Save the instance as a file',
		defaultPath: `${safeName}.mrpack`,
		filters: [{ name: 'Modpack', extensions: ['mrpack'] }],
	})
	if (!path) return
	saving.value = true
	try {
		await instanceApi.exportPack(props.instance.id, path, {
			include: [...chosen.value],
			name: name.value.trim() || null,
			version: version.value.trim() || null,
			description: description.value.trim() || null,
		})
		open.value = false
		toast({
			title: 'Instance saved',
			text: 'Send the file to a friend. In Kestrel they choose New instance, then Import a modpack file.',
			tone: 'success',
		})
		void system.revealPath(path).catch(() => undefined)
	} catch (error) {
		showError(error, 'Could not save the instance')
	} finally {
		saving.value = false
	}
}

watch(open, (value) => {
	if (value) void load()
})
</script>

<template>
	<KModal v-model:open="open" title="Share this instance" width="560px">
		<div class="k-stack">
			<p class="k-muted k-small">
				Saves {{ instance.name }} as one <strong>.mrpack</strong> file. Mods from Modrinth are
				linked, not copied, so the file stays small. Anyone with Kestrel or another launcher that
				opens Modrinth packs can play it.
			</p>
			<div class="share__fields">
				<KInput v-model="name" label="Name" placeholder="Pack name" />
				<KInput v-model="version" label="Version" placeholder="1.0.0" />
			</div>
			<KInput v-model="description" label="Description" placeholder="Description (optional)" />

			<h3 class="k-small k-muted">What to include</h3>
			<div v-if="loading" class="share__loading"><KSpinner /></div>
			<ul v-else class="share__list">
				<li v-for="candidate in candidates" :key="candidate.path">
					<label class="share__item">
						<input
							type="checkbox"
							:checked="chosen.has(candidate.path)"
							@change="toggle(candidate.path)"
						/>
						<component
							:is="candidate.type === 'directory' ? Folder : File"
							class="share__icon"
							aria-hidden="true"
						/>
						<span class="k-grow k-truncate">{{ candidate.path }}</span>
						<span class="k-faint k-small">{{ describe(candidate) }}</span>
					</label>
				</li>
			</ul>
			<p v-if="note" class="k-small share__note">{{ note }}</p>
		</div>
		<template #footer>
			<KButton variant="ghost" @click="open = false">Cancel</KButton>
			<KButton variant="primary" :loading="saving" :disabled="loading" @click="share">
				<Share2 aria-hidden="true" /> Save file
			</KButton>
		</template>
	</KModal>
</template>

<style scoped>
.share__fields {
	display: grid;
	grid-template-columns: 2fr 1fr;
	gap: var(--k-gap);
}
.share__loading {
	display: grid;
	place-items: center;
	padding: 24px;
}
.share__list {
	list-style: none;
	margin: 0;
	padding: 4px;
	max-height: 260px;
	overflow-y: auto;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm);
}
.share__item {
	display: flex;
	align-items: center;
	gap: 10px;
	padding: 6px 8px;
	border-radius: var(--k-radius-sm);
	cursor: pointer;
	min-width: 0;
}
.share__item:hover {
	background: var(--k-raised);
}
.share__item input {
	accent-color: var(--k-accent);
}
.share__icon {
	width: 16px;
	height: 16px;
	color: var(--k-faint);
	flex: none;
}
.share__note {
	color: var(--k-warning);
}
</style>
