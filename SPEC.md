# Garden Control — MVP Specification (`v1.0`)

## 1. Purpose & Core Problem
**Garden Control** (`nz.brewjunk.gardencontrol`) is a personal, local-first Android app for managing gardens across multiple properties (e.g., primary home + managed rental property). It solves four problems:
1. Forgetting plant names, varieties, and exact locations across properties.
2. Tracking seasonal pruning, feeding, and maintenance schedules with timely reminders.
3. Knowing which tasks belong to the owner vs. a tenant (e.g., lawn mowing / basic watering at a rental).
4. Budgeting garden care by prioritizing fertilizers, sprays, mulch, and tools already owned in the user's shed before suggesting new purchases.

## 2. Locked Tech Stack & Guardrails
**CRITICAL — Preserve Existing Gradle Baseline:**
- Application ID / Namespace: `nz.brewjunk.gardencontrol`
- `minSdk = 31`, `compileSdk = 37`, `targetSdk = 37`
- AGP `9.5.3`, Kotlin `2.2.10`, Java `11`, Compose BOM `2026.02.01`
- **DO NOT** add the legacy `kotlin-android` plugin or rewrite `compileSdk { version = release(37) }` to AGP 8 syntax.
- **DO NOT** use deprecated Firebase `-ktx` artifacts (removed in Firebase BoM `34.0.0+`; Kotlin APIs live in the main artifacts).

**Dependencies to Add (`gradle/libs.versions.toml`):**
- **Google Services Plugin:** `com.google.gms.google-services` (`4.6.0`)
- **KSP Plugin:** `com.google.devtools.ksp` (`2.3.4`)
- **Kotlin Serialization Plugin:** `org.jetbrains.kotlin.plugin.serialization` (`2.2.10`) + `kotlinx-serialization-json`
- **Firebase BoM:** `com.google.firebase:firebase-bom:35.3.0`
  - `com.google.firebase:firebase-ai`
  - `com.google.firebase:firebase-appcheck`
  - `com.google.firebase:firebase-appcheck-debug` (`debugImplementation` only)
- **Local Database:** Room `2.8.5` (`room-runtime`, `room-ktx`, `room-compiler` via `ksp`; enable `exportSchema = true` with `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`)
- **Navigation:** `androidx.navigation:navigation-compose` (type-safe `@Serializable` routes)
- **Background Work:** `androidx.work:work-runtime-ktx`
- **Image Loading:** Coil 3 (`io.coil-kt.coil3:coil-compose`)
- **UI & Lifecycle:** `androidx.lifecycle:lifecycle-viewmodel-compose`, `androidx.compose.material:material-icons-extended`, `androidx.compose.ui:ui-text-google-fonts` (Compose BOM)

**Architecture & Standards:**
- Pattern: MVVM + Repository layer with unidirectional data flow (`StateFlow`).
- Dependency Injection: Manual DI via a lightweight `AppContainer` instantiated in `GardenControlApp : Application()`. Do not add Hilt or Koin in v1.
- UI Previews: Every screen and custom map/card component MUST include `@Preview` composables with mock state.
- Local File Storage: Persist user photos and generated maps under `context.filesDir` (`maps/`, `plants/`, `shed/`) rather than transient cache URIs.

## 3. Firebase AI Logic Configuration
Centralize all model names and backend wiring in `data/ai/AiConfig.kt`:
- **Backend:** `Firebase.ai(backend = GenerativeBackend.googleAI())`
- **App Check (Debug):** Initialize in `GardenControlApp.onCreate()`:
  ```kotlin
  Firebase.initialize(this)
  if (BuildConfig.DEBUG) {
      Firebase.appCheck.installAppCheckProviderFactory(
          DebugAppCheckProviderFactory.getInstance()
      )
  }
  ```
- **Model Routing:**
  - `PLANT_EXPERT_MODEL = "gemini-4-neon"` — Plant identification, health assessment, shed-aware care guide, and task timetable generation (Structured JSON via `Schema` + `responseMimeType = "application/json"`).
  - `QUICK_SCAN_MODEL = "gemini-4-hydrogen"` — Fast shed product label scanning (Structured JSON).
  - `MAP_ARTIST_MODEL = "gemini-nano-banana-3"` — Satellite-to-cartoon map transformation (`responseModalities = listOf(ResponseModality.IMAGE)`).
- **Image Preprocessing:** Downscale bitmaps before upload (`maxDimension = 1024px` JPEG 85% for plant/product photos; `maxDimension = 1536px` for satellite map stylization).
- **Hard Budget-First System Rule (Injected on all plant care prompts):**
  - Receive the user's current `IN_STOCK` and `LOW` shed items list as structured context.
  - Prioritize existing shed items first and name the exact shed item when recommending a feed, spray, or soil treatment.
  - Suggest low-cost or DIY garden practices second.
  - Only suggest buying a product if nothing in the shed is suitable, and set `requiresPurchase = true` with a concise explanation.
- **Hemisphere & Property Context:** Always pass the property's `hemisphere`, `climateZone`, current calendar month, and `tenantHandledTasks` list so seasonal pruning/feeding months are accurate and tenant-handled tasks are tagged appropriately.

## 4. Core Features (MVP v1)

### 4.1 Multi-Property Management & Interactive Cartoon Map
- **Property Switcher:** Top dropdown/chip bar to switch between properties (e.g., Home, Rental).
- **Property Setup:** Name, type (`HOME` / `RENTAL`), climate zone & hemisphere (default: `Southern Hemisphere`, `Temperate Oceanic — Christchurch, NZ`), notes, and checkboxes for `tenantHandledTasks` (e.g., `MOW`, `WATER`).
- **Satellite-to-Cartoon Map Flow:**
  1. **Primary path (Aerial Finder):** Search an address (Android `Geocoder` with OpenStreetMap Nominatim fallback) or tap **"Use My Location"** (`LocationManager`), auto-fetch a stitched 4x4 aerial tile grid via `AerialTileFetcher` (Esri World Imagery z19→z18 default with zero API key; optional LINZ NZ Aerial z20 with user-provided key stored in `SharedPreferences`), frame & crop the property in the pan/zoom preview box, and tap **"Use This View & Generate Cartoon Map"**.
  2. **Secondary fallback:** Import a top-down satellite screenshot via the Android Photo Picker (`LocalImageStore` decodes via Android `ImageDecoder` with `ALLOCATOR_SOFTWARE` and sRGB `ARGB_8888`).
  3. Send the cropped satellite image to `gemini-nano-banana-3` with a strict orthographic prompt: redraw as a clean, playful, illustrated birds-eye cartoon garden map while **strictly preserving exact proportions, dimensions, roof footprint, driveway, fences, lawn edges, and garden beds 1:1** with no perspective tilt and clutter/cars removed.
  4. Save both the original satellite image and the generated cartoon image locally.
  5. Provide a quick **"Peek Satellite"** toggle button on the map screen to verify placement accuracy, plus a **"Regenerate"** button.
- **Interactive Map Canvas (Jetpack Compose):**
  - Pinch-to-zoom (`1f..5f`), pan, and double-tap reset.
  - Plants are positioned using normalized coordinates (`mapX`, `mapY` in `0f..1f`) relative to the map image bounds so markers stay locked to exact positions across zoom levels and screen sizes.
  - **Animated Plant Markers:** 8 playful Compose Canvas vector archetypes (`FRUIT_TREE`, `BERRY_CANE`, `ROSE_FLOWER`, `CLIMBER`, `VEGGIE_HERB`, `SHRUB_BUSH`, `NATIVE_ORNAMENTAL`, `LAWN_BED`), tinted with AI-selected `primaryColorHex` and `accentColorHex`, scaled by `canopySize` (`SMALL`, `MEDIUM`, `LARGE`).
  - Markers animate with a spring bounce on tap and display a subtle pulsing indicator badge when an owner-managed task is due or overdue.

### 4.2 Add Plant Flow (Photo -> Place -> AI Analyze -> Review)
1. **Capture / Pick Photo:** Launch system camera (`ActivityResultContracts.TakePicture` via `FileProvider`) or Photo Picker.
2. **Pin on Map:** Tap the exact spot on the active property's map (zoom + satellite peek supported).
3. **AI Analysis (`gemini-4-neon`):** Sends the plant photo + property climate/hemisphere + current shed inventory + tenant-handled tasks. Returns structured JSON:
   - `commonName`, `scientificName`, `confidence`
   - `archetype`, `primaryColorHex`, `accentColorHex`, `canopySize`
   - `sunNeeds`, `waterNeeds`, `soilNeeds`, `pruningGuide`, `feedingGuide`, `healthStatus`, `aiSummary`
   - Initial list of care tasks (`title`, `taskType`, `instructions`, `matchedShedItemName`, `requiresPurchase`, `suggestedProductNote`, `handledBy`, `recurrenceType`, `intervalDays`, `activeMonths`)
4. **Confirm & Edit:** User can tweak the name, nickname, archetype, colors, or toggle/edit suggested tasks before saving.

### 4.3 Plant Overview Sheet & Detail View
- Tapping a plant marker opens an animated `ModalBottomSheet` (expandable to full detail):
  - Photo header + ability to add progress photos or run **"Re-check Health with New Photo"**.
  - Species/nickname, health pill, care conditions grid (Sun, Water, Soil), pruning & feeding routines.
  - **Upcoming Tasks** with 1-tap **"Mark Done"** (logs completion in `care_logs`, advances `nextDueAt` based on recurrence rules).
  - **Care & Harvest Log:** Timeline of completed tasks, quick user notes, and optional harvest notes.
  - Actions: Reposition on map, edit details, archive/remove plant.

### 4.4 Global Shed Inventory (Shared Across Properties)
- Single central inventory for all supplies owned by the user.
- Categories: `FERTILIZER`, `SPRAY_PEST`, `SOIL_MULCH`, `TOOL`, `OTHER`.
- Stock status: `IN_STOCK`, `LOW`, `EMPTY` (quick 1-tap toggle).
- **"Scan Label with AI" (`gemini-4-hydrogen`):** Snap/pick a photo of a fertilizer bag, bottle, or tool to auto-populate `name`, `brand`, `category`, `activeIngredientsOrNpk`, and `usageNotes`.

### 4.5 Timetable & Local Notifications
- **Schedule Screen:** Filterable by **All Properties** or individual property, with a toggle to show/hide `TENANT`-handled tasks.
- Grouped into **Overdue**, **Due Soon (7 days)**, and **Upcoming**.
- Supports three recurrence types:
  - `INTERVAL_DAYS` (e.g., every 14 or 30 days)
  - `SEASONAL_MONTHS` (e.g., months `[6, 7]` for winter pruning; schedules next occurrence in the earliest upcoming active month)
  - `ONE_OFF`
- **Local Notifications (`WorkManager`):**
  - Daily `PeriodicWorkRequest` checks enabled `OWNER` tasks due today or overdue and sends a single grouped notification summarizing pending garden jobs per property.
  - Gracefully requests `POST_NOTIFICATIONS` on Android 13+ when enabling reminders.

## 5. Room Database Schema (Extensible for v2+)
Design Room entities with clean foreign keys (`CASCADE` on delete where appropriate) and future-ready sync/extension columns:

1. **`properties`**: `id`, `name`, `propertyType` (`HOME`, `RENTAL`), `climateZone`, `hemisphere`, `notes`, `tenantHandledTasksJson`, `satelliteImagePath?`, `cartoonMapImagePath?`, `mapAspectRatio`, `createdAt`, `updatedAt`, `remoteId?`
2. **`garden_zones`** *(schema ready for v2 named beds/watering zones)*: `id`, `propertyId`, `name`, `sunExposure`, `soilType`, `polygonJson?`, `notes`, `updatedAt`
3. **`plants`**: `id`, `propertyId`, `zoneId?`, `commonName`, `scientificName`, `nickname?`, `archetype`, `primaryColorHex`, `accentColorHex`, `canopySize`, `mapX`, `mapY`, `sunNeeds`, `waterNeeds`, `soilNeeds`, `pruningGuide`, `feedingGuide`, `healthStatus`, `aiSummary`, `plantedDate?`, `status` (`ACTIVE`, `DORMANT`, `REMOVED`), `notes`, `createdAt`, `updatedAt`, `remoteId?`
4. **`plant_photos`**: `id`, `plantId`, `filePath`, `isPrimary`, `caption?`, `aiHealthNote?`, `takenAt`
5. **`shed_items`**: `id`, `name`, `brand?`, `category`, `activeIngredientsOrNpk?`, `usageNotes`, `stockStatus` (`IN_STOCK`, `LOW`, `EMPTY`), `photoPath?`, `updatedAt`, `remoteId?`
6. **`care_tasks`**: `id`, `plantId`, `propertyId`, `title`, `taskType` (`FEED`, `PRUNE`, `WATER`, `SPRAY`, `MULCH`, `HARVEST`, `MOW`, `OTHER`), `instructions`, `recommendedShedItemId?`, `requiresPurchase`, `suggestedProductNote?`, `handledBy` (`OWNER`, `TENANT`), `recurrenceType` (`INTERVAL_DAYS`, `SEASONAL_MONTHS`, `ONE_OFF`), `intervalDays?`, `activeMonthsJson?`, `nextDueAt`, `lastCompletedAt?`, `isEnabled`
7. **`care_logs`**: `id`, `plantId`, `taskId?`, `logType` (`TASK_DONE`, `NOTE`, `HARVEST`, `HEALTH_CHECK`), `notes`, `shedItemUsedId?`, `photoPath?`, `harvestYield?`, `loggedAt`

## 6. Navigation & Visual Theme ("Cozy Botanical Field Journal")
- **Floating Bottom Dock (`FloatingBottomDock` in `ui/components/BotanicalComponents.kt`):**
  1. **Map** (Full-bleed living cartoon map behind transparent status/nav bars + floating Property Switcher pill + Season & Compass badge + breeze-swaying plant markers)
  2. **Schedule** (Cross-property timetable, overdue/upcoming tasks, quick complete)
  3. **Shed** (Global shed inventory + Scan Label button)
- **Visual Direction (Follow in Phases 5–8):**
  - **Palette (`ui/theme/Color.kt` & `Theme.kt`):** Light uses warm parchment (`#F5EFE2`), cream paper cards (`#FFFBF2`), deep botanical green (`#2C4A34`), warm terracotta (`#B85D3B`), pressed-marigold (`#C9922E`), forest ink (`#1E2920`), and organic ink border (`#D8CEBC`). Dark uses pressed-moss (`#121A15`), dark herbarium cards (`#1B261F`), sage leaf (`#8FB996`), warm clay (`#D98562`), soft gold (`#DFB057`), parchment ink (`#EDE6D6`), and moss border (`#2E3E33`).
  - **Typography (`ui/theme/Type.kt`):** Fraunces (serif display/headline/title) paired with Plus Jakarta Sans (clean body/label) via `ui-text-google-fonts`, with Serif/SansSerif fallbacks for previews/offline.
  - **Reusable Field-Journal Components (`ui/components/BotanicalComponents.kt`):** Use `JournalCard` (20.dp rounded card with 1.dp ink border, 0.97f spring press feedback, and optional accent strip), `FloatingBottomDock`, and `BotanicalEmptyState` (custom Compose Canvas spot illustrations) across all new screens and sheets in Phases 5–8. Keep scrollable content and FABs padded above the floating dock.

## 7. Explicit Out of Scope / Non-Goals (v1)
- No Firebase Authentication, Firestore, Cloud Storage, or multi-user sharing.
- No live weather API integration or IoT irrigation control.
- No multi-turn AI chat screen per plant (v1 is single-shot ID + photo re-analysis).
- No Google Maps SDK / Mapbox embedding (use lightweight `AerialTileFetcher` Esri/LINZ tiles or imported satellite screenshots).
- No CameraX custom camera implementation (use system camera intent + Photo Picker).

## 8. Verification Standard
Before marking any task complete in `TASKS.md`, run:
```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```
Both tasks must pass with zero errors.