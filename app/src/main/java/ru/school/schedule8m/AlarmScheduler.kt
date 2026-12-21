package ru.school.schedule8m

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDateTime
import java.time.ZoneId

object AlarmScheduler {
    const val CHANNEL_ID = "lesson_reminders_8m"
    const val ACTION_NOTIFY = "ru.school.schedule8m.ACTION_NOTIFY"
    const val ACTION_WIDGET_REFRESH = "ru.school.schedule8m.ACTION_WIDGET_REFRESH"

    const val EXTRA_SUBJECT = "extra_subject"
    const val EXTRA_ROOM = "extra_room"
    const val EXTRA_TEACHER = "extra_teacher"
    const val EXTRA_START = "extra_start"
    const val EXTRA_NUMBER = "extra_number"

    private const val PREFS_NAME = "schedule_prefs"
    private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
    private const val REQ_NOTIFY = 1001
    private const val REQ_WIDGET = 1002

    fun isNotificationsEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
    }

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled)
            .apply()
        if (enabled) {
            scheduleNextNotification(context)
        } else {
            cancelNotificationAlarm(context)
        }
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Напоминания об уроках",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Уведомления за 5 минут до начала урока"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun scheduleAll(context: Context) {
        ensureChannel(context)
        if (isNotificationsEnabled(context)) {
            scheduleNextNotification(context)
        }
        scheduleNextWidgetRefresh(context)
    }

    fun scheduleNextNotification(context: Context, after: LocalDateTime = LocalDateTime.now()) {
        if (!isNotificationsEnabled(context)) return
        val next = ScheduleData.getNextNotificationTime(after) ?: return
        val (lesson, notifyDt) = next

        val intent = Intent(context, LessonAlarmReceiver::class.java).apply {
            action = ACTION_NOTIFY
            putExtra(EXTRA_SUBJECT, lesson.subject)
            putExtra(EXTRA_ROOM, lesson.room)
            putExtra(EXTRA_TEACHER, lesson.teacher)
            putExtra(EXTRA_START, lesson.start.format(Lesson.TIME_FMT))
            putExtra(EXTRA_NUMBER, lesson.number)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_NOTIFY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        setExactSafe(context, toMillis(notifyDt), pi)
    }

    fun cancelNotificationAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, LessonAlarmReceiver::class.java).apply {
            action = ACTION_NOTIFY
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_NOTIFY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    fun scheduleNextWidgetRefresh(context: Context, after: LocalDateTime = LocalDateTime.now().plusSeconds(2)) {
        val nextBoundary = ScheduleData.getNextWidgetBoundary(after) ?: return
        val intent = Intent(context, LessonAlarmReceiver::class.java).apply {
            action = ACTION_WIDGET_REFRESH
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_WIDGET,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExactSafe(context, toMillis(nextBoundary), pi)
    }

    private fun setExactSafe(context: Context, triggerAtMillis: Long, pi: PendingIntent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun toMillis(dt: LocalDateTime): Long =
        dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
