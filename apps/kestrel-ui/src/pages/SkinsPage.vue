<script setup lang="ts">
import { open as openFile } from '@tauri-apps/plugin-dialog'
import { Check, Plus, Shirt, Trash2, UserRound } from 'lucide-vue-next'
import { computed, onMounted, ref, watch } from 'vue'

import { skins as skinApi, type Cape, type Skin, type SkinVariant } from '@/engine/api'
import { activeAccount, signIn, signingIn } from '@/stores/accounts'
import { showError, toast } from '@/stores/toasts'
import { KButton, KEmpty, KSegmented, KSpinner } from '@/ui'

const skinList = ref<Skin[]>([])
const capeList = ref<Cape[]>([])
const loading = ref(false)
const busy = ref<string | null>(null)
const previews = ref<Record<string, string>>({})
const newVariant = ref<SkinVariant>('CLASSIC')

const equipped = computed(() => skinList.value.find((skin) => skin.is_equipped) ?? null)
const equippedCape = computed(() => capeList.value.find((cape) => cape.is_equipped) ?? null)

/** Built-in skins come in sets named after Minecraft events; the Modrinth-branded set is left out. */
const groups = computed(() => {
	const out: { title: string; items: Skin[] }[] = []
	const yours = skinList.value.filter((skin) => skin.source !== 'default')
	if (yours.length) out.push({ title: 'Your skins', items: yours })
	const sets = new Map<string, Skin[]>()
	for (const skin of skinList.value) {
		if (skin.source !== 'default') continue
		const title = skin.section || 'Default skins'
		if (/modrinth/i.test(title)) continue
		sets.set(title, [...(sets.get(title) ?? []), skin])
	}
	for (const [title, items] of sets) out.push({ title, items })
	return out
})

function previewKey(skin: Skin, cape: Cape | null): string {
	return `${skin.texture_key}|${skin.variant}|${cape?.id ?? ''}`
}

/** Renders pictures one at a time, so a long list doesn't hold up the page. */
async function renderPreviews(): Promise<void> {
	const wanted: [Skin, Cape | null][] = []
	if (equipped.value) wanted.push([equipped.value, equippedCape.value])
	for (const group of groups.value) for (const skin of group.items) wanted.push([skin, null])
	for (const [skin, cape] of wanted) {
		const key = previewKey(skin, cape)
		if (previews.value[key]) continue
		try {
			previews.value[key] = await skinApi.preview(skin, cape?.texture ?? null)
		} catch (error) {
			console.warn('Could not draw skin', error)
		}
	}
}

async function load(): Promise<void> {
	if (!activeAccount.value) return
	loading.value = true
	try {
		const [skinsResult, capesResult] = await Promise.all([skinApi.list(), skinApi.capes()])
		skinList.value = skinsResult
		capeList.value = capesResult
	} catch (error) {
		showError(error, 'Could not load your skins')
	} finally {
		loading.value = false
	}
	void renderPreviews()
}

async function applyChange(label: string, change: () => Promise<unknown>): Promise<void> {
	busy.value = label
	try {
		await change()
		await skinApi.apply()
		toast({
			title: 'Skin updated',
			text: 'Minecraft shows it the next time you join.',
			tone: 'success',
		})
	} catch (error) {
		showError(error, 'Could not change your skin')
	} finally {
		busy.value = null
		await load()
	}
}

function equip(skin: Skin): Promise<void> {
	return applyChange(skin.texture_key, () =>
		skinApi.equip({ ...skin, cape_id: equippedCape.value?.id ?? null }),
	)
}

function chooseCape(cape: Cape | null): Promise<void> {
	const skin = equipped.value
	if (!skin) return Promise.resolve()
	return applyChange(`cape:${cape?.id ?? 'none'}`, () =>
		skinApi.equip({ ...skin, cape_id: cape?.id ?? null }),
	)
}

async function remove(skin: Skin): Promise<void> {
	busy.value = `remove:${skin.texture_key}`
	try {
		await skinApi.remove(skin)
	} catch (error) {
		showError(error, 'Could not remove the skin')
	} finally {
		busy.value = null
		await load()
	}
}

async function addSkin(): Promise<void> {
	const path = await openFile({
		title: 'Choose a skin',
		filters: [{ name: 'Minecraft skin', extensions: ['png'] }],
	})
	if (typeof path !== 'string') return
	await applyChange('add', async () => {
		const blob = await skinApi.readFile(path)
		await skinApi.add(blob, newVariant.value, equippedCape.value)
	})
}

function skinLabel(skin: Skin): string {
	if (skin.name) return skin.name
	if (skin.source === 'custom_external') return 'Current skin'
	return 'Custom skin'
}

onMounted(load)
watch(() => activeAccount.value?.profile.id, load)
</script>

<template>
	<div class="k-page">
		<header class="k-page-header"><h1>Skins &amp; capes</h1></header>

		<KEmpty
			v-if="!activeAccount"
			:icon="UserRound"
			title="Sign in to change your skin"
			text="Skins and capes belong to your Minecraft account."
		>
			<KButton variant="primary" :loading="signingIn" @click="signIn">Sign in</KButton>
		</KEmpty>

		<div v-else-if="loading && skinList.length === 0" class="skins__loading"><KSpinner /></div>

		<div v-else class="skins">
			<section class="k-card skins__current">
				<div class="skins__stage">
					<img
						v-if="equipped && previews[previewKey(equipped, equippedCape)]"
						:src="previews[previewKey(equipped, equippedCape)]"
						:alt="`${activeAccount.profile.name} wearing ${skinLabel(equipped)}`"
					/>
					<KSpinner v-else />
				</div>
				<div class="k-stack">
					<h2>{{ activeAccount.profile.name }}</h2>
					<p v-if="equipped" class="k-muted k-small">
						{{ skinLabel(equipped) }} ·
						{{ equipped.variant === 'SLIM' ? 'Slim arms' : 'Wide arms' }}
					</p>
				</div>

				<div class="k-stack">
					<h3 class="k-small k-muted">Cape</h3>
					<p v-if="capeList.length === 0" class="k-faint k-small">
						This account has no capes. Capes come from Minecraft events and purchases.
					</p>
					<div v-else class="capes">
						<button
							type="button"
							class="cape"
							:class="{ 'cape--on': !equippedCape }"
							:disabled="!!busy"
							@click="chooseCape(null)"
						>
							<span class="cape__none">—</span>
							<span class="k-small">No cape</span>
						</button>
						<button
							v-for="cape in capeList"
							:key="cape.id"
							type="button"
							class="cape"
							:class="{ 'cape--on': cape.is_equipped }"
							:disabled="!!busy"
							:title="cape.name"
							@click="chooseCape(cape)"
						>
							<span class="cape__art" :style="{ backgroundImage: `url(${cape.texture})` }" />
							<span class="k-small k-truncate">{{ cape.name }}</span>
						</button>
					</div>
				</div>
			</section>

			<div class="k-stack skins__list">
				<section class="k-card k-row skins__add">
					<Shirt class="skins__add-icon" aria-hidden="true" />
					<div class="k-grow">
						<h2>Add a skin</h2>
						<p class="k-muted k-small">A 64×64 PNG from your computer. It is worn straight away.</p>
					</div>
					<KSegmented
						v-model="newVariant"
						label="Arm width"
						:options="[
							{ value: 'CLASSIC', label: 'Wide' },
							{ value: 'SLIM', label: 'Slim' },
						]"
					/>
					<KButton variant="primary" :loading="busy === 'add'" :disabled="!!busy" @click="addSkin">
						<Plus aria-hidden="true" /> Choose file
					</KButton>
				</section>

				<section v-for="group in groups" :key="group.title" class="k-stack">
					<h2>{{ group.title }}</h2>
					<div class="skin-grid">
						<article
							v-for="skin in group.items"
							:key="skin.texture_key"
							class="k-card skin"
							:class="{ 'skin--on': skin.is_equipped }"
						>
							<div class="skin__art">
								<img
									v-if="previews[previewKey(skin, null)]"
									:src="previews[previewKey(skin, null)]"
									:alt="skinLabel(skin)"
									loading="lazy"
								/>
							</div>
							<span class="k-small k-truncate"
								>{{ skinLabel(skin) }}
								<span class="k-faint">· {{ skin.variant === 'SLIM' ? 'Slim' : 'Wide' }}</span></span
							>
							<div class="k-row skin__actions">
								<KButton v-if="skin.is_equipped" size="sm" variant="ghost" disabled>
									<Check aria-hidden="true" /> Wearing
								</KButton>
								<KButton
									v-else
									size="sm"
									:loading="busy === skin.texture_key"
									:disabled="!!busy"
									@click="equip(skin)"
									>Wear</KButton
								>
								<KButton
									v-if="skin.source === 'custom' && !skin.is_equipped"
									size="sm"
									variant="ghost"
									icon-only
									label="Remove skin"
									:loading="busy === `remove:${skin.texture_key}`"
									:disabled="!!busy"
									@click="remove(skin)"
								>
									<Trash2 aria-hidden="true" />
								</KButton>
							</div>
						</article>
					</div>
				</section>
			</div>
		</div>
	</div>
</template>

<style scoped>
.skins__loading {
	display: grid;
	place-items: center;
	padding: 60px;
}
.skins {
	display: grid;
	grid-template-columns: minmax(240px, 320px) 1fr;
	gap: var(--k-gap);
	align-items: start;
}
@media (max-width: 820px) {
	.skins {
		grid-template-columns: 1fr;
	}
}
.skins__current {
	display: flex;
	flex-direction: column;
	gap: var(--k-gap);
	position: sticky;
	top: 0;
}
.skins__stage {
	display: grid;
	place-items: center;
	aspect-ratio: 3 / 4;
	border-radius: var(--k-radius-sm);
	background: radial-gradient(circle at 50% 35%, var(--k-accent-soft), transparent 70%);
}
.skins__stage img {
	max-width: 100%;
	max-height: 100%;
	image-rendering: auto;
}
.capes {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(72px, 1fr));
	gap: 8px;
}
.cape {
	display: flex;
	flex-direction: column;
	align-items: center;
	gap: 4px;
	padding: 6px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm);
	background: transparent;
	color: inherit;
	cursor: pointer;
	min-width: 0;
}
.cape:hover:not(:disabled) {
	background: var(--k-raised);
}
.cape--on {
	border-color: var(--k-accent);
	background: var(--k-accent-soft);
}
.cape__art {
	/* The front of a cape is the 10×16 block at (1,1) of the 64×32 texture. */
	width: 30px;
	height: 48px;
	background-size: 192px 96px;
	background-position: -3px -3px;
	image-rendering: pixelated;
}
.cape__none {
	display: grid;
	place-items: center;
	width: 30px;
	height: 48px;
	color: var(--k-faint);
}
.skins__add-icon {
	width: 28px;
	height: 28px;
	color: var(--k-accent);
}
.skins__add {
	flex-wrap: wrap;
}
.skin-grid {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(124px, 1fr));
	gap: var(--k-gap);
}
.skin {
	display: flex;
	flex-direction: column;
	gap: 6px;
	min-width: 0;
}
.skin--on {
	outline: 2px solid var(--k-accent);
}
.skin__art {
	display: grid;
	place-items: center;
	aspect-ratio: 3 / 4;
}
.skin__art img {
	max-width: 100%;
	max-height: 100%;
}
.skin__actions {
	gap: 6px;
}
</style>
