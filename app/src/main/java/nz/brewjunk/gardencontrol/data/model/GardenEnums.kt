package nz.brewjunk.gardencontrol.data.model

enum class PropertyType {
    HOME,
    RENTAL,
}

enum class PlantArchetype {
    FRUIT_TREE,
    BERRY_CANE,
    ROSE_FLOWER,
    CLIMBER,
    VEGGIE_HERB,
    SHRUB_BUSH,
    NATIVE_ORNAMENTAL,
    LAWN_BED,
}

enum class CanopySize {
    SMALL,
    MEDIUM,
    LARGE,
}

enum class PlantStatus {
    ACTIVE,
    DORMANT,
    REMOVED,
}

enum class ShedCategory {
    FERTILIZER,
    SPRAY_PEST,
    SOIL_MULCH,
    TOOL,
    OTHER,
}

enum class StockStatus {
    IN_STOCK,
    LOW,
    EMPTY,
}

enum class TaskType {
    FEED,
    PRUNE,
    WATER,
    SPRAY,
    MULCH,
    HARVEST,
    MOW,
    OTHER,
}

enum class HandledBy {
    OWNER,
    TENANT,
}

enum class RecurrenceType {
    INTERVAL_DAYS,
    SEASONAL_MONTHS,
    ONE_OFF,
}

enum class CareLogType {
    TASK_DONE,
    NOTE,
    HARVEST,
    HEALTH_CHECK,
}
