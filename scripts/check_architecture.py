#!/usr/bin/env python3
"""Check the repository's literal production module edges, imports, and main string names."""

import json
import re
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
PREFIX = "com.developersbreach.bassnoir."
DOMAIN = PREFIX + "production.domain."
PROJECT_EDGE = re.compile(r'\bproject\s*\(\s*"(:[^"]+)"')
IMPORT = re.compile(r"^import\s+(\S+)", re.MULTILINE)


def check(root: Path) -> list[str]:
    errors = []
    strings = {}
    graph = json.loads((root / "gradle/module-boundaries.json").read_text())
    for module, allowed in graph.items():
        directory = root.joinpath(*module[1:].split(":"))
        build = directory / "build.gradle.kts"
        edges = set(PROJECT_EDGE.findall(build.read_text()))
        for edge in sorted(edges - set(allowed)):
            errors.append(f"{module}: disallowed literal project dependency {edge}")
        main = directory / "src/main"
        if module.startswith(":feature:"):
            name = {"home": "Home", "servicestatus": "ServiceStatus"}[module.split(":")[-1]]
            feature_path = main / "java" / Path(*PREFIX.strip(".").split(".")) / "feature" / module.split(":")[-1]
            for role in ("ViewModel", "StateMapper", "State", "Event"):
                contract = name + role
                path = feature_path / (contract + ".kt")
                declaration = r"\bfun\b" if role == "StateMapper" else r"\b(?:class|interface)\s+" + contract + r"\b"
                if not path.is_file() or not re.search(declaration, path.read_text()):
                    errors.append(f"{module}: missing feature-root {contract}.kt declaration")
        for source in sorted(main.rglob("*.kt")):
            text = source.read_text()
            relative = source.relative_to(main)
            di = "di" in relative.parts
            for declared in re.findall(r"\b(?:class|interface)\s+(\w+(?:State|Event|Effect))\b", text):
                if module.startswith(":feature:") and declared.startswith(name) and declared != source.stem:
                    errors.append(f"{source.relative_to(root)}: {declared} needs its own named file")
            for imported in IMPORT.findall(text):
                if imported == "org.koin.dsl.module" and not di:
                    errors.append(f"{source.relative_to(root)}: Koin definitions belong in di")
                if imported.startswith("androidx.datastore.") and module != ":core:datastore":
                    errors.append(f"{source.relative_to(root)}: AndroidX DataStore is owned by core:datastore")
                if module.startswith(":feature:"):
                    feature = PREFIX + "feature." + module.split(":")[-1] + "."
                    own = imported.startswith(feature)
                    core = imported.startswith(PREFIX + "core.") or imported.startswith(DOMAIN)
                    pure = source.stem.endswith("Screen") or any(
                        p in {"components", "rendering"} for p in source.relative_to(main).parts
                    )
                    if imported.startswith(PREFIX) and not (own or core):
                        errors.append(f"{source.relative_to(root)}: cross-owner import {imported}")
                    if imported.startswith("androidx.compose.material3."):
                        errors.append(f"{source.relative_to(root)}: use Noir design components")
                    if pure and (imported.startswith((DOMAIN, "androidx.lifecycle.", "org.koin."))
                                 or imported.endswith("ViewModel")):
                        errors.append(f"{source.relative_to(root)}: non-presentation import {imported}")
                elif module in {":core:audio", ":core:designsystem", ":core:navigation"}:
                    if module == ":core:audio":
                        permitted = imported.startswith((
                            DOMAIN, PREFIX + "core.audio.di.", PREFIX + "core.datastore.",
                        ))
                        forbidden_platform = imported.startswith(("android.", "androidx.compose."))
                    else:
                        permitted = imported.startswith(PREFIX + module[1:].replace(":", ".") + ".")
                        forbidden_platform = False
                    if (imported.startswith(PREFIX) and not permitted) or forbidden_platform:
                        errors.append(f"{source.relative_to(root)}: disallowed core import {imported}")
            if module.startswith(":feature:") and re.search(
                r'\b(?:NoirText|NoirNotice|NoirMenuItem)\(\s*"|\bcontentDescription\s*=\s*"', text
            ):
                errors.append(f"{source.relative_to(root)}: authored UI copy must use resources")
        if module == ":session-fixture":
            continue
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
    print("Architecture checks passed for module, feature, DI, storage, design and string ownership rules.")
