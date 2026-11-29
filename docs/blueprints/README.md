# Bass Noir implementation blueprints

Phase 1.2.2 is the approved production architecture baseline for subsequent feature screens.
The baseline consists of the implementation at `8ecd405` and the verification at `4386d4a`.
Use these conventions with the approved product and visual references. Home and Service Status
are the compiled reference implementations. Review material changes to the baseline and update
the affected blueprints and verification checks alongside the implementation.
[Phase 1.2.2 record](../phase-1/02-architecture-finalization.md)

| Work | Reference |
| --- | --- |
| Module placement and build boundaries | [Product module scaffold](Product-Module-Scaffold-Blueprint.md) |
| Destination files and screen contracts | [Feature screen](UI-Feature-Screen-Blueprint.md) |
| State, events and effects | [ViewModel state](ViewModel-State-Blueprint.md) |
| Koin ownership, lifetimes and tests | [Dependency injection](Dependency-Injection-Blueprint.md) |
| Preferred Depth storage | [DataStore](DataStore-Blueprint.md) |
| Routes and Back | [Navigation](Navigation-Deep-Link-Blueprint.md) |
| Errors and recovery | [Error handling](Error-Handling-Blueprint.md) |
| Noir components and localization | [Design system and localization](Design-System-Localization-Blueprint.md) |

Read the relevant blueprint before editing. Run `python3 scripts/check_architecture.py` and
`bash gradlew --offline --no-configuration-cache verifyResolvedProjectEdges` after changing production boundaries.
Check built APKs with `scripts/check_release_boundaries.py`. Each verifies a different boundary.

Production uses one process-owned audio store and an unavailable backend. Preferred Depth is
the only persisted audio-related value. Native requests, sessions, effects and authorization
stay transient. Debug probes and simulation never supply production evidence. Use exact
state IDs from `design/state-index.json` for visual artifacts.
