# AGENTS.md — Garden Control (`nz.brewjunk.gardencontrol`)

Personal, local-first Android garden manager (multi-property, NZ / Southern Hemisphere aware, budget-first shed inventory, "Cozy Botanical Field Journal" UI).



## Context & Discovery Rules
- Read `CODEBASE_MAP.md` first (when present) before browsing source folders.
- Read only the active section of `SPEC.md` and the active phase in `TASKS.md`. Do **not** scan unrelated screens or completed phases unless a compiler error points directly to them.
- When adding or changing public files/signatures, update `CODEBASE_MAP.md` in the same task.

## Context & Compaction Safety
- **Save progress on disk, not in chat:** Mark each completed sub-task (e.g., `6.1`, `6.2`) as `[x]` in `TASKS.md` and update `CODEBASE_MAP.md` as soon as its targeted test passes—do not wait until the end of the phase.
- **Keep tool output lean:** Run single test classes during edits and always pass `-q` to Gradle commands. Never dump full files or long logs into responses.
- **Post-compaction recovery:** If this session was just auto-compacted, immediately re-read `AGENTS.md`, `CODEBASE_MAP.md`, and the active phase of `TASKS.md` before editing any code.
- **Clean stop boundaries:** Stop after finishing the requested phase—or after 2 failed attempts on the same error—leave the tree verifiable, and remind the user to run `/clear-head-onward` then `/clear`.

## Verification Commands (PowerShell)
- **Targeted unit test during edits:** `.\gradlew.bat testDebugUnitTest --tests "<FullyQualifiedTestClass>" -q`
- **Full verification (required before commit or marking tasks `[x]`):** `.\gradlew.bat assembleDebug testDebugUnitTest -q`

## Locked Tech Stack & Gradle Guardrails (Hard Violations)
- `minSdk = 31`, `compileSdk = 37`, `targetSdk = 37`, AGP `9.5.3`, Kotlin `2.2.10`, Java `11`, Compose BOM `2026.02.01`.
- **DO NOT** add the legacy `kotlin-android` plugin or rewrite `compileSdk { version = release(37) }` to AGP 8 syntax.
- **DO NOT** use deprecated Firebase `-ktx` artifacts (Firebase BoM `35.3.0`; Kotlin APIs live in the main artifacts).
- **DO NOT** add Hilt, Koin, Google Maps SDK, Mapbox, CameraX, or Firebase Auth/Firestore in v1. Use manual DI via `AppContainer` in `GardenControlApp`.
- **Secrets:** Never commit `app/google-services.json`, API keys, or `.handoff.md` (keep both gitignored).

## Architecture, KMP Boundary & Testing
- **Pattern:** MVVM + Repository + unidirectional `StateFlow`. Room `2.8.5` with KSP schema export enabled (`app/schemas`).
- **KMP purity:** Keep `domain/` and AI JSON parsing/prompt-building logic 100% pure Kotlin with **zero `android.*` imports**. Isolate `Context`, `Uri`, and `Bitmap` inside `data/local/` and `data/ai/`.
- **Tests:** Focus unit tests on pure JVM behavior seams (recurrence math, JSON parsing + malformed fallbacks, shed matching, coordinate/tile math, schedule filtering/snooze). Avoid mocking internal collaborators or adding speculative wrapper interfaces.

## Images, Storage & Offline Resilience
- Decode all camera/gallery/aerial images via `LocalImageStore` using Android `ImageDecoder` with `ImageDecoder.ALLOCATOR_SOFTWARE` (never reuse `InputStream` or regress to `BitmapFactory` + `ExifInterface`).
- Persist media under `context.filesDir` (`maps/`, `plants/`, `shed/`) and delete orphaned/removed image files.
- Downscale before AI upload (`maxDimension = 1024` JPEG 85% for plants/labels; `1536` for satellite maps).
- App must stay 100% usable offline for maps, plants, shed, and schedule; Firebase AI failures (including `ResponseStoppedException` / missing image) must surface clean, non-crashing error states.

## Firebase AI Logic (`data/ai/AiConfig.kt`)
- Backend: `Firebase.ai(backend = GenerativeBackend.googleAI())` with `DebugAppCheckProviderFactory` in debug builds.
- Models:
  - `gemini-4-neon` — Plant ID, health re-check, care guide & task schedule (Structured JSON).
  - `gemini-4-hydrogen` — Shed product label scan (Structured JSON).
  - `gemini-nano-banana-3` — Satellite-to-cartoon map generation (`ResponseModality.IMAGE`).
- **Budget-first & NZ context:** Every plant care/health prompt must inject `IN_STOCK`/`LOW` shed items (with `activeIngredientsOrNpk`), prioritizing owned supplies before setting `requiresPurchase = true`, plus property `hemisphere`, `climateZone`, current calendar month, and `tenantHandledTasks`.

## Design System — "Cozy Botanical Field Journal"
- Use the custom botanical theme in `ui/theme/` (`dynamicColor = false`, Fraunces headings + Plus Jakarta Sans body with `Serif`/`SansSerif` fallbacks; parchment/botanical green light palette and pressed-moss/sage dark palette).
- Reuse `JournalCard`, `FloatingBottomDock`, and `BotanicalEmptyState` from `ui/components/BotanicalComponents.kt`. Do not fall back to generic flat Material 3 cards or grey icon empty states.
- Include `@Preview` composables with mock state for every screen and custom UI component.


## Architect / Builder Relay
- `for-human/NEXT_TASK.md` is the Architect → Builder handoff brief (strictly follow its `Read ONLY` allowlist).
- `for-human/LAST_RESULT.md` is the Builder → Architect status receipt (≤ 12 lines).

## Design stlye
- Follow `~/.gemini/MY_STYLE.md`