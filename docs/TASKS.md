# Bass Noir task tracker

Last updated: 2026-12-17. This is the single task/status document. Other guides describe
contracts and procedures; reviews retain dated evidence. Update this document when work starts,
scope changes, verification fails, or acceptance is completed. Keep historical evidence intact.

## Current development baseline

Regular Home drives the real REFERENCE engine through one PlaybackStore in debug. The Pixel
verification covers Awaken, applied Depth, Dormant cleanup, and three minutes of background
processing. The verified build is usable for development. Hard-kill cleanup, cold-start session
rediscovery, and the uninterrupted two-minute screen-off check are parked. The last screen-off
trial remains incomplete, and hard-kill cleanup remains a known failure. Release attachment
remains unavailable.

| ID     | Task                                       | Priority / status                                  | Completion requirement / next action                                                                                                                                                                                                                                                 |
|--------|--------------------------------------------|----------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| BN-001 | Crash cleanup and recovery                 | Backlog · Parked; hard-kill failure reproduced     | Java/Kotlin fatal cleanup and ordinary task removal pass. SIGKILL still leaves native processing alive; requires a different native ownership/lifetime contract. Player-session reset recovery is verified.                                                                          |
| BN-002 | Quick Settings activation integration      | Backlog · Parked by owner                          | Retain existing status/cancel behavior. Future activation must hand off to visible Home and respect permission/session eligibility.                                                                                                                                                  |
| BN-003 | Session rediscovery                        | Backlog · Parked; assessment complete              | Cold-start discovery depends on player announcements; investigate an improvement without stale authorization, fabricated sessions or extra privileged access. See effort below.                                                                                                      |
| BN-004 | Baseline verification and screen-off check | Backlog · Parked; screen-off check incomplete      | Keep the completed acceptance evidence below. On revisit, run the uninterrupted two-minute screen-off check and verify native stop and cleanup. Hard-kill cleanup remains tracked in BN-001.                                                                                         |
| BN-005 | Notification UI polish                     | In progress · Reference revision                   | Owner rejected the banner treatment. Reference-based revision and native System UI limits are recorded in the [revision review](verification/2026-12-17-notification-reference-revision.md); visual acceptance pending.                                                              |
| BN-006 | App logo and color palette revamp          | Backlog · Parked by owner                          | Separate future design assignment. Preserve the finalized design during this milestone.                                                                                                                                                                                              |
| BN-007 | Repository cleanup and development wrap-up | Done                                               | Portable repository/CI hygiene checks, cache exclusions and documentation alignment verified; see the [cleanup record](verification/2026-12-16-repository-cleanup.md).                                                                                                               |
| BN-008 | Public README and licensing                | Done                                               | Project introduction, development disclosure and Apache 2.0 notices retained; added a screenshot hero and onboarding gallery. See the [documentation record](verification/2026-12-16-public-documentation.md) and [visual README record](verification/2026-12-17-readme-gallery.md). |
| BN-009 | Device-free continuous integration         | In progress · SDK fix awaiting hosted verification | First hosted run passed host checks but failed SDK provisioning. Corrected the exact SDK package ID and added a regression test; owner commit/push needed to validate the corrected JVM job. See the [CI record](verification/2026-12-17-device-free-ci.md).                         |

Statuses mean: **In progress** = being implemented/verified; **Blocked** = exact dependency
documented; **Done** = completion requirements have evidence; **Backlog** = deliberately excluded.
Passing some tests does not close a task with a failed acceptance condition.

## BN-001 — Crash cleanup and recovery

Ordinary task removal already cancels and restores native settings. A Pixel hard kill previously
left an enabled DynamicsProcessing effect with no client while Spotify kept the session alive.
The restarted app remains request-Dormant but reports Interrupted and blocks attachment.

Current results:

- **Done:** serialized debug native work with best-effort fatal Java/Kotlin exception cleanup;
  original Android handler always receives the original error. Cleanup failure/timeouts block later
  writes and retain uncertainty. Six JVM tests cover the handler and ownership/concurrency cases.
- **Verified on final Pixel build:** real fatal exception restores/releases, removes the chain and
  journal, stops execution, and reopens Dormant. Task removal and repeated explicit requests pass.
- **Still blocked:** explicit SIGKILL left the effect enabled with zero clients. Reopening reports
  Interrupted and blocks attachment. A second app process would not guarantee cleanup after
  package-wide termination. Exception hooks, a sticky service or merely clearing the journal cannot
  meet this requirement; automatic reclaim remains prohibited.
- **Recovery verified:** end/restart the music player's session, start actual playback so it
  announces
  a different positive session, return to Bass Noir, then explicitly Awaken. The prior chain ended
  before the backend retired the journal; a new request and Dormant cleanup both passed.

When revisited, the next step is an ownership decision or prototype that can tie effect lifetime to
a cooperating
player or platform owner. This is a structural blocker under the current external-session contract,
not more UI polish or another host-supervisor setup. Keep the debug lane usable with its documented
recovery and leave release attachment unavailable. Do not close BN-001 as fully resolved.

See the [dated verification record](verification/2026-12-16-development-baseline.md) for the device
results.

## BN-003 — Session rediscovery

Estimate: **half a day to one day for a focused prototype and Pixel verification**, not a promise
of universal cold-start discovery. The current dynamic receiver misses OPEN events sent before
the app starts. Android anonymizes another app's playback session ID; announcements are nonsticky.
Pause/resume can help only if the player sends a new event. Persisting an old ID is not fresh
eligibility, and an active media-controller session is not an audio-effects session ID.

A seamless solution may need a cooperating player/control-panel integration or a different audio
ownership model. That is a larger backend decision, not a small UI fix. The prototype has not been
started. Historical native observations:
[dated verification record](verification/2026-12-16-development-baseline.md).

## BN-004 — Acceptance matrix

| Check                                 | Required evidence                                                                                         | Latest result                                                                                                                           |
|---------------------------------------|-----------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------|
| Home activation and real Depth writes | Positive player session; both-channel native readback; limiter; no discrepancies                          | Pass · final-build actual UI/readback                                                                                                   |
| Repeated Awaken/Dormant               | Restore/release; no uncertainty journal or owned native chain                                             | Pass · repeated cleanup plus recovery cycle                                                                                             |
| Shared state and native stop actions  | Service status agrees; current notification action cancels; stale actions cannot cancel newer generation  | Pass · real Service status and both stop actions; stale action rejected                                                                 |
| Notification access independent       | Audio works with optional notifications denied; grant does not awaken                                     | Pass · real cycles with access denied; temporary grants restored at handoff                                                             |
| Background                            | Sustained native control/monitoring, then verified cleanup                                                | Pass · 180 seconds background                                                                                                           |
| Screen-off                            | 120 uninterrupted seconds, then native stop and verified cleanup                                          | Incomplete · both trials woke early; native processing was sampled through about 82 seconds in the longer trial; failure cleanup passed |
| Invalidation / emergency stops        | Player pause/close or route/control/monitor loss stops; no automatic reactivation                         | Pass · actual player pause, cleanup, cancel, resume stays Dormant; other failure branches not provoked live                             |
| Task removal / ordinary reopen        | Cleanup and no remembered active request                                                                  | Pass · final-build Recents removal and Dormant reopen                                                                                   |
| Fatal exception / hard kill           | Separate outcomes; no hidden orphan or false-clean state                                                  | Partial · fatal exception pass; SIGKILL retains enabled orphan (BN-001)                                                                 |
| Automated checks / builds             | JVM, relevant instrumentation, architecture, ktlint, lint, debug + optimized release, packaged boundaries | Pass · 171 JVM / 45 script tests; final native 1 + 8 passes; builds/checks pass                                                         |

## Update log

- 2026-12-17: Investigated failed PR #2 runs. Replaced the synthesized Android 37 package ID with
  the exact catalog package (`platforms;android-37.0`). Added an installer regression test and
  provisioning validation guidance; corrected hosted execution remains pending the owner's push.

- 2026-12-17: Added BN-009 for one device-free CI workflow, replacing the style-only workflow.
  Local Kotlin/JVM/Python/static checks passed. No device tests were run; first hosted run is pending
  the owner's commit and push.

- 2026-12-17: Refined the public README with a Home hero and onboarding gallery from Pixel-captured
  Compose previews. Selected images and provenance are included under assets/readme. Kept experimental
  capability disclosures and sample-state labeling. No runtime changes; capture and documentation
  checks are recorded in the visual README record linked above.

- 2026-12-17: Reopened BN-005 after the owner rejected the banner/thumbnail design and supplied
  five references. Revised the app-owned content surface and state accents; four intermediate native
  tests passed. Final compact clipping correction builds/checks pass, but Pixel disconnected before
  final installation/captures. Whole System UI card styling is unavailable to normal notifications;
  visual acceptance remains pending. See the linked revision review.

- 2026-12-17: Completed BN-005 with static Living Strings identity for compact/expanded native
  notifications. Pixel presentation/action tests and build checks passed; see the linked review
  for screenshots, platform-owned appearance and verification limits. Branding remains separate.

- 2026-12-16: Completed BN-008: public-facing README, Apache 2.0 LICENSE/NOTICE and a third-party
  notice index. Documentation checks passed; no runtime changes or publication actions were taken.

- 2026-12-16: Created tracker from owner priorities; parked BN-002/005/006. Distinguished
  development-baseline acceptance from distribution readiness and separated Java exceptions from
  termination that provides no application cleanup opportunity.

- 2026-12-16: Implemented fatal-exception cleanup, verified ordinary removal/interruption and real
  UI/native controls, corrected Service status capability copy, and reproduced the forced-kill
  limit.
  Preserved all three parked items. Acceptance remains gated by BN-001 rather than labeling a
  surviving native effect as safe. See the linked review for failed attempts and final handoff.

- 2026-12-16: Completed debug/release builds, lint, architecture and packaged-boundary checks;
  171 JVM, 45 script and nine focused native tests passed. Two screen-off trials ended when the
  display woke before 120 seconds; they are recorded as incomplete, not passes. Final handoff has
  no native effect or uncertainty journal, with preferences and optional notification access
  restored.

- Parked BN-001, BN-003, and the remaining screen-off check in BN-004. The dated review
  records retain the verified passes, reproduced failure, recovery, and incomplete trial.

- 2026-12-16: Completed BN-007 without runtime changes or archive deletion. Repository checks,
  171 JVM tests, 50 script tests, builds, lint, preview isolation and release boundaries passed.
  See the linked cleanup record for commands, scope and limitations. Existing backlog remains
  parked.
