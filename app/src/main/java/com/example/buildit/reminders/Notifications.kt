package com.example.buildit.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.buildit.MainActivity
import com.example.buildit.R

object Notifications {
    private const val CHANNEL = "tasks"
    private const val ALARM_CHANNEL = "alarms"
    private const val ALARM_TIMEOUT_MILLIS = 5 * 60 * 1000L
    private const val ID = 1

    fun allowed(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    /**
     * Makes the channel if it is not there yet and returns its id. Android never changes the sound of
     * an existing channel, so each picked sound gets its own channel and the old one is removed.
     */
    fun channel(context: Context, alarm: Boolean): String {
        val manager = context.getSystemService(NotificationManager::class.java)
        val base = if (alarm) ALARM_CHANNEL else CHANNEL
        val chosen = Sounds.chosen(context, alarm)
        val id = if (chosen == null) base else "$base-${chosen.hashCode()}"
        manager.notificationChannels.filter { it.id != id && (it.id == base || it.id.startsWith("$base-")) }
            .forEach { manager.deleteNotificationChannel(it.id) }
        val name = context.getString(if (alarm) R.string.channel_alarms else R.string.channel_tasks)
        val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH)
        val usage = if (alarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION
        channel.setSound(chosen ?: Sounds.usual(alarm), AudioAttributes.Builder().setUsage(usage).build())
        if (alarm) channel.enableVibration(true)
        manager.createNotificationChannel(channel)
        return id
    }

    /** [source] is the alarm's intent. With [taskId] set, the notification gets Done and Snooze buttons. */
    fun show(context: Context, tag: String, title: String, text: String?, source: Intent?, taskId: String?, alarm: Boolean = false) {
        if (!allowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, channel(context, alarm))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(if (alarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
        if (alarm) builder.setTimeoutAfter(ALARM_TIMEOUT_MILLIS)
        if (source != null && taskId != null) {
            builder.addAction(0, context.getString(R.string.done), action(context, tag, ReminderActionReceiver.ACTION_DONE, source, taskId))
            builder.addAction(0, context.getString(R.string.snooze_10), action(context, tag, ReminderActionReceiver.ACTION_SNOOZE, source, taskId))
        }
        val notification = builder.build()
        // Repeats the sound until the notification is opened, answered or swiped away.
        if (alarm) notification.flags = notification.flags or Notification.FLAG_INSISTENT
        manager.notify(tag, ID, notification)
    }

    fun cancel(context: Context, tag: String) = context.getSystemService(NotificationManager::class.java).cancel(tag, ID)

    private fun action(context: Context, tag: String, action: String, source: Intent, taskId: String): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java)
            .setAction(action)
            .setData(Uri.fromParts("buildit", tag, null))
            .putExtras(source)
            .putExtra(ReminderActionReceiver.EXTRA_TASK, taskId)
            .putExtra(ReminderActionReceiver.EXTRA_TAG, tag)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
