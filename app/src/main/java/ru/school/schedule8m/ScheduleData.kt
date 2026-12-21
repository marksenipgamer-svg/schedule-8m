package ru.school.schedule8m

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class Lesson(
    val number: Int,
    val subject: String,
    val room: String,
    val teacher: String,
    val start: LocalTime,
    val end: LocalTime
) {
    fun timeRange(): String = "${start.format(TIME_FMT)} – ${end.format(TIME_FMT)}"
    fun isSpecialRoom(): Boolean = room != "310"

    companion object {
        val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

enum class LessonStatus {
    CURRENT,
    UPCOMING_TODAY,
    FUTURE_DAY
}

data class LessonSnapshot(
    val status: LessonStatus,
    val primaryLesson: Lesson,
    val primaryDate: LocalDate,
    val secondaryLesson: Lesson?,
    val secondaryDate: LocalDate?,
    val minutesUntil: Long
)

object ScheduleData {
    // Если уроки по 40 минут — поменяй 45L на 40L
    private const val LESSON_DURATION_MINUTES = 45L
    const val NOTIFY_BEFORE_MINUTES = 5L

    private val startTimes: Map<Int, LocalTime> = mapOf(
        1 to LocalTime.of(8, 30),
        2 to LocalTime.of(9, 25),
        3 to LocalTime.of(10, 30),
        4 to LocalTime.of(11, 35),
        5 to LocalTime.of(12, 30),
        6 to LocalTime.of(13, 35),
        7 to LocalTime.of(14, 40),
        8 to LocalTime.of(15, 35)
    )

    private fun makeLesson(number: Int, subject: String, room: String, teacher: String): Lesson {
        val start = startTimes[number] ?: error("Unknown lesson number: $number")
        return Lesson(number, subject, room, teacher, start, start.plusMinutes(LESSON_DURATION_MINUTES))
    }

    // Расписание 8М (2-я группа: Пешкова / Алфимова)
    val week: Map<DayOfWeek, List<Lesson>> = mapOf(
        DayOfWeek.MONDAY to listOf(
            makeLesson(1, "р.о важ", "310", "Алфимова А.С."),
            makeLesson(2, "Геометрия", "310", "Алфимова А.С."),
            makeLesson(3, "Физ-ра", "310", "Казаченкова С.В."),
            makeLesson(4, "Биол.", "310", "Комиссарова Н.Н."),
            makeLesson(5, "Алгебра", "310", "Алфимова А.С."),
            makeLesson(6, "Физика", "310", "Михайлова Ю.С."),
            makeLesson(7, "Рус.яз.", "310", "Хоминская М.Г.")
        ),
        DayOfWeek.TUESDAY to listOf(
            makeLesson(1, "Рус.яз.", "310", "Хоминская М.Г."),
            makeLesson(2, "История", "310", "Воробьев А.В."),
            makeLesson(3, "СПЕЦМАТ", "310", "Алфимова А.С."),
            makeLesson(4, "Англ яз", "310", "Пешкова Е.В."),
            makeLesson(5, "Химия", "310", "Кузнецова А.О."),
            makeLesson(6, "География", "310", "Крысанова О.А."),
            makeLesson(7, "Лит-ра", "310", "Хоминская М.Г.")
        ),
        DayOfWeek.WEDNESDAY to listOf(
            makeLesson(1, "Рус.яз.", "310", "Хоминская М.Г."),
            makeLesson(2, "Алгебра", "310", "Алфимова А.С."),
            makeLesson(3, "ОБЗР", "310", "Хоботов А.Н."),
            makeLesson(4, "Геометрия", "310", "Алфимова А.С."),
            makeLesson(5, "Инф.", "310", "Алфимова"),
            makeLesson(6, "Англ яз", "416", "Пешкова Е."),
            makeLesson(7, "Физ ВД", "310", "Михайлова Ю.С.")
        ),
        DayOfWeek.THURSDAY to listOf(
            makeLesson(1, "Англ яз", "310", "Пешкова Е.В."),
            makeLesson(2, "История", "310", "Воробьев А.В."),
            makeLesson(3, "Химия", "310", "Кузнецова А.О."),
            makeLesson(4, "Физ-ра", "310", "Казаченкова С.В."),
            makeLesson(5, "Алгебра", "310", "Алфимова А.С."),
            makeLesson(6, "СПЕЦМАТ", "310", "Алфимова А.С."),
            makeLesson(7, "Биол.", "310", "Комиссарова Н.Н."),
            makeLesson(8, "РМГ", "310", "Алфимова А.С.")
        ),
        DayOfWeek.FRIDAY to listOf(
            makeLesson(1, "Геометрия", "310", "Алфимова А.С."),
            makeLesson(2, "География", "310", "Крысанова О.А."),
            makeLesson(3, "Физика", "310", "Михайлова Ю.С."),
            makeLesson(4, "История", "310", "Воробьев А.В."),
            makeLesson(5, "ВС", "310", "Алфимова А.С."),
            makeLesson(6, "Алгебра", "310", "Алфимова А.С."),
            makeLesson(7, "Лит-ра", "310", "Хоминская М.Г.")
        )
    )

    val schoolDays = listOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY
    )

    fun dayShort(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Пн"
        DayOfWeek.TUESDAY -> "Вт"
        DayOfWeek.WEDNESDAY -> "Ср"
        DayOfWeek.THURSDAY -> "Чт"
        DayOfWeek.FRIDAY -> "Пт"
        DayOfWeek.SATURDAY -> "Сб"
        DayOfWeek.SUNDAY -> "Вс"
    }

    fun dayFull(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Понедельник"
        DayOfWeek.TUESDAY -> "Вторник"
        DayOfWeek.WEDNESDAY -> "Среда"
        DayOfWeek.THURSDAY -> "Четверг"
        DayOfWeek.FRIDAY -> "Пятница"
        DayOfWeek.SATURDAY -> "Суббота"
        DayOfWeek.SUNDAY -> "Воскресенье"
    }

    fun dayLabelRelative(today: LocalDate, target: LocalDate): String = when {
        target == today -> "сегодня"
        target == today.plusDays(1) -> "завтра"
        else -> "в ${dayFull(target.dayOfWeek).lowercase()}"
    }

    fun formatDuration(minutes: Long): String {
        val m = minutes.coerceAtLeast(0)
        val hours = m / 60
        val mins = m % 60
        return when {
            hours == 0L && mins == 0L -> "меньше минуты"
            hours == 0L -> "$mins мин"
            mins == 0L -> "$hours ч"
            else -> "$hours ч $mins мин"
        }
    }

    fun getSnapshot(now: LocalDateTime): LessonSnapshot {
        val today = now.toLocalDate()
        val time = now.toLocalTime()
        val todayLessons = week[today.dayOfWeek].orEmpty()

        // Идёт ли урок прямо сейчас?
        val current = todayLessons.firstOrNull { !time.isBefore(it.start) && time.isBefore(it.end) }
        if (current != null) {
            val nextPair = findNextLessonAfter(now.withTimeSafe(current.end))
            val minsLeft = Duration.between(now, LocalDateTime.of(today, current.end)).toMinutes() + 1
            return LessonSnapshot(
                status = LessonStatus.CURRENT,
                primaryLesson = current,
                primaryDate = today,
                secondaryLesson = nextPair?.first,
                secondaryDate = nextPair?.second,
                minutesUntil = minsLeft.coerceAtLeast(1)
            )
        }

        // Следующий урок сегодня?
        val upcomingToday = todayLessons.firstOrNull { time.isBefore(it.start) }
        if (upcomingToday != null) {
            val nextStart = LocalDateTime.of(today, upcomingToday.start)
            val minsUntil = Duration.between(now, nextStart).toMinutes() + 1
            val afterNext = findNextLessonAfter(LocalDateTime.of(today, upcomingToday.end))
            return LessonSnapshot(
                status = LessonStatus.UPCOMING_TODAY,
                primaryLesson = upcomingToday,
                primaryDate = today,
                secondaryLesson = afterNext?.first,
                secondaryDate = afterNext?.second,
                minutesUntil = minsUntil.coerceAtLeast(1)
            )
        }

        // Уроки на сегодня закончились или выходной — ищем ближайший учебный день
        val future = findNextLessonAfter(now) ?: error("Schedule is empty")
        val futureStart = LocalDateTime.of(future.second, future.first.start)
        val minsUntil = Duration.between(now, futureStart).toMinutes()
        val afterFuture = findNextLessonAfter(LocalDateTime.of(future.second, future.first.end))
        return LessonSnapshot(
            status = LessonStatus.FUTURE_DAY,
            primaryLesson = future.first,
            primaryDate = future.second,
            secondaryLesson = afterFuture?.first,
            secondaryDate = afterFuture?.second,
            minutesUntil = minsUntil.coerceAtLeast(1)
        )
    }

    private fun LocalDateTime.withTimeSafe(t: LocalTime): LocalDateTime =
        LocalDateTime.of(this.toLocalDate(), t)

    fun findNextLessonAfter(from: LocalDateTime): Pair<Lesson, LocalDate>? {
        for (offset in 0L..7L) {
            val date = from.toLocalDate().plusDays(offset)
            val lessons = week[date.dayOfWeek].orEmpty()
            for (lesson in lessons) {
                val startDt = LocalDateTime.of(date, lesson.start)
                if (startDt.isAfter(from)) {
                    return lesson to date
                }
            }
        }
        return null
    }

    fun getNextNotificationTime(from: LocalDateTime): Pair<Lesson, LocalDateTime>? {
        for (offset in 0L..7L) {
            val date = from.toLocalDate().plusDays(offset)
            val lessons = week[date.dayOfWeek].orEmpty()
            for (lesson in lessons) {
                val notifyDt = LocalDateTime.of(date, lesson.start.minusMinutes(NOTIFY_BEFORE_MINUTES))
                if (notifyDt.isAfter(from)) {
                    return lesson to notifyDt
                }
            }
        }
        return null
    }

    fun getNextWidgetBoundary(from: LocalDateTime): LocalDateTime? {
        for (offset in 0L..7L) {
            val date = from.toLocalDate().plusDays(offset)
            val lessons = week[date.dayOfWeek].orEmpty()
            for (lesson in lessons) {
                val startDt = LocalDateTime.of(date, lesson.start)
                if (startDt.isAfter(from)) return startDt
                val endDt = LocalDateTime.of(date, lesson.end)
                if (endDt.isAfter(from)) return endDt
            }
        }
        return null
    }
}
