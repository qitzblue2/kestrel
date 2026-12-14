import { describe, expect, it } from 'vitest'

import type { ProjectVersion } from '@/engine/types'

import { pickHostBuild } from './hosting'

function v(
	id: string,
	date: string,
	loaders: string[],
	games: string[],
	type: ProjectVersion['version_type'] = 'release',
): ProjectVersion {
	return {
		id,
		project_id: 'qANg5Jrr',
		name: id,
		version_number: id,
		changelog: null,
		date_published: date,
		downloads: 0,
		version_type: type,
		files: [],
		game_versions: games,
		loaders,
	}
}

const VERSIONS = [
	v('old-fabric', '2026-01-01', ['fabric'], ['1.21.11']),
	v('fabric', '2026-10-01', ['fabric', 'quilt'], ['1.21.9', '1.21.10', '1.21.11']),
	v('modern', '2026-10-01', ['fabric', 'quilt'], ['26.1', '26.2', '26.3']),
	v('modern-alpha', '2026-11-01', ['fabric'], ['26.4'], 'alpha'),
	v('neo', '2026-10-01', ['neoforge'], ['26.3']),
]

describe('choosing the hosting mod build', () => {
	it('takes the newest build listed for the exact version', () => {
		expect(pickHostBuild(VERSIONS, 'fabric', '1.21.11')).toEqual({
			version: VERSIONS[1],
			untested: false,
		})
		expect(pickHostBuild(VERSIONS, 'quilt', '26.3')?.version.id).toBe('modern')
	})

	it('uses the year-version build for a newer year version, marked untested', () => {
		expect(pickHostBuild(VERSIONS, 'fabric', '26.4')).toEqual({
			version: VERSIONS[2],
			untested: true,
		})
	})

	it('finds nothing for other loaders or old versions without a build', () => {
		expect(pickHostBuild(VERSIONS, 'forge', '26.4')).toBeNull()
		expect(pickHostBuild(VERSIONS, 'fabric', '1.16.5')).toBeNull()
	})
})
