//! Copies Minecraft's own settings (controls, video, sound and the server list) from a Modrinth
//! App instance into Kestrel instances.
//!
//! The Modrinth App writes its shared game settings into each instance's `options.txt`, so one
//! instance's file holds them. Only the chosen groups of lines are changed in each Kestrel
//! instance's `options.txt`; everything else in it stays as it was.

use serde::{Deserialize, Serialize};
use std::collections::HashSet;

/// Lines that belong to one game or world and are never copied.
const NEVER: &[&str] = &[
    "version",
    "resourcePacks",
    "incompatibleResourcePacks",
    "lastServer",
    "joinedFirstServer",
    "tutorialStep",
    "onboardAccessibility",
    "skipMultiplayerWarning",
    "skipRealms32bitWarning",
    "hideBundleTutorial",
    "syncChunkWrites",
];

/// Mouse and movement settings that go with the controls.
const CONTROL_EXTRAS: &[&str] = &[
    "mouseSensitivity",
    "invertYMouse",
    "invertXMouse",
    "mouseWheelSensitivity",
    "discrete_mouse_scroll",
    "rawMouseInput",
    "touchscreen",
    "toggleCrouch",
    "toggleSprint",
    "toggleAttack",
    "toggleUse",
    "autoJump",
    "operatorItemsTab",
    "sprintWindow",
];

#[derive(Serialize, Deserialize, Clone, Copy, PartialEq, Eq, Debug)]
#[serde(rename_all = "lowercase")]
pub enum OptionGroup {
    Controls,
    Video,
    Sound,
}

/// Which group a line of `options.txt` belongs to, or none for lines that are never copied.
pub fn group_of(key: &str) -> Option<OptionGroup> {
    if NEVER.contains(&key) || key.is_empty() {
        None
    } else if key.starts_with("key_") || CONTROL_EXTRAS.contains(&key) {
        Some(OptionGroup::Controls)
    } else if key.starts_with("soundCategory_")
        || key == "soundDevice"
        || key == "showSubtitles"
        || key == "directionalAudio"
    {
        Some(OptionGroup::Sound)
    } else {
        Some(OptionGroup::Video)
    }
}

/// The key and value of each setting line, in order.
pub fn parse(text: &str) -> Vec<(String, String)> {
    text.lines()
        .filter_map(|line| {
            let line = line.trim_end_matches('\r');
            let (key, value) = line.split_once(':')?;
            (!key.is_empty()).then(|| (key.to_string(), value.to_string()))
        })
        .collect()
}

/// How many settings of each group a file has.
#[derive(Serialize, Clone, Debug, Default, PartialEq, Eq)]
pub struct GroupCounts {
    pub controls: usize,
    pub video: usize,
    pub sound: usize,
}

pub fn count(text: &str) -> GroupCounts {
    let mut counts = GroupCounts::default();
    for (key, _) in parse(text) {
        match group_of(&key) {
            Some(OptionGroup::Controls) => counts.controls += 1,
            Some(OptionGroup::Video) => counts.video += 1,
            Some(OptionGroup::Sound) => counts.sound += 1,
            None => {}
        }
    }
    counts
}

/// Puts the chosen groups of `source` into `target`, keeping the target's other lines and order.
/// New settings go at the end. Returns the new text and how many settings changed.
pub fn merge(
    target: &str,
    source: &str,
    groups: &[OptionGroup],
) -> (String, usize) {
    let wanted: Vec<(String, String)> = parse(source)
        .into_iter()
        .filter(|(key, _)| group_of(key).is_some_and(|g| groups.contains(&g)))
        .collect();
    let mut remaining: Vec<&(String, String)> = wanted.iter().collect();
    let mut changed = 0;
    let mut out = String::new();
    let mut seen = HashSet::new();
    let mut has_version = false;
    for line in target.lines() {
        let line = line.trim_end_matches('\r');
        if let Some((key, value)) = line.split_once(':') {
            has_version |= key == "version";
            if let Some(index) = remaining.iter().position(|(k, _)| k == key) {
                let (k, v) = remaining.remove(index);
                if v != value {
                    changed += 1;
                }
                out.push_str(k);
                out.push(':');
                out.push_str(v);
                out.push('\n');
                seen.insert(k.clone());
                continue;
            }
        }
        out.push_str(line);
        out.push('\n');
    }
    // A new options.txt needs the source's data version, so Minecraft knows how to read it.
    if !has_version
        && let Some((_, version)) =
            parse(source).into_iter().find(|(k, _)| k == "version")
    {
        out.insert_str(0, &format!("version:{version}\n"));
    }
    for (k, v) in remaining {
        if seen.insert(k.clone()) {
            out.push_str(k);
            out.push(':');
            out.push_str(v);
            out.push('\n');
            changed += 1;
        }
    }
    (out, changed)
}

/// A folder name inside the Modrinth App's instances folder: no separators or dot-dot.
pub fn valid_folder(folder: &str) -> bool {
    !folder.is_empty()
        && folder.len() <= 255
        && folder != "."
        && folder != ".."
        && !folder.contains(['/', '\\', '\0'])
}

#[cfg(test)]
mod tests {
    use super::*;

    const SOURCE: &str = "version:4325\nkey_key.jump:key.keyboard.space\nkey_key.drop:key.keyboard.g\nfov:0.5\nrenderDistance:16\nsoundCategory_music:0.0\nlastServer:mc.example.com\nmouseSensitivity:0.7\n";

    #[test]
    fn kestrel_options_are_grouped() {
        assert_eq!(group_of("key_key.jump"), Some(OptionGroup::Controls));
        assert_eq!(group_of("mouseSensitivity"), Some(OptionGroup::Controls));
        assert_eq!(group_of("renderDistance"), Some(OptionGroup::Video));
        assert_eq!(group_of("soundCategory_music"), Some(OptionGroup::Sound));
        assert_eq!(group_of("version"), None);
        assert_eq!(group_of("lastServer"), None);
        assert_eq!(
            count(SOURCE),
            GroupCounts {
                controls: 3,
                video: 2,
                sound: 1
            }
        );
    }

    #[test]
    fn kestrel_options_merge_only_chosen_groups() {
        let target =
            "version:4440\nkey_key.drop:key.keyboard.q\nfov:0.0\nlang:en_gb\n";
        let (out, changed) = merge(target, SOURCE, &[OptionGroup::Controls]);
        assert_eq!(changed, 3);
        assert!(out.starts_with("version:4440\n"));
        assert!(out.contains("key_key.drop:key.keyboard.g\n"));
        assert!(out.contains("fov:0.0\n"));
        assert!(out.contains("lang:en_gb\n"));
        assert!(out.contains("key_key.jump:key.keyboard.space\n"));
        assert!(!out.contains("lastServer"));
        assert!(!out.contains("renderDistance"));

        let (out, _) =
            merge(target, SOURCE, &[OptionGroup::Video, OptionGroup::Sound]);
        assert!(
            out.contains("fov:0.5\n") && out.contains("renderDistance:16\n")
        );
        assert!(out.contains("soundCategory_music:0.0\n"));
        assert!(out.contains("key_key.drop:key.keyboard.q\n"));

        // A new file gets the source's version line first.
        let (out, _) = merge("", SOURCE, &[OptionGroup::Sound]);
        assert_eq!(out, "version:4325\nsoundCategory_music:0.0\n");
    }

    #[test]
    fn kestrel_options_folder_names_are_checked() {
        assert!(valid_folder("My Pack 1.21"));
        assert!(!valid_folder("../secret"));
        assert!(!valid_folder(".."));
        assert!(!valid_folder("a/b"));
    }
}
