<script setup lang="ts">
import { ClipboardCopy, ClipboardPaste, RotateCcw } from 'lucide-vue-next'
import { ref } from 'vue'

import { defaultPrefs } from '@/prefs/model'
import { prefs, replacePrefs } from '@/prefs/store'
import { toast } from '@/stores/toasts'
import { KButton, KInput, KModal, KSetting, KToggle } from '@/ui'

const VARIABLES = [
	['--k-background', 'Page background'],
	['--k-surface / --k-raised / --k-overlay', 'Card layers'],
	['--k-text / --k-muted / --k-faint', 'Text colours'],
	['--k-accent / --k-on-accent', 'Accent and text on it'],
	['--k-radius / --k-radius-sm', 'Corner rounding'],
	['--k-font / --k-font-size', 'Font'],
	['--k-space', 'Spacing multiplier'],
	['--k-glass', 'Card see-through amount, 0 to 0.9'],
]
const SELECTORS = [
	['.sidebar, .titlebar', 'The sidebar and title bar'],
	['.k-card', 'Every card'],
	['.k-btn--primary', 'Main buttons'],
	['[data-mode="light"]', 'Only when a light theme is on'],
]

const draft = ref(prefs.customCss)
function apply(): void {
	prefs.customCss = draft.value
	toast({ title: 'CSS applied', tone: 'success' })
}

async function exportAll(): Promise<void> {
	await navigator.clipboard.writeText(JSON.stringify(prefs, null, '\t'))
	toast({
		title: 'Settings copied',
		text: 'Themes, layout, CSS and plugin choices.',
		tone: 'success',
	})
}
const importOpen = ref(false)
const importText = ref('')
function importAll(): void {
	try {
		replacePrefs(JSON.parse(importText.value))
		draft.value = prefs.customCss
		importOpen.value = false
		toast({ title: 'Settings imported', tone: 'success' })
	} catch {
		toast({ title: 'That is not a Kestrel settings export', tone: 'danger' })
	}
}
function resetAll(): void {
	replacePrefs(defaultPrefs())
	draft.value = ''
	toast({ title: 'Look and layout reset' })
}
</script>

<template>
	<section class="k-stack">
		<div class="k-card">
			<KSetting
				title="Use my CSS"
				description="Your CSS loads last, so it can change anything in the launcher."
			>
				<KToggle v-model="prefs.customCssEnabled" label="Use my CSS" />
			</KSetting>
			<KInput
				v-model="draft"
				multiline
				monospace
				:rows="16"
				placeholder=".k-card { border-width: 2px; }"
			/>
			<div class="k-row" style="justify-content: flex-end; margin-top: 10px">
				<KButton
					variant="ghost"
					:disabled="draft === prefs.customCss"
					@click="draft = prefs.customCss"
					>Undo</KButton
				>
				<KButton variant="primary" :disabled="draft === prefs.customCss" @click="apply"
					>Apply</KButton
				>
			</div>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Handy variables</h3>
			<dl class="ref">
				<template v-for="[name, text] in VARIABLES" :key="name"
					><dt>
						<code>{{ name }}</code>
					</dt>
					<dd class="k-muted">{{ text }}</dd></template
				>
			</dl>
			<h3 class="k-section-title" style="margin-top: 12px">Handy selectors</h3>
			<dl class="ref">
				<template v-for="[name, text] in SELECTORS" :key="name"
					><dt>
						<code>{{ name }}</code>
					</dt>
					<dd class="k-muted">{{ text }}</dd></template
				>
			</dl>
		</div>
		<div class="k-card">
			<h3 class="k-section-title">Back up and share</h3>
			<KSetting
				title="Everything about the look"
				description="Copy your themes, layout, CSS and plugin choices, or paste a copy back."
			>
				<KButton @click="exportAll"><ClipboardCopy /> Copy</KButton>
				<KButton @click="importOpen = true"><ClipboardPaste /> Paste…</KButton>
			</KSetting>
			<KSetting
				title="Start over"
				description="Back to the Kestrel theme and the default layout. Your CSS is cleared too."
			>
				<KButton variant="danger" @click="resetAll"><RotateCcw /> Reset</KButton>
			</KSetting>
		</div>
		<KModal v-model:open="importOpen" title="Paste settings">
			<div class="k-stack">
				<KInput v-model="importText" multiline :rows="10" monospace />
				<div class="k-row" style="justify-content: flex-end">
					<KButton @click="importOpen = false">Cancel</KButton>
					<KButton variant="primary" :disabled="!importText.trim()" @click="importAll"
						>Import</KButton
					>
				</div>
			</div>
		</KModal>
	</section>
</template>

<style scoped>
.ref {
	display: grid;
	grid-template-columns: max-content 1fr;
	gap: 6px 16px;
	margin: 8px 0 0;
}
.ref dd {
	margin: 0;
}
code {
	padding: 1px 5px;
	border-radius: var(--k-radius-xs);
	background: var(--k-raised);
	font-size: 0.9em;
}
</style>
