#!/usr/bin/env python3
"""One-time, conservative rebrand of the imported Android source as Glow Player."""
from pathlib import Path
import os
import shutil

ROOT = Path(".")
SKIP_DIRS = {".git", ".gradle", "build", ".idea"}
SKIP_PARTS = {"LICENSE", "NOTICE", "licenses", "third_party"}
TEXT_SUFFIXES = {
    ".kt", ".kts", ".java", ".xml", ".json", ".md", ".yml", ".yaml",
    ".properties", ".toml", ".txt", ".pro", ".gradle", ".sh", ".py",
    ".html", ".css", ".js", ".svg", ".cfg", ".ini", ".sql"
}
REPLACEMENTS = [
    ("https://github.com/clientelitle-droid/Flow", "https://github.com/clientelitle-droid/GlowTube"),
    ("clientelitle-droid/Flow", "clientelitle-droid/GlowTube"),
    ("io.github.aedev.flow", "io.github.clientelitle.glowplayer"),
    ("io/github/aedev/flow", "io/github/clientelitle/glowplayer"),
    ("io.github.aedev.Flow", "io.github.clientelitle.GlowPlayer"),
    ("Theme.Flow", "Theme.GlowPlayer"),
    ("Flow", "GlowPlayer"),
    ("FLOW", "GLOWPLAYER"),
    ("flow.", "glowplayer."),
    ("flow_", "glowplayer_"),
    ("_flow_", "_glowplayer_"),
    ("-flow-", "-glow-player-"),
    ("ic_launcher_flow_", "ic_launcher_glowplayer_"),
    ("ic_fg_flow_", "ic_fg_glowplayer_"),
    ("flow_play", "glowplayer_play"),
    ("flow_light", "glowplayer_light"),
]

def skipped(path: Path) -> bool:
    parts = set(path.parts)
    return bool(parts & SKIP_DIRS) or any(part in SKIP_PARTS or part.startswith("LICENSE") for part in path.parts)

# Rewrite textual source, resources, tests, build metadata and documentation.
for path in list(ROOT.rglob("*")):
    if not path.is_file() or skipped(path) or path.suffix.lower() not in TEXT_SUFFIXES:
        continue
    if path.as_posix().startswith(".github/workflows/") or path.as_posix() == ".github/scripts/cleanup_branding.py":
        continue
    try:
        original = path.read_text(encoding="utf-8")
    except (UnicodeDecodeError, OSError):
        continue
    updated = original
    for old, new in REPLACEMENTS:
        updated = updated.replace(old, new)
    if updated != original:
        path.write_text(updated, encoding="utf-8")

# Match source directory layout to the new Kotlin namespace; Gradle compiles by source set,
# but keeping paths aligned makes the repository coherent for future maintenance.
for current, dirs, files in os.walk(ROOT, topdown=False):
    base = Path(current)
    if skipped(base):
        continue
    for name in files:
        old_path = base / name
        if skipped(old_path):
            continue
        new_name = name
        for old, new in [
            ("io.github.aedev.flow", "io.github.clientelitle.glowplayer"),
            ("io.github.aedev.flow", "io.github.clientelitle.glowplayer"),
            ("Flow", "GlowPlayer"),
            ("ic_launcher_flow_", "ic_launcher_glowplayer_"),
            ("ic_fg_flow_", "ic_fg_glowplayer_"),
            ("flow_play", "glowplayer_play"),
            ("flow_light", "glowplayer_light"),
        ]:
            new_name = new_name.replace(old, new)
        if new_name != name:
            old_path.rename(base / new_name)
    for name in dirs:
        old_path = base / name
        if skipped(old_path):
            continue
        new_name = name
        if name == "aedev" and "io" in base.parts and "github" in base.parts:
            new_name = "clientelitle"
        if name == "flow" and "io" in base.parts and "github" in base.parts:
            new_name = "glowplayer"
        if new_name != name:
            old_path.rename(base / new_name)

# Remove imported upstream development diary; it is not part of the app or user documentation.
shutil.rmtree(ROOT / ".github" / "nightly-notes", ignore_errors=True)
(ROOT / ".glowplayer-branding-cleaned").write_text("Glow Player branding cleanup completed.\n", encoding="utf-8")
print("Branding cleanup complete.")
