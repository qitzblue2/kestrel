//! Content published from the Kestrel admin app: sponsors, mod sets, featured servers, tips and
//! start-screen text. The launcher downloads one JSON file from GitHub, keeps the last good copy
//! so it still works offline, and hands it to the in-game menu before each launch.
//!
//! The file is data only. The interface checks its shape before showing anything, and the
//! in-game menu checks it again.

use crate::State;
use crate::util::io;
use std::path::{Path, PathBuf};
use std::sync::OnceLock;
use std::time::Duration;

const CACHE_FILE: &str = "kestrel_content.json";
const GAME_FILE: &str = "kestrel-menu-content.json";
const MAX_BYTES: usize = 1024 * 1024;

/// Where published content is read from: the kestrel-dist Worker (services/kestrel-dist), which
/// serves it from the KestrelLauncher repository. A test build can point elsewhere with
/// `KESTREL_CONTENT_URL`.
pub const DEFAULT_CONTENT_URL: &str =
    "https://kestrel-dist.bluebloks2.workers.dev/content.json";

static MENU_JAR_DIR: OnceLock<PathBuf> = OnceLock::new();

/// Tells the engine where the launcher keeps its bundled Kestrel Menu jars.
pub fn set_menu_jar_dir(dir: PathBuf) {
    let _ = MENU_JAR_DIR.set(dir);
}

pub fn content_url() -> String {
    std::env::var("KESTREL_CONTENT_URL")
        .ok()
        .filter(|url| {
            url.starts_with("https://") || url.starts_with("http://127.0.0.1")
        })
        .unwrap_or_else(|| DEFAULT_CONTENT_URL.to_string())
}

fn cache_path(state: &State) -> PathBuf {
    state.directories.settings_dir.join(CACHE_FILE)
}

/// The content as last downloaded, or `None` if there has never been any.
pub async fn cached(state: &State) -> Option<serde_json::Value> {
    let bytes = io::read(cache_path(state)).await.ok()?;
    serde_json::from_slice(&bytes).ok()
}

/// Downloads the newest content and keeps it. When the download fails, the last good copy is
/// returned instead, so the launcher looks the same offline.
pub async fn refresh(
    state: &State,
) -> crate::Result<Option<serde_json::Value>> {
    match download().await {
        Ok(value) => {
            let data = serde_json::to_vec_pretty(&value)?;
            io::write(cache_path(state), data).await?;
            Ok(Some(value))
        }
        Err(error) => {
            tracing::warn!("Could not download Kestrel content: {error}");
            Ok(cached(state).await)
        }
    }
}

async fn download() -> Result<serde_json::Value, String> {
    let client = reqwest::Client::builder()
        .timeout(Duration::from_secs(15))
        .user_agent("KestrelLauncher")
        .build()
        .map_err(|e| e.to_string())?;
    let response = client
        .get(content_url())
        .header("Cache-Control", "no-cache")
        .send()
        .await
        .map_err(|e| e.to_string())?;
    if !response.status().is_success() {
        return Err(format!("HTTP {}", response.status()));
    }
    let bytes = response.bytes().await.map_err(|e| e.to_string())?;
    if bytes.len() > MAX_BYTES {
        return Err("the content file is too large".into());
    }
    let value: serde_json::Value =
        serde_json::from_slice(&bytes).map_err(|e| e.to_string())?;
    if !value.is_object() {
        return Err("the content file is not a JSON object".into());
    }
    Ok(value)
}

/// Gets an instance ready just before the game starts: an instance that has Kestrel Menu gets
/// the jar that came with this launcher (so updating the launcher updates the menu) and the
/// newest content for the start screen and server list.
pub async fn prepare_launch(state: &State, instance_dir: &Path) {
    let mods = instance_dir.join("mods");
    let Ok(mut entries) = tokio::fs::read_dir(&mods).await else {
        return;
    };
    let mut has_menu = false;
    while let Ok(Some(entry)) = entries.next_entry().await {
        let name = entry.file_name().to_string_lossy().into_owned();
        if !(name.starts_with("kestrel-menu-") && name.ends_with(".jar")) {
            continue;
        }
        has_menu = true;
        if let Some(bundled) = MENU_JAR_DIR.get().map(|dir| dir.join(&name))
            && bundled.is_file()
            && !same_file_contents(&bundled, &entry.path()).await
        {
            if let Err(error) = tokio::fs::copy(&bundled, entry.path()).await {
                tracing::warn!("Could not update {name}: {error}");
            } else {
                tracing::info!(
                    "Updated {name} to the version bundled with the launcher"
                );
            }
        }
    }
    if !has_menu {
        return;
    }
    if let Some(mut content) = cached(state).await {
        // The menu counts sponsor views and clicks on the start screen only when the player allows it.
        let share = crate::state::kestrel_settings::KestrelSettings::get(state)
            .await
            .map(|settings| settings.share_sponsor_stats)
            .unwrap_or(false);
        if let Some(object) = content.as_object_mut() {
            object
                .insert("statsEnabled".into(), serde_json::Value::Bool(share));
        }
        let config = instance_dir.join("config");
        let Ok(data) = serde_json::to_vec_pretty(&content) else {
            return;
        };
        if let Err(error) = io::write(config.join(GAME_FILE), data).await {
            tracing::warn!(
                "Could not write Kestrel content for the game: {error}"
            );
        }
    }
}

async fn same_file_contents(a: &Path, b: &Path) -> bool {
    match (tokio::fs::read(a).await, tokio::fs::read(b).await) {
        (Ok(x), Ok(y)) => x == y,
        _ => false,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_safe_urls_override_the_default() {
        // SAFETY: tests in this module do not run in parallel with others reading this variable.
        unsafe {
            std::env::set_var("KESTREL_CONTENT_URL", "file:///etc/passwd")
        };
        assert_eq!(content_url(), DEFAULT_CONTENT_URL);
        unsafe {
            std::env::set_var(
                "KESTREL_CONTENT_URL",
                "http://127.0.0.1:9/c.json",
            )
        };
        assert_eq!(content_url(), "http://127.0.0.1:9/c.json");
        unsafe { std::env::remove_var("KESTREL_CONTENT_URL") };
    }
}

/// The statistics address from the published content: https only, without a trailing slash.
pub fn stats_url(content: &serde_json::Value) -> Option<String> {
    let url = content
        .get("statsUrl")?
        .as_str()?
        .trim()
        .trim_end_matches('/');
    let parsed = url::Url::parse(url).ok()?;
    if parsed.scheme() != "https"
        || parsed.host_str().is_none()
        || url.len() > 300
    {
        return None;
    }
    Some(url.to_string())
}

/// Whether an event is one the statistics service accepts.
pub fn valid_sponsor_event(sponsor: &str, event: &str, place: &str) -> bool {
    let id_ok = !sponsor.is_empty()
        && sponsor.len() <= 40
        && sponsor
            .chars()
            .all(|c| c.is_ascii_lowercase() || c.is_ascii_digit() || c == '-');
    id_ok
        && matches!(event, "view" | "click" | "join")
        && matches!(place, "home" | "sets" | "servers" | "start")
}

/// Counts one sponsor view, click or join, if the player allows it and the admin has set
/// up statistics. Never fails: a count that can't be sent is simply dropped.
pub async fn send_sponsor_event(
    state: &State,
    sponsor: &str,
    event: &str,
    place: &str,
) {
    if !valid_sponsor_event(sponsor, event, place) {
        return;
    }
    let allowed = crate::state::kestrel_settings::KestrelSettings::get(state)
        .await
        .map(|settings| settings.share_sponsor_stats)
        .unwrap_or(false);
    if !allowed {
        return;
    }
    let Some(url) = cached(state).await.as_ref().and_then(stats_url) else {
        return;
    };
    let body = serde_json::json!({ "sponsor": sponsor, "event": event, "place": place });
    let Ok(client) = reqwest::Client::builder()
        .timeout(Duration::from_secs(8))
        .user_agent("KestrelLauncher")
        .build()
    else {
        return;
    };
    if let Err(error) =
        client.post(format!("{url}/hit")).json(&body).send().await
    {
        tracing::debug!("Could not send a sponsor count: {error}");
    }
}

#[cfg(test)]
mod stats_tests {
    use super::*;

    #[test]
    fn kestrel_stats_url_is_https_only() {
        let ok = serde_json::json!({ "statsUrl": "https://stats.example.workers.dev/" });
        assert_eq!(
            stats_url(&ok).as_deref(),
            Some("https://stats.example.workers.dev")
        );
        for bad in ["http://x.dev", "javascript:alert(1)", "", "https://"] {
            assert_eq!(
                stats_url(&serde_json::json!({ "statsUrl": bad })),
                None
            );
        }
        assert_eq!(stats_url(&serde_json::json!({})), None);
    }

    #[test]
    fn kestrel_sponsor_events_are_checked() {
        assert!(valid_sponsor_event("forsaken-smp", "view", "home"));
        assert!(!valid_sponsor_event("Forsaken", "view", "home"));
        assert!(!valid_sponsor_event("x", "hover", "home"));
        assert!(!valid_sponsor_event("x", "view", "moon"));
        assert!(!valid_sponsor_event("", "view", "home"));
    }
}
