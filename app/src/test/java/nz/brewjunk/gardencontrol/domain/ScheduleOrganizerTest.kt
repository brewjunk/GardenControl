package nz.brewjunk.gardencontrol.domain

import nz.brewjunk.gardencontrol.data.local.CareTaskEntity
import nz.brewjunk.gardencontrol.data.local.ScheduleTaskItem
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ScheduleOrganizerTest {

    private val zone = ZoneId.of("Pacific/Auckland")
    private val today = LocalDate.of(2027, 1, 15)

    private fun taskItem(
        id: Long,
        title: String,
        plantName: String,
        propertyName: String,
        dueDate: LocalDate,
        handledBy: HandledBy = HandledBy.OWNER,
    ): ScheduleTaskItem = ScheduleTaskItem(
        task = CareTaskEntity(
            id = id,
            plantId = id,
            propertyId = 1L,
            title = title,
            taskType = TaskType.WATER,
            handledBy = handledBy,
            recurrenceType = RecurrenceType.INTERVAL_DAYS,
            intervalDays = 14,
            nextDueAt = TaskScheduleCalculator.startOfDayEpochMillis(dueDate, zone),
        ),
        plantCommonName = plantName,
        plantNickname = null,
        propertyName = propertyName,
        recommendedShedItemName = null,
    )

    @Test
    fun groupTasks_splitsOverdueDueSoonAndUpcomingAndSorts() {
        val items = listOf(
            taskItem(1, "Feed", "Camellia", "Home", today.plusDays(1)),
            taskItem(2, "Prune", "Rose", "Home", today.minusDays(3)),
            taskItem(3, "Mulch", "Lemon", "Home", today.plusDays(8)),
            taskItem(4, "Water", "Basil", "Home", today),
            taskItem(5, "Spray", "Apple", "Home", today.minusDays(1)),
            taskItem(6, "Trim", "Hedge", "Home", today.plusDays(7)),
        )

        val grouped = ScheduleOrganizer.groupTasks(items, referenceDate = today, zoneId = zone)

        assertEquals(listOf(2L, 5L), grouped.overdue.map { it.task.id })
        assertEquals(listOf(4L, 1L, 6L), grouped.dueSoon.map { it.task.id })
        assertEquals(listOf(3L), grouped.upcoming.map { it.task.id })
        assertEquals(6, grouped.totalCount)
    }

    @Test
    fun buildReminderSummary_returnsNullWhenNoTasks() {
        assertNull(ScheduleOrganizer.buildReminderSummary(emptyList(), today, zone))
    }

    @Test
    fun buildReminderSummary_groupsByPropertyAndCountsOverdue() {
        val items = listOf(
            taskItem(1, "Prune", "Rose", "Rental Cottage", today.minusDays(2)),
            taskItem(2, "Feed", "Lemon", "Home", today),
            taskItem(3, "Water", "Mint", "Home", today.minusDays(1)),
        )

        val summary = ScheduleOrganizer.buildReminderSummary(items, today, zone)

        assertNotNull(summary)
        summary!!
        assertEquals(3, summary.totalCount)
        assertEquals(2, summary.overdueCount)
        assertEquals("3 garden jobs ready today", summary.headline)
        assertEquals(
            listOf(
                "Home: 2 tasks (1 overdue)",
                "Rental Cottage: 1 task (1 overdue)",
            ),
            summary.propertyLines,
        )
        assertTrue(summary.body.contains("Home: 2 tasks (1 overdue)"))
        assertTrue(summary.body.contains("Rental Cottage: 1 task (1 overdue)"))
    }

    @Test
    fun computeInitialDelayMillis_schedulesSameDayWhenFutureAndNextDayWhenPassed() {
        val morning = LocalDateTime.of(2027, 1, 15, 7, 30)
        val sameDayDelay = ScheduleOrganizer.computeInitialDelayMillis(morning, targetHour = 8, targetMinute = 0)
        assertEquals(30L * 60L * 1000L, sameDayDelay)

        val exact = LocalDateTime.of(2027, 1, 15, 8, 0)
        val nextDayFromExact = ScheduleOrganizer.computeInitialDelayMillis(exact, targetHour = 8, targetMinute = 0)
        assertEquals(24L * 60L * 60L * 1000L, nextDayFromExact)

        val evening = LocalDateTime.of(2027, 1, 15, 20, 0)
        val nextDayDelay = ScheduleOrganizer.computeInitialDelayMillis(evening, targetHour = 8, targetMinute = 0)
        assertEquals(12L * 60L * 60L * 1000L, nextDayDelay)
    }
}
