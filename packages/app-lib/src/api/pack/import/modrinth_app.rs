//! Imports instances and settings from the Modrinth App.
//!
//! The Modrinth App keeps each instance in its own folder under `profiles`, and what Minecraft
//! version and mod loader it uses in its `app.db` database. Both its older (`profiles` table) and
//! newer (`instances` with content sets) layouts are read. The database is copied first and only
//! ever read, so the Modrinth App can stay open and nothing of it is changed.

use std::path::{Path, PathBuf};

use serde::Serialize;
use sqlx::{
    Row,
    sqlite::{SqliteConnectOptions, SqlitePool, SqlitePoolOptions},
};

use crate::{
    State,
    install::{InstallPhaseDetails, InstallProgressReporter},
    prelude::ModLoader,
    state::{AppliedContentSetPatch, EditInstance, InstanceInstallStage},
};

use super::{finish_import, recache_icon};

/// One instance found in the Modrinth App.
#[derive(Debug, Clone, Serialize)]
pub struct AppInstance {
    /// The folder name under `profiles`.
    pub folder: String,
    pub name: String,
    pub game_version: String,
    pub loader: String,
    pub loader_version: Option<String>,
    pub icon_path: Option<String>,
}

/// The Modrinth App's own settings that also make sense in Kestrel.
#[derive(Debug, Clone, Default, Serialize)]
pub struct AppSettings {
    pub memory_mb: Option<u32>,
    pub force_fullscreen: Option<bool>,
    pub resolution: Option<(u16, u16)>,
    pub extra_launch_args: Option<Vec<String>>,
    pub custom_env_vars: Option<Vec<(String, String)>>,
    pub hook_pre_launch: Option<String>,
    pub hook_wrapper: Option<String>,
    pub hook_post_exit: Option<String>,
    pub max_concurrent_downloads: Option<usize>,
    pub max_concurrent_writes: Option<usize>,
}

/// Where the Modrinth App keeps its data, if it is installed.
pub fn default_path() -> Option<PathBuf> {
    let data = dirs::data_dir()?;
    ["ModrinthApp", "com.modrinth.theseus"]
        .into_iter()
        .map(|name| data.join(name))
        .find(|path| path.join("app.db").exists())
}

/// A read-only copy of the Modrinth App's database, removed again when dropped.
struct DbCopy {
    dir: PathBuf,
    pool: SqlitePool,
}

impl DbCopy {
    async fn open(base: &Path) -> crate::Result<Self> {
        let source = base.join("app.db");
        if !source.exists() {
            return Err(crate::ErrorKind::InputError(
                "the Modrinth App's data was not found in that folder"
                    .to_string(),
            )
            .into());
        }
        let dir = std::env::temp_dir()
            .join(format!("kestrel-import-{}", uuid::Uuid::new_v4()));
        tokio::fs::create_dir_all(&dir).await?;
        // The write-ahead log holds the newest changes while the Modrinth App is open.
        for name in ["app.db", "app.db-wal", "app.db-shm"] {
            let from = base.join(name);
            if from.exists() {
                tokio::fs::copy(&from, dir.join(name)).await?;
            }
        }
        let options = SqliteConnectOptions::new()
            .filename(dir.join("app.db"))
            .read_only(true);
        let pool = SqlitePoolOptions::new()
            .max_connections(1)
            .connect_with(options)
            .await?;
        Ok(Self { dir, pool })
    }

    async fn close(self) {
        self.pool.close().await;
        let _ = tokio::fs::remove_dir_all(&self.dir).await;
    }

    async fn has_table(&self, name: &str) -> bool {
        sqlx::query(
            "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?",
        )
        .bind(name)
        .fetch_optional(&self.pool)
        .await
        .ok()
        .flatten()
        .is_some()
    }

    async fn instances(&self) -> crate::Result<Vec<AppInstance>> {
        let rows = if self.has_table("instance_content_sets").await {
            sqlx::query(
                "SELECT i.path AS path, i.name AS name, i.icon_path AS icon_path,
                        c.game_version AS game_version, c.loader AS loader,
                        c.loader_version AS loader_version
                 FROM instances i
                 JOIN instance_content_sets c ON c.id = COALESCE(
                     i.applied_content_set_id,
                     (SELECT id FROM instance_content_sets
                      WHERE instance_id = i.id ORDER BY modified DESC LIMIT 1))
                 ORDER BY COALESCE(i.last_played, i.modified) DESC",
            )
            .fetch_all(&self.pool)
            .await?
        } else if self.has_table("profiles").await {
            sqlx::query(
                "SELECT path, name, icon_path, game_version,
                        mod_loader AS loader, mod_loader_version AS loader_version
                 FROM profiles
                 ORDER BY COALESCE(last_played, modified) DESC",
            )
            .fetch_all(&self.pool)
            .await?
        } else {
            Vec::new()
        };
        Ok(rows
            .into_iter()
            .filter_map(|row| {
                Some(AppInstance {
                    folder: row.try_get::<String, _>("path").ok()?,
                    name: row.try_get::<String, _>("name").ok()?,
                    game_version: row
                        .try_get::<String, _>("game_version")
                        .ok()?,
                    loader: row
                        .try_get::<String, _>("loader")
                        .ok()?
                        .to_lowercase(),
                    loader_version: row
                        .try_get::<Option<String>, _>("loader_version")
                        .ok()
                        .flatten(),
                    icon_path: row
                        .try_get::<Option<String>, _>("icon_path")
                        .ok()
                        .flatten(),
                })
            })
            .collect())
    }

    /// One settings column as text, or None when this version of the app has no such column.
    async fn setting(&self, column: &str, as_json: bool) -> Option<String> {
        // Column names come only from the fixed list in `settings()`; check anyway.
        if !column.chars().all(|c| c.is_ascii_lowercase() || c == '_') {
            return None;
        }
        let expr = if as_json {
            format!("json({column})")
        } else {
            format!("CAST({column} AS TEXT)")
        };
        sqlx::query(sqlx::AssertSqlSafe(format!(
            "SELECT {expr} AS v FROM settings LIMIT 1"
        )))
        .fetch_optional(&self.pool)
        .await
        .ok()
        .flatten()
        .and_then(|row| row.try_get::<Option<String>, _>("v").ok().flatten())
    }

    async fn custom_dir(&self) -> Option<PathBuf> {
        self.setting("custom_dir", false)
            .await
            .filter(|dir| !dir.trim().is_empty())
            .map(PathBuf::from)
    }

    async fn settings(&self) -> AppSettings {
        let number =
            |v: Option<String>| v.and_then(|v| v.trim().parse::<i64>().ok());
        let flag = |v: Option<String>| number(v).map(|n| n != 0);
        let text = |v: Option<String>| v.filter(|v| !v.trim().is_empty());
        let width = number(self.setting("mc_game_resolution_x", false).await);
        let height = number(self.setting("mc_game_resolution_y", false).await);
        AppSettings {
            memory_mb: number(self.setting("mc_memory_max", false).await)
                .and_then(|n| u32::try_from(n).ok())
                .filter(|n| *n >= 512),
            force_fullscreen: flag(
                self.setting("mc_force_fullscreen", false).await,
            ),
            resolution: match (width, height) {
                (Some(w), Some(h)) if w > 0 && h > 0 => {
                    Some((w.min(16384) as u16, h.min(16384) as u16))
                }
                _ => None,
            },
            extra_launch_args: self
                .setting("extra_launch_args", true)
                .await
                .and_then(|v| serde_json::from_str(&v).ok()),
            custom_env_vars: self
                .setting("custom_env_vars", true)
                .await
                .and_then(|v| serde_json::from_str(&v).ok()),
            hook_pre_launch: text(self.setting("hook_pre_launch", false).await),
            hook_wrapper: text(self.setting("hook_wrapper", false).await),
            hook_post_exit: text(self.setting("hook_post_exit", false).await),
            max_concurrent_downloads: number(
                self.setting("max_concurrent_downloads", false).await,
            )
            .and_then(|n| usize::try_from(n).ok())
            .filter(|n| (1..=64).contains(n)),
            max_concurrent_writes: number(
                self.setting("max_concurrent_writes", false).await,
            )
            .and_then(|n| usize::try_from(n).ok())
            .filter(|n| (1..=64).contains(n)),
        }
    }
}

/// The folder the Modrinth App's instances are in: its own data folder, or the one the player
/// moved them to in its settings.
async fn profiles_dir(base: &Path, db: &DbCopy) -> PathBuf {
    db.custom_dir()
        .await
        .filter(|dir| dir.join("profiles").is_dir())
        .unwrap_or_else(|| base.to_path_buf())
        .join("profiles")
}

/// The folder of one Modrinth App instance, by its folder name.
pub async fn instance_dir(base: &Path, folder: &str) -> crate::Result<PathBuf> {
    let db = DbCopy::open(base).await?;
    let profiles = profiles_dir(base, &db).await;
    db.close().await;
    Ok(profiles.join(folder))
}

/// Every instance in the Modrinth App whose folder is still there.
pub async fn list(base: &Path) -> crate::Result<Vec<AppInstance>> {
    let db = DbCopy::open(base).await?;
    let profiles = profiles_dir(base, &db).await;
    let result = db.instances().await.map(|all| {
        all.into_iter()
            .filter(|instance| profiles.join(&instance.folder).is_dir())
            .collect()
    });
    db.close().await;
    result
}

/// The Modrinth App's settings that Kestrel also has.
pub async fn settings(base: &Path) -> crate::Result<AppSettings> {
    let db = DbCopy::open(base).await?;
    let settings = db.settings().await;
    db.close().await;
    Ok(settings)
}

pub async fn is_valid(base: &Path, folder: &str) -> bool {
    list(base)
        .await
        .is_ok_and(|all| all.iter().any(|instance| instance.folder == folder))
}

/// Copies one Modrinth App instance into the Kestrel instance `instance_id`: its Minecraft
/// version and loader, icon, and every file (mods, configs, options and keys, worlds, packs).
pub async fn import_modrinth_app(
    base: PathBuf,
    folder: String,
    instance_id: &str,
    reporter: InstallProgressReporter,
    details: InstallPhaseDetails,
) -> crate::Result<()> {
    let db = DbCopy::open(&base).await?;
    let profiles = profiles_dir(&base, &db).await;
    let found = db.instances().await;
    db.close().await;
    let app = found?
        .into_iter()
        .find(|instance| instance.folder == folder)
        .ok_or_else(|| {
            crate::ErrorKind::InputError(format!(
                "{folder} was not found in the Modrinth App"
            ))
        })?;
    let instance_folder = profiles.join(&app.folder);

    let icon = match &app.icon_path {
        Some(icon) if Path::new(icon).exists() => {
            recache_icon(PathBuf::from(icon)).await.ok().flatten()
        }
        _ => None,
    };

    let state = State::get().await?;
    let mod_loader = ModLoader::from_string(&app.loader);
    let loader_version = if mod_loader != ModLoader::Vanilla {
        crate::launcher::get_loader_version_from_profile(
            &app.game_version,
            mod_loader,
            app.loader_version.as_deref(),
            &state.directories,
        )
        .await?
    } else {
        None
    };

    crate::api::instance::edit(
        instance_id,
        EditInstance {
            install_stage: Some(InstanceInstallStage::PackInstalling),
            name: Some(app.name.clone()),
            icon_path: Some(icon.map(|x| x.to_string_lossy().to_string())),
            content_set_patch: Some(AppliedContentSetPatch {
                source_kind: None,
                game_version: Some(app.game_version.clone()),
                protocol_version: Some(None),
                loader: Some(mod_loader),
                loader_version: Some(loader_version.map(|x| x.id)),
            }),
            ..EditInstance::default()
        },
    )
    .await?;

    finish_import(instance_id, instance_folder, &state, reporter, details).await
}

#[cfg(test)]
mod tests {
    use super::*;

    /// An older Modrinth App, which kept instances in a `profiles` table.
    #[tokio::test]
    async fn kestrel_import_reads_the_older_profiles_layout() {
        let base = std::env::temp_dir()
            .join(format!("kestrel-modrinth-test-{}", uuid::Uuid::new_v4()));
        tokio::fs::create_dir_all(base.join("profiles/My Pack/mods"))
            .await
            .unwrap();
        let options = SqliteConnectOptions::new()
            .filename(base.join("app.db"))
            .create_if_missing(true);
        let pool = SqlitePool::connect_with(options).await.unwrap();
        for sql in [
            "CREATE TABLE profiles (path TEXT, name TEXT, icon_path TEXT, game_version TEXT,
                mod_loader TEXT, mod_loader_version TEXT, modified INTEGER, last_played INTEGER)",
            "INSERT INTO profiles VALUES ('My Pack', 'My Pack', NULL, '1.20.1', 'fabric', '0.16.9', 1, NULL)",
            "INSERT INTO profiles VALUES ('Gone', 'Gone', NULL, '1.20.1', 'vanilla', NULL, 1, NULL)",
            "CREATE TABLE settings (mc_memory_max INTEGER, mc_force_fullscreen INTEGER,
                mc_game_resolution_x INTEGER, mc_game_resolution_y INTEGER,
                extra_launch_args JSONB, custom_env_vars JSONB, hook_pre_launch TEXT,
                custom_dir TEXT)",
            "INSERT INTO settings VALUES (3072, 1, 1280, 720, jsonb('[\"-Xss2M\"]'),
                jsonb('[[\"A\",\"1\"]]'), '', NULL)",
        ] {
            sqlx::query(sqlx::AssertSqlSafe(sql)).execute(&pool).await.unwrap();
        }
        pool.close().await;

        let found = list(&base).await.unwrap();
        assert_eq!(
            found.len(),
            1,
            "instances whose folder is missing are left out"
        );
        assert_eq!(found[0].game_version, "1.20.1");
        assert_eq!(found[0].loader, "fabric");
        assert_eq!(found[0].loader_version.as_deref(), Some("0.16.9"));

        let settings = settings(&base).await.unwrap();
        assert_eq!(settings.memory_mb, Some(3072));
        assert_eq!(settings.force_fullscreen, Some(true));
        assert_eq!(settings.resolution, Some((1280, 720)));
        assert_eq!(
            settings.extra_launch_args,
            Some(vec!["-Xss2M".to_string()])
        );
        assert_eq!(
            settings.custom_env_vars,
            Some(vec![("A".to_string(), "1".to_string())])
        );
        assert_eq!(settings.hook_pre_launch, None);
        assert_eq!(
            settings.hook_post_exit, None,
            "missing columns are skipped"
        );

        let _ = tokio::fs::remove_dir_all(&base).await;
    }
}
