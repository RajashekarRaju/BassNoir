# Native notification presentation — 2026-12-17

Optional status and debug execution notifications now share the app's lavender accent, cached
static string thumbnail and an expanded plum ribbon with the established violet/copper gradient.
The expanded layout uses native adaptive text appearances and native action placement. Complete
localized title/body extras remain available to collapsed templates and accessibility. No waveform
animation, playback measurements, new copy, permissions or background work were introduced.

The design-system artwork fits all 42 strands inside a stroke-inclusive envelope and is computed
once for each bitmap size. Home and support renderers are unchanged. The artwork is decorative
in every state; color or a ribbon never supplies processing evidence. No new module edges, store,
preference fields or DSP configuration were added. The required execution channel remains separate
from optional status, and generation/token guards, dismissal and expiry are unchanged.

## Pixel verification

On the connected Pixel 6a/API 37, the original app passed the presentation-fixture test using the
updated capture harness. The updated app then passed all three StatusNotificationRuntimeTest tests:
fixture state/depth visibility, real-store Disable/dismissal/Details/recreation, and unrenewed expiry.
These tests do not establish real audio enhancement. Playback was paused for coordination testing;
no session authorization or attachment was supplied. Original notification permission (denied) and
the exact persisted preference bytes were restored after each run.

Actual compact/expanded Dormant screenshots were inspected before and after, including the real-store
notification. Native titles, explanations and actions remained readable. Android on this Pixel
retains its dynamically themed outer surface and launcher-based header icon. The green placeholder
launcher icon therefore remains; replacing it belongs to the separately scoped branding work.
The app's decorative image and banner use its own palette without forcing system text/backgrounds.

Repeated screenshot capture during every rapid transitional fixture initially timed out. Captures
were moved to stable Dormant points; all transition/action assertions remain. Those incomplete
capture attempts are not counted as passing tests. The final before/after native results passed.

Screenshots, native test output, restoration records and exact APK hashes are in the ignored local
directory `work/notification-polish-2026-12-17/`, with `before/` and `after/` captures. These local
artifacts are not prerequisites of a fresh clone. Broader Android/OEM layouts, RTL, large font scales,
TalkBack traversal and a live processing execution-notification screenshot were not verified in this
pass. Both notification builders share the tested style; the real engine was not modified.

## Checks

- 171 JVM tests and 50 script tests passed.
- Three notification runtime tests passed on the Pixel; the original-app fixture comparison also passed.
- ktlint, architecture, resolved-project-edge and preview-runtime checks passed.
- Debug, application test and optimized release APK builds passed; debug/release lint passed with
  existing warnings. Packaged debug/release exclusions passed.
- Local documentation/artifact and diff-whitespace checks passed.

The [task tracker](../TASKS.md) owns completion status and remaining work. Changes are uncommitted.
