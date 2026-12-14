//! Finds the mod behind a crash by switching off half of the suspects each round, the way
//! OneLauncher's bisect does. A mod that requires a switched-off mod is switched off with it, so
//! a missing dependency never causes a different crash that misleads the search.

use crate::State;
use crate::state::{CachedEntry, DependencyType, ProjectType};
use crate::util::io;
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, BTreeSet, HashMap};
use std::path::PathBuf;

const DIR_NAME: &str = "kestrel-bisect";

/// A bisect in progress, saved so it survives restarting the launcher.
#[derive(Serialize, Deserialize, Debug, Clone, PartialEq, Eq)]
pub struct BisectSession {
    pub instance_id: String,
    /// Mods that were enabled when the search began, by their enabled path such as `mods/a.jar`.
    pub original_enabled: Vec<String>,
    /// Mods that may still be the cause.
    pub suspects: Vec<String>,
    /// Mods switched off for the round being tested.
    pub disabled: Vec<String>,
    /// For each mod, the mods it requires.
    pub requires: BTreeMap<String, Vec<String>>,
    /// Display names by path.
    pub names: BTreeMap<String, String>,
    pub round: u32,
    /// Set once a single suspect is left.
    pub culprit: Option<String>,
    /// Set when dependencies tie the remaining suspects together so they can't be split.
    pub stuck: bool,
}

#[derive(Serialize, Deserialize, Debug, Clone, PartialEq, Eq)]
pub struct BisectMod {
    pub path: String,
    pub name: String,
}

/// What the UI shows about a bisect.
#[derive(Serialize, Deserialize, Debug, Clone, PartialEq, Eq)]
pub struct BisectStatus {
    pub round: u32,
    pub total_mods: usize,
    pub suspects: Vec<BisectMod>,
    pub disabled: Vec<BisectMod>,
    pub culprit: Option<BisectMod>,
    pub stuck: bool,
    /// Rounds still needed in the best case.
    pub rounds_left: u32,
}

impl BisectSession {
    /// Starts a search over `enabled`, or returns `None` when there are fewer than two mods.
    pub fn new(
        instance_id: String,
        enabled: Vec<String>,
        requires: BTreeMap<String, Vec<String>>,
        names: BTreeMap<String, String>,
    ) -> Option<Self> {
        if enabled.len() < 2 {
            return None;
        }
        let mut session = Self {
            instance_id,
            original_enabled: enabled.clone(),
            suspects: enabled,
            disabled: Vec::new(),
            requires,
            names,
            round: 0,
            culprit: None,
            stuck: false,
        };
        session.plan_next_round();
        Some(session)
    }

    /// Mods that transitively require any mod in `off`, including `off` itself.
    fn with_dependents(&self, off: &BTreeSet<String>) -> BTreeSet<String> {
        let mut result = off.clone();
        loop {
            let before = result.len();
            for mod_path in &self.original_enabled {
                if result.contains(mod_path) {
                    continue;
                }
                let needs_disabled =
                    self.requires.get(mod_path).is_some_and(|deps| {
                        deps.iter().any(|d| result.contains(d))
                    });
                if needs_disabled {
                    result.insert(mod_path.clone());
                }
            }
            if result.len() == before {
                return result;
            }
        }
    }

    /// Picks the mods to switch off: about half the suspects plus whatever depends on them,
    /// leaving at least one suspect on and one off.
    fn split(&self) -> Option<BTreeSet<String>> {
        let suspects = &self.suspects;
        let half = suspects.len() / 2;
        let mut candidates: Vec<BTreeSet<String>> = vec![
            suspects[half..].iter().cloned().collect(),
            suspects[..half].iter().cloned().collect(),
        ];
        candidates.extend(suspects.iter().map(|s| BTreeSet::from([s.clone()])));

        let suspect_set: BTreeSet<&String> = suspects.iter().collect();
        let mut best: Option<(usize, BTreeSet<String>)> = None;
        for start in candidates {
            let off = self.with_dependents(&start);
            let suspects_off =
                off.iter().filter(|m| suspect_set.contains(m)).count();
            if suspects_off == 0 || suspects_off == suspects.len() {
                continue;
            }
            let imbalance =
                suspects_off.abs_diff(suspects.len() - suspects_off);
            if best.as_ref().is_none_or(|(b, _)| imbalance < *b) {
                best = Some((imbalance, off));
            }
        }
        best.map(|(_, off)| off)
    }

    fn plan_next_round(&mut self) {
        self.disabled.clear();
        if self.suspects.len() == 1 {
            self.culprit = self.suspects.first().cloned();
            return;
        }
        match self.split() {
            Some(off) => {
                self.round += 1;
                self.disabled = self
                    .original_enabled
                    .iter()
                    .filter(|m| off.contains(*m))
                    .cloned()
                    .collect();
            }
            None => self.stuck = true,
        }
    }

    /// Narrows the suspects after the user tested the current round.
    pub fn answer(&mut self, still_broken: bool) {
        if self.finished() {
            return;
        }
        let off: BTreeSet<&String> = self.disabled.iter().collect();
        self.suspects.retain(|m| off.contains(m) != still_broken);
        self.plan_next_round();
    }

    pub fn finished(&self) -> bool {
        self.culprit.is_some() || self.stuck
    }

    fn named(&self, path: &str) -> BisectMod {
        BisectMod {
            path: path.to_string(),
            name: self
                .names
                .get(path)
                .cloned()
                .unwrap_or_else(|| file_stem(path)),
        }
    }

    pub fn status(&self) -> BisectStatus {
        BisectStatus {
            round: self.round,
            total_mods: self.original_enabled.len(),
            suspects: self.suspects.iter().map(|m| self.named(m)).collect(),
            disabled: self.disabled.iter().map(|m| self.named(m)).collect(),
            culprit: self.culprit.as_deref().map(|m| self.named(m)),
            stuck: self.stuck,
            rounds_left: if self.finished() {
                0
            } else {
                usize::BITS - (self.suspects.len() - 1).leading_zeros()
            },
        }
    }

    fn path(state: &State, instance_id: &str) -> PathBuf {
        let safe: String = instance_id
            .chars()
            .map(|c| {
                if c.is_ascii_alphanumeric() || c == '-' || c == '_' {
                    c
                } else {
                    '_'
                }
            })
            .collect();
        state
            .directories
            .settings_dir
            .join(DIR_NAME)
            .join(format!("{safe}.json"))
    }

    pub async fn load(
        state: &State,
        instance_id: &str,
    ) -> crate::Result<Option<Self>> {
        match io::read(Self::path(state, instance_id)).await {
            Ok(bytes) => Ok(serde_json::from_slice(&bytes).ok()),
            Err(_) => Ok(None),
        }
    }

    pub async fn save(&self, state: &State) -> crate::Result<()> {
        let path = Self::path(state, &self.instance_id);
        if let Some(parent) = path.parent() {
            io::create_dir_all(parent).await?;
        }
        io::write(path, serde_json::to_vec_pretty(self)?).await?;
        Ok(())
    }

    pub async fn delete(state: &State, instance_id: &str) -> crate::Result<()> {
        let path = Self::path(state, instance_id);
        if path.exists() {
            io::remove_file(path).await?;
        }
        Ok(())
    }
}

fn file_stem(path: &str) -> String {
    path.rsplit('/')
        .next()
        .unwrap_or(path)
        .trim_end_matches(".jar")
        .to_string()
}

fn ensure_not_running(state: &State, instance_id: &str) -> crate::Result<()> {
    if state
        .process_manager
        .get_all()
        .iter()
        .any(|p| p.instance_id == instance_id)
    {
        return Err(crate::ErrorKind::InputError(
            "Close Minecraft first: mods can't be switched on or off while the instance is running."
                .to_string(),
        )
        .into());
    }
    Ok(())
}

/// Switches every mod to the state the session expects for the current round.
async fn apply_round(session: &BisectSession) -> crate::Result<()> {
    let off: BTreeSet<&String> = session.disabled.iter().collect();
    for mod_path in &session.original_enabled {
        crate::api::instance::toggle_disable_project(
            &session.instance_id,
            mod_path,
            Some(!off.contains(mod_path)),
        )
        .await?;
    }
    Ok(())
}

/// Reads the instance's enabled mods with their names and required dependencies.
async fn enabled_mods(
    state: &State,
    instance_id: &str,
) -> crate::Result<(
    Vec<String>,
    BTreeMap<String, Vec<String>>,
    BTreeMap<String, String>,
)> {
    let items =
        crate::api::instance::get_content_items(instance_id, None).await?;

    let mods: Vec<_> = items
        .into_iter()
        .filter(|item| item.enabled && item.project_type == ProjectType::Mod)
        .collect();

    let mut enabled = Vec::new();
    let mut names = BTreeMap::new();
    let mut path_by_project = HashMap::new();
    let mut version_by_path = HashMap::new();
    for item in &mods {
        let path = item.file_path.trim_end_matches(".disabled").to_string();
        let name = item
            .project
            .as_ref()
            .map(|p| p.title.clone())
            .or_else(|| {
                item.embedded_metadata.as_ref().and_then(|m| m.name.clone())
            })
            .unwrap_or_else(|| file_stem(&path));
        names.insert(path.clone(), name);
        if let Some(project) = &item.project {
            path_by_project.insert(project.id.clone(), path.clone());
        }
        if let Some(version) = &item.version {
            version_by_path.insert(path.clone(), version.id.clone());
        }
        enabled.push(path);
    }
    enabled.sort();

    let version_ids: Vec<&str> =
        version_by_path.values().map(String::as_str).collect();
    let versions = if version_ids.is_empty() {
        Vec::new()
    } else {
        CachedEntry::get_version_many(
            &version_ids,
            None,
            &state.pool,
            &state.api_semaphore,
        )
        .await
        .unwrap_or_else(|error| {
            tracing::warn!("Bisect continues without dependency data: {error}");
            Vec::new()
        })
    };
    let versions: HashMap<&str, _> =
        versions.iter().map(|v| (v.id.as_str(), v)).collect();

    let mut requires = BTreeMap::new();
    for (path, version_id) in &version_by_path {
        let Some(version) = versions.get(version_id.as_str()) else {
            continue;
        };
        let deps: Vec<String> = version
            .dependencies
            .iter()
            .filter(|d| matches!(d.dependency_type, DependencyType::Required))
            .filter_map(|d| d.project_id.as_ref())
            .filter_map(|id| path_by_project.get(id))
            .filter(|dep| *dep != path)
            .cloned()
            .collect();
        if !deps.is_empty() {
            requires.insert(path.clone(), deps);
        }
    }

    Ok((enabled, requires, names))
}

pub async fn status(
    state: &State,
    instance_id: &str,
) -> crate::Result<Option<BisectStatus>> {
    Ok(BisectSession::load(state, instance_id)
        .await?
        .map(|s| s.status()))
}

pub async fn start(
    state: &State,
    instance_id: &str,
) -> crate::Result<BisectStatus> {
    ensure_not_running(state, instance_id)?;
    if BisectSession::load(state, instance_id).await?.is_some() {
        return Err(crate::ErrorKind::InputError(
            "A mod search is already running for this instance.".to_string(),
        )
        .into());
    }

    let (enabled, requires, names) = enabled_mods(state, instance_id).await?;
    let session =
        BisectSession::new(instance_id.to_string(), enabled, requires, names)
            .ok_or_else(|| {
            crate::ErrorKind::InputError(
                "Finding a broken mod needs at least two enabled mods."
                    .to_string(),
            )
        })?;
    session.save(state).await?;
    apply_round(&session).await?;
    Ok(session.status())
}

pub async fn answer(
    state: &State,
    instance_id: &str,
    still_broken: bool,
) -> crate::Result<BisectStatus> {
    ensure_not_running(state, instance_id)?;
    let mut session = BisectSession::load(state, instance_id)
        .await?
        .ok_or_else(|| {
            crate::ErrorKind::InputError(
                "No mod search is running for this instance.".to_string(),
            )
        })?;
    session.answer(still_broken);
    session.save(state).await?;
    if !session.finished() {
        apply_round(&session).await?;
    }
    Ok(session.status())
}

/// Ends the search and switches every mod back on, optionally leaving the found mod off.
pub async fn stop(
    state: &State,
    instance_id: &str,
    keep_culprit_disabled: bool,
) -> crate::Result<()> {
    ensure_not_running(state, instance_id)?;
    let Some(session) = BisectSession::load(state, instance_id).await? else {
        return Ok(());
    };

    let mut failed = Vec::new();
    for mod_path in &session.original_enabled {
        let enable = !(keep_culprit_disabled
            && session.culprit.as_deref() == Some(mod_path.as_str()));
        if let Err(error) = crate::api::instance::toggle_disable_project(
            instance_id,
            mod_path,
            Some(enable),
        )
        .await
        {
            tracing::warn!("Bisect could not restore {mod_path}: {error}");
            failed.push(session.named(mod_path).name);
        }
    }

    BisectSession::delete(state, instance_id).await?;

    if failed.is_empty() {
        Ok(())
    } else {
        Err(crate::ErrorKind::InputError(format!(
            "The search ended, but these mods could not be switched back on and may have been removed: {}",
            failed.join(", ")
        ))
        .into())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn mods(n: usize) -> Vec<String> {
        (0..n).map(|i| format!("mods/m{i:02}.jar")).collect()
    }

    fn run_search(
        all: Vec<String>,
        requires: BTreeMap<String, Vec<String>>,
        culprit: &str,
    ) -> BisectSession {
        let mut session =
            BisectSession::new("test".into(), all, requires, BTreeMap::new())
                .unwrap();
        let mut guard = 0;
        while !session.finished() {
            let culprit_on = !session.disabled.iter().any(|m| m == culprit);
            session.answer(culprit_on);
            guard += 1;
            assert!(guard < 50, "search did not finish");
        }
        session
    }

    #[test]
    fn finds_every_possible_culprit() {
        for n in [2, 3, 7, 16, 33] {
            for culprit in mods(n) {
                let session = run_search(mods(n), BTreeMap::new(), &culprit);
                assert_eq!(session.culprit.as_deref(), Some(culprit.as_str()));
                let max_rounds = usize::BITS - (n - 1).leading_zeros();
                assert!(
                    session.round <= max_rounds,
                    "{n} mods took {} rounds",
                    session.round
                );
            }
        }
    }

    #[test]
    fn dependents_are_switched_off_with_their_library() {
        let all = mods(8);
        let library = all[0].clone();
        let requires: BTreeMap<_, _> = all[1..]
            .iter()
            .map(|m| (m.clone(), vec![library.clone()]))
            .collect();
        let mut session = BisectSession::new(
            "test".into(),
            all.clone(),
            requires,
            BTreeMap::new(),
        )
        .unwrap();
        while !session.finished() {
            if session.disabled.contains(&library) {
                assert_eq!(
                    session.disabled.len(),
                    all.len(),
                    "dependents stayed on without their library"
                );
            }
            let culprit_on = !session.disabled.iter().any(|m| m == &all[5]);
            session.answer(culprit_on);
        }
        assert_eq!(session.culprit.as_deref(), Some(all[5].as_str()));
    }

    #[test]
    fn finds_a_library_that_everything_needs() {
        let all = mods(6);
        let library = all[0].clone();
        let requires: BTreeMap<_, _> = all[1..]
            .iter()
            .map(|m| (m.clone(), vec![library.clone()]))
            .collect();
        let session = run_search(all, requires, &library);
        assert_eq!(session.culprit.as_deref(), Some(library.as_str()));
    }

    #[test]
    fn reports_stuck_when_mods_cannot_be_separated() {
        let all = mods(2);
        let requires = BTreeMap::from([
            (all[0].clone(), vec![all[1].clone()]),
            (all[1].clone(), vec![all[0].clone()]),
        ]);
        let session =
            BisectSession::new("test".into(), all, requires, BTreeMap::new())
                .unwrap();
        assert!(session.stuck);
        assert!(session.finished());
    }

    #[test]
    fn needs_two_mods() {
        assert!(
            BisectSession::new(
                "test".into(),
                mods(1),
                BTreeMap::new(),
                BTreeMap::new()
            )
            .is_none()
        );
    }
}
