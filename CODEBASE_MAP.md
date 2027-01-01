# CODEBASE_MAP

## File Tree (`app/src/{main,test,debug,release}/java/nz/brewjunk/gardencontrol/`)
- `main/`: `GardenControlApp.kt`, `MainActivity.kt`
  - `data/ai/`: `AiConfig.kt`, `MapCartoonizerService.kt`, `PlantAiParser.kt`, `PlantAiService.kt`, `ShedAiService.kt`
  - `data/local/`: `Entities.kt`, `GardenDaos.kt`, `GardenDatabase.kt`, `GardenTypeConverters.kt`, `LocalImageStore.kt`, `ReminderPreferences.kt`
  - `data/map/`: `AerialTileFetcher.kt`, `GeocodingHelper.kt`, `LinzKeyStore.kt` | `data/model/`: `GardenEnums.kt`
  - `data/repository/`: `PlantRepository.kt`, `PropertyRepository.kt`, `ScheduleRepository.kt`, `ShedRepository.kt`
  - `di/`: `AppContainer.kt`
  - `domain/`: `MapCoordinateTransform.kt`, `ScheduleOrganizer.kt`, `SecurityUtils.kt`, `ShedItemMatcher.kt`, `SplashTiming.kt`, `TaskScheduleCalculator.kt`, `TileMath.kt`
  - `notifications/`: `GardenReminderWorker.kt`, `NotificationHelper.kt`
  - `ui/components/`: `BotanicalComponents.kt`, `PhotoCaptureLaunchers.kt`
  - `ui/map/`: `AerialFinderSheet.kt`, `MapOverlays.kt`, `MapScreen.kt`, `MapViewModel.kt`, `PlantDetailSheet.kt`, `PlantMarkerCanvas.kt`, `PropertyEditorSheet.kt`, `PropertyFormState.kt`, `PropertyMapCanvas.kt`, `QuickCareLogDialog.kt`
  - `ui/navigation/`: `GardenNav.kt` | `ui/plant/`: `AddPlantFlowScreen.kt`, `AddPlantPhotoStep.kt`, `AddPlantPinStep.kt`, `AddPlantReviewStep.kt`, `AddPlantViewModel.kt`
  - `ui/schedule/`: `AddTaskDialog.kt`, `ReminderSettingsSheet.kt`, `ScheduleScreen.kt`, `ScheduleViewModel.kt`
  - `ui/shed/`: `ShedItemEditorDialog.kt`, `ShedScreen.kt`, `ShedViewModel.kt` | `ui/splash/`: `BotanicalSplashScreen.kt`
  - `ui/theme/`: `Color.kt`, `Theme.kt`, `Type.kt`
- `debug/` & `release/`: `AppCheckInstaller.kt` (Debug vs. Play Integrity App Check)
- `test/`:
  - `data/ai/`: `PlantAiServiceTest.kt`, `SecurityHardeningTest.kt`, `ShedAiServiceTest.kt`
  - `domain/`: `MapCoordinateTransformTest.kt`, `ScheduleOrganizerTest.kt`, `SecurityUtilsTest.kt`, `ShedItemMatcherTest.kt`, `SplashTimingTest.kt`, `TaskScheduleCalculatorTest.kt`, `TileMathTest.kt`
  - `ui/map/`: `PropertyFormStateTest.kt` | `ui/shed/`: `ShedUiStateTest.kt`

## `di/AppContainer.kt`
- `class AppContainer(context: Context)`: `appContext`, `firebaseAi`, `database`, `imageStore`, `propertyRepository`, `plantRepository`, `shedRepository`, `scheduleRepository`, `shedAiService`, `plantAiService`, `mapCartoonizerService`, `aerialTileFetcher`
- `internal inline fun <reified VM : ViewModel> createViewModelFactory(crossinline creator: () -> VM): ViewModelProvider.Factory`

## `data/local/Entities.kt`
- `PropertyEntity(id, name, propertyType, climateZone, hemisphere, notes, tenantHandledTasksJson, satelliteImagePath, cartoonMapImagePath, mapAspectRatio, createdAt, updatedAt, remoteId)`
- `GardenZoneEntity(id, propertyId, name, sunExposure, soilType, polygonJson, notes, updatedAt)`
- `PlantEntity(id, propertyId, zoneId, commonName, scientificName, nickname, archetype, primaryColorHex, accentColorHex, canopySize, mapX, mapY, sunNeeds, waterNeeds, soilNeeds, pruningGuide, feedingGuide, healthStatus, aiSummary, plantedDate, status, notes, createdAt, updatedAt, remoteId)`
- `PlantPhotoEntity(id, plantId, filePath, isPrimary, caption, aiHealthNote, takenAt)`
- `ShedItemEntity(id, name, brand, category, activeIngredientsOrNpk, usageNotes, stockStatus, photoPath, updatedAt, remoteId)`
- `CareTaskEntity(id, plantId, propertyId, title, taskType, instructions, recommendedShedItemId, requiresPurchase, suggestedProductNote, handledBy, recurrenceType, intervalDays, activeMonthsJson, nextDueAt, lastCompletedAt, isEnabled)`
- `CareLogEntity(id, plantId, taskId, logType, notes, shedItemUsedId, photoPath, harvestYield, loggedAt)`

## `data/local/GardenDatabase.kt` & `GardenDaos.kt`
- `abstract class GardenDatabase : RoomDatabase()`: `propertyDao()`, `gardenZoneDao()`, `plantDao()`, `shedItemDao()`, `careTaskDao()`, `careLogDao()`, `companion.getInstance(context)`
- Projections: `PlantWithDueCount(plant, ownerDueTaskCount, primaryPhotoPath)`, `PlantDetailRecord(plant, photos, tasks, logs)`, `ScheduleTaskItem(task, plantCommonName, plantNickname, propertyName, recommendedShedItemName)`
- `PropertyDao`: `observeAll()`, `observeById(id)`, `getById(id)`, `getAll()`, `insert(property)`, `update(property)`, `delete(property)`, `deleteById(id)`
- `GardenZoneDao`: `observeByProperty(propertyId)`, `insert(zone)`, `update(zone)`, `delete(zone)`
- `PlantDao`: `observePlantsWithDueCounts(propertyId, dueBeforeEpochMillis, ownerHandledBy, excludedStatus)`, `observePlantDetail(plantId)`, `getPlantDetail(plantId)`, `getById(plantId)`, `getPhotoPathsForPlant(plantId)`, `getLogPhotoPathsForPlant(plantId)`, `getPhotoPathsForProperty(propertyId)`, `getLogPhotoPathsForProperty(propertyId)`, `insert(plant)`, `update(plant)`, `updatePosition(plantId, mapX, mapY, updatedAt)`, `deleteById(plantId)`, `insertPhoto(photo)`, `clearPrimaryPhotos(plantId)`, `getPhotoById(photoId)`, `deletePhotoById(photoId)`
- `ShedItemDao`: `observeItems(category)`, `getByStockStatuses(statuses)`, `getById(id)`, `insert(item)`, `update(item)`, `updateStockStatus(id, status, updatedAt)`, `deleteById(id)`
- `CareTaskDao`: `observeSchedule(propertyId, includeTenant, ownerHandledBy, excludedStatus)`, `getDueOwnerTasks(dueBeforeEpochMillis, ownerHandledBy, excludedStatus)`, `getById(taskId)`, `insert(task)`, `insertAll(tasks)`, `update(task)`, `deleteById(taskId)`
- `CareLogDao`: `observeForPlant(plantId)`, `insert(log)`, `deleteById(logId)`

## `data/repository/`
- `PropertyRepository`: `observeProperties()`, `observeProperty(id)`, `observeZones(propertyId)`, `getProperty(id)`, `getAllProperties()`, `deleteProperty(id)`, `saveZone(zone)`, `saveProperty(id, name, propertyType, climateZone, hemisphere, notes, tenantHandledTasks)`, `updateMaps(propertyId, satelliteImagePath, cartoonMapImagePath, mapAspectRatio, clearCartoonMap)`
- `PlantRepository`: `observePlantsForProperty(propertyId, dueBeforeEpochMillis)`, `observePlantDetail(plantId)`, `getPlant(id)`, `getPlantDetail(id)`, `updatePlant(plant)`, `movePlant(id, mapX, mapY)`, `deletePlant(id)`, `savePlantWithInitialData(plant, primaryPhotoPath, initialTasks)`, `addPlantPhoto(plantId, filePath, isPrimary, caption, aiHealthNote)`, `deletePlantPhoto(photoId)`, `addCareLog(plantId, logType, notes, shedItemUsedId, photoPath, harvestYield, taskId)`
- `ShedRepository`: `observeItems(category)`, `getAvailableItems()`, `getItem(id)`, `saveItem(item)`, `setStockStatus(id, status)`, `deleteItem(id)`
- `ScheduleRepository`: `observeSchedule(propertyId, includeTenant)`, `getDueOwnerTasks(dueBeforeEpochMillis)`, `saveTask(task)`, `deleteTask(taskId)`, `markTaskDone(taskId, notes, shedItemUsedId, completionDate, zoneId)`, `snoozeTask(taskId, days, referenceDate, zoneId)`

## `data/ai/AiConfig.kt`
- `object AiConfig`: `PLANT_EXPERT_MODEL = "gemini-4-neon"`, `QUICK_SCAN_MODEL = "gemini-4-hydrogen"`, `MAP_ARTIST_MODEL = "gemini-nano-banana-3"`, `MAX_PHOTO_DIMENSION_PX = 1024`, `PHOTO_JPEG_QUALITY = 85`, `MAX_MAP_DIMENSION_PX = 1536`, `DEFAULT_HEMISPHERE`, `DEFAULT_CLIMATE_ZONE`, `BUDGET_FIRST_SYSTEM_RULE`, `ai: FirebaseAI`, `friendlyAiErrorMessage(error, fallback)`

## `data/local/LocalImageStore.kt` & `ReminderPreferences.kt`
- `enum class ImageBucket { MAPS, PLANTS, SHED }` | `data class SavedImage(absolutePath, width, height) { aspectRatio }`
- `internal fun decodeSoftwareSrgbBounded(source, maxWidth, maxHeight, maxPixels, targetMaxDimensionPx, dimensionErrorMessage): Bitmap`
- `class LocalImageStore(context)`: `saveFromUri(...)`, `saveBitmap(...)`, `loadBitmap(absolutePath, maxDimensionPx)`, `deleteFile(path)`, `deleteFiles(paths)`, `deleteTempCameraFile(path)`, `sweepStaleCameraCache(maxAgeMillis)`, `CAMERA_CACHE_DIR = "camera"`
- `data class ReminderSettings(enabled = false, hour = 8, minute = 0) { formattedTime() }` | `class ReminderPreferences(context)`: `load()`, `save(settings)`

## `domain/` (pure Kotlin, zero `android.*` imports)
- `SecurityUtils.kt`: `PayloadTooLargeException : IOException`, `object SecurityUtils` (`MAX_TILE_BYTES`, `MAX_NOMINATIM_BYTES`, `MAX_INLINE_IMAGE_BYTES`, `MAX_TILE_DIMENSION_PX`, `MAX_INLINE_IMAGE_DIMENSION_PX`, `MAX_SOURCE_IMAGE_DIMENSION_PX`, `MAX_SOURCE_IMAGE_PIXELS`, `MAX_FILE_PREFIX_LENGTH`, `redactSensitiveUrlParams`, `readBoundedBytes`, `isValidImageDimensions`, `sanitizeFilePrefix`)
- `TaskScheduleCalculator.kt`: `MIN_INTERVAL_DAYS = 1`, `MAX_INTERVAL_DAYS = 365`, `seasonForMonth`, `startOfDayEpochMillis`, `endOfDayEpochMillis`, `toLocalDate`, `computeInitialDueAt`, `computeNextDueAfterCompletion`, `nextSeasonalDate`, `computeSnoozedDueAt`, `formatRecurrenceSummary`
- `ScheduleOrganizer.kt`: `enum class ScheduleBucket { OVERDUE, DUE_SOON, UPCOMING }`, `GroupedSchedule(overdue, dueSoon, upcoming)`, `ReminderSummary(totalCount, overdueCount, propertyLines, headline, body)`, `object ScheduleOrganizer` (`classifyBucket`, `groupTasks`, `buildReminderSummary`, `computeInitialDelayMillis`)

## `notifications/`
- `object NotificationHelper`: `CHANNEL_ID`, `NOTIFICATION_ID`, `ensureChannel(context)`, `hasNotificationPermission(context)`, `showSummaryNotification(context, summary)`
- `class GardenReminderWorker(appContext, params) : CoroutineWorker`: `WORK_NAME`, `scheduleDaily(context, hour, minute)`, `cancel(context)`

## `ui/` Key Components & Schedule Feature
- `BotanicalComponents.kt`: `JournalCard(...)`, `DockNavItem`, `FloatingBottomDock(...)`, `BotanicalIllustration { TERRACOTTA_POT, GARDEN_TOOLS, BOTANICAL_SPRIG }`, `BotanicalEmptyState(...)`, `InlineErrorBanner(...)`, `BotanicalBadgePill(...)`, `SHORT_DATE_PATTERN`, `rememberShortDateFormatter()`
- `PhotoCaptureLaunchers.kt`: `PhotoCaptureLaunchers` (`launchCamera()`, `launchGallery()`), `rememberPhotoCaptureLaunchers(filePrefix, onImageSelected)`, `PhotoSourceDialog(...)`
- `ui/schedule/`: `ScheduleViewModel` (+ `factory(appContainer)`, `PlantChoice`, `ScheduleUiState`, `uiState`, filter/done/snooze/delete/create/settings/snackbar actions), `ScheduleScreen`, `ScheduleScreenContent`, `ReminderSettingsSheet` (`POST_NOTIFICATIONS` on API 33+), `AddTaskDialog`
