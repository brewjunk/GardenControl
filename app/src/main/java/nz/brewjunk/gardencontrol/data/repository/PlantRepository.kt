package nz.brewjunk.gardencontrol.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import nz.brewjunk.gardencontrol.data.local.CareLogDao
import nz.brewjunk.gardencontrol.data.local.CareLogEntity
import nz.brewjunk.gardencontrol.data.local.CareTaskDao
import nz.brewjunk.gardencontrol.data.local.CareTaskEntity
import nz.brewjunk.gardencontrol.data.local.GardenDatabase
import nz.brewjunk.gardencontrol.data.local.LocalImageStore
import nz.brewjunk.gardencontrol.data.local.PlantDao
import nz.brewjunk.gardencontrol.data.local.PlantDetailRecord
import nz.brewjunk.gardencontrol.data.local.PlantEntity
import nz.brewjunk.gardencontrol.data.local.PlantPhotoEntity
import nz.brewjunk.gardencontrol.data.local.PlantWithDueCount
import nz.brewjunk.gardencontrol.data.model.CareLogType

class PlantRepository(
    private val database: GardenDatabase,
    private val plantDao: PlantDao,
    private val careTaskDao: CareTaskDao,
    private val careLogDao: CareLogDao,
    private val imageStore: LocalImageStore,
) {
    fun observePlantsForProperty(
        propertyId: Long,
        dueBeforeEpochMillis: Long,
    ): Flow<List<PlantWithDueCount>> =
        plantDao.observePlantsWithDueCounts(
            propertyId = propertyId,
            dueBeforeEpochMillis = dueBeforeEpochMillis,
        )

    fun observePlantDetail(plantId: Long): Flow<PlantDetailRecord?> =
        plantDao.observePlantDetail(plantId)

    suspend fun getPlant(plantId: Long): PlantEntity? = plantDao.getById(plantId)

    suspend fun getPlantDetail(plantId: Long): PlantDetailRecord? = plantDao.getPlantDetail(plantId)

    suspend fun savePlantWithInitialData(
        plant: PlantEntity,
        primaryPhotoPath: String? = null,
        initialTasks: List<CareTaskEntity> = emptyList(),
    ): Long = database.withTransaction {
        val now = System.currentTimeMillis()
        val plantId = plantDao.insert(plant.copy(createdAt = now, updatedAt = now))
        if (!primaryPhotoPath.isNullOrBlank()) {
            plantDao.insertPhoto(
                PlantPhotoEntity(
                    plantId = plantId,
                    filePath = primaryPhotoPath,
                    isPrimary = true,
                    takenAt = now,
                ),
            )
        }
        if (initialTasks.isNotEmpty()) {
            careTaskDao.insertAll(
                initialTasks.map { task ->
                    task.copy(plantId = plantId, propertyId = plant.propertyId)
                },
            )
        }
        plantId
    }

    suspend fun updatePlant(plant: PlantEntity) {
        plantDao.update(plant.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun movePlant(plantId: Long, mapX: Float, mapY: Float) {
        plantDao.updatePosition(
            plantId = plantId,
            mapX = mapX.coerceIn(0f, 1f),
            mapY = mapY.coerceIn(0f, 1f),
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun addPlantPhoto(
        plantId: Long,
        filePath: String,
        isPrimary: Boolean = false,
        caption: String? = null,
        aiHealthNote: String? = null,
    ): Long = database.withTransaction {
        if (isPrimary) {
            plantDao.clearPrimaryPhotos(plantId)
        }
        plantDao.insertPhoto(
            PlantPhotoEntity(
                plantId = plantId,
                filePath = filePath,
                isPrimary = isPrimary,
                caption = caption,
                aiHealthNote = aiHealthNote,
                takenAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deletePlantPhoto(photoId: Long) {
        val photo = plantDao.getPhotoById(photoId) ?: return
        plantDao.deletePhotoById(photoId)
        imageStore.deleteFile(photo.filePath)
    }

    suspend fun addCareLog(
        plantId: Long,
        logType: CareLogType,
        notes: String,
        shedItemUsedId: Long? = null,
        photoPath: String? = null,
        harvestYield: String? = null,
        taskId: Long? = null,
    ): Long = careLogDao.insert(
        CareLogEntity(
            plantId = plantId,
            taskId = taskId,
            logType = logType,
            notes = notes.trim(),
            shedItemUsedId = shedItemUsedId,
            photoPath = photoPath,
            harvestYield = harvestYield?.trim()?.takeIf { it.isNotEmpty() },
            loggedAt = System.currentTimeMillis(),
        ),
    )

    suspend fun deletePlant(plantId: Long) {
        val photoPaths = plantDao.getPhotoPathsForPlant(plantId)
        val logPhotoPaths = plantDao.getLogPhotoPathsForPlant(plantId)
        plantDao.deleteById(plantId)
        imageStore.deleteFiles(photoPaths)
        imageStore.deleteFiles(logPhotoPaths)
    }
}
