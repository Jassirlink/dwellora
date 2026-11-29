# Dwellora progress

Updated **29 November 2026**. Source version **0.4.0**, Room schema **4**, plan JSON schema **3**, portable archive format **4** (formats 1–3 remain readable). The new fields live in versioned JSON payloads; the Room table schema is unchanged.

## Version 0.4 additions

- Editable straight stair connections between overlapping rooms on adjacent floors, real slab apertures, native tread meshes, Canvas/PDF/OBJ representations, and guided up/down camera traversal. Landings, furniture, partitions and intersecting connections are validated. Horizontal movement respects the walking radius around shafts and cannot jump across an aperture. Travel cancels on pause/Back and disables floor changes until it ends.
- Saved manually entered site coordinates, date, UTC offset and plan orientation, with approximate NOAA sun elevation/azimuth driving the native light. Local-time control and the manual lighting blend are available. Changing the site preserves unsaved design work by rejecting the save while a 2D draft exists.
- Task prerequisites, cycle detection, prerequisite completion/deletion guards and duration-preserving earliest-date forecasts. Import remaps dependency identifiers; task CSV includes prerequisite names. Historical completed tasks retain their recorded dates in the forecast.
- Saved Dream/Reality translation, scale and rotation. Bounded offline edge correlation can propose translation for similar viewpoints; weak/ambiguous matches are rejected and the user must preview/save. Backups remap the reference-photo ID; deleting that reference clears dependent alignment. Existing photos remain editable at the 40-photo limit.
- Optional environment-based owner signing, version information generated from the build configuration, and artifact qualification for either signed or unsigned APK names. No owner credentials are included or generated.

The final domain, Gradle, emulator, full-lint and artifact checks passed for these changes. Oversized imported geometry arrays are also rejected before polygon expansion or pairwise checks; a regression covers 100,000-entry invalid arrays.

## Implemented across the six phases

1. **Foundation:** original Compose/Material 3 design system, animated entry, responsive five-tab shell, project CRUD, Hilt, themes/motion/haptics, shared project-title transitions, m²/ft² summaries and offline dependency notices.
2. **Authored design:** polygon and rectangle rooms, angled partitions, numeric corners/openings/walls, per-floor blueprint registration, selected PDF pages, calibrated enclosed-space detection with selection/preview, 50-step Room-backed current/past/future draft recovery, explicit Save and revision conflicts.
3. **Spatial studio:** actual procedural Filament geometry, concave floor triangulation, connected stairs/slab apertures/guided floor traversal, flat/gable/hip roof studies, wall opening voids, orbit/zoom/picking, spring focus, roof removal/explosion, manual and site sun lighting, continuous movement stick, accessible step controls, wall sliding, furniture collision and clear entry positions. Floor/snapshot changes reset the appropriate camera/walk state.
4. **Construction:** weighted tasks/dates/prerequisites/forecast, fixed project currencies, exact-decimal recorded costs, heatmaps, service X-Ray, immutable milestones and live Time Machine, private photo comparison with saved registration and translation suggestions, recurring maintenance, opt-in deferrable daily notifications, reference-aware asset collection and PDF/CSV reports.
5. **Planning assistance:** six local English intent classes, constrained review/material/layout/furniture/door proposals, actual shared-boundary connectivity, door approach clearance, preview/apply/undo and a small held-out regression set.
6. **AR and delivery:** explicit camera entry, SDK availability/install/permission handling, surface placement, room selection, scale/full-size presets, supported-device depth, measured local reference-image recognition and saved model alignment, restorable media backups, OBJ/MTL structure export, notices and artifact validation tooling. Physical AR acceptance remains open.

## Version 0.4 verification checkpoint

The final debug build, complete emulator run, optimized release build and full lint checks passed in separate validation stages. Results below are observed outputs, not source-only claims.

| Check | Latest observed result |
| --- | --- |
| Actual production-domain JUnit suite with pinned Kotlin/serialization | **137 tests passed** |
| Latest Gradle unit run | **137 tests passed**, no failures, errors or skips |
| Full debug and release lint | **0 errors, 0 warnings** in both variants |
| Debug APK, optimized unsigned release APK and optimized AAB | **Passed**; release APK/AAB built with R8 and resource shrinking |
| 64-bit native ELF alignment | Passed for every 64-bit native library in inspected APK/AAB outputs |
| APK 16 KB ZIP alignment | Passed for inspected debug and release APKs |
| Merged application permissions | Internet permission absent; camera and notifications are optional/contextual |
| Ordinary assembly after hook removal | **Passed in 1 second** after successful IDE sync; every scheduled build task was up to date or had no source, and no emulator install/test task ran |
| WorkManager release reflection | Worker class name preserved in R8 mapping; debug validation entry point absent from release mapping |
| Expanded emulator suite | **All 31 tests passed** on Medium Phone API 36.1 (`emulator-5554`); final runner time 76.195 seconds |
| Release signature | Unsigned, as expected without owner credentials; signing configuration is implemented but the owner-key branch has not been exercised |
| Physical AR, real-device 60 FPS/native-memory profiling, signing/store submission | **Pending** |

The current suite exercises production MainActivity/Hilt/navigation and shared titles; editable plans; actual Room persistence/revisions/cascades; migrations starting at versions 1, 2 and 3; durable drafts/history; safe asset collection; ZIP round-trips/path rejection/cancellation; selected PDF pages; calibrated raster detection; actual vector PDF pagination and model ZIPs; square-foot/currency persistence; settings at 200% fonts; deferred AR camera entry; movement-stick release; and native GPU surfaces/gestures/picking/lifecycle. New coverage includes real stair/slab meshes with intermediate camera height and solar lighting, site saves that preserve drafts, transactional prerequisite rules, photo updates at the 40-photo limit, reference deletion, archive reference remapping, and explicit photo preview/save UI.

## Important fixes and engineering details

- Added non-destructive migrations **1→2→3→4**, retaining every schema. Version 3 adds separate draft/history rows; version 4 adds immutable project currency and AR reference metadata. Upgrade tests preserve prior project/design/draft data.
- A cancellation after Room commit must not delete newly committed image files. Import commit and asset-ownership transfer now finish together; photo/reference cancellation leaves uncertain files for reference-aware collection instead of deleting them immediately. Added a regression that cancels the caller immediately after a real import commit.
- Asset collection is fail-closed and checks all saved plans, milestones, photos, AR registrations and draft-history states. The asset-collection test uses isolated private storage so it cannot collect another workspace's images.
- Normalized polygon outlines must span their declared dimensions. Legacy and per-floor blueprint fields cannot compete for the same floor. Angled shared walls and openings use actual line geometry.
- Maintenance notifications are opt-in, permission/channel-aware and private on lock screens. Cleanup and reminders run independently. No exact alarms, account, backend or paid API is required.
- SDK engines/loaders/materials/buffers/nodes/anchors remain composition-owned. Camera frames clear on pause/disposal, movement stops on pause, and no renderer object is persisted.
- Kotlin/Compose lint hit a FIR/UAST constructor-property analysis crash. The affected export declarations now use body properties; full debug/release lint passes without disabling checks.
- Large-font notices reserve room for their close action. Lazy-list tests scroll the owning list before locating off-screen items; project-entry fixtures provide valid names and units.
- AR uses one local reference image and saves only its measured width plus model scale/rotation. Native anchors are not serialized; recognising the reference establishes a new session origin. No cloud anchors/geospatial mode is enabled.
- `verifyEmulator` invokes real ADB installation and AndroidJUnitRunner only on an explicitly selected emulator. This avoids the observed AGP `--serial` immutable-list failure. Temporary IDE validation hooks and worker limits have been removed. IDE sync succeeded, then ordinary `assembleDebug` passed in 1 second with no install, emulator or test task scheduled. Installation/testing remains explicit through `verifyEmulator`.
- Concurrent R8/lint validation stalled locally. Running debug/emulator, optimized release packaging and full release lint in separate stages completed successfully; no lint checks were disabled. The normal build configuration does not include the temporary orchestration hooks.

Artifact qualification reports **`passes_automated_checks: true`**, including native alignment and permissions in both debug and release.

## Evidence locations and reproduction

- `app/build/reports/tests/testDebugUnitTest/index.html`
- `app/build/reports/emulator-instrumentation.txt`
- `app/build/reports/lint-results-debug.html` and `lint-results-release.html`
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release-unsigned.apk`
- `app/build/outputs/bundle/release/app-release.aab`
- `build/reports/artifact-qualification.json` (hashes, ELF/ZIP alignment, permissions and report checks)

Use the commands in `README.md`. Supplemental compiler checks are not counted as device-test results. Release artifacts remain unsigned until the owner supplies release signing.

## Remaining boundaries

The six phases have concrete core implementations. Production release qualification is still open for physical plane/image AR placement, depth quality and full-size drift, broad hardware/install/denial/lifecycle behavior, physical GPU/native-memory/frame-time targets, full TalkBack/tablet/RTL/localization and OEM notification delivery. No measured 60 FPS or successful physical AR placement is claimed.

Later architectural work includes curved/topological CAD editing, arbitrary stairs/ramps/free vertical physics, structural roof systems, general blueprint OCR/interpretation, physically based indoor daylight/energy analysis, rich textured asset catalogs, perspective-aware photo registration, resource/critical-path scheduling and larger independently evaluated local planning models. Straight connected stairs, guided traversal/slab apertures, approximate sun-position lighting, task dependencies and bounded translation suggestions are now implemented; the broader extensions remain future work.

See `README.md`, `DEVELOPMENT_PLAN.md`, `PRIVACY.md` and `NOTICES.md`.
