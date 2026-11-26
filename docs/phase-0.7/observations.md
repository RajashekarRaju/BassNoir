# Phase 0.7.1 observation record

The public SDK and AOSP findings are recorded in the [API research](public-api.md). An
Android run is needed to show actual playback callbacks and broadcast delivery. JVM
classification tests and build results measure different things.

## Controlled cases

| Case | What is checked |
| --- | --- |
| A | Activity changes with no effect announcements. The fixture session in its own log is separate from the anonymous playback snapshot. |
| B | Package-targeted OPEN and CLOSE correlate to the fixture’s native session. A second run disables sender identity sharing. |
| C | Compare the fixture’s implicit sends with the lab’s received events and, separately, with system forwarding if observable. |
| D | Correlate the old CLOSE and new OPEN to the two actual fixture sessions. |
| E | Verify the malformed and duplicate classifications and confirm that the observation run takes no effect action. |

## Ordinary playback

For each tested app, record version, the observed activity, positive IDs if reported, OPEN
and CLOSE separately, and sender availability. Include the timing of playback relative to
observer registration. An absence is scoped to the tested window.
