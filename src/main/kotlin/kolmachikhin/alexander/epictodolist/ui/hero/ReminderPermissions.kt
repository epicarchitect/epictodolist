package kolmachikhin.alexander.epictodolist.ui.hero

import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.edit
import androidx.core.net.toUri
import kolmachikhin.alexander.epictodolist.logic.Core

object ReminderPermissions {

    private const val PREFS_NAME = "reminder_permissions"
    private const val KEY_BANNER_DISMISSED = "banner_dismissed"

    fun shouldShowBanner(
        context: Context,
        core: Core,
    ): Boolean {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (preferences.getBoolean(KEY_BANNER_DISMISSED, false)) return false
        val hasNotifications = core.notificationsLogic.getNotifications().isNotEmpty()
        val hasRepeatables = core.repeatableTasksLogic.repeatableTasks.isNotEmpty()
        val needsExactAlarms = hasNotifications && !isExactAlarmEnabled(context)
        val needsBackground =
            (hasNotifications || hasRepeatables) && !isBackgroundActivityEnabled(context)
        return needsExactAlarms || needsBackground
    }

    fun dismissBanner(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_BANNER_DISMISSED, true)
        }
    }

    fun isExactAlarmEnabled(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    fun isBackgroundActivityEnabled(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openExactAlarmSettings(activity: Activity) {
        activity.startActivity(
            Intent()
                .setAction(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                .setData("package:${activity.packageName}".toUri()),
        )
    }

    fun openBackgroundSettings(activity: Activity) {
        activity.startActivity(
            Intent()
                .setAction(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY),
        )
    }
}
