package nz.brewjunk.gardencontrol.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import nz.brewjunk.gardencontrol.data.local.GardenDatabase
import nz.brewjunk.gardencontrol.data.local.ReminderPreferences
import nz.brewjunk.gardencontrol.domain.ScheduleOrganizer
import nz.brewjunk.gardencontrol.domain.TaskScheduleCalculator
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class GardenReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = ReminderPreferences(applicationContext).load()
        if (!settings.enabled) return Result.success()

        val today = LocalDate.now()
        val endOfToday = TaskScheduleCalculator.endOfDayEpochMillis(today)
        val dueTasks = GardenDatabase.getInstance(applicationContext)
            .careTaskDao()
            .getDueOwnerTasks(dueBeforeEpochMillis = endOfToday)

        val summary = ScheduleOrganizer.buildReminderSummary(
            dueTasks = dueTasks,
            referenceDate = today,
        ) ?: return Result.success()

        NotificationHelper.showSummaryNotification(applicationContext, summary)
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "daily_garden_reminders"

        fun scheduleDaily(
            context: Context,
            hour: Int,
            minute: Int,
        ) {
            NotificationHelper.ensureChannel(context)
            val delayMillis = ScheduleOrganizer.computeInitialDelayMillis(
                now = LocalDateTime.now(),
                targetHour = hour,
                targetMinute = minute,
            )
            val request = PeriodicWorkRequestBuilder<GardenReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
