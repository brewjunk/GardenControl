package nz.brewjunk.gardencontrol.data.local

import android.content.Context
import androidx.core.content.edit

data class ReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = ReminderPreferences.DEFAULT_HOUR,
    val minute: Int = ReminderPreferences.DEFAULT_MINUTE,
) {
    fun formattedTime(): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        return "%02d:%02d".format(safeHour, safeMinute)
    }
}

class ReminderPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ReminderSettings = ReminderSettings(
        enabled = prefs.getBoolean(KEY_ENABLED, false),
        hour = prefs.getInt(KEY_HOUR, DEFAULT_HOUR).coerceIn(0, 23),
        minute = prefs.getInt(KEY_MINUTE, DEFAULT_MINUTE).coerceIn(0, 59),
    )

    fun save(settings: ReminderSettings) {
        prefs.edit {
            putBoolean(KEY_ENABLED, settings.enabled)
                .putInt(KEY_HOUR, settings.hour.coerceIn(0, 23))
                .putInt(KEY_MINUTE, settings.minute.coerceIn(0, 59))
        }
    }

    companion object {
        private const val PREFS_NAME = "garden_control_reminders"
        private const val KEY_ENABLED = "reminders_enabled"
        private const val KEY_HOUR = "reminders_hour"
        private const val KEY_MINUTE = "reminders_minute"

        const val DEFAULT_HOUR = 8
        const val DEFAULT_MINUTE = 0
    }
}
