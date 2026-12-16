#!/usr/bin/env python3
"""Check tracked artifacts and inline local Markdown links without requiring local archives."""
from pathlib import Path
import re
import subprocess
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parents[1]
GENERATED = {"build", ".gradle", ".kotlin", "__pycache__", ".idea"}
LOCAL_ROOTS = {"work", "research-share", "bassnoir-run", "captures"}
LOCAL_NAMES = {"local.properties", ".DS_Store"}
LINK = re.compile(r"\]\((<[^>]+>|[^\s)]+)(?:\s+\"[^\"]*\")?\)")


def check(root, paths):
    errors = []
    for name in paths:
        path = Path(name)
        if (set(path.parts) & GENERATED or path.parts[0] in LOCAL_ROOTS
                or path.name in LOCAL_NAMES or path.suffix in {".apk", ".aab", ".pyc", ".pyo"}):
            errors.append(f"Local/generated artifact is tracked: {name}")
        source = root / path
        if path.suffix != ".md" or not source.is_file():
            continue
        fenced = False
        for number, line in enumerate(source.read_text().splitlines(), 1):
            if line.lstrip().startswith(("```", "~~~")):
                fenced = not fenced
                continue
            if fenced:
                continue
            for match in LINK.finditer(line):
                target = urlsplit(match.group(1).strip("<>"))
                if target.scheme or target.netloc or not target.path:
                    continue
                destination = (source.parent / unquote(target.path)).resolve()
                # A clean clone must not rely on ignored evidence or host-local paths.
                try:
                    relative = destination.relative_to(root.resolve())
                except ValueError:
                    errors.append(f"{name}:{number}: Link leaves repository: {target.path}")
                    continue
                if relative.parts and relative.parts[0] in LOCAL_ROOTS:
                    errors.append(f"{name}:{number}: Link requires local archive: {target.path}")
                elif not destination.exists():
                    errors.append(f"{name}:{number}: Missing local link: {target.path}")
    return errors


if __name__ == "__main__":
    paths = subprocess.check_output(["git", "ls-files", "-z"], cwd=ROOT).decode().split("\0")
    errors = check(ROOT, [path for path in paths if path])
    if errors:
        raise SystemExit("\n".join(errors))
    print("Repository artifact and inline local documentation-link checks passed.")
