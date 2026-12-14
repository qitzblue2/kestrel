//! Settings added by Kestrel Launcher, kept in their own JSON file beside the app database
//! so the fork never needs a database migration of its own.

use crate::State;
use crate::state::{Hooks, WindowSize};
use crate::util::io;
use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use tokio::sync::Mutex;

const FILE_NAME: &str = "kestrel_settings.json";

/// Serializes reads and writes of the settings file within this process.
static FILE_LOCK: Mutex<()> = Mutex::const_new(());

#[derive(Serialize, Deserialize, Debug, Clone)]
#[serde(default)]
pub struct KestrelSettings {
    /// Quits the launcher once Minecraft has started.
    pub close_on_launch: bool,
    /// Opens the instance's Logs tab when it is launched.
    pub open_logs_on_launch: bool,
    /// Shows an icon in the system tray while the launcher runs.
    pub show_tray_icon: bool,
    /// Closing the window hides it to the tray instead of quitting. Needs `show_tray_icon`.
    pub close_to_tray: bool,
    /// Replaces the theme's brand colour, as `#rrggbb`.
    pub accent_color: Option<String>,
    /// Lets several instances run at the same time.
    pub allow_parallel_instances: bool,
    /// How much of the computer Windows gives the game when it starts. Higher usually means
    /// steadier frames. Only used on Windows.
    pub game_priority: GamePriority,
    /// Which graphics card Windows gives the game. Laptops otherwise often run it on the
    /// slower built-in chip.
    pub game_gpu: GameGpu,
    /// Stops Windows from slowing the game down to save power ("power throttling").
    pub no_power_throttling: bool,
    /// Starts Java with tuned memory settings for fewer stutters. Skipped when an instance
    /// sets its own garbage collector.
    pub tuned_java: bool,
    /// Switches Windows to its "Best performance" power mode while a game runs, and back
    /// afterwards. Off by default: on laptops that share power between processor and graphics
    /// card it can cost frames. (Named differently from the first version of this setting,
    /// which was on by default, so that everyone starts with it off.)
    pub max_power_mode: bool,
    /// Sends anonymous counts of how often sponsors are shown and clicked to the
    /// statistics address in the published content, so sponsors know what they get. No
    /// account, name or install id is sent.
    pub share_sponsor_stats: bool,
    /// Reusable game settings that can be applied to any instance.
    pub presets: Vec<GameSettingsPreset>,
    /// Interface preferences such as themes, layout, custom CSS and plugins.
    ///
    /// The interface owns this value's shape; the engine only stores it.
    pub ui: serde_json::Value,
}

impl Default for KestrelSettings {
    fn default() -> Self {
        Self {
            close_on_launch: false,
            open_logs_on_launch: false,
            show_tray_icon: false,
            close_to_tray: false,
            accent_color: None,
            allow_parallel_instances: true,
            game_priority: GamePriority::default(),
            game_gpu: GameGpu::default(),
            no_power_throttling: true,
            tuned_java: true,
            max_power_mode: false,
            share_sponsor_stats: true,
            presets: Vec::new(),
            ui: serde_json::Value::Null,
        }
    }
}

/// The Windows process priority the game is started with.
#[derive(
    Serialize, Deserialize, Debug, Clone, Copy, PartialEq, Eq, Default,
)]
#[serde(rename_all = "snake_case")]
pub enum GamePriority {
    Normal,
    AboveNormal,
    #[default]
    High,
}

/// The graphics card Windows runs the game on.
#[derive(
    Serialize, Deserialize, Debug, Clone, Copy, PartialEq, Eq, Default,
)]
#[serde(rename_all = "snake_case")]
pub enum GameGpu {
    /// The fastest card (the separate graphics card on a laptop).
    #[default]
    Fast,
    /// The power-saving card.
    Saving,
    /// Leave the choice to Windows' own graphics settings.
    Windows,
}

/// Gives a freshly started game process the priority chosen in the settings and keeps Windows
/// from power-throttling it. Failing to do so is only logged: the game still runs.
pub async fn apply_game_priority(state: &State, pid: Option<u32>) {
    let Some(pid) = pid else { return };
    let settings = KestrelSettings::get(state).await.unwrap_or_default();
    set_priority(pid, settings.game_priority, settings.no_power_throttling);
}

/// Tells Windows which graphics card to run the game's Java on, before it starts.
///
/// Windows remembers this per program file. Kestrel's Java lives in its own folder, so a choice
/// made earlier for another launcher's Java does not carry over; without this, laptops often
/// run the game on the slower built-in graphics.
pub async fn prepare_game_java(state: &State, jre_path: &std::path::Path) {
    let gpu = KestrelSettings::get(state)
        .await
        .unwrap_or_default()
        .game_gpu;
    set_gpu_preference(jre_path, gpu);
}

#[cfg(windows)]
fn set_gpu_preference(jre_path: &std::path::Path, gpu: GameGpu) {
    use winreg::RegKey;
    use winreg::enums::HKEY_CURRENT_USER;

    let key = match RegKey::predef(HKEY_CURRENT_USER)
        .create_subkey("Software\\Microsoft\\DirectX\\UserGpuPreferences")
    {
        Ok((key, _)) => key,
        Err(err) => {
            tracing::warn!("Could not open the graphics card settings: {err}");
            return;
        }
    };
    for exe in ["java.exe", "javaw.exe"] {
        let path = jre_path.join("bin").join(exe);
        if !path.exists() {
            continue;
        }
        let name = path.to_string_lossy().into_owned();
        let result = match gpu {
            GameGpu::Fast => key.set_value(&name, &"GpuPreference=2;"),
            GameGpu::Saving => key.set_value(&name, &"GpuPreference=1;"),
            GameGpu::Windows => match key.delete_value(&name) {
                Err(err) if err.kind() == std::io::ErrorKind::NotFound => {
                    Ok(())
                }
                other => other,
            },
        };
        if let Err(err) = result {
            tracing::warn!("Could not set the graphics card for {name}: {err}");
        }
    }
}

#[cfg(not(windows))]
fn set_gpu_preference(_jre_path: &std::path::Path, _gpu: GameGpu) {}

/// Java memory settings that give smoother frames: the garbage collector settings Mojang's own
/// launcher uses, plus smaller objects on Java 25 and newer. They change nothing about how the
/// game looks or plays. The instance's own arguments come after these, so they still win, and
/// these are left out entirely when the instance picks its own garbage collector.
pub async fn tuned_java_args(
    state: &State,
    custom: &[String],
    java_major: u32,
) -> Vec<String> {
    if !KestrelSettings::get(state)
        .await
        .unwrap_or_default()
        .tuned_java
    {
        return Vec::new();
    }
    tuned_java_args_for(custom, java_major)
}

fn tuned_java_args_for(custom: &[String], java_major: u32) -> Vec<String> {
    let mut args = Vec::new();
    let sets_gc = custom.iter().any(|arg| {
        arg.starts_with("-XX:") && (arg.contains("GC") || arg.contains("G1"))
    });
    if !sets_gc {
        args.extend(
            [
                "-XX:+UnlockExperimentalVMOptions",
                "-XX:+UseG1GC",
                "-XX:G1NewSizePercent=20",
                "-XX:G1ReservePercent=20",
                "-XX:MaxGCPauseMillis=50",
                "-XX:G1HeapRegionSize=32M",
            ]
            .map(String::from),
        );
    }
    if !custom
        .iter()
        .any(|arg| arg.contains("PerfDisableSharedMem"))
    {
        args.push("-XX:+PerfDisableSharedMem".to_string());
    }
    if java_major >= 25
        && !custom
            .iter()
            .any(|arg| arg.contains("CompactObjectHeaders"))
    {
        args.push("-XX:+UseCompactObjectHeaders".to_string());
    }
    args
}

#[cfg(test)]
mod java_tests {
    use super::tuned_java_args_for;

    #[test]
    fn kestrel_tuned_java_respects_the_instance() {
        let args = tuned_java_args_for(&[], 21);
        assert!(args.contains(&"-XX:+UseG1GC".to_string()));
        assert!(!args.iter().any(|a| a.contains("CompactObjectHeaders")));
        assert!(
            tuned_java_args_for(&[], 25)
                .contains(&"-XX:+UseCompactObjectHeaders".to_string())
        );
        let own = tuned_java_args_for(&["-XX:+UseZGC".to_string()], 25);
        assert!(!own.iter().any(|a| a.contains("G1")));
        assert!(own.contains(&"-XX:+UseCompactObjectHeaders".to_string()));
    }
}

#[cfg(windows)]
fn set_priority(pid: u32, priority: GamePriority, no_throttling: bool) {
    use windows::Win32::Foundation::CloseHandle;
    use windows::Win32::System::Threading::{
        ABOVE_NORMAL_PRIORITY_CLASS, HIGH_PRIORITY_CLASS, OpenProcess,
        PROCESS_POWER_THROTTLING_CURRENT_VERSION,
        PROCESS_POWER_THROTTLING_EXECUTION_SPEED,
        PROCESS_POWER_THROTTLING_IGNORE_TIMER_RESOLUTION,
        PROCESS_POWER_THROTTLING_STATE, PROCESS_SET_INFORMATION,
        ProcessPowerThrottling, SetPriorityClass, SetProcessInformation,
    };
    let class = match priority {
        GamePriority::Normal => None,
        GamePriority::AboveNormal => Some(ABOVE_NORMAL_PRIORITY_CLASS),
        GamePriority::High => Some(HIGH_PRIORITY_CLASS),
    };
    if class.is_none() && !no_throttling {
        return;
    }
    // SAFETY: OpenProcess returns an owned handle that is only used here and closed below.
    unsafe {
        match OpenProcess(PROCESS_SET_INFORMATION, false, pid) {
            Ok(handle) => {
                if let Some(class) = class
                    && let Err(err) = SetPriorityClass(handle, class)
                {
                    tracing::warn!(
                        "Could not raise the game's priority: {err}"
                    );
                }
                if no_throttling {
                    // Control both kinds of throttling and switch them off: full speed,
                    // and the game's timer requests are honoured even when minimised.
                    let throttling = PROCESS_POWER_THROTTLING_STATE {
                        Version: PROCESS_POWER_THROTTLING_CURRENT_VERSION,
                        ControlMask: PROCESS_POWER_THROTTLING_EXECUTION_SPEED
                            | PROCESS_POWER_THROTTLING_IGNORE_TIMER_RESOLUTION,
                        StateMask: 0,
                    };
                    if let Err(err) = SetProcessInformation(
                        handle,
                        ProcessPowerThrottling,
                        std::ptr::from_ref(&throttling).cast(),
                        size_of::<PROCESS_POWER_THROTTLING_STATE>() as u32,
                    ) {
                        tracing::warn!(
                            "Could not turn off power throttling for the game: {err}"
                        );
                    }
                }
                let _ = CloseHandle(handle);
            }
            Err(err) => {
                tracing::warn!(
                    "Could not open the game process to raise its priority: {err}"
                );
            }
        }
    }
}

#[cfg(not(windows))]
fn set_priority(_pid: u32, _priority: GamePriority, _no_throttling: bool) {}

/// A named set of launch settings. A field left as `None` is not changed when the preset is
/// applied to an instance.
#[derive(Serialize, Deserialize, Debug, Clone)]
pub struct GameSettingsPreset {
    pub id: String,
    pub name: String,
    #[serde(default)]
    pub java_path: Option<String>,
    #[serde(default)]
    pub memory_max: Option<u32>,
    #[serde(default)]
    pub extra_launch_args: Option<Vec<String>>,
    #[serde(default)]
    pub custom_env_vars: Option<Vec<(String, String)>>,
    #[serde(default)]
    pub game_resolution: Option<WindowSize>,
    #[serde(default)]
    pub force_fullscreen: Option<bool>,
    #[serde(default)]
    pub hooks: Option<Hooks>,
}

impl KestrelSettings {
    fn path(state: &State) -> PathBuf {
        state.directories.settings_dir.join(FILE_NAME)
    }

    /// Reads the settings file, falling back to defaults when it is missing or unreadable so a
    /// damaged file never stops the launcher from starting.
    pub async fn get(state: &State) -> crate::Result<Self> {
        let _guard = FILE_LOCK.lock().await;
        Ok(Self::read(&Self::path(state)).await)
    }

    async fn read(path: &PathBuf) -> Self {
        match io::read(path).await {
            Ok(bytes) => serde_json::from_slice(&bytes).unwrap_or_else(|err| {
                tracing::warn!(
                    "Ignoring unreadable Kestrel settings at {}: {err}",
                    path.display()
                );
                Self::default()
            }),
            Err(_) => Self::default(),
        }
    }

    pub async fn set(self, state: &State) -> crate::Result<()> {
        let settings = self.validated()?;
        let _guard = FILE_LOCK.lock().await;
        let data = serde_json::to_vec_pretty(&settings)?;
        io::write(Self::path(state), data).await?;
        Ok(())
    }

    fn validated(mut self) -> crate::Result<Self> {
        if let Some(color) = &self.accent_color {
            let color = color.trim();
            let is_hex = color.len() == 7
                && color.starts_with('#')
                && color[1..].chars().all(|c| c.is_ascii_hexdigit());
            if !is_hex {
                return Err(crate::ErrorKind::InputError(format!(
                    "accent colour must look like #ff8800, not {color}"
                ))
                .into());
            }
            self.accent_color = Some(color.to_ascii_lowercase());
        }

        if !self.show_tray_icon {
            self.close_to_tray = false;
        }

        for preset in &mut self.presets {
            preset.name = preset.name.trim().to_string();
            if preset.name.is_empty() {
                return Err(crate::ErrorKind::InputError(
                    "every preset needs a name".to_string(),
                )
                .into());
            }
        }

        Ok(self)
    }
}

/// Refuses a launch while another instance is running, when the user turned off running
/// instances in parallel.
pub async fn check_parallel_launch(state: &State) -> crate::Result<()> {
    let settings = KestrelSettings::get(state).await?;
    if !settings.allow_parallel_instances
        && let Some(running) = state.process_manager.get_all().first()
    {
        return Err(crate::ErrorKind::LauncherError(format!(
            "{} is already running. Close it first, or turn on \"Run several instances at once\" in Settings.",
            running.instance_name
        ))
        .into());
    }
    Ok(())
}

/// Hides the launcher window once Minecraft has started, when "close on launch" is on.
///
/// The launcher keeps running in the background instead of quitting: on Windows a sandboxed
/// game is tied to the launcher process and would be killed with it.
#[cfg(feature = "tauri")]
pub async fn on_game_started(state: &State) -> crate::Result<()> {
    let settings = KestrelSettings::get(state).await?;
    if settings.close_on_launch
        && let Some(window) = crate::EventState::get_main_window().await?
    {
        window.hide()?;
    }
    Ok(())
}

/// Quits the launcher after the last game closes if it hid itself for that game and the user
/// has not reopened it. With the tray icon on, the launcher stays in the tray instead.
#[cfg(feature = "tauri")]
pub async fn on_game_exited(state: &State) -> crate::Result<()> {
    let settings = KestrelSettings::get(state).await?;
    if !settings.close_on_launch || !state.process_manager.get_all().is_empty()
    {
        return Ok(());
    }

    let Some(window) = crate::EventState::get_main_window().await? else {
        return Ok(());
    };
    if window.is_visible()? {
        return Ok(());
    }

    if settings.show_tray_icon {
        return Ok(());
    }

    tracing::info!(
        "Last game closed while hidden for close-on-launch; quitting"
    );
    if let Some(events) = crate::EventState::try_get() {
        events.app.exit(0);
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn missing_fields_use_defaults() {
        let settings: KestrelSettings =
            serde_json::from_str(r#"{"close_on_launch":true}"#).unwrap();
        assert!(settings.close_on_launch);
        assert!(settings.allow_parallel_instances);
        assert!(settings.presets.is_empty());
    }

    #[test]
    fn accent_color_is_validated_and_normalised() {
        let settings = KestrelSettings {
            accent_color: Some(" #FF8800 ".to_string()),
            ..Default::default()
        };
        assert_eq!(
            settings.validated().unwrap().accent_color.as_deref(),
            Some("#ff8800")
        );

        for bad in ["ff8800", "#ff880", "#gg8800", "red"] {
            let settings = KestrelSettings {
                accent_color: Some(bad.to_string()),
                ..Default::default()
            };
            assert!(settings.validated().is_err(), "{bad} should be rejected");
        }
    }

    #[test]
    fn close_to_tray_needs_tray_icon() {
        let settings = KestrelSettings {
            close_to_tray: true,
            show_tray_icon: false,
            ..Default::default()
        };
        assert!(!settings.validated().unwrap().close_to_tray);
    }

    #[test]
    fn game_priority_defaults_to_high_and_reads_old_files() {
        let old: KestrelSettings =
            serde_json::from_str(r#"{"curseforge_api_key":"x"}"#).unwrap();
        assert_eq!(old.game_priority, GamePriority::High);
        let set: KestrelSettings =
            serde_json::from_str(r#"{"game_priority":"above_normal"}"#)
                .unwrap();
        assert_eq!(set.game_priority, GamePriority::AboveNormal);
    }

    #[test]
    fn full_power_starts_off_even_after_the_first_version() {
        // v1.0.20 saved `full_power_while_playing: true` for everyone.
        let saved: KestrelSettings =
            serde_json::from_str(r#"{"full_power_while_playing":true}"#)
                .unwrap();
        assert!(!saved.max_power_mode);
        assert!(!KestrelSettings::default().max_power_mode);
    }
}
