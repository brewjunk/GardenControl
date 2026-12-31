package nz.brewjunk.gardencontrol.data.local

import androidx.room.TypeConverter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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

class GardenTypeConverters {
    @TypeConverter
    fun fromPropertyType(value: PropertyType): String = value.name

    @TypeConverter
    fun toPropertyType(value: String): PropertyType = enumOrDefault(value, PropertyType.HOME)

    @TypeConverter
    fun fromPlantArchetype(value: PlantArchetype): String = value.name

    @TypeConverter
    fun toPlantArchetype(value: String): PlantArchetype = enumOrDefault(value, PlantArchetype.SHRUB_BUSH)

    @TypeConverter
    fun fromCanopySize(value: CanopySize): String = value.name

    @TypeConverter
    fun toCanopySize(value: String): CanopySize = enumOrDefault(value, CanopySize.MEDIUM)

    @TypeConverter
    fun fromPlantStatus(value: PlantStatus): String = value.name

    @TypeConverter
    fun toPlantStatus(value: String): PlantStatus = enumOrDefault(value, PlantStatus.ACTIVE)

    @TypeConverter
    fun fromShedCategory(value: ShedCategory): String = value.name

    @TypeConverter
    fun toShedCategory(value: String): ShedCategory = enumOrDefault(value, ShedCategory.OTHER)

    @TypeConverter
    fun fromStockStatus(value: StockStatus): String = value.name

    @TypeConverter
    fun toStockStatus(value: String): StockStatus = enumOrDefault(value, StockStatus.IN_STOCK)

    @TypeConverter
    fun fromTaskType(value: TaskType): String = value.name

    @TypeConverter
    fun toTaskType(value: String): TaskType = enumOrDefault(value, TaskType.OTHER)

    @TypeConverter
    fun fromHandledBy(value: HandledBy): String = value.name

    @TypeConverter
    fun toHandledBy(value: String): HandledBy = enumOrDefault(value, HandledBy.OWNER)

    @TypeConverter
    fun fromRecurrenceType(value: RecurrenceType): String = value.name

    @TypeConverter
    fun toRecurrenceType(value: String): RecurrenceType = enumOrDefault(value, RecurrenceType.ONE_OFF)

    @TypeConverter
    fun fromCareLogType(value: CareLogType): String = value.name

    @TypeConverter
    fun toCareLogType(value: String): CareLogType = enumOrDefault(value, CareLogType.NOTE)

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String, default: T): T =
        runCatching { enumValueOf<T>(value) }.getOrDefault(default)
}

object GardenJsonCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encodeTaskTypes(tasks: Collection<TaskType>): String =
        json.encodeToString(tasks.map { it.name }.distinct().sorted())

    fun decodeTaskTypes(raw: String?): Set<TaskType> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            json.decodeFromString<List<String>>(raw)
                .mapNotNull { name -> runCatching { TaskType.valueOf(name) }.getOrNull() }
                .toSet()
        }.getOrDefault(emptySet())
    }

    fun encodeMonths(months: Collection<Int>): String =
        json.encodeToString(months.filter { it in 1..12 }.distinct().sorted())

    fun decodeMonths(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<Int>>(raw)
                .filter { it in 1..12 }
                .distinct()
                .sorted()
        }.getOrDefault(emptyList())
    }
}
