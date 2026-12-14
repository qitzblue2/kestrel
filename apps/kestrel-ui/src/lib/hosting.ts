// Hosting a world for friends anywhere, without port forwarding: e4mc (MIT, by the e4mc
// team) relays "Open to LAN" through its own servers and gives the world a public address.
// Kestrel only installs it and explains it; it runs no servers of its own.

import { instances, modrinth } from '@/engine/api'
import type { Instance, Loader, ProjectVersion } from '@/engine/types'

export const E4MC_ID = 'qANg5Jrr'
const FABRIC_API_ID = 'P7dR8mSH'

export function hostingSupported(loader: Loader): boolean {
	return loader === 'fabric' || loader === 'quilt' || loader === 'neoforge' || loader === 'forge'
}

/** The year-based versions (26.1 and later) share one e4mc build that declares "26.1 or newer". */
function yearVersion(gameVersion: string): boolean {
	return /^2\d\.\d+/.test(gameVersion)
}

export interface HostBuild {
	version: ProjectVersion
	/** True when the build isn't listed for this exact Minecraft version, only for newer ones in its family. */
	untested: boolean
}

/** The newest e4mc build for this instance, or null if there is none. */
export function pickHostBuild(
	versions: ProjectVersion[],
	loader: Loader,
	gameVersion: string,
): HostBuild | null {
	const forLoader = versions
		.filter((v) => v.loaders.includes(loader) && v.version_type !== 'alpha')
		.sort((a, b) => b.date_published.localeCompare(a.date_published))
	const exact = forLoader.find((v) => v.game_versions.includes(gameVersion))
	if (exact) return { version: exact, untested: false }
	if (!yearVersion(gameVersion)) return null
	const family = forLoader.find((v) => v.game_versions.some(yearVersion))
	return family ? { version: family, untested: true } : null
}

export type HostSetup =
	{ state: 'ready'; untested: boolean } | { state: 'unsupported'; reason: string }

/** Adds e4mc (and Fabric API on Fabric) to the instance if it is not there yet. */
export async function setUpHosting(instance: Instance): Promise<HostSetup> {
	if (!hostingSupported(instance.loader)) {
		return {
			state: 'unsupported',
			reason: 'Hosting needs a Fabric, Quilt, NeoForge or Forge instance.',
		}
	}
	const installed = new Set(await instances.installedProjectIds(instance.id).catch(() => []))
	if (installed.has(E4MC_ID)) return { state: 'ready', untested: false }
	const build = pickHostBuild(
		(await modrinth.versions(E4MC_ID)) ?? [],
		instance.loader,
		instance.game_version,
	)
	if (!build) {
		return {
			state: 'unsupported',
			reason: `There is no hosting mod for Minecraft ${instance.game_version} yet.`,
		}
	}
	if (
		(instance.loader === 'fabric' || instance.loader === 'quilt') &&
		!installed.has(FABRIC_API_ID)
	) {
		await instances.installProject(instance.id, FABRIC_API_ID, null, 'mod')
	}
	await instances.installProject(instance.id, E4MC_ID, build.version.id, 'mod')
	return { state: 'ready', untested: build.untested }
}
