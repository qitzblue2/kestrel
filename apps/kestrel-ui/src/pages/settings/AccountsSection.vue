<script setup lang="ts">
import { Check, LogIn, LogOut } from 'lucide-vue-next'

import {
	accountInitial,
	accountList,
	activeAccountId,
	removeAccount,
	signIn,
	signingIn,
	switchAccount,
} from '@/stores/accounts'
import { KButton, KEmpty } from '@/ui'
</script>

<template>
	<section class="k-stack">
		<KEmpty
			v-if="accountList.length === 0"
			:icon="LogIn"
			title="Not signed in"
			text="Sign in with the Microsoft account that owns Minecraft to play online."
		>
			<KButton variant="primary" :loading="signingIn" @click="signIn"><LogIn /> Sign in</KButton>
		</KEmpty>
		<template v-else>
			<div v-for="account in accountList" :key="account.profile.id" class="k-card account">
				<span class="account__avatar" aria-hidden="true">{{ accountInitial(account) }}</span>
				<div class="k-grow">
					<div style="font-weight: 700">{{ account.profile.name }}</div>
					<div class="k-faint k-small k-selectable">{{ account.profile.id }}</div>
				</div>
				<KButton v-if="account.profile.id === activeAccountId" disabled><Check /> In use</KButton>
				<KButton v-else @click="switchAccount(account.profile.id)">Use</KButton>
				<KButton variant="ghost" @click="removeAccount(account.profile.id)"
					><LogOut /> Sign out</KButton
				>
			</div>
			<div>
				<KButton :loading="signingIn" @click="signIn"><LogIn /> Add another account</KButton>
			</div>
		</template>
	</section>
</template>

<style scoped>
.account {
	display: flex;
	align-items: center;
	gap: 14px;
}
.account__avatar {
	display: grid;
	place-items: center;
	width: 44px;
	height: 44px;
	border-radius: 50%;
	background: var(--k-accent);
	color: var(--k-on-accent);
	font-size: 1.2em;
	font-weight: 800;
}
</style>
