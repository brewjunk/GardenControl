package nz.brewjunk.gardencontrol.data.repository

import kotlinx.coroutines.flow.Flow
import nz.brewjunk.gardencontrol.data.local.GardenJsonCodec
import nz.brewjunk.gardencontrol.data.local.GardenZoneDao
import nz.brewjunk.gardencontrol.data.local.GardenZoneEntity
import nz.brewjunk.gardencontrol.data.local.LocalImageStore
import nz.brewjunk.gardencontrol.data.local.PlantDao
import nz.brewjunk.gardencontrol.data.local.PropertyDao
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.data.model.TaskType

class PropertyRepository(
    private val propertyDao: PropertyDao,
    private val gardenZoneDao: GardenZoneDao,
    private val plantDao: PlantDao,
    private val imageStore: LocalImageStore,
) {
    fun observeProperties(): Flow<List<PropertyEntity>> = propertyDao.observeAll()

    fun observeProperty(propertyId: Long): Flow<PropertyEntity?> = propertyDao.observeById(propertyId)

    fun observeZones(propertyId: Long): Flow<List<GardenZoneEntity>> =
        gardenZoneDao.observeByProperty(propertyId)

    suspend fun getProperty(propertyId: Long): PropertyEntity? = propertyDao.getById(propertyId)

    suspend fun getAllProperties(): List<PropertyEntity> = propertyDao.getAll()

    suspend fun saveProperty(
        id: Long = 0,
        name: String,
        propertyType: PropertyType,
        climateZone: String,
        hemisphere: String,
        notes: String = "",
        tenantHandledTasks: Set<TaskType> = emptySet(),
    ): Long {
        val now = System.currentTimeMillis()
        val tenantJson = GardenJsonCodec.encodeTaskTypes(tenantHandledTasks)
        return if (id == 0L) {
            propertyDao.insert(
                PropertyEntity(
                    name = name.trim(),
                    propertyType = propertyType,
                    climateZone = climateZone.trim(),
                    hemisphere = hemisphere.trim(),
                    notes = notes.trim(),
                    tenantHandledTasksJson = tenantJson,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        } else {
            val existing = propertyDao.getById(id)
                ?: error("Property $id not found")
            propertyDao.update(
                existing.copy(
                    name = name.trim(),
                    propertyType = propertyType,
                    climateZone = climateZone.trim(),
                    hemisphere = hemisphere.trim(),
                    notes = notes.trim(),
                    tenantHandledTasksJson = tenantJson,
                    updatedAt = now,
                ),
            )
            id
        }
    }

    suspend fun updateMaps(
        propertyId: Long,
        satelliteImagePath: String? = null,
        cartoonMapImagePath: String? = null,
        mapAspectRatio: Float? = null,
        clearCartoonMap: Boolean = false,
    ) {
        val existing = propertyDao.getById(propertyId) ?: return
        val oldSatellite = existing.satelliteImagePath
        val oldCartoon = existing.cartoonMapImagePath

        val updatedSatellite = satelliteImagePath ?: oldSatellite
        val updatedCartoon = if (clearCartoonMap) null else (cartoonMapImagePath ?: oldCartoon)
        propertyDao.update(
            existing.copy(
                satelliteImagePath = updatedSatellite,
                cartoonMapImagePath = updatedCartoon,
                mapAspectRatio = mapAspectRatio ?: existing.mapAspectRatio,
                updatedAt = System.currentTimeMillis(),
            ),
        )

        if (satelliteImagePath != null && oldSatellite != satelliteImagePath) {
            imageStore.deleteFile(oldSatellite)
        }
        if ((clearCartoonMap || cartoonMapImagePath != null) && oldCartoon != updatedCartoon) {
            imageStore.deleteFile(oldCartoon)
        }
    }

    suspend fun deleteProperty(propertyId: Long) {
        val property = propertyDao.getById(propertyId) ?: return
        val plantPhotoPaths = plantDao.getPhotoPathsForProperty(propertyId)
        val logPhotoPaths = plantDao.getLogPhotoPathsForProperty(propertyId)
        propertyDao.deleteById(propertyId)
        imageStore.deleteFile(property.satelliteImagePath)
        imageStore.deleteFile(property.cartoonMapImagePath)
        imageStore.deleteFiles(plantPhotoPaths)
        imageStore.deleteFiles(logPhotoPaths)
    }

    suspend fun saveZone(zone: GardenZoneEntity): Long = gardenZoneDao.insert(zone)
}
