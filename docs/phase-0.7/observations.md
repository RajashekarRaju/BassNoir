# Phase 0.7.1 observation record

The [public API research](public-api.md) separates the SDK contract from AOSP implementation
details. This record covers the tests actually run on Android and the reach of their evidence.

## Controlled fixture on the emulator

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

## Ordinary playback on the emulator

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
anything about delivery during steady playback. The Pixel results below cover a separate
build and device.

## Physical device · Google Pixel 6a

The November 27, 2026 runs used a Pixel 6a on Android 17 / API 37, build
`CP41.260717.006`. Both debug APKs were built from `7be9587`. Phase 0.6 was Dormant
and the selected media route was the built-in speaker. The fixture and Bass Noir ran
under separate app UIDs. The collector recorded the app version, build, media stream
settings, observation duration and completion state in each private `run.json`.
Speaker media volume remained constant within each run.

### Controlled fixture

| Case | Observed on the Pixel | Private run ID |
| --- | --- | --- |
| A | The initial snapshot was empty. Playback produced a brief anonymous media/music record and no announcements. The first active native track had session 1761. | `3f6dfd5d-9a01-49db-9366-053396edf712` |
| A_BEFORE | The initial query contained an anonymous media/music record after the fixture started session 1769. No announcements arrived. | `7b7c3cef-58e1-479f-9b1d-78dd3ec43de5` |
| B | The lab received targeted OPEN and CLOSE for 1777. Android exposed the opted-in sending package and UID on both. | `c7cfedca-a447-4dc0-8693-12b3473a9daa` |
| B_PRIVATE | The lab received targeted OPEN and CLOSE for 1785 with sender identity unavailable. | `cf2a0e28-61bf-4cff-b094-6699af3d805e` |
| C | The lab received the fixture's original implicit OPEN and CLOSE for 1793 with matching sender identity. Android's native broadcast history also showed system UID deliveries of both actions to MusicFX. | `81c4c6c2-cc5b-4c37-9b81-4fe48eedf403` |
| D | The fixture recreated the track as 1809. The lab received OPEN 1801, CLOSE 1801, OPEN 1809 and CLOSE 1809 in order. | `154bd84a-3e91-4f8a-9cd0-5c5af58d4912` |
| E | The lab classified unmatched CLOSE, missing ID, zero ID, inconsistent sender and duplicate OPEN and CLOSE. The valid pair carried 1817. Both native snapshots showed zero playback effect chains. | `5f7a1563-3267-4975-b9f2-a71f928f4791` |
| A visible, before | Both apps were visible. The initial query found the fixture already playing on native session 1945. After Stop, the native track was inactive and the anonymous count fell to zero. No announcements arrived. | `8018322d-9afe-4886-9ce2-b68f159d3a47` |
| A visible, after | Both apps were visible. The initial query was empty. Starting native session 1953 produced an active record that persisted until Stop. Both native playback and the anonymous active count then cleared. No announcements arrived. | `89505ad0-dffe-443e-83fe-e2be880529a8` |

All nine fixture windows completed normally and released both registrations. AudioFlinger
corroborated the first fixture session in each run. The observer obtained the session IDs
in B–E from the broadcasts. A and A_BEFORE demonstrated that its anonymous playback
stream does not expose the fixture's native ID.

Several windows lost the public active record while the fixture still had a native
AudioTrack. AudioFlinger showed `-inf` gain for the active fixture track in case A and
in the later E snapshot. The Pixel's audio service logged `AudioHardening background
playback muted` for the fixture when its Activity was hidden. Results from hidden-fixture
windows therefore establish broadcast delivery and player transitions, with limited
evidence about sustained unmuted playback. Android 17 documents background audio
restrictions for applications without a visible activity or qualifying foreground
service. The two visible fixture controls sustained playback until Stop, corroborating
the effect of visibility on this device. [Android 17 background audio hardening](https://developer.android.com/about/versions/17/changes/bg-audio)

### Ordinary playback

| Application | Playback and lifecycle observations | Announcements observed by Bass Noir | Private run IDs |
| --- | --- | --- | --- |
| Spotify 9.2.2.2593 | The initial query saw playback already in progress. Pause made the count fall to zero, and resume restored it. The Next command briefly took the count to zero and back while the native track and session ID stayed the same in the surrounding snapshots. Stop ended the observed playback. A separate window captured a paused track resuming after registration. Another run stopped by lifecycle when Bass Noir was hidden while Spotify kept playing. | Implicit CLOSE on pause, OPEN on resume, and CLOSE on stop. Positive ID 1825. The first CLOSE was unmatched because its OPEN was outside the window. Android exposed no sender package or UID to Bass Noir. | Before `c6473833-a64b-4c54-b937-fbd4c5fb1650`, after `80db3727-78d8-40cf-b3c4-5568da064ae5`, lifecycle `08580698-55f7-4ad2-9acb-7a7abf3ea119` |
| YouTube 21.47.483 | The initial query saw a video already playing. Pause, resume and stop changed the anonymous active count. The queued transition replaced the native track while retaining the same session. A separate window captured playback resuming after registration. When Bass Noir was hidden, the observer stopped while YouTube remained active in the foreground. | 0 OPEN and 0 CLOSE across these windows. No session ID or sender identity was available to the lab. | Before `cde5ebf1-7b0d-4918-a267-9d96a0e8864d`, after `8927e370-918b-4fcd-96de-7d3a57b9b804`, lifecycle `60dafa27-251e-47e3-a468-0e2eee312bcf` |
| YouTube Music 9.10.52 | The device owner enabled the installed app for this test. Both the initial query and the later start after registration detected playback. Pause, resume and stop changed the anonymous count. The queued transition replaced the native track while retaining the same session. Hiding Bass Noir ended the observation while YouTube Music remained active. | 0 OPEN and 0 CLOSE across these windows. No session ID or sender identity was available to the lab. | Before `93536f4d-4204-4773-9172-0427440191d9`, after `69ef016a-fe5b-43b4-8b00-958a67793ae0`, lifecycle `66af4aec-2e47-4cc1-866e-f302b62ac4c6` |
| Chrome 158.0.8127.92 | In split screen, the initial query saw playback already underway. A separate run began with an empty query and acquired an anonymous active record after the page started a sample. Play, pause, next and stop were confirmed by the local page. The native track could remain active through the eight-second pause and stop checkpoints, so the playback count did not consistently follow those controls. Exiting split screen ended the observation whether Chrome or Bass Noir stayed visible. | 0 OPEN and 0 CLOSE across these windows. No session ID or sender identity was available to the lab. | Before `fd87a7df-c0d3-435d-ad5a-be0c787e717a`, after `0b49f5a3-82f0-42fc-9261-58efe71db3c2`, source hidden `983d5b0a-b6b4-41b9-93c4-2c11eb66b546`, observer hidden `ca877d67-6194-4fe7-98d4-6f7d136b01ae` |
| VLC | No installed package in the tested device profile. | Untested. | — |

Chrome played two locally generated mono PCM WAV samples at 48 kHz (187 Hz and 251 Hz).
The short-checkpoint precursor runs are `be1b4b61-bc7f-4a1e-a775-92c6ff12362c` and
`5595126d-673f-4fec-9c70-3273ae5674c5`. In a dedicated termination run, the native track
was still active about two seconds after the page stopped and inactive at the later
checkpoint about 18 seconds after Stop. The public active count also returned to zero.
The Chrome test measured player activity and recorded page state. It did not measure
acoustic output. Termination run `e2588601-49f2-46f3-ad2d-f7680fece305`.

For Spotify, AudioFlinger matched the announced ID to the active Spotify track.
Timestamped native broadcast history identified Spotify as the original sender and
showed separate system deliveries to MusicFX. This corroboration is available to a
researcher with ADB. The lab itself had the reported package and ID from the broadcast,
and anonymous activity from the independent playback API. No sampled window established
app-level ownership verification or authorization to attach an effect.

## Private evidence

The [private archive catalog](../../research-evidence/phase-0/raw-diagnostic-archive.md)
describes the local, Git-ignored evidence. The runs in these tables are under
`research-evidence/phase-0/runs/mobile-speaker/2026-11-27/<run-id>/`. Each complete run
preserves the raw diagnostic log, metadata and checksums. Native snapshots are present
when the public callback or initial query contained an active player. The emulator's C
and E runs have separate `native-routing/` and `native-after/` supplements. Pixel runs
include scoped native routing extracts for the fixture and Spotify broadcasts, the
fixture's AudioHardening excerpt, timestamped media-control checkpoints
(`pixel-checkpoints/`), and Chrome page events from the local server. Each supplement
has independent checksums. The Pixel contributed 25 observation windows, including five
expected lifecycle exits. Each exit retains its own observation ID and terminal state.
Emulator harness attempts are retained separately from verified windows.

## Validation and next decision

The app's 44 debug JVM tests and the seven collector tests passed again during the
Pixel verification. The installed app and fixture debug APKs built successfully.
The earlier emulator checkpoint also built release and Android test APKs. App
debug/release and fixture debug lint reported zero errors at that checkpoint.
Both new Android integration tests passed on the emulator, including actual delivery
across the fixture and observer UIDs. Its full Android run passed five of six tests.
The existing Espresso launcher test failed at initialization on Android 17 because
`android.hardware.input.InputManager.getInstance` was unavailable.

Phase 0.7.1 establishes that a cooperating broadcast can supply a candidate native ID.
Spotify's tested version provides concrete evidence of that path on this Pixel.
Optional sender identity can corroborate a delivery when Android exposes it.
Application-level ownership, an authorized attachment path, and reliable invalidation
across lifecycle gaps remain review questions. Treat ordinary playback activity without
an announcement as activity-only. Findings apply to the tested versions, routes and
observation windows. Phase 0.7.2 awaits review of this evidence.
