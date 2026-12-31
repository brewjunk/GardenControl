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
2. Commit and `/clear`:
```powershell
git add .
git commit -m "Phase 4: Multi-property switcher, cartoon map AI, and interactive canvas"
```

---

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