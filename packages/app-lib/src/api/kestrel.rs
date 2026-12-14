//! Settings and tools added by Kestrel Launcher.

pub use crate::state::kestrel_bisect::{BisectMod, BisectStatus};
pub use crate::state::kestrel_power::PowerSource;
pub use crate::state::kestrel_settings::{
    GamePriority, GameSettingsPreset, KestrelSettings,
};

use crate::State;

pub async fn get_settings() -> crate::Result<KestrelSettings> {
    let state = State::get().await?;
    KestrelSettings::get(&state).await
}

pub async fn set_settings(settings: KestrelSettings) -> crate::Result<()> {
    let state = State::get().await?;
    settings.set(&state).await
}

pub async fn bisect_status(
    instance_id: &str,
) -> crate::Result<Option<BisectStatus>> {
    let state = State::get().await?;
    crate::state::kestrel_bisect::status(&state, instance_id).await
}

pub async fn bisect_start(instance_id: &str) -> crate::Result<BisectStatus> {
    let state = State::get().await?;
    crate::state::kestrel_bisect::start(&state, instance_id).await
}

pub async fn bisect_answer(
    instance_id: &str,
    still_broken: bool,
) -> crate::Result<BisectStatus> {
    let state = State::get().await?;
    crate::state::kestrel_bisect::answer(&state, instance_id, still_broken)
        .await
}

pub async fn bisect_stop(
    instance_id: &str,
    keep_culprit_disabled: bool,
) -> crate::Result<()> {
    let state = State::get().await?;
    crate::state::kestrel_bisect::stop(
        &state,
        instance_id,
        keep_culprit_disabled,
    )
    .await
}

pub use crate::state::kestrel_files::InstalledPlugin;

/// Lists interface plugins in the launcher's plugins folder.
pub async fn plugins_list() -> crate::Result<Vec<InstalledPlugin>> {
    let state = State::get().await?;
    crate::state::kestrel_files::list_plugins(&state).await
}

/// The plugins folder, created if it did not exist.
pub async fn plugins_folder() -> crate::Result<std::path::PathBuf> {
    let state = State::get().await?;
    crate::state::kestrel_files::ensure_plugins_dir(&state).await
}

/// Copies a background image into the launcher's own folder and returns the copy's path.
pub async fn background_import(
    path: &std::path::Path,
) -> crate::Result<std::path::PathBuf> {
    let state = State::get().await?;
    crate::state::kestrel_files::import_background(&state, path).await
}

/// The content published from the admin app, downloaded again when `refresh` is set.
pub async fn content(
    refresh: bool,
) -> crate::Result<Option<serde_json::Value>> {
    let state = State::get().await?;
    if refresh {
        crate::state::kestrel_content::refresh(&state).await
    } else {
        Ok(crate::state::kestrel_content::cached(&state).await)
    }
}

/// Tells the engine where the bundled Kestrel Menu jars are.
pub fn set_menu_jar_dir(dir: std::path::PathBuf) {
    crate::state::kestrel_content::set_menu_jar_dir(dir);
}

pub use crate::api::pack::import::modrinth_app::{AppInstance, AppSettings};

/// The Modrinth App's data folder on this computer, if it is installed.
pub fn modrinth_app_path() -> Option<std::path::PathBuf> {
    crate::api::pack::import::modrinth_app::default_path()
}

/// The instances that can be imported from the Modrinth App at `base`.
pub async fn modrinth_app_instances(
    base: &std::path::Path,
) -> crate::Result<Vec<AppInstance>> {
    crate::api::pack::import::modrinth_app::list(base).await
}

/// What the Modrinth App's settings at `base` are.
pub async fn modrinth_app_settings(
    base: &std::path::Path,
) -> crate::Result<AppSettings> {
    crate::api::pack::import::modrinth_app::settings(base).await
}

/// Copies the Modrinth App's game settings (memory, window, Java arguments, environment
/// variables, launch hooks and download limits) into Kestrel. Returns what was copied.
pub async fn import_modrinth_app_settings(
    base: &std::path::Path,
) -> crate::Result<Vec<String>> {
    let from = modrinth_app_settings(base).await?;
    let mut settings = crate::api::settings::get().await?;
    let mut copied = Vec::new();
    if let Some(memory) = from.memory_mb {
        settings.memory.maximum = memory;
        copied.push(format!("Memory: {memory} MB"));
    }
    if let Some(fullscreen) = from.force_fullscreen {
        settings.force_fullscreen = fullscreen;
        copied.push(format!(
            "Fullscreen: {}",
            if fullscreen { "on" } else { "off" }
        ));
    }
    if let Some((width, height)) = from.resolution {
        settings.game_resolution = crate::state::WindowSize(width, height);
        copied.push(format!("Window size: {width} × {height}"));
    }
    if let Some(args) = from.extra_launch_args {
        if !args.is_empty() {
            copied.push(format!("Java arguments: {}", args.join(" ")));
        }
        settings.extra_launch_args = args;
    }
    if let Some(vars) = from.custom_env_vars {
        if !vars.is_empty() {
            copied.push(format!("{} environment variables", vars.len()));
        }
        settings.custom_env_vars = vars;
    }
    if from.hook_pre_launch.is_some()
        || from.hook_wrapper.is_some()
        || from.hook_post_exit.is_some()
    {
        settings.hooks.pre_launch = from.hook_pre_launch;
        settings.hooks.wrapper = from.hook_wrapper;
        settings.hooks.post_exit = from.hook_post_exit;
        copied.push("Launch hooks".to_string());
    }
    if let Some(downloads) = from.max_concurrent_downloads {
        settings.max_concurrent_downloads = downloads;
    }
    if let Some(writes) = from.max_concurrent_writes {
        settings.max_concurrent_writes = writes;
    }
    crate::api::settings::set(settings).await?;
    Ok(copied)
}

/// Counts a sponsor view, click or join in the background (see `send_sponsor_event`).
pub async fn sponsor_event(
    sponsor: String,
    event: String,
    place: String,
) -> crate::Result<()> {
    let state = State::get().await?;
    tokio::spawn(async move {
        crate::state::kestrel_content::send_sponsor_event(
            &state, &sponsor, &event, &place,
        )
        .await;
    });
    Ok(())
}

/// Whether the computer is a laptop running on battery right now.
pub fn power_source() -> PowerSource {
    crate::state::kestrel_power::power_source()
}

use crate::state::kestrel_servers as servers;
pub use crate::state::kestrel_servers::{
    ServerConsole, ServerProperty, ServerSoftware, ServerSummary,
};

/// Every server Kestrel runs on this computer.
pub async fn servers_list() -> crate::Result<Vec<ServerSummary>> {
    servers::list(&*State::get().await?).await
}

pub async fn server_get(id: &str) -> crate::Result<ServerSummary> {
    servers::get(&*State::get().await?, id).await
}

/// The Minecraft versions a kind of server can be made for, newest first.
pub async fn server_versions(
    software: ServerSoftware,
) -> crate::Result<Vec<String>> {
    servers::versions(software).await
}

pub async fn server_create(
    name: &str,
    software: ServerSoftware,
    game_version: &str,
    memory_mb: u32,
    accept_eula: bool,
) -> crate::Result<ServerSummary> {
    let state = State::get().await?;
    servers::create(
        &state,
        name,
        software,
        game_version,
        memory_mb,
        accept_eula,
    )
    .await
}

pub async fn server_update(
    id: &str,
    name: &str,
    memory_mb: u32,
) -> crate::Result<ServerSummary> {
    servers::update(&*State::get().await?, id, name, memory_mb).await
}

pub async fn server_start(id: &str) -> crate::Result<()> {
    servers::start(&*State::get().await?, id).await
}

pub async fn server_stop(id: &str) -> crate::Result<()> {
    servers::stop(&*State::get().await?, id).await
}

pub async fn server_kill(id: &str) -> crate::Result<()> {
    servers::kill(&*State::get().await?, id).await
}

pub async fn server_command(id: &str, text: &str) -> crate::Result<()> {
    servers::command(&*State::get().await?, id, text).await
}

pub async fn server_console(
    id: &str,
    after: u64,
) -> crate::Result<ServerConsole> {
    servers::console(&*State::get().await?, id, after).await
}

pub async fn server_properties(id: &str) -> crate::Result<Vec<ServerProperty>> {
    servers::properties(&*State::get().await?, id).await
}

pub async fn server_set_properties(
    id: &str,
    changes: Vec<ServerProperty>,
) -> crate::Result<()> {
    servers::set_properties(&*State::get().await?, id, changes).await
}

pub async fn server_delete(id: &str) -> crate::Result<()> {
    servers::delete(&*State::get().await?, id).await
}

/// This computer's address on the home network, if it has one.
pub fn lan_address() -> Option<String> {
    servers::lan_address()
}

/// Stops every running server, giving them `wait` to save. Used when the launcher quits.
pub async fn stop_all_servers(wait: std::time::Duration) {
    servers::stop_all(wait).await
}

pub fn any_server_running() -> bool {
    servers::any_running()
}

use crate::state::kestrel_game_options as game_options;
pub use crate::state::kestrel_game_options::{GroupCounts, OptionGroup};

/// What a Modrinth App instance has to copy: settings by group, and saved servers.
#[derive(serde::Serialize, Debug, Clone)]
pub struct AppInstanceOptions {
    pub counts: GroupCounts,
    pub servers: usize,
}

/// What copying game settings did.
#[derive(serde::Serialize, Debug, Clone, Default)]
pub struct OptionsImport {
    /// Instances whose settings or servers were changed.
    pub instances: usize,
    /// Settings changed, over all instances.
    pub settings: usize,
    /// Servers added, over all instances.
    pub servers: usize,
    /// Instances left alone, with why.
    pub skipped: Vec<String>,
}

async fn app_instance_dir(
    base: &std::path::Path,
    folder: &str,
) -> crate::Result<std::path::PathBuf> {
    if !game_options::valid_folder(folder) {
        return Err(crate::ErrorKind::InputError(
            "That instance folder isn't valid".to_string(),
        )
        .into());
    }
    let dir =
        crate::api::pack::import::modrinth_app::instance_dir(base, folder)
            .await?;
    if !dir.is_dir() {
        return Err(crate::ErrorKind::InputError(format!(
            "The Modrinth App instance {folder} is missing"
        ))
        .into());
    }
    Ok(dir)
}

/// The servers saved in a `servers.dat`, as (name, address).
fn read_servers(bytes: &[u8]) -> Vec<(String, String)> {
    let Ok((root, _)) = quartz_nbt::io::read_nbt(
        &mut std::io::Cursor::new(bytes),
        quartz_nbt::io::Flavor::Uncompressed,
    ) else {
        return Vec::new();
    };
    let Ok(list) = root.get::<_, &quartz_nbt::NbtList>("servers") else {
        return Vec::new();
    };
    list.iter()
        .filter_map(|tag| match tag {
            quartz_nbt::NbtTag::Compound(server) => {
                let ip = server.get::<_, &str>("ip").ok()?.trim().to_string();
                let name = server
                    .get::<_, &str>("name")
                    .map(str::to_string)
                    .unwrap_or_else(|_| ip.clone());
                (!ip.is_empty()).then_some((name, ip))
            }
            _ => None,
        })
        .collect()
}

/// What can be copied from one Modrinth App instance.
pub async fn modrinth_app_instance_options(
    base: &std::path::Path,
    folder: &str,
) -> crate::Result<AppInstanceOptions> {
    let dir = app_instance_dir(base, folder).await?;
    let options = tokio::fs::read_to_string(dir.join("options.txt"))
        .await
        .unwrap_or_default();
    let servers = tokio::fs::read(dir.join("servers.dat"))
        .await
        .map(|bytes| read_servers(&bytes).len())
        .unwrap_or(0);
    Ok(AppInstanceOptions {
        counts: game_options::count(&options),
        servers,
    })
}

/// Copies the chosen groups of Minecraft settings, and optionally the server list, from one
/// Modrinth App instance into Kestrel instances. Instances that are running are skipped,
/// because Minecraft writes its settings again when it closes.
pub async fn import_modrinth_app_options(
    base: &std::path::Path,
    folder: &str,
    targets: Vec<String>,
    groups: Vec<OptionGroup>,
    servers: bool,
) -> crate::Result<OptionsImport> {
    let state = State::get().await?;
    let dir = app_instance_dir(base, folder).await?;
    let source = tokio::fs::read_to_string(dir.join("options.txt"))
        .await
        .unwrap_or_default();
    let source_servers = if servers {
        tokio::fs::read(dir.join("servers.dat"))
            .await
            .map(|bytes| read_servers(&bytes))
            .unwrap_or_default()
    } else {
        Vec::new()
    };
    let mut result = OptionsImport::default();
    for id in targets {
        let Some(metadata) =
            crate::state::get_instance(&id, &state.pool).await?
        else {
            continue;
        };
        let name = metadata.instance.name.clone();
        if !crate::api::process::get_by_instance_id(&id)
            .await?
            .is_empty()
        {
            result.skipped.push(format!("{name} is running"));
            continue;
        }
        let mut touched = false;
        if !groups.is_empty() && !source.is_empty() {
            let instance_dir = state
                .directories
                .instances_dir()
                .join(&metadata.instance.path);
            let path = instance_dir.join("options.txt");
            let current =
                tokio::fs::read_to_string(&path).await.unwrap_or_default();
            let (merged, changed) =
                game_options::merge(&current, &source, &groups);
            if changed > 0 {
                tokio::fs::create_dir_all(&instance_dir).await.map_err(
                    |e| {
                        crate::ErrorKind::FSError(format!(
                            "Could not open {name}: {e}"
                        ))
                    },
                )?;
                tokio::fs::write(&path, merged).await.map_err(|e| {
                    crate::ErrorKind::FSError(format!(
                        "Could not save {name}'s settings: {e}"
                    ))
                })?;
                result.settings += changed;
                touched = true;
            }
        }
        if !source_servers.is_empty() {
            use crate::api::instance::synced_servers;
            let existing: std::collections::HashSet<String> =
                synced_servers::list_server_records(&metadata, &state)
                    .await?
                    .iter()
                    .map(|record| record.address().trim().to_lowercase())
                    .collect();
            for (server_name, address) in &source_servers {
                if existing.contains(&address.to_lowercase()) {
                    continue;
                }
                let data = synced_servers::server_data(
                    server_name.clone(),
                    address.clone(),
                    None,
                );
                synced_servers::add_user_server(&metadata, data, &state)
                    .await?;
                result.servers += 1;
                touched = true;
            }
        }
        if touched {
            result.instances += 1;
        }
    }
    Ok(result)
}
