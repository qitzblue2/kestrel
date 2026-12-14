import { computed, ref } from 'vue'

import { accounts as accountApi } from '@/engine/api'
import type { Account } from '@/engine/types'

import { showError, toast } from './toasts'

export const accountList = ref<Account[]>([])
export const activeAccountId = ref<string | null>(null)
export const signingIn = ref(false)

export const activeAccount = computed(
	() => accountList.value.find((account) => account.profile.id === activeAccountId.value) ?? null,
)

/** A player's initial, shown in place of a skin face so no outside service sees the player ID. */
export function accountInitial(account: Account | null): string {
	return account?.profile.name.charAt(0).toUpperCase() || '?'
}

export async function refreshAccounts(): Promise<void> {
	try {
		const [list, current] = await Promise.all([accountApi.list(), accountApi.defaultId()])
		accountList.value = list
		activeAccountId.value = current ?? list[0]?.profile.id ?? null
	} catch (error) {
		console.error('Could not load accounts', error)
	}
}

export async function signIn(): Promise<void> {
	signingIn.value = true
	try {
		const account = await accountApi.signIn()
		if (account) {
			await accountApi.setDefault(account.profile.id)
			toast({ title: `Signed in as ${account.profile.name}`, tone: 'success' })
		}
	} catch (error) {
		showError(error, 'Sign-in failed')
	} finally {
		signingIn.value = false
		await refreshAccounts()
	}
}

export async function switchAccount(id: string): Promise<void> {
	await accountApi.setDefault(id).catch((error) => showError(error, 'Could not switch account'))
	await refreshAccounts()
}

export async function removeAccount(id: string): Promise<void> {
	await accountApi.remove(id).catch((error) => showError(error, 'Could not sign out'))
	await refreshAccounts()
}

export function connectAccounts(): void {
	void refreshAccounts()
}
