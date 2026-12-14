//! Full power while playing: Windows switches to its "Best performance" power mode while a game
//! runs and goes back to what it was afterwards.
//!
//! Off by default. It helps when the processor is what holds the game back, but on laptops
//! that share one power and cooling budget between processor and graphics card, a processor
//! running at full boost leaves less for the graphics card and the game can lose frames.
//!
//! What was there before is written to a small file first, so a crash or a forced close of the
//! launcher still puts the user's own power mode back the next time it starts.

use crate::State;
use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use tokio::sync::Mutex;

const RESTORE_FILE: &str = "kestrel_power_restore.json";

/// Serializes switching, so two games starting at once do not both save the boosted mode as
/// "what to go back to".
static LOCK: Mutex<()> = Mutex::const_new(());

/// What the launcher changed and how to undo it.
#[derive(Serialize, Deserialize, Debug, Clone, PartialEq, Eq)]
#[serde(tag = "kind", rename_all = "snake_case")]
enum Restore {
    /// The Windows 10/11 power mode slider (an overlay on the Balanced plan).
    Overlay { guid: String },
    /// A classic power plan, on PCs that use those instead of the slider.
    Plan { guid: String },
}

/// Whether the computer runs on battery right now. Shown to the user before playing, because on
/// battery most laptops cut the graphics card's power whatever the settings say.
#[derive(Serialize, Deserialize, Debug, Clone, Copy, Default)]
pub struct PowerSource {
    /// The computer has a battery (it is a laptop or tablet).
    pub has_battery: bool,
    /// It is running on that battery, not plugged in.
    pub on_battery: bool,
    /// Charge left, 0 to 100, when known.
    pub battery_percent: Option<u8>,
}

fn restore_path(state: &State) -> PathBuf {
    state.directories.settings_dir.join(RESTORE_FILE)
}

/// Called when a game starts.
pub async fn on_game_started(state: &State) {
    let enabled = super::kestrel_settings::KestrelSettings::get(state)
        .await
        .map(|settings| settings.max_power_mode)
        .unwrap_or(false);
    if !enabled {
        return;
    }
    let _guard = LOCK.lock().await;
    let path = restore_path(state);
    if path.exists() {
        // Already boosted for another running game.
        return;
    }
    let Some(restore) = windows_power::boost() else {
        return;
    };
    match serde_json::to_vec(&restore) {
        Ok(data) => {
            if let Err(err) = crate::util::io::write(&path, data).await {
                // Without the file a crash could leave the boost on; undo it now instead.
                tracing::warn!(
                    "Could not save the power mode to restore, so not boosting: {err}"
                );
                windows_power::restore(&restore);
            } else {
                tracing::info!("Switched Windows to full power while playing");
            }
        }
        Err(err) => {
            tracing::warn!("Could not save the power mode to restore: {err}");
            windows_power::restore(&restore);
        }
    }
}

/// Called when a game exits: goes back to the user's power mode once no game is running.
pub async fn on_game_exited(state: &State) {
    if !state.process_manager.get_all().is_empty() {
        return;
    }
    restore_saved(state).await;
}

/// Called when the launcher starts: undoes a boost left behind by a crash or a forced close.
pub async fn recover(state: &State) {
    if state.process_manager.get_all().is_empty() {
        restore_saved(state).await;
    }
}

async fn restore_saved(state: &State) {
    let _guard = LOCK.lock().await;
    let path = restore_path(state);
    let Ok(data) = tokio::fs::read(&path).await else {
        return;
    };
    match serde_json::from_slice::<Restore>(&data) {
        Ok(restore) => {
            windows_power::restore(&restore);
            tracing::info!("Put the Windows power mode back");
        }
        Err(err) => {
            tracing::warn!("Ignoring an unreadable power restore file: {err}");
        }
    }
    if let Err(err) = tokio::fs::remove_file(&path).await {
        tracing::warn!("Could not remove the power restore file: {err}");
    }
}

/// Whether the computer is plugged in.
pub fn power_source() -> PowerSource {
    windows_power::power_source()
}

#[cfg(windows)]
mod windows_power {
    use super::{PowerSource, Restore};
    use std::ffi::c_void;

    #[repr(C)]
    #[derive(Clone, Copy, PartialEq, Eq, Default, Debug)]
    struct Guid {
        data1: u32,
        data2: u16,
        data3: u16,
        data4: [u8; 8],
    }

    impl Guid {
        fn parse(text: &str) -> Option<Self> {
            let hex: String = text.chars().filter(|c| *c != '-').collect();
            if hex.len() != 32 {
                return None;
            }
            let value = u128::from_str_radix(&hex, 16).ok()?;
            let bytes = value.to_be_bytes();
            let mut data4 = [0u8; 8];
            data4.copy_from_slice(&bytes[8..16]);
            Some(Self {
                data1: u32::from_be_bytes(bytes[0..4].try_into().ok()?),
                data2: u16::from_be_bytes(bytes[4..6].try_into().ok()?),
                data3: u16::from_be_bytes(bytes[6..8].try_into().ok()?),
                data4,
            })
        }

        fn text(&self) -> String {
            let d = self.data4;
            format!(
                "{:08x}-{:04x}-{:04x}-{:02x}{:02x}-{:02x}{:02x}{:02x}{:02x}{:02x}{:02x}",
                self.data1,
                self.data2,
                self.data3,
                d[0],
                d[1],
                d[2],
                d[3],
                d[4],
                d[5],
                d[6],
                d[7]
            )
        }
    }

    /// The power mode slider's "Best performance" position.
    const OVERLAY_BEST_PERFORMANCE: &str =
        "ded574b5-45a0-4f42-8737-46345c09c238";
    /// The classic "High performance" power plan.
    const PLAN_HIGH_PERFORMANCE: &str = "8c5e7fda-e8bf-4a96-9a85-a6e23a8c635c";
    /// The classic "Ultimate performance" power plan, if someone added it.
    const PLAN_ULTIMATE_PERFORMANCE: &str =
        "e9a42b02-d5df-448d-aa00-03f14749eb61";

    #[repr(C)]
    #[derive(Default)]
    struct SystemPowerStatus {
        ac_line_status: u8,
        battery_flag: u8,
        battery_life_percent: u8,
        system_status_flag: u8,
        battery_life_time: u32,
        battery_full_life_time: u32,
    }

    #[link(name = "powrprof")]
    unsafe extern "system" {
        fn PowerGetActiveScheme(
            root: *mut c_void,
            scheme: *mut *mut Guid,
        ) -> u32;
        fn PowerSetActiveScheme(root: *mut c_void, scheme: *const Guid) -> u32;
    }

    #[link(name = "kernel32")]
    unsafe extern "system" {
        fn GetSystemPowerStatus(status: *mut SystemPowerStatus) -> i32;
        fn LocalFree(memory: *mut c_void) -> *mut c_void;
        fn LoadLibraryW(name: *const u16) -> *mut c_void;
        fn GetProcAddress(module: *mut c_void, name: *const u8) -> *mut c_void;
    }

    type GetOverlay = unsafe extern "system" fn(*mut Guid) -> u32;
    type SetOverlay = unsafe extern "system" fn(*const Guid) -> u32;

    /// The power mode slider's functions. Windows' own Settings app uses them and they exist
    /// since Windows 10 version 1709, but they are not in the SDK's import library, so they are
    /// looked up at run time (and are simply missing on older Windows).
    fn overlay_functions() -> Option<(GetOverlay, SetOverlay)> {
        static FUNCTIONS: std::sync::OnceLock<
            Option<(GetOverlay, SetOverlay)>,
        > = std::sync::OnceLock::new();
        *FUNCTIONS.get_or_init(|| {
            let name: Vec<u16> =
                "powrprof.dll".encode_utf16().chain([0]).collect();
            // SAFETY: powrprof.dll is a system library that stays loaded; the names are
            // NUL-terminated, and the signatures match the functions' documented use.
            unsafe {
                let module = LoadLibraryW(name.as_ptr());
                if module.is_null() {
                    return None;
                }
                let get = GetProcAddress(
                    module,
                    c"PowerGetEffectiveOverlayScheme".as_ptr().cast(),
                );
                let set = GetProcAddress(
                    module,
                    c"PowerSetActiveOverlayScheme".as_ptr().cast(),
                );
                if get.is_null() || set.is_null() {
                    return None;
                }
                Some((
                    std::mem::transmute::<*mut c_void, GetOverlay>(get),
                    std::mem::transmute::<*mut c_void, SetOverlay>(set),
                ))
            }
        })
    }

    fn current_overlay() -> Option<Guid> {
        let (get, _) = overlay_functions()?;
        let mut guid = Guid::default();
        // SAFETY: writes one GUID into the value we pass.
        let result = unsafe { get(&raw mut guid) };
        (result == 0).then_some(guid)
    }

    fn set_overlay(guid: &Guid) -> bool {
        let Some((_, set)) = overlay_functions() else {
            return false;
        };
        // SAFETY: only reads the GUID we pass.
        unsafe { set(guid) == 0 }
    }

    fn current_plan() -> Option<Guid> {
        let mut out: *mut Guid = std::ptr::null_mut();
        // SAFETY: Windows allocates the GUID; we copy it and free it with LocalFree.
        unsafe {
            if PowerGetActiveScheme(std::ptr::null_mut(), &raw mut out) != 0
                || out.is_null()
            {
                return None;
            }
            let guid = *out;
            LocalFree(out.cast());
            Some(guid)
        }
    }

    fn set_plan(guid: &Guid) -> bool {
        // SAFETY: only reads the GUID we pass.
        unsafe { PowerSetActiveScheme(std::ptr::null_mut(), guid) == 0 }
    }

    /// Switches to full power. Returns how to undo it, or `None` when nothing was changed
    /// (already at full power, or this PC does not allow it).
    pub fn boost() -> Option<Restore> {
        let best = Guid::parse(OVERLAY_BEST_PERFORMANCE)?;
        // Windows 10/11 with the power mode slider (nearly every laptop).
        if let Some(before) = current_overlay() {
            if before == best {
                return None;
            }
            if set_overlay(&best) && current_overlay() == Some(best) {
                return Some(Restore::Overlay {
                    guid: before.text(),
                });
            }
        }
        // PCs that use classic power plans instead.
        let before = current_plan()?;
        for plan in [PLAN_ULTIMATE_PERFORMANCE, PLAN_HIGH_PERFORMANCE] {
            let Some(plan) = Guid::parse(plan) else {
                continue;
            };
            if before == plan {
                return None;
            }
            if set_plan(&plan) {
                return Some(Restore::Plan {
                    guid: before.text(),
                });
            }
        }
        None
    }

    pub fn restore(restore: &Restore) {
        let (guid, ok) = match restore {
            Restore::Overlay { guid } => {
                (guid, Guid::parse(guid).is_some_and(|g| set_overlay(&g)))
            }
            Restore::Plan { guid } => {
                (guid, Guid::parse(guid).is_some_and(|g| set_plan(&g)))
            }
        };
        if !ok {
            tracing::warn!("Could not put the Windows power mode {guid} back");
        }
    }

    pub fn power_source() -> PowerSource {
        let mut status = SystemPowerStatus::default();
        // SAFETY: fills in the struct we pass.
        if unsafe { GetSystemPowerStatus(&raw mut status) } == 0 {
            return PowerSource::default();
        }
        // 128 means "no system battery"; 255 means unknown.
        let has_battery =
            status.battery_flag != 128 && status.battery_flag != 255;
        PowerSource {
            has_battery,
            on_battery: has_battery && status.ac_line_status == 0,
            battery_percent: (has_battery
                && status.battery_life_percent <= 100)
                .then_some(status.battery_life_percent),
        }
    }

    #[cfg(test)]
    mod tests {
        use super::Guid;

        #[test]
        fn guid_text_round_trips() {
            let text = "ded574b5-45a0-4f42-8737-46345c09c238";
            assert_eq!(Guid::parse(text).unwrap().text(), text);
        }
    }
}

#[cfg(not(windows))]
mod windows_power {
    use super::{PowerSource, Restore};

    pub fn boost() -> Option<Restore> {
        None
    }

    pub fn restore(_restore: &Restore) {}

    pub fn power_source() -> PowerSource {
        PowerSource::default()
    }
}
