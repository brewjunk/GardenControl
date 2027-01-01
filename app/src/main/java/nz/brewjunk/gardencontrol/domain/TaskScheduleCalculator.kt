package nz.brewjunk.gardencontrol.domain

import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Pure date calculator using calendar-day precision (start of day in [zoneId]) for deterministic
 * overdue/due-soon checks.
 */
object TaskScheduleCalculator {
  private const val DEFAULT_INTERVAL_DAYS = 14
  const val MIN_INTERVAL_DAYS = 1
  const val MAX_INTERVAL_DAYS = 365
  private val SHORT_MONTH_NAMES = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
  )

  fun seasonForMonth(hemisphere: String?, month: Int): String {
    val safeMonth = month.coerceIn(1, 12)
    val isNorthern = hemisphere?.contains("North", ignoreCase = true) == true
    return if (isNorthern) {
      when (safeMonth) {
        12, 1, 2 -> "Winter"
        3, 4, 5 -> "Spring"
        6, 7, 8 -> "Summer"
        else -> "Autumn"
      }
    } else {
      when (safeMonth) {
        12, 1, 2 -> "Summer"
        3, 4, 5 -> "Autumn"
        6, 7, 8 -> "Winter"
        else -> "Spring"
      }
    }
  }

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

  /** Returns `null` when the task should be disabled (`ONE_OFF` or no valid seasonal months). */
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

  /** Always picks the 1st when advancing to another month; keeps [fromDate] if current month is active. */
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
