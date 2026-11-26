#!/usr/bin/env python3
"""Collect Bass Noir Logcat and optional AudioFlinger snapshots over ADB."""

import argparse
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import re
import subprocess


def safe_component(text):
    return re.sub(r"[^A-Za-z0-9._-]+", "-", text).strip(".-") or "unknown"


def marker_fields(line):
    if "BassNoirDiag" not in line:
        return {}
    return dict(re.findall(r"(?:^|\s)(event|run_id|experiment_id|step_id|route|depth|awakened)=([^\s]+)", line))


def dump_service(adb, service, destination):
    try:
        with destination.open("w", encoding="utf-8") as output:
            result = subprocess.run(
                [*adb, "shell", "dumpsys", "-t", "4", service],
                stdout=output,
                stderr=subprocess.STDOUT,
                timeout=5,
                check=False,
            )
            if result.returncode:
                output.write(f"\nCollector: ADB returned {result.returncode}\n")
    except (OSError, subprocess.TimeoutExpired) as error:
        with destination.open("a", encoding="utf-8") as output:
            output.write(f"\nCollector: {error}\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output_dir", type=Path)
    parser.add_argument("--serial", help="ADB device serial")
    args = parser.parse_args()
    args.output_dir.mkdir(parents=True, exist_ok=True)
    adb = ["adb", "-s", args.serial] if args.serial else ["adb"]
    captured = set()
    command = [*adb, "logcat", "-v", "threadtime", "-T", "1", "-s", "BassNoirDiag:D"]

    try:
        with ThreadPoolExecutor(max_workers=2) as executor:
            with (args.output_dir / "bassnoir-diag.log").open("a", encoding="utf-8", buffering=1) as log:
                with subprocess.Popen(command, stdout=subprocess.PIPE, text=True, errors="replace") as adb_log:
                    try:
                        for line in adb_log.stdout:
                            log.write(line)
                            marker = marker_fields(line)
                            if (marker.get("event"), marker.get("depth"), marker.get("awakened")) != (
                                "STEP_START", "100", "true"
                            ):
                                continue
                            fields = [marker.get(key) for key in ("run_id", "route", "experiment_id", "step_id")]
                            if not all(fields):
                                continue
                            prefix = "_".join(safe_component(value) for value in fields)
                            if prefix in captured:
                                continue
                            captured.add(prefix)
                            print(f"Collecting dumps for {prefix}", flush=True)
                            for service in ("media.audio_flinger", "media.audio_policy"):
                                destination = args.output_dir / f"{prefix}_{service}.txt"
                                executor.submit(dump_service, adb, service, destination)
                    finally:
                        if adb_log.poll() is None:
                            adb_log.terminate()
    except KeyboardInterrupt:
        return 0
    except OSError as error:
        parser.exit(1, f"{error}\n")
    return adb_log.returncode or 0


if __name__ == "__main__":
    raise SystemExit(main())
