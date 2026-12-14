<script setup lang="ts">
import { Plus, X } from 'lucide-vue-next'

import { KButton, KInput } from '@/ui'

/** Edits a list of name and value pairs, such as environment variables. */
const model = defineModel<[string, string][]>({ required: true })
defineProps<{ keyLabel?: string; valueLabel?: string }>()

function set(index: number, part: 0 | 1, value: string | number): void {
	const next = model.value.map((pair) => [...pair] as [string, string])
	next[index]![part] = String(value)
	model.value = next
}
</script>

<template>
	<div class="k-stack" style="gap: 6px">
		<div v-for="(pair, index) in model" :key="index" class="k-row" style="gap: 6px">
			<KInput
				:model-value="pair[0]"
				:placeholder="keyLabel ?? 'Name'"
				monospace
				class="k-grow"
				@update:model-value="set(index, 0, $event)"
			/>
			<KInput
				:model-value="pair[1]"
				:placeholder="valueLabel ?? 'Value'"
				monospace
				class="k-grow"
				@update:model-value="set(index, 1, $event)"
			/>
			<KButton
				icon-only
				variant="ghost"
				label="Remove"
				@click="model = model.filter((_, i) => i !== index)"
				><X
			/></KButton>
		</div>
		<div>
			<KButton size="sm" @click="model = [...model, ['', '']]"><Plus /> Add</KButton>
		</div>
	</div>
</template>
