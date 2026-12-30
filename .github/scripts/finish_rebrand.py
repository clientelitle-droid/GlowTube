from pathlib import Path
import os

replacements = [
    ("ic_flow_badge_glyph", "ic_glowplayer_badge_glyph"),
    ("ic_flow_badge_shape", "ic_glowplayer_badge_shape"),
    ("ic_flow_logo", "ic_glowplayer_logo"),
    ("flow_neuro_brain", "glowplayer_neuro_brain"),
]
extensions = {".xml", ".kt", ".kts", ".java", ".json", ".md", ".yml", ".yaml", ".txt", ".properties"}
for path in list(Path(".").rglob("*")):
    if not path.is_file() or ".git" in path.parts or path.as_posix().startswith(".github/workflows/"):
        continue
    if path.suffix.lower() in extensions:
        try:
            old = path.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue
        new = old
        for a, b in replacements:
            new = new.replace(a, b)
        if new != old:
            path.write_text(new, encoding="utf-8")

for current, dirs, files in os.walk(".", topdown=False):
    base = Path(current)
    for name in files:
        old = base / name
        new_name = name
        for a, b in replacements:
            new_name = new_name.replace(a, b)
        if new_name != name:
            old.rename(base / new_name)
