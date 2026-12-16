# Notification reference correction — 2026-12-17

The owner rejected the earlier separate banner/thumbnail treatment and supplied five new references
in the design directory. Those references establish the desired plum surface, restrained bottom
ribbon, white text and lavender accents, with copper for Interrupted. They depict an entire System
UI composition including Quick Settings, rather than only the application-owned content region.

## Correction and limits

Removed the thumbnail and top banner. Compact/expanded RemoteViews now use a full plum content
background, scalable real text and a bottom-anchored procedural ribbon. Interrupted selects a copper
variant; the other four supplied states select lavender. Compact presentation has one ellipsized
status line to fit Android's restricted height; expansion reveals the explanation and ribbon.
The background grows with the text instead of using a fixed card height. Home artwork is unchanged.

The custom area is still wrapped in Android's notification template. On the Pixel the native header,
launcher icon, margins and action strip retain System UI's theme. Optional non-foreground status
notifications cannot guarantee a custom colorized outer surface. No foreground service, fabricated
media session, privileged permission or replacement notification shade was added to bypass this.
Quick Settings backgrounds also remain platform-owned. This revision does **not** reproduce the
entire card/screen shown in the illustrations. That unresolved visual difference is explicit and
must not be represented as complete reference fidelity or owner acceptance.

Native Details/Disable actions, cancellation tokens, generation checks, expiry, permission handling
and truthful state mapping remain intact. Existing explanatory copy is retained where the reference
would imply an unverified failure cause. Five-state fixture captures use the catalog IDs:

| Reference   | Runtime state | Evidence ID / accent              |
|-------------|---------------|-----------------------------------|
| Active      | Awakened      | notification_active / lavender    |
| Waiting     | Waiting       | notification_waiting / lavender   |
| Interrupted | Interrupted   | notification_interrupted / copper |
| Unavailable | Unavailable   | notification_blocked / lavender   |
| Starting    | Awakening     | notification_starting / lavender  |

## Regression prevention

The original change selected a notification treatment without an approved composition reference;
functional status tests were treated as sufficient visual verification. The design-system guidance
now requires reference comparison of background coverage, compact clipping and all five palettes,
plus explicit disclosure of native chrome. A dedicated native presentation test exercises all five
states, checks that the thumbnail is absent and native actions remain, and captures both expansion
variants. These simulated presentation states are not evidence of real audio enhancement.

The first revision passed four native tests, but visual inspection found compact clipping. The
follow-up uses a single-line compact layout and a naturally sized expanded content layout with a
separate bottom-aligned decorative layer. Final verification and local capture locations are
recorded
below after the corrected build is tested. Task status is owned by the [tracker](../TASKS.md), and
visual acceptance remains pending rather than being inferred from passing tests.

## Current verification result

The corrected build passed ktlint, 171 JVM tests, 50 script tests, debug/application-test/optimized
release builds, debug/release lint, architecture, resolved edges, packaged exclusions and local
repository checks. Lint/Gradle retain existing warnings. No DSP or audio lifetime changes were made.

Four native notification tests passed on the initial reference revision, including five-state
presentation captures, current/stale actions, dismissal, expiry and recreation. Permission and
preference bytes were restored after that run. Those initial captures exposed compact clipping;
they do not validate the subsequent compact/background layout correction.

The Pixel disconnected before installation of the corrected build. Final on-device screenshots,
clipping confirmation, large-font/RTL review and visual acceptance remain pending. The phone still
has the initial reference revision, not the final corrected APK. Evidence and final APK hashes are
in ignored local `work/notification-reference-2026-12-17/`; the `initial-native/` subdirectory is
explicitly intermediate evidence. No screenshot from that directory is presented as a final result.
