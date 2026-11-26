# Phase 0.7.1 observation record

The [public API research](public-api.md) separates the SDK contract from AOSP implementation
details. This record covers the tests actually run on Android and the reach of their evidence.

## Controlled fixture on Android

The cases ran on November 27, 2026 in a clean Android 17 / API 37 Google Play emulator,
build `CE2A.260420.051.A2`. The debug APK was built from `377bece`. The observer and fixture
ran under distinct Android UIDs. Phase 0.6 was Dormant. The guest routed the fixture tone
to the virtual built-in speaker (route type 2), with emulator host audio disabled. All
seven completed fixture observations released both registrations and reported no collector
errors. In each first-active AudioFlinger snapshot, the active track's native session ID
matched the fixture's own log, and playback effect-chain counts were zero at that instant.

| Case | Android observation | First native session | Private run ID |
| --- | --- | --- | --- |
| A | The initial public query was empty. A playback callback saw one active record with media/music attributes after start. Both announcement counts were zero. | 73 | `6f17d01a-0445-4ed3-a141-c4fb9f5e3c5c` |
| A_BEFORE | The fixture started before registration. The initial public query already saw one active record. Both announcement counts were zero. | 81 | `8681a553-7786-4f6b-8483-ca850be81bf0` |
| B | One package-targeted OPEN and one CLOSE carried session 89. Android exposed the fixture's opted-in sender package and UID for both deliveries. | 89 | `220f2dc4-3767-402f-ad36-4faa10451d46` |
| B_PRIVATE | Both package-targeted actions carried session 97. Sender package and UID were unavailable with identity sharing off. | 97 | `3751c00e-24aa-4e6f-a8b0-28857cf9e81d` |
| C | The lab received the fixture's implicit OPEN and CLOSE with matching sender identity. Android delivered separate system broadcasts to MusicFX. | 105 | `a79c4c44-f611-4b48-b4ad-a07d35640632` |
| D | The lab saw OPEN 113, CLOSE 113, OPEN 121 and CLOSE 121 in order. The fixture recorded 121 as the recreated AudioTrack's ID. | 113 | `02d25470-d912-4fcc-b729-eeb746aa3cea` |
| E | The lab classified unmatched CLOSE, missing ID, zero ID, inconsistent sender, and repeated OPEN and CLOSE. It accepted the valid OPEN/CLOSE pair for 129. The first-active and supplemental after-playback AudioFlinger dumps both showed zero playback effect chains. | 129 | `9ea4d778-b683-4932-9bbe-effe4972f950` |

The native IDs in A and A_BEFORE came from the fixture and AudioFlinger. The ordinary app
playback API supplied active counts and attributes with no native ID or package identity.

For C, the resolver reported `com.android.musicfx/.ControlPanelReceiver` as a manifest
candidate. The lab logged two original deliveries with fixture sender identity and
`IMPLICIT` provenance. `AS.MusicFxHelper` logged opening and closing session 105.
Android's broadcast history showed additional OPEN and CLOSE records from the system UID
targeted and delivered to MusicFX with that same session ID. The history also listed
the original fixture records as delivered to AudioService, the Bass Noir runtime receiver,
and MusicFX. It displays the MusicFX target in the stored intent of those fixture records
as well. Caller identity, receiver lists, the fixture's send records and the observer's
received intents distinguish the two paths. These are observations of this Android image
with its installed system app.

## Ordinary playback

Chrome played a local, generated 24-second WAV through its standard HTML audio control.
The sample was mono PCM at 48 kHz with a steady 187 Hz tone. No account or commercial
media was involved. Chrome was independently confirmed as the active player in the
first-active AudioFlinger snapshots. The app-level playback stream remained anonymous.

| Application | Playback timing and activity observed | OPEN / CLOSE | Positive session ID and sender reported to the lab | Private run ID |
| --- | --- | --- | --- | --- |
| Chrome 145.0.7632.218 | Started before observer registration. The initial query showed one active media record. A callback returned to zero when playback ended. | 0 / 0 | Neither available | `eb16d436-20d1-42b2-af02-ca556ed19eac` |
| Chrome 145.0.7632.218 | Started after registration in split screen. The initial query was empty and a callback then showed one active media record. Both apps stayed started. | 0 / 0 | Neither available | `1bfc88b6-7fa1-4e73-a53c-b75e493feeec` |
| Chrome 145.0.7632.218 | Delayed playback was attempted after Chrome became hidden. The page emitted play and pause signals close together. The lab saw no active playback. | 0 / 0 | Neither available | `773eb385-4be5-4d74-a17a-9111a71fffa8` |
| YouTube Music 9.10.52 | Installed on the emulator. No controlled media playback was established. | Untested | Untested | — |
| Spotify, VLC | Absent from the clean emulator. | Untested | Untested | — |

No usable session announcement was observed in the two windows with verified Chrome
playback. The delayed background attempt provides no verified playback and cannot establish
anything about delivery during steady playback. The Pixel 6a and its installed media apps
remain pending. Delivery on another OS version, OEM image or output route remains open.

## Private evidence

The [private archive catalog](../../research-evidence/phase-0/raw-diagnostic-archive.md)
describes the local, Git-ignored evidence. The runs in these tables are under
`research-evidence/phase-0/runs/mobile-speaker/2026-11-27/<run-id>/`. Each complete run
preserves the raw diagnostic log, metadata and checksums. Native snapshots are present
when the public callback or initial query contained an active player. For C, the
`native-routing/` supplement preserves the broadcast history, resolver response and
MusicFX log. For E, `native-after/` contains the after-playback dump. Each supplement
has independent checksums. Aborted harness attempts are retained under their own IDs
and excluded from the results above.

## Validation and next decision

The app's 44 JVM tests and the seven collector tests passed. Debug, release, the Android
test APK and the fixture built. App debug/release and fixture debug lint reported zero
errors. Both new Android tests passed, including actual delivery across the fixture and
observer UIDs. The full Android run passed five of six tests. The existing Espresso
launcher test failed at initialization on Android 17 because
`android.hardware.input.InputManager.getInstance` was unavailable.

For Phase 0.7.2, first repeat A–F on the Pixel with the installed media apps, covering
registration before and after playback and a foreground arrangement for both apps.
A successful cooperating broadcast can supply a candidate native ID, and optional sender
identity can corroborate the sending package. Evidence of session ownership, an authorized
attachment path and a reliable stop or invalidation signal are still required before
external processing can be evaluated. Record an active playback callback with no candidate
ID as activity-only. Keep broader compatibility claims gated on additional device evidence.
