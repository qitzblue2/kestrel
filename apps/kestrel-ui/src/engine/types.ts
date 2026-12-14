/**
 * Shapes of the JSON the engine returns from its commands. Event payloads use the generated
 * types in `./generated` instead.
 */

export type Loader = 'vanilla' | 'forge' | 'fabric' | 'quilt' | 'neoforge'
export type InstallStage =
	'installed' | 'minecraft_installing' | 'pack_installing' | 'not_installed' | (string & {})

export interface MemorySettings {
	maximum: number
}

export interface WindowSize {
	0: number
	1: number
	length: 2
}

export interface Hooks {
	pre_launch?: string | null
	wrapper?: string | null
	post_exit?: string | null
}

export interface Instance {
	id: string
	path: string
	install_stage: InstallStage
	name: string
	icon_path: string | null
	game_version: string
	loader: Loader
	loader_version: string | null
	group_ids: string[]
	link: { type: string; project_id?: string; version_id?: string } | null
	quarantined: boolean
	launch_blocked: boolean
	content_locked: boolean
	created: string
	modified: string
	last_played: string | null
	submitted_time_played: number
	recent_time_played: number
	java_path: string | null
	extra_launch_args: string[] | null
	custom_env_vars: [string, string][] | null
	memory: MemorySettings | null
	force_fullscreen: boolean | null
	game_resolution: [number, number] | null
	hooks: Hooks
}

/** Fields `instance_edit` accepts; `null` clears an override, a missing key leaves it alone. */
export interface InstanceEdit {
	name?: string
	game_version?: string
	loader?: Loader
	loader_version?: string | null
	java_path?: string | null
	extra_launch_args?: string[] | null
	custom_env_vars?: [string, string][] | null
	memory?: MemorySettings | null
	force_fullscreen?: boolean | null
	game_resolution?: [number, number] | null
	hooks?: Hooks
}

export type ProjectType = 'mod' | 'datapack' | 'resourcepack' | 'shaderpack'

export interface ContentItem {
	file_name: string
	file_path: string
	id: string
	size: number
	enabled: boolean
	locked: boolean
	project_type: ProjectType
	project: {
		id: string
		slug: string | null
		title: string
		icon_url: string | null
	} | null
	version: { id: string; version_number: string; file_name: string } | null
	owner: { id: string; name: string } | null
	has_update: boolean
	update_version_id: string | null
}

export type JobStatus = 'queued' | 'running' | 'succeeded' | 'failed' | 'interrupted' | 'canceled'

export interface InstallJob {
	job_id: string
	instance_id: string | null
	kind: string
	status: JobStatus
	paused: boolean
	can_cancel: boolean
	phase: string
	progress: { current: number; total: number } | null
	display: { title: string; icon: string | null } | null
	error: { code: string; message: string } | null
	target: { type?: string; instance_id?: string | null }
	created: string
	finished: string | null
}

export interface Account {
	profile: { id: string; name: string }
	expires: string
}

export interface ProcessInfo {
	uuid: string
	instance_id: string
	instance_name: string
	start_time: string
}

export interface GameVersion {
	id: string
	type: 'release' | 'snapshot' | 'old_alpha' | 'old_beta'
	releaseTime: string
}

export interface GameVersionCatalog {
	latest: { release: string; snapshot: string }
	versions: GameVersion[]
}

export interface LoaderManifest {
	gameVersions: { id: string; stable: boolean; loaders: { id: string; stable: boolean }[] }[]
}

export interface JavaInstall {
	parsed_version: number
	version: string
	architecture: string
	path: string
}

export interface SearchHit {
	project_id: string
	project_type: string
	slug: string | null
	author: string
	title: string
	description: string
	display_categories: string[]
	versions: string[]
	downloads: number
	follows: number
	icon_url: string
	date_modified: string
	latest_version: string
	gallery: string[]
	featured_gallery: string | null
	color: number | null
}

export interface SearchResults {
	search: string
	result: { hits: SearchHit[]; offset: number; limit: number; total_hits: number }
}

export interface Project {
	id: string
	slug: string | null
	project_type: string
	team: string
	title: string
	description: string
	body: string
	updated: string
	published: string
	license: { id: string; name: string; url: string | null }
	downloads: number
	followers: number
	categories: string[]
	game_versions: string[]
	loaders: string[]
	versions: string[]
	icon_url: string | null
	issues_url: string | null
	source_url: string | null
	wiki_url: string | null
	discord_url: string | null
	gallery: { url: string; featured: boolean; title: string | null; description: string | null }[]
	color: number | null
}

export interface ProjectVersion {
	id: string
	project_id: string
	name: string
	version_number: string
	changelog: string | null
	date_published: string
	downloads: number
	version_type: 'release' | 'beta' | 'alpha'
	files: { url: string; filename: string; primary: boolean; size: number }[]
	game_versions: string[]
	loaders: string[]
}

export interface TeamMember {
	user: { id: string; username: string; avatar_url: string | null }
	role: string
	is_owner: boolean
}

export interface WorldBase {
	name: string
	last_played?: string
	icon?: string
	display_status: string
}

export type World =
	| (WorldBase & { type: 'singleplayer'; path: string; game_mode: string; hardcore: boolean })
	| (WorldBase & { type: 'server'; address: string; index: number })

export interface LogCursor {
	cursor: number
	output: string
	new_file: boolean
}

/** The engine's own settings; the interface reads and writes the whole object. */
export interface EngineSettings {
	max_concurrent_downloads: number
	max_concurrent_writes: number
	extra_launch_args: string[]
	custom_env_vars: [string, string][]
	memory: MemorySettings
	force_fullscreen: boolean
	game_resolution: [number, number]
	hide_on_process_start: boolean
	refocus_on_game_close: boolean
	discord_rpc: boolean
	telemetry: boolean
	hooks: Hooks
	[key: string]: unknown
}

export interface GameSettingsPreset {
	id: string
	name: string
	java_path: string | null
	memory_max: number | null
	extra_launch_args: string[] | null
	custom_env_vars: [string, string][] | null
	game_resolution: [number, number] | null
	force_fullscreen: boolean | null
	hooks: Hooks | null
}

export type GamePriority = 'normal' | 'above_normal' | 'high'

export type GameGpu = 'fast' | 'saving' | 'windows'

export interface KestrelSettings {
	close_on_launch: boolean
	open_logs_on_launch: boolean
	show_tray_icon: boolean
	close_to_tray: boolean
	accent_color: string | null
	allow_parallel_instances: boolean
	game_priority: GamePriority
	game_gpu: GameGpu
	no_power_throttling: boolean
	tuned_java: boolean
	max_power_mode: boolean
	share_sponsor_stats: boolean
	presets: GameSettingsPreset[]
	ui: unknown
}

export interface BisectMod {
	name: string
	path: string
}

export interface BisectStatus {
	suspects: BisectMod[]
	disabled: BisectMod[]
	total_mods: number
	culprit: BisectMod | null
	round: number
	stuck: boolean
	rounds_left: number
}
