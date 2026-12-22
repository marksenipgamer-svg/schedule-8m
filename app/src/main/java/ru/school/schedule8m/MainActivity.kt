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

    private fun roundedBg(colorHex: String, radiusDp: Int, strokeHex: String? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(colorHex))
            if (strokeHex != null) setStroke(dp(1), Color.parseColor(strokeHex))
        }

    private fun makeText(
        value: String,
        sizeSp: Float,
        colorHex: String,
        bold: Boolean = false
    ): TextView = TextView(this).apply {
        text = value
        textSize = sizeSp
        setTextColor(Color.parseColor(colorHex))
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun buildRootView(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(28))
        }

        root.addView(makeText("Расписание 8М", 26f, "#F8FAFC", bold = true))
        root.addView(
            makeText("2-я группа • Пешкова / Алфимова • уведомление за 5 мин", 13f, "#94A3B8").apply {
                setPadding(0, dp(2), 0, dp(14))
            }
        )

        heroContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#1E293B", 20, "#334155")
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        root.addView(heroContainer)

        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(4))
        }

        notifyToggleBtn = Button(this).apply {
            setAllCaps(false)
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
            setAllCaps(false)
            textSize = 13f
            setTextColor(Color.parseColor("#0F172A"))
            background = roundedBg("#38BDF8", 14)
            setOnClickListener {
                val lesson = ScheduleData.getSnapshot(LocalDateTime.now()).primaryLesson
                LessonAlarmReceiver.showLessonNotification(
                    this@MainActivity,
                    lesson.number,
                    lesson.subject,
                    lesson.room,
                    lesson.teacher,
                    lesson.start.format(Lesson.TIME_FMT)
                )
                Toast.makeText(this@MainActivity, "Проверь шторку уведомлений", Toast.LENGTH_SHORT).show()
            }
        }

        controlsRow.addView(notifyToggleBtn, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(8) })
        controlsRow.addView(testBtn, LinearLayout.LayoutParams(0, dp(46), 1f))
        root.addView(controlsRow)

        exactAlarmBtn = Button(this).apply {
            text = "⚠ Разрешить точные будильники"
            setAllCaps(false)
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
        root.addView(
            exactAlarmBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        )

        root.addView(
            makeText("Уроки по дням", 17f, "#E2E8F0", bold = true).apply {
                setPadding(0, dp(18), 0, dp(8))
            }
        )

        dayTabsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(10))
        }
        root.addView(dayTabsContainer)

        lessonsListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(lessonsListContainer)

        root.addView(
            makeText("Виджет: зажми пустое место на экране → Виджеты → Расписание 8М.", 12f, "#64748B").apply {
                setPadding(0, dp(14), 0, 0)
            }
        )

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
        notifyToggleBtn.background = roundedBg(if (enabled) "#15803D" else "#334155", 14)

        exactAlarmBtn.visibility = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (am.canScheduleExactAlarms()) View.GONE else View.VISIBLE
        } else {
            View.GONE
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
        heroContainer.addView(makeText(statusText, 12f, statusColor, bold = true))

        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        mainRow.addView(
            makeText(lesson.subject, 28f, "#F8FAFC", bold = true),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )

        val special = lesson.isSpecialRoom()
        mainRow.addView(
            makeText("каб. ${lesson.room}", 16f, if (special) "#FCD34D" else "#38BDF8", bold = true).apply {
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = if (special) {
                    roundedBg("#78350F", 12, "#F59E0B")
                } else {
                    roundedBg("#0C4A6E", 12, "#38BDF8")
                }
            }
        )
        heroContainer.addView(mainRow)
        heroContainer.addView(makeText("${lesson.timeRange()}  •  ${lesson.teacher}", 14f, "#CBD5E1"))

        if (snap.secondaryLesson != null && snap.secondaryDate != null) {
            val sec = snap.secondaryLesson
            val nextLabel = if (snap.secondaryDate == snap.primaryDate) {
                "Потом: ${sec.number}-й ${sec.subject} (каб. ${sec.room}) в ${sec.start.format(Lesson.TIME_FMT)}"
            } else {
                "Потом (${ScheduleData.dayShort(snap.secondaryDate.dayOfWeek)}): ${sec.subject} (каб. ${sec.room}) в ${sec.start.format(Lesson.TIME_FMT)}"
            }
            heroContainer.addView(
                makeText(nextLabel, 13f, "#94A3B8").apply { setPadding(0, dp(10), 0, 0) }
            )
        }
    }

    private fun renderDayTabs() {
        dayTabsContainer.removeAllViews()
        val today = LocalDateTime.now().dayOfWeek

        for (day in ScheduleData.schoolDays) {
            val isSelected = day == selectedDay
            val label = if (day == today) "${ScheduleData.dayShort(day)}•" else ScheduleData.dayShort(day)
            val tab = makeText(label, 14f, if (isSelected) "#0F172A" else "#CBD5E1", bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(10))
                background = if (isSelected) roundedBg("#38BDF8", 12) else roundedBg("#1E293B", 12, "#334155")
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

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = when {
                    isCurrent -> roundedBg("#14532D", 14, "#4ADE80")
                    isNext -> roundedBg("#0C4A6E", 14, "#38BDF8")
                    else -> roundedBg("#1E293B", 14, "#334155")
                }
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }

            val numView = makeText(lesson.number.toString(), 16f, "#94A3B8", bold = true).apply {
                gravity = Gravity.CENTER
            }
            row.addView(numView, LinearLayout.LayoutParams(dp(28), LinearLayout.LayoutParams.WRAP_CONTENT))

            val mid = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), 0, dp(8), 0)
            }
            mid.addView(makeText(lesson.subject, 16f, "#F8FAFC", bold = true))
            mid.addView(makeText("${lesson.timeRange()}  •  ${lesson.teacher}", 12f, "#94A3B8"))
            row.addView(mid, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            val special = lesson.isSpecialRoom()
            row.addView(
                makeText(lesson.room, 14f, if (special) "#FCD34D" else "#38BDF8", bold = true).apply {
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    background = if (special) roundedBg("#78350F", 10, "#F59E0B") else roundedBg("#0F172A", 10)
                }
            )

            lessonsListContainer.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            )
        }
    }
}
