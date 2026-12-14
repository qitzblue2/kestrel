use crate::api::Result;
use std::sync::atomic::{AtomicBool, Ordering};
use tauri::menu::{Menu, MenuItem};
use tauri::tray::{
    MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent,
};
use tauri::{AppHandle, Manager, Runtime, WindowEvent};
use theseus::kestrel::{
    self, BisectStatus, KestrelSettings, ServerConsole, ServerProperty,
    ServerSoftware, ServerSummary,
};

const TRAY_ID: &str = "kestrel-tray";
const MENU_OPEN: &str = "kestrel-open";
const MENU_QUIT: &str = "kestrel-quit";

/// Mirrors the `close_to_tray` setting so the window close handler can read it without awaiting.
static CLOSE_TO_TRAY: AtomicBool = AtomicBool::new(false);

pub fn init<R: Runtime>() -> tauri::plugin::TauriPlugin<R> {
    tauri::plugin::Builder::new("kestrel")
        .invoke_handler(tauri::generate_handler![
            kestrel_settings_get,
            kestrel_settings_set,
            kestrel_bisect_status,
            kestrel_bisect_start,
            kestrel_bisect_answer,
            kestrel_bisect_stop,
            kestrel_plugins_list,
            kestrel_plugins_folder,
            kestrel_background_import,
            kestrel_menu_jar,
            kestrel_content_get,
            kestrel_update_check,
            kestrel_update_install,
            kestrel_modrinth_app_path,
            kestrel_modrinth_app_instances,
            kestrel_modrinth_app_settings,
            kestrel_modrinth_app_import_settings,
            kestrel_power_source,
            kestrel_sponsor_event,
            kestrel_servers_list,
            kestrel_server_get,
            kestrel_server_versions,
            kestrel_server_create,
            kestrel_server_update,
            kestrel_server_start,
            kestrel_server_stop,
            kestrel_server_kill,
            kestrel_server_command,
            kestrel_server_console,
            kestrel_server_properties,
            kestrel_server_set_properties,
            kestrel_server_delete,
            kestrel_lan_address,
            kestrel_modrinth_app_instance_options,
            kestrel_modrinth_app_import_options,
        ])
        .setup(|app, _| {
            if let Ok(dir) = app
                .path()
                .resolve("kestrel-menu", tauri::path::BaseDirectory::Resource)
            {
                kestrel::set_menu_jar_dir(dir);
            }
            Ok(())
        })
        .build()
}

/// Counts a sponsor view, click or join, if the player allows it.
#[tauri::command]
pub async fn kestrel_sponsor_event(
    sponsor: String,
    event: String,
    place: String,
) -> Result<()> {
    Ok(kestrel::sponsor_event(sponsor, event, place).await?)
}

/// Whether this computer is a laptop running on battery, which costs a lot of FPS.
#[tauri::command]
pub fn kestrel_power_source() -> kestrel::PowerSource {
    kestrel::power_source()
}

/// Where the Modrinth App keeps its data on this computer, if it is installed.
#[tauri::command]
pub fn kestrel_modrinth_app_path() -> Option<std::path::PathBuf> {
    kestrel::modrinth_app_path()
}

/// The Modrinth App's instances that can be imported. Import one with
/// `install_import_instance` and the `ModrinthApp` launcher type.
#[tauri::command]
pub async fn kestrel_modrinth_app_instances(
    path: std::path::PathBuf,
) -> Result<Vec<kestrel::AppInstance>> {
    Ok(kestrel::modrinth_app_instances(&path).await?)
}

#[tauri::command]
pub async fn kestrel_modrinth_app_settings(
    path: std::path::PathBuf,
) -> Result<kestrel::AppSettings> {
    Ok(kestrel::modrinth_app_settings(&path).await?)
}

/// Copies the Modrinth App's game settings into Kestrel; returns what was copied.
#[tauri::command]
pub async fn kestrel_modrinth_app_import_settings(
    path: std::path::PathBuf,
) -> Result<Vec<String>> {
    Ok(kestrel::import_modrinth_app_settings(&path).await?)
}

/// A newer launcher found on the release page.
#[derive(serde::Serialize)]
pub struct KestrelUpdate {
    pub version: String,
    pub current: String,
    pub notes: Option<String>,
}

/// Looks for a newer signed launcher. Builds without the `updater` feature, and Microsoft Store
/// installs (the Store updates those), never find one.
#[tauri::command]
pub async fn kestrel_update_check<R: Runtime>(
    app: AppHandle<R>,
) -> Result<Option<KestrelUpdate>> {
    #[cfg(feature = "updater")]
    {
        use tauri_plugin_updater::UpdaterExt;
        if crate::is_store_install() {
            return Ok(None);
        }
        let update = app.updater()?.check().await?;
        Ok(update.map(|update| KestrelUpdate {
            version: update.version.clone(),
            current: update.current_version.clone(),
            notes: update.body,
        }))
    }
    #[cfg(not(feature = "updater"))]
    {
        let _ = app;
        Ok(None)
    }
}

/// Downloads the newer launcher, checks its signature, installs it and starts it again.
#[tauri::command]
pub async fn kestrel_update_install<R: Runtime>(
    app: AppHandle<R>,
) -> Result<bool> {
    #[cfg(feature = "updater")]
    {
        use tauri_plugin_updater::UpdaterExt;
        if crate::is_store_install() {
            return Ok(false);
        }
        let Some(update) = app.updater()?.check().await? else {
            return Ok(false);
        };
        tracing::info!("Installing Kestrel Launcher {}", update.version);
        update.download_and_install(|_, _| {}, || {}).await?;
        app.restart();
    }
    #[cfg(not(feature = "updater"))]
    {
        let _ = app;
        Ok(false)
    }
}

/// The content published from the admin app. With `refresh`, it is downloaded again first.
#[tauri::command]
pub async fn kestrel_content_get(
    refresh: bool,
) -> Result<Option<serde_json::Value>> {
    Ok(kestrel::content(refresh).await?)
}

#[tauri::command]
pub async fn kestrel_settings_get() -> Result<KestrelSettings> {
    Ok(kestrel::get_settings().await?)
}

#[tauri::command]
pub async fn kestrel_settings_set<R: Runtime>(
    app: AppHandle<R>,
    settings: KestrelSettings,
) -> Result<()> {
    kestrel::set_settings(settings).await?;
    apply(&app).await;
    Ok(())
}

#[tauri::command]
pub async fn kestrel_bisect_status(
    instance_id: String,
) -> Result<Option<BisectStatus>> {
    Ok(kestrel::bisect_status(&instance_id).await?)
}

#[tauri::command]
pub async fn kestrel_bisect_start(instance_id: String) -> Result<BisectStatus> {
    Ok(kestrel::bisect_start(&instance_id).await?)
}

#[tauri::command]
pub async fn kestrel_bisect_answer(
    instance_id: String,
    still_broken: bool,
) -> Result<BisectStatus> {
    Ok(kestrel::bisect_answer(&instance_id, still_broken).await?)
}

#[tauri::command]
pub async fn kestrel_bisect_stop(
    instance_id: String,
    keep_culprit_disabled: bool,
) -> Result<()> {
    Ok(kestrel::bisect_stop(&instance_id, keep_culprit_disabled).await?)
}

/// Brings the tray icon and close behaviour in line with the saved settings.
#[tauri::command]
pub async fn kestrel_plugins_list() -> Result<Vec<kestrel::InstalledPlugin>> {
    Ok(kestrel::plugins_list().await?)
}

#[tauri::command]
pub async fn kestrel_plugins_folder() -> Result<String> {
    Ok(kestrel::plugins_folder()
        .await?
        .to_string_lossy()
        .into_owned())
}

#[tauri::command]
pub async fn kestrel_background_import(
    path: std::path::PathBuf,
) -> Result<String> {
    Ok(kestrel::background_import(&path)
        .await?
        .to_string_lossy()
        .into_owned())
}

/// Minecraft versions the bundled Kestrel Menu mod is built for.
const MENU_GAME_VERSIONS: &[&str] = &["26.4", "1.21.11"];

/// The bundled Kestrel Menu jar for a Minecraft version, if the launcher ships one.
#[tauri::command]
pub async fn kestrel_menu_jar<R: Runtime>(
    app: AppHandle<R>,
    game_version: String,
) -> Result<Option<String>> {
    if !MENU_GAME_VERSIONS.contains(&game_version.as_str()) {
        return Ok(None);
    }
    let path = app.path().resolve(
        format!("kestrel-menu/kestrel-menu-{game_version}.jar"),
        tauri::path::BaseDirectory::Resource,
    )?;
    Ok(path.is_file().then(|| path.to_string_lossy().into_owned()))
}

pub async fn apply<R: Runtime>(app: &AppHandle<R>) {
    let settings = match kestrel::get_settings().await {
        Ok(settings) => settings,
        Err(error) => {
            tracing::warn!("Failed to read Kestrel settings: {error}");
            return;
        }
    };

    CLOSE_TO_TRAY.store(settings.close_to_tray, Ordering::Relaxed);

    if settings.show_tray_icon {
        if app.tray_by_id(TRAY_ID).is_none()
            && let Err(error) = create_tray(app)
        {
            tracing::warn!("Failed to create tray icon: {error}");
            CLOSE_TO_TRAY.store(false, Ordering::Relaxed);
        }
    } else {
        app.remove_tray_by_id(TRAY_ID);
    }
}

/// Hides the window instead of closing it when "close to tray" is on and the tray icon exists.
pub fn on_window_event<R: Runtime>(
    window: &tauri::Window<R>,
    event: &WindowEvent,
) {
    if let WindowEvent::CloseRequested { api, .. } = event
        && window.label() == "main"
        && CLOSE_TO_TRAY.load(Ordering::Relaxed)
        && window.app_handle().tray_by_id(TRAY_ID).is_some()
    {
        api.prevent_close();
        let _ = window.hide();
    }
}

fn create_tray<R: Runtime>(app: &AppHandle<R>) -> tauri::Result<()> {
    let open = MenuItem::with_id(
        app,
        MENU_OPEN,
        "Open Kestrel Launcher",
        true,
        None::<&str>,
    )?;
    let quit = MenuItem::with_id(app, MENU_QUIT, "Quit", true, None::<&str>)?;
    let menu = Menu::with_items(app, &[&open, &quit])?;

    let mut builder = TrayIconBuilder::with_id(TRAY_ID)
        .tooltip("Kestrel Launcher")
        .menu(&menu)
        .show_menu_on_left_click(false)
        .on_menu_event(|app, event| match event.id.as_ref() {
            MENU_OPEN => show_main_window(app),
            MENU_QUIT => app.exit(0),
            _ => {}
        })
        .on_tray_icon_event(|tray, event| {
            if let TrayIconEvent::Click {
                button: MouseButton::Left,
                button_state: MouseButtonState::Up,
                ..
            } = event
            {
                show_main_window(tray.app_handle());
            }
        });

    if let Some(icon) = app.default_window_icon() {
        builder = builder.icon(icon.clone());
    }

    builder.build(app)?;
    Ok(())
}

fn show_main_window<R: Runtime>(app: &AppHandle<R>) {
    if let Some(window) = app.get_window("main") {
        let _ = window.show();
        let _ = window.unminimize();
        let _ = window.set_focus();
    }
}

#[tauri::command]
pub async fn kestrel_servers_list() -> Result<Vec<ServerSummary>> {
    Ok(kestrel::servers_list().await?)
}

#[tauri::command]
pub async fn kestrel_server_get(id: String) -> Result<ServerSummary> {
    Ok(kestrel::server_get(&id).await?)
}

#[tauri::command]
pub async fn kestrel_server_versions(
    software: ServerSoftware,
) -> Result<Vec<String>> {
    Ok(kestrel::server_versions(software).await?)
}

#[tauri::command]
pub async fn kestrel_server_create(
    name: String,
    software: ServerSoftware,
    game_version: String,
    memory_mb: u32,
    accept_eula: bool,
) -> Result<ServerSummary> {
    Ok(kestrel::server_create(
        &name,
        software,
        &game_version,
        memory_mb,
        accept_eula,
    )
    .await?)
}

#[tauri::command]
pub async fn kestrel_server_update(
    id: String,
    name: String,
    memory_mb: u32,
) -> Result<ServerSummary> {
    Ok(kestrel::server_update(&id, &name, memory_mb).await?)
}

#[tauri::command]
pub async fn kestrel_server_start(id: String) -> Result<()> {
    Ok(kestrel::server_start(&id).await?)
}

#[tauri::command]
pub async fn kestrel_server_stop(id: String) -> Result<()> {
    Ok(kestrel::server_stop(&id).await?)
}

#[tauri::command]
pub async fn kestrel_server_kill(id: String) -> Result<()> {
    Ok(kestrel::server_kill(&id).await?)
}

#[tauri::command]
pub async fn kestrel_server_command(id: String, text: String) -> Result<()> {
    Ok(kestrel::server_command(&id, &text).await?)
}

#[tauri::command]
pub async fn kestrel_server_console(
    id: String,
    after: u64,
) -> Result<ServerConsole> {
    Ok(kestrel::server_console(&id, after).await?)
}

#[tauri::command]
pub async fn kestrel_server_properties(
    id: String,
) -> Result<Vec<ServerProperty>> {
    Ok(kestrel::server_properties(&id).await?)
}

#[tauri::command]
pub async fn kestrel_server_set_properties(
    id: String,
    changes: Vec<ServerProperty>,
) -> Result<()> {
    Ok(kestrel::server_set_properties(&id, changes).await?)
}

#[tauri::command]
pub async fn kestrel_server_delete(id: String) -> Result<()> {
    Ok(kestrel::server_delete(&id).await?)
}

#[tauri::command]
pub fn kestrel_lan_address() -> Option<String> {
    kestrel::lan_address()
}

#[tauri::command]
pub async fn kestrel_modrinth_app_instance_options(
    path: std::path::PathBuf,
    folder: String,
) -> Result<kestrel::AppInstanceOptions> {
    Ok(kestrel::modrinth_app_instance_options(&path, &folder).await?)
}

#[tauri::command]
pub async fn kestrel_modrinth_app_import_options(
    path: std::path::PathBuf,
    folder: String,
    targets: Vec<String>,
    groups: Vec<kestrel::OptionGroup>,
    servers: bool,
) -> Result<kestrel::OptionsImport> {
    Ok(kestrel::import_modrinth_app_options(
        &path, &folder, targets, groups, servers,
    )
    .await?)
}
