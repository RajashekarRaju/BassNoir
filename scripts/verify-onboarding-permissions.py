#!/usr/bin/env python3
"""Run real onboarding notification permission UI on one device, preserving app data and permission choice.

Build/install :app:assembleDebug and :app:assembleDebugAndroidTest first. Requires an unlocked
English-language device on API 33+, completed initial setup, inactive supervised audio, and the debug APK.
"""
import argparse
import hashlib
import json
import re
import subprocess
import uuid
from pathlib import Path

PACKAGE = "com.developersbreach.bassnoir"
PERMISSION = "android.permission.POST_NOTIFICATIONS"
FLAGS = {"USER_SET": "user-set", "USER_FIXED": "user-fixed"}


def permission_state(dump):
    user = re.search(r"    User 0:.*?(?=    User \d+:|\nQueries:|\Z)", dump, re.S)
    if not user:
        raise ValueError("Device's primary user permission state could not be read")
    match = re.search(re.escape(PERMISSION) + r": granted=(true|false), flags=\[([^]]*)\]", user[0])
    if not match:
        raise ValueError("Install the updated debug app declaring POST_NOTIFICATIONS first")
    flags = {flag.strip() for flag in match[2].split("|") if flag.strip()}
    if flags & {"POLICY_FIXED", "SYSTEM_FIXED"}:
        raise ValueError("Permission is policy controlled; refusing to change it for this test")
    return {"granted": match[1] == "true", "flags": sorted(flags & FLAGS.keys())}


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

    if int(shell("getprop", "ro.build.version.sdk").strip()) < 33:
        raise ValueError("This native dialog suite requires Android 13 or later")
    files = shell("run-as", PACKAGE, "ls", "files").splitlines()
    if "spotify-home" in files and shell("run-as", PACKAGE, "ls", "files/spotify-home").strip():
        raise ValueError("Supervised audio protocol directory is not empty; complete verified cleanup first")
    before = permission_state(shell("dumpsys", "package", PACKAGE))
    preferences = adb("exec-out", "run-as", PACKAGE, "cat", "files/datastore/bass_noir.preferences_pb")
    preference_hash = hashlib.sha256(preferences).hexdigest()
    (args.evidence / "before.json").write_text(json.dumps({**before, "preferences_sha256": preference_hash}, indent=2))
    review_id = uuid.uuid4().hex
    try:
        for method in ("nativeDialogDismissalDenialRetrySettingsAndRecreation", "nativeGrantSurvivesActivityRecreation"):
            shell("pm", "revoke", PACKAGE, PERMISSION)
            shell("pm", "clear-permission-flags", PACKAGE, PERMISSION, "user-set", "user-fixed")
            shell("input", "keyevent", "KEYCODE_WAKEUP")
            shell("cmd", "statusbar", "collapse")
            result = shell("am", "instrument", "-w", "-e", "permissionReviewId", review_id, "-e", "class",
                           "com.developersbreach.bassnoir.production.ui.OnboardingPermissionRuntimeTest#" + method,
                           PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner")
            (args.evidence / (method + ".txt")).write_text(result)
            print(result, flush=True)
            if "OK (" not in result or "FAILURES" in result:
                raise RuntimeError("Native permission suite failed; inspect evidence")
    finally:
        try:
            captures = adb("exec-out", "run-as", PACKAGE, "tar", "-cf", "-", "files/onboarding-review/permission-runtime/" + review_id)
            (args.evidence / "captures.tar").write_bytes(captures)
        finally:
            shell("pm", "grant" if before["granted"] else "revoke", PACKAGE, PERMISSION)
            shell("pm", "clear-permission-flags", PACKAGE, PERMISSION, "user-set", "user-fixed")
            for flag in before["flags"]:
                shell("pm", "set-permission-flags", PACKAGE, PERMISSION, FLAGS[flag])
            after = permission_state(shell("dumpsys", "package", PACKAGE))
            after_hash = hashlib.sha256(adb("exec-out", "run-as", PACKAGE, "cat",
                                           "files/datastore/bass_noir.preferences_pb")).hexdigest()
            (args.evidence / "restored.json").write_text(json.dumps({**after, "preferences_sha256": after_hash}, indent=2))
            if before != after or preference_hash != after_hash:
                raise RuntimeError("Verification did not restore the original permission/settings; inspect evidence")


if __name__ == "__main__":
    main()
