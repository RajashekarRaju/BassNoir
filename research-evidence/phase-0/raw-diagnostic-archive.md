# Phase 0 raw diagnostic archive

This is the project’s long-lived evidence location. Run files live under
`runs/<output-route>/<device-log-date>/<run-id>/`, independently of the temporary
`bassnoir-run/` capture directory. The archive keeps original filenames and byte contents.
[Research record](../../docs/phase-0/README.md) · [Collection and append procedure](../../docs/phase-0/05-reproduce-diagnostics.md)

## Automated runs

| Route                    | Date       | Run ID and local archive                                                                                            | Source folder                       | Contents                                             |
|--------------------------|------------|---------------------------------------------------------------------------------------------------------------------|-------------------------------------|------------------------------------------------------|
| Bluetooth A2DP earphones | 2026-11-26 | [`11d163b3-efa5-4726-b6a5-4c063ac50632`](runs/bluetooth-earphones/2026-11-26/11d163b3-efa5-4726-b6a5-4c063ac50632/) | `bassnoir-run/bluetooth-earphones/` | 1 Logcat, 3 AudioFlinger dumps, 3 audio policy dumps |
| Built-in speaker         | 2026-11-26 | [`afc8c19b-02a6-48c0-991f-fa73930cb4d3`](runs/mobile-speaker/2026-11-26/afc8c19b-02a6-48c0-991f-fa73930cb4d3/)      | `bassnoir-run/mobile-speaker/`      | 1 Logcat, 3 AudioFlinger dumps, 3 audio policy dumps |

Each native dump pair was triggered by the 100% Depth step in ORIGINAL, REVERSED or INDIVIDUAL.
The run IDs and dates come from the logs. In both runs `AUTO_RUN_COMPLETE` reports 20 completed
steps and successful resource release.

| Landmark                                                                                     | Bluetooth                                            | Speaker                                              |
|----------------------------------------------------------------------------------------------|------------------------------------------------------|------------------------------------------------------|
| Logcat start / completion lines                                                              | 2 / 1533                                             | 2 / 1523                                             |
| PCM half-amplitude comparison                                                                | 1498–1499                                            | 1488–1489                                            |
| ORIGINAL / REVERSED global tap at 100%                                                       | 1506 / 1517                                          | 1496 / 1507                                          |
| INDIVIDUAL 0% readback and differential                                                      | 1523–1524 for the differential                       | 1145–1146 for readback, 1513–1514 for differential   |
| INDIVIDUAL global tap at 50% / 100%                                                          | 1526 / 1528                                          | 1516 / 1518                                          |
| Native Session 0 chain in ORIGINAL or REVERSED AudioFlinger dump                             | 203 onward                                           | 204 onward                                           |
| Native app-owned chain in INDIVIDUAL AudioFlinger dump                                       | 173 onward                                           | 174 onward                                           |
| Settled Session 0 effect power in the active HAL history of the INDIVIDUAL AudioFlinger dump | 89–95, correlate to ORIGINAL and REVERSED step times | 90–96, correlate to ORIGINAL and REVERSED step times |

## New captures

Use one invocation of the [collector](../../scripts/collect-diagnostics.py) per run. The
collector creates a fresh private staging directory by default and rejects an explicitly
selected directory containing files. It copies the original bytes to a new directory under
the same route, device-log date, and run ID hierarchy. On an archive collision, the existing
archive and newer staging data are both available for inspection. Runs with no app start
marker use a collector-generated `capture-…` ID.

Each new archive has a private `run.json` with execution status, phase, purpose, build,
device context, media volume before and after, observed track routes, step counts, resource
release, collector errors, and file checksums. A device identity hash helps distinguish
same-model devices. The terminal event distinguishes unsuccessful and cancelled executions
from a completed run whose snapshot collection had errors. A missing terminal event is
recorded as incomplete. The run directory's `SHA256SUMS` covers its raw files and metadata.
The archive-root manifest continues to cover the original 15 files.

Use the [collection and review guide](../../docs/phase-0/05-reproduce-diagnostics.md) to
verify each run before removing its temporary copy. Keep device-level run metadata in the
private archive and record reviewed conclusions in the research docs. The verified
post-consolidation speaker and Bluetooth runs are described in the
[consolidation record](../../docs/phase-0/06-consolidation.md#post-consolidation-physical-verification).

Phase 0.7 external observations use the same private hierarchy with their own observation IDs
and metadata. See the [discovery workflow](../../docs/phase-0.7/README.md#reproduce).

## Historical excerpt

The previously
supplied [Phase 0.3 Logcat excerpt](runs/unknown-route/2026-11-26/legacy-dynamicsprocessing-log/Pasted%20text.txt)
is an additional raw file. Its basename and bytes were preserved. Its date directory uses the
date the attachment was supplied. The excerpt records time of day, Session 0 attachment,
configuration readbacks and release. The route, exact playback source and run UUID were not
recorded. `legacy-dynamicsprocessing-log` is an archive label.

The earlier manual BassBoost and Phase 0.5 listening and display observations survive as
[research notes](../../docs/phase-0/01-objectives-and-engines.md), with no standalone native dumps
for those trials. There is no equivalent controlled Equalizer run, raw waveform capture, acoustic
recording, or direct trace of the native volume handoff. Device and build provenance was not
recorded in a separate run manifest.

## Integrity

[SHA256SUMS](SHA256SUMS) covers all 15 files from the initial preservation. It was generated from
the originals and verified against the archive. From the repository root:

```sh
(cd research-evidence/phase-0 && shasum -a 256 -c SHA256SUMS)
```

Keep each future run in a new directory. Add a checksum manifest for that run and verify the copy
before clearing its capture
directory. [Archiving instructions](../../docs/phase-0/05-reproduce-diagnostics.md#collect-and-archive)

## Privacy and retention

Raw dumps can expose device identifiers and addresses, route details, package names or installed
app information, process and user IDs, timestamps and playback configuration. Keep raw files
private and use separately redacted excerpts for sharing. The local archive uses an
owner-only `runs/` directory and file permissions. Git ignores `runs/`; retain a private backup
of that directory if the workspace is moved or recloned. The documentation and checksum manifest
can travel independently of the raw data.

The original `bassnoir-run/` files were already tracked in Git before archiving. The archive does
not change their tracking, copies in existing Git history, or access to those copies. Review
repository access before sharing it. Redaction, if needed for distribution, belongs in a
separate derivative with the raw files held privately.
