package com.urifridland.crossfitter

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.urifridland.crossfitter.core.TestPrompt
import java.time.Instant

/** One alarm for the next test without a result; when it fires, the model posts what is due and sets the following one. */
class Reminders(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    fun schedule(next: Instant?) {
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (next == null) alarms.cancel(intent) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), intent)
    }

    fun post(prompt: TestPrompt) {
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, prompt.id.hashCode(), Intent(context, MainActivity::class.java).putExtra(MainActivity.PROMPT, prompt.id), PendingIntent.FLAG_IMMUTABLE)
        val notification = android.app.Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_dumbbell)
            .setContentTitle("Log your ${prompt.title}")
            .setContentText("Today's workout was a test. How did it go?")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        Log.i("Reminders", "Posting reminder ${prompt.id}, notifications enabled=${notifications.areNotificationsEnabled()}")
        notifications.notify(prompt.id, 0, notification)
    }

    /** Takes away reminders for results that were logged or skipped meanwhile. */
    fun keepOnly(ids: Set<String>) {
        notifications.activeNotifications.filter { it.tag != null && it.tag !in ids }.forEach { notifications.cancel(it.tag, it.id) }
    }

    private companion object {
        const val CHANNEL = "tests"
    }
}

/** Runs at the alarm, and after anything that clears alarms or moves the clock. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i("Reminders", "Checking reminders because of ${intent.action ?: "the alarm"}")
        context.appModel.checkReminders()
    }
}
