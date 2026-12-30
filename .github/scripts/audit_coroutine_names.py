from pathlib import Path
for p in Path("app/src").rglob("*"):
    if p.suffix not in {".kt", ".kts", ".java"} or not p.is_file():
        continue
    try: lines=p.read_text(encoding="utf-8").splitlines()
    except UnicodeDecodeError: continue
    for n,line in enumerate(lines,1):
        if "GlowPlayer" in line or "glowplayer" in line:
            if "io.github.clientelitle.glowplayer" not in line and "package io.github.clientelitle.glowplayer" not in line:
                print(f"{p}:{n}:{line.strip()[:240]}")
