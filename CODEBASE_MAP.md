# CODEBASE_MAP

## File Tree (`app/src/{main,test}/java/nz/brewjunk/gardencontrol/`)
- `main/`: `GardenControlApp.kt`, `MainActivity.kt`
  - `data/ai/`: `AiConfig.kt`, `MapCartoonizerService.kt`, `PlantAiParser.kt`, `PlantAiService.kt`, `ShedAiService.kt`
  - `data/local/`: `Entities.kt`, `GardenDaos.kt`, `GardenDatabase.kt`, `GardenTypeConverters.kt`, `LocalImageStore.kt`, `ReminderPreferences.kt`
  - `data/map/`: `AerialTileFetcher.kt`
  - `data/model/`: `GardenEnums.kt`
  - `data/repository/`: `PlantRepository.kt`, `PropertyRepository.kt`, `ScheduleRepository.kt`, `ShedRepository.kt`
  - `di/`: `AppContainer.kt`
  - `domain/`: `MapCoordinateTransform.kt`, `ScheduleOrganizer.kt`, `SecurityUtils.kt`, `ShedItemMatcher.kt`, `SplashTiming.kt`, `TaskScheduleCalculator.kt`, `TileMath.kt`
  - `domain/SecurityUtils.kt`: `class PayloadTooLargeException(message: String) : IOException`, `object SecurityUtils` (`MAX_TILE_BYTES`, `MAX_NOMINATIM_BYTES`, `MAX_INLINE_IMAGE_BYTES`, `MAX_TILE_DIMENSION_PX`, `MAX_INLINE_IMAGE_DIMENSION_PX`, `MAX_SOURCE_IMAGE_PIXELS`, `MAX_FILE_PREFIX_LENGTH`, `redactSensitiveUrlParams`, `readBoundedBytes`, `isValidImageDimensions`, `sanitizeFilePrefix`) — pure Kotlin, zero `android.*` imports.
- `notifications/`: `GardenReminderWorker.kt`, `NotificationHelper.kt`
  - `ui/components/`: `BotanicalComponents.kt`, `PhotoCaptureLaunchers.kt`
  - `ui/map/`: `AerialFinderSheet.kt`, `MapScreen.kt`, `MapViewModel.kt`, `PlantDetailSheet.kt`, `PlantMarkerCanvas.kt`, `PropertyEditorSheet.kt`, `PropertyMapCanvas.kt`
  - `ui/navigation/`: `GardenNav.kt`
  - `ui/plant/`: `AddPlantFlowScreen.kt`, `AddPlantViewModel.kt`
  - `ui/schedule/`: `AddTaskDialog.kt`, `ReminderSettingsSheet.kt`, `ScheduleScreen.kt`, `ScheduleViewModel.kt`
  - `ui/shed/`: `ShedScreen.kt`, `ShedViewModel.kt`
  - `ui/splash/`: `BotanicalSplashScreen.kt`
  - `ui/theme/`: `Color.kt`, `Theme.kt`, `Type.kt`
- `test/`:
  - `data/ai/`: `PlantAiServiceTest.kt`, `SecurityHardeningTest.kt`, `ShedAiServiceTest.kt`
  - `domain/`: `MapCoordinateTransformTest.kt`, `ScheduleOrganizerTest.kt`, `SecurityUtilsTest.kt`, `ShedItemMatcherTest.kt`, `SplashTimingTest.kt`, `TaskScheduleCalculatorTest.kt`, `TileMathTest.kt`
- `debug/` & `release/`: `AppCheckInstaller.kt` (source-set split for Debug vs. Play Integrity App Check)
  - `ui/map/`: `PropertyFormStateTest.kt` | `ui/shed/`: `ShedUiStateTest.kt`

## `di/AppContainer.kt`
- `class AppContainer(context: Context)`
  - `appContext: Context`, `firebaseAi: FirebaseAI`, `database: GardenDatabase`, `imageStore: LocalImageStore`
  - `propertyRepository: PropertyRepository`, `plantRepository: PlantRepository`, `shedRepository: ShedRepository`, `scheduleRepository: ScheduleRepository`
  - `shedAiService: ShedAiService`, `plantAiService: PlantAiService`, `mapCartoonizerService: MapCartoonizerService`, `aerialTileFetcher: AerialTileFetcher`

## `data/local/Entities.kt`
- `PropertyEntity(id: Long = 0, name: String, propertyType: PropertyType = HOME, climateZone: String, hemisphere: String, notes: String = "", tenantHandledTasksJson: String = "[]", satelliteImagePath: String? = null, cartoonMapImagePath: String? = null, mapAspectRatio: Float = 1f, createdAt: Long, updatedAt: Long, remoteId: String? = null)`
- `GardenZoneEntity(id: Long = 0, propertyId: Long, name: String, sunExposure: String = "", soilType: String = "", polygonJson: String? = null, notes: String = "", updatedAt: Long)`
- `PlantEntity(id: Long = 0, propertyId: Long, zoneId: Long? = null, commonName: String, scientificName: String = "", nickname: String? = null, archetype: PlantArchetype = SHRUB_BUSH, primaryColorHex: String = "#4CAF50", accentColorHex: String = "#81C784", canopySize: CanopySize = MEDIUM, mapX: Float, mapY: Float, sunNeeds: String = "", waterNeeds: String = "", soilNeeds: String = "", pruningGuide: String = "", feedingGuide: String = "", healthStatus: String = "Healthy", aiSummary: String = "", plantedDate: Long? = null, status: PlantStatus = ACTIVE, notes: String = "", createdAt: Long, updatedAt: Long, remoteId: String? = null)`
- `PlantPhotoEntity(id: Long = 0, plantId: Long, filePath: String, isPrimary: Boolean = false, caption: String? = null, aiHealthNote: String? = null, takenAt: Long)`
- `ShedItemEntity(id: Long = 0, name: String, brand: String? = null, category: ShedCategory = OTHER, activeIngredientsOrNpk: String? = null, usageNotes: String = "", stockStatus: StockStatus = IN_STOCK, photoPath: String? = null, updatedAt: Long, remoteId: String? = null)`
- `CareTaskEntity(id: Long = 0, plantId: Long, propertyId: Long, title: String, taskType: TaskType = OTHER, instructions: String = "", recommendedShedItemId: Long? = null, requiresPurchase: Boolean = false, suggestedProductNote: String? = null, handledBy: HandledBy = OWNER, recurrenceType: RecurrenceType = ONE_OFF, intervalDays: Int? = null, activeMonthsJson: String? = null, nextDueAt: Long, lastCompletedAt: Long? = null, isEnabled: Boolean = true)`
- `CareLogEntity(id: Long = 0, plantId: Long, taskId: Long? = null, logType: CareLogType = NOTE, notes: String = "", shedItemUsedId: Long? = null, photoPath: String? = null, harvestYield: String? = null, loggedAt: Long)`

## `data/local/GardenDatabase.kt` & `GardenDaos.kt`
- `abstract class GardenDatabase : RoomDatabase()`: `propertyDao(): PropertyDao`, `gardenZoneDao(): GardenZoneDao`, `plantDao(): PlantDao`, `shedItemDao(): ShedItemDao`, `careTaskDao(): CareTaskDao`, `careLogDao(): CareLogDao`, `companion.getInstance(context: Context): GardenDatabase`
- `PlantWithDueCount(plant: PlantEntity, ownerDueTaskCount: Int, primaryPhotoPath: String?)`
- `PlantDetailRecord(plant: PlantEntity, photos: List<PlantPhotoEntity>, tasks: List<CareTaskEntity>, logs: List<CareLogEntity>)`
- `ScheduleTaskItem(task: CareTaskEntity, plantCommonName: String, plantNickname: String?, propertyName: String, recommendedShedItemName: String?)`
- `PropertyDao`: `observeAll(): Flow<List<PropertyEntity>>`; `observeById(id: Long): Flow<PropertyEntity?>`; `suspend getById(id: Long): PropertyEntity?`; `suspend getAll(): List<PropertyEntity>`; `suspend insert(property: PropertyEntity): Long`; `suspend update(property: PropertyEntity)`; `suspend delete(property: PropertyEntity)`; `suspend deleteById(id: Long)`
- `GardenZoneDao`: `observeByProperty(propertyId: Long): Flow<List<GardenZoneEntity>>`; `suspend insert(zone: GardenZoneEntity): Long`; `suspend update(zone: GardenZoneEntity)`; `suspend delete(zone: GardenZoneEntity)`
- `PlantDao`: `observePlantsWithDueCounts(propertyId: Long, dueBeforeEpochMillis: Long, ownerHandledBy: HandledBy = OWNER, excludedStatus: PlantStatus = REMOVED): Flow<List<PlantWithDueCount>>`; `observePlantDetail(plantId: Long): Flow<PlantDetailRecord?>`; `suspend getPlantDetail(plantId: Long): PlantDetailRecord?`; `suspend getById(plantId: Long): PlantEntity?`; `suspend getPhotoPathsForPlant(plantId: Long): List<String>`; `suspend getLogPhotoPathsForPlant(plantId: Long): List<String>`; `suspend getPhotoPathsForProperty(propertyId: Long): List<String>`; `suspend getLogPhotoPathsForProperty(propertyId: Long): List<String>`; `suspend insert(plant: PlantEntity): Long`; `suspend update(plant: PlantEntity)`; `suspend updatePosition(plantId: Long, mapX: Float, mapY: Float, updatedAt: Long)`; `suspend deleteById(plantId: Long)`; `suspend insertPhoto(photo: PlantPhotoEntity): Long`; `suspend clearPrimaryPhotos(plantId: Long)`; `suspend getPhotoById(photoId: Long): PlantPhotoEntity?`; `suspend deletePhotoById(photoId: Long)`
- `ShedItemDao`: `observeItems(category: ShedCategory? = null): Flow<List<ShedItemEntity>>`; `suspend getByStockStatuses(statuses: List<StockStatus> = listOf(IN_STOCK, LOW)): List<ShedItemEntity>`; `suspend getById(id: Long): ShedItemEntity?`; `suspend insert(item: ShedItemEntity): Long`; `suspend update(item: ShedItemEntity)`; `suspend updateStockStatus(id: Long, status: StockStatus, updatedAt: Long)`; `suspend deleteById(id: Long)`
- `CareTaskDao`: `observeSchedule(propertyId: Long? = null, includeTenant: Boolean = true, ownerHandledBy: HandledBy = OWNER, excludedStatus: PlantStatus = REMOVED): Flow<List<ScheduleTaskItem>>`; `suspend getDueOwnerTasks(dueBeforeEpochMillis: Long, ownerHandledBy: HandledBy = OWNER, excludedStatus: PlantStatus = REMOVED): List<ScheduleTaskItem>`; `suspend getById(taskId: Long): CareTaskEntity?`; `suspend insert(task: CareTaskEntity): Long`; `suspend insertAll(tasks: List<CareTaskEntity>): List<Long>`; `suspend update(task: CareTaskEntity)`; `suspend deleteById(taskId: Long)`
- `CareLogDao`: `observeForPlant(plantId: Long): Flow<List<CareLogEntity>>`; `suspend insert(log: CareLogEntity): Long`; `suspend deleteById(logId: Long)`

## `data/repository/`
- `PropertyRepository(propertyDao, gardenZoneDao, plantDao, imageStore)`
  - `observeProperties(): Flow<List<PropertyEntity>>`; `observeProperty(propertyId: Long): Flow<PropertyEntity?>`; `observeZones(propertyId: Long): Flow<List<GardenZoneEntity>>`
  - `suspend getProperty(propertyId: Long): PropertyEntity?`; `suspend getAllProperties(): List<PropertyEntity>`; `suspend deleteProperty(propertyId: Long)`; `suspend saveZone(zone: GardenZoneEntity): Long`
  - `suspend saveProperty(id: Long = 0, name: String, propertyType: PropertyType, climateZone: String, hemisphere: String, notes: String = "", tenantHandledTasks: Set<TaskType> = emptySet()): Long`
  - `suspend updateMaps(propertyId: Long, satelliteImagePath: String? = null, cartoonMapImagePath: String? = null, mapAspectRatio: Float? = null, clearCartoonMap: Boolean = false)`
- `PlantRepository(database, plantDao, careTaskDao, careLogDao, imageStore)`
  - `observePlantsForProperty(propertyId: Long, dueBeforeEpochMillis: Long): Flow<List<PlantWithDueCount>>`; `observePlantDetail(plantId: Long): Flow<PlantDetailRecord?>`
  - `suspend getPlant(plantId: Long): PlantEntity?`; `suspend getPlantDetail(plantId: Long): PlantDetailRecord?`; `suspend updatePlant(plant: PlantEntity)`; `suspend movePlant(plantId: Long, mapX: Float, mapY: Float)`; `suspend deletePlant(plantId: Long)`
  - `suspend savePlantWithInitialData(plant: PlantEntity, primaryPhotoPath: String? = null, initialTasks: List<CareTaskEntity> = emptyList()): Long`
  - `suspend addPlantPhoto(plantId: Long, filePath: String, isPrimary: Boolean = false, caption: String? = null, aiHealthNote: String? = null): Long`; `suspend deletePlantPhoto(photoId: Long)`
  - `suspend addCareLog(plantId: Long, logType: CareLogType, notes: String, shedItemUsedId: Long? = null, photoPath: String? = null, harvestYield: String? = null, taskId: Long? = null): Long`
- `ShedRepository(shedItemDao, imageStore)`
  - `observeItems(category: ShedCategory? = null): Flow<List<ShedItemEntity>>`; `suspend getAvailableItems(): List<ShedItemEntity>`; `suspend getItem(id: Long): ShedItemEntity?`
  - `suspend saveItem(item: ShedItemEntity): Long`; `suspend setStockStatus(id: Long, status: StockStatus)`; `suspend deleteItem(id: Long)`
- `ScheduleRepository(database, careTaskDao, careLogDao)`
  - `observeSchedule(propertyId: Long? = null, includeTenant: Boolean = true): Flow<List<ScheduleTaskItem>>`; `suspend getDueOwnerTasks(dueBeforeEpochMillis: Long): List<ScheduleTaskItem>`
  - `suspend saveTask(task: CareTaskEntity): Long`; `suspend deleteTask(taskId: Long)`
  - `suspend markTaskDone(taskId: Long, notes: String = "", shedItemUsedId: Long? = null, completionDate: LocalDate = LocalDate.now(), zoneId: ZoneId = ZoneId.systemDefault())`
  - `suspend snoozeTask(taskId: Long, days: Int, referenceDate: LocalDate = LocalDate.now(), zoneId: ZoneId = ZoneId.systemDefault())`

## `data/ai/AiConfig.kt`
- `object AiConfig`
  - `PLANT_EXPERT_MODEL = "gemini-4-neon"`, `QUICK_SCAN_MODEL = "gemini-4-hydrogen"`, `MAP_ARTIST_MODEL = "gemini-nano-banana-3"`
  - `MAX_PHOTO_DIMENSION_PX = 1024`, `PHOTO_JPEG_QUALITY = 85`, `MAX_MAP_DIMENSION_PX = 1536`
  - `DEFAULT_HEMISPHERE = "Southern Hemisphere"`, `DEFAULT_CLIMATE_ZONE = "Temperate Oceanic — Christchurch, NZ"`
  - `BUDGET_FIRST_SYSTEM_RULE: String`, `ai: FirebaseAI`
  - `friendlyAiErrorMessage(error: Throwable, fallback: String): String`

## `data/local/LocalImageStore.kt`
- `enum class ImageBucket(val folderName: String, val maxDimensionPx: Int) { MAPS, PLANTS, SHED }`
- `data class SavedImage(val absolutePath: String, val width: Int, val height: Int) { val aspectRatio: Float }`
- `class LocalImageStore(context: Context)`
  - `suspend saveFromUri(uri: Uri, bucket: ImageBucket, prefix: String = bucket.folderName, maxDimensionPx: Int = bucket.maxDimensionPx, jpegQuality: Int = AiConfig.PHOTO_JPEG_QUALITY): SavedImage`
  - `suspend saveBitmap(bitmap: Bitmap, bucket: ImageBucket, prefix: String = bucket.folderName, maxDimensionPx: Int = bucket.maxDimensionPx, jpegQuality: Int = AiConfig.PHOTO_JPEG_QUALITY): SavedImage`
  - `suspend loadBitmap(absolutePath: String, maxDimensionPx: Int = AiConfig.MAX_PHOTO_DIMENSION_PX): Bitmap?`
  - `deleteFile(absolutePath: String?): Boolean`; `deleteFiles(paths: Iterable<String?>)`; `deleteTempCameraFile(absolutePath: String?): Boolean`; `sweepStaleCameraCache(maxAgeMillis: Long = DEFAULT_TEMP_CAMERA_MAX_AGE_MS): Int` (`companion.CAMERA_CACHE_DIR = "camera"`)

## `domain/TaskScheduleCalculator.kt`
- `object TaskScheduleCalculator`: `MIN_INTERVAL_DAYS = 1`, `MAX_INTERVAL_DAYS = 365``
  - `startOfDayEpochMillis(date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): Long`
  - `endOfDayEpochMillis(date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): Long`
  - `toLocalDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate`
  - `computeInitialDueAt(recurrenceType: RecurrenceType, intervalDays: Int? = null, activeMonths: Collection<Int> = emptyList(), referenceDate: LocalDate = LocalDate.now(), dueImmediatelyForInterval: Boolean = false, zoneId: ZoneId = ZoneId.systemDefault()): Long`
  - `computeNextDueAfterCompletion(recurrenceType: RecurrenceType, intervalDays: Int? = null, activeMonths: Collection<Int> = emptyList(), completionDate: LocalDate = LocalDate.now(), zoneId: ZoneId = ZoneId.systemDefault()): Long?`
  - `nextSeasonalDate(fromDate: LocalDate, activeMonths: Collection<Int>, includeCurrentMonth: Boolean): LocalDate?`
  - `computeSnoozedDueAt(currentDueAt: Long, days: Int, referenceDate: LocalDate = LocalDate.now(), zoneId: ZoneId = ZoneId.systemDefault()): Long`
  - `formatRecurrenceSummary(recurrenceType: RecurrenceType, intervalDays: Int? = null, activeMonths: Collection<Int> = emptyList(), compact: Boolean = false): String`

## `ui/components/BotanicalComponents.kt`
- `@Composable fun JournalCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, accentColor: Color? = null, containerColor: Color = LocalBotanicalColors.current.paperCard, borderColor: Color = LocalBotanicalColors.current.inkBorder, cornerRadius: Dp = 20.dp, tonalElevation: Dp = 0.dp, shadowElevation: Dp = 1.dp, content: @Composable ColumnScope.() -> Unit)`
- `data class DockNavItem(val id: String, val label: String, val selectedIcon: ImageVector, val unselectedIcon: ImageVector)`
- `@Composable fun FloatingBottomDock(items: List<DockNavItem>, selectedIndex: Int, onSelectIndex: (Int) -> Unit, modifier: Modifier = Modifier)`
- `enum class BotanicalIllustration { TERRACOTTA_POT, GARDEN_TOOLS, BOTANICAL_SPRIG }`
- `@Composable fun BotanicalEmptyState(illustration: BotanicalIllustration, title: String, subtitle: String, modifier: Modifier = Modifier, primaryAction: (@Composable () -> Unit)? = null, secondaryAction: (@Composable () -> Unit)? = null)`

## `ui/components/PhotoCaptureLaunchers.kt`
- `class PhotoCaptureLaunchers`: `launchCamera()`, `launchGallery()`
- `@Composable fun rememberPhotoCaptureLaunchers(filePrefix: String, onImageSelected: (uri: Uri, tempCacheFilePath: String?) -> Unit): PhotoCaptureLaunchers` (manages `rememberSaveable` pending camera URI/path, `FileProvider` temp files under `LocalImageStore.CAMERA_CACHE_DIR`, and temp-file cleanup on cancel/failure)

## `domain/ScheduleOrganizer.kt`
- `enum class ScheduleBucket { OVERDUE, DUE_SOON, UPCOMING }`
- `data class GroupedSchedule(val overdue: List<ScheduleTaskItem>, val dueSoon: List<ScheduleTaskItem>, val upcoming: List<ScheduleTaskItem>) { val totalCount: Int; val isEmpty: Boolean }`
- `data class ReminderSummary(val totalCount: Int, val overdueCount: Int, val propertyLines: List<String>, val headline: String, val body: String)`
- `object ScheduleOrganizer`
  - `classifyBucket(nextDueAtEpochMillis: Long, referenceDate: LocalDate = LocalDate.now(), zoneId: ZoneId = ZoneId.systemDefault()): ScheduleBucket`
  - `groupTasks(items: List<ScheduleTaskItem>, referenceDate: LocalDate = LocalDate.now(), zoneId: ZoneId = ZoneId.systemDefault()): GroupedSchedule`
  - `buildReminderSummary(dueTasks: List<ScheduleTaskItem>, referenceDate: LocalDate = LocalDate.now(), zoneId: ZoneId = ZoneId.systemDefault()): ReminderSummary?`
  - `computeInitialDelayMillis(now: LocalDateTime, targetHour: Int, targetMinute: Int): Long`

## `data/local/ReminderPreferences.kt`
- `data class ReminderSettings(val enabled: Boolean = false, val hour: Int = 8, val minute: Int = 0) { fun formattedTime(): String }`
- `class ReminderPreferences(context: Context)`: `load(): ReminderSettings`; `save(settings: ReminderSettings)`

## `notifications/`
- `object NotificationHelper`: `CHANNEL_ID`, `NOTIFICATION_ID`, `ensureChannel(context: Context)`, `hasNotificationPermission(context: Context): Boolean`, `showSummaryNotification(context: Context, summary: ReminderSummary): Boolean`
- `class GardenReminderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker`: `companion.WORK_NAME`, `scheduleDaily(context: Context, hour: Int, minute: Int)`, `cancel(context: Context)`

## `ui/schedule/`
- `ScheduleViewModel(appContext, propertyRepository, plantRepository, shedRepository, scheduleRepository, reminderPreferences)` + `factory(appContainer: AppContainer)`
  - `PlantChoice`, `ScheduleUiState`, `uiState: StateFlow<ScheduleUiState>`
  - `selectProperty`, `setIncludeTenantTasks`, `markTaskDone`, `snoozeTask`, `deleteTask`, `createCustomTask`, `updateReminderSettings`, `openSettingsSheet`/`closeSettingsSheet`, `openAddTaskDialog`/`closeAddTaskDialog`, `clearSnackbar`
- `ScheduleScreen(appContainer: AppContainer)` / `ScheduleScreenContent(...)`
- `ReminderSettingsSheet(settings, onDismiss, onSave)` (handles `POST_NOTIFICATIONS` on API 33+)
- `AddTaskDialog(plants, shedItems, onDismiss, onCreate)`
