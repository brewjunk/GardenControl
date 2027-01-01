\# Garden Control — Implementation Checklist

Work through **one phase (or 1–2 tasks) at a time**. Run `.\gradlew.bat assembleDebug testDebugUnitTest` after each completed phase before marking tasks `[x]`.

\## Phase 1: Project Setup, Firebase Wiring & App Shell

\- [x] **1.1** Update `gradle/libs.versions.toml`, root `build.gradle.kts`, and `app/build.gradle.kts` with Google Services (`4.6.0`), KSP (`2.3.4`), Kotlin Serialization, Firebase BoM (`35.3.0` with `firebase-ai`, `firebase-appcheck`, `firebase-appcheck-debug`), Room (`2.8.5`), Navigation Compose, WorkManager, Coil 3, ViewModel Compose, and Material Icons Extended. Preserve AGP `9.5.3` and `compileSdk { version = release(37) }`.

\- [x] **1.2** Configure `AndroidManifest.xml` (`INTERNET`, `POST_NOTIFICATIONS`, `FileProvider` for camera captures, `android:name=".GardenControlApp"`).

\- [x] **1.3** Create `GardenControlApp` + `AppContainer` (manual DI), initialize Firebase + `DebugAppCheckProviderFactory` in debug builds, and create `data/ai/AiConfig.kt`.

\- [x] **1.4** Set up Material 3 garden theme (`ui/theme/`) and 3-tab bottom navigation shell (`Map`, `Schedule`, `Shed`) using type-safe Navigation Compose routes with `@Preview` composables.

\- [x] **1.5** Verify build passes: `.\gradlew.bat assembleDebug testDebugUnitTest`.

\## Phase 2: Room Database, Repositories & Recurrence Logic

\- [x] **2.1** Implement all Room entities (`PropertyEntity`, `GardenZoneEntity`, `PlantEntity`, `PlantPhotoEntity`, `ShedItemEntity`, `CareTaskEntity`, `CareLogEntity`) and type converters in `data/local/`.

\- [x] **2.2** Create DAOs with reactive `Flow` queries (properties, plants with due-task counts, plant details + photos + logs, shed items, filtered schedule tasks) and `GardenDatabase` with schema export enabled.

\- [x] **2.3** Implement `LocalImageStore` utility for saving/downscaling bitmaps into `filesDir` (`maps/`, `plants/`, `shed/`) and cleaning up deleted files.

\- [x] **2.4** Implement `TaskScheduleCalculator` (computes next due date for `INTERVAL_DAYS`, `SEASONAL_MONTHS`, and `ONE_OFF`, accounting for current date) and add JUnit unit tests covering year rollover and edge cases.

\- [x] **2.5** Wire repositories (`PropertyRepository`, `PlantRepository`, `ShedRepository`, `ScheduleRepository`) into `AppContainer` and verify build + unit tests pass.

\## Phase 3: Global Shed Inventory & AI Label Scanner

\- [x] **3.1** Build `ShedViewModel` and `ShedScreen` (grouped/filterable by category, quick `IN_STOCK` / `LOW` / `EMPTY` chip toggle, manual add/edit/delete dialog, empty state, and `@Preview`).

\- [x] **3.2** Implement `ShedAiService` using `gemini-4-hydrogen` with structured JSON schema to extract `name`, `brand`, `category`, `activeIngredientsOrNpk`, and `usageNotes` from a product photo.

\- [x] **3.3** Wire camera/gallery capture + **"Scan Label"** button in `ShedScreen` to pre-fill the Add Shed Item form with loading and error states.

\- [x] **3.4** Verify build + unit tests pass.

\## Phase 4: Properties & Interactive Cartoon Map

\- [x] **4.1** Build Property Management UI (property switcher bar, add/edit/delete property sheet with `HOME`/`RENTAL` type, hemisphere/climate defaults, and `tenantHandledTasks` checkboxes).

\- [x] **4.2** Implement `MapCartoonizerService` using `gemini-nano-banana-3` (`ResponseModality.IMAGE`) to convert an imported satellite bitmap into a proportion-accurate orthographic cartoon birds-eye map, handling `ResponseStoppedException` / `NO_IMAGE` gracefully.

\- [x] **4.3** Build interactive `PropertyMapCanvas` composable: displays cartoon map (with quick **"Peek Satellite"** toggle), pinch-to-zoom (`1f..5f`), pan, double-tap reset, and accurate normalized `(x, y)` coordinate conversion.

\- [x] **4.4** Build 8 animated Compose Canvas vector plant markers (`PlantMarkerCanvas`) supporting custom hex tints, `canopySize` scaling, tap spring-bounce animation, and pulsing due-task badge, with `@Preview` gallery of all 8 archetypes.

\- [x] **4.5** Verify build + unit tests pass.

\## Phase 5: Add Plant Flow & Shed-Aware AI Identification

\- [x] **5.1** Implement `PlantAiService` using `gemini-4-neon` with structured JSON schema; inject property climate/hemisphere, current month, `tenantHandledTasks`, and `IN_STOCK`/`LOW` shed items with the strict budget-first system instruction.

\- [x] **5.2** Build multi-step `AddPlantFlow`: (1) Take/pick plant photo -> (2) Tap position on interactive property map (with zoom & satellite peek) -> (3) AI analysis loading state -> (4) Editable review form (name, nickname, archetype/color picker, care summary, editable task list showing matched shed items or purchase flags) -> Save to Room.

\- [x] **5.3** Add unit tests for JSON-to-domain mapping and shed item matching logic.

\- [x] **5.4** Verify build + unit tests pass.

\## Phase 6: Plant Overview Sheet, Progress Photos & Care Logs

\- [x] **6.1** Build `PlantDetailSheet` (animated `ModalBottomSheet` triggered when tapping a marker on the map): photo gallery, species/health header, care conditions grid, pruning & feeding routines, and shed-smart tips.

\- [x] **6.2** Add 1-tap **"Mark Done"** for plant tasks (inserts `CareLogEntity`, updates `lastCompletedAt` & `nextDueAt` via `TaskScheduleCalculator`), plus quick note/harvest logging and adding new progress photos.

\- [x] **6.3** Add **"Re-check Health"** (sends new photo + existing plant context + shed inventory to `gemini-4-neon` to update health status & care notes) and **"Move on Map"** / delete plant actions.

\- [x] **6.4** Verify build + unit tests pass.

\## Phase 7: Timetable Screen & WorkManager Notifications

\- [x] **7.1** Build `ScheduleViewModel` and `ScheduleScreen`: property filter chips, show/hide tenant-handled toggle, sections for **Overdue**, **Due Soon**, and **Upcoming**, 1-tap complete, snooze (+3 days / +1 week), and custom manual task creation.

\- [x] **7.2** Implement `GardenReminderWorker` (`CoroutineWorker`) + `NotificationHelper` (notification channel, daily periodic WorkManager schedule, grouped summary notification for due/overdue `OWNER` tasks).

\- [x] **7.3** Add notification permission prompt (`POST_NOTIFICATIONS` on API 33+) and reminder toggle/time preference in a lightweight Settings sheet accessible from the top bar.

\- [x] **7.4** Verify build + unit tests pass.

\## Phase 8: Polish & End-to-End Verification

\- [x] **8.1** Audit empty states, offline error messages (AI calls fail gracefully while local map/plants/shed/tasks remain 100% usable offline), and dark-mode contrast across all screens.

\- [x] **8.2** Verify all `@Preview` composables compile and render cleanly.

\- [x] **8.3** Run final full verification: `.\gradlew.bat assembleDebug testDebugUnitTest`.

## Maintenance

- [x] ~~Style & Hygiene Sweep (Audit Tiers 1–3, previews, unused imports, wrapper cleanup, and 2-space Kotlin indentation + `.editorconfig`)~~
- [x] ~~Security Hardening — Deps, Manifest & Secrets (backup lockdown, strip FOREGROUND_SERVICE, full R8 scope, .gitignore, LINZ key hygiene)~~