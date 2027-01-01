package nz.brewjunk.gardencontrol.ui.map

import nz.brewjunk.gardencontrol.data.ai.AiConfig
import nz.brewjunk.gardencontrol.data.local.GardenJsonCodec
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.data.model.TaskType

val HemisphereOptions = listOf(
  "Southern Hemisphere",
  "Northern Hemisphere",
)

val TenantAssignableTasks = listOf(
  TaskType.MOW,
  TaskType.WATER,
  TaskType.PRUNE,
  TaskType.FEED,
  TaskType.SPRAY,
  TaskType.MULCH,
  TaskType.HARVEST,
  TaskType.OTHER,
)

fun PropertyType.displayLabel(): String = when (this) {
  PropertyType.HOME -> "Home"
  PropertyType.RENTAL -> "Rental"
}

fun TaskType.displayLabel(): String = when (this) {
  TaskType.FEED -> "Feeding"
  TaskType.PRUNE -> "Pruning"
  TaskType.WATER -> "Watering"
  TaskType.SPRAY -> "Spraying"
  TaskType.MULCH -> "Mulching"
  TaskType.HARVEST -> "Harvesting"
  TaskType.MOW -> "Lawn Mowing"
  TaskType.OTHER -> "Other"
}

data class PropertyFormState(
  val id: Long = 0L,
  val name: String = "",
  val propertyType: PropertyType = PropertyType.HOME,
  val climateZone: String = AiConfig.DEFAULT_CLIMATE_ZONE,
  val hemisphere: String = AiConfig.DEFAULT_HEMISPHERE,
  val notes: String = "",
  val tenantHandledTasks: Set<TaskType> = emptySet(),
  val nameError: String? = null,
  val isSaving: Boolean = false,
) {
  val isEditing: Boolean get() = id != 0L

  fun validateName(): String? =
    if (name.trim().isEmpty()) "Enter a property name." else null

  fun withPropertyType(type: PropertyType): PropertyFormState {
    val updatedTasks =
      if (type == PropertyType.RENTAL && tenantHandledTasks.isEmpty() && !isEditing) {
        setOf(TaskType.MOW, TaskType.WATER)
      } else {
        tenantHandledTasks
      }
    return copy(propertyType = type, tenantHandledTasks = updatedTasks)
  }

  fun toggleTenantTask(taskType: TaskType): PropertyFormState {
    val next = if (taskType in tenantHandledTasks) {
      tenantHandledTasks - taskType
    } else {
      tenantHandledTasks + taskType
    }
    return copy(tenantHandledTasks = next)
  }

  /** Tenant-handled tasks only apply to [PropertyType.RENTAL] properties. */
  fun effectiveTenantTasks(): Set<TaskType> =
    if (propertyType == PropertyType.RENTAL) tenantHandledTasks else emptySet()

  fun encodedTenantTasksJson(): String =
    GardenJsonCodec.encodeTaskTypes(effectiveTenantTasks())

  companion object {
    fun fromEntity(entity: PropertyEntity): PropertyFormState = PropertyFormState(
      id = entity.id,
      name = entity.name,
      propertyType = entity.propertyType,
      climateZone = entity.climateZone.ifBlank { AiConfig.DEFAULT_CLIMATE_ZONE },
      hemisphere = entity.hemisphere.ifBlank { AiConfig.DEFAULT_HEMISPHERE },
      notes = entity.notes,
      tenantHandledTasks = GardenJsonCodec.decodeTaskTypes(entity.tenantHandledTasksJson),
    )
  }
}
