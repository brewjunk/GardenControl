package nz.brewjunk.gardencontrol.domain

import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class TaskScheduleCalculatorTest {
  private val utc = ZoneOffset.UTC

  @Test
  fun intervalDays_afterCompletion_addsInterval() {
    val completionDate = LocalDate.of(2026, 12, 20)
    val nextDue = TaskScheduleCalculator.computeNextDueAfterCompletion(
      recurrenceType = RecurrenceType.INTERVAL_DAYS,
      intervalDays = 14,
      completionDate = completionDate,
      zoneId = utc,
    )

    assertEquals(
      LocalDate.of(2027, 1, 3),
      TaskScheduleCalculator.toLocalDate(nextDue!!, utc),
    )
  }

  @Test
  fun intervalDays_nonPositiveInterval_clampsToOneDay() {
    val completionDate = LocalDate.of(2026, 6, 10)
    val nextDue = TaskScheduleCalculator.computeNextDueAfterCompletion(
      recurrenceType = RecurrenceType.INTERVAL_DAYS,
      intervalDays = 0,
      completionDate = completionDate,
      zoneId = utc,
    )

    assertEquals(
      LocalDate.of(2026, 6, 11),
      TaskScheduleCalculator.toLocalDate(nextDue!!, utc),
    )
  }

  @Test
  fun intervalDays_initialDue_respectsImmediateFlag() {
    val ref = LocalDate.of(2026, 5, 1)
    val immediate = TaskScheduleCalculator.computeInitialDueAt(
      recurrenceType = RecurrenceType.INTERVAL_DAYS,
      intervalDays = 30,
      referenceDate = ref,
      dueImmediatelyForInterval = true,
      zoneId = utc,
    )
    val deferred = TaskScheduleCalculator.computeInitialDueAt(
      recurrenceType = RecurrenceType.INTERVAL_DAYS,
      intervalDays = 30,
      referenceDate = ref,
      dueImmediatelyForInterval = false,
      zoneId = utc,
    )

    assertEquals(LocalDate.of(2026, 5, 1), TaskScheduleCalculator.toLocalDate(immediate, utc))
    assertEquals(LocalDate.of(2026, 5, 31), TaskScheduleCalculator.toLocalDate(deferred, utc))
  }

  @Test
  fun seasonalMonths_initialDue_inActiveMonthReturnsReferenceDate() {
    val ref = LocalDate.of(2026, 6, 15)
    val due = TaskScheduleCalculator.computeInitialDueAt(
      recurrenceType = RecurrenceType.SEASONAL_MONTHS,
      activeMonths = listOf(7, 6),
      referenceDate = ref,
      zoneId = utc,
    )

    assertEquals(LocalDate.of(2026, 6, 15), TaskScheduleCalculator.toLocalDate(due, utc))
  }

  @Test
  fun seasonalMonths_afterCompletion_advancesToNextActiveMonthInSameYear() {
    val completionDate = LocalDate.of(2026, 6, 15)
    val nextDue = TaskScheduleCalculator.computeNextDueAfterCompletion(
      recurrenceType = RecurrenceType.SEASONAL_MONTHS,
      activeMonths = listOf(6, 7),
      completionDate = completionDate,
      zoneId = utc,
    )

    assertEquals(
      LocalDate.of(2026, 7, 1),
      TaskScheduleCalculator.toLocalDate(nextDue!!, utc),
    )
  }

  @Test
  fun seasonalMonths_afterCompletion_rollsOverToNextYear() {
    val completionDate = LocalDate.of(2026, 7, 20)
    val nextDue = TaskScheduleCalculator.computeNextDueAfterCompletion(
      recurrenceType = RecurrenceType.SEASONAL_MONTHS,
      activeMonths = listOf(7, 6, 15, 0),
      completionDate = completionDate,
      zoneId = utc,
    )

    assertEquals(
      LocalDate.of(2027, 6, 1),
      TaskScheduleCalculator.toLocalDate(nextDue!!, utc),
    )
  }

  @Test
  fun seasonalMonths_singleMonth_rollsOverOneYear() {
    val completionDate = LocalDate.of(2026, 8, 5)
    val nextDue = TaskScheduleCalculator.computeNextDueAfterCompletion(
      recurrenceType = RecurrenceType.SEASONAL_MONTHS,
      activeMonths = listOf(8),
      completionDate = completionDate,
      zoneId = utc,
    )

    assertEquals(
      LocalDate.of(2027, 8, 1),
      TaskScheduleCalculator.toLocalDate(nextDue!!, utc),
    )
  }

  @Test
  fun seasonalMonths_emptyOrInvalid_returnsNullOnCompletion() {
    val nextDue = TaskScheduleCalculator.computeNextDueAfterCompletion(
      recurrenceType = RecurrenceType.SEASONAL_MONTHS,
      activeMonths = listOf(0, 13),
      completionDate = LocalDate.of(2026, 3, 10),
      zoneId = utc,
    )

    assertNull(nextDue)
  }

  @Test
  fun oneOff_afterCompletion_returnsNull() {
    val nextDue = TaskScheduleCalculator.computeNextDueAfterCompletion(
      recurrenceType = RecurrenceType.ONE_OFF,
      completionDate = LocalDate.of(2026, 3, 10),
      zoneId = utc,
    )

    assertNull(nextDue)
  }

  @Test
  fun snooze_overdueTask_snoozesFromToday() {
    val overdue = TaskScheduleCalculator.startOfDayEpochMillis(LocalDate.of(2026, 12, 1), utc)
    val today = LocalDate.of(2026, 12, 31)
    val snoozed = TaskScheduleCalculator.computeSnoozedDueAt(
      currentDueAt = overdue,
      days = 3,
      referenceDate = today,
      zoneId = utc,
    )

    assertEquals(LocalDate.of(2027, 1, 3), TaskScheduleCalculator.toLocalDate(snoozed, utc))
  }

  @Test
  fun snooze_futureTask_snoozesFromExistingDueDate() {
    val futureDue = TaskScheduleCalculator.startOfDayEpochMillis(LocalDate.of(2027, 1, 5), utc)
    val today = LocalDate.of(2026, 12, 31)
    val snoozed = TaskScheduleCalculator.computeSnoozedDueAt(
      currentDueAt = futureDue,
      days = 7,
      referenceDate = today,
      zoneId = utc,
    )

    assertEquals(LocalDate.of(2027, 1, 12), TaskScheduleCalculator.toLocalDate(snoozed, utc))
  }

  @Test
  fun intervalDays_leapYearBoundary_advancesCorrectly() {
    val completionDate = LocalDate.of(2028, 2, 27)
    val nextDue = TaskScheduleCalculator.computeNextDueAfterCompletion(
      recurrenceType = RecurrenceType.INTERVAL_DAYS,
      intervalDays = 3,
      completionDate = completionDate,
      zoneId = utc,
    )

    assertEquals(
      LocalDate.of(2028, 3, 1),
      TaskScheduleCalculator.toLocalDate(nextDue!!, utc),
    )
  }

  @Test
  fun formatRecurrenceSummary_oneOff() {
    assertEquals(
      "One-off",
      TaskScheduleCalculator.formatRecurrenceSummary(RecurrenceType.ONE_OFF),
    )
    assertEquals(
      "One-off",
      TaskScheduleCalculator.formatRecurrenceSummary(RecurrenceType.ONE_OFF, compact = true),
    )
  }

  @Test
  fun formatRecurrenceSummary_intervalDays_standardAndCompact() {
    assertEquals(
      "Every 14 days",
      TaskScheduleCalculator.formatRecurrenceSummary(
        RecurrenceType.INTERVAL_DAYS,
        intervalDays = null
      ),
    )
    assertEquals(
      "Every 1 day",
      TaskScheduleCalculator.formatRecurrenceSummary(
        RecurrenceType.INTERVAL_DAYS,
        intervalDays = 1
      ),
    )
    assertEquals(
      "Every 1 day",
      TaskScheduleCalculator.formatRecurrenceSummary(
        RecurrenceType.INTERVAL_DAYS,
        intervalDays = 0
      ),
    )
    assertEquals(
      "Every 14d",
      TaskScheduleCalculator.formatRecurrenceSummary(
        recurrenceType = RecurrenceType.INTERVAL_DAYS,
        intervalDays = 14,
        compact = true,
      ),
    )
  }

  @Test
  fun formatRecurrenceSummary_seasonalMonths_sortsDedupesAndHandlesEmpty() {
    assertEquals(
      "Jan, Feb, Dec",
      TaskScheduleCalculator.formatRecurrenceSummary(
        recurrenceType = RecurrenceType.SEASONAL_MONTHS,
        activeMonths = listOf(12, 2, 1, 2, 0, 13),
      ),
    )
    assertEquals(
      "Seasonal",
      TaskScheduleCalculator.formatRecurrenceSummary(
        recurrenceType = RecurrenceType.SEASONAL_MONTHS,
        activeMonths = listOf(0, 13),
      ),
    )
    assertEquals(
      "Seasonal",
      TaskScheduleCalculator.formatRecurrenceSummary(RecurrenceType.SEASONAL_MONTHS),
    )
  }

  @Test
  fun seasonForMonth_southernAndNorthernHemispheres_andFallbacks() {
    assertEquals("Summer", TaskScheduleCalculator.seasonForMonth("Southern", 1))
    assertEquals("Autumn", TaskScheduleCalculator.seasonForMonth("Southern", 4))
    assertEquals("Winter", TaskScheduleCalculator.seasonForMonth("Southern", 7))
    assertEquals("Spring", TaskScheduleCalculator.seasonForMonth("Southern", 10))

    assertEquals("Winter", TaskScheduleCalculator.seasonForMonth("Northern", 1))
    assertEquals("Spring", TaskScheduleCalculator.seasonForMonth("Northern", 4))
    assertEquals("Summer", TaskScheduleCalculator.seasonForMonth("Northern", 7))
    assertEquals("Autumn", TaskScheduleCalculator.seasonForMonth("Northern", 10))

    // Month clamping (0 -> 1, 13 -> 12)
    assertEquals("Summer", TaskScheduleCalculator.seasonForMonth("Southern", 0))
    assertEquals("Summer", TaskScheduleCalculator.seasonForMonth("Southern", 13))
    assertEquals("Winter", TaskScheduleCalculator.seasonForMonth("Northern", 0))
    assertEquals("Winter", TaskScheduleCalculator.seasonForMonth("Northern", 13))

    // Blank or null hemisphere defaults to Southern
    assertEquals("Summer", TaskScheduleCalculator.seasonForMonth(null, 1))
    assertEquals("Winter", TaskScheduleCalculator.seasonForMonth("   ", 6))
    assertEquals("Spring", TaskScheduleCalculator.seasonForMonth("", 9))
  }
}
