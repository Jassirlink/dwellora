# Dwellora — six-phase development plan

Version 0.4.0 extends the six implemented areas with connected stairs/slab apertures, guided vertical traversal, saved site sun studies, task prerequisites and photo registration. The earlier five-row roadmap combined assistance and AR; they are now explicit **Phases 5 and 6**. Implementation and release acceptance are tracked separately. Six implemented areas do not mean all future capabilities or physical devices are production-qualified.

## Phase status

| Phase | Implemented deliverables | Acceptance / boundaries |
| --- | --- | --- |
| 1 — Foundation | Hilt/Room/DataStore, original design system, splash/onboarding, five tabs, responsive shell, projects, themes, motion/haptics, shared title transition, area preferences and offline notices | Automated root/navigation and 200% font smoke checks; broad accessibility/device qualification still open |
| 2 — Authored design | Rectangle/polygon rooms, angled partitions, editable corners/openings, furniture/materials, snapping, dimensions, floors, revision-safe Save, Room draft/history recovery, per-floor selected PDF pages/images, registration/calibration and reviewable raster detection | Automated geometry, image/PDF, draft, migration and persistence checks; full CAD topology/OCR is outside this release |
| 3 — Spatial experience | Shared native 3D geometry, real openings, stair meshes/slab apertures, guided floor traversal, procedural roof studies, removal/explosion, orbit/zoom/picking, spring focus, manual and site sun lighting, movement stick, clear entry positions, wall sliding and furniture collision | Actual GPU SurfaceView checks; physical 60 FPS/memory qualification remains open. Solar direction is approximate, not indoor daylight analysis |
| 4 — Construction and care | Task dates/weights/prerequisite graph/forecast, fixed project currencies, recorded budget/progress heatmaps, service X-Ray, immutable milestones/Time Machine, saved photo registration with reviewable translation suggestions, recurrence, opt-in background reminders, CSV and PDF reports, asset collection | Business/data/worker-scheduling checks; physical notification/OEM power-policy delivery, registration on broad photo styles and large-workspace QA remain open |
| 5 — Planning assistance | Local six-intent English classifier, constrained review/material/layout/furniture/circulation tools, preview/apply/undo, door approach clearance and shared-boundary connections | Constraint and held-out paraphrase regression checks. No broad language or generative-model capability is claimed |
| 6 — AR and delivery | Optional camera start, SDK support/install/denial handling, plane placement, room selection, miniature/full-size controls, capability-gated depth, local image relocalization/alignment, ZIP/OBJ exports, notices, shrinking and artifact validation tooling | Software implemented. Physical AR acceptance, release signing and public-store qualification remain open |

## Preserve these architectural contracts

- `PlanDocument`, polygon/connection/navigation rules, construction logic, currency/unit conversion and assistance stay pure Kotlin. Renderer objects never enter persistence or ViewModels.
- The brief seeds a design once. Editing a brief preserves authored geometry and construction history. Stable room IDs allow archived records to retain their meaning.
- Validate before applying history/storage. Save with expected revision; a conflict requires reload/review. Never silently overwrite another saved revision.
- Reject oversized imported geometry arrays before expansion and pairwise checks. Plan JSON schema 3 and archive format 4 preserve readable older formats without changing Room schema 4.
- Site-setting saves must not discard unsaved 2D work. Task prerequisites stay acyclic and reference existing task identities; photo transforms reference a dream image in the same room. Import remaps both reference graphs transactionally.
- Persist current/past/future draft states transactionally in separate bounded rows. Save removes the draft atomically; explicit reload discards it. Preserve migration schemas 1–4 and every supported upgrade path.
- Snapshots are immutable captured states. Integer hundredths and a fixed project currency preserve recorded money semantics. No implicit foreign-exchange conversion.
- Media/import paths are bounded, flat, private and validated. ZIP import stages files, remaps identities, validates the full workspace and commits atomically. Orphan collection must fail closed and honor all saved/draft/AR references plus its grace period.
- Studio and AR render the same authored geometry. Native resource lifecycle remains composition-owned; camera frames clear on pause. Interactive walking stops with lifecycle pause.
- Core work remains offline, without an account/backend/paid service or Internet permission. Notifications and camera access are contextual and optional. No automatic cloud anchors/location.
- Visible capability claims must match working behavior and measured evidence. Never describe a limited image detector, classifier, lighting blend, schematic route or 60 FPS cap as a fully solved advanced capability.

## Automated acceptance sequence

1. Compile/package debug; run real Gradle unit tests and full debug lint. Resolve errors before continuing.
2. Run the emulator-only integration suite. It includes production MainActivity/Hilt/navigation, editor actions, Room persistence/revisions, all upgrade starts, drafts/history, bounded asset cleanup, archive remapping/rejection, actual PDFs, calibrated raster detection, unit/currency entry, large-font settings, deferred AR camera entry and native renderer surfaces/gestures/lifecycle.
3. Build optimized release APK and AAB with R8/resource shrinking and full release lint. Debug validation entry points must not enter release.
4. Run artifact qualification: verify 64-bit ELF segment alignment, APK ZIP alignment, merged permissions and test/lint reports. Preserve the generated report and artifact hashes.
5. Confirm ordinary assembly performs no emulator installation/testing. Keep `verifyEmulator` explicit and document reproducible commands.

Observed results belong in `PROGRESS.md`; source compilation alone is not a device-test result.

## Physical and store acceptance still required

- ARCore-capable device: unsupported/install/update flows, temporary/permanent camera denial, plane placement, room picking, image quality rejection and re-recognition, measured reference width, depth on/off support, full-size scale/drift, pause/resume/restart and repeated enter/leave cleanup.
- Real GPUs: release frame times, native allocations, thermal behavior and repeated studio/AR entry using Android Studio/Perfetto. Measure supported phone/tablet tiers before promising 60 FPS.
- User flows: TalkBack, focus order, large fonts beyond the smoke case, keyboard/insets, landscape, tablets, RTL and localization; inspect actual visual results.
- Maintenance: enable/deny/revoke notifications, channel disabled state, recurrence/month ends, timezone changes, reboot and OEM battery policies. Delivery is deferrable rather than exact.
- Owner release: signing keys, store identifiers/assets, privacy/data-safety declarations, vendor notices and supported-device policy. Build artifacts remain local; no publishing is authorized by this plan.

## Later product extensions

These are future capabilities, not completed placeholders:

- Full topological/curved CAD editing, arbitrary stair/ramp geometry, free vertical collision physics, structural elements and unified roof systems. Straight authored stairs, guided travel and their slab apertures are implemented.
- General blueprint interpretation/OCR, automatic room naming/door extraction, confidence calibration, broader image styles and export/re-import of editable CAD formats.
- Textured/licensed asset catalogs, physically based indoor daylight/energy studies, richer cinematic paths and broader performance optimization. Approximate location/date/time sun lighting is implemented.
- Larger independently evaluated local planning models and additional languages, with reliable constraints and explicit model-quality evaluation.
- AR hardware refinement, depth quality and scene occluders, large-space relocalization and broader device qualification.
- Perspective-aware multi-view photo registration, resource/critical-path scheduling, localization and accessible editing alternatives beyond the current numeric tools. Bounded translation suggestions, manual registration and acyclic task dependencies are implemented.
