# Garden Control — CLI Execution Runbook (Phases 3–8)

Clear context (`/clear`) and commit to Git between every phase so each CLI session stays fast, cheap, and easy to roll back.

## Execution Plan Overview

| Phase | Focus | Model & Thinking | After Phase |
| :--- | :--- | :--- | :--- |
| **Phase 3** | Shed Inventory + AI Label Scanner | `Gemini Helium (Medium)` | Commit + register **App Check debug token** on phone & test Scan Label |
| **Phase 4** | Properties + Cartoon Map + Animated Markers | `Gemini 4 Neon (High)` | Commit + test satellite-to-cartoon map & pin alignment on phone |
| **Phase 5** | Add Plant Flow + Shed-Aware AI ID | `Gemini 4 Neon (High)` | Commit + test snapping a real plant in your garden |
| **Phase 6** | Plant Detail Sheet + Health Re-check + Logs | `Gemini Helium (Medium)` | Commit + verify Mark Done & progress photos |
| **Phase 7** | Timetable Screen + WorkManager Reminders | `Gemini Helium (Medium)` | Commit + verify notification prompt & filters |
| **Phase 8** | Offline/Dark-Mode Polish + Final Audit | `Gemini Helium (Low/Medium)` | Final commit + tag `v1.0-mvp` |

---

## Phase 3 — Shed Inventory & AI Label Scanner
*Model:* `/model` → **Gemini Helium (Medium)** (fresh context)

```text
Read SPEC.md and TASKS.md. Implement Phase 3 only (tasks 3.1 through 3.4: Shed Inventory UI and gemini-4-hydrogen label scanner). Keep unit tests focused on pure JVM seams (JSON label parsing and stock/validation helpers—no extra service interfaces or ViewModel test harnesses). Clean up orphan photos if the user cancels. Run .\gradlew.bat assembleDebug testDebugUnitTest, mark Phase 3 tasks [x] in TASKS.md, and stop for review.
```

### Checkpoint
1. Run on your phone, filter Logcat for `DebugAppCheckProvider`, and register the UUID in Firebase Console (**Security → App Check → Apps → (⋮) → Manage debug tokens**).
2. Restart the app and test **Scan Label** on a fertilizer bag or spray bottle.
3. Commit and `/clear`:
```powershell
git add .
git commit -m "Phase 3: Shed inventory and AI label scanner"
```

---

## Phase 4 — Properties & Interactive Cartoon Map
*Model:* Run `/clear`, then `/model` → **Gemini 4 Neon (High)**

```text
Read SPEC.md and TASKS.md. Implement Phase 4 only (tasks 4.1 through 4.5: Property management, gemini-nano-banana-3 satellite-to-cartoon map generation, interactive pan/zoom PropertyMapCanvas with satellite peek, and the 8 animated PlantMarkerCanvas archetypes).

Important implementation details:
- Compute normalized (mapX, mapY) coordinates strictly against the rendered map image bounds (ContentScale.Fit), not the outer container, so pins stay locked across zoom levels and screen sizes.
- Handle ResponseModality.IMAGE errors (ResponseStoppedException / missing bitmap) gracefully without crashing.
- Keep unit tests focused on pure JVM seams (coordinate mapping/clamping and property/tenant task serialization).

Run .\gradlew.bat assembleDebug testDebugUnitTest, mark Phase 4 tasks [x] in TASKS.md, and stop for review.
```

### Checkpoint
1. Run on your phone, create your Home & Rental properties, import a Google Maps satellite screenshot, and generate the cartoon map. Toggle **Peek Satellite** to confirm dimensions align 1:1.

### Fix Problems
Read SPEC.md, TASKS.md, and inspect the current codebase (especially LocalImageStore, PropertyMapCanvas, MapScreen, ShedScreen, GardenNav, and ui/theme/).

Implement a focused Phase 4.5 upgrade covering three areas before we move to Phase 5:

1. Fix Image Decoding Crash (LocalImageStore)
- Replace BitmapFactory + ExifInterface URI decoding with Android's ImageDecoder (minSdk is 31): use ImageDecoder.createSource(contentResolver, uri), set decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE, compute target dimensions inside OnHeaderDecodedListener to cap the longest edge at maxDimension, and never reuse an InputStream.
- Ensure PNG, JPEG, WebP, HEIC, and wide-gamut screenshots decode reliably into software ARGB_8888 Bitmaps suitable for Firebase AI and local JPEG/PNG saving.

2. Auto-Fetch Satellite Imagery (Address / GPS -> Crop -> Cartoonize)
- Add an AerialTileFetcher service (pure HttpURLConnection + Kotlin coroutines on Dispatchers.IO, no heavy SDKs):
  - Default provider (zero API key): Esri World Imagery at https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x} (NOTE: y before x; default zoom 19 with automatic fallback to zoom 18 if a tile fails or returns blank).
  - Optional high-res NZ provider: LINZ Aerial Basemap at https://basemaps.linz.govt.nz/v1/tiles/aerial/3857/{z}/{x}/{y}.webp?api={key} (NOTE: x before y; zoom 20). Store an optional LINZ API key in SharedPreferences so users can paste a free key in the finder UI anytime.
  - Stitch a 3x3 (or 4x4) tile grid centered on the target lat/lon into a single crisp Bitmap, and expose pure JVM lat/lon-to-tile math helpers with unit tests.
- Add address lookup using Android Geocoder with an OpenStreetMap Nominatim fallback (https://nominatim.openstreetmap.org/search?format=json&limit=5&q=... with a custom User-Agent header), plus a "Use My Location" button via Android LocationManager (add ACCESS_COARSE_LOCATION and ACCESS_FINE_LOCATION permissions and runtime request).
- Update the property map setup flow so the primary path is: Search Address / Use My Location -> pan & zoom framing preview box over the fetched aerial image -> "Use This View & Generate Cartoon Map". Keep "Import from Gallery" as a secondary fallback button.

3. "Cozy Botanical Field Journal" Visual Overhaul
- Palette (ui/theme/Color.kt & Theme.kt):
  - Light: warm parchment background (#F5EFE2), cream paper cards (#FFFBF2), deep botanical green primary (#2C4A34), warm terracotta secondary (#B85D3B), pressed-marigold accent (#C9922E), forest ink (#1E2920), subtle ink border (#D8CEBC).
  - Dark: deep pressed-moss background (#121A15), dark herbarium cards (#1B261F), sage leaf primary (#8FB996), warm clay secondary (#D98562), soft gold accent (#DFB057), parchment ink (#EDE6D6), subtle moss border (#2E3E33).
- Typography (ui/theme/Type.kt): Add androidx.compose.ui:ui-text-google-fonts (managed by Compose BOM) and pair Fraunces (serif display/headline/title) with Plus Jakarta Sans (clean body/label), with graceful FontFamily.Serif / FontFamily.SansSerif fallbacks for previews/offline.
- Custom Components (ui/components/BotanicalComponents.kt — reusable for Phases 5-8):
  - JournalCard: rounded 20.dp parchment/herbarium card with 1.dp organic ink border, gentle spring scale-down (0.97f) on press, and optional subtle warm accent strip.
  - FloatingBottomDock: replace the flat full-width Material NavigationBar in GardenNav with a floating translucent pill dock hovering above the system navigation bar with a spring-animated active capsule indicator.
  - BotanicalEmptyState: custom Compose Canvas spot illustrations (terracotta pot, garden trowel/shears, botanical sprig) instead of plain grey Material icons.
- Living Full-Bleed Map Screen:
  - Render PropertyMapCanvas edge-to-edge behind transparent status/nav bars with a floating translucent Property Switcher pill at top (instead of a heavy solid TopAppBar), a small Season & Compass badge (e.g., Summer · N↑), and a subtle staggered breeze-sway animation (±1.5 deg) on PlantMarkerCanvas markers.
- Apply the new JournalCard, typography, and BotanicalEmptyState to ShedScreen and Property management sheets as well.

Approved—proceed with Phase 4.5. Two quick guardrails while implementing:
1. Make sure font_certs.xml uses the real official Google Play Services font provider certificates (no placeholder hashes), so Fraunces and Plus Jakarta Sans actually load on device instead of silently falling back.
2. Make sure the framing/crop step actually crops the stitched aerial Bitmap to the user's framed box before sending it to MapCartoonizerService (and include a custom User-Agent header on Nominatim requests).

Keep unit tests focused on pure JVM seams (lat/lon-to-XYZ tile math, Esri vs LINZ URL formatting, and coordinate clamping). Preserve all AGP 9.5.3 Gradle guardrails. Run .\gradlew.bat assembleDebug testDebugUnitTest, update SPEC.md briefly if needed so Phases 5-8 follow these new components, and stop for my review.
---



```
0124a2c0-fc41-4099-aede-7a73094b1f5d
```

2. Commit and `/clear`:
```powershell
git add .
git commit -m "Phase 4: Multi-property switcher, cartoon map AI, and interactive canvas"
```

## Phase 5 — Add Plant Flow & Shed-Aware AI Identification
*Model:* Run `/clear`, keep `/model` → **Gemini 4 Neon (High)**

```text
Read SPEC.md and TASKS.md. Implement Phase 5 only (tasks 5.1 through 5.4: PlantAiService using gemini-4-neon with strict budget-first shed injection and hemisphere/tenant context, plus the multi-step AddPlantFlow).

Important implementation details:
- Pass IN_STOCK and LOW shed items (with names and activeIngredientsOrNpk) into the prompt so matchedShedItemName maps reliably back to local ShedItemEntity IDs.
- Preserve zoom and satellite-peek during the "Pin on Map" step.
- Keep unit tests focused on pure JVM seams (AI JSON parsing, malformed field fallbacks, and shed item matching).

Run .\gradlew.bat assembleDebug testDebugUnitTest, mark Phase 5 tasks [x] in TASKS.md, and stop for review.
```

### Checkpoint
1. Snap a photo of a plant in your garden, pin it on the map, and verify Gemini identifies it accurately and references items from your Shed Inventory.
2. Commit and `/clear`:
```powershell
git add .
git commit -m "Phase 5: Add plant flow and shed-aware Gemini identification"
```

---

## Phase 6 — Plant Overview Sheet, Progress Photos & Care Logs
*Model:* Run `/clear`, switch `/model` → **Gemini Helium (Medium)**

```text
Read SPEC.md and TASKS.md. Implement Phase 6 only (tasks 6.1 through 6.4: animated PlantDetailSheet on marker tap, 1-tap Mark Done logging and due-date advancement via TaskScheduleCalculator, progress photos, Re-check Health with gemini-4-neon, Move on Map, and delete/archive with local image cleanup).

Keep unit tests focused on pure JVM seams (health re-check response parsing and care-log/due-date update helpers). Run .\gradlew.bat assembleDebug testDebugUnitTest, mark Phase 6 tasks [x] in TASKS.md, and stop for review.
```

### Checkpoint
```powershell
git add .
git commit -m "Phase 6: Plant detail sheet, care logs, and health re-check"
```

---

## Phase 7 — Timetable Screen & WorkManager Notifications
*Model:* Run `/clear`, keep `/model` → **Gemini Helium (Medium)**

```text
Read SPEC.md and TASKS.md. Implement Phase 7 only (tasks 7.1 through 7.4: ScheduleViewModel and ScheduleScreen with property filters, tenant-task toggle, Overdue/Due Soon/Upcoming grouping, 1-tap complete, snooze +3d/+7d, manual task creation, GardenReminderWorker + NotificationHelper, and the lightweight Settings sheet with POST_NOTIFICATIONS permission handling).

Keep unit tests focused on pure JVM seams (schedule grouping/filtering and snooze date calculations). Run .\gradlew.bat assembleDebug testDebugUnitTest, mark Phase 7 tasks [x] in TASKS.md, and stop for review.
```

### Checkpoint
```powershell
git add .
git commit -m "Phase 7: Cross-property schedule screen and WorkManager notifications"
```

---

## Phase 8 — Polish & End-to-End Verification
*Model:* Run `/clear`, drop `/model` → **Gemini Helium (Low)** *(bump to **Medium** only if non-trivial fixes are needed)*

```text
Read SPEC.md and TASKS.md. Implement Phase 8 only (tasks 8.1 through 8.3):
- Audit all screens for clean empty states, dark-mode contrast, and graceful offline error messages when Firebase AI calls fail (confirm local map, plants, shed, and schedule remain fully usable offline).
- Verify all @Preview composables compile cleanly with mock data.
- Check for unused imports, dead files, or leaked bitmap/file references.
- Run .\gradlew.bat assembleDebug testDebugUnitTest, mark Phase 8 tasks [x] in TASKS.md, and report a concise summary of any fixes made.
```

### Final Commit & Tag
```powershell
git add .
git commit -m "Phase 8: Polish, offline resilience, and MVP verification"
git tag v1.0-mvp
git push origin main --tags
```

---

## Troubleshooting Tip
If any phase hits a stubborn Gradle or Compose error twice in a row on `Helium`, switch `/model` to **`Gemini 4 Neon (High)`** for that fix, then drop back down for the next phase.


