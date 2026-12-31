package nz.brewjunk.gardencontrol.domain

import nz.brewjunk.gardencontrol.data.local.ScheduleTaskItem
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class ScheduleBucket {
    OVERDUE,
    DUE_SOON,
    UPCOMING,
}

data class GroupedSchedule(
    val overdue: List<ScheduleTaskItem> = emptyList(),
    val dueSoon: List<ScheduleTaskItem> = emptyList(),
    val upcoming: List<ScheduleTaskItem> = emptyList(),
) {
    val totalCount: Int
        get() = overdue.size + dueSoon.size + upcoming.size

    val isEmpty: Boolean
        get() = totalCount == 0
}

data class ReminderSummary(
    val totalCount: Int,
    val overdueCount: Int,
    val propertyLines: List<String>,
    val headline: String,
    val body: String,
)

/**
 * Pure-Kotlin helpers for grouping care tasks on the timetable and building grouped daily
 * reminder summaries. Contains zero Android framework dependencies.
 */
object ScheduleOrganizer {

    const val DUE_SOON_DAYS: Long = 7L

    private val taskComparator = compareBy<ScheduleTaskItem>(
        { it.task.nextDueAt },
        { it.plantCommonName.lowercase() },
        { it.task.title.lowercase() },
    )

    fun classifyBucket(
        nextDueAtEpochMillis: Long,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ScheduleBucket {
        val dueDate = TaskScheduleCalculator.toLocalDate(nextDueAtEpochMillis, zoneId)
        val dueSoonCutoff = referenceDate.plusDays(DUE_SOON_DAYS)
        return when {
            dueDate.isBefore(referenceDate) -> ScheduleBucket.OVERDUE
            !dueDate.isAfter(dueSoonCutoff) -> ScheduleBucket.DUE_SOON
            else -> ScheduleBucket.UPCOMING
        }
    }

    fun groupTasks(
        items: List<ScheduleTaskItem>,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): GroupedSchedule {
        val overdue = mutableListOf<ScheduleTaskItem>()
        val dueSoon = mutableListOf<ScheduleTaskItem>()
        val upcoming = mutableListOf<ScheduleTaskItem>()

        items.forEach { item ->
            when (classifyBucket(item.task.nextDueAt, referenceDate, zoneId)) {
                ScheduleBucket.OVERDUE -> overdue += item
                ScheduleBucket.DUE_SOON -> dueSoon += item
                ScheduleBucket.UPCOMING -> upcoming += item
            }
        }

        return GroupedSchedule(
            overdue = overdue.sortedWith(taskComparator),
            dueSoon = dueSoon.sortedWith(taskComparator),
            upcoming = upcoming.sortedWith(taskComparator),
        )
    }

    fun buildReminderSummary(
        dueTasks: List<ScheduleTaskItem>,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ReminderSummary? {
        if (dueTasks.isEmpty()) return null

        val totalCount = dueTasks.size
        val overdueCount = dueTasks.count {
            TaskScheduleCalculator.toLocalDate(it.task.nextDueAt, zoneId).isBefore(referenceDate)
        }

        val byProperty = dueTasks
            .groupBy { it.propertyName.ifBlank { "Garden" } }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)

        val propertyLines = byProperty.map { (propertyName, tasks) ->
            val propOverdue = tasks.count {
                TaskScheduleCalculator.toLocalDate(it.task.nextDueAt, zoneId).isBefore(referenceDate)
            }
            val noun = if (tasks.size == 1) "task" else "tasks"
            if (propOverdue > 0) {
                "$propertyName: ${tasks.size} $noun ($propOverdue overdue)"
            } else {
                "$propertyName: ${tasks.size} $noun due today"
            }
        }

        val headline = if (totalCount == 1) {
            "1 garden job ready today"
        } else {
            "$totalCount garden jobs ready today"
        }

        val body = propertyLines.joinToString(separator = " • ")

        return ReminderSummary(
            totalCount = totalCount,
            overdueCount = overdueCount,
            propertyLines = propertyLines,
            headline = headline,
            body = body,
        )
    }

    fun computeInitialDelayMillis(
        now: LocalDateTime,
        targetHour: Int,
        targetMinute: Int,
    ): Long {
        val safeHour = targetHour.coerceIn(0, 23)
        val safeMinute = targetMinute.coerceIn(0, 59)
        var nextRun = now.toLocalDate().atTime(safeHour, safeMinute)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(0L)
    }
}
