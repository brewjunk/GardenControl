package nz.brewjunk.gardencontrol.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.PlantStatus
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus

data class PlantWithDueCount(
    @Embedded val plant: PlantEntity,
    val ownerDueTaskCount: Int,
    val primaryPhotoPath: String?,
)

data class PlantDetailRecord(
    @Embedded val plant: PlantEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "plantId",
    )
    val photos: List<PlantPhotoEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "plantId",
    )
    val tasks: List<CareTaskEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "plantId",
    )
    val logs: List<CareLogEntity>,
)

data class ScheduleTaskItem(
    @Embedded val task: CareTaskEntity,
    val plantCommonName: String,
    val plantNickname: String?,
    val propertyName: String,
    val recommendedShedItemName: String?,
)

@Dao
interface PropertyDao {
    @Query("SELECT * FROM properties ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<PropertyEntity>>

    @Query("SELECT * FROM properties WHERE id = :id")
    fun observeById(id: Long): Flow<PropertyEntity?>

    @Query("SELECT * FROM properties WHERE id = :id")
    suspend fun getById(id: Long): PropertyEntity?

    @Query("SELECT * FROM properties ORDER BY createdAt ASC")
    suspend fun getAll(): List<PropertyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(property: PropertyEntity): Long

    @Update
    suspend fun update(property: PropertyEntity)

    @Delete
    suspend fun delete(property: PropertyEntity)

    @Query("DELETE FROM properties WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface GardenZoneDao {
    @Query("SELECT * FROM garden_zones WHERE propertyId = :propertyId ORDER BY name ASC")
    fun observeByProperty(propertyId: Long): Flow<List<GardenZoneEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(zone: GardenZoneEntity): Long

    @Update
    suspend fun update(zone: GardenZoneEntity)

    @Delete
    suspend fun delete(zone: GardenZoneEntity)
}

@Dao
interface PlantDao {
    @Query(
        """
        SELECT p.*,
            (
                SELECT COUNT(*)
                FROM care_tasks t
                WHERE t.plantId = p.id
                  AND t.isEnabled = 1
                  AND t.handledBy = :ownerHandledBy
                  AND t.nextDueAt <= :dueBeforeEpochMillis
            ) AS ownerDueTaskCount,
            (
                SELECT ph.filePath
                FROM plant_photos ph
                WHERE ph.plantId = p.id
                ORDER BY ph.isPrimary DESC, ph.takenAt DESC
                LIMIT 1
            ) AS primaryPhotoPath
        FROM plants p
        WHERE p.propertyId = :propertyId
          AND p.status != :excludedStatus
        ORDER BY p.commonName ASC
        """,
    )
    fun observePlantsWithDueCounts(
        propertyId: Long,
        dueBeforeEpochMillis: Long,
        ownerHandledBy: HandledBy = HandledBy.OWNER,
        excludedStatus: PlantStatus = PlantStatus.REMOVED,
    ): Flow<List<PlantWithDueCount>>

    @Transaction
    @Query("SELECT * FROM plants WHERE id = :plantId")
    fun observePlantDetail(plantId: Long): Flow<PlantDetailRecord?>

    @Transaction
    @Query("SELECT * FROM plants WHERE id = :plantId")
    suspend fun getPlantDetail(plantId: Long): PlantDetailRecord?

    @Query("SELECT * FROM plants WHERE id = :plantId")
    suspend fun getById(plantId: Long): PlantEntity?

    @Query("SELECT filePath FROM plant_photos WHERE plantId = :plantId")
    suspend fun getPhotoPathsForPlant(plantId: Long): List<String>

    @Query("SELECT photoPath FROM care_logs WHERE plantId = :plantId AND photoPath IS NOT NULL")
    suspend fun getLogPhotoPathsForPlant(plantId: Long): List<String>

    @Query(
        """
        SELECT filePath FROM plant_photos
        WHERE plantId IN (SELECT id FROM plants WHERE propertyId = :propertyId)
        """,
    )
    suspend fun getPhotoPathsForProperty(propertyId: Long): List<String>

    @Query(
        """
        SELECT photoPath FROM care_logs
        WHERE photoPath IS NOT NULL
          AND plantId IN (SELECT id FROM plants WHERE propertyId = :propertyId)
        """,
    )
    suspend fun getLogPhotoPathsForProperty(propertyId: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plant: PlantEntity): Long

    @Update
    suspend fun update(plant: PlantEntity)

    @Query("UPDATE plants SET mapX = :mapX, mapY = :mapY, updatedAt = :updatedAt WHERE id = :plantId")
    suspend fun updatePosition(plantId: Long, mapX: Float, mapY: Float, updatedAt: Long)

    @Query("DELETE FROM plants WHERE id = :plantId")
    suspend fun deleteById(plantId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: PlantPhotoEntity): Long

    @Query("UPDATE plant_photos SET isPrimary = 0 WHERE plantId = :plantId")
    suspend fun clearPrimaryPhotos(plantId: Long)

    @Query("SELECT * FROM plant_photos WHERE id = :photoId")
    suspend fun getPhotoById(photoId: Long): PlantPhotoEntity?

    @Query("DELETE FROM plant_photos WHERE id = :photoId")
    suspend fun deletePhotoById(photoId: Long)
}

@Dao
interface ShedItemDao {
    @Query(
        """
        SELECT * FROM shed_items
        WHERE (:category IS NULL OR category = :category)
        ORDER BY
            CASE stockStatus
                WHEN 'IN_STOCK' THEN 0
                WHEN 'LOW' THEN 1
                ELSE 2
            END ASC,
            name ASC
        """,
    )
    fun observeItems(category: ShedCategory? = null): Flow<List<ShedItemEntity>>

    @Query("SELECT * FROM shed_items WHERE stockStatus IN (:statuses) ORDER BY name ASC")
    suspend fun getByStockStatuses(
        statuses: List<StockStatus> = listOf(StockStatus.IN_STOCK, StockStatus.LOW),
    ): List<ShedItemEntity>

    @Query("SELECT * FROM shed_items WHERE id = :id")
    suspend fun getById(id: Long): ShedItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ShedItemEntity): Long

    @Update
    suspend fun update(item: ShedItemEntity)

    @Query("UPDATE shed_items SET stockStatus = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStockStatus(id: Long, status: StockStatus, updatedAt: Long)

    @Query("DELETE FROM shed_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CareTaskDao {
    @Query(
        """
        SELECT t.*,
               p.commonName AS plantCommonName,
               p.nickname AS plantNickname,
               pr.name AS propertyName,
               s.name AS recommendedShedItemName
        FROM care_tasks t
        INNER JOIN plants p ON p.id = t.plantId
        INNER JOIN properties pr ON pr.id = t.propertyId
        LEFT JOIN shed_items s ON s.id = t.recommendedShedItemId
        WHERE t.isEnabled = 1
          AND p.status != :excludedStatus
          AND (:propertyId IS NULL OR t.propertyId = :propertyId)
          AND (:includeTenant = 1 OR t.handledBy = :ownerHandledBy)
        ORDER BY t.nextDueAt ASC
        """,
    )
    fun observeSchedule(
        propertyId: Long? = null,
        includeTenant: Boolean = true,
        ownerHandledBy: HandledBy = HandledBy.OWNER,
        excludedStatus: PlantStatus = PlantStatus.REMOVED,
    ): Flow<List<ScheduleTaskItem>>

    @Query(
        """
        SELECT t.*,
               p.commonName AS plantCommonName,
               p.nickname AS plantNickname,
               pr.name AS propertyName,
               s.name AS recommendedShedItemName
        FROM care_tasks t
        INNER JOIN plants p ON p.id = t.plantId
        INNER JOIN properties pr ON pr.id = t.propertyId
        LEFT JOIN shed_items s ON s.id = t.recommendedShedItemId
        WHERE t.isEnabled = 1
          AND p.status != :excludedStatus
          AND t.handledBy = :ownerHandledBy
          AND t.nextDueAt <= :dueBeforeEpochMillis
        ORDER BY t.propertyId ASC, t.nextDueAt ASC
        """,
    )
    suspend fun getDueOwnerTasks(
        dueBeforeEpochMillis: Long,
        ownerHandledBy: HandledBy = HandledBy.OWNER,
        excludedStatus: PlantStatus = PlantStatus.REMOVED,
    ): List<ScheduleTaskItem>

    @Query("SELECT * FROM care_tasks WHERE id = :taskId")
    suspend fun getById(taskId: Long): CareTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: CareTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<CareTaskEntity>): List<Long>

    @Update
    suspend fun update(task: CareTaskEntity)

    @Query("DELETE FROM care_tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: Long)
}

@Dao
interface CareLogDao {
    @Query("SELECT * FROM care_logs WHERE plantId = :plantId ORDER BY loggedAt DESC")
    fun observeForPlant(plantId: Long): Flow<List<CareLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: CareLogEntity): Long

    @Query("DELETE FROM care_logs WHERE id = :logId")
    suspend fun deleteById(logId: Long)
}
