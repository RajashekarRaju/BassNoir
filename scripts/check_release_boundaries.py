#!/usr/bin/env python3
"""Verify packaged debug/release separation. Pass a local SDK aapt2 executable."""
import argparse
import re
import subprocess
from zipfile import ZipFile

DEBUG_ONLY = (
    b"PreviewPlaybackBackend", b"AtlasFixtures", b"AppPreviewGalleryKt", b"NoirComponentGalleryKt", b"PreviewGalleryCase", b"HomePreviewsKt", b"FeasibilityActivity", b"DiagnosticSession",
    b"EffectPanelProbeActivity", b"PanelProbeReceiver", b"AndroidAudioProbe",
    b"BassBoostProbe", b"EqualizerProbe", b"AudioSpectrumMonitor",
    b"ExternalSessionObserver", b"ExternalAttachment", b"SpotifyAttachment", b"FixtureCaptureService",
    b"AudioExecutionHost", b"AudioCrashGuard", b"ReferenceDynamicsProfile",
    b"SessionPlaybackBackend", b"ReferenceDynamicsEffect", b"AudioProcessingService", b"AudioStopReceiver",
    b"FixtureHomeBackend", b"FixtureHomeDialogKt", b"SupervisedPlaybackBackend",
)
PROBE_PERMISSIONS = {
    "android.permission.RECORD_AUDIO", "android.permission.MODIFY_AUDIO_SETTINGS",
    "android.permission.FOREGROUND_SERVICE", "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
    "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION",
}


def inspect(aapt, apk):
    manifest = subprocess.check_output([aapt, "dump", "badging", apk], text=True)
    with ZipFile(apk) as archive:
        dex = b"".join(archive.read(name) for name in archive.namelist() if name.endswith(".dex"))
    return set(re.findall(r"^uses-permission: name='([^']+)'", manifest, re.M)), manifest, dex


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("aapt2")
    parser.add_argument("debug_apk")
    parser.add_argument("release_apk")
    args = parser.parse_args()
    debug_perms, debug_manifest, debug_dex = inspect(args.aapt2, args.debug_apk)
    release_perms, release_manifest, release_dex = inspect(args.aapt2, args.release_apk)
    missing = [x.decode() for x in DEBUG_ONLY if x not in debug_dex]
    leaked = [x.decode() for x in DEBUG_ONLY if x in release_dex]
    if missing or leaked:
        raise SystemExit(f"Debug markers missing: {missing}. Release markers leaked: {leaked}.")
    if not PROBE_PERMISSIONS <= debug_perms or PROBE_PERMISSIONS & release_perms:
        raise SystemExit("Unexpected debug or release probe permissions.")
    if not all("android.permission.POST_NOTIFICATIONS" in permissions for permissions in (debug_perms, release_perms)):
        raise SystemExit("Optional notification permission must be declared independently in both builds.")
    if ("Bass Noir Diagnostics" not in debug_manifest or "FeasibilityActivity" in release_manifest
            or ".MainActivity" not in release_manifest):
        raise SystemExit("Unexpected launcher packaging.")
    print("Packaged diagnostic and simulation boundaries passed.")
