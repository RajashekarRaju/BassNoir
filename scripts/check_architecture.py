#!/usr/bin/env python3
"""Check the repository's literal production module edges, imports, and main string names."""

import re
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
PREFIX = "com.developersbreach.bassnoir."
UI_CORE = {":core:audio", ":core:designsystem", ":core:navigation", ":core:ui"}
EDGES = {
    ":app": {":core:audio", ":core:designsystem", ":core:navigation", ":feature:home", ":feature:servicestatus"},
    ":core:audio": set(),
    ":core:designsystem": set(),
    ":core:navigation": set(),
    ":core:ui": {":core:audio"},
    ":feature:home": UI_CORE,
    ":feature:servicestatus": UI_CORE,
}
DOMAIN = PREFIX + "production.domain."
PROJECT_EDGE = re.compile(r'\bproject\s*\(\s*"(:[^"]+)"')
IMPORT = re.compile(r"^import\s+(\S+)", re.MULTILINE)


def check(root: Path) -> list[str]:
    errors = []
    strings = {}
    for module, allowed in EDGES.items():
        directory = root.joinpath(*module[1:].split(":"))
        build = directory / "build.gradle.kts"
        edges = set(PROJECT_EDGE.findall(build.read_text()))
        for edge in sorted(edges - allowed):
            errors.append(f"{module}: disallowed literal project dependency {edge}")
        main = directory / "src/main"
        for source in sorted(main.rglob("*.kt")):
            for imported in IMPORT.findall(source.read_text()):
                if module.startswith(":feature:"):
                    feature = PREFIX + "feature." + module.split(":")[-1] + "."
                    own = imported.startswith(feature)
                    core = imported.startswith(PREFIX + "core.") or imported.startswith(DOMAIN)
                    pure = source.stem.endswith("Screen") or any(
                        p in {"components", "rendering"} for p in source.relative_to(main).parts
                    )
                    if imported.startswith(PREFIX) and not (own or core):
                        errors.append(f"{source.relative_to(root)}: cross-owner import {imported}")
                    if pure and (imported.startswith(DOMAIN) or imported.startswith("androidx.lifecycle.")
                                 or imported.endswith("ViewModel")):
                        errors.append(f"{source.relative_to(root)}: non-presentation import {imported}")
                elif module in {":core:audio", ":core:designsystem", ":core:navigation"}:
                    if module == ":core:audio":
                        permitted = imported.startswith(DOMAIN)
                        forbidden_platform = imported.startswith(("android.", "androidx.compose."))
                    else:
                        permitted = imported.startswith(PREFIX + module[1:].replace(":", ".") + ".")
                        forbidden_platform = False
                    if (imported.startswith(PREFIX) and not permitted) or forbidden_platform:
                        errors.append(f"{source.relative_to(root)}: disallowed core import {imported}")
        for resource in sorted((main / "res/values").glob("*.xml")):
            for item in ElementTree.parse(resource).getroot():
                if item.tag not in {"string", "plurals", "string-array"}:
                    continue
                name = item.attrib["name"]
                if name in strings:
                    errors.append(f"{resource.relative_to(root)}: {name} also owned by {strings[name]}")
                strings[name] = resource.relative_to(root)
    return errors


if __name__ == "__main__":
    violations = check(ROOT)
    if violations:
        raise SystemExit("\n".join(violations))
    print("Architecture checks passed for literal project edges, production imports, and main string ownership.")
