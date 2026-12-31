package nz.brewjunk.gardencontrol.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import nz.brewjunk.gardencontrol.data.ai.AiConfig
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.CareLogType
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.data.model.PlantStatus
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import nz.brewjunk.gardencontrol.data.model.TaskType

@Entity(tableName = "properties")
data class PropertyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val propertyType: PropertyType = PropertyType.HOME,
    val climateZone: String = AiConfig.DEFAULT_CLIMATE_ZONE,
    val hemisphere: String = AiConfig.DEFAULT_HEMISPHERE,
    val notes: String = "",
    val tenantHandledTasksJson: String = "[]",
    val satelliteImagePath: String? = null,
    val cartoonMapImagePath: String? = null,
    val mapAspectRatio: Float = 1f,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val remoteId: String? = null,
)

@Entity(
    tableName = "garden_zones",
    foreignKeys = [
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("propertyId")],
)
data class GardenZoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val propertyId: Long,
    val name: String,
    val sunExposure: String = "",
    val soilType: String = "",
    val polygonJson: String? = null,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "plants",
    foreignKeys = [
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = GardenZoneEntity::class,
            parentColumns = ["id"],
            childColumns = ["zoneId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("propertyId"),
        Index("zoneId"),
        Index(value = ["propertyId", "status"]),
    ],
)
data class PlantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val propertyId: Long,
    val zoneId: Long? = null,
    val commonName: String,
    val scientificName: String = "",
    val nickname: String? = null,
    val archetype: PlantArchetype = PlantArchetype.SHRUB_BUSH,
    val primaryColorHex: String = "#4CAF50",
    val accentColorHex: String = "#81C784",
    val canopySize: CanopySize = CanopySize.MEDIUM,
    val mapX: Float,
    val mapY: Float,
    val sunNeeds: String = "",
    val waterNeeds: String = "",
    val soilNeeds: String = "",
    val pruningGuide: String = "",
    val feedingGuide: String = "",
    val healthStatus: String = "Healthy",
    val aiSummary: String = "",
    val plantedDate: Long? = null,
    val status: PlantStatus = PlantStatus.ACTIVE,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val remoteId: String? = null,
)

@Entity(
    tableName = "plant_photos",
    foreignKeys = [
        ForeignKey(
            entity = PlantEntity::class,
            parentColumns = ["id"],
            childColumns = ["plantId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("plantId")],
)
data class PlantPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plantId: Long,
    val filePath: String,
    val isPrimary: Boolean = false,
    val caption: String? = null,
    val aiHealthNote: String? = null,
    val takenAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "shed_items")
data class ShedItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val brand: String? = null,
    val category: ShedCategory = ShedCategory.OTHER,
    val activeIngredientsOrNpk: String? = null,
    val usageNotes: String = "",
    val stockStatus: StockStatus = StockStatus.IN_STOCK,
    val photoPath: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val remoteId: String? = null,
)

@Entity(
    tableName = "care_tasks",
    foreignKeys = [
        ForeignKey(
            entity = PlantEntity::class,
            parentColumns = ["id"],
            childColumns = ["plantId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ShedItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["recommendedShedItemId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("plantId"),
        Index("propertyId"),
        Index("recommendedShedItemId"),
        Index(value = ["isEnabled", "nextDueAt"]),
    ],
)
data class CareTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plantId: Long,
    val propertyId: Long,
    val title: String,
    val taskType: TaskType = TaskType.OTHER,
    val instructions: String = "",
    val recommendedShedItemId: Long? = null,
    val requiresPurchase: Boolean = false,
    val suggestedProductNote: String? = null,
    val handledBy: HandledBy = HandledBy.OWNER,
    val recurrenceType: RecurrenceType = RecurrenceType.ONE_OFF,
    val intervalDays: Int? = null,
    val activeMonthsJson: String? = null,
    val nextDueAt: Long,
    val lastCompletedAt: Long? = null,
    val isEnabled: Boolean = true,
)

@Entity(
    tableName = "care_logs",
    foreignKeys = [
        ForeignKey(
            entity = PlantEntity::class,
            parentColumns = ["id"],
            childColumns = ["plantId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CareTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = ShedItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["shedItemUsedId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("plantId"),
        Index("taskId"),
        Index("shedItemUsedId"),
        Index(value = ["plantId", "loggedAt"]),
    ],
)
data class CareLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plantId: Long,
    val taskId: Long? = null,
    val logType: CareLogType = CareLogType.NOTE,
    val notes: String = "",
    val shedItemUsedId: Long? = null,
    val photoPath: String? = null,
    val harvestYield: String? = null,
    val loggedAt: Long = System.currentTimeMillis(),
)
