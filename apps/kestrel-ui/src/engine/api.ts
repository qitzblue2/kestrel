import { call, plugin } from './ipc'
import type {
	Account,
	BisectStatus,
	ContentItem,
	EngineSettings,
	GameVersionCatalog,
	InstallJob,
	Instance,
	InstanceEdit,
	JavaInstall,
	KestrelSettings,
	Loader,
	LoaderManifest,
	LogCursor,
	ProcessInfo,
	Project,
	ProjectVersion,
	SearchResults,
	TeamMember,
	World,
} from './types'

const instance = plugin('instance', 'instance_')
const install = plugin('install', 'install_')
const auth = plugin('auth')
const cache = plugin('cache')
const metadata = plugin('metadata', 'metadata_')
const jre = plugin('jre')
const logs = plugin('logs', 'logs_')
const process = plugin('process', 'process_')
const settings = plugin('settings', 'settings_')
const utils = plugin('utils')
const worlds = plugin('worlds')
const kestrel = plugin('kestrel', 'kestrel_')
const skinsPlugin = plugin('minecraft-skins')

export const engine = {
	start: (events: unknown) => call<void>('initialize_state', { events }),
	showWindow: () => call<void>('show_window'),
	isDev: () => call<boolean>('is_dev'),
}

export const instances = {
	list: () => instance<Instance[]>('list'),
	get: (instanceId: string) => instance<Instance | null>('get', { instanceId }),
	remove: (instanceId: string) => instance<void>('remove', { instanceId }),
	edit: (instanceId: string, editInstance: InstanceEdit) =>
		instance<void>('edit', { instanceId, editInstance }),
	setIcon: (instanceId: string, iconPath: string | null) =>
		instance<void>('edit_icon', { instanceId, iconPath }),
	folder: (instanceId: string) => instance<string>('get_full_path', { instanceId }),
	run: (instanceId: string, serverAddress: string | null = null) =>
		instance<ProcessInfo>('run', { instanceId, serverAddress }),
	kill: (instanceId: string) => instance<void>('kill', { instanceId }),
	content: (instanceId: string) =>
		instance<ContentItem[]>('get_content_items', { instanceId, cacheBehaviour: null }),
	refreshUpdates: (instanceId: string) => instance<void>('refresh_content_updates', { instanceId }),
	setEnabled: (instanceId: string, projectPath: string, enabled: boolean) =>
		instance<string>('toggle_disable_project', {
			instanceId,
			projectPath,
			desiredEnabled: enabled,
		}),
	removeContent: (instanceId: string, projectPath: string) =>
		instance<void>('remove_project', { instanceId, projectPath }),
	updateContent: (instanceId: string, projectPath: string) =>
		instance<string>('update_project', { instanceId, projectPath }),
	addFile: (instanceId: string, projectPath: string) =>
		instance<string>('add_project_from_path', { instanceId, projectPath, projectType: null }),
	/** The top-level files and folders that can go into a shared pack. */
	exportCandidates: (instanceId: string) =>
		instance<ExportCandidate[]>('get_pack_export_candidates', { instanceId, parent: null }),
	/** Saves the instance as a .mrpack file with the chosen files and folders. */
	exportPack: (
		instanceId: string,
		exportLocation: string,
		options: {
			include: string[]
			name: string | null
			version: string | null
			description: string | null
		},
	) =>
		instance<void>('export_mrpack', {
			instanceId,
			exportLocation,
			includedOverrides: options.include,
			excludedOverrides: [],
			versionId: options.version,
			description: options.description,
			name: options.name,
		}),
	installedProjectIds: (instanceId: string) =>
		instance<string[]>('get_installed_project_ids', { instanceId }),
	installProject: (
		instanceId: string,
		projectId: string,
		versionId: string | null,
		contentType: string,
	) =>
		instance<unknown>('install_project_with_dependencies', {
			instanceId,
			request: { project_id: projectId, version_id: versionId, content_type: contentType },
		}),
}

export interface ExportCandidate {
	path: string
	type: 'directory' | 'file'
	size?: number
	count?: number
	disabled: boolean
	defaultSelected: boolean
}

export interface Screenshot {
	id: string
	instance_id: string
	instance_name: string
	file_name: string
	created_at: string
	modified_at: number
	path: string
	/** A link the page can show the picture from. */
	url: string
}

export interface ScreenshotKey {
	instance_id: string
	file_name: string
}

export const screenshots = {
	list: (instanceId: string) => instance<Screenshot[]>('list_screenshots', { instanceId }),
	all: () => instance<Screenshot[]>('list_all_screenshots'),
	remove: (keys: ScreenshotKey[]) => instance<void>('delete_screenshots', { keys }),
	reveal: (key: ScreenshotKey) => instance<void>('open_screenshot', { key }),
	/** Saves the chosen screenshots into one zip file. */
	exportZip: (keys: ScreenshotKey[], exportPath: string) =>
		instance<void>('export_screenshots', { keys, exportPath }),
}

export const jobs = {
	list: (includeFinished = true) => install<InstallJob[]>('job_list', { includeFinished }),
	cancel: (jobId: string) => install<InstallJob>('job_cancel', { jobId }),
	retry: (jobId: string) => install<InstallJob>('job_retry', { jobId }),
	dismiss: (jobId: string) => install<void>('job_dismiss', { jobId }),
	createInstance: (request: {
		name: string
		gameVersion: string
		loader: Loader
		loaderVersion: string | null
		iconPath: string | null
	}) => install<InstallJob>('create_instance', { request }),
	installModpack: (projectId: string, versionId: string, title: string, iconUrl: string | null) =>
		install<InstallJob>('create_modpack_instance', {
			location: {
				type: 'fromVersionId',
				project_id: projectId,
				version_id: versionId,
				title,
				icon_url: iconUrl,
			},
			postInstallEdit: null,
		}),
	installModpackFile: (path: string) =>
		install<InstallJob>('create_modpack_instance', {
			location: { type: 'fromFile', path },
			postInstallEdit: null,
		}),
	duplicate: (sourceInstanceId: string) =>
		install<InstallJob>('duplicate_instance', { sourceInstanceId }),
	repair: (instanceId: string) =>
		install<InstallJob>('existing_instance', { instanceId, force: true }),
	/** Copies an instance from another launcher; `folder` is its folder name there. */
	importInstance: (launcherType: 'ModrinthApp', basePath: string, instanceFolder: string) =>
		install<InstallJob>('import_instance', { launcherType, basePath, instanceFolder }),
}

export const accounts = {
	list: () => auth<Account[]>('get_users'),
	defaultId: () => auth<string | null>('get_default_user'),
	setDefault: (user: string) => auth<void>('set_default_user', { user }),
	signIn: () => auth<Account | null>('login'),
	remove: (user: string) => auth<void>('remove_user', { user }),
}

export const modrinth = {
	/** `query` is the search string after `/search`, such as `?query=sodium&limit=20`. */
	search: (query: string) =>
		cache<SearchResults | null>('get_search_results', { id: query, cacheBehaviour: null }),
	project: (id: string) => cache<Project | null>('get_project', { id, cacheBehaviour: null }),
	versions: (projectId: string) =>
		cache<ProjectVersion[] | null>('get_project_versions', { projectId, cacheBehaviour: null }),
	team: (id: string) => cache<TeamMember[] | null>('get_team', { id, cacheBehaviour: null }),
}

export const versions = {
	game: () => metadata<GameVersionCatalog>('get_game_versions'),
	loader: (loader: Exclude<Loader, 'vanilla'>) =>
		metadata<LoaderManifest>('get_loader_versions', { loader }),
}

export const java = {
	installs: () => jre<Record<string, JavaInstall>>('get_java_versions'),
	setInstall: (javaVersion: JavaInstall) => jre<void>('set_java_version', { javaVersion }),
	find: (version: number | null) => jre<JavaInstall[]>('jre_find_filtered_jres', { version }),
	inspect: (path: string) => jre<JavaInstall>('jre_get_jre', { path }),
	autoInstall: (javaVersion: number) => jre<string>('jre_auto_install_java', { javaVersion }),
	maxMemory: () => jre<number>('jre_get_max_memory'),
}

export const gameLogs = {
	latest: (instanceId: string, cursor: number) =>
		logs<LogCursor>('get_latest_log_cursor', { instanceId, cursor }),
	live: (instanceId: string) => logs<string>('get_live_log_buffer', { instanceId }),
}

export const processes = {
	all: () => process<ProcessInfo[]>('get_all'),
}

export const engineSettings = {
	get: () => settings<EngineSettings>('get'),
	set: (value: EngineSettings) => settings<void>('set', { settings: value }),
}

export const system = {
	openPath: (path: string) => utils<void>('open_path', { path }),
	revealPath: (path: string) => utils<void>('highlight_in_folder', { path }),
	os: () => utils<string>('get_os'),
	showLauncherLogs: () => utils<void>('show_launcher_logs_folder'),
}

export const gameWorlds = {
	list: (instanceId: string) => worlds<World[]>('get_instance_worlds', { instanceId }),
	joinWorld: (instanceId: string, world: string) =>
		worlds<ProcessInfo>('start_join_singleplayer_world', { instanceId, world }),
	joinServer: (instanceId: string, address: string) =>
		worlds<ProcessInfo>('start_join_server', { instanceId, address }),
	/** Asks a server for its description, players and ping, like Minecraft's server list. */
	status: (address: string) =>
		worlds<ServerStatus>('get_server_status', { address, protocolVersion: null }),
	/** Adds a server to an instance's in-game server list. */
	addServer: (instanceId: string, name: string, address: string) =>
		worlds<number>('add_server_to_instance', {
			instanceId,
			name,
			address,
			packStatus: 'prompt',
			projectId: null,
			contentKind: null,
		}),
}

export interface ServerStatus {
	description?: unknown
	players?: { max: number; online: number; sample: { id: string; name: string }[] }
	version?: { name: string; protocol: number }
	/** A data: picture. */
	favicon?: string
	ping?: number
}

export type SkinVariant = 'CLASSIC' | 'SLIM' | 'UNKNOWN'

export interface Skin {
	texture_key: string
	name: string | null
	section?: string | null
	variant: SkinVariant
	cape_id: string | null
	texture: string
	source: 'default' | 'custom_external' | 'custom'
	is_equipped: boolean
}

export interface Cape {
	id: string
	name: string
	texture: string
	is_equipped: boolean
}

/** Skins and capes of the selected Minecraft account. Changes are sent to Minecraft by `apply`. */
export const skins = {
	list: () => skinsPlugin<Skin[]>('get_available_skins'),
	capes: () => skinsPlugin<Cape[]>('get_available_capes'),
	/** Reads and checks a PNG skin file; returns its bytes. */
	readFile: (path: string) => skinsPlugin<number[]>('get_dragged_skin_data', { path }),
	add: (textureBlob: number[], variant: SkinVariant, cape: Cape | null) =>
		skinsPlugin<Skin>('add_and_equip_custom_skin', { textureBlob, variant, cape }),
	equip: (skin: Skin) => skinsPlugin<void>('equip_skin', { skin }),
	remove: (skin: Skin) => skinsPlugin<void>('remove_custom_skin', { skin }),
	/** Sends the waiting change to Minecraft now instead of before the next launch. */
	apply: () => skinsPlugin<void>('flush_pending_skin_change'),
	/** A picture of the whole player, as a file the page can show. */
	preview: (skin: Skin, capeTexture: string | null) =>
		skinsPlugin<string>('render_skin_preview', { skin, capeTexture }),
	head: (skin: Skin) => skinsPlugin<string>('render_skin_head', { skin }),
}

export const launcher = {
	settings: () => kestrel<KestrelSettings>('settings_get'),
	saveSettings: (value: KestrelSettings) => kestrel<void>('settings_set', { settings: value }),
	bisectStatus: (instanceId: string) =>
		kestrel<BisectStatus | null>('bisect_status', { instanceId }),
	bisectStart: (instanceId: string) => kestrel<BisectStatus>('bisect_start', { instanceId }),
	bisectAnswer: (instanceId: string, stillBroken: boolean) =>
		kestrel<BisectStatus>('bisect_answer', { instanceId, stillBroken }),
	bisectStop: (instanceId: string, keepCulpritDisabled: boolean) =>
		kestrel<void>('bisect_stop', { instanceId, keepCulpritDisabled }),
	plugins: () => kestrel<InstalledPlugin[]>('plugins_list'),
	pluginsFolder: () => kestrel<string>('plugins_folder'),
	importBackground: (path: string) => kestrel<string>('background_import', { path }),
	/** The bundled Kestrel Menu jar for a Minecraft version, or null if there is none. */
	menuJar: (gameVersion: string) => kestrel<string | null>('menu_jar', { gameVersion }),
	/** The content published from the admin app; `refresh` downloads it again first. */
	content: (refresh: boolean) => kestrel<unknown>('content_get', { refresh }),
	/** Where the Modrinth App keeps its data on this computer, or null if it is not installed. */
	modrinthAppPath: () => kestrel<string | null>('modrinth_app_path'),
	modrinthAppInstances: (path: string) =>
		kestrel<ModrinthAppInstance[]>('modrinth_app_instances', { path }),
	modrinthAppSettings: (path: string) =>
		kestrel<ModrinthAppSettings>('modrinth_app_settings', { path }),
	/** Copies the Modrinth App's game settings; returns what was copied. */
	/** What one Modrinth App instance has: Minecraft settings by group, and saved servers. */
	modrinthAppInstanceOptions: (path: string, folder: string) =>
		kestrel<ModrinthAppInstanceOptions>('modrinth_app_instance_options', { path, folder }),
	/** Copies chosen Minecraft settings and the server list into Kestrel instances. */
	modrinthAppImportOptions: (
		path: string,
		folder: string,
		targets: string[],
		groups: OptionGroup[],
		servers: boolean,
	) =>
		kestrel<OptionsImport>('modrinth_app_import_options', {
			path,
			folder,
			targets,
			groups,
			servers,
		}),
	modrinthAppImportSettings: (path: string) =>
		kestrel<string[]>('modrinth_app_import_settings', { path }),
	/** Whether this computer is a laptop running on battery. */
	powerSource: () => kestrel<PowerSource>('power_source'),
	/** Counts a sponsor view, click or join; does nothing if the player turned counting off. */
	sponsorEvent: (sponsor: string, event: SponsorEvent, place: SponsorPlace) =>
		kestrel<void>('sponsor_event', { sponsor, event, place }),
	/** A newer launcher on the release page, or null. */
	updateCheck: () => kestrel<LauncherUpdate | null>('update_check'),
	/** Downloads, checks and installs the newer launcher, then starts it again. */
	updateInstall: () => kestrel<boolean>('update_install'),
}

export type SponsorEvent = 'view' | 'click' | 'join'
export type SponsorPlace = 'home' | 'sets' | 'servers' | 'start'

export interface PowerSource {
	has_battery: boolean
	on_battery: boolean
	battery_percent: number | null
}

export interface ModrinthAppInstance {
	folder: string
	name: string
	game_version: string
	loader: string
	loader_version: string | null
	icon_path: string | null
}

export interface ModrinthAppSettings {
	memory_mb: number | null
	force_fullscreen: boolean | null
	resolution: [number, number] | null
	extra_launch_args: string[] | null
	custom_env_vars: [string, string][] | null
	hook_pre_launch: string | null
	hook_wrapper: string | null
	hook_post_exit: string | null
	max_concurrent_downloads: number | null
	max_concurrent_writes: number | null
}

export interface LauncherUpdate {
	version: string
	current: string
	notes: string | null
}

export interface InstalledPlugin {
	id: string
	folder: string
	manifest: unknown
	error: string | null
}

export type ServerSoftware = 'vanilla' | 'fabric' | 'paper'
export type HostedServerState = 'stopped' | 'starting' | 'running' | 'stopping'

/** A Minecraft server Kestrel runs on this computer. */
export interface HostedServer {
	id: string
	name: string
	software: ServerSoftware
	game_version: string
	memory_mb: number
	java_major: number
	created: string
	state: HostedServerState
	players: string[]
	port: number
	folder: string
}

export interface ServerConsole {
	lines: { seq: number; text: string }[]
	state: HostedServerState
	players: string[]
	next: number
}

export interface ServerProperty {
	key: string
	value: string
}

export const hosted = {
	list: () => kestrel<HostedServer[]>('servers_list'),
	get: (id: string) => kestrel<HostedServer>('server_get', { id }),
	versions: (software: ServerSoftware) => kestrel<string[]>('server_versions', { software }),
	/** Downloads the server. The player must have agreed to the Minecraft EULA. */
	create: (
		name: string,
		software: ServerSoftware,
		gameVersion: string,
		memoryMb: number,
		acceptEula: boolean,
	) =>
		kestrel<HostedServer>('server_create', {
			name,
			software,
			gameVersion,
			memoryMb,
			acceptEula,
		}),
	update: (id: string, name: string, memoryMb: number) =>
		kestrel<HostedServer>('server_update', { id, name, memoryMb }),
	start: (id: string) => kestrel<void>('server_start', { id }),
	/** Saves the world and stops; closes the server if it hasn't stopped after a minute. */
	stop: (id: string) => kestrel<void>('server_stop', { id }),
	/** Closes the server at once, without saving. */
	kill: (id: string) => kestrel<void>('server_kill', { id }),
	command: (id: string, text: string) => kestrel<void>('server_command', { id, text }),
	/** Console lines after `after`, with the server's state and players. */
	console: (id: string, after: number) => kestrel<ServerConsole>('server_console', { id, after }),
	properties: (id: string) => kestrel<ServerProperty[]>('server_properties', { id }),
	setProperties: (id: string, changes: ServerProperty[]) =>
		kestrel<void>('server_set_properties', { id, changes }),
	remove: (id: string) => kestrel<void>('server_delete', { id }),
	/** This computer's address on the home network, if it has one. */
	lanAddress: () => kestrel<string | null>('lan_address'),
}

export type OptionGroup = 'controls' | 'video' | 'sound'

export interface ModrinthAppInstanceOptions {
	counts: { controls: number; video: number; sound: number }
	servers: number
}

export interface OptionsImport {
	instances: number
	settings: number
	servers: number
	skipped: string[]
}
