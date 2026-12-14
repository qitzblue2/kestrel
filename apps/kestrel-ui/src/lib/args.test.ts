import { describe, expect, it } from 'vitest'

import { joinArgs, splitArgs } from './args'

describe('launch arguments', () => {
	it('splits on spaces and keeps quoted parts together', () => {
		expect(splitArgs('-Xss4M  "-Dname=a b" \'-Dx=y z\'')).toEqual([
			'-Xss4M',
			'-Dname=a b',
			'-Dx=y z',
		])
		expect(splitArgs('   ')).toEqual([])
		expect(splitArgs('""')).toEqual([''])
	})

	it('round-trips', () => {
		const args = ['-XX:+UseG1GC', '-Dpath=C:\\Program Files\\x']
		expect(splitArgs(joinArgs(args))).toEqual(args)
	})
})
