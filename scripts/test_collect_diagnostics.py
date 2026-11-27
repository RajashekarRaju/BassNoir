"""Integration tests for the standalone collector using a fake ADB client."""

from hashlib import sha256
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from uuid import UUID


COLLECTOR = Path(__file__).with_name("collect-diagnostics.py")
FAKE_ADB = """#!/usr/bin/env python3
import os
import sys

mode = os.environ.get("FAKE_MODE", "complete")
run = os.environ["FAKE_RUN"]
route = os.environ["FAKE_ROUTE"]
serial = sys.argv[2]
args = sys.argv[3:]
assert sys.argv[1] == "-s" and serial.startswith("device-")

def emit(event, fields="", run_id=run):
    line = ("11-26 00:30:00.000  123  123 D BassNoirDiag: "
            f"event={event} ts_ms=1795633200000 run_id={run_id} {fields}\\n")
    sys.stdout.buffer.write(line.encode())

if args == ["get-serialno"]:
    print(serial)
elif args == ["shell", "getprop"]:
    print("[ro.product.manufacturer]: [Example]\\n[ro.product.model]: [Test phone]")
    print("[ro.build.version.release]: [17]\\n[ro.build.version.sdk]: [37]")
    print("[ro.build.id]: [TEST.1]\\n[ro.build.fingerprint]: [example/test/17]")
    print("[persist.sys.timezone]: [Asia/Kolkata]")
elif args == ["shell", "date '+%Y-%m-%d %z'"]:
    print("2026-11-26 +0530")
elif args == ["shell", "dumpsys", "-t", "4", "audio"]:
    print("- STREAM_MUSIC:\\n   Muted: false\\n   Min: 0\\n   Max: 25\\n   streamVolume:16\\n"
          "   Current: 2 (speaker): 16\\n   Devices: speaker(2)")
elif args[:3] == ["shell", "dumpsys", "package"] and args[3] in ("com.example.player", "com.spotify.music"):
    print("    versionName=3.4")
elif args == ["shell", "pm", "path", "com.developersbreach.bassnoir"]:
    print("package:/data/app/~~abcd==/com.developersbreach.bassnoir-abcd==/base.apk")
elif args[0] == "pull":
    with open(args[2], "wb") as apk:
        apk.write(b"installed debug APK bytes")
elif args == ["logcat", "-v", "threadtime", "-T", "1", "-s", "BassNoirDiag:D"]:
    sys.stdout.buffer.write(b"--------- beginning of main\\r\\n")
    if mode == "external":
        def external(event, fields):
            emit(event, f"observation_id={run} {fields}", run_id="-")
        emit("AUTO_RUN_START", "")
        external("EXTERNAL_OBSERVER_START", "route=expected:speaker:type=2:id=3")
        external("EXTERNAL_PLAYBACK_CHANGED", "active_count=0")
        external("EXTERNAL_PLAYBACK_CHANGED", "active_count=1")
        external("EXTERNAL_PLAYBACK_CHANGED", "active_count=1")
        external("EXTERNAL_SESSION_OPEN", "session_id=353 identity=VERIFIED_MATCH")
        external("EXTERNAL_OBSERVER_STOP", "terminal=true duration_ms=12000 status=completed resources_released=true")
        sys.exit(0)
    if mode in ("attachment", "spotify"):
        def attachment(event, fields):
            emit(event, f"external_run_id={run} {fields}", run_id="-")
        start = "authorized_session=353 route=expected:speaker:type=2:id=3"
        if mode == "spotify":
            start += " eligibility=spotify_operator sender_identity=UNAVAILABLE"
        attachment("EXTERNAL_ATTACHMENT_START", start)
        attachment("EXTERNAL_ATTACHMENT_CHECKPOINT", "checkpoint=1 session=353")
        attachment("EXTERNAL_ATTACHMENT_CHECKPOINT", "checkpoint=1 session=353")
        attachment("EFFECT_READBACK", "session=353")
        if mode == "spotify":
            attachment("EXTERNAL_ATTACHMENT_RELEASE", "released=true")
        attachment("EXTERNAL_ATTACHMENT_STOP", "terminal=true checkpoints=1 duration_ms=8000 status=completed resources_released=true")
        sys.exit(0)
    if mode == "not_started":
        sys.exit(0)
    emit("AUTO_RUN_START", "route=expected:speaker:type=2:id=3")
    emit("STEP_START", f"route={route} experiment_id=ORIGINAL step_id=4 depth=100 awakened=true",
         run_id="11111111-1111-1111-1111-111111111111")
    for experiment, steps in [("PCM_FULL", 1), ("PCM_HALF", 1), ("ORIGINAL", 6),
                              ("REVERSED", 6), ("INDIVIDUAL", 6)]:
        for step in range(1, steps + 1):
            fields = f"route={route} experiment_id={experiment} step_id={step}"
            emit("STEP_START", f"{fields} depth={'100' if step == 4 else '0'} awakened=true")
            if step == 4:
                emit("STEP_START", f"{fields} depth=100 awakened=true")
            emit("STEP_END", f"{fields} status=valid")
            if mode == "cancelled":
                emit("AUTO_RUN_CANCELLED", 'terminal=true status="user stop" completed_steps=1 resources_released=true')
                sys.exit(0)
            if mode == "incomplete" and step == 4:
                sys.exit(0)
    emit("AUTO_RUN_ERROR", 'recoverable=true reason="an earlier check"')
    emit("AUTO_RUN_COMPLETE", 'terminal=true status="completed" completed_steps=20 resources_released=true')
elif args[:4] == ["shell", "dumpsys", "-t", "4"] and args[4] in ("media.audio_flinger", "media.audio_policy"):
    sys.stdout.buffer.write(f"Snapshot: {args[4]}\\r\\n".encode() + b"unmodified byte: \\xff\\n")
    if mode == "dump_error" and args[4] == "media.audio_policy":
        sys.stderr.write("fake dump failure")
        sys.exit(7)
else:
    raise AssertionError(args)
"""


class CollectorTest(unittest.TestCase):
    def setUp(self):
        self.scratch = tempfile.TemporaryDirectory()
        self.addCleanup(self.scratch.cleanup)
        self.root = Path(self.scratch.name)
        script_dir = self.root / "scripts"
        script_dir.mkdir()
        self.script = shutil.copy2(COLLECTOR, script_dir)
        adb = self.root / "adb"
        adb.write_text(FAKE_ADB)
        adb.chmod(0o700)
        self.archive = self.root / "research-evidence/phase-0/runs"

    def invoke(self, capture, number, *, route="track:speaker:type=2:id=3",
               device="device-a", mode="complete", expected_route=None, extra_args=()):
        run_id = str(UUID(int=number)) if number else None
        env = {**os.environ, "PATH": f"{self.root}:{os.environ['PATH']}", "FAKE_MODE": mode,
               "FAKE_RUN": run_id or "-", "FAKE_ROUTE": route}
        command = [
            sys.executable, self.script, str(capture), "--serial", device, "--phase", "0.6",
            "--purpose", "test fixture", "--commit", "test-build", "--variant", "debug"
        ]
        if expected_route:
            command.extend(("--expected-route", expected_route))
        command.extend(extra_args)
        result = subprocess.run(command, env=env, capture_output=True, text=True, timeout=10)
        return result, run_id

    def verified(self, route, run_id, capture):
        archived = self.archive / route / "2026-11-26" / run_id
        sidecar = json.loads((archived / "run.json").read_text())
        sums = dict(line.split("  ", 1)[::-1] for line in (archived / "SHA256SUMS").read_text().splitlines())
        self.assertEqual({p.name for p in capture.iterdir()} | {"run.json"}, set(sums))
        for name, checksum in sums.items():
            saved = (archived / name).read_bytes()
            self.assertEqual(checksum, sha256(saved).hexdigest())
            if name != "run.json":
                self.assertEqual(checksum, sidecar["sha256"][name])
                self.assertEqual(saved, (capture / name).read_bytes())
        return sidecar

    def test_isolated_runs_can_use_either_route_and_distinguish_identical_models(self):
        previous_hash = None
        for number, actual, archive_route, device in [
            (1, "track:bluetooth_a2dp:type=8:id=22", "bluetooth-earphones", "device-a"),
            (2, "track:speaker:type=2:id=3", "mobile-speaker", "device-a"),
            (3, "track:speaker:type=2:id=3", "mobile-speaker", "device-b"),
        ]:
            capture = self.root / f"stage-{number}"
            result, run_id = self.invoke(capture, number, route=actual, device=device)
            self.assertEqual(result.returncode, 0, result.stderr)
            data = self.verified(archive_route, run_id, capture)
            self.assertEqual(data["valid_steps"], 20)
            self.assertTrue(data["resources_released"])
            self.assertEqual(data["actual_output_route"], actual)
            self.assertEqual(data["media_volume_before"]["streamVolume"], "16")
            self.assertEqual(data["device"]["api_level"], "37")
            self.assertEqual(len(list(capture.glob("*.txt"))), 6)
            self.assertTrue(all(path.read_bytes().endswith(b"\xff\n") for path in capture.glob("*.txt")))
            self.assertNotIn("serial", data["device"])
            identity = data["device"]["id_hash"]
            if previous_hash:
                self.assertEqual(identity == previous_hash, device == "device-a")
            previous_hash = identity

    def test_rejects_nonempty_staging_and_duplicate_archive_without_overwriting(self):
        capture = self.root / "stage"
        result, run_id = self.invoke(capture, 4)
        self.assertEqual(result.returncode, 0, result.stderr)
        original = self.verified("mobile-speaker", run_id, capture)
        reuse, _ = self.invoke(capture, 5)
        self.assertNotEqual(reuse.returncode, 0)
        self.assertIn("non-empty", reuse.stderr)
        duplicate = self.root / "duplicate"
        collision, _ = self.invoke(duplicate, 4)
        self.assertNotEqual(collision.returncode, 0)
        self.assertTrue((duplicate / "bassnoir-diag.log").is_file())
        self.assertEqual(self.verified("mobile-speaker", run_id, capture), original)

    def test_archives_cancelled_and_interrupted_runs(self):
        for number, mode in [(5, "cancelled"), (6, "incomplete")]:
            capture = self.root / mode
            result, run_id = self.invoke(capture, number, mode=mode)
            self.assertNotEqual(result.returncode, 0)
            data = self.verified("mobile-speaker", run_id, capture)
            if mode == "cancelled":
                self.assertEqual(data["terminal_event"], "AUTO_RUN_CANCELLED")
                self.assertEqual(data["completion_status"], "user stop")
                self.assertEqual(data["completed_steps"], 1)
                self.assertTrue(data["resources_released"])
            else:
                self.assertEqual(data["completion_status"], "incomplete")
                self.assertIsNone(data["resources_released"])
                self.assertTrue(data["collector_errors"])

    def test_raw_dump_bytes_are_preserved_when_adb_reports_errors(self):
        capture = self.root / "failed-dump"
        result, run_id = self.invoke(capture, 7, mode="dump_error")
        self.assertNotEqual(result.returncode, 0)
        data = self.verified("mobile-speaker", run_id, capture)
        self.assertEqual(data["completion_status"], "completed")
        self.assertEqual(len(data["collector_errors"]), 3)
        self.assertTrue(all(error["exit_code"] == 7 for error in data["collector_errors"]))

    def test_capture_without_app_start_gets_its_own_archive_id(self):
        capture = self.root / "no-run"
        result, _ = self.invoke(capture, 0, mode="not_started")
        self.assertNotEqual(result.returncode, 0)
        archived = next((self.archive / "unknown-route" / "2026-11-26").iterdir())
        data = self.verified("unknown-route", archived.name, capture)
        self.assertIsNone(data["run_id"])
        self.assertTrue(archived.name.startswith("capture-"))
        self.assertEqual(data["completion_status"], "not_started")

    def test_unexpected_route_is_archived_under_the_observed_route(self):
        capture = self.root / "route-mismatch"
        result, run_id = self.invoke(capture, 8, expected_route="bluetooth-earphones")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Expected route bluetooth-earphones, observed mobile-speaker.", result.stdout)
        data = self.verified("mobile-speaker", run_id, capture)
        self.assertFalse(data["route_expectation_met"])
        self.assertEqual(data["completed_steps"], 20)

    def test_external_observation_has_its_own_events_archive_and_completion_contract(self):
        capture = self.root / "external"
        result, run_id = self.invoke(
            capture, 9, mode="external",
            extra_args=("--kind", "external-session", "--experiment", "B", "--playback-app", "com.example.player")
        )
        self.assertEqual(result.returncode, 0, result.stderr)
        data = self.verified("mobile-speaker", run_id, capture)
        self.assertEqual(data["observation_id"], run_id)
        self.assertEqual(data["observation_duration_ms"], 12_000)
        self.assertEqual(data["experiment"], "B")
        self.assertEqual(data["playback_app_version"], "3.4")
        self.assertEqual(data["observation_events"]["EXTERNAL_SESSION_OPEN"], 1)
        self.assertNotIn("AUTO_RUN_START", data["observation_events"])
        self.assertNotIn("completed_steps", data)
        self.assertIsNone(data["actual_output_route"])
        self.assertEqual(data["archive_route_source"], "observer_expected_media_route")
        self.assertEqual(len(list(capture.glob("*.txt"))), 2)

    def test_external_attachment_captures_preflight_and_unique_checkpoints(self):
        capture = self.root / "attachment"
        result, run_id = self.invoke(
            capture, 10, mode="attachment",
            extra_args=("--kind", "external-attachment", "--experiment", "C", "--playback-app", "com.example.player")
        )
        self.assertEqual(result.returncode, 0, result.stderr)
        data = self.verified("mobile-speaker", run_id, capture)
        self.assertEqual(data["external_run_id"], run_id)
        self.assertEqual(data["recorded_checkpoints"], 1)
        self.assertEqual(data["observation_events"]["EFFECT_READBACK"], 1)
        self.assertEqual(len(list(capture.glob("*.txt"))), 4)
        self.assertNotIn("completed_steps", data)

    def test_spotify_attachment_verifies_installed_apk_and_captures_release(self):
        capture = self.root / "spotify"
        apk = self.root / "debug.apk"
        apk.write_bytes(b"installed debug APK bytes")
        result, run_id = self.invoke(capture, 11, mode="spotify", extra_args=(
            "--kind", "external-attachment", "--experiment", "C", "--playback-app", "com.spotify.music", "--apk", str(apk)
        ))
        self.assertEqual(result.returncode, 0, result.stderr)
        data = self.verified("mobile-speaker", run_id, capture)
        self.assertEqual(data["installed_apk_sha256"], data["apk_sha256"])
        self.assertEqual(data["attachment_start"]["sender_identity"], "UNAVAILABLE")
        self.assertEqual(len(list(capture.glob("*.txt"))), 8)

    def test_spotify_attachment_archives_apk_mismatch_without_starting_capture(self):
        capture = self.root / "spotify-mismatch"
        apk = self.root / "debug.apk"
        apk.write_bytes(b"different APK bytes")
        result, _ = self.invoke(capture, 12, mode="spotify", extra_args=(
            "--kind", "external-attachment", "--experiment", "A", "--playback-app", "com.spotify.music", "--apk", str(apk)
        ))
        self.assertNotEqual(result.returncode, 0)
        archived = next((self.archive / "mobile-speaker" / "2026-11-26").iterdir())
        data = self.verified("mobile-speaker", archived.name, capture)
        self.assertNotEqual(data["installed_apk_sha256"], data["apk_sha256"])
        self.assertEqual(data["completion_status"], "not_started")
        self.assertEqual((capture / "bassnoir-diag.log").stat().st_size, 0)


if __name__ == "__main__":
    unittest.main()
