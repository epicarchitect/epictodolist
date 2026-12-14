package kolmachikhin.alexander.epictodolist.logic.restarting

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import kolmachikhin.alexander.epictodolist.App
import kolmachikhin.alexander.epictodolist.database.AppDatabase
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import kolmachikhin.alexander.epictodolist.logic.notifications.NotificationSender

class RestartLogic(core: Core) : Logic(core) {

    init {
        ready()
    }

    override fun postInit() {}

    override fun attachRef() {}

    fun checkAll(callback: () -> Unit = {}) {
        App.runOnBackgroundThread {
            try {
                restoreNotificationsAndCancelLegacy()
                val result = core.currentTasksLogic.reconcileData()
                App.runOnMainThread {
                    core.currentTasksLogic.applyReconcileResult(result)
                    callback()
                }
            } catch (expected: Throwable) {
                App.runOnMainThread { throw IllegalStateException("Restart reconcile failed", expected) }
            }
        }
    }

    private fun restoreNotificationsAndCancelLegacy() {
        checkNotifications()
        cancelLegacyAlarms()
    }

    private fun checkNotifications() {
        for (notification in core.notificationsLogic.getNotifications()) {
            if (!isAlarmExists(notification.id, NotificationSender::class.java)) {
                core.notificationsLogic.installNotification(notification)
            }
        }
    }

    private fun cancelLegacyAlarms() {
        val database = AppDatabase.getInstance(context)
        for (task in database.repeatableTasksDao().getList()) {
            cancelLegacyAlarm(task.id, LEGACY_REPEATABLE_RECEIVER)
        }
        for (challenge in database.challengesDao().getList()) {
            cancelLegacyAlarm(challenge.id, LEGACY_CHALLENGE_RECEIVER)
        }
    }

    private fun cancelLegacyAlarm(
        requestCode: Int,
        receiverName: String,
    ) {
        val intent = Intent().setComponent(ComponentName(context, receiverName))
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun isAlarmExists(
        id: Int,
        cls: Class<*>?,
    ) = PendingIntent.getBroadcast(
        context,
        id,
        Intent(context, cls),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    ) != null

    companion object {
        private const val LEGACY_REPEATABLE_RECEIVER =
            "kolmachikhin.alexander.epictodolist.logic.tasks.repeatable.RepeatableTasksScheduler"
        private const val LEGACY_CHALLENGE_RECEIVER =
            "kolmachikhin.alexander.epictodolist.logic.challenges.ChallengeChecker"
    }
}
