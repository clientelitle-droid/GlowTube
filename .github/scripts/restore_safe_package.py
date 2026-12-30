from pathlib import Path
import os, shutil

old = "io.github.aedev.flow"
new = "io.github.clientelitle.glowplayer"
text_ext = {".kt", ".kts", ".java", ".xml", ".gradle", ".properties", ".toml", ".json", ".md", ".txt", ".yml", ".yaml"}

# Rebrand only the Android/Kotlin package namespace. Never replace the Kotlin
# Flow API: kotlinx.coroutines.flow.Flow is a real library type.
for p in list(Path(".").rglob("*")):
    if not p.is_file() or ".git" in p.parts or ".github" in p.parts:
        continue
    if p.suffix.lower() in text_ext:
        try: before = p.read_text(encoding="utf-8")
        except UnicodeDecodeError: continue
        after = before.replace(old, new)
        if p.name == "build.gradle.kts" and p.parent.name == "app":
            after = after.replace('namespace = "io.github.aedev.flow"', 'namespace = "io.github.clientelitle.glowplayer"')
            after = after.replace("versionCode = 20", "versionCode = 21")
            after = after.replace('versionName = "3.0.5"', 'versionName = "3.0.6"')
        if after != before:
            p.write_text(after, encoding="utf-8")

# Move source package folders to match the new namespace.
for current, dirs, files in os.walk(".", topdown=False):
    base = Path(current)
    if base.name == "flow" and base.parent.name == "aedev" and base.parent.parent.name == "github" and base.parent.parent.parent.name == "io":
        dest = base.parent.parent.parent / "github" / "clientelitle" / "glowplayer"
        dest.parent.mkdir(parents=True, exist_ok=True)
        if dest.exists():
            shutil.copytree(base, dest, dirs_exist_ok=True)
            shutil.rmtree(base)
        else:
            shutil.move(str(base), str(dest))
        try:
            base.parent.rmdir()
            base.parent.parent.rmdir()
        except OSError:
            pass

# Rename schema/resource path components containing the old namespace.
for current, dirs, files in os.walk(".", topdown=False):
    base = Path(current)
    for name in files:
        renamed = name.replace(old, new)
        if renamed != name:
            (base / name).rename(base / renamed)
    for name in dirs:
        renamed = name.replace(old, new)
        if renamed != name:
            (base / name).rename(base / renamed)
