package com.example.buildit.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.buildit.AppContainer
import com.example.buildit.BuildItApplication
import com.example.buildit.R
import com.example.buildit.domain.ReminderPlanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Keeps the app awake until [block] is done, also when the app itself is closed. */
private fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

private val Context.container: AppContainer get() = (applicationContext as BuildItApplication).container

/** Shows a reminder. The plan is read again here, so a task that is already ticked stays quiet. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ReminderScheduler.ACTION_SHOW) async { ReminderPresenter.show(context, context.container, intent) }
    }
}

object ReminderPresenter {
    suspend fun show(context: Context, container: AppContainer, intent: Intent) {
        val key = intent.getStringExtra(ReminderScheduler.EXTRA_KEY) ?: return
        val alarm = key.contains(ReminderPlanner.ALARM_MARK)
        if (key == ReminderScheduler.TEST_KEY || key == ReminderScheduler.TEST_ALARM_KEY) {
            Notifications.show(context, key, context.getString(R.string.test_reminder_title), context.getString(R.string.test_reminder_text), null, null, alarm)
            return
        }
        val date = intent.getStringExtra(ReminderScheduler.EXTRA_DATE)?.let(LocalDate::parse) ?: return
        val day = container.repository.day(date)
        if (day.isTimeOff) return
        if (key.endsWith("/last")) {
            day.plan.library.lastReminder?.let { Notifications.show(context, key, it.title, null, null, null) }
            return
        }
        val open = day.tasks.filter { day.ticks[it.id]?.done != true }
        val ended = open.firstOrNull { it.id == intent.getStringExtra(ReminderScheduler.EXTRA_ENDED) }
        val next = open.firstOrNull { it.id == intent.getStringExtra(ReminderScheduler.EXTRA_NEXT) }
        // A snoozed or late reminder must not say "get ready" for something that has started.
        val nextText = next?.let {
            val started = date.atTime(LocalTime.parse(it.at)) <= LocalDateTime.now(container.clock)
            context.getString(if (started) R.string.reminder_started else R.string.reminder_get_ready, it.title, it.at)
        }
        when {
            ended != null -> Notifications.show(context, key, context.getString(R.string.reminder_done_question, ended.title), nextText, intent, ended.id)
            next != null -> Notifications.show(context, key, nextText!!, next.sub, intent, next.id, alarm)
        }
    }
}

/** Done and Snooze on the notification. Pressing Done twice is safe: the second one changes nothing. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = async { handle(context, context.container, intent) }

    companion object {
        const val ACTION_DONE = "com.example.buildit.DONE"
        const val ACTION_SNOOZE = "com.example.buildit.SNOOZE"
        const val EXTRA_TASK = "task"
        const val EXTRA_TAG = "tag"
        private const val SNOOZE_MINUTES = 10L

        suspend fun handle(context: Context, container: AppContainer, intent: Intent) {
            val tag = intent.getStringExtra(EXTRA_TAG) ?: return
            Notifications.cancel(context, tag)
            when (intent.action) {
                ACTION_DONE -> {
                    val date = intent.getStringExtra(ReminderScheduler.EXTRA_DATE)?.let(LocalDate::parse) ?: return
                    container.repository.tick(date, intent.getStringExtra(EXTRA_TASK) ?: return)
                }
                ACTION_SNOOZE -> container.scheduler.snooze(intent, SNOOZE_MINUTES)
            }
        }
    }
}

/** After a restart, an app update, or a time or time zone change, all alarms are set again. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in ACTIONS) async { context.container.scheduler.reschedule() }
    }

    companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED
        )
    }
}
