# Dwellora — Visual Home & Construction Planner

Dwellora is an offline native Android workspace for designing a home, exploring it in real 3D, and recording its construction and care. **Version 0.4.0** implements the core software across the six phases below, with connected stairs, site sun studies, task prerequisites and saved photo registration. Physical AR and broad release-performance qualification remain open; this is not a claim that every future architectural capability or every device has been qualified.

## Six-phase implementation

| Phase | Working software |
| --- | --- |
| 1 · Foundation | Original forest/ivory/sand/sage Material 3 design system, splash/onboarding, responsive dashboard/navigation, project CRUD, light/dark themes, haptics, reduced motion, shared project-title transitions and preferences |
| 2 · Authored design | Rectangular and polygon rooms, angled partitions, numeric room/corner/wall/opening inspectors, materials, furniture, snapping, pan/zoom, floor controls, per-floor calibrated/rotated image or selected-page PDF overlays, reviewable enclosed-space detection, revision-safe Save, durable draft/undo/redo recovery |
| 3 · Spatial experience | Real SceneView/Filament slabs, polygon triangulation, opening voids, connected stair meshes/slab apertures, guided floor traversal, flat/gable/hip roof studies, roof removal, exploded floors, spring camera focus, orbit/zoom/picking, manual or site/date-based sun lighting, eye-height movement stick, wall sliding and furniture collision |
| 4 · Construction and care | Weighted task progress, start/due dates, prerequisite graph and schedule forecast, fixed project currencies, recorded estimates/spending, heatmaps, wire/pipe X-Ray, immutable site milestones and 3D Time Machine, private photo comparison with saved alignment and local translation suggestions, recurring maintenance and opt-in background notifications |
| 5 · Local planning assistance | Bundled English intent classifier and constrained review, furniture, circulation, material and layout tools; previews, explicit apply and undo; doorway proposals follow actual shared boundaries |
| 6 · AR and delivery | Optional ARCore entry, support/install/permission handling, surface placement, room selection, scale/rotation and full-size presets, supported-device depth occlusion, local reference-image relocalization, saved reference alignment, portable backups, PDF/CSV/OBJ exports, offline dependency notices and release validation tooling |

Verification passed **137 unit tests and 31 emulator tests**, debug/optimized release builds, full debug/release lint with **zero errors and warnings**, and native/APK alignment checks. Results and their physical-device limitations are recorded in `PROGRESS.md`.

See [PROGRESS.md](PROGRESS.md) for observed checks and [DEVELOPMENT_PLAN.md](DEVELOPMENT_PLAN.md) for acceptance gates and future scope.

## Try it

1. Create a project with its plot, built-up area, floor/room counts and currency. Built-up area accepts **m² or ft²**; geometry remains in metres. An existing project's currency cannot be changed into another label or exchange rate.
2. Open **Design in 2D**. Use **Room** to drag a rectangle, **Polygon** to tap corners, or **Rooms → Add room by dimensions**. Select an element and open **Details** for precise edits. Door/window and partition inspectors expose their real geometry.
3. In **Blueprint**, select an image or PDF page for the active floor. Align/rotate it, calibrate a measured distance, then trace it or choose **Analyse this floor**. Review the proposed spaces, select the useful ones and correct their names, dimensions and openings. Detection is a bounded image-processing aid, not general drawing interpretation.
4. Completed edits and both directions of the 50-step history are stored in a local draft. **Save** publishes the design to 3D, Build, assistance and exports. **Reload** explicitly discards the draft. Unfinished polygon corners are not persisted.
5. Use **Stairs** in the 2D editor to connect overlapping rooms on consecutive floors. Set the centre, quarter-turn orientation, width and run; save the plan. Choose **View 3D** to orbit, pinch and select rooms. **Walk inside** chooses a clear entry point; use the movement stick or step/turn buttons. Near a stair landing, **Climb/Descend** follows the actual stair to the adjacent floor. Guided travel stops on pause or Back. The decorative furniture stair does not connect floors. In **Scene**, the sun study saves manually entered coordinates, date, UTC offset and plan bearing. Enable the saved site and adjust local time; no location permission is used. Save or reload an existing 2D draft before changing the site.
6. Use **Build workspace** for site tasks, dates, prerequisites, effort weights, costs, room photographs and maintenance. Tasks cannot complete before their prerequisites; cycles and deletion of required tasks are rejected. The forecast preserves planned duration without changing recorded dates. **Align photographs** offers translation, scale and rotation; local edge correlation can suggest small translations for similar viewpoints. Preview and explicitly save a suggestion. Capture a milestone, then revisit its saved design/task/budget state through **Time Machine**.
7. The **offline assistant** proposes one bounded tool at a time. **Connect rooms** proposes usable doors between adjacent rooms; **Furnish** avoids overlapping items and door approaches. Review the actual plan preview before applying.
8. **View in AR** first explains camera use. Start AR explicitly, then tap a detected horizontal surface. Alternatively, save a detailed reference image with its measured printed width and recognise it again in another session. Save model scale/rotation relative to that image. Native anchors remain session-local; no cloud anchors or location service is used.
9. Project details offer a restorable **ZIP backup**, vector **PDF plans**, exact-decimal **budget/task CSV**, and **OBJ + MTL structure ZIP**. Exports use saved work. Only project ZIPs restore editable Dwellora work.
10. In **Settings**, choose theme, motion, haptics, area summaries and maintenance notifications. Notifications are opt-in and Android may delay daily work; due items always remain available in Build. Dependency notices can be read offline.

## Architecture and storage

One application module has feature-first Clean Architecture boundaries. Domain models/constraints are independent of Android, Room, Compose and Filament. Immutable StateFlow snapshots and ViewModel events form the screen contract; screens collect them with `collectAsStateWithLifecycle`.

| Area | Responsibility |
| --- | --- |
| `app` | Hilt root, lifecycle-aware preferences, responsive shell and navigation |
| `core/designsystem` | Typography, palette, original Canvas branding, reusable controls, motion/haptics and shared titles |
| `core/database`, `di`, `preferences` | Room, explicit migrations, bindings and DataStore |
| `core/media`, `background` | Bounded private image import, reference-aware asset cleanup, WorkManager and permission-aware notifications |
| `feature/projects` | House brief, SI/unit conversions, immutable currency, use cases, repository and project screens |
| `feature/design` | Versioned plan, polygon geometry, constraints/history, shared-wall/opening solver, circulation/collision, raster analysis and Canvas editor |
| `feature/planner` | Brief seeding, saved-design studio and shared procedural 3D surfaces |
| `feature/build` | Workspace repository/Room aggregate, tasks, budget, milestones, photos, maintenance and AR reference metadata |
| `feature/assistant` | Local intent model and constrained planning proposals |
| `feature/ar` | AR setup ViewModel, image registration and composition-owned rendering/session state |
| `feature/transfer` | Transactional ZIP import, validated media remapping, PDF/CSV reports and metre-based OBJ structure export |

Room **schema 4** has 11 tables. Schemas 1–4 are retained under `app/schemas`; migrations **1→2→3→4** preserve briefs, authored designs, construction records and drafts. There is no destructive migration fallback. Saved plans use expected revisions to prevent silent overwrite. Draft history states occupy individual rows, with at most 51 states; current/past/future restore together after database reopen. Saving removes the draft in the same transaction as the new revision.

Room IDs stay stable across edits; records for removed rooms remain archived. Site milestones preserve their captured plan/tasks/budget. Currency is fixed per project (INR, USD, EUR, GBP, AED or SAR), with integer hundredths internally; there is no automatic currency conversion. Coordinates are metres, X/Z on the ground plane, Y up, origin at plot centre, floor zero at ground and a three-metre storey step. Area summary preferences do not change geometry, calibration or export units.

Newly selected images are copied, oriented, resized and flattened into private JPEG files. Backups restore their contained image files. Asset collection scans saved plans, milestones, photos, AR references and every draft-history row, stops on unreadable references, and deletes only unreferenced images older than 24 hours. Collection and daily reminders run independently so a cleanup failure does not suppress otherwise readable reminders.

Saved plans now use JSON schema **3** and portable backups use archive format **4**; older plan schemas and archive formats 1–3 remain readable. Room schema 4 is unchanged because the added stairs, site settings, prerequisites and photo transforms are stored in existing payload columns. Oversized imported geometry arrays are rejected before expansion or pairwise checks.

## Rendering and lifecycle

**No static image replaces 3D.** Studio and AR share `DesignGeometry` over the authored `PlanDocument`. `WallGeometry` unions collinear walls and subtracts opening spans before creating native boxes. Polygon floors and roofs use composition-owned triangulated ShapeNodes; flat/gable/hip roofs are procedural studies. The OBJ exporter uses the same footprints and wall/opening solver.

Engines, loaders, materials, buffers, nodes and anchors belong to the active composition, with SDK lifecycle/disposal ownership. Native camera frames are cleared on pause/disposal and never saved in a ViewModel/database. Walk input stops on pause. Studio rendering is on demand with a 60 FPS cap; **a cap is not measured 60 FPS performance**. Instrumentation uses PixelCopy on the actual Filament SurfaceView, plus camera/gesture/picking/recreation checks.

## Build and verify

Keep the project's compatible pinned baseline: AGP **9.5.2**, Gradle **9.6.0**, Kotlin/Compose compiler **2.4.21**, JVM **21** bytecode and the configured JDK **25** daemon. Compile/target SDK **37**, minimum API **24**. The live viewport needs ES 3.0; AR additionally needs a supported ARCore device.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:verifyEmulator -Pdwellora.emulatorSerial=emulator-5554
./gradlew :app:assembleRelease :app:bundleRelease :app:lintRelease
python3 tools/qualify_artifacts.py
```

`verifyEmulator` builds and executes the real AndroidJUnitRunner on the named emulator and refuses physical-device serials. **Ordinary assembly does not install or run tests.** This explicit helper avoids AGP 9.5.2's observed `--serial` filtering failure. Debug-only validation entry points are excluded from release source sets.

`tools/run_domain_tests.py` can supplement Gradle using cached pinned jars and a JDK 21+ `JAVA_HOME`. `tools/check_kotlin_sources.py` is a supplemental source check, not a substitute for KSP/dexing/lint/device gates. `tools/generate_notices.py` regenerates the offline dependency inventory from a resolved lint model and bundled upstream notices. `tools/qualify_artifacts.py` checks real APK/AAB native ELF alignment, APK ZIP alignment, merged permissions and test/lint reports; it does not qualify physical hardware.

The version catalog also pins SceneView/ARSceneView **4.74.0** with matching Filament **1.77.3**, Hilt **2.60.1**, AndroidX Hilt **1.4.0**, KSP **2.3.14**, Room **2.8.5**, Navigation **2.10.2**, DataStore **1.3.0**, Coroutines **1.11.0**, Serialization **1.8.1**, desugaring **2.1.4**, ExifInterface **1.4.1** and WorkManager **2.11.2**. SceneView/Filament material and native versions remain aligned.

Release APK/AAB outputs remain unsigned when owner credentials are absent. To enable signing, supply all four environment variables below to the Gradle/Android Studio process; partial configuration fails with a clear error. Keep the keystore outside the source tree and supply passwords through your local environment or CI secret store. Dwellora does not create an owner key or publish a build. See [Android app signing](https://developer.android.com/studio/publish/app-signing).

| Variable | Value supplied by the owner |
| --- | --- |
| `DWELLORA_KEYSTORE_FILE` | Absolute path to the upload/release keystore |
| `DWELLORA_KEYSTORE_PASSWORD` | Keystore password |
| `DWELLORA_KEY_ALIAS` | Existing key alias |
| `DWELLORA_KEY_PASSWORD` | Key password |

The same release build commands apply. `qualify_artifacts.py` resolves the generated APK from AGP output metadata and reports whether its release signature verifies. An unsigned build can pass the local automated checks and still cannot be submitted to a store. Debug APKs are for local review.

## Current boundaries

- Blueprint analysis detects enclosed rectangular regions in a bounded 512-pixel sample. It does not interpret labels, structural intent or every drawing style. Calibration and review are required; irregular spaces can be traced as polygons.
- Geometry is schematic: 64 rooms, 32 polygon corners, six floors, and 128 partitions/openings/furniture/service runs each. There is no full CAD topology, arbitrary curved wall system, unified structural roof model or building-code verification.
- Walkthrough uses horizontal wall/door/furniture checks plus explicit guided travel on authored connecting stairs. Up to 16 straight, quarter-turn connections between consecutive floors create real upper slab holes. Landings, partitions, furniture and overlapping connections are validated. There is no free vertical physics, arbitrary ramp/stair solver, railing design or building-code certification.
- The saved sun study uses the [NOAA fractional-year solar equations](https://gml.noaa.gov/grad/solcalc/solareqns.PDF) to drive approximate 3D light direction/intensity from coordinates, date, local time and a manually supplied UTC offset/bearing. It is not an indoor daylight, weather, terrain, energy or regulatory calculation. The manual lighting blend remains available. Service X-Ray routes are design annotations.
- Dream/Reality alignment is saved for a specific photograph pair. Translation suggestions use a bounded 80×50 edge-correlation search; weak/ambiguous matches are rejected. Manual translation, scale and rotation remain available. This does not recover perspective or align unrelated viewpoints automatically.
- Task dependencies form a bounded acyclic graph (up to 32 prerequisites each). Completion and deletion enforce that graph transactionally. The forecast preserves planned durations and prerequisite order; it is not an actual resource-levelled or critical-path construction schedule.
- The assistant supports six small English intent classes and deterministic constraints. It is not a conversational/generative LLM or a structural/statutory planner. The held-out regression set is small, not a general quality benchmark.
- AR software is implemented, including capability-gated depth and local image registration. Successful physical plane/image placement, depth quality, drift, full-size accuracy, lifecycle stress and broad device support still need hardware qualification. Persisted registration is an image plus model alignment, not a serialized/reusable native anchor.
- Workspace limits are 320 tasks, 200 budget lines, 40 milestones, 40 photos and 100 maintenance items per project. Backups are bounded to 80 MB, fewer than 100 images/100 total entries, and a 4 MB manifest. Large histories may need older milestones removed before export.
- Physical frame-time/native-memory profiling, broad TalkBack/tablet/RTL/localization testing, notification delivery across OEM power policies, release signing and store submission remain release work. Automated checks are necessary evidence, not a substitute for those gates.

See [PRIVACY.md](PRIVACY.md), [NOTICES.md](NOTICES.md), [DEVELOPMENT_PLAN.md](DEVELOPMENT_PLAN.md) and [PROGRESS.md](PROGRESS.md).
