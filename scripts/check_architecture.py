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


def audio_runtime_errors(root: Path) -> list[str]:
    """Guard native execution boundaries without implying native compatibility verification."""
    errors = []
    runtime = root / "app/src/debug/java/com/developersbreach/bassnoir/production/audio"
    if not runtime.exists():
        return errors
    android = "{http://schemas.android.com/apk/res/android}"
    manifest = ElementTree.parse(root / "app/src/debug/AndroidManifest.xml").getroot()
    application = manifest.find("application")
    components = {item.get(android + "name"): item for item in application}
    service = components.get(".production.audio.AudioProcessingService")
    stop = components.get(".production.audio.AudioStopReceiver")
    if service is None or any(service.get(android + name) != value for name, value in (
        ("exported", "false"), ("stopWithTask", "false"), ("foregroundServiceType", "specialUse"),
    )):
        errors.append("audio runtime: execution service must be private, specialUse and receive task-removal cleanup")
    if service is not None and not any(
        item.get(android + "name") == "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
        and item.get(android + "value") for item in service.findall("property")
    ):
        errors.append("audio runtime: specialUse requires a concrete manifest explanation")
    if stop is None or stop.get(android + "exported") != "false":
        errors.append("audio runtime: stop receiver must be private")
    service_source = runtime / "AudioProcessingService.kt"
    if service_source.exists():
        text = service_source.read_text()
        if "override fun onTaskRemoved" not in text or "PlaybackIntent.CancelRequest" not in text:
            errors.append("audio runtime: task removal must explicitly cancel the authoritative request")
    backend = runtime / "SessionPlaybackBackend.kt"
    if backend.exists():
        text = backend.read_text()
        guard = runtime / "AudioCrashGuard.kt"
        if "AudioCrashGuard.install" not in text or "nativeWork {" not in text or not guard.exists():
            errors.append("audio runtime: native ownership requires serialized fatal-exception cleanup")
        elif "previous.uncaughtException(thread, error)" not in guard.read_text():
            errors.append("audio runtime: fatal cleanup must delegate the original exception to Android")
    for source in runtime.glob("*.kt"):
        text = source.read_text()
        if re.search(r"^import android\.media\.(?:AudioRecord|MediaRecorder)\b", text, re.M):
            errors.append(f"{source.relative_to(root)}: playback monitoring must not open microphone input")
        if re.search(r"\bSTART_(?:STICKY|REDELIVER_INTENT)\b", text):
            errors.append(f"{source.relative_to(root)}: audio execution must not restore a request")
        if re.search(r"DynamicsProcessing\(\s*[^,]+,\s*0\s*[,)]", text):
            errors.append(f"{source.relative_to(root)}: Session 0 processing is forbidden")
    return errors


def check(root: Path) -> list[str]:
    errors = audio_runtime_errors(root)
    strings = {}
    graph = json.loads((root / "gradle/module-boundaries.json").read_text())
    discovered = {":feature:" + p.parent.name for p in (root / "feature").glob("*/build.gradle.kts")}
    for missing in sorted(discovered - graph.keys()):
        errors.append(f"{missing}: missing module boundary declaration")
    visiting, visited = set(), set()
    def visit(module):
        if module in visiting:
            errors.append(f"{module}: cyclic module dependency")
            return
        if module in visited:
            return
        visiting.add(module)
        for dependency in graph.get(module, []):
            visit(dependency)
        visiting.remove(module)
        visited.add(module)
    for module in graph:
        visit(module)
    for module, allowed in graph.items():
        directory = root.joinpath(*module[1:].split(":"))
        build = directory / "build.gradle.kts"
        edges = set(PROJECT_EDGE.findall(build.read_text()))
        if module.startswith(":feature:"):
            for edge in edges:
                if not edge.startswith(":core:"):
                    errors.append(f"{module}: features may depend only on core modules, found {edge}")
        for edge in sorted(edges - set(allowed)):
            errors.append(f"{module}: disallowed literal project dependency {edge}")
        main = directory / "src/main"
        if module.startswith(":feature:"):
            feature_path = main / "java" / Path(*PREFIX.strip(".").split(".")) / "feature" / module.split(":")[-1]
            viewmodels = sorted(feature_path.rglob("*ViewModel.kt"))
            names = [path.stem.removesuffix("ViewModel") for path in viewmodels]
            if not names:
                errors.append(f"{module}: no destination ViewModel contracts")
            for vm, name in zip(viewmodels, names):
                if vm.parent != feature_path:
                    errors.append(f"{module}: {vm.stem} must be at feature root")
                di_text = "\n".join(p.read_text() for p in (feature_path / "di").glob("*.kt"))
                if name + "ViewModel" not in di_text:
                    errors.append(f"{module}: {name}ViewModel needs module-owned DI registration")
                for role in ("ViewModel", "StateMapper", "State", "Event"):
                    contract = name + role
                    path = feature_path / (contract + ".kt")
                    declaration = r"\bfun\b" if role == "StateMapper" else r"\b(?:class|interface)\s+" + contract + r"\b"
                    if not path.is_file() or not re.search(declaration, path.read_text()):
                        errors.append(f"{module}: missing feature-root {contract}.kt declaration")
                    elif role == "Event" and not re.search(r"\bsealed\s+(?:interface|class)\s+" + contract + r"\b", path.read_text()):
                        errors.append(f"{module}: {contract} must be sealed")
            for mapper in feature_path.rglob("*Mapper.kt"):
                if mapper.parent != feature_path:
                    errors.append(f"{module}: {mapper.stem} must be at feature root")
            if not any((feature_path / "di").glob("*.kt")):
                errors.append(f"{module}: missing module-owned di definitions")
        for source in sorted(main.rglob("*.kt")):
            text = source.read_text()
            relative = source.relative_to(main)
            di = "di" in relative.parts
            if module != ":session-fixture" and re.search(r"PreviewPlaybackBackend|AtlasFixtures|\bfeasibility\.", text):
                errors.append(f"{source.relative_to(root)}: debug-only code referenced from main")
            for declared in re.findall(r"\b(?:class|interface)\s+(\w+(?:State|Event|Effect))\b", text):
                if module.startswith(":feature:") and any(declared.startswith(prefix) for prefix in names) and declared != source.stem:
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
                    if imported.startswith(("android.app.Notification", "androidx.core.app.Notification")):
                        errors.append(f"{source.relative_to(root)}: native notification delivery belongs to app")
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
                r'\b(?:NoirText|NoirNotice|NoirMenuItem|NoirPrimaryButton|NoirSettingRow|NoirSettingSwitch|NoirInformationRow)\(\s*"|\bcontentDescription\s*=\s*"', text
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
