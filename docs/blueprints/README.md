# Bass Noir implementation blueprints

Status: Reviewed against the checkout and adopted for Phase 1.2.1.
The [phase record](../phase-1/02-architecture-modularization.md) lists the implemented boundaries,
deliberate deviations, and the verified enforcement. The Home and Service status features are
the copyable references.

## Purpose

Repeatable implementation recipes, not a task tracker or substitute for the product/state contract.
Use the approved artwork and product requirements for visual intent. Production UI development is
approved; production external audio attachment is not.

## Blueprint index

| Work                                  | Blueprint                                                                          |
|---------------------------------------|------------------------------------------------------------------------------------|
| Module or build foundation            | [Product-Module-Scaffold-Blueprint.md](Product-Module-Scaffold-Blueprint.md)       |
| Compose screen and components         | [UI-Feature-Screen-Blueprint.md](UI-Feature-Screen-Blueprint.md)                   |
| State, events, effects and async work | [ViewModel-State-Blueprint.md](ViewModel-State-Blueprint.md)                       |
| Navigation and platform entry         | [Navigation-Deep-Link-Blueprint.md](Navigation-Deep-Link-Blueprint.md)             |
| Failure, recovery and diagnostics     | [Error-Handling-Blueprint.md](Error-Handling-Blueprint.md)                         |
| Theme, components and resources       | [Design-System-Localization-Blueprint.md](Design-System-Localization-Blueprint.md) |

## Standard blueprint sections

Use When; Good Existing Examples; Expected Files And Module Placement; Ownership Boundaries;
State/Data Flow; Mapper Placement; DI Ownership; Error Handling; Tests; Verification; Anti-Patterns;
Related Guards. Keep examples small but realistic. Blueprint snippets are illustrative. Follow the compiled feature and test sources for exact APIs. Do not add dummy files
just to match a tree.

## Usage rule and lifecycle

Before editing, read the relevant blueprints and product contracts. Run
`python3 scripts/check_architecture.py` when touching production modules. It checks literal project
dependencies, selected Kotlin imports and duplicate main string names. Gradle dependency reports,
lint, variant inspection and device tests cover separate checks.
Follow them for new and changed production code; error handling and localization apply to every
feature. Document proposed deviations and obtain review for architectural/safety changes. If a
recurring pattern is corrected, update its blueprint in the same change. One-off decisions belong in
the feature or phase record. Add automated guards where they are cheap and reliable; distinguish
proposed checks from existing tasks. Review final code against the blueprint before handoff. Do not
mark an unrun test passed.

## Non-negotiable Bass Noir invariants

- Single process-owned PlaybackStore and generation-tagged authoritative observations; no
  independent screen/notification/tile audio truth.
- Requested state and preferred Depth are not proof of applied processing. Releasing and release
  failure remain visible; never falsely report Dormant after failed cleanup.
- No unattended production attachment, experimental Spotify promotion, Session 0 fallback,
  privileged tracking, root, mandatory capture or automatic control reclaim. Runtime backend remains
  unavailable; simulated states are debug/test only.
- Preserve guarded diagnostics, research evidence, fixture authorization and all existing tests. Do
  not alter approved Home artwork or animation behavior during a structural refactor.

## Provenance and reference guidance

Adapted from the supplied RFYN blueprint index and four architecture recipes. Removed auth,
API/server, cross-product links, runtime web URLs, launcher contracts, CMS, Wasm/desktop and
RFYN-specific scripts. Examples reference the supplied Bass Noir patches and `01-product.md`; no
unrelated project code is incorporated. The following official Android guidance informs the proposed
refinements:

- [Architecture recommendations](https://developer.android.com/topic/architecture/recommendations)
- [UI events](https://developer.android.com/topic/architecture/ui-layer/events)
- [Compose state hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- [Modularization patterns](https://developer.android.com/topic/modularization/patterns)
