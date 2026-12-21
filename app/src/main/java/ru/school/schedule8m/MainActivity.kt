package ru.school.schedule8m

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.time.DayOfWeek
import java.time.LocalDateTime

class MainActivity : Activity() {

    private lateinit var heroContainer: LinearLayout
    private lateinit var dayTabsContainer: LinearLayout
    private lateinit var lessonsListContainer: LinearLayout
    private lateinit var notifyToggleBtn: Button
    private lateinit var exactAlarmBtn: Button

    private var selectedDay: DayOfWeek = defaultSelectedDay()
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            renderUI()
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor("#0F172A")
        window.navigationBarColor = Color.parseColor("#0F172A")

        AlarmScheduler.scheduleAll(this)
        LessonWidgetProvider.updateAll(this)
        requestNotificationPermissionIfNeeded()

        setContentView(buildRootView())
        renderUI()
    }

    override fun onResume() {
        super.onResume()
        renderUI()
        LessonWidgetProvider.updateAll(this)
        handler.postDelayed(ticker, 30_000L)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun defaultSelectedDay(): DayOfWeek {
        val today = LocalDateTime.now().dayOfWeek
        return if (today in ScheduleData.schoolDays) today else DayOfWeek.MONDAY
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    100
                )
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun roundedBg(colorHex: String, radiusDp: Int, strokeHex: String? = null): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(colorHex))
            if (strokeHex != null) {
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
        }
    }

    private fun buildRootView(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(28))
        }

        // Заголовок
        val header = TextView(this).apply {
            text = "Расписание 8М"
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
        }
        val subHeader = TextView(this).apply {
            text = "2-я группа • Пешкова / Алфимова • уведомление за 5 мин"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            setPadding(0, dp(2), 0, dp(14))
        }
        root.addView(header)
        root.addView(subHeader)

        // Карточка ближайшего / текущего урока
        heroContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#1E293B", 20, "#334155")
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        root.addView(heroContainer)

        // Кнопки управления
        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(4))
        }

        notifyToggleBtn = Button(this).apply {
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.WHITE)
            setOnClickListener {
                val nowEnabled = !AlarmScheduler.isNotificationsEnabled(this@MainActivity)
                AlarmScheduler.setNotificationsEnabled(this@MainActivity, nowEnabled)
                updateButtons()
                val msg = if (nowEnabled) "Напоминания включены (за 5 мин)" else "Напоминания выключены"
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }

        val testBtn = Button(this).apply {
            text = "Тест уведомления"
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.parseColor("#0F172A"))
            background = roundedBg("#38BDF8", 14)
            setOnClickListener {
                val snap = ScheduleData.getSnapshot(LocalDateTime.now())
                val l = snap.primaryLesson
                LessonAlarmReceiver.showLessonNotification(
                    this@MainActivity,
                    l.number,
                    l.subject,
                    l.room,
                    l.teacher,
                    l.start.format(Lesson.TIME_FMT)
                )
                Toast.makeText(this@MainActivity, "Проверь шторку уведомлений", Toast.LENGTH_SHORT).show()
            }
        }

        val lp1 = LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(8) }
        val lp2 = LinearLayout.LayoutParams(0, dp(46), 1f)
        controlsRow.addView(notifyToggleBtn, lp1)
        controlsRow.addView(testBtn, lp2)
        root.addView(controlsRow)

        exactAlarmBtn = Button(this).apply {
            text = "⚠ Разрешить точные будильники (чтобы не опаздывали)"
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.parseColor("#FDE68A"))
            background = roundedBg("#78350F", 14, "#F59E0B")
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                }
            }
        }
        val exactLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) }
        root.addView(exactAlarmBtn, exactLp)

        // Вкладки дней недели
        val scheduleTitle = TextView(this).apply {
            text = "Уроки по дням"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(18), 0, dp(8))
        }
        root.addView(scheduleTitle)

        dayTabsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(10))
        }
        root.addView(dayTabsContainer)

        // Список уроков
        lessonsListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(lessonsListContainer)

        val hint = TextView(this).apply {
            text = "Виджет: зажми пустое место на рабочем столе → Виджеты → Расписание 8М."
            setTextColor(Color.parseColor("#64748B"))
            textSize = 12f
            setPadding(0, dp(14), 0, 0)
        }
        root.addView(hint)

        scroll.addView(root)
        return scroll
    }

    private fun renderUI() {
        updateButtons()
        renderHero()
        renderDayTabs()
        renderLessonsList()
    }

    private fun updateButtons() {
        val enabled = AlarmScheduler.isNotificationsEnabled(this)
        notifyToggleBtn.text = if (enabled) "Уведомления: ВКЛ" else "Уведомления: ВЫКЛ"
        notifyToggleBtn.background = if (enabled) {
            roundedBg("#15803D", 14)
        } else {
            roundedBg("#334155", 14)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            exactAlarmBtn.visibility = if (am.canScheduleExactAlarms()) View.GONE else View.VISIBLE
        } else {
            exactAlarmBtn.visibility = View.GONE
        }
    }

    private fun renderHero() {
        heroContainer.removeAllViews()
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val snap = ScheduleData.getSnapshot(now)
        val lesson = snap.primaryLesson

        val (statusText, statusColor) = when (snap.status) {
            LessonStatus.CURRENT ->
                "СЕЙЧАС ИДЁТ • ${lesson.number}-Й УРОК • ОСТ. ${ScheduleData.formatDuration(snap.minutesUntil)}" to "#4ADE80"
            LessonStatus.UPCOMING_TODAY ->
                "СЛЕДУЮЩИЙ УРОК • ЧЕРЕЗ ${ScheduleData.formatDuration(snap.minutesUntil)}" to "#38BDF8"
            LessonStatus.FUTURE_DAY -> {
                val whenLabel = ScheduleData.dayLabelRelative(today, snap.primaryDate).uppercase()
                "НА СЕГОДНЯ ВСЁ • $whenLabel ${lesson.number}-Й УРОК" to "#FBBF24"
            }
        }

        val statusView = TextView(this).apply {
            text = statusText
            setTextColor(Color.parseColor(statusColor))
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
        }
        heroContainer.addView(statusView)

        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }

        val subjView = TextView(this).apply {
            text = lesson.subject
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
        }

        val roomView = TextView(this).apply {
            text = "каб. ${lesson.room}"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(6), dp(12), dp(6))
            if (lesson.isSpecialRoom()) {
                setTextColor(Color.parseColor("#FCD34D"))
                background = roundedBg("#78350F", 12, "#F59E0B")
            } else {
                setTextColor(Color.parseColor("#38BDF8"))
                background = roundedBg("#0C4A6E", 12, "#38BDF8")
            }
        }

        mainRow.addView(subjView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        mainRow.addView(roomView)
        heroContainer.addView(mainRow)

        val infoView = TextView(this).apply {
            text = "${lesson.timeRange()}  •  ${lesson.teacher}"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 14f
        }
        heroContainer.addView(infoView)

        if (snap.secondaryLesson != null && snap.secondaryDate != null) {
            val sec = snap.secondaryLesson
            val label = if (snap.secondaryDate == snap.primaryDate) {
                "Потом: ${sec.number}-й ${sec.subject} (каб. ${sec.room}) в ${sec.start.format(Lesson.TIME_FMT)}"
            } else {
                "Потом (${ScheduleData.dayShort(snap.secondaryDate.dayOfWeek)}): ${sec.subject} (каб. ${sec.room}) в ${sec.start.format(Lesson.TIME_FMT)}"
            }
            val nextView = TextView(this).apply {
                text = label
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                setPadding(0, dp(10), 0, 0)
            }
            heroContainer.addView(nextView)
        }
    }

    private fun renderDayTabs() {
        dayTabsContainer.removeAllViews()
        val today = LocalDateTime.now().dayOfWeek

        for (day in ScheduleData.schoolDays) {
            val isSelected = day == selectedDay
            val tab = TextView(this).apply {
                text = if (day == today) "${ScheduleData.dayShort(day)}•" else ScheduleData.dayShort(day)
                gravity = Gravity.CENTER
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dp(10), 0, dp(10))
                setTextColor(
                    if (isSelected) Color.parseColor("#0F172A") else Color.parseColor("#CBD5E1")
                )
                background = if (isSelected) {
                    roundedBg("#38BDF8", 12)
                } else {
                    roundedBg("#1E293B", 12, "#334155")
                }
                setOnClickListener {
                    selectedDay = day
                    renderDayTabs()
                    renderLessonsList()
                }
            }
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (day != DayOfWeek.FRIDAY) marginEnd = dp(6)
            }
            dayTabsContainer.addView(tab, lp)
        }
    }

    private fun renderLessonsList() {
        lessonsListContainer.removeAllViews()
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val snap = ScheduleData.getSnapshot(now)
        val lessons = ScheduleData.week[selectedDay].orEmpty()

        for (lesson in lessons) {
            val isCurrent = snap.status == LessonStatus.CURRENT &&
                selectedDay == today.dayOfWeek &&
                snap.primaryLesson.number == lesson.number
            val isNext = snap.status == LessonStatus.UPCOMING_TODAY &&
                selectedDay == today.dayOfWeek &&
                snap.primaryLesson.number == lesson.number

            val rowBg = when {
                isCurrent -> roundedBg("#14532D", 14, "#4ADE80")
                isNext -> roundedBg("#0C4A6E", 14, "#38BDF8")
                else -> roundedBg("#1E293B", 14, "#334155")
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rowBg
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }

            val numView = TextView(this).apply {
                text = lesson.number.toString()
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#94A3B8"))
                width = dp(24)
            }

            val mid = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), 0, dp(8), 0)
            }
            val subj = TextView(this).apply {
                text = lesson.subject
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#F8FAFC"))
            }
            val meta = TextView(this).apply {
                text = "${lesson.timeRange()}  •  ${lesson.teacher}"
                textSize = 12f
                setTextColor(Color.parseColor("#94A3B8"))
            }
            mid.addView(subj)
            mid.addView(meta)

            val room = TextView(this).apply {
                text = lesson.room
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(10), dp(5), dp(10), dp(5))
                if (lesson.isSpecialRoom()) {
                    setTextColor(Color.parseColor("#FCD34D"))
                    background = roundedBg("#78350F", 10, "#F59E0B")
                } else {
                    setTextColor(Color.parseColor("#38BDF8"))
                    background = roundedBg("#0F172A", 10)
                }
            }

            row.addView(numView)
            row.addView(mid, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(room)

            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
            lessonsListContainer.addView(row, lp)
        }
    }
}
