import { instances, jobs, modrinth } from '@/engine/api'
import type { Instance } from '@/engine/types'
import { showError, toast } from '@/stores/toasts'
import type { InstallRequest } from '@/stores/ui'

/** Loaders that do not need a mod loader on the instance. */
const LOADER_FREE = new Set(['resourcepack', 'shader', 'datapack'])

/** Whether a project can go into an instance, judged by game version and loader. */
export function fits(
	request: Pick<InstallRequest, 'projectType' | 'gameVersions' | 'loaders'>,
	instance: Instance,
): boolean {
	if (request.gameVersions.length && !request.gameVersions.includes(instance.game_version))
		return false
	if (LOADER_FREE.has(request.projectType)) return true
	if (request.projectType === 'mod')
		return request.loaders.length === 0 || request.loaders.includes(instance.loader)
	return true
}

/** Installs a modpack as a new instance, using the newest version unless one is given. */
export async function installModpack(request: InstallRequest): Promise<boolean> {
	try {
		let versionId = request.versionId
		if (!versionId) {
			const list = await modrinth.versions(request.projectId)
			versionId = list?.[0]?.id ?? null
		}
		if (!versionId) throw new Error('This modpack has no versions to install.')
		await jobs.installModpack(request.projectId, versionId, request.title, request.iconUrl)
		toast({ title: 'Installing', text: request.title })
		return true
	} catch (error) {
		showError(error, 'Could not install the modpack')
		return false
	}
}

export async function installInto(request: InstallRequest, instance: Instance): Promise<boolean> {
	try {
		await instances.installProject(
			instance.id,
			request.projectId,
			request.versionId,
			request.projectType,
		)
		toast({ title: `Adding ${request.title}`, text: `to ${instance.name}` })
		return true
	} catch (error) {
		showError(error, `Could not add ${request.title}`)
		return false
	}
}
