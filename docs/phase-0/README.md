# Phase 0 research record

Bass Noir v2 began as a focused Android bass enhancement utility. The user requests Awakened or
Dormant, chooses Depth, and sees Android’s expected media output in Signal Path. Phase 0 asks
whether Bass Noir can improve bass on app-owned playback and whether it can do so for eligible
third-party playback using public Android APIs. The production designs remain in the
[v2 handoff](../../README.md).

| Document                                                                         | Covers                                                                                                                 |
|----------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------|
| [01 · Objectives and engine evaluation](01-objectives-and-engines.md)            | Feasibility questions, Phase 0–0.6 progression, and the rationale for selecting DynamicsProcessing.                    |
| [02 · Controlled experiments and results](02-controlled-experiments.md)          | Test matrix, Bluetooth and speaker measurements, validation, and interpretation of the HAL results.                    |
| [03 · Android signal path and measurement](03-android-signal-path.md)            | Effect chains, implementation UUIDs, public API limits, volume delegation, and a reproducible 8-bit checksum analysis. |
| [04 · Production implications and open questions](04-production-implications.md) | Validated scope, architecture implications, and evidence still needed.                                                 |
| [05 · Reproduce diagnostics](05-reproduce-diagnostics.md)                        | Device procedure, ADB commands, interpretation, and how to archive a new run.                                          |
| [Raw evidence index](../../research-evidence/phase-0/raw-diagnostic-archive.md) | Source provenance, archive paths, privacy, and SHA-256 verification.                                                   |

## Implementation checkpoint

[06 · Consolidation and verification](06-consolidation.md) maps the packages and records which
regression checks exercise the host, Android framework and physical-device paths.

## Evidence terms

- **Device-verified** means a preserved log or native dump confirms the observation on a tested
  route.
- **Reported observation** means a tester described what they heard or saw. Older observations have
  varying log coverage.
- **Source-verified** means the cited Android API contract or AOSP implementation directly supports
  the statement. AOSP source describes a reference implementation, and native dumps identify what
  the test device exposed.
- **Reproduced** means the supplied calculation can regenerate a measured result or match capture
  checksums.
- **Strong inference** means device evidence agrees with a specific AOSP mechanism that the run did
  not trace directly.
- **Unverified** means an open assumption or limitation that requires further evidence before a
  production claim.
