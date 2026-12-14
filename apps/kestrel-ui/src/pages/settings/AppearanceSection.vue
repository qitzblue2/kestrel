<script setup lang="ts">
import { convertFileSrc } from '@tauri-apps/api/core'
import { open as openFile } from '@tauri-apps/plugin-dialog'
import {
	Check,
	ClipboardCopy,
	ClipboardPaste,
	Copy,
	ImagePlus,
	Link,
	Pencil,
	Trash2,
	X,
} from 'lucide-vue-next'
import { computed, ref } from 'vue'

import ColorField from '@/components/ColorField.vue'
import { launcher } from '@/engine/api'
import {
	BUILT_IN_THEMES,
	isSafeImageSource,
	sanitizeTheme,
	type Theme,
	type ThemeColors,
} from '@/prefs/model'
import { activeTheme, allThemes, prefs } from '@/prefs/store'
import { showError, toast } from '@/stores/toasts'
import { KButton, KInput, KModal, KSegmented, KSetting, KSlider } from '@/ui'

const COLOR_LABELS: Record<keyof ThemeColors, string> = {
	background: 'Background',
	surface: 'Cards',
	raised: 'Raised cards and inputs',
	overlay: 'Chips and tracks',
	border: 'Borders',
	text: 'Text',
	muted: 'Secondary text',
	faint: 'Hints',
	accent: 'Accent',
	onAccent: 'Text on accent',
	danger: 'Danger',
	warning: 'Warning',
	success: 'Success',
	info: 'Info',
}
const PLACEHOLDER = '{ "name": "My theme", "colors": { … } }'
const FONTS = [
	{ value: 'Inter, "Segoe UI", system-ui, sans-serif', label: 'System sans' },
	{ value: '"Segoe UI Variable", "Segoe UI", system-ui, sans-serif', label: 'Segoe UI' },
	{ value: 'Georgia, "Times New Roman", serif', label: 'Serif' },
	{ value: '"Cascadia Code", Consolas, ui-monospace, monospace', label: 'Monospace' },
	{ value: '"Trebuchet MS", "Segoe UI", sans-serif', label: 'Trebuchet' },
]

const isBuiltIn = (theme: Theme) => BUILT_IN_THEMES.some((t) => t.id === theme.id)
const isCustom = (theme: Theme) => prefs.customThemes.some((t) => t.id === theme.id)

/** The theme being edited; always a custom theme so built-ins stay untouched. */
const editing = computed(() => prefs.customThemes.find((t) => t.id === prefs.themeId) ?? null)

function uniqueId(base: string): string {
	let id = base
	let n = 2
	while (allThemes.value.some((t) => t.id === id)) id = `${base}-${n++}`
	return id
}

function duplicate(theme: Theme): void {
	const copy = structuredClone({
		...theme,
		id: uniqueId(`custom-${theme.id.replace(/^plugin-/, '')}`),
		name: `${theme.name} copy`,
	})
	prefs.customThemes.push(copy)
	prefs.themeId = copy.id
}

function remove(theme: Theme): void {
	prefs.customThemes = prefs.customThemes.filter((t) => t.id !== theme.id)
	if (prefs.themeId === theme.id) prefs.themeId = 'kestrel'
}

const bgUrl = ref('')
async function pickBackground(): Promise<void> {
	if (!editing.value) return
	const picked = await openFile({
		multiple: false,
		filters: [{ name: 'Image', extensions: ['png', 'jpg', 'jpeg', 'webp', 'gif', 'avif'] }],
	})
	if (typeof picked !== 'string') return
	try {
		const copy = await launcher.importBackground(picked)
		editing.value.background.image = convertFileSrc(copy)
	} catch (error) {
		showError(error, 'Could not use that image')
	}
}
function useUrl(): void {
	if (!editing.value) return
	const url = bgUrl.value.trim()
	if (!url.startsWith('https://') || !isSafeImageSource(url)) {
		toast({ title: 'Use an https:// image address', tone: 'warning' })
		return
	}
	editing.value.background.image = url
	bgUrl.value = ''
}

async function exportTheme(theme: Theme): Promise<void> {
	await navigator.clipboard.writeText(JSON.stringify(theme, null, '\t'))
	toast({ title: 'Theme copied', text: 'Paste it anywhere to share it.', tone: 'success' })
}

const importOpen = ref(false)
const importText = ref('')
function importTheme(): void {
	try {
		const parsed: unknown = JSON.parse(importText.value)
		const theme = sanitizeTheme(parsed)
		theme.id = uniqueId(`custom-${theme.id}`)
		prefs.customThemes.push(theme)
		prefs.themeId = theme.id
		importOpen.value = false
		importText.value = ''
		toast({ title: `Added ${theme.name}`, tone: 'success' })
	} catch {
		toast({
			title: 'That is not a theme',
			text: 'Paste the JSON a theme export gave you.',
			tone: 'danger',
		})
	}
}
</script>

<template>
	<section class="k-stack">
		<div class="themes">
			<div
				v-for="theme in allThemes"
				:key="theme.id"
				class="theme"
				:class="{ 'theme--active': theme.id === prefs.themeId }"
			>
				<button
					type="button"
					class="theme__preview"
					:aria-pressed="theme.id === prefs.themeId"
					:aria-label="`Use ${theme.name}`"
					:style="{ background: theme.colors.background, borderRadius: `${theme.radius}px` }"
					@click="prefs.themeId = theme.id"
				>
					<span class="theme__bar" :style="{ background: theme.colors.surface }" />
					<span
						class="theme__card"
						:style="{
							background: theme.colors.surface,
							borderColor: theme.colors.border,
							borderRadius: `${theme.radius * 0.6}px`,
						}"
					>
						<span :style="{ background: theme.colors.text }" class="theme__line" />
						<span
							:style="{ background: theme.colors.muted }"
							class="theme__line theme__line--short"
						/>
						<span class="theme__button" :style="{ background: theme.colors.accent }" />
					</span>
					<Check
						v-if="theme.id === prefs.themeId"
						class="theme__check"
						:style="{ color: theme.colors.onAccent, background: theme.colors.accent }"
					/>
				</button>
				<div class="k-row" style="gap: 4px">
					<span class="k-grow k-truncate theme__name">{{ theme.name }}</span>
					<KButton
						size="sm"
						variant="ghost"
						icon-only
						label="Copy as a new theme"
						@click="duplicate(theme)"
						><Copy
					/></KButton>
					<KButton
						size="sm"
						variant="ghost"
						icon-only
						label="Copy theme JSON"
						@click="exportTheme(theme)"
						><ClipboardCopy
					/></KButton>
					<KButton
						v-if="isCustom(theme)"
						size="sm"
						variant="ghost"
						icon-only
						label="Delete theme"
						@click="remove(theme)"
						><Trash2
					/></KButton>
				</div>
			</div>
		</div>
		<div class="k-row">
			<KButton @click="importOpen = true"><ClipboardPaste /> Import a theme</KButton>
			<KButton v-if="!editing" variant="primary" @click="duplicate(activeTheme)"
				><Pencil /> Customise {{ activeTheme.name }}</KButton
			>
		</div>
		<p v-if="!editing && !isBuiltIn(activeTheme)" class="k-muted k-small">
			This theme comes from a plugin. Copy it to change it.
		</p>

		<template v-if="editing">
			<div class="k-card">
				<h3 class="k-section-title">Editing {{ editing.name }}</h3>
				<KSetting title="Name"><KInput v-model="editing.name" style="width: 240px" /></KSetting>
				<KSetting
					title="Light or dark"
					description="Tells Windows and plugins which kind of theme this is."
				>
					<KSegmented
						v-model="editing.mode"
						label="Mode"
						:options="[
							{ value: 'dark', label: 'Dark' },
							{ value: 'light', label: 'Light' },
						]"
					/>
				</KSetting>
			</div>
			<div class="k-card">
				<h3 class="k-section-title">Colours</h3>
				<div class="colors">
					<label v-for="(label, key) in COLOR_LABELS" :key="key" class="colors__item">
						<span>{{ label }}</span>
						<ColorField v-model="editing.colors[key]" :label="label" />
					</label>
				</div>
			</div>
			<div class="k-card">
				<h3 class="k-section-title">Shape and text</h3>
				<KSetting title="Corner rounding" stacked
					><KSlider v-model="editing.radius" :min="0" :max="28" label="Corner rounding" unit=" px"
				/></KSetting>
				<KSetting title="Text size" stacked
					><KSlider v-model="editing.fontSize" :min="11" :max="20" label="Text size" unit=" px"
				/></KSetting>
				<KSetting title="Spacing">
					<KSegmented
						v-model="editing.density"
						label="Spacing"
						:options="[
							{ value: 'compact', label: 'Compact' },
							{ value: 'cozy', label: 'Cozy' },
							{ value: 'roomy', label: 'Roomy' },
						]"
					/>
				</KSetting>
				<KSetting title="Font" description="Pick one, or type any font installed on your computer.">
					<select
						class="font-select"
						:value="FONTS.some((f) => f.value === editing!.font) ? editing.font : ''"
						aria-label="Font"
						@change="
							(e) =>
								(e.target as HTMLSelectElement).value &&
								(editing!.font = (e.target as HTMLSelectElement).value)
						"
					>
						<option v-for="font in FONTS" :key="font.value" :value="font.value">
							{{ font.label }}
						</option>
						<option value="">Custom</option>
					</select>
					<KInput v-model="editing.font" style="width: 220px" />
				</KSetting>
			</div>
			<div class="k-card">
				<h3 class="k-section-title">Background</h3>
				<KSetting title="Background image" description="A picture behind the whole launcher.">
					<KButton @click="pickBackground"><ImagePlus /> Choose image…</KButton>
					<KButton
						v-if="editing.background.image"
						variant="ghost"
						@click="editing.background.image = null"
						><X /> Remove</KButton
					>
				</KSetting>
				<KSetting title="Or an image from the web" stacked>
					<div class="k-row">
						<KInput v-model="bgUrl" class="k-grow" :icon="Link" placeholder="https://…" />
						<KButton :disabled="!bgUrl.trim()" @click="useUrl">Use</KButton>
					</div>
				</KSetting>
				<template v-if="editing.background.image">
					<KSetting title="Blur" stacked
						><KSlider v-model="editing.background.blur" :min="0" :max="40" label="Blur" unit=" px"
					/></KSetting>
					<KSetting title="Darken" stacked
						><KSlider
							v-model="editing.background.dim"
							:min="0"
							:max="1"
							:step="0.05"
							label="Darken"
					/></KSetting>
					<KSetting title="See-through cards" stacked
						><KSlider
							v-model="editing.glass"
							:min="0"
							:max="0.9"
							:step="0.05"
							label="See-through cards"
					/></KSetting>
				</template>
			</div>
		</template>

		<KModal v-model:open="importOpen" title="Import a theme">
			<div class="k-stack">
				<KInput v-model="importText" multiline :rows="10" monospace :placeholder="PLACEHOLDER" />
				<div class="k-row" style="justify-content: flex-end">
					<KButton @click="importOpen = false">Cancel</KButton>
					<KButton variant="primary" :disabled="!importText.trim()" @click="importTheme"
						>Import</KButton
					>
				</div>
			</div>
		</KModal>
	</section>
</template>

<style scoped>
.themes {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
	gap: var(--k-gap);
}
.theme {
	display: flex;
	flex-direction: column;
	gap: 6px;
}
.theme__preview {
	position: relative;
	display: flex;
	gap: 8px;
	height: 110px;
	padding: 10px;
	border: 2px solid var(--k-border);
	cursor: pointer;
	overflow: hidden;
}
.theme--active .theme__preview {
	border-color: var(--k-accent);
}
.theme__bar {
	width: 16px;
	border-radius: 4px;
}
.theme__card {
	flex: 1;
	display: flex;
	flex-direction: column;
	gap: 6px;
	padding: 10px;
	border: 1px solid;
}
.theme__line {
	height: 7px;
	width: 80%;
	border-radius: 4px;
}
.theme__line--short {
	width: 50%;
}
.theme__button {
	margin-top: auto;
	width: 46px;
	height: 16px;
	border-radius: 999px;
}
.theme__check {
	position: absolute;
	top: 8px;
	right: 8px;
	width: 20px;
	height: 20px;
	padding: 3px;
	border-radius: 50%;
}
.theme__name {
	font-weight: 650;
}
.colors {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
	gap: 10px 20px;
}
.colors__item {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 8px;
}
.font-select {
	height: var(--k-control-h);
	padding: 0 8px;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
	color: var(--k-text);
	font: inherit;
}
</style>
