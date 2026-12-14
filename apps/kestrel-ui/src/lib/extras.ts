import type { KestrelContent } from '@/content/schema'
import { instances, launcher } from '@/engine/api'
import { content } from '@/stores/content'
import type { InstallJob, Instance, Loader } from '@/engine/types'
import { findInstance, refreshInstances } from '@/stores/library'
import { showError, toast } from '@/stores/toasts'

/** Minecraft versions the bundled Kestrel Menu mod is built for. */
export const MENU_GAME_VERSIONS = ['26.4', '1.21.11']

interface ModrinthMod {
	id: string
	name: string
}

const FABRIC_API: ModrinthMod = { id: 'P7dR8mSH', name: 'Fabric API' }

/** Built-in sets have fixed ids; sets published from the admin app have their own. */
export type ModSetId = string

export interface ModSet {
	id: ModSetId
	name: string
	/** One short line a child can read. */
	text: string
	mods: ModrinthMod[]
	/** Libraries some of the mods need. Added first and not counted in messages. */
	helpers: ModrinthMod[]
	/** Set for sponsored sets from the admin app: who sponsors it. */
	sponsor?: string
}

/**
 * Groups of well-known Fabric mods that can be added in one click. Boost FPS comes first: these
 * mods only make the game run faster and change nothing about how it plays.
 */
export const MOD_SETS: ModSet[] = [
	{
		id: 'boost',
		name: 'Boost FPS',
		text: 'More frames and faster loading. Changes nothing about how the game plays.',
		mods: [
			{ id: 'AANobbMI', name: 'Sodium' },
			{ id: 'gvQqBUqZ', name: 'Lithium' },
			{ id: 'uXXizFIs', name: 'FerriteCore' },
			{ id: 'NNAgCjsB', name: 'Entity Culling' },
			{ id: '5ZwdcRci', name: 'ImmediatelyFast' },
			{ id: '51shyZVL', name: 'More Culling' },
			{ id: 'g96Z4WVZ', name: 'BadOptimizations' },
			{ id: 'Ps1zyz6x', name: 'ScalableLux' },
			{ id: 'Wnxd13zP', name: 'Clumps' },
		],
		helpers: [{ id: '9s6osm5g', name: 'Cloth Config' }],
	},
	{
		id: 'shaders',
		name: 'Shaders',
		text: 'Lets you use shader packs for sunbeams, shadows and waving water.',
		mods: [
			{ id: 'AANobbMI', name: 'Sodium' },
			{ id: 'YL57xq9U', name: 'Iris' },
		],
		helpers: [],
	},
	{
		id: 'maps',
		name: 'Maps',
		text: 'A minimap in the corner and a big map of everywhere you have been.',
		mods: [
			{ id: '1bokaNcj', name: "Xaero's Minimap" },
			{ id: 'NcUtCpym', name: "Xaero's World Map" },
		],
		helpers: [],
	},
	{
		id: 'handy',
		name: 'Handy extras',
		text: 'See what you are looking at, how full your food is, and sort items faster.',
		mods: [
			{ id: 'nvQzSEkH', name: 'Jade' },
			{ id: 'EsAfCjCV', name: 'AppleSkin' },
			{ id: 'aC3cM3Vq', name: 'Mouse Tweaks' },
			{ id: 'mOgUt4GM', name: 'Mod Menu' },
		],
		helpers: [{ id: 'eXts2L7r', name: 'Text Placeholder API' }],
	},
	{
		id: 'looks',
		name: 'Nicer looks',
		text: 'Torches light up around you, and glass and blocks join up smoothly.',
		mods: [
			{ id: 'yBW8D80W', name: 'LambDynamicLights' },
			{ id: '1IjD5062', name: 'Continuity' },
		],
		helpers: [],
	},
	{
		id: 'voice',
		name: 'Voice chat',
		text: 'Talk to friends nearby in the game. The server needs it too.',
		mods: [{ id: '9eGKb6K1', name: 'Simple Voice Chat' }],
		helpers: [],
	},
	{
		id: 'animations',
		name: 'Animations',
		text: 'Players move more naturally, capes wave, leaves fall and rain splashes.',
		mods: [
			{ id: 'MPCX6s5C', name: 'Not Enough Animations' },
			{ id: 'zV5r3pPn', name: '3D Skin Layers' },
			{ id: 'kYuIpRLv', name: 'Wavey Capes' },
			{ id: 'WhbRG4iK', name: 'Falling Leaves' },
			{ id: 'nrikgvxm', name: 'Particle Rain' },
			{ id: 'rI0hvYcd', name: 'Visuality' },
		],
		helpers: [{ id: '9s6osm5g', name: 'Cloth Config' }],
	},
	{
		id: 'sounds',
		name: 'Better sounds',
		text: 'Echoes in caves, muffled sounds through walls, and birds, wind and water around you.',
		mods: [
			{ id: 'qyVF9oeo', name: 'Sound Physics Remastered' },
			{ id: 'fM515JnW', name: 'AmbientSounds' },
		],
		helpers: [{ id: 'OsZiaDHq', name: 'CreativeCore' }],
	},
	{
		id: 'building',
		name: 'Building',
		text: 'See ghost blocks of a build to copy, and change huge areas at once.',
		mods: [
			{ id: 'bEpr0Arc', name: 'Litematica' },
			{ id: '1u6JkXh5', name: 'WorldEdit' },
		],
		helpers: [{ id: 'GcWjdA9I', name: 'MaLiLib' }],
	},
	{
		id: 'inventory',
		name: 'Inventory',
		text: 'Sort chests with one key, see inside shulker boxes, and move items faster.',
		mods: [
			{ id: 'O7RBXm3n', name: 'Inventory Profiles Next' },
			{ id: '2M01OLQq', name: 'Shulker Box Tooltip' },
			{ id: 'aC3cM3Vq', name: 'Mouse Tweaks' },
		],
		helpers: [
			{ id: 'Ha28R6CL', name: 'Fabric Language Kotlin' },
			{ id: 'onSQdWhM', name: 'libIPN' },
		],
	},
	{
		id: 'far',
		name: 'See further',
		text: 'Mountains and land far beyond your render distance, without losing frames.',
		mods: [{ id: 'uCdwusMi', name: 'Distant Horizons' }],
		helpers: [],
	},
	{
		id: 'replays',
		name: 'Replays',
		text: 'Record what you play and make videos from any angle afterwards.',
		mods: [{ id: 'Nv2fQJo5', name: 'ReplayMod' }],
		helpers: [],
	},
	{
		id: 'controller',
		name: 'Controller',
		text: 'Play with an Xbox, PlayStation or Switch controller.',
		mods: [{ id: 'DOUdJVEm', name: 'Controlify' }],
		helpers: [{ id: '1eAoo2KR', name: 'YACL' }],
	},
]

/**
 * Every set to show: sponsored sets from the admin app first, then Boost FPS and the other
 * built-in sets (minus any the admin turned off), then the admin's other sets.
 */
export function allModSets(content: KestrelContent): ModSet[] {
	const remote: ModSet[] = content.modSets
		.filter((set) => set.active)
		.map((set) => ({
			id: `remote-${set.id}`,
			name: set.name,
			text: set.text,
			mods: set.mods,
			helpers: set.helpers,
			sponsor: set.sponsor || undefined,
		}))
	const builtIn = MOD_SETS.filter(
		(set) => set.id === 'boost' || !content.hiddenSets.includes(set.id),
	)
	return [
		...remote.filter((set) => set.sponsor),
		...builtIn,
		...remote.filter((set) => !set.sponsor),
	]
}

export function findModSet(id: ModSetId): ModSet | undefined {
	return allModSets(content.value).find((set) => set.id === id)
}

export function modSet(id: ModSetId): ModSet {
	const set = MOD_SETS.find((candidate) => candidate.id === id) ?? findModSet(id)
	if (!set) throw new Error(`Unknown mod set ${id}`)
	return set
}

/** The FPS mods, kept as their own list for older callers. */
export const BOOST_MODS: ModrinthMod[] = modSet('boost').mods

const APPLIED_KEY = 'kestrel.appliedSets'

function readApplied(): Record<string, ModSetId[]> {
	try {
		const value = JSON.parse(localStorage.getItem(APPLIED_KEY) ?? '{}')
		return value && typeof value === 'object' ? value : {}
	} catch {
		return {}
	}
}

function markApplied(instanceId: string, id: ModSetId): void {
	const applied = readApplied()
	const list = applied[instanceId] ?? []
	if (!list.includes(id)) applied[instanceId] = [...list, id]
	localStorage.setItem(APPLIED_KEY, JSON.stringify(applied))
}

/**
 * True when every mod of the set is in the instance, or when the set was added before and
 * its mods are still there. The second case covers mods that have no build for the instance's
 * Minecraft version yet, so the set does not keep asking to be added.
 */
export function setInstalled(set: ModSet, installed: Set<string>, instanceId?: string): boolean {
	const present = set.mods.filter((mod) => installed.has(mod.id)).length
	if (present === set.mods.length) return true
	if (!instanceId || present === 0) return false
	return (readApplied()[instanceId] ?? []).includes(set.id)
}

export function menuSupported(loader: Loader, gameVersion: string): boolean {
	return loader === 'fabric' && MENU_GAME_VERSIONS.includes(gameVersion)
}

export function boostSupported(loader: Loader): boolean {
	return loader === 'fabric' || loader === 'quilt'
}

/** Adds Modrinth mods one at a time; a mod with no build for this version is skipped, not fatal. */
async function addMods(
	instanceId: string,
	mods: ModrinthMod[],
): Promise<{ added: string[]; already: string[]; skipped: string[] }> {
	const installed = new Set(await instances.installedProjectIds(instanceId).catch(() => []))
	const added: string[] = []
	const already: string[] = []
	const skipped: string[] = []
	for (const mod of mods) {
		if (installed.has(mod.id)) {
			already.push(mod.name)
			continue
		}
		try {
			await instances.installProject(instanceId, mod.id, null, 'mod')
			installed.add(mod.id)
			added.push(mod.name)
		} catch (error) {
			console.warn(`Could not add ${mod.name}`, error)
			skipped.push(mod.name)
		}
	}
	return { added, already, skipped }
}

export async function addKestrelMenu(instance: Instance, quiet = false): Promise<boolean> {
	try {
		const jar = menuSupported(instance.loader, instance.game_version)
			? await launcher.menuJar(instance.game_version)
			: null
		if (!jar) {
			toast({
				title: 'Kestrel Menu is not available here',
				text: `It works with Fabric on Minecraft ${MENU_GAME_VERSIONS.join(' and ')}.`,
				tone: 'warning',
			})
			return false
		}
		await instances.addFile(instance.id, jar)
		const { skipped } = await addMods(instance.id, [FABRIC_API])
		if (skipped.length) throw new Error('Fabric API could not be added, and the menu needs it.')
		if (!quiet) {
			toast({
				title: 'Kestrel Menu added',
				text: 'Press Right Shift in a world to open it.',
				tone: 'success',
			})
		}
		return true
	} catch (error) {
		showError(error, 'Could not add Kestrel Menu')
		return false
	}
}

export async function addModSet(instance: Instance, id: ModSetId): Promise<boolean> {
	const set = modSet(id)
	if (!boostSupported(instance.loader)) {
		toast({
			title: `${set.name} needs Fabric or Quilt`,
			text: 'Make a Fabric instance to use these mods.',
			tone: 'warning',
		})
		return false
	}
	toast({ title: `Adding ${set.name}`, text: set.mods.map((mod) => mod.name).join(', ') })
	const helperNames = new Set([FABRIC_API, ...set.helpers].map((mod) => mod.name))
	const { added, already, skipped } = await addMods(instance.id, [
		FABRIC_API,
		...set.helpers,
		...set.mods,
	])
	const mods = added.filter((name) => !helperNames.has(name))
	const had = already.filter((name) => !helperNames.has(name))
	const missing = skipped.filter((name) => !helperNames.has(name))
	if (mods.length || had.length) markApplied(instance.id, id)
	toast({
		title: mods.length
			? `${set.name}: added ${mods.length} new ${mods.length === 1 ? 'mod' : 'mods'}`
			: had.length
				? `${set.name} was already added`
				: `${set.name}: nothing was added`,
		text: missing.length
			? `${missing.join(', ')} ${missing.length === 1 ? 'has' : 'have'} no version for Minecraft ${instance.game_version} yet.`
			: mods.join(', '),
		tone: mods.length || had.length ? 'success' : 'warning',
	})
	return mods.length > 0
}

export async function boostFps(instance: Instance): Promise<void> {
	await addModSet(instance, 'boost')
}

// Extras picked when creating an instance run once the instance has finished installing.
// They are kept in local storage so they still happen if the launcher restarts in between.

export interface Extras {
	menu: boolean
	boost: boolean
	/** Other mod sets, by id. */
	sets?: ModSetId[]
}

const PENDING_KEY = 'kestrel.pendingExtras'

function readPending(): Record<string, Extras> {
	try {
		const value = JSON.parse(localStorage.getItem(PENDING_KEY) ?? '{}')
		return value && typeof value === 'object' ? value : {}
	} catch {
		return {}
	}
}

function writePending(value: Record<string, Extras>): void {
	localStorage.setItem(PENDING_KEY, JSON.stringify(value))
}

export function queueExtras(jobId: string, extras: Extras): void {
	if (!extras.menu && !extras.boost && !extras.sets?.length) return
	writePending({ ...readPending(), [jobId]: extras })
}

/** Called when a job finishes; adds anything that was picked for the instance it created. */
export async function runQueuedExtras(job: InstallJob): Promise<void> {
	const pending = readPending()
	const extras = pending[job.job_id]
	if (!extras) return
	delete pending[job.job_id]
	writePending(pending)
	const instanceId = job.instance_id ?? job.target.instance_id
	if (job.status !== 'succeeded' || !instanceId) return
	await refreshInstances()
	const instance = findInstance(instanceId)
	if (!instance) return
	if (extras.menu) await addKestrelMenu(instance)
	if (extras.boost) await boostFps(instance)
	for (const id of extras.sets ?? []) {
		if (id !== 'boost' && findModSet(id)) await addModSet(instance, id)
	}
}
