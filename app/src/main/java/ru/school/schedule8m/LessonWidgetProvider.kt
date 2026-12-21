package ru.school.schedule8m

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import java.time.LocalDateTime

class LessonWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
        AlarmScheduler.scheduleNextWidgetRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_MANUAL_REFRESH) {
            updateAll(context)
            AlarmScheduler.scheduleNextWidgetRefresh(context)
        }
    }

    companion object {
        private const val ACTION_MANUAL_REFRESH = "ru.school.schedule8m.ACTION_WIDGET_MANUAL_REFRESH"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, LessonWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            val snap = ScheduleData.getSnapshot(now)
            val lesson = snap.primaryLesson

            val views = RemoteViews(context.packageName, R.layout.widget_lesson)

            val (statusText, statusColor) = when (snap.status) {
                LessonStatus.CURRENT ->
                    "СЕЙЧАС • ${lesson.number}-Й УРОК (ОСТ. ${ScheduleData.formatDuration(snap.minutesUntil)})" to "#4ADE80"
                LessonStatus.UPCOMING_TODAY ->
                    "СЛЕДУЮЩИЙ • ЧЕРЕЗ ${ScheduleData.formatDuration(snap.minutesUntil)}" to "#38BDF8"
                LessonStatus.FUTURE_DAY -> {
                    val whenLabel = ScheduleData.dayLabelRelative(today, snap.primaryDate).uppercase()
                    "УРОКИ ВСЁ • $whenLabel ${lesson.number}-Й УРОК" to "#FBBF24"
                }
            }

            views.setTextViewText(R.id.widget_status, statusText)
            views.setTextColor(R.id.widget_status, Color.parseColor(statusColor))
            views.setTextViewText(R.id.widget_subject, lesson.subject)
            views.setTextViewText(R.id.widget_room, "каб. ${lesson.room}")

            if (lesson.isSpecialRoom()) {
                views.setInt(R.id.widget_room, "setBackgroundResource", R.drawable.room_badge_alt_bg)
                views.setTextColor(R.id.widget_room, Color.parseColor("#FCD34D"))
            } else {
                views.setInt(R.id.widget_room, "setBackgroundResource", R.drawable.room_badge_bg)
                views.setTextColor(R.id.widget_room, Color.parseColor("#38BDF8"))
            }

            views.setTextViewText(R.id.widget_time, lesson.timeRange())
            views.setTextViewText(R.id.widget_teacher, lesson.teacher)

            val nextText = if (snap.secondaryLesson != null && snap.secondaryDate != null) {
                val sec = snap.secondaryLesson
                if (snap.secondaryDate == snap.primaryDate) {
                    "Далее: ${sec.subject} • каб. ${sec.room} (${sec.start.format(Lesson.TIME_FMT)})"
                } else {
                    val dayStr = ScheduleData.dayShort(snap.secondaryDate.dayOfWeek)
                    "Далее ($dayStr): ${sec.subject} • каб. ${sec.room} (${sec.start.format(Lesson.TIME_FMT)})"
                }
            } else {
                ""
            }
            views.setTextViewText(R.id.widget_next, nextText)

            // Клик по карточке открывает приложение
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                4001,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPi)

            // Клик по ↻ обновляет виджет
            val refreshIntent = Intent(context, LessonWidgetProvider::class.java).apply {
                action = ACTION_MANUAL_REFRESH
            }
            val refreshPi = PendingIntent.getBroadcast(
                context,
                4002,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshPi)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
