<script setup lang="ts" generic="T extends string">
import { ArrowDown, ArrowUp } from 'lucide-vue-next'

import { KButton, KToggle } from '@/ui'

/** A list the user can reorder and switch items on and off in. */
const model = defineModel<{ id: T; visible: boolean }[]>({ required: true })
defineProps<{ labels: Record<T, string>; label: string }>()

function move(index: number, by: -1 | 1): void {
	const next = [...model.value]
	const target = index + by
	if (target < 0 || target >= next.length) return
	;[next[index], next[target]] = [next[target]!, next[index]!]
	model.value = next
}
function setVisible(index: number, visible: boolean): void {
	model.value = model.value.map((item, i) => (i === index ? { ...item, visible } : item))
}
</script>

<template>
	<ol class="ordered" :aria-label="label">
		<li
			v-for="(item, index) in model"
			:key="item.id"
			class="ordered__item"
			:class="{ 'ordered__item--off': !item.visible }"
		>
			<KToggle
				:model-value="item.visible"
				:label="`Show ${labels[item.id]}`"
				@update:model-value="setVisible(index, $event)"
			/>
			<span class="k-grow">{{ labels[item.id] }}</span>
			<KButton
				size="sm"
				variant="ghost"
				icon-only
				:label="`Move ${labels[item.id]} up`"
				:disabled="index === 0"
				@click="move(index, -1)"
				><ArrowUp
			/></KButton>
			<KButton
				size="sm"
				variant="ghost"
				icon-only
				:label="`Move ${labels[item.id]} down`"
				:disabled="index === model.length - 1"
				@click="move(index, 1)"
				><ArrowDown
			/></KButton>
		</li>
	</ol>
</template>

<style scoped>
.ordered {
	list-style: none;
	margin: 0;
	padding: 0;
	display: flex;
	flex-direction: column;
	gap: 4px;
	min-width: 300px;
}
.ordered__item {
	display: flex;
	align-items: center;
	gap: 10px;
	padding: 4px 6px 4px 10px;
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
	font-weight: 600;
}
.ordered__item--off span {
	color: var(--k-faint);
}
</style>
