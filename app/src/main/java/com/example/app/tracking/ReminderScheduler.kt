package com.example.app.tracking

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.app.receiver.AppEventReceiver

/**
 * Schedules non-exact reminder broadcasts via [AlarmManager] without requiring SCHEDULE_EXACT_ALARM.
 */
object ReminderScheduler {
    private const val REQUEST_CODE_REMINDER = 1001

    fun scheduleReminder(context: Context, delaySeconds: Long, label: String = "記得記錄今天的校園消費！") {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AppEventReceiver::class.java).apply {
            action = AppEventReceiver.ACTION_DAILY_REMINDER
            putExtra("event_message", label)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAtMs = System.currentTimeMillis() + (delaySeconds.coerceAtLeast(1L) * 1000L)
        alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
    }

    fun cancelReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AppEventReceiver::class.java).apply {
            action = AppEventReceiver.ACTION_DAILY_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }
}
