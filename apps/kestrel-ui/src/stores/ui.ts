import { ref } from 'vue'

/** Whether the "new instance" dialog is open; any page can open it. */
export const createInstanceOpen = ref(false)

export function openCreateInstance(): void {
	createInstanceOpen.value = true
}

export interface InstallRequest {
	projectId: string
	title: string
	iconUrl: string | null
	projectType: string
	/** A specific version, or null for the newest one that fits. */
	versionId: string | null
	/** Versions this project supports, used to show which instances fit. */
	gameVersions: string[]
	loaders: string[]
}

/** The project the "install to…" dialog is open for. */
export const installRequest = ref<InstallRequest | null>(null)

export function openInstall(request: InstallRequest): void {
	installRequest.value = request
}
