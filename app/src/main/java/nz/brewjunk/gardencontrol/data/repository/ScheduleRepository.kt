package nz.brewjunk.gardencontrol.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import nz.brewjunk.gardencontrol.data.local.CareLogDao
import nz.brewjunk.gardencontrol.data.local.CareLogEntity
import nz.brewjunk.gardencontrol.data.local.CareTaskDao
import nz.brewjunk.gardencontrol.data.local.CareTaskEntity
import nz.brewjunk.gardencontrol.data.local.GardenDatabase
import nz.brewjunk.gardencontrol.data.local.GardenJsonCodec
import nz.brewjunk.gardencontrol.data.local.ScheduleTaskItem
import nz.brewjunk.gardencontrol.data.model.CareLogType
import nz.brewjunk.gardencontrol.domain.TaskScheduleCalculator
import java.time.LocalDate
import java.time.ZoneId

class ScheduleRepository(
    private val database: GardenDatabase,
    private val careTaskDao: CareTaskDao,
    private val careLogDao: CareLogDao,
) {
    fun observeSchedule(
        propertyId: Long? = null,
        includeTenant: Boolean = true,
    ): Flow<List<ScheduleTaskItem>> =
        careTaskDao.observeSchedule(
            propertyId = propertyId,
            includeTenant = includeTenant,
        )

    suspend fun getDueOwnerTasks(
        dueBeforeEpochMillis: Long,
    ): List<ScheduleTaskItem> =
        careTaskDao.getDueOwnerTasks(dueBeforeEpochMillis = dueBeforeEpochMillis)

    suspend fun saveTask(task: CareTaskEntity): Long = careTaskDao.insert(task)

    suspend fun deleteTask(taskId: Long) = careTaskDao.deleteById(taskId)

    /**
     * Marks a task done inside a single DB transaction: inserts a `TASK_DONE` care log and
     * advances `nextDueAt` (or disables the task for `ONE_OFF` / empty seasonal schedules).
     */
    suspend fun markTaskDone(
        taskId: Long,
        notes: String = "",
        shedItemUsedId: Long? = null,
        completionDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ) {
        database.withTransaction {
            val task = careTaskDao.getById(taskId) ?: return@withTransaction
            val completedAt = System.currentTimeMillis()
            val activeMonths = GardenJsonCodec.decodeMonths(task.activeMonthsJson)
            val nextDueAt = TaskScheduleCalculator.computeNextDueAfterCompletion(
                recurrenceType = task.recurrenceType,
                intervalDays = task.intervalDays,
                activeMonths = activeMonths,
                completionDate = completionDate,
                zoneId = zoneId,
            )

            careLogDao.insert(
                CareLogEntity(
                    plantId = task.plantId,
                    taskId = task.id,
                    logType = CareLogType.TASK_DONE,
                    notes = notes.trim().ifEmpty { task.title },
                    shedItemUsedId = shedItemUsedId ?: task.recommendedShedItemId,
                    loggedAt = completedAt,
                ),
            )

            careTaskDao.update(
                if (nextDueAt != null) {
                    task.copy(
                        lastCompletedAt = completedAt,
                        nextDueAt = nextDueAt,
                    )
                } else {
                    task.copy(
                        lastCompletedAt = completedAt,
                        isEnabled = false,
                    )
                },
            )
        }
    }

    suspend fun snoozeTask(
        taskId: Long,
        days: Int,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ) {
        val task = careTaskDao.getById(taskId) ?: return
        val newDueAt = TaskScheduleCalculator.computeSnoozedDueAt(
            currentDueAt = task.nextDueAt,
            days = days,
            referenceDate = referenceDate,
            zoneId = zoneId,
        )
        careTaskDao.update(task.copy(nextDueAt = newDueAt))
    }
}
