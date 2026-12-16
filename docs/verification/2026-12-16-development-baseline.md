# Development baseline verification — 2026-12-16

The Pixel 6a verified real processing through regular Home in the debug build using the unchanged
DynamicsProcessing REFERENCE profile. The tested Spotify session reached Awakened, confirmed
Depth writes on both native channels, and repeatedly restored and released on Dormant. Processing
remained active for 180 seconds in the background, followed by verified cleanup. Service Status
agreed with Home, both current notification stop actions worked, and stale actions were rejected.
Audio also worked with optional notifications denied.

| Area                                                  | Recorded outcome                                                                                                                                                                                                                                                  |
|-------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Ordinary task removal and Java/Kotlin fatal exception | Native restoration and release verified. Reopening showed Dormant.                                                                                                                                                                                                |
| Hard process kill                                     | An enabled effect survived without a client while Spotify kept the session alive. Restart showed Interrupted and blocked another attachment. Ending the player session removed the chain. A fresh session supported explicit Awaken and verified Dormant cleanup. |
| Cold start while Spotify is already playing           | The receiver can miss the earlier session announcement. Existing playback alone supplied no eligible effect session. A fresh player announcement enabled the tested path.                                                                                         |
| Two-minute screen-off trial                           | Incomplete. Both trials woke early. The longer trial sampled native processing through about 82 seconds. Failure cleanup passed.                                                                                                                                  |
| Onboarding and notifications                          | Verified skip, dismissal, denial/retry, settings recovery, grant, recreation, and optional status delivery.                                                                                                                                                       |
| Automated verification                                | 171 JVM tests, 45 script tests, and nine focused native tests passed. Debug and optimized release builds, lint, ktlint, architecture checks, and packaged debug/release isolation passed.                                                                         |

Release audio attachment remains unavailable. The [task tracker](../TASKS.md) owns priorities and
backlog status. The original reviews, APK hashes, screenshots, and native logs are preserved in the
ignored local archive at `work/review-evidence-2026-12-16/`.
