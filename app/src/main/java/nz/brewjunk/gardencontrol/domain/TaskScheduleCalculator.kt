package nz.brewjunk.gardencontrol.domain

import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Pure date calculator for task recurrence (`INTERVAL_DAYS`, `SEASONAL_MONTHS`, `ONE_OFF`).
 * Uses calendar-day precision (start of day in [zoneId]) so overdue/due-soon checks are deterministic.
 */
object TaskScheduleCalculator {
    private const val DEFAULT_INTERVAL_DAYS = 14
    const val MIN_INTERVAL_DAYS = 1
    const val MAX_INTERVAL_DAYS = 365
    private val SHORT_MONTH_NAMES = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    /**
     * Formats a care task recurrence rule into a human-readable summary label.
     * When [compact] is true, interval tasks render as e.g. `"Every 14d"`.
     */
    fun formatRecurrenceSummary(
        recurrenceType: RecurrenceType,
        intervalDays: Int? = null,
        activeMonths: Collection<Int> = emptyList(),
        compact: Boolean = false,
    ): String = when (recurrenceType) {
        RecurrenceType.ONE_OFF -> "One-off"
        RecurrenceType.INTERVAL_DAYS -> {
            val safeDays = (intervalDays ?: DEFAULT_INTERVAL_DAYS)
                .coerceIn(MIN_INTERVAL_DAYS, MAX_INTERVAL_DAYS)
            if (compact) {
                "Every ${safeDays}d"
            } else {
                "Every $safeDays ${if (safeDays == 1) "day" else "days"}"
            }
        }
        RecurrenceType.SEASONAL_MONTHS -> {
            val months = activeMonths
                .filter { it in 1..12 }
                .distinct()
                .sorted()
            if (months.isEmpty()) {
                "Seasonal"
            } else {
                months.joinToString(", ") { SHORT_MONTH_NAMES[it - 1] }
            }
        }
    }

    fun startOfDayEpochMillis(date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        date.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun endOfDayEpochMillis(date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L

    fun toLocalDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()

    /**
     * Computes the initial due date epoch millis for a newly created task.
     */
    fun computeInitialDueAt(
        recurrenceType: RecurrenceType,
        intervalDays: Int? = null,
        activeMonths: Collection<Int> = emptyList(),
        referenceDate: LocalDate = LocalDate.now(),
        dueImmediatelyForInterval: Boolean = false,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val targetDate = when (recurrenceType) {
            RecurrenceType.ONE_OFF -> referenceDate
            RecurrenceType.INTERVAL_DAYS -> {
                if (dueImmediatelyForInterval) {
                    referenceDate
                } else {
                    val safeDays = (intervalDays ?: DEFAULT_INTERVAL_DAYS)
                        .coerceIn(MIN_INTERVAL_DAYS, MAX_INTERVAL_DAYS)
                    referenceDate.plusDays(safeDays.toLong())
                }
            }
            RecurrenceType.SEASONAL_MONTHS -> {
                nextSeasonalDate(
                    fromDate = referenceDate,
                    activeMonths = activeMonths,
                    includeCurrentMonth = true,
                ) ?: referenceDate
            }
        }
        return startOfDayEpochMillis(targetDate, zoneId)
    }

    /**
     * Computes the next due date epoch millis after a task is completed on [completionDate].
     * Returns `null` when the task should be disabled (`ONE_OFF` or seasonal task with no valid months).
     */
    fun computeNextDueAfterCompletion(
        recurrenceType: RecurrenceType,
        intervalDays: Int? = null,
        activeMonths: Collection<Int> = emptyList(),
        completionDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val nextDate = when (recurrenceType) {
            RecurrenceType.ONE_OFF -> null
            RecurrenceType.INTERVAL_DAYS -> {
                val safeDays = (intervalDays ?: DEFAULT_INTERVAL_DAYS)
                    .coerceIn(MIN_INTERVAL_DAYS, MAX_INTERVAL_DAYS)
                completionDate.plusDays(safeDays.toLong())
            }
            RecurrenceType.SEASONAL_MONTHS -> nextSeasonalDate(
                fromDate = completionDate,
                activeMonths = activeMonths,
                includeCurrentMonth = false,
            )
        }
        return nextDate?.let { startOfDayEpochMillis(it, zoneId) }
    }

    /**
     * Finds the next seasonal occurrence (always on the 1st when advancing to another month).
     * When [includeCurrentMonth] is true and [fromDate]'s month is active, returns [fromDate].
     */
    fun nextSeasonalDate(
        fromDate: LocalDate,
        activeMonths: Collection<Int>,
        includeCurrentMonth: Boolean,
    ): LocalDate? {
        val validMonths = activeMonths
            .filter { it in 1..12 }
            .distinct()
            .sorted()
        if (validMonths.isEmpty()) return null

        val currentMonth = fromDate.monthValue
        if (includeCurrentMonth && currentMonth in validMonths) {
            return fromDate
        }

        val laterThisYear = validMonths.firstOrNull { it > currentMonth }
        return if (laterThisYear != null) {
            LocalDate.of(fromDate.year, laterThisYear, 1)
        } else {
            LocalDate.of(fromDate.year + 1, validMonths.first(), 1)
        }
    }

    /**
     * Snoozes a task forward by [days] from whichever is later: the existing due date or [referenceDate].
     */
    fun computeSnoozedDueAt(
        currentDueAt: Long,
        days: Int,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val safeDays = days.coerceIn(MIN_INTERVAL_DAYS, MAX_INTERVAL_DAYS)
        val currentDueDate = toLocalDate(currentDueAt, zoneId)
        val baseDate = if (currentDueDate.isAfter(referenceDate)) currentDueDate else referenceDate
        return startOfDayEpochMillis(baseDate.plusDays(safeDays.toLong()), zoneId)
    }
}
