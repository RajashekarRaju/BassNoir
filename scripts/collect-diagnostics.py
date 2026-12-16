#!/usr/bin/env python3
"""Capture one Bass Noir diagnostic execution and archive its verified raw files."""

import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone
from hashlib import sha256
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
from uuid import UUID, uuid4
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError


ROOT = Path(__file__).resolve().parents[1]
ARCHIVE = ROOT / "research-evidence/phase-0/runs"
LOG_NAME = "bassnoir-diag.log"
BASS_NOIR_PACKAGE = "com.developersbreach.bassnoir"
SERVICES = ("media.audio_flinger", "media.audio_policy")
DUMP_EXPERIMENTS = {"ORIGINAL", "REVERSED", "INDIVIDUAL"}
TERMINAL_EVENTS = {"AUTO_RUN_COMPLETE", "AUTO_RUN_CANCELLED", "AUTO_RUN_ERROR"}
FIELDS = re.compile(r'(?:^|\s)(\w+)=("[^"]*"|\S+)')
VOLUME_FIELDS = {"Muted", "Min", "Max", "streamVolume", "Current", "Devices"}


def safe_component(text):
    return re.sub(r"[^A-Za-z0-9._-]+", "-", text).strip(".-") or "unknown"


def marker_fields(line):
    if "BassNoirDiag:" not in line:
        return {}
    message = line.split("BassNoirDiag:", 1)[1]
    return {key: value.strip('"') for key, value in FIELDS.findall(message)}


def archive_route(route):
    if route is None:
        return "unknown-route"
    kind = route.split(":")[1]
    return {"speaker": "mobile-speaker", "bluetooth_a2dp": "bluetooth-earphones"}.get(
        kind, safe_component(kind)
    )


class DiagnosticRun:
    id_field = "run_id"
    start_event = "AUTO_RUN_START"
    terminal_events = TERMINAL_EVENTS
    ready_label = "automated run"

    def __init__(self):
        self.start = {}
        self.terminal = {}
        self.routes = []
        self.steps = {}
        self.capture_id = f"capture-{uuid4()}"

    @property
    def run_id(self):
        return self.start.get(self.id_field)

    @property
    def route(self):
        return self.routes[0] if self.routes else None

    def observe(self, marker):
        event = marker.get("event")
        if not self.run_id and event == self.start_event:
            candidate = marker.get(self.id_field, "")
            try:
                if str(UUID(candidate)) != candidate:
                    return False
            except ValueError:
                return False
            self.start = marker
        if not self.run_id or marker.get(self.id_field) != self.run_id:
            return False
        for field in ("route", "observed_route"):
            route = marker.get(field, "")
            if route.startswith("track:") and route not in self.routes:
                self.routes.append(route)
        if event == "STEP_END":
            self.steps[(marker.get("experiment_id"), marker.get("step_id"))] = marker.get("status")
        if event in self.terminal_events and marker.get("terminal") == "true":
            self.terminal = marker
        return True

    def snapshot_request(self, marker):
        if (marker.get("event"), marker.get("depth"), marker.get("awakened")) != (
            "STEP_START", "100", "true"
        ) or marker.get("experiment_id") not in DUMP_EXPERIMENTS:
            return None
        fields = [marker.get(key) for key in ("run_id", "route", "experiment_id", "step_id")]
        if not all(fields):
            return None
        return "_".join(safe_component(value) for value in fields)

    def completed(self, metadata):
        count = metadata["completed_steps"]
        return count > 0 and metadata["valid_steps"] == count

    def summary(self, device):
        try:
            zone = ZoneInfo(device["timezone"])
        except (KeyError, ValueError, ZoneInfoNotFoundError):
            zone = device.get("offset")
        try:
            started_at = datetime.fromtimestamp(int(self.start["ts_ms"]) / 1000, zone or timezone.utc)
        except (KeyError, ValueError, OSError, OverflowError):
            started_at = None
        local_date = (
            started_at.date().isoformat() if started_at and zone else device.get("date") or "unknown-date"
        )
        valid_steps = sum(status == "valid" for status in self.steps.values())
        count = self.terminal.get("completed_steps", "")
        released = self.terminal.get("resources_released")
        return {
            "run_id": self.run_id,
            "archive_id": self.run_id or self.capture_id,
            "device_log_date": local_date,
            "started_at": started_at.isoformat() if started_at else None,
            "actual_output_route": self.route,
            "observed_output_routes": self.routes,
            "completion_status": self.terminal.get("status") or (
                "incomplete" if self.run_id else "not_started"
            ),
            "terminal_event": self.terminal.get("event"),
            "step_end_count": len(self.steps),
            "valid_steps": valid_steps,
            "completed_steps": int(count) if count.isdecimal() else valid_steps,
            "completed_steps_source": "terminal_marker" if count.isdecimal() else "valid_step_end_markers",
            "resources_released": released == "true" if released in ("true", "false") else None,
        }


class ExternalObservationRun(DiagnosticRun):
    id_field = "observation_id"
    start_event = "EXTERNAL_OBSERVER_START"
    terminal_events = {"EXTERNAL_OBSERVER_STOP"}
    ready_label = "external observation"

    def __init__(self):
        super().__init__()
        self.events = {}
        self.expected_media_route = None

    def observe(self, marker):
        category = marker.get("event", "")
        if not category.startswith("EXTERNAL_") or not super().observe(marker):
            return False
        self.events[category] = self.events.get(category, 0) + 1
        if marker.get("route", "").startswith("expected:"):
            self.expected_media_route = self.expected_media_route or marker["route"]
        return True

    def snapshot_request(self, marker):
        active = marker.get("active_count", "")
        if marker.get("event") == "EXTERNAL_PLAYBACK_CHANGED" and active.isdecimal() and int(active) > 0:
            return f"{self.run_id}_external_first_active"
        return None

    def summary(self, device):
        data = super().summary(device)
        for key in ("step_end_count", "valid_steps", "completed_steps", "completed_steps_source"):
            del data[key]
        duration = self.terminal.get("duration_ms", "")
        return {
            **data,
            "observation_id": self.run_id,
            "observation_duration_ms": int(duration) if duration.isdecimal() else None,
            "observation_events": self.events,
            "stop_reason": self.terminal.get("reason"),
            "observer_expected_media_route": self.expected_media_route,
        }

    def completed(self, metadata):
        return metadata["observation_duration_ms"] is not None


class ExternalAttachmentRun(ExternalObservationRun):
    id_field = "external_run_id"
    start_event = "EXTERNAL_ATTACHMENT_START"
    terminal_events = {"EXTERNAL_ATTACHMENT_STOP"}
    ready_label = "external attachment test"

    def observe(self, marker):
        if not DiagnosticRun.observe(self, marker):
            return False
        category = marker.get("event", "")
        self.events[category] = self.events.get(category, 0) + 1
        if marker.get("route", "").startswith("expected:"):
            self.expected_media_route = self.expected_media_route or marker["route"]
        return True

    def snapshot_request(self, marker):
        if marker.get("event") == self.start_event:
            return f"{self.run_id}_attachment_preflight"
        if self.start.get("eligibility") == "spotify_operator" and (
            (marker.get("event") == "EXTERNAL_ATTACHMENT_RELEASE" and marker.get("released") == "true")
            or marker.get("event") in self.terminal_events
        ):
            stage = "release" if marker.get("event") == "EXTERNAL_ATTACHMENT_RELEASE" else "terminal"
            return f"{self.run_id}_attachment_{stage}"
        if marker.get("event") == "EXTERNAL_ATTACHMENT_CHECKPOINT":
            checkpoint = marker.get("checkpoint", "")
            if checkpoint.isdecimal():
                return f"{self.run_id}_attachment_checkpoint_{checkpoint}"
        return None

    def summary(self, device):
        result = super().summary(device)
        result["external_run_id"] = result.pop("observation_id")
        count = self.terminal.get("checkpoints", "")
        result["recorded_checkpoints"] = int(count) if count.isdecimal() else None
        if self.start.get("eligibility") == "spotify_operator":
            result["attachment_start"] = self.start
        return result

    def completed(self, metadata):
        return super().completed(metadata) and bool(metadata["recorded_checkpoints"])


def reserve_capture(path):
    if path is None:
        return Path(tempfile.mkdtemp(prefix="bassnoir-"))
    path = path.expanduser().absolute()
    if path.is_symlink() or path.resolve().is_relative_to(ARCHIVE.resolve()):
        raise ValueError("Use a separate capture directory outside the raw archive.")
    path.mkdir(mode=0o700, parents=True, exist_ok=True)
    if any(path.iterdir()):
        raise ValueError("Capture directory is non-empty. Choose a fresh directory for each run.")
    path.chmod(0o700)
    return path


def command_text(command, label, errors):
    try:
        result = subprocess.run(command, capture_output=True, text=True, errors="replace", timeout=10)
        if result.returncode:
            errors.append({"operation": label, "exit_code": result.returncode, "stderr": result.stderr.strip()})
            return ""
        return result.stdout.strip()
    except (OSError, subprocess.TimeoutExpired) as error:
        errors.append({"operation": label, "message": str(error)})
        return ""


def device_context(adb, errors):
    properties = command_text([*adb, "shell", "getprop"], "getprop", errors)
    props = dict(re.findall(r"^\[([^]]+)\]: \[(.*)\]$", properties, re.M))
    serial = command_text([*adb, "get-serialno"], "get-serialno", errors)
    device_date = command_text([*adb, "shell", "date '+%Y-%m-%d %z'"], "device_date", errors)
    try:
        local_clock = datetime.strptime(device_date, "%Y-%m-%d %z")
    except ValueError:
        local_clock = None
    return {
        "id_hash": sha256(serial.encode()).hexdigest()[:16] if serial else None,
        "manufacturer": props.get("ro.product.manufacturer"),
        "model": props.get("ro.product.model"),
        "android_release": props.get("ro.build.version.release"),
        "api_level": props.get("ro.build.version.sdk"),
        "build_id": props.get("ro.build.id"),
        "build_fingerprint": props.get("ro.build.fingerprint"),
        "timezone": props.get("persist.sys.timezone", ""),
        "date": local_clock.date().isoformat() if local_clock else None,
        "offset": local_clock.tzinfo if local_clock else None,
    }


def media_volume(adb, label, errors):
    body = command_text([*adb, "shell", "dumpsys", "-t", "4", "audio"], label, errors)
    stream = re.search(r"(?m)^\s*- STREAM_MUSIC:\n((?:[ \t]+[^\n]*\n?)+)", body)
    fields = {}
    if stream:
        for line in stream[1].splitlines():
            key, separator, value = line.strip().partition(":")
            if separator and key in VOLUME_FIELDS:
                fields[key] = value.strip()
    if not fields:
        errors.append({"operation": label, "message": "STREAM_MUSIC volume fields unavailable"})
    return fields


def dump_service(adb, service, destination):
    with destination.open("xb") as output:
        try:
            result = subprocess.run(
                [*adb, "shell", "dumpsys", "-t", "4", service], stdout=output,
                stderr=subprocess.PIPE, timeout=7
            )
        except (OSError, subprocess.TimeoutExpired) as error:
            return {"operation": service, "file": destination.name, "message": str(error)}
    with destination.open("rb") as output:
        first_lines = output.read(1024)
    if result.returncode or result.stderr or not first_lines.strip() or first_lines.startswith(
        (b"DUMP TIMEOUT", b"Can't find service")
    ):
        return {
            "operation": service, "file": destination.name, "exit_code": result.returncode,
            "stderr": result.stderr.decode(errors="replace").strip(),
            "message": "Check whether this snapshot contains a usable dump."
        }
    return None


def collect(adb, capture, log, run, errors):
    seen = set()
    pending = []
    command = [*adb, "logcat", "-v", "threadtime", "-T", "1", "-s", "BassNoirDiag:D"]
    with ThreadPoolExecutor(max_workers=2) as executor:
        try:
            with tempfile.TemporaryFile() as stderr, subprocess.Popen(
                command, stdout=subprocess.PIPE, stderr=stderr
            ) as process:
                print(f"Ready. Start one {run.ready_label}. Capture: {capture}", flush=True)
                try:
                    for raw_line in process.stdout:
                        log.write(raw_line)
                        marker = marker_fields(raw_line.decode(errors="replace"))
                        if not run.observe(marker):
                            continue
                        prefix = run.snapshot_request(marker)
                        if prefix and prefix not in seen:
                            seen.add(prefix)
                            print(f"Collecting native snapshots for {prefix}", flush=True)
                            pending.extend(
                                executor.submit(dump_service, adb, service, capture / f"{prefix}_{service}.txt")
                                for service in SERVICES
                            )
                        if run.terminal:
                            break
                    if not run.terminal:
                        return_code = process.wait(timeout=5)
                        stderr.seek(0)
                        errors.append({
                            "operation": "logcat", "message": "Stream ended before the terminal marker.",
                            "exit_code": return_code, "stderr": stderr.read().decode(errors="replace").strip(),
                        })
                finally:
                    if process.poll() is None:
                        process.terminate()
                        try:
                            process.wait(timeout=5)
                        except subprocess.TimeoutExpired:
                            process.kill()
        except KeyboardInterrupt:
            errors.append({"operation": "logcat", "message": "Collector interrupted by operator."})
        except (OSError, subprocess.TimeoutExpired) as error:
            errors.append({"operation": "logcat", "message": str(error)})
    for snapshot in pending:
        try:
            error = snapshot.result()
        except OSError as failure:
            error = {"operation": "snapshot_write", "message": str(failure)}
        if error:
            errors.append(error)


def digest(path):
    result = sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            result.update(chunk)
    return result.hexdigest()


def installed_apk_digest(adb, errors):
    paths = command_text([*adb, "shell", "pm", "path", BASS_NOIR_PACKAGE], "installed_apk_path", errors)
    base = re.findall(r"(?m)^package:(/[A-Za-z0-9_/.=+~-]+/base\.apk)$", paths)
    if len(base) != 1:
        errors.append({"operation": "installed_apk", "message": "A unique installed base APK was unavailable."})
        return None
    with tempfile.TemporaryDirectory(prefix="bassnoir-apk-") as directory:
        apk = Path(directory) / "base.apk"
        command_text([*adb, "pull", base[0], str(apk)], "installed_apk_pull", errors)
        if not apk.is_file():
            return None
        return digest(apk)


def archive_run(capture, metadata, archive_root=ARCHIVE):
    route = metadata.get("archive_route") or archive_route(metadata["actual_output_route"])
    date = metadata["device_log_date"]
    destination = archive_root / route / date / metadata["archive_id"]
    destination.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
    destination.mkdir(mode=0o700)
    sums = {}
    for source in sorted(capture.iterdir()):
        if source.is_symlink() or not source.is_file():
            raise ValueError(f"Unexpected entry in capture: {source.name}")
        copied = destination / source.name
        with source.open("rb") as original, copied.open("xb") as output:
            shutil.copyfileobj(original, output)
        sums[source.name] = digest(source)
        if digest(copied) != sums[source.name]:
            raise OSError(f"Checksum mismatch for {source.name}")
    with (destination / "run.json").open("x", encoding="utf-8") as manifest:
        json.dump({**metadata, "sha256": sums}, manifest, indent=2)
        manifest.write("\n")
    sums["run.json"] = digest(destination / "run.json")
    with (destination / "SHA256SUMS").open("x", encoding="utf-8") as manifest:
        for name, checksum in sorted(sums.items()):
            manifest.write(f"{checksum}  {name}\n")
    return destination


def external_metadata(run, experiment, package, adb, before, errors):
    package_data = (
        command_text([*adb, "shell", "dumpsys", "package", package], "playback_app_version", errors)
        if package else ""
    )
    version = re.search(r"(?m)^\s*versionName=(.+)$", package_data)
    media_route = before.get("Devices", "")
    device_type = re.fullmatch(r"([A-Za-z_0-9]+)\([0-9a-fA-F]+\)", media_route)
    # Stream routing is context, not the actual route of any anonymized participant.
    route = run.expected_media_route
    if not route and device_type:
        kind = {"bt_a2dp": "bluetooth_a2dp"}.get(device_type[1], device_type[1])
        route = f"expected:{kind}"
    return {
        "kind": "external-attachment" if isinstance(run, ExternalAttachmentRun) else "external-session",
        "experiment": experiment,
        "playback_app": package,
        "playback_app_version": version[1] if version else None,
        "archive_route": archive_route(route),
        "archive_route_source": (
            "observer_expected_media_route" if run.expected_media_route
            else "system_media_stream_before" if device_type else "unknown"
        ),
        "native_snapshot_trigger": (
            "attachment start and user measurement checkpoints" if isinstance(run, ExternalAttachmentRun)
            else "first non-empty public playback snapshot"
        ),
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output_dir", type=Path, nargs="?", help="new or empty staging directory")
    parser.add_argument("--serial", help="ADB device serial")
    parser.add_argument("--phase", default="0.6", help="development phase")
    parser.add_argument("--purpose", default="automated diagnostics")
    parser.add_argument("--commit", help="commit used to build the installed APK (defaults to current HEAD)")
    parser.add_argument("--variant", default="debug", help="variant of the installed APK")
    parser.add_argument("--apk", type=Path, help="installed APK file for a reproducible SHA-256")
    parser.add_argument("--expected-route", help="expected archive route, e.g. mobile-speaker")
    parser.add_argument("--kind", choices=("automated", "external-session", "external-attachment"), default="automated")
    parser.add_argument("--experiment", help="label for an external observation experiment")
    parser.add_argument("--playback-app", help="package intentionally used for an external observation")
    parser.add_argument("--verify-installed-apk", action="store_true", help="compare the installed base APK with --apk")
    args = parser.parse_args()
    external = args.kind != "automated"
    if external and not args.experiment:
        parser.error("External run kinds require --experiment")
    if not external and (args.experiment or args.playback_app):
        parser.error("--experiment and --playback-app require an external run kind")
    if args.playback_app and not re.fullmatch(r"[A-Za-z_][A-Za-z0-9_.]*", args.playback_app):
        parser.error("--playback-app must be an Android package name")
    verify_apk = args.verify_installed_apk or args.playback_app == "com.spotify.music" and args.kind == "external-attachment"
    if verify_apk and args.apk is None:
        parser.error("Installed APK verification requires --apk")
    adb = ["adb", "-s", args.serial] if args.serial else ["adb"]
    errors = []
    os.umask(0o077)
    try:
        apk_hash = digest(args.apk) if args.apk else None
        capture = reserve_capture(args.output_dir)
        log = (capture / LOG_NAME).open("xb", buffering=0)
    except (OSError, ValueError) as error:
        parser.error(str(error))
    run = {
        "automated": DiagnosticRun,
        "external-session": ExternalObservationRun,
        "external-attachment": ExternalAttachmentRun,
    }[args.kind]()
    device = {}
    before = after = {}
    commit = args.commit
    installed_hash = None
    try:
        with log:
            commit = commit or command_text(["git", "-C", str(ROOT), "rev-parse", "HEAD"], "git_commit", errors)
            device = device_context(adb, errors)
            before = media_volume(adb, "media_volume_before", errors)
            if verify_apk:
                installed_hash = installed_apk_digest(adb, errors)
                if installed_hash != apk_hash:
                    errors.append({"operation": "installed_apk", "message": "Installed and local APK checksums differ or are unavailable."})
                    print("Installed APK verification failed. Archiving without starting capture.", flush=True)
            if not verify_apk or installed_hash == apk_hash:
                collect(adb, capture, log, run, errors)
            after = media_volume(adb, "media_volume_after", errors)
    except KeyboardInterrupt:
        errors.append({"operation": "collector", "message": "Interrupted during metadata collection."})
    extra = external_metadata(run, args.experiment, args.playback_app, adb, before, errors) if external else {}
    route = extra.get("archive_route") if external else archive_route(run.route)
    metadata = {
        **run.summary(device),
        **extra,
        "phase": args.phase,
        "purpose": args.purpose,
        "git_commit": commit or None,
        "build_variant": args.variant,
        "apk_sha256": apk_hash,
        **({"installed_apk_sha256": installed_hash} if verify_apk else {}),
        "device": {key: value for key, value in device.items() if key != "offset"},
        "expected_output_route": args.expected_route,
        "route_expectation_met": (
            route == args.expected_route if args.expected_route and route != "unknown-route" else None
        ),
        "media_volume_before": before,
        "media_volume_after": after,
        "collector_errors": errors,
    }
    try:
        destination = archive_run(capture, metadata)
    except (OSError, ValueError) as error:
        parser.exit(1, f"Archive failed. Raw staging files remain in {capture}. {error}\n")
    print(f"Archived {metadata['completion_status']} run: {destination}", flush=True)
    if external:
        print(f"Observation events: {sum(run.events.values())}. Collector errors: {len(errors)}.", flush=True)
    else:
        print(f"Valid steps: {metadata['valid_steps']}. Collector errors: {len(errors)}.", flush=True)
    if args.expected_route and metadata["route_expectation_met"] is not True:
        print(f"Expected route {args.expected_route}, observed {route}.", flush=True)
    complete = (
        metadata["completion_status"] == "completed"
        and run.completed(metadata)
        and metadata["resources_released"] is True
        and (not args.expected_route or metadata["route_expectation_met"] is True)
        and not errors
    )
    return 0 if complete else 1


if __name__ == "__main__":
    raise SystemExit(main())
