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

/// Sets up a freshly started game process: low priority while it loads, then the priority chosen
/// in the settings, and no power throttling. Failing to do so is only logged: the game still runs.
///
/// Loading keeps every processor core busy. At a raised priority that leaves nothing for Windows
/// itself, and the whole computer freezes until the game is up.
///
/// `is_java` is false when a wrapper command was started instead of the game. A wrapper's low
/// priority would be inherited by the game and never raised again, so it skips the loading step.
pub async fn apply_game_priority(
    state: &State,
    pid: Option<u32>,
    is_java: bool,
) {
    let Some(pid) = pid else { return };
    let settings = KestrelSettings::get(state).await.unwrap_or_default();
    game_process::set_up(
        pid,
        settings.game_priority,
        settings.no_power_throttling,
        is_java,
    );
}

/// Decides when a starting game has finished loading, from one sample a second.
#[cfg(any(windows, test))]
#[derive(Default)]
struct LoadWatch {
    seconds: u32,
    seconds_with_window: u32,
    calm_seconds: u32,
}

#[cfg(any(windows, test))]
impl LoadWatch {
    /// Share of the whole processor above which the game still counts as loading.
    const BUSY_SHARE: f64 = 0.6;
    /// Quiet spells between loading steps are shorter than this.
    const CALM_SECONDS: u32 = 8;
    /// A slow computer may stay busy even in the menu, so stop waiting at some point.
    const MAX_SECONDS_WITH_WINDOW: u32 = 90;
    const MAX_SECONDS: u32 = 300;

    /// Takes the next sample and returns whether loading is over.
    fn finished(&mut self, has_window: bool, cpu_share: f64) -> bool {
        self.seconds += 1;
        if has_window {
            self.seconds_with_window += 1;
        }
        if has_window && cpu_share < Self::BUSY_SHARE {
            self.calm_seconds += 1;
        } else {
            self.calm_seconds = 0;
        }
        self.calm_seconds >= Self::CALM_SECONDS
            || self.seconds_with_window >= Self::MAX_SECONDS_WITH_WINDOW
            || self.seconds >= Self::MAX_SECONDS
    }
}

#[cfg(test)]
mod load_watch_tests {
    use super::LoadWatch;

    fn seconds_until_finished(sample: impl Fn(u32) -> (bool, f64)) -> u32 {
        let mut watch = LoadWatch::default();
        (1..)
            .find(|second| {
                let (has_window, cpu_share) = sample(*second);
                watch.finished(has_window, cpu_share)
            })
            .unwrap()
    }

    #[test]
    fn kestrel_waits_for_the_window_and_the_loading_rush() {
        // Window after 10 seconds, busy until second 25.
        assert_eq!(
            seconds_until_finished(|s| (
                s > 10,
                if s <= 25 { 0.95 } else { 0.2 }
            )),
            33
        );
    }

    #[test]
    fn kestrel_ignores_short_pauses_while_loading() {
        // A five second pause at second 12 does not count as loaded.
        assert_eq!(
            seconds_until_finished(|s| {
                let pause = (12..17).contains(&s);
                (true, if s <= 30 && !pause { 0.9 } else { 0.2 })
            }),
            38
        );
    }

    #[test]
    fn kestrel_stops_waiting_eventually() {
        assert_eq!(seconds_until_finished(|s| (s > 10, 1.0)), 100);
        assert_eq!(seconds_until_finished(|_| (false, 0.1)), 300);
    }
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
mod game_process {
    use super::{GamePriority, LoadWatch};
    use std::time::{Duration, Instant};
    use windows::Win32::Foundation::{
        CloseHandle, FILETIME, HANDLE, HWND, LPARAM, WAIT_TIMEOUT,
    };
    use windows::Win32::System::Threading::{
        ABOVE_NORMAL_PRIORITY_CLASS, BELOW_NORMAL_PRIORITY_CLASS,
        GetProcessTimes, HIGH_PRIORITY_CLASS, NORMAL_PRIORITY_CLASS,
        OpenProcess, PROCESS_CREATION_FLAGS,
        PROCESS_POWER_THROTTLING_CURRENT_VERSION,
        PROCESS_POWER_THROTTLING_EXECUTION_SPEED,
        PROCESS_POWER_THROTTLING_IGNORE_TIMER_RESOLUTION,
        PROCESS_POWER_THROTTLING_STATE, PROCESS_QUERY_LIMITED_INFORMATION,
        PROCESS_SET_INFORMATION, PROCESS_SYNCHRONIZE, ProcessPowerThrottling,
        SetPriorityClass, SetProcessInformation, WaitForSingleObject,
    };
    use windows::Win32::UI::WindowsAndMessaging::{
        EnumWindows, GetWindowThreadProcessId, IsWindowVisible,
    };
    use windows::core::BOOL;

    /// An open handle to the game. Holding it also keeps Windows from reusing the process id.
    struct Game {
        handle: HANDLE,
        pid: u32,
    }

    // SAFETY: a process handle may be used from any thread.
    unsafe impl Send for Game {}

    impl Drop for Game {
        fn drop(&mut self) {
            // SAFETY: the handle is owned by this value and closed only here.
            let _ = unsafe { CloseHandle(self.handle) };
        }
    }

    pub fn set_up(
        pid: u32,
        priority: GamePriority,
        no_throttling: bool,
        is_java: bool,
    ) {
        let access = PROCESS_SET_INFORMATION
            | PROCESS_QUERY_LIMITED_INFORMATION
            | PROCESS_SYNCHRONIZE;
        // SAFETY: returns an owned handle, which `Game` closes.
        let game = match unsafe { OpenProcess(access, false, pid) } {
            Ok(handle) => Game { handle, pid },
            Err(err) => {
                tracing::warn!(
                    "Could not open the game process to set its priority: {err}"
                );
                return;
            }
        };
        if no_throttling {
            game.stop_throttling();
        }
        let class = match priority {
            GamePriority::Normal => NORMAL_PRIORITY_CLASS,
            GamePriority::AboveNormal => ABOVE_NORMAL_PRIORITY_CLASS,
            GamePriority::High => HIGH_PRIORITY_CLASS,
        };
        if !is_java {
            game.set_priority(class);
            return;
        }
        game.set_priority(BELOW_NORMAL_PRIORITY_CLASS);
        // If the thread cannot start, the game keeps running at the low priority.
        if let Err(err) = std::thread::Builder::new()
            .name("game-priority".to_string())
            .spawn(move || game.raise_when_loaded(class))
        {
            tracing::warn!("Could not watch the game while it loads: {err}");
        }
    }

    impl Game {
        fn set_priority(&self, class: PROCESS_CREATION_FLAGS) {
            // SAFETY: the handle is open for as long as `self` lives.
            if let Err(err) = unsafe { SetPriorityClass(self.handle, class) } {
                tracing::warn!("Could not set the game's priority: {err}");
            }
        }

        fn stop_throttling(&self) {
            // Control both kinds of throttling and switch them off: full speed, and the
            // game's timer requests are honoured even when minimised.
            let throttling = PROCESS_POWER_THROTTLING_STATE {
                Version: PROCESS_POWER_THROTTLING_CURRENT_VERSION,
                ControlMask: PROCESS_POWER_THROTTLING_EXECUTION_SPEED
                    | PROCESS_POWER_THROTTLING_IGNORE_TIMER_RESOLUTION,
                StateMask: 0,
            };
            // SAFETY: the pointer and size describe `throttling`, which outlives the call.
            if let Err(err) = unsafe {
                SetProcessInformation(
                    self.handle,
                    ProcessPowerThrottling,
                    std::ptr::from_ref(&throttling).cast(),
                    size_of::<PROCESS_POWER_THROTTLING_STATE>() as u32,
                )
            } {
                tracing::warn!(
                    "Could not turn off power throttling for the game: {err}"
                );
            }
        }

        fn raise_when_loaded(self, class: PROCESS_CREATION_FLAGS) {
            let cores = std::thread::available_parallelism()
                .map_or(1.0, |cores| cores.get() as f64);
            let mut watch = LoadWatch::default();
            let mut last_time = Instant::now();
            let mut last_cpu = self.cpu_time().unwrap_or_default();
            // Waits a second at a time, and stops as soon as the game exits.
            // SAFETY: the handle is open for as long as `self` lives.
            while unsafe { WaitForSingleObject(self.handle, 1000) }
                == WAIT_TIMEOUT
            {
                let now = Instant::now();
                let cpu = self.cpu_time().unwrap_or(last_cpu);
                let share = cpu.saturating_sub(last_cpu).as_secs_f64()
                    / (now - last_time).as_secs_f64()
                    / cores;
                last_time = now;
                last_cpu = cpu;
                if watch.finished(self.has_window(), share) {
                    self.set_priority(class);
                    tracing::info!(
                        "Game finished loading, switched it to its chosen priority"
                    );
                    return;
                }
            }
        }

        /// Processor time used so far, added up over all cores.
        fn cpu_time(&self) -> Option<Duration> {
            let [mut created, mut exited, mut kernel, mut user] =
                [FILETIME::default(); 4];
            // SAFETY: all pointers are to live local values.
            unsafe {
                GetProcessTimes(
                    self.handle,
                    &raw mut created,
                    &raw mut exited,
                    &raw mut kernel,
                    &raw mut user,
                )
            }
            .ok()?;
            // FILETIME counts steps of 100 nanoseconds.
            let steps = |time: FILETIME| {
                (u64::from(time.dwHighDateTime) << 32)
                    | u64::from(time.dwLowDateTime)
            };
            Some(Duration::from_nanos((steps(kernel) + steps(user)) * 100))
        }

        fn has_window(&self) -> bool {
            struct Search {
                pid: u32,
                found: bool,
            }
            unsafe extern "system" fn check(
                window: HWND,
                search: LPARAM,
            ) -> BOOL {
                // SAFETY: `search` is the `Search` passed to EnumWindows below, which only
                // calls this while it runs.
                let search = unsafe { &mut *(search.0 as *mut Search) };
                let mut pid = 0;
                // SAFETY: `pid` is a live local value.
                let visible = unsafe {
                    GetWindowThreadProcessId(window, Some(&raw mut pid));
                    pid == search.pid && IsWindowVisible(window).as_bool()
                };
                search.found |= visible;
                (!search.found).into()
            }
            let mut search = Search {
                pid: self.pid,
                found: false,
            };
            // Stopping early is reported as an error, so only `found` matters.
            // SAFETY: `search` outlives the call.
            let _ = unsafe {
                EnumWindows(Some(check), LPARAM(&raw mut search as isize))
            };
            search.found
        }
    }
}

#[cfg(not(windows))]
mod game_process {
    use super::GamePriority;

    pub fn set_up(
        _pid: u32,
        _priority: GamePriority,
        _no_throttling: bool,
        _is_java: bool,
    ) {
    }
}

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
