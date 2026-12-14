<script setup lang="ts">
import { Download, LoaderCircle, X } from 'lucide-vue-next'

import { quiet } from '@/stores/quiet'
import { hidden, installError, installing, installUpdate, update } from '@/stores/update'
import { KButton } from '@/ui'
</script>

<template>
	<Transition name="update">
		<div v-if="update && !hidden && !quiet" class="update" role="status">
			<Download class="update__icon" aria-hidden="true" />
			<div class="k-grow">
				<strong>Kestrel Launcher {{ update.version }} is ready</strong>
				<p class="k-muted update__text">
					{{
						installError ||
						update.notes ||
						`You have ${update.current}. It updates in a minute and opens again.`
					}}
				</p>
			</div>
			<KButton variant="primary" size="sm" :disabled="installing" @click="installUpdate">
				<LoaderCircle v-if="installing" class="update__spin" />
				{{ installing ? 'Updating…' : installError ? 'Try again' : 'Update now' }}
			</KButton>
			<KButton
				icon-only
				size="sm"
				variant="ghost"
				label="Later"
				:disabled="installing"
				@click="hidden = true"
				><X
			/></KButton>
		</div>
	</Transition>
</template>

<style scoped>
.update {
	position: fixed;
	right: 1.25rem;
	bottom: 1.25rem;
	z-index: 40;
	display: flex;
	align-items: center;
	gap: 0.75rem;
	max-width: 28rem;
	padding: 0.75rem 0.9rem;
	border: 1px solid var(--k-border);
	border-radius: var(--k-radius);
	background: var(--k-surface);
	box-shadow: var(--k-shadow);
}
.update__icon {
	flex: none;
	width: 1.4rem;
	height: 1.4rem;
	color: var(--k-accent);
}
.update__text {
	margin: 0.15rem 0 0;
	font-size: 0.85rem;
	display: -webkit-box;
	-webkit-line-clamp: 3;
	-webkit-box-orient: vertical;
	overflow: hidden;
}
.update__spin {
	animation: update-spin 1s linear infinite;
}
@keyframes update-spin {
	to {
		transform: rotate(360deg);
	}
}
.update-enter-active,
.update-leave-active {
	transition:
		opacity 0.25s ease,
		transform 0.25s ease;
}
.update-enter-from,
.update-leave-to {
	opacity: 0;
	transform: translateY(12px);
}
</style>
