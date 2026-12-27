use notify::{Event, RecommendedWatcher, RecursiveMode, Watcher};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use std::collections::HashMap;
use std::fs;
use std::path::{Path, PathBuf};
use std::process::Command;
use std::sync::Mutex;
use tauri::{AppHandle, Emitter, State};

#[cfg(target_os = "windows")]
use std::os::windows::process::CommandExt;

#[cfg(target_os = "windows")]
const CREATE_NO_WINDOW: u32 = 0x0800_0000;

struct WatcherState {
    watcher: Mutex<Option<RecommendedWatcher>>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
struct ProjectRecord {
    id: String,
    name: String,
    #[serde(default)]
    description: String,
    path: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
struct GitChange {
    code: String,
    path: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct GitStatus {
    is_git_repo: bool,
    branch: String,
    remote_url: String,
    changes: Vec<GitChange>,
    head_hash: String,
    head_message: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct GitRef {
    #[serde(rename = "ref")]
    git_ref: String,
    short_hash: String,
    date: String,
    author: String,
    message: String,
    tags: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
struct ProjectWithGit {
    id: String,
    name: String,
    description: String,
    path: String,
    git: GitStatus,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct CreateProjectPayload {
    name: String,
    #[serde(default)]
    description: String,
    #[serde(default = "default_mode")]
    mode: String,
    #[serde(default)]
    repo_url: String,
    #[serde(default)]
    local_path: String,
}

fn default_mode() -> String {
    "init".to_string()
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct CommitPayload {
    message: String,
    tag: Option<String>,
    #[serde(default)]
    push: bool,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct AiAssistPayload {
    provider: String,
    #[serde(default)]
    api_key: String,
    #[serde(default)]
    model: String,
    #[serde(default)]
    base_url: String,
    mode: String,
    prompt: String,
    context: Value,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct AiChatMessageInput {
    role: String,
    content: String,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct AiChatPayload {
    provider: String,
    #[serde(default)]
    api_key: String,
    #[serde(default)]
    model: String,
    #[serde(default)]
    base_url: String,
    messages: Vec<AiChatMessageInput>,
    project_context: Value,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct AiCheckPayload {
    provider: String,
    #[serde(default)]
    api_key: String,
    #[serde(default)]
    model: String,
    #[serde(default)]
    base_url: String,
}

fn portal_root() -> PathBuf {
    // Walk up from current exe or cwd to locate spec-portal root (folder containing skills/ or projects/)
    if let Ok(cwd) = std::env::current_dir() {
        for cand in [cwd.clone(), cwd.parent().map(|p| p.to_path_buf()).unwrap_or(cwd.clone())] {
            if cand.join("skills").exists() || cand.join("projects").exists() {
                return cand;
            }
            if cand.join("spec-portal").join("skills").exists() {
                return cand.join("spec-portal");
            }
        }
    }
    if let Ok(exe) = std::env::current_exe() {
        let mut cur = exe.parent().map(|p| p.to_path_buf());
        for _ in 0..5 {
            if let Some(dir) = cur {
                if dir.join("skills").exists() || dir.join("projects").exists() {
                    return dir;
                }
                cur = dir.parent().map(|p| p.to_path_buf());
            }
        }
    }
    std::env::current_dir().unwrap_or_else(|_| PathBuf::from("."))
}

fn projects_dir() -> PathBuf {
    let dir = portal_root().join("projects");
    let _ = fs::create_dir_all(&dir);
    dir
}

fn skills_dir() -> PathBuf {
    portal_root().join("skills")
}

fn checks_dir() -> PathBuf {
    let dir = portal_root().join(".checks");
    let _ = fs::create_dir_all(&dir);
    dir
}

fn check_file_path(project_id: &str) -> Result<PathBuf, String> {
    Ok(checks_dir().join(format!("{}.json", safe_filename(project_id)?)))
}

fn registry_file() -> PathBuf {
    portal_root().join("projects.json")
}

fn safe_slug(name: &str) -> String {
    let s: String = name
        .to_lowercase()
        .chars()
        .map(|c| if c.is_ascii_alphanumeric() || c == '-' || c == '_' { c } else { '-' })
        .collect();
    let trimmed = s.trim_matches('-').to_string();
    if trimmed.is_empty() { "project".to_string() } else { trimmed }
}

fn safe_filename(id: &str) -> Result<String, String> {
    let cleaned: String = id
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | '_' | '-'))
        .collect();
    if cleaned.is_empty() || cleaned.contains("..") {
        return Err(format!("Identifiant invalide: {}", id));
    }
    Ok(cleaned)
}

fn run_git(cwd: &Path, args: &[&str]) -> Result<String, String> {
    let mut cmd = Command::new("git");
    cmd.args(args).current_dir(cwd);
    #[cfg(target_os = "windows")]
    cmd.creation_flags(CREATE_NO_WINDOW);

    let out = cmd.output().map_err(|e| format!("Erreur exécution git: {}", e))?;
    if out.status.success() {
        Ok(String::from_utf8_lossy(&out.stdout).trim_end().to_string())
    } else {
        let stderr = String::from_utf8_lossy(&out.stderr).trim().to_string();
        let stdout = String::from_utf8_lossy(&out.stdout).trim().to_string();
        Err(if !stderr.is_empty() { stderr } else { stdout })
    }
}

fn ensure_project_skills_link(repo_path: &Path) {
    let agents_dir = repo_path.join(".agents");
    let _ = fs::create_dir_all(&agents_dir);
    let skills = skills_dir();
    let skill_ref = if repo_path.starts_with(projects_dir()) {
        "../../skills".to_string()
    } else {
        skills.to_string_lossy().replace('\\', "/")
    };
    let payload = json!({
        "entries": [
            { "path": skill_ref }
        ]
    });
    if let Ok(text) = serde_json::to_string_pretty(&payload) {
        let _ = fs::write(agents_dir.join("skills.json"), format!("{}\n", text));
    }
    let agents_md = repo_path.join("AGENTS.md");
    if !agents_md.exists() {
        let md = format!(
            "# Spec Studio Project Agent Instructions\n\nThis project's authoring, grammar, entity modeling, consistency audit, report export, and Git release skills live in the parent Spec Studio skills folder:\n- Path: `{}` (auto-registered in `.agents/skills.json`)\n\nAlways follow:\n- `spec-writing-standard` (short action-verb title + EARS description + RG rules + Given/When/Then criteria)\n- `spec-author` (single status tag lifecycle in `specs/*.yaml`)\n- `entity-studio` (structural entities in `entities/*.yaml`)\n- `spec-check` (audit contradictions, gaps & entity mismatches and save to `.checks/<project>.json`)\n- `spec-check-export` (export saved check findings to a structured Cause & Suggestion Markdown report)\n- `spec-git-release` (Git-native versioning)\n",
            skill_ref
        );
        let _ = fs::write(agents_md, md);
    }
}

fn load_registry() -> Vec<ProjectRecord> {
    let reg_path = registry_file();
    let mut entries: Vec<ProjectRecord> = fs::read_to_string(&reg_path)
        .ok()
        .and_then(|s| serde_json::from_str(&s).ok())
        .unwrap_or_default();

    let forage_dir = projects_dir().join("forage");
    if forage_dir.join("project.yaml").exists() && !entries.iter().any(|e| e.id == "forage") {
        entries.insert(
            0,
            ProjectRecord {
                id: "forage".to_string(),
                name: "Forage (SGPF)".to_string(),
                description: "ENAGEO — Système de Gestion de la Production Forage (DFH)".to_string(),
                path: forage_dir.to_string_lossy().to_string(),
            },
        );
        save_registry(&entries);
    }

    entries
        .into_iter()
        .filter(|e| Path::new(&e.path).exists())
        .collect()
}

fn save_registry(entries: &[ProjectRecord]) {
    if let Ok(text) = serde_json::to_string_pretty(entries) {
        let _ = fs::write(registry_file(), text);
    }
}

fn get_project(project_id: &str) -> Result<ProjectRecord, String> {
    load_registry()
        .into_iter()
        .find(|p| p.id == project_id)
        .ok_or_else(|| format!("Projet introuvable: {}", project_id))
}

fn compute_git_status(repo_path: &Path) -> GitStatus {
    let branch = match run_git(repo_path, &["rev-parse", "--abbrev-ref", "HEAD"]) {
        Ok(b) => b,
        Err(_) => {
            return GitStatus {
                is_git_repo: false,
                branch: String::new(),
                remote_url: String::new(),
                changes: vec![],
                head_hash: String::new(),
                head_message: String::new(),
            };
        }
    };

    let remote_url = run_git(repo_path, &["remote", "get-url", "origin"]).unwrap_or_default();
    let (head_hash, head_message) = run_git(repo_path, &["log", "-1", "--format=%h|||%s"])
        .ok()
        .and_then(|line| {
            let mut parts = line.splitn(2, "|||");
            Some((
                parts.next().unwrap_or("").to_string(),
                parts.next().unwrap_or("").to_string(),
            ))
        })
        .unwrap_or_default();

    let changes = run_git(repo_path, &["status", "--porcelain"])
        .unwrap_or_default()
        .lines()
        .filter(|l| !l.trim().is_empty())
        .map(|line| {
            let code = line.get(0..2).unwrap_or("M").trim().to_string();
            let path = line
                .get(3..)
                .unwrap_or("")
                .trim()
                .trim_matches('"')
                .to_string();
            GitChange {
                code: if code.is_empty() { "M".to_string() } else { code },
                path,
            }
        })
        .collect();

    GitStatus {
        is_git_repo: true,
        branch,
        remote_url,
        changes,
        head_hash,
        head_message,
    }
}

fn yaml_to_json(raw: &str) -> Result<Value, String> {
    let yv: serde_yaml::Value = serde_yaml::from_str(raw).map_err(|e| e.to_string())?;
    serde_json::to_value(yv).map_err(|e| e.to_string())
}

fn json_to_yaml(val: &Value) -> Result<String, String> {
    let mut cleaned = val.clone();
    if let Some(obj) = cleaned.as_object_mut() {
        obj.remove("_rawYaml");
    }
    serde_yaml::to_string(&cleaned).map_err(|e| e.to_string())
}

#[tauri::command]
fn list_projects() -> Result<Value, String> {
    let list: Vec<ProjectWithGit> = load_registry()
        .into_iter()
        .map(|p| {
            let git = compute_git_status(Path::new(&p.path));
            ProjectWithGit {
                id: p.id,
                name: p.name,
                description: p.description,
                path: p.path,
                git,
            }
        })
        .collect();
    Ok(json!({ "projects": list }))
}

#[tauri::command]
fn create_project(payload: CreateProjectPayload) -> Result<Value, String> {
    if payload.name.trim().is_empty() {
        return Err("Le nom du projet est requis.".to_string());
    }
    let id = safe_slug(&payload.name);
    let mut entries = load_registry();
    if entries.iter().any(|e| e.id == id) {
        return Err(format!("Un projet avec l'identifiant \"{}\" existe déjà.", id));
    }

    let mut target_path = projects_dir().join(&id);
    match payload.mode.as_str() {
        "clone" => {
            if payload.repo_url.trim().is_empty() {
                return Err("URL Git requise pour cloner.".to_string());
            }
            if target_path.exists() {
                return Err(format!("Le dossier {} existe déjà.", target_path.display()));
            }
            let mut cmd = Command::new("git");
            cmd.args(["clone", payload.repo_url.trim(), &target_path.to_string_lossy()]);
            #[cfg(target_os = "windows")]
            cmd.creation_flags(CREATE_NO_WINDOW);
            let out = cmd.output().map_err(|e| e.to_string())?;
            if !out.status.success() {
                return Err(String::from_utf8_lossy(&out.stderr).to_string());
            }
        }
        "attach" => {
            let p = PathBuf::from(payload.local_path.trim());
            if !p.exists() {
                return Err("Chemin local introuvable.".to_string());
            }
            target_path = p;
        }
        _ => {
            fs::create_dir_all(&target_path).map_err(|e| e.to_string())?;
            run_git(&target_path, &["init"])?;
            if !payload.repo_url.trim().is_empty() {
                let _ = run_git(&target_path, &["remote", "add", "origin", payload.repo_url.trim()]);
            }
        }
    }

    let _ = fs::create_dir_all(target_path.join("specs"));
    let _ = fs::create_dir_all(target_path.join("entities"));
    ensure_project_skills_link(&target_path);

    let meta_file = target_path.join("project.yaml");
    if !meta_file.exists() {
        let initial_meta = json!({
            "name": payload.name,
            "description": payload.description,
            "modules": [
                { "id": "core", "code": "CORE", "name": "Fonctionnalités Principales", "description": "Module principal" }
            ],
            "actors": [],
            "glossary": []
        });
        let yaml_str = json_to_yaml(&initial_meta)?;
        fs::write(&meta_file, yaml_str).map_err(|e| e.to_string())?;
        if payload.mode == "init" {
            let _ = run_git(&target_path, &["add", "-A"]);
            let _ = run_git(&target_path, &["commit", "-m", &format!("Initialisation du projet {}", payload.name)]);
            let _ = run_git(&target_path, &["tag", "-a", "v0.1.0", "-m", "Initialisation"]);
        }
    }

    let rec = ProjectRecord {
        id: id.clone(),
        name: payload.name,
        description: payload.description,
        path: target_path.to_string_lossy().to_string(),
    };
    entries.push(rec.clone());
    save_registry(&entries);

    Ok(json!({ "project": rec }))
}

#[tauri::command]
fn get_git_status(project_id: String) -> Result<GitStatus, String> {
    let proj = get_project(&project_id)?;
    Ok(compute_git_status(Path::new(&proj.path)))
}

#[tauri::command]
fn get_git_refs(project_id: String) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let repo_path = Path::new(&proj.path);

    let mut tag_map: HashMap<String, Vec<String>> = HashMap::new();
    if let Ok(tag_out) = run_git(
        repo_path,
        &["for-each-ref", "--format=%(objectname:short)|||%(refname:short)|||%(*objectname:short)", "refs/tags"],
    ) {
        for line in tag_out.lines().filter(|l| !l.trim().is_empty()) {
            let parts: Vec<&str> = line.split("|||").collect();
            if parts.len() >= 2 {
                let target = if parts.len() >= 3 && !parts[2].is_empty() { parts[2] } else { parts[0] };
                tag_map.entry(target.to_string()).or_default().push(parts[1].to_string());
            }
        }
    }

    let mut refs = Vec::new();
    if let Ok(log_out) = run_git(repo_path, &["log", "-n", "50", "--format=%H|||%h|||%ai|||%an|||%s"]) {
        for line in log_out.lines().filter(|l| !l.trim().is_empty()) {
            let parts: Vec<&str> = line.split("|||").collect();
            if parts.len() >= 5 {
                let short_hash = parts[1].to_string();
                let tags = tag_map.get(&short_hash).cloned().unwrap_or_default();
                refs.push(GitRef {
                    git_ref: parts[0].to_string(),
                    short_hash,
                    date: parts[2].chars().take(16).collect(),
                    author: parts[3].to_string(),
                    message: parts[4].to_string(),
                    tags,
                });
            }
        }
    }

    Ok(json!({ "refs": refs }))
}

#[tauri::command]
fn git_pull(project_id: String) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let out = run_git(Path::new(&proj.path), &["pull"])?;
    Ok(json!({ "ok": true, "output": if out.is_empty() { "Déjà à jour." } else { &out } }))
}

#[tauri::command]
fn git_set_remote(project_id: String, remote_url: String) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let repo = Path::new(&proj.path);
    if run_git(repo, &["remote", "set-url", "origin", remote_url.trim()]).is_err() {
        run_git(repo, &["remote", "add", "origin", remote_url.trim()])?;
    }
    Ok(json!({ "ok": true, "remoteUrl": remote_url }))
}

#[tauri::command]
fn git_commit(project_id: String, payload: CommitPayload) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let repo = Path::new(&proj.path);
    if payload.message.trim().is_empty() {
        return Err("Un message de commit est requis.".to_string());
    }
    run_git(repo, &["add", "-A"])?;
    let status = run_git(repo, &["status", "--porcelain"])?;
    let commit_out = if !status.is_empty() {
        run_git(repo, &["commit", "-m", payload.message.trim()])?
    } else {
        "Aucune modification à committer.".to_string()
    };
    if let Some(tag) = payload.tag.as_deref().map(str::trim).filter(|t| !t.is_empty()) {
        run_git(repo, &["tag", "-a", tag, "-m", payload.message.trim()])?;
    }
    let push_out = if payload.push {
        run_git(repo, &["push", "--follow-tags"])?
    } else {
        String::new()
    };
    Ok(json!({ "ok": true, "commitOut": commit_out, "pushOut": push_out }))
}

#[tauri::command]
fn get_file_history(project_id: String, rel_path: String) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let mut commits = Vec::new();
    if let Ok(out) = run_git(
        Path::new(&proj.path),
        &["log", "-n", "20", "--format=%H|||%h|||%ai|||%an|||%s", "--", &rel_path],
    ) {
        for line in out.lines().filter(|l| !l.trim().is_empty()) {
            let parts: Vec<&str> = line.split("|||").collect();
            if parts.len() >= 5 {
                commits.push(json!({
                    "ref": parts[0],
                    "shortHash": parts[1],
                    "date": parts[2].chars().take(16).collect::<String>(),
                    "author": parts[3],
                    "message": parts[4],
                }));
            }
        }
    }
    Ok(json!({ "commits": commits }))
}

#[tauri::command]
fn get_snapshot(project_id: String, git_ref: String) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let repo = Path::new(&proj.path);

    if git_ref == "WORKING" {
        let meta_path = repo.join("project.yaml");
        let meta = if meta_path.exists() {
            let raw = fs::read_to_string(&meta_path).map_err(|e| e.to_string())?;
            yaml_to_json(&raw)?
        } else {
            json!({ "name": proj.name, "description": proj.description, "modules": [], "actors": [], "glossary": [] })
        };

        let mut specs: Vec<Value> = Vec::new();
        let specs_dir = repo.join("specs");
        if specs_dir.exists() {
            let mut files: Vec<PathBuf> = fs::read_dir(&specs_dir)
                .map_err(|e| e.to_string())?
                .filter_map(|e| e.ok().map(|x| x.path()))
                .filter(|p| matches!(p.extension().and_then(|s| s.to_str()), Some("yaml" | "yml")))
                .collect();
            files.sort();
            for f in files {
                if let Ok(raw) = fs::read_to_string(&f) {
                    if let Ok(mut parsed) = yaml_to_json(&raw) {
                        if let Some(obj) = parsed.as_object_mut() {
                            if obj.get("id").is_some() {
                                obj.insert("_rawYaml".to_string(), Value::String(raw));
                                specs.push(parsed);
                            }
                        }
                    }
                }
            }
        }

        let mut entities: Vec<Value> = Vec::new();
        let entities_dir = repo.join("entities");
        if entities_dir.exists() {
            let mut files: Vec<PathBuf> = fs::read_dir(&entities_dir)
                .map_err(|e| e.to_string())?
                .filter_map(|e| e.ok().map(|x| x.path()))
                .filter(|p| matches!(p.extension().and_then(|s| s.to_str()), Some("yaml" | "yml")))
                .collect();
            files.sort();
            for f in files {
                if let Ok(raw) = fs::read_to_string(&f) {
                    if let Ok(mut parsed) = yaml_to_json(&raw) {
                        if let Some(obj) = parsed.as_object_mut() {
                            if obj.get("name").is_some() {
                                obj.insert("_rawYaml".to_string(), Value::String(raw));
                                entities.push(parsed);
                            }
                        }
                    }
                }
            }
        }

        return Ok(json!({ "ref": "WORKING", "meta": meta, "specs": specs, "entities": entities }));
    }

    // Historical Git ref read safely via git show
    run_git(repo, &["rev-parse", "--verify", &git_ref])?;
    let files_out = run_git(repo, &["ls-tree", "-r", "--name-only", &git_ref])?;
    let files: Vec<&str> = files_out.lines().filter(|l| !l.trim().is_empty()).collect();

    let meta = if files.contains(&"project.yaml") {
        let raw = run_git(repo, &["show", &format!("{}:project.yaml", git_ref)])?;
        yaml_to_json(&raw)?
    } else {
        json!({ "name": proj.name, "description": proj.description, "modules": [], "actors": [], "glossary": [] })
    };

    let mut specs: Vec<Value> = Vec::new();
    let mut entities: Vec<Value> = Vec::new();

    for rel in files {
        if rel.starts_with("specs/") && (rel.ends_with(".yaml") || rel.ends_with(".yml")) {
            if let Ok(raw) = run_git(repo, &["show", &format!("{}:{}", git_ref, rel)]) {
                if let Ok(mut parsed) = yaml_to_json(&raw) {
                    if let Some(obj) = parsed.as_object_mut() {
                        if obj.get("id").is_some() {
                            obj.insert("_rawYaml".to_string(), Value::String(raw));
                            specs.push(parsed);
                        }
                    }
                }
            }
        } else if rel.starts_with("entities/") && (rel.ends_with(".yaml") || rel.ends_with(".yml")) {
            if let Ok(raw) = run_git(repo, &["show", &format!("{}:{}", git_ref, rel)]) {
                if let Ok(mut parsed) = yaml_to_json(&raw) {
                    if let Some(obj) = parsed.as_object_mut() {
                        if obj.get("name").is_some() {
                            obj.insert("_rawYaml".to_string(), Value::String(raw));
                            entities.push(parsed);
                        }
                    }
                }
            }
        }
    }

    specs.sort_by(|a, b| {
        let sa = a.get("id").and_then(|v| v.as_str()).unwrap_or("");
        let sb = b.get("id").and_then(|v| v.as_str()).unwrap_or("");
        sa.cmp(sb)
    });
    entities.sort_by(|a, b| {
        let sa = a.get("name").and_then(|v| v.as_str()).unwrap_or("");
        let sb = b.get("name").and_then(|v| v.as_str()).unwrap_or("");
        sa.cmp(sb)
    });

    Ok(json!({ "ref": git_ref, "meta": meta, "specs": specs, "entities": entities }))
}

#[tauri::command]
fn save_spec(project_id: String, spec: Value) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let id_raw = spec.get("id").and_then(|v| v.as_str()).ok_or("spec.id manquant")?;
    let spec_id = safe_filename(id_raw)?;
    let dir = Path::new(&proj.path).join("specs");
    fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    let yaml_str = json_to_yaml(&spec)?;
    fs::write(dir.join(format!("{}.yaml", spec_id)), yaml_str).map_err(|e| e.to_string())?;
    Ok(json!({ "ok": true, "spec": spec }))
}

#[tauri::command]
fn delete_spec(project_id: String, spec_id: String) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let clean = safe_filename(&spec_id)?;
    let path = Path::new(&proj.path).join("specs").join(format!("{}.yaml", clean));
    if path.exists() {
        fs::remove_file(path).map_err(|e| e.to_string())?;
    }
    Ok(json!({ "ok": true }))
}

#[tauri::command]
fn save_entity(project_id: String, entity: Value) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let name_raw = entity.get("name").and_then(|v| v.as_str()).ok_or("entity.name manquant")?;
    let clean = safe_filename(name_raw)?;
    let dir = Path::new(&proj.path).join("entities");
    fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    let yaml_str = json_to_yaml(&entity)?;
    fs::write(dir.join(format!("{}.yaml", clean)), yaml_str).map_err(|e| e.to_string())?;
    Ok(json!({ "ok": true, "entity": entity }))
}

#[tauri::command]
fn delete_entity(project_id: String, entity_name: String) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let clean = safe_filename(&entity_name)?;
    let path = Path::new(&proj.path).join("entities").join(format!("{}.yaml", clean));
    if path.exists() {
        fs::remove_file(path).map_err(|e| e.to_string())?;
    }
    Ok(json!({ "ok": true }))
}

#[tauri::command]
fn save_meta(project_id: String, meta: Value) -> Result<Value, String> {
    let proj = get_project(&project_id)?;
    let yaml_str = json_to_yaml(&meta)?;
    fs::write(Path::new(&proj.path).join("project.yaml"), yaml_str).map_err(|e| e.to_string())?;
    Ok(json!({ "ok": true }))
}

#[tauri::command]
fn watch_project(app: AppHandle, state: State<'_, WatcherState>, project_id: String) -> Result<(), String> {
    let proj = get_project(&project_id)?;
    let repo = PathBuf::from(&proj.path);
    let pid = project_id.clone();

    let mut watcher = notify::recommended_watcher(move |res: Result<Event, notify::Error>| {
        if let Ok(event) = res {
            let relevant = event.paths.iter().any(|p| {
                matches!(p.extension().and_then(|e| e.to_str()), Some("yaml" | "yml" | "json"))
            });
            if relevant {
                let _ = app.emit("project-changed", json!({ "projectId": pid }));
            }
        }
    })
    .map_err(|e| e.to_string())?;

    for dir in [repo.clone(), repo.join("specs"), repo.join("entities"), checks_dir()] {
        if dir.exists() {
            let _ = watcher.watch(&dir, RecursiveMode::NonRecursive);
        }
    }

    let mut guard = state.watcher.lock().map_err(|e| e.to_string())?;
    *guard = Some(watcher);
    Ok(())
}

async fn call_llm_json(
    provider: &str,
    api_key: &str,
    model: &str,
    base_url: &str,
    system_prompt: &str,
    user_content: &str,
) -> Result<Value, String> {
    if api_key.is_empty() && provider != "openai-compatible" {
        return Err("Veuillez configurer votre clé API dans les paramètres IA (icône ⚙ IA).".to_string());
    }

    let client = reqwest::Client::new();
    let text = if provider == "gemini" {
        let primary = if model.is_empty() { "gemini-2.5-flash" } else { model };
        let mut candidates: Vec<&str> = vec![primary];
        for fb in ["gemini-2.5-flash-lite", "gemini-2.5-flash"] {
            if fb != primary {
                candidates.push(fb);
            }
        }
        let mut primary_err = String::new();
        let mut success_text: Option<String> = None;

        'outer: for (idx, mdl) in candidates.iter().enumerate() {
            let delays_ms: &[u64] = if idx == 0 { &[1500, 3000, 5000] } else { &[1500] };
            for attempt in 0..=delays_ms.len() {
                let url = format!(
                    "https://generativelanguage.googleapis.com/v1beta/models/{}:generateContent?key={}",
                    mdl, api_key
                );
                let resp = client
                    .post(url)
                    .json(&json!({
                        "systemInstruction": { "parts": [{ "text": system_prompt }] },
                        "contents": [{ "role": "user", "parts": [{ "text": user_content }] }],
                        "generationConfig": { "responseMimeType": "application/json" }
                    }))
                    .send()
                    .await
                    .map_err(|e| e.to_string())?;

                if resp.status().is_success() {
                    let data: Value = resp.json().await.map_err(|e| e.to_string())?;
                    success_text = Some(
                        data["candidates"][0]["content"]["parts"][0]["text"]
                            .as_str()
                            .unwrap_or("{}")
                            .to_string(),
                    );
                    break 'outer;
                }

                let code = resp.status().as_u16();
                let err = resp.text().await.unwrap_or_default();
                let err_str = format!(
                    "Gemini API ({} · {}): {}",
                    code,
                    mdl,
                    err.chars().take(240).collect::<String>()
                );
                if idx == 0 {
                    primary_err = err_str.clone();
                }

                let transient = matches!(code, 503 | 429 | 500);
                if !transient {
                    if idx > 0 && code == 404 {
                        break;
                    }
                    return Err(err_str);
                }
                if attempt < delays_ms.len() {
                    tokio::time::sleep(std::time::Duration::from_millis(delays_ms[attempt])).await;
                }
            }
        }

        match success_text {
            Some(t) => t,
            None => {
                return Err(format!(
                    "Le modèle Gemini est temporairement surchargé (503) malgré les tentatives automatiques. Réessayez dans quelques secondes ou cliquez sur « Charger les modèles » dans ⚙ IA. ({})",
                    primary_err
                ));
            }
        }
    } else {
        let base = if base_url.is_empty() { "https://api.openai.com/v1" } else { base_url };
        let endpoint = format!("{}/chat/completions", base.trim_end_matches('/'));
        let mdl = if model.is_empty() { "gpt-4o-mini" } else { model };
        let mut req = client.post(endpoint).json(&json!({
            "model": mdl,
            "messages": [
                { "role": "system", "content": system_prompt },
                { "role": "user", "content": user_content }
            ],
            "response_format": { "type": "json_object" }
        }));
        if !api_key.is_empty() {
            req = req.bearer_auth(api_key);
        }
        let resp = req.send().await.map_err(|e| e.to_string())?;
        if !resp.status().is_success() {
            let st = resp.status();
            let err = resp.text().await.unwrap_or_default();
            return Err(format!("OpenAI-compatible API ({}): {}", st, err.chars().take(300).collect::<String>()));
        }
        let data: Value = resp.json().await.map_err(|e| e.to_string())?;
        data["choices"][0]["message"]["content"]
            .as_str()
            .unwrap_or("{}")
            .to_string()
    };

    let cleaned = text
        .trim()
        .trim_start_matches("```json")
        .trim_start_matches("```")
        .trim_end_matches("```")
        .trim();
    serde_json::from_str(cleaned).map_err(|e| format!("Réponse JSON IA invalide: {}", e))
}

#[tauri::command]
async fn list_ai_models(payload: AiCheckPayload) -> Result<Value, String> {
    let client = reqwest::Client::new();
    if payload.provider == "gemini" {
        if payload.api_key.is_empty() {
            return Err("Clé API Gemini requise.".to_string());
        }
        let url = format!(
            "https://generativelanguage.googleapis.com/v1beta/models?key={}",
            payload.api_key
        );
        let resp = client.get(url).send().await.map_err(|e| e.to_string())?;
        if !resp.status().is_success() {
            let st = resp.status();
            let err = resp.text().await.unwrap_or_default();
            return Err(format!("Gemini Models ({}): {}", st, err.chars().take(200).collect::<String>()));
        }
        let data: Value = resp.json().await.map_err(|e| e.to_string())?;
        let mut models: Vec<String> = data["models"]
            .as_array()
            .map(|arr| {
                arr.iter()
                    .filter(|m| {
                        m["supportedGenerationMethods"]
                            .as_array()
                            .map(|methods| methods.iter().any(|x| x.as_str() == Some("generateContent")))
                            .unwrap_or(false)
                    })
                    .filter_map(|m| m["name"].as_str())
                    .map(|n| n.trim_start_matches("models/").to_string())
                    .filter(|n| !n.is_empty() && !n.contains("embedding") && !n.contains("tts") && !n.contains("image"))
                    .collect()
            })
            .unwrap_or_default();
        models.sort();
        return Ok(json!({ "models": models }));
    }

    let base = if payload.base_url.is_empty() { "https://api.openai.com/v1" } else { &payload.base_url };
    let endpoint = format!("{}/models", base.trim_end_matches('/'));
    let mut req = client.get(endpoint);
    if !payload.api_key.is_empty() {
        req = req.bearer_auth(&payload.api_key);
    }
    let resp = req.send().await.map_err(|e| e.to_string())?;
    if !resp.status().is_success() {
        let st = resp.status();
        let err = resp.text().await.unwrap_or_default();
        return Err(format!("Models API ({}): {}", st, err.chars().take(200).collect::<String>()));
    }
    let data: Value = resp.json().await.map_err(|e| e.to_string())?;
    let mut models: Vec<String> = data["data"]
        .as_array()
        .map(|arr| arr.iter().filter_map(|m| m["id"].as_str().map(|s| s.to_string())).collect())
        .unwrap_or_default();
    models.sort();
    Ok(json!({ "models": models }))
}

#[tauri::command]
async fn ai_assist(payload: AiAssistPayload) -> Result<Value, String> {
    let system_prompt = if payload.mode == "entity" {
        r#"You are an expert software architect helping design domain entities in YAML for a specification studio.
Always reply ONLY with valid JSON (no markdown fences) matching:
{
  "summary": "short explanation in French",
  "suggestedFields": [{ "name": "camelCase", "type": "String|Number|Date|Boolean|Enum|Ref<Entity>", "required": true, "key": "PK|FK|UQ|", "description": "..." }],
  "suggestedRelations": [{ "target": "EntityName", "cardinality": "1..*|1..1|*..1|*..*", "label": "..." }]
}"#
    } else {
        r#"You are an expert product analyst and software architect helping write formal software specifications in French.
Strictly follow this writing grammar:
- title: short 4-9 word action phrase starting with an infinitive verb (e.g. "Filtrer et lier un puits par contrat").
- description: clear EARS syntax ("Lorsque <contexte>, le système doit <comportement>." or "Le système doit permettre à <acteur> de <action> afin de <objectif>.").
- businessRules: crisp laws prefixed with "RG-...".
- acceptanceCriteria: concrete "Étant donné..., lorsque..., alors..." pass/fail scenarios.
Always reply ONLY with valid JSON (no markdown fences) matching:
{
  "summary": "short explanation in French",
  "title": "concise 4-9 word action title",
  "description": "formal EARS behavioral description",
  "businessRules": ["RG-..."],
  "acceptanceCriteria": ["Étant donné..., lorsque..., alors..."],
  "entities": ["EntityName"],
  "dependencies": ["SPEC-ID"]
}"#
    };

    let user_content = format!(
        "Project context:\n{}\n\nUser request:\n{}",
        serde_json::to_string_pretty(&payload.context).unwrap_or_default(),
        payload.prompt
    );
    let result = call_llm_json(
        &payload.provider,
        &payload.api_key,
        &payload.model,
        &payload.base_url,
        system_prompt,
        &user_content,
    )
    .await?;
    Ok(json!({ "result": result }))
}

#[tauri::command]
async fn ai_chat(payload: AiChatPayload) -> Result<Value, String> {
    let system_prompt = r#"You are the Spec Studio Global AI Copilot for the active software project.
You can:
1. Answer questions clearly in French about specs, entities, dependencies, statuses, and impact analysis.
2. Analyze pasted meeting notes or change requests and propose exact structured updates to specs or entities.

Single lifecycle status rule for specs:
- Normal progression: New -> Validated -> Implemented -> Tested -> Released
- Whenever an already Validated/Implemented/Tested/Released spec changes behavior, set status to "Under Review".

Always reply ONLY with valid JSON (no markdown fences) matching:
{
  "reply": "Clear, helpful concise French response.",
  "proposals": [
    {
      "action": "upsert_spec | upsert_entity",
      "label": "Short human label",
      "reason": "Why this change is proposed",
      "spec": { "id": "PRJ-01", "moduleId": "projets", "subModule": "...", "title": "...", "description": "...", "status": "New|Validated|Under Review|Implemented|Tested|Released", "businessRules": [], "acceptanceCriteria": [], "entities": [], "dependencies": [], "notes": "" },
      "entity": { "name": "Puits", "category": "Référentiels", "description": "...", "fields": [{ "name": "...", "type": "...", "required": true, "key": "", "description": "" }], "relations": [] }
    }
  ]
}
If the user is only asking a question, return "proposals": []."#.to_string();

    let history_text: String = payload
        .messages
        .iter()
        .rev()
        .take(10)
        .collect::<Vec<_>>()
        .into_iter()
        .rev()
        .map(|m| format!("{}: {}", m.role.to_uppercase(), m.content))
        .collect::<Vec<_>>()
        .join("\n\n");

    let user_content = format!(
        "Active Project Snapshot Summary:\n{}\n\nConversation:\n{}",
        serde_json::to_string_pretty(&payload.project_context).unwrap_or_default(),
        history_text
    );

    call_llm_json(
        &payload.provider,
        &payload.api_key,
        &payload.model,
        &payload.base_url,
        &system_prompt,
        &user_content,
    )
    .await
}

#[tauri::command]
fn get_check_report(project_id: String) -> Result<Value, String> {
    let path = check_file_path(&project_id)?;
    if !path.exists() {
        return Ok(json!({ "report": Value::Null }));
    }
    let raw = fs::read_to_string(&path).map_err(|e| e.to_string())?;
    let report: Value = serde_json::from_str(&raw).unwrap_or(Value::Null);
    Ok(json!({ "report": report }))
}

#[tauri::command]
fn save_check_report(project_id: String, report: Value) -> Result<Value, String> {
    let path = check_file_path(&project_id)?;
    let text = serde_json::to_string_pretty(&report).map_err(|e| e.to_string())?;
    fs::write(&path, text).map_err(|e| e.to_string())?;
    Ok(json!({ "ok": true, "report": report }))
}

#[tauri::command]
fn clear_check_report(project_id: String) -> Result<Value, String> {
    let path = check_file_path(&project_id)?;
    if path.exists() {
        fs::remove_file(&path).map_err(|e| e.to_string())?;
    }
    Ok(json!({ "ok": true }))
}

#[tauri::command]
async fn run_ai_check(project_id: String, payload: AiCheckPayload) -> Result<Value, String> {
    let snap = get_snapshot(project_id.clone(), "WORKING".to_string())?;
    let strip_raw = |arr: Option<&Vec<Value>>| -> Vec<Value> {
        arr.map(|v| {
            v.iter()
                .map(|item| {
                    let mut c = item.clone();
                    if let Some(o) = c.as_object_mut() {
                        o.remove("_rawYaml");
                    }
                    c
                })
                .collect()
        })
        .unwrap_or_default()
    };

    let project_context = json!({
        "project": snap["meta"]["name"],
        "description": snap["meta"]["description"],
        "glossary": snap["meta"]["glossary"],
        "entities": strip_raw(snap["entities"].as_array()),
        "specs": strip_raw(snap["specs"].as_array()),
    });

    let system_prompt = r#"You are a rigorous QA & Software Architecture Auditor verifying a software specification repository (specs + structural entities).
Analyze ALL specs together with ALL entities to detect:
1. "contradiction" — Two specs contradict each other (e.g. conflicting workflows, terminology, or blocking rules).
2. "gap" — Missing crucial detail, formula, undefined rule, or missing acceptance criteria / missing dependency.
3. "entity_mismatch" — A spec references an entity or field that does not exist in entities/*.yaml or mismatches types/relations.
4. "clarity" — Ambiguous title/description not following clear action-verb / EARS behavioral phrasing.

Be thorough yet practical — focus on real contradictions, gaps, schema mismatches, and unclear specs.
Always reply ONLY with valid JSON (no markdown fences) matching:
{
  "summary": "Concise 2-3 sentence executive summary of the audit in French.",
  "findings": [
    {
      "id": "chk-01",
      "specId": "PRJ-01",
      "severity": "error | warning | info",
      "category": "contradiction | gap | entity_mismatch | clarity",
      "message": "Clear explanation of the problem in French",
      "suggestion": "Concrete fix recommendation in French",
      "relatedSpecIds": ["REF-09"]
    }
  ]
}"#;

    let user_content = format!(
        "Audit this complete project specification & entity model:\n{}",
        serde_json::to_string_pretty(&project_context).unwrap_or_default()
    );

    let raw = call_llm_json(
        &payload.provider,
        &payload.api_key,
        &payload.model,
        &payload.base_url,
        system_prompt,
        &user_content,
    )
    .await?;

    // Format UTC-ish timestamp via git/system without extra crate
    let checked_at = run_git(Path::new(&get_project(&project_id)?.path), &["log", "-1", "--format=%ci"])
        .ok()
        .map(|_| {
            let secs = std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .map(|d| d.as_secs())
                .unwrap_or(0);
            format!("ts:{}", secs)
        })
        .unwrap_or_else(|| "Maintenant".to_string());

    let report = json!({
        "checkedAt": checked_at,
        "summary": raw.get("summary").and_then(|v| v.as_str()).unwrap_or("Vérification terminée."),
        "findings": raw.get("findings").cloned().unwrap_or_else(|| json!([])),
    });

    let path = check_file_path(&project_id)?;
    let text = serde_json::to_string_pretty(&report).map_err(|e| e.to_string())?;
    fs::write(&path, text).map_err(|e| e.to_string())?;

    Ok(json!({ "report": report }))
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    tauri::Builder::default()
        .manage(WatcherState {
            watcher: Mutex::new(None),
        })
        .invoke_handler(tauri::generate_handler![
            list_projects,
            create_project,
            get_git_status,
            get_git_refs,
            git_pull,
            git_set_remote,
            git_commit,
            get_file_history,
            get_snapshot,
            save_spec,
            delete_spec,
            save_entity,
            delete_entity,
            save_meta,
            watch_project,
            list_ai_models,
            ai_assist,
            ai_chat,
            get_check_report,
            save_check_report,
            clear_check_report,
            run_ai_check,
        ])
        .run(tauri::generate_context!())
        .expect("error while running Spec Studio");
}
