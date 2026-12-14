//! Minecraft servers that Kestrel runs on this computer.
//!
//! Each server is a folder under `<settings dir>/kestrel/servers/<id>/` with the server jar,
//! the world and a `kestrel-server.json` describing it. A running server is a Java child
//! process whose output Kestrel keeps in memory for the console, and whose input takes
//! commands typed in the launcher. Servers stop when the launcher quits.

use crate::State;
use crate::state::java_globals::JavaVersion;
use chrono::{DateTime, Utc};
use regex::Regex;
use serde::{Deserialize, Serialize};
use std::collections::{BTreeSet, HashMap, VecDeque};
use std::fmt::Write as _;
use std::path::{Path, PathBuf};
use std::process::Stdio;
use std::sync::{Arc, LazyLock, Mutex};
use std::time::Duration;
use tokio::io::{AsyncBufReadExt, AsyncRead, AsyncWriteExt, BufReader};
use tokio::process::ChildStdin;
use tokio::sync::oneshot;

const ROOT: &str = "kestrel";
const SERVERS: &str = "servers";
const INFO_FILE: &str = "kestrel-server.json";
const JAR: &str = "server.jar";
const PROPERTIES: &str = "server.properties";
const DEFAULT_PORT: u16 = 25565;
const MAX_CONSOLE_LINES: usize = 3000;
const MAX_LINE_CHARS: usize = 4000;
const MAX_JAR_BYTES: u64 = 300 * 1024 * 1024;
const STOP_GRACE: Duration = Duration::from_secs(60);

const MOJANG_MANIFEST: &str =
    "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
const FABRIC_META: &str = "https://meta.fabricmc.net/v2";
const PAPER_FILL: &str = "https://fill.papermc.io/v3/projects/paper";

#[derive(Serialize, Deserialize, Clone, Copy, PartialEq, Eq, Debug)]
#[serde(rename_all = "lowercase")]
pub enum ServerSoftware {
    Vanilla,
    Fabric,
    Paper,
}

/// What Kestrel stores about a server in its folder.
#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct ServerInfo {
    pub id: String,
    pub name: String,
    pub software: ServerSoftware,
    pub game_version: String,
    pub memory_mb: u32,
    pub java_major: u32,
    pub created: DateTime<Utc>,
}

#[derive(Serialize, Clone, Copy, PartialEq, Eq, Debug)]
#[serde(rename_all = "lowercase")]
pub enum ServerState {
    Stopped,
    Starting,
    Running,
    Stopping,
}

#[derive(Serialize, Clone, Debug)]
pub struct ServerSummary {
    #[serde(flatten)]
    pub info: ServerInfo,
    pub state: ServerState,
    pub players: Vec<String>,
    pub port: u16,
    pub folder: PathBuf,
}

#[derive(Serialize, Clone, Debug)]
pub struct ConsoleLine {
    pub seq: u64,
    pub text: String,
}

/// Console lines after a given sequence number, with the server's state.
#[derive(Serialize, Clone, Debug)]
pub struct ServerConsole {
    pub lines: Vec<ConsoleLine>,
    pub state: ServerState,
    pub players: Vec<String>,
    /// The sequence number to ask for next time.
    pub next: u64,
}

#[derive(Serialize, Deserialize, Clone, Debug)]
pub struct ServerProperty {
    pub key: String,
    pub value: String,
}

struct Runtime {
    state: ServerState,
    /// Counts starts, so a stop timer from an earlier run can't kill a later one.
    run: u64,
    lines: VecDeque<ConsoleLine>,
    next_seq: u64,
    players: BTreeSet<String>,
    stdin: Option<Arc<tokio::sync::Mutex<ChildStdin>>>,
    kill: Option<oneshot::Sender<()>>,
}

impl Runtime {
    fn new() -> Self {
        Self {
            state: ServerState::Stopped,
            run: 0,
            lines: VecDeque::new(),
            next_seq: 1,
            players: BTreeSet::new(),
            stdin: None,
            kill: None,
        }
    }

    fn push(&mut self, text: String) {
        self.lines.push_back(ConsoleLine {
            seq: self.next_seq,
            text,
        });
        self.next_seq += 1;
        while self.lines.len() > MAX_CONSOLE_LINES {
            self.lines.pop_front();
        }
    }
}

type Shared = Arc<Mutex<Runtime>>;

static RUNTIMES: LazyLock<Mutex<HashMap<String, Shared>>> =
    LazyLock::new(|| Mutex::new(HashMap::new()));

fn runtime(id: &str) -> Shared {
    RUNTIMES
        .lock()
        .unwrap()
        .entry(id.to_string())
        .or_insert_with(|| Arc::new(Mutex::new(Runtime::new())))
        .clone()
}

fn existing_runtime(id: &str) -> Option<Shared> {
    RUNTIMES.lock().unwrap().get(id).cloned()
}

fn error(message: impl Into<String>) -> crate::Error {
    crate::ErrorKind::LauncherError(message.into()).into()
}

fn fs_error(context: &str, e: impl std::fmt::Display) -> crate::Error {
    crate::ErrorKind::FSError(format!("{context}: {e}")).into()
}

pub fn servers_dir(state: &State) -> PathBuf {
    state.directories.settings_dir.join(ROOT).join(SERVERS)
}

/// A server id is the folder name Kestrel made: 32 lowercase hex digits.
pub fn is_valid_id(id: &str) -> bool {
    id.len() == 32
        && id
            .bytes()
            .all(|b| b.is_ascii_hexdigit() && !b.is_ascii_uppercase())
}

fn server_dir(state: &State, id: &str) -> crate::Result<PathBuf> {
    if !is_valid_id(id) {
        return Err(error("That server doesn't exist"));
    }
    Ok(servers_dir(state).join(id))
}

/// Trims a server name and checks it is something a person would type.
pub fn clean_name(name: &str) -> Option<String> {
    let name = name.trim();
    let ok = !name.is_empty()
        && name.chars().count() <= 48
        && !name.chars().any(char::is_control);
    ok.then(|| name.to_string())
}

pub fn valid_memory(memory_mb: u32) -> bool {
    (512..=65536).contains(&memory_mb)
}

/// A game version as the download sites name them, such as `1.21.11` or `26.4`.
pub fn valid_game_version(version: &str) -> bool {
    !version.is_empty()
        && version.len() <= 32
        && version.bytes().all(|b| {
            b.is_ascii_alphanumeric() || b == b'.' || b == b'-' || b == b'_'
        })
}

pub fn valid_property_key(key: &str) -> bool {
    !key.is_empty()
        && key.len() <= 64
        && key.bytes().all(|b| {
            b.is_ascii_lowercase()
                || b.is_ascii_digit()
                || b == b'-'
                || b == b'.'
        })
}

pub fn valid_property_value(value: &str) -> bool {
    value.len() <= 512 && !value.chars().any(|c| c == '\n' || c == '\r')
}

async fn read_info(dir: &Path) -> crate::Result<ServerInfo> {
    let bytes = tokio::fs::read(dir.join(INFO_FILE))
        .await
        .map_err(|e| fs_error("Could not read the server", e))?;
    Ok(serde_json::from_slice(&bytes)?)
}

async fn write_info(dir: &Path, info: &ServerInfo) -> crate::Result<()> {
    let bytes = serde_json::to_vec_pretty(info)?;
    tokio::fs::write(dir.join(INFO_FILE), bytes)
        .await
        .map_err(|e| fs_error("Could not save the server", e))
}

// ---------------------------------------------------------------- server.properties

/// Splits `server.properties` into its lines, keeping comments and order.
pub fn parse_properties(text: &str) -> Vec<(String, String)> {
    text.lines()
        .filter_map(|line| {
            let line = line.trim_start();
            if line.is_empty() || line.starts_with('#') || line.starts_with('!')
            {
                return None;
            }
            let (key, value) = line.split_once('=').unwrap_or((line, ""));
            Some((key.trim().to_string(), unescape(value.trim_start())))
        })
        .collect()
}

fn unescape(value: &str) -> String {
    let mut out = String::with_capacity(value.len());
    let mut chars = value.chars();
    while let Some(c) = chars.next() {
        if c == '\\' {
            match chars.next() {
                Some('n') => out.push('\n'),
                Some('t') => out.push('\t'),
                Some('u') => {
                    let hex: String = chars.by_ref().take(4).collect();
                    if let Some(ch) = u32::from_str_radix(&hex, 16)
                        .ok()
                        .and_then(char::from_u32)
                    {
                        out.push(ch);
                    }
                }
                Some(other) => out.push(other),
                None => {}
            }
        } else {
            out.push(c);
        }
    }
    out
}

/// Escapes a value the way Java's `Properties` reads it, so names like `Tom's Server!` survive.
fn escape(value: &str) -> String {
    let mut out = String::with_capacity(value.len());
    for c in value.chars() {
        match c {
            '\\' => out.push_str("\\\\"),
            ':' | '=' | '#' | '!' => {
                out.push('\\');
                out.push(c);
            }
            c if (c as u32) < 0x20 || (c as u32) > 0x7e => {
                let _ = write!(out, "\\u{:04x}", c as u32);
            }
            c => out.push(c),
        }
    }
    out
}

/// Sets keys in `server.properties` text, changing lines in place and adding new keys at the end.
pub fn update_properties(text: &str, changes: &[(String, String)]) -> String {
    let mut pending: Vec<&(String, String)> = changes.iter().collect();
    let mut out = String::new();
    for line in text.lines() {
        let trimmed = line.trim_start();
        let key = (!trimmed.starts_with('#') && !trimmed.starts_with('!'))
            .then(|| trimmed.split_once('=').map_or(trimmed, |(k, _)| k).trim())
            .filter(|k| !k.is_empty());
        if let Some(key) = key
            && let Some(index) = pending.iter().position(|(k, _)| k == key)
        {
            let (k, v) = pending.remove(index);
            let _ = writeln!(out, "{k}={}", escape(v));
            continue;
        }
        out.push_str(line);
        out.push('\n');
    }
    for (k, v) in pending {
        let _ = writeln!(out, "{k}={}", escape(v));
    }
    out
}

async fn read_properties(dir: &Path) -> String {
    tokio::fs::read_to_string(dir.join(PROPERTIES))
        .await
        .unwrap_or_default()
}

fn port_of(properties: &str) -> u16 {
    parse_properties(properties)
        .into_iter()
        .find(|(k, _)| k == "server-port")
        .and_then(|(_, v)| v.trim().parse().ok())
        .unwrap_or(DEFAULT_PORT)
}

// ---------------------------------------------------------------- console parsing

static ANSI: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"\x1b\[[0-9;?]*[A-Za-z]").unwrap());
static JOINED: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"\]: ([A-Za-z0-9_]{1,16}) joined the game\s*$").unwrap()
});
static LEFT: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"\]: ([A-Za-z0-9_]{1,16}) left the game\s*$").unwrap()
});
static DONE: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"\]: Done \(\d").unwrap());

/// Cleans one line of server output for the console.
pub fn clean_line(raw: &[u8]) -> String {
    let text = String::from_utf8_lossy(raw);
    let text = ANSI.replace_all(text.trim_end_matches(['\n', '\r']), "");
    let mut text: String = text
        .chars()
        .filter(|c| *c == '\t' || !c.is_control())
        .collect();
    if text.chars().count() > MAX_LINE_CHARS {
        text = text.chars().take(MAX_LINE_CHARS).collect::<String>() + "…";
    }
    text
}

/// What a console line tells Kestrel about the server.
#[derive(Debug, PartialEq, Eq)]
pub enum LineEvent {
    Ready,
    Joined(String),
    Left(String),
    Nothing,
}

pub fn line_event(line: &str) -> LineEvent {
    if DONE.is_match(line) {
        LineEvent::Ready
    } else if let Some(c) = JOINED.captures(line) {
        LineEvent::Joined(c[1].to_string())
    } else if let Some(c) = LEFT.captures(line) {
        LineEvent::Left(c[1].to_string())
    } else {
        LineEvent::Nothing
    }
}

fn record(shared: &Shared, run: u64, text: String) {
    let mut rt = shared.lock().unwrap();
    if rt.run != run {
        return;
    }
    match line_event(&text) {
        LineEvent::Ready if rt.state == ServerState::Starting => {
            rt.state = ServerState::Running;
        }
        LineEvent::Joined(name) => {
            rt.players.insert(name);
        }
        LineEvent::Left(name) => {
            rt.players.remove(&name);
        }
        _ => {}
    }
    rt.push(text);
}

fn note(shared: &Shared, text: &str) {
    shared.lock().unwrap().push(format!("[Kestrel] {text}"));
}

async fn pump(reader: impl AsyncRead + Unpin, shared: Shared, run: u64) {
    let mut reader = BufReader::new(reader);
    let mut buf = Vec::new();
    loop {
        buf.clear();
        match reader.read_until(b'\n', &mut buf).await {
            Ok(0) | Err(_) => break,
            Ok(_) => record(&shared, run, clean_line(&buf)),
        }
    }
}

// ---------------------------------------------------------------- downloads

fn http() -> crate::Result<reqwest::Client> {
    reqwest::Client::builder()
        .timeout(Duration::from_secs(600))
        .connect_timeout(Duration::from_secs(20))
        .user_agent("KestrelLauncher")
        .build()
        .map_err(|e| error(format!("Could not start downloading: {e}")))
}

async fn get_json(
    client: &reqwest::Client,
    url: &str,
) -> crate::Result<serde_json::Value> {
    let response =
        client.get(url).send().await.map_err(|e| {
            error(format!("Could not reach {}: {e}", host(url)))
        })?;
    if !response.status().is_success() {
        return Err(error(format!(
            "{} answered {}",
            host(url),
            response.status()
        )));
    }
    response.json().await.map_err(|e| {
        error(format!("{} sent something unexpected: {e}", host(url)))
    })
}

fn host(url: &str) -> &str {
    url.split("//")
        .nth(1)
        .and_then(|s| s.split('/').next())
        .unwrap_or(url)
}

/// Mojang's full releases, newest first.
async fn mojang_releases(
    client: &reqwest::Client,
) -> crate::Result<Vec<(String, String)>> {
    let manifest = get_json(client, MOJANG_MANIFEST).await?;
    Ok(manifest["versions"]
        .as_array()
        .into_iter()
        .flatten()
        .filter(|v| v["type"] == "release")
        .filter_map(|v| {
            Some((
                v["id"].as_str()?.to_string(),
                v["url"].as_str()?.to_string(),
            ))
        })
        .collect())
}

/// The game versions a kind of server can be made for, newest first.
pub async fn versions(software: ServerSoftware) -> crate::Result<Vec<String>> {
    let client = http()?;

    let available: Option<BTreeSet<String>> = match software {
        ServerSoftware::Vanilla => None,
        ServerSoftware::Fabric => Some(
            get_json(&client, &format!("{FABRIC_META}/versions/game"))
                .await?
                .as_array()
                .into_iter()
                .flatten()
                .filter_map(|v| v["version"].as_str().map(str::to_string))
                .collect(),
        ),
        ServerSoftware::Paper => {
            let project = get_json(&client, PAPER_FILL).await?;
            Some(
                project["versions"]
                    .as_object()
                    .into_iter()
                    .flat_map(|groups| groups.values())
                    .filter_map(|list| list.as_array())
                    .flatten()
                    .filter_map(|v| v.as_str().map(str::to_string))
                    .collect(),
            )
        }
    };
    Ok(mojang_releases(&client)
        .await?
        .into_iter()
        .map(|(id, _)| id)
        .filter(|id| available.as_ref().is_none_or(|set| set.contains(id)))
        // The newest 120 releases; very old servers have no download.
        .take(120)
        .collect())
}

struct JarSource {
    url: String,
    sha1: Option<String>,
    sha256: Option<String>,
}

async fn jar_source(
    client: &reqwest::Client,
    software: ServerSoftware,
    version: &str,
    vanilla: &serde_json::Value,
) -> crate::Result<JarSource> {
    match software {
        ServerSoftware::Vanilla => {
            let server = &vanilla["downloads"]["server"];
            let url = server["url"].as_str().ok_or_else(|| {
                error(format!("Minecraft {version} has no server download"))
            })?;
            Ok(JarSource {
                url: url.to_string(),
                sha1: server["sha1"].as_str().map(str::to_string),
                sha256: None,
            })
        }
        ServerSoftware::Fabric => {
            let loaders = get_json(
                client,
                &format!("{FABRIC_META}/versions/loader/{version}"),
            )
            .await?;
            let loader = loaders
                .as_array()
                .into_iter()
                .flatten()
                .map(|l| &l["loader"])
                .find(|l| l["stable"].as_bool().unwrap_or(false))
                .or_else(|| loaders.get(0).map(|l| &l["loader"]))
                .and_then(|l| l["version"].as_str())
                .ok_or_else(|| {
                    error(format!(
                        "Fabric isn't out for Minecraft {version} yet"
                    ))
                })?
                .to_string();
            let installers =
                get_json(client, &format!("{FABRIC_META}/versions/installer"))
                    .await?;
            let installer = installers
                .as_array()
                .into_iter()
                .flatten()
                .find(|i| i["stable"].as_bool().unwrap_or(false))
                .and_then(|i| i["version"].as_str())
                .ok_or_else(|| {
                    error("Could not find the Fabric server launcher")
                })?
                .to_string();
            Ok(JarSource {
                url: format!(
                    "{FABRIC_META}/versions/loader/{version}/{loader}/{installer}/server/jar"
                ),
                sha1: None,
                sha256: None,
            })
        }
        ServerSoftware::Paper => {
            let build = get_json(
                client,
                &format!("{PAPER_FILL}/versions/{version}/builds/latest"),
            )
            .await
            .map_err(|_| {
                error(format!("Paper isn't out for Minecraft {version} yet"))
            })?;
            let download = &build["downloads"]["server:default"];
            let url = download["url"].as_str().ok_or_else(|| {
                error(format!("Paper isn't out for Minecraft {version} yet"))
            })?;
            Ok(JarSource {
                url: url.to_string(),
                sha1: None,
                sha256: download["checksums"]["sha256"]
                    .as_str()
                    .map(str::to_string),
            })
        }
    }
}

async fn download_jar(
    client: &reqwest::Client,
    source: &JarSource,
    to: &Path,
) -> crate::Result<()> {
    use sha1_smol::Sha1;
    use sha2::{Digest, Sha256};

    let response =
        client.get(&source.url).send().await.map_err(|e| {
            error(format!("Could not download the server: {e}"))
        })?;
    if !response.status().is_success() {
        return Err(error(format!(
            "Could not download the server: {} answered {}",
            host(&source.url),
            response.status()
        )));
    }
    if response.content_length().is_some_and(|n| n > MAX_JAR_BYTES) {
        return Err(error("The server download is too large"));
    }
    let bytes = response
        .bytes()
        .await
        .map_err(|e| error(format!("The server download stopped: {e}")))?;
    if bytes.len() as u64 > MAX_JAR_BYTES || bytes.len() < 1024 {
        return Err(error("The server download looks wrong"));
    }
    if let Some(expected) = &source.sha1
        && Sha1::from(&bytes).digest().to_string() != expected.to_lowercase()
    {
        return Err(error("The server download was damaged. Try again."));
    }
    if let Some(expected) = &source.sha256 {
        let actual: String = Sha256::digest(&bytes)
            .iter()
            .map(|b| format!("{b:02x}"))
            .collect();
        if actual != expected.to_lowercase() {
            return Err(error("The server download was damaged. Try again."));
        }
    }
    tokio::fs::write(to, &bytes)
        .await
        .map_err(|e| fs_error("Could not save the server", e))
}

// ---------------------------------------------------------------- servers

/// Every server Kestrel has made, newest first.
pub async fn list(state: &State) -> crate::Result<Vec<ServerSummary>> {
    let root = servers_dir(state);
    let mut out = Vec::new();
    let Ok(mut entries) = tokio::fs::read_dir(&root).await else {
        return Ok(out);
    };
    while let Ok(Some(entry)) = entries.next_entry().await {
        let name = entry.file_name().to_string_lossy().to_string();
        if !is_valid_id(&name) {
            continue;
        }
        let dir = entry.path();
        let Ok(info) = read_info(&dir).await else {
            continue;
        };
        out.push(summary(info, &dir).await);
    }
    out.sort_by_key(|s| std::cmp::Reverse(s.info.created));
    Ok(out)
}

async fn summary(info: ServerInfo, dir: &Path) -> ServerSummary {
    let port = port_of(&read_properties(dir).await);
    let (state, players) = existing_runtime(&info.id)
        .map(|rt| {
            let rt = rt.lock().unwrap();
            (rt.state, rt.players.iter().cloned().collect())
        })
        .unwrap_or((ServerState::Stopped, Vec::new()));
    ServerSummary {
        info,
        state,
        players,
        port,
        folder: dir.to_path_buf(),
    }
}

pub async fn get(state: &State, id: &str) -> crate::Result<ServerSummary> {
    let dir = server_dir(state, id)?;
    let info = read_info(&dir).await?;
    Ok(summary(info, &dir).await)
}

/// Picks a port no other Kestrel server uses yet, starting at 25565.
async fn free_port(state: &State) -> u16 {
    let used: BTreeSet<u16> = list(state)
        .await
        .unwrap_or_default()
        .into_iter()
        .map(|s| s.port)
        .collect();
    (DEFAULT_PORT..DEFAULT_PORT + 100)
        .find(|p| !used.contains(p))
        .unwrap_or(DEFAULT_PORT)
}

/// Downloads a new server and sets it up. The player must have agreed to Minecraft's EULA.
pub async fn create(
    state: &State,
    name: &str,
    software: ServerSoftware,
    game_version: &str,
    memory_mb: u32,
    accept_eula: bool,
) -> crate::Result<ServerSummary> {
    let name =
        clean_name(name).ok_or_else(|| error("Give the server a name"))?;
    if !accept_eula {
        return Err(error(
            "You need to agree to the Minecraft EULA to run a server",
        ));
    }
    if !valid_memory(memory_mb) {
        return Err(error("Choose between 512 MB and 64 GB of memory"));
    }
    if !valid_game_version(game_version) {
        return Err(error("Choose a Minecraft version"));
    }

    let client = http()?;
    let version_url = mojang_releases(&client)
        .await?
        .into_iter()
        .find(|(id, _)| id == game_version)
        .map(|(_, url)| url)
        .ok_or_else(|| {
            error(format!("Minecraft {game_version} isn't a release"))
        })?;
    let vanilla = get_json(&client, &version_url).await?;
    let java_major = vanilla["javaVersion"]["majorVersion"]
        .as_u64()
        .and_then(|n| u32::try_from(n).ok())
        .unwrap_or(21);
    let source = jar_source(&client, software, game_version, &vanilla).await?;

    let id = uuid::Uuid::new_v4().simple().to_string();
    let root = servers_dir(state);
    let staging = root.join(format!(".new-{id}"));
    tokio::fs::create_dir_all(&staging)
        .await
        .map_err(|e| fs_error("Could not make the server folder", e))?;

    let port = free_port(state).await;
    let result: crate::Result<ServerInfo> = async {
        download_jar(&client, &source, &staging.join(JAR)).await?;
        tokio::fs::write(
            staging.join("eula.txt"),
            format!(
                "# Agreed in Kestrel Launcher on {} (https://aka.ms/MinecraftEULA)\neula=true\n",
                Utc::now().to_rfc3339()
            ),
        )
        .await
        .map_err(|e| fs_error("Could not save eula.txt", e))?;
        let properties = update_properties(
            "",
            &[
                ("motd".to_string(), name.clone()),
                ("server-port".to_string(), port.to_string()),
            ],
        );
        tokio::fs::write(staging.join(PROPERTIES), properties)
            .await
            .map_err(|e| fs_error("Could not save server.properties", e))?;
        let info = ServerInfo {
            id: id.clone(),
            name: name.clone(),
            software,
            game_version: game_version.to_string(),
            memory_mb,
            java_major,
            created: Utc::now(),
        };
        write_info(&staging, &info).await?;
        Ok(info)
    }
    .await;

    let info = match result {
        Ok(info) => info,
        Err(e) => {
            let _ = tokio::fs::remove_dir_all(&staging).await;
            return Err(e);
        }
    };
    let dir = root.join(&id);
    tokio::fs::rename(&staging, &dir)
        .await
        .map_err(|e| fs_error("Could not finish the server folder", e))?;
    Ok(summary(info, &dir).await)
}

/// Changes a server's name and memory. A new memory amount applies at the next start.
pub async fn update(
    state: &State,
    id: &str,
    name: &str,
    memory_mb: u32,
) -> crate::Result<ServerSummary> {
    let dir = server_dir(state, id)?;
    let mut info = read_info(&dir).await?;
    info.name =
        clean_name(name).ok_or_else(|| error("Give the server a name"))?;
    if !valid_memory(memory_mb) {
        return Err(error("Choose between 512 MB and 64 GB of memory"));
    }
    info.memory_mb = memory_mb;
    write_info(&dir, &info).await?;
    Ok(summary(info, &dir).await)
}

pub async fn properties(
    state: &State,
    id: &str,
) -> crate::Result<Vec<ServerProperty>> {
    let dir = server_dir(state, id)?;
    Ok(parse_properties(&read_properties(&dir).await)
        .into_iter()
        .map(|(key, value)| ServerProperty { key, value })
        .collect())
}

pub async fn set_properties(
    state: &State,
    id: &str,
    changes: Vec<ServerProperty>,
) -> crate::Result<()> {
    let dir = server_dir(state, id)?;
    read_info(&dir).await?;
    let mut list = Vec::new();
    for ServerProperty { key, value } in changes {
        if !valid_property_key(&key) || !valid_property_value(&value) {
            return Err(error(format!("“{key}” can't be saved")));
        }
        if key == "server-port"
            && !value.parse::<u16>().is_ok_and(|p| p >= 1024)
        {
            return Err(error("The port must be a number from 1024 to 65535"));
        }
        list.push((key, value));
    }
    let text = update_properties(&read_properties(&dir).await, &list);
    tokio::fs::write(dir.join(PROPERTIES), text)
        .await
        .map_err(|e| fs_error("Could not save server.properties", e))
}

async fn java_for(state: &State, major: u32) -> crate::Result<PathBuf> {
    if let Some(java) = JavaVersion::get(major, &state.pool).await?
        && Path::new(&java.path).exists()
    {
        return Ok(PathBuf::from(java.path));
    }
    let path =
        crate::api::jre::auto_install_java_with_loading(major, true).await?;
    let java = crate::api::jre::check_jre(path.clone()).await?;
    java.upsert(&state.pool).await?;
    Ok(path)
}

/// On Windows, prefers `java.exe` next to `javaw.exe`: both work, but `java` reports errors.
fn console_java(path: PathBuf) -> PathBuf {
    if path
        .file_name()
        .is_some_and(|n| n.eq_ignore_ascii_case("javaw.exe"))
    {
        let java = path.with_file_name("java.exe");
        if java.exists() {
            return java;
        }
    }
    path
}

pub async fn start(state: &State, id: &str) -> crate::Result<()> {
    let dir = server_dir(state, id)?;
    let info = read_info(&dir).await?;
    if !dir.join(JAR).is_file() {
        return Err(error(
            "The server file is missing. Make the server again.",
        ));
    }
    let shared = runtime(id);
    let run = {
        let mut rt = shared.lock().unwrap();
        if rt.state != ServerState::Stopped {
            return Err(error("The server is already running"));
        }
        rt.state = ServerState::Starting;
        rt.run += 1;
        rt.players.clear();
        rt.run
    };
    let fail = |shared: &Shared, message: String| {
        let mut rt = shared.lock().unwrap();
        rt.state = ServerState::Stopped;
        rt.push(format!("[Kestrel] {message}"));
    };

    note(&shared, &format!("Starting {} …", info.name));
    let java = match java_for(state, info.java_major).await {
        Ok(java) => console_java(java),
        Err(e) => {
            fail(
                &shared,
                format!("Could not get Java {}: {e}", info.java_major),
            );
            return Err(e);
        }
    };

    let min = info.memory_mb.min(1024);
    let mut command = tokio::process::Command::new(&java);
    command
        .arg(format!("-Xms{min}M"))
        .arg(format!("-Xmx{}M", info.memory_mb))
        .arg("-Dfile.encoding=UTF-8")
        .arg("-Dstdout.encoding=UTF-8")
        .arg("-Dstderr.encoding=UTF-8")
        .arg("-jar")
        .arg(JAR)
        .arg("nogui")
        .current_dir(&dir)
        .stdin(Stdio::piped())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped());
    #[cfg(windows)]
    {
        const CREATE_NO_WINDOW: u32 = 0x0800_0000;
        command.creation_flags(CREATE_NO_WINDOW);
    }
    let mut child = match command.spawn() {
        Ok(child) => child,
        Err(e) => {
            fail(&shared, format!("Could not start Java: {e}"));
            return Err(error(format!("Could not start Java: {e}")));
        }
    };

    let (kill_tx, kill_rx) = oneshot::channel();
    {
        let mut rt = shared.lock().unwrap();
        rt.stdin = child
            .stdin
            .take()
            .map(|s| Arc::new(tokio::sync::Mutex::new(s)));
        rt.kill = Some(kill_tx);
    }
    let out = child
        .stdout
        .take()
        .map(|s| tokio::spawn(pump(s, shared.clone(), run)));
    let err = child
        .stderr
        .take()
        .map(|s| tokio::spawn(pump(s, shared.clone(), run)));

    let waiter = shared.clone();
    tokio::spawn(async move {
        let status = tokio::select! {
            status = child.wait() => status,
            _ = kill_rx => {
                let _ = child.kill().await;
                child.wait().await
            }
        };
        // Let the readers flush the last lines before saying the server stopped.
        for task in [out, err].into_iter().flatten() {
            let _ = tokio::time::timeout(Duration::from_secs(2), task).await;
        }
        let mut rt = waiter.lock().unwrap();
        if rt.run != run {
            return;
        }
        rt.state = ServerState::Stopped;
        rt.stdin = None;
        rt.kill = None;
        rt.players.clear();
        let text = match status.ok().and_then(|s| s.code()) {
            Some(0) => "Server stopped.".to_string(),
            Some(code) => format!("Server stopped with exit code {code}."),
            None => "Server stopped.".to_string(),
        };
        rt.push(format!("[Kestrel] {text}"));
    });
    Ok(())
}

async fn write_line(shared: &Shared, line: &str) -> crate::Result<()> {
    let stdin = shared.lock().unwrap().stdin.clone();
    let Some(stdin) = stdin else {
        return Err(error("The server isn't running"));
    };
    let mut stdin = stdin.lock().await;
    stdin
        .write_all(format!("{line}\n").as_bytes())
        .await
        .map_err(|e| {
            error(format!("The server didn't take the command: {e}"))
        })?;
    stdin
        .flush()
        .await
        .map_err(|e| error(format!("The server didn't take the command: {e}")))
}

/// Sends a console command, such as `say hello` or `op Steve`.
pub async fn command(state: &State, id: &str, text: &str) -> crate::Result<()> {
    server_dir(state, id)?;
    let text = text.trim().trim_start_matches('/');
    if text.is_empty()
        || text.len() > 1000
        || text.chars().any(char::is_control)
    {
        return Err(error("Type a command"));
    }
    let shared = existing_runtime(id)
        .ok_or_else(|| error("The server isn't running"))?;
    write_line(&shared, text).await?;
    shared.lock().unwrap().push(format!("> {text}"));
    Ok(())
}

/// Asks the server to save and stop. If it hasn't stopped after a minute, it is closed.
pub async fn stop(state: &State, id: &str) -> crate::Result<()> {
    server_dir(state, id)?;
    let Some(shared) = existing_runtime(id) else {
        return Ok(());
    };
    let run = {
        let mut rt = shared.lock().unwrap();
        if rt.state == ServerState::Stopped {
            return Ok(());
        }
        rt.state = ServerState::Stopping;
        rt.run
    };
    if write_line(&shared, "stop").await.is_err() {
        return kill(state, id).await;
    }
    note(&shared, "Saving the world and stopping…");
    tokio::spawn(async move {
        tokio::time::sleep(STOP_GRACE).await;
        let mut rt = shared.lock().unwrap();
        if rt.run == run && rt.state != ServerState::Stopped {
            rt.push("[Kestrel] The server didn't stop in time, so Kestrel closed it.".into());
            if let Some(kill) = rt.kill.take() {
                let _ = kill.send(());
            }
        }
    });
    Ok(())
}

/// Closes the server at once, without saving.
pub async fn kill(state: &State, id: &str) -> crate::Result<()> {
    server_dir(state, id)?;
    if let Some(shared) = existing_runtime(id) {
        let mut rt = shared.lock().unwrap();
        if let Some(kill) = rt.kill.take() {
            rt.push("[Kestrel] Closing the server without saving.".into());
            let _ = kill.send(());
        }
    }
    Ok(())
}

pub async fn console(
    state: &State,
    id: &str,
    after: u64,
) -> crate::Result<ServerConsole> {
    server_dir(state, id)?;
    let Some(shared) = existing_runtime(id) else {
        return Ok(ServerConsole {
            lines: Vec::new(),
            state: ServerState::Stopped,
            players: Vec::new(),
            next: after,
        });
    };
    let rt = shared.lock().unwrap();
    Ok(ServerConsole {
        lines: rt.lines.iter().filter(|l| l.seq > after).cloned().collect(),
        state: rt.state,
        players: rt.players.iter().cloned().collect(),
        next: rt.next_seq.saturating_sub(1),
    })
}

/// Deletes a stopped server and its world.
pub async fn delete(state: &State, id: &str) -> crate::Result<()> {
    let dir = server_dir(state, id)?;
    if existing_runtime(id)
        .is_some_and(|rt| rt.lock().unwrap().state != ServerState::Stopped)
    {
        return Err(error("Stop the server before deleting it"));
    }
    read_info(&dir).await?;
    tokio::fs::remove_dir_all(&dir)
        .await
        .map_err(|e| fs_error("Could not delete the server", e))?;
    RUNTIMES.lock().unwrap().remove(id);
    Ok(())
}

/// This computer's address on the home network, which friends on the same Wi-Fi can join.
/// Connecting a UDP socket sends nothing; it only asks the system which address it would use.
pub fn lan_address() -> Option<String> {
    let socket = std::net::UdpSocket::bind("0.0.0.0:0").ok()?;
    socket.connect("192.0.2.1:9").ok()?;
    let ip = socket.local_addr().ok()?.ip();
    (!ip.is_loopback() && !ip.is_unspecified()).then(|| ip.to_string())
}

/// Stops every running server, waiting up to `wait` for them to save, then closes the rest.
pub async fn stop_all(wait: Duration) {
    let running: Vec<(String, Shared)> = RUNTIMES
        .lock()
        .unwrap()
        .iter()
        .filter(|(_, rt)| rt.lock().unwrap().state != ServerState::Stopped)
        .map(|(id, rt)| (id.clone(), rt.clone()))
        .collect();
    if running.is_empty() {
        return;
    }
    for (_, shared) in &running {
        shared.lock().unwrap().state = ServerState::Stopping;
        if write_line(shared, "stop").await.is_err()
            && let Some(kill) = shared.lock().unwrap().kill.take()
        {
            let _ = kill.send(());
        }
    }
    let deadline = tokio::time::Instant::now() + wait;
    while tokio::time::Instant::now() < deadline {
        if running
            .iter()
            .all(|(_, rt)| rt.lock().unwrap().state == ServerState::Stopped)
        {
            return;
        }
        tokio::time::sleep(Duration::from_millis(200)).await;
    }
    for (id, shared) in running {
        if let Some(kill) = shared.lock().unwrap().kill.take() {
            tracing::warn!("Server {id} didn't stop in time; closing it");
            let _ = kill.send(());
        }
    }
    tokio::time::sleep(Duration::from_millis(500)).await;
}

/// Whether any server is running, so the launcher can warn before quitting.
pub fn any_running() -> bool {
    RUNTIMES
        .lock()
        .unwrap()
        .values()
        .any(|rt| rt.lock().unwrap().state != ServerState::Stopped)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn kestrel_server_properties_round_trip() {
        let text = "#Minecraft server properties\nmotd=Old\nserver-port=25565\npvp=true\n";
        let updated = update_properties(
            text,
            &[
                ("motd".into(), "Tom's Server: #1!".into()),
                ("max-players".into(), "8".into()),
            ],
        );
        assert!(updated.starts_with("#Minecraft server properties\n"));
        assert!(updated.contains("server-port=25565\npvp=true\n"));
        let parsed = parse_properties(&updated);
        assert!(parsed.contains(&("motd".into(), "Tom's Server: #1!".into())));
        assert!(parsed.contains(&("max-players".into(), "8".into())));
        assert_eq!(port_of(&updated), 25565);
        assert_eq!(port_of("server-port=25570\n"), 25570);
        assert_eq!(port_of(""), DEFAULT_PORT);
        let accents =
            update_properties("", &[("motd".into(), "Café ✨".into())]);
        assert_eq!(parse_properties(&accents)[0].1, "Café ✨");
    }

    #[test]
    fn kestrel_server_console_lines() {
        assert_eq!(
            line_event(
                "[12:00:01] [Server thread/INFO]: Done (3.2s)! For help, type \"help\""
            ),
            LineEvent::Ready
        );
        assert_eq!(
            line_event(
                "[12:00:05] [Server thread/INFO]: Steve joined the game"
            ),
            LineEvent::Joined("Steve".into())
        );
        assert_eq!(
            line_event("[12:00:09] [Server thread/INFO]: Steve left the game"),
            LineEvent::Left("Steve".into())
        );
        // A chat message can't pretend someone joined.
        assert_eq!(
            line_event(
                "[12:00:09] [Server thread/INFO]: <Alex> Bob joined the game"
            ),
            LineEvent::Nothing
        );
        assert_eq!(clean_line(b"\x1b[32mHello\x1b[0m\r\n"), "Hello");
    }

    #[test]
    fn kestrel_server_inputs_are_checked() {
        assert!(is_valid_id("0123456789abcdef0123456789abcdef"));
        assert!(!is_valid_id("../../etc"));
        assert!(!is_valid_id("0123456789ABCDEF0123456789ABCDEF"));
        assert_eq!(clean_name("  My server "), Some("My server".into()));
        assert_eq!(clean_name(" "), None);
        assert_eq!(clean_name("bad\nname"), None);
        assert!(valid_game_version("1.21.11"));
        assert!(valid_game_version("26.4"));
        assert!(!valid_game_version("../1.21"));
        assert!(valid_property_key("max-players"));
        assert!(!valid_property_key("Max Players"));
        assert!(!valid_property_value("a\nb=c"));
        assert!(valid_memory(2048));
        assert!(!valid_memory(100));
    }
}
