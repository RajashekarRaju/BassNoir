#!/usr/bin/env python3
"""Verify real native status UI on an unlocked English API 33+ device, preserving user settings.

Build/install :app:assembleDebug and :app:assembleDebugAndroidTest first. Never clears app data,
authorizes audio attachment or runs a host audio-preflight responder. Keep the device idle.
"""
import argparse
import hashlib
import json
import runpy
import subprocess
import uuid
from pathlib import Path

PACKAGE = "com.developersbreach.bassnoir"
PERMISSION = "android.permission.POST_NOTIFICATIONS"
policy = runpy.run_path(str(Path(__file__).with_name("verify-onboarding-permissions.py")))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--evidence", type=Path, required=True)
    args = parser.parse_args()
    args.evidence.mkdir(parents=True, exist_ok=False)

    def adb(*command):
        return subprocess.check_output(["adb", "-s", args.serial, *command])

    def shell(*command):
        return adb("shell", *command).decode()

    def preference_hash():
        return hashlib.sha256(adb("exec-out", "run-as", PACKAGE, "cat",
                                  "files/datastore/bass_noir.preferences_pb")).hexdigest()

    if int(shell("getprop", "ro.build.version.sdk")) < 33:
        raise ValueError("This native verification suite requires API 33+")
    files = shell("run-as", PACKAGE, "ls", "files").splitlines()
    if "spotify-home" in files and shell("run-as", PACKAGE, "ls", "files/spotify-home").strip():
        raise ValueError("Finish verified audio cleanup first; supervised protocol directory is not empty")
    before = policy["permission_state"](shell("dumpsys", "package", PACKAGE))
    screen_timeout = shell("settings", "get", "system", "screen_off_timeout").strip()
    original_hash = preference_hash()
    (args.evidence / "before.json").write_text(json.dumps({
        **before, "preferences_sha256": original_hash, "screen_off_timeout": screen_timeout,
    }, indent=2))
    review_id = uuid.uuid4().hex
    try:
        shell("pm", "grant", PACKAGE, PERMISSION)
        shell("settings", "put", "system", "screen_off_timeout", "600000")
        shell("input", "keyevent", "KEYCODE_WAKEUP")
        shell("wm", "dismiss-keyguard")
        shell("cmd", "statusbar", "collapse")
        result = shell("am", "instrument", "-w", "-e", "notificationReviewId", review_id, "-e", "class",
                       "com.developersbreach.bassnoir.production.ui.StatusNotificationRuntimeTest,"
                       "com.developersbreach.bassnoir.production.ui.NativeActionsTest",
                       PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner")
        (args.evidence / "native-tests.txt").write_text(result)
        print(result, flush=True)
        if "OK (" not in result or "FAILURES" in result:
            raise RuntimeError("Native notification verification failed; inspect evidence")
    finally:
        try:
            captures = adb("exec-out", "run-as", PACKAGE, "tar", "-cf", "-", "files/notification-review/" + review_id)
            (args.evidence / "captures.tar").write_bytes(captures)
        finally:
            if screen_timeout == "null":
                shell("settings", "delete", "system", "screen_off_timeout")
            else:
                shell("settings", "put", "system", "screen_off_timeout", screen_timeout)
            shell("pm", "grant" if before["granted"] else "revoke", PACKAGE, PERMISSION)
            shell("pm", "clear-permission-flags", PACKAGE, PERMISSION, "user-set", "user-fixed")
            for flag in before["flags"]:
                shell("pm", "set-permission-flags", PACKAGE, PERMISSION, policy["FLAGS"][flag])
            after = policy["permission_state"](shell("dumpsys", "package", PACKAGE))
            restored_hash = preference_hash()
            restored_timeout = shell("settings", "get", "system", "screen_off_timeout").strip()
            (args.evidence / "restored.json").write_text(json.dumps({
                **after, "preferences_sha256": restored_hash, "screen_off_timeout": restored_timeout,
            }, indent=2))
            if before != after or restored_hash != original_hash or screen_timeout != restored_timeout:
                raise RuntimeError("Original permission/preferences were not fully restored; inspect evidence")


if __name__ == "__main__":
    main()
