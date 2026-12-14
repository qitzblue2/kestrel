//! Folders Kestrel Launcher keeps for interface plugins and background images.
//!
//! Both live under `<settings dir>/kestrel/`, which the app's asset-protocol scope allows the
//! interface to read. Nothing here runs plugin code: it only lists folders and reads manifests.

use crate::State;
use serde::Serialize;
use std::path::{Path, PathBuf};

const ROOT: &str = "kestrel";
const PLUGINS: &str = "plugins";
const BACKGROUNDS: &str = "backgrounds";
const MANIFEST: &str = "manifest.json";
const MAX_MANIFEST_BYTES: u64 = 256 * 1024;
const MAX_BACKGROUND_BYTES: u64 = 40 * 1024 * 1024;
const BACKGROUND_EXTENSIONS: &[&str] =
    &["png", "jpg", "jpeg", "webp", "gif", "avif"];

/// A plugin folder and its manifest as found on disk. The interface checks the manifest.
#[derive(Serialize, Debug, Clone)]
pub struct InstalledPlugin {
    /// The folder name, which is also the plugin's id.
    pub id: String,
    pub folder: String,
    pub manifest: Option<serde_json::Value>,
    pub error: Option<String>,
}

fn fs_error(context: &str, error: impl std::fmt::Display) -> crate::Error {
    crate::ErrorKind::FSError(format!("{context}: {error}")).into()
}

pub fn plugins_dir(state: &State) -> PathBuf {
    state.directories.settings_dir.join(ROOT).join(PLUGINS)
}

pub fn backgrounds_dir(state: &State) -> PathBuf {
    state.directories.settings_dir.join(ROOT).join(BACKGROUNDS)
}

/// A plugin id is a folder name made of lowercase letters, digits, `-` and `_`.
pub fn is_valid_plugin_id(id: &str) -> bool {
    !id.is_empty()
        && id.len() <= 64
        && id.bytes().all(|b| {
            b.is_ascii_lowercase()
                || b.is_ascii_digit()
                || b == b'-'
                || b == b'_'
        })
}

/// Creates the plugins folder if needed and returns its path.
pub async fn ensure_plugins_dir(state: &State) -> crate::Result<PathBuf> {
    let dir = plugins_dir(state);
    tokio::fs::create_dir_all(&dir)
        .await
        .map_err(|e| fs_error("Could not create the plugins folder", e))?;
    Ok(dir)
}

async fn read_manifest(folder: &Path) -> Result<serde_json::Value, String> {
    let path = folder.join(MANIFEST);
    let meta = tokio::fs::symlink_metadata(&path)
        .await
        .map_err(|_| format!("{MANIFEST} is missing"))?;
    if !meta.is_file() {
        return Err(format!("{MANIFEST} is not a file"));
    }
    if meta.len() > MAX_MANIFEST_BYTES {
        return Err(format!("{MANIFEST} is larger than 256 KB"));
    }
    let bytes = tokio::fs::read(&path)
        .await
        .map_err(|e| format!("Could not read {MANIFEST}: {e}"))?;
    serde_json::from_slice(&bytes)
        .map_err(|e| format!("{MANIFEST} is not valid JSON: {e}"))
}

/// Lists every folder in the plugins folder with its manifest, sorted by id.
pub async fn list_plugins(
    state: &State,
) -> crate::Result<Vec<InstalledPlugin>> {
    let dir = ensure_plugins_dir(state).await?;
    let mut entries = tokio::fs::read_dir(&dir)
        .await
        .map_err(|e| fs_error("Could not read the plugins folder", e))?;
    let mut plugins = Vec::new();
    while let Some(entry) = entries
        .next_entry()
        .await
        .map_err(|e| fs_error("Could not read the plugins folder", e))?
    {
        // Symlinks are skipped so a plugin cannot point the asset scope at other files.
        let Ok(kind) = entry.file_type().await else {
            continue;
        };
        if !kind.is_dir() {
            continue;
        }
        let Some(id) = entry.file_name().to_str().map(str::to_owned) else {
            continue;
        };
        let folder = entry.path();
        let (manifest, error) = if !is_valid_plugin_id(&id) {
            (
                None,
                Some(
                    "Folder names may only use lowercase letters, digits, - and _".to_string(),
                ),
            )
        } else {
            match read_manifest(&folder).await {
                Ok(manifest) => (Some(manifest), None),
                Err(error) => (None, Some(error)),
            }
        };
        plugins.push(InstalledPlugin {
            id,
            folder: folder.to_string_lossy().into_owned(),
            manifest,
            error,
        });
        if plugins.len() >= 200 {
            break;
        }
    }
    plugins.sort_by(|a, b| a.id.cmp(&b.id));
    Ok(plugins)
}

/// Copies an image into the backgrounds folder and returns the copy's path. The copy is named
/// after a hash of its contents, so importing the same image twice reuses one file.
pub async fn import_background(
    state: &State,
    source: &Path,
) -> crate::Result<PathBuf> {
    let extension = source
        .extension()
        .and_then(|e| e.to_str())
        .map(str::to_ascii_lowercase)
        .filter(|e| BACKGROUND_EXTENSIONS.contains(&e.as_str()))
        .ok_or_else(|| {
            crate::Error::from(crate::ErrorKind::InputError(format!(
                "Choose a {} image",
                BACKGROUND_EXTENSIONS.join(", ")
            )))
        })?;
    let meta = tokio::fs::metadata(source)
        .await
        .map_err(|e| fs_error("Could not read the image", e))?;
    if !meta.is_file() {
        return Err(
            crate::ErrorKind::InputError("That is not a file".into()).into()
        );
    }
    if meta.len() > MAX_BACKGROUND_BYTES {
        return Err(crate::ErrorKind::InputError(
            "Choose an image smaller than 40 MB".into(),
        )
        .into());
    }
    let bytes = tokio::fs::read(source)
        .await
        .map_err(|e| fs_error("Could not read the image", e))?;
    let hash = sha1_smol::Sha1::from(&bytes).digest().to_string();
    let dir = backgrounds_dir(state);
    tokio::fs::create_dir_all(&dir)
        .await
        .map_err(|e| fs_error("Could not create the backgrounds folder", e))?;
    let target = dir.join(format!("{hash}.{extension}"));
    if tokio::fs::metadata(&target).await.is_err() {
        tokio::fs::write(&target, &bytes)
            .await
            .map_err(|e| fs_error("Could not save the image", e))?;
    }
    Ok(target)
}

#[cfg(test)]
mod tests {
    use super::is_valid_plugin_id;

    #[test]
    fn plugin_ids() {
        assert!(is_valid_plugin_id("cool-theme_2"));
        assert!(!is_valid_plugin_id(""));
        assert!(!is_valid_plugin_id("Cool"));
        assert!(!is_valid_plugin_id("../evil"));
        assert!(!is_valid_plugin_id("a.b"));
        assert!(!is_valid_plugin_id(&"a".repeat(65)));
    }
}
