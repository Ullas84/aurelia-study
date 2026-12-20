package com.aurelia.study.domain.logic

import com.aurelia.study.domain.model.CheckInChoices
import com.aurelia.study.domain.model.ExamEntry
import com.aurelia.study.domain.model.FocusSessionEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
private const val HOUR_MILLIS = 60L * 60L * 1000L

enum class DeadlineStatus { TODAY, UPCOMING, PASSED }

/**
 * Honest countdown to a date-only deadline. Nothing here scolds the student:
 * a passed date simply says "Date passed".
 */
data class Countdown(
    val status: DeadlineStatus,
    val days: Long,
    val hours: Long,
) {
    val isToday: Boolean get() = status == DeadlineStatus.TODAY
    val hasPassed: Boolean get() = status == DeadlineStatus.PASSED
    val isUpcoming: Boolean get() = status == DeadlineStatus.UPCOMING

    /** Short label for lists and cards. */
    val label: String
        get() = when (status) {
            DeadlineStatus.TODAY -> "Today"
            DeadlineStatus.PASSED -> "Date passed"
            DeadlineStatus.UPCOMING -> when {
                days > 0 && hours > 0 -> "in ${days}d ${hours}h"
                days > 0 -> "in ${days}d"
                hours > 0 -> "in ${hours}h"
                else -> "in under an hour"
            }
        }

    /** One line of extra context for the nearest-deadline card. */
    val detail: String
        get() = when (status) {
            DeadlineStatus.TODAY -> if (hours > 0) "${hours}h left today" else "Due today"
            DeadlineStatus.PASSED -> "Date passed"
            DeadlineStatus.UPCOMING -> label
        }
}

data class UpcomingDeadline(
    val exam: ExamEntry,
    val countdown: Countdown,
)

data class NextAction(
    val title: String,
    val detail: String,
    val examId: String,
)

/** Pure date, countdown, next-action and check-in rules for the Today screen. */
object TodayLogic {

    const val MAX_CHECK_IN_NOTE = 500

    fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Local midnight after the given day. Uses Calendar so DST days stay correct. */
    fun endOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = startOfDay(millis)
        add(Calendar.DAY_OF_MONTH, 1)
    }.timeInMillis

    /** Local date key used in index.json, e.g. 2026-01-10. */
    fun dateKey(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

    /** Human date for the Today header, e.g. "Saturday, 10 January". */
    fun dateLabel(millis: Long): String =
        SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(millis))

    /** Human date for deadline rows, e.g. "Sat, 10 Jan 2026". */
    fun fullDateLabel(millis: Long): String =
        SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(millis))

    /**
     * Counts to the end of the deadline day, so a date-only deadline does not
     * appear to expire at midnight at the start of its own day.
     */
    fun countdownFor(now: Long, deadlineDate: Long): Countdown {
        val todayEpochDay = epochDay(startOfDay(now))
        val deadlineEpochDay = epochDay(startOfDay(deadlineDate))
        val status = when {
            deadlineEpochDay < todayEpochDay -> DeadlineStatus.PASSED
            deadlineEpochDay == todayEpochDay -> DeadlineStatus.TODAY
            else -> DeadlineStatus.UPCOMING
        }

        val diff = if (status == DeadlineStatus.PASSED) {
            startOfDay(now) - endOfDay(deadlineDate)
        } else {
            endOfDay(deadlineDate) - now
        }.coerceAtLeast(0L)

        val rawDays = diff / DAY_MILLIS
        val rawHours = (diff % DAY_MILLIS) / HOUR_MILLIS
        return Countdown(
            status = status,
            days = if (status == DeadlineStatus.TODAY) 0L else rawDays,
            hours = if (status == DeadlineStatus.TODAY) diff / HOUR_MILLIS else rawHours,
        )
    }

    /** Today and future deadlines, nearest first. Passed dates are left out. */
    fun upcomingDeadlines(
        exams: List<ExamEntry>,
        now: Long,
        limit: Int = Int.MAX_VALUE,
    ): List<UpcomingDeadline> = exams
        .map { UpcomingDeadline(it, countdownFor(now, it.date)) }
        .filter { !it.countdown.hasPassed }
        .sortedWith(compareBy({ it.exam.date }, { it.exam.createdAt }))
        .take(limit)

    /**
     * Transparent rule: the nearest upcoming deadline is the suggested next
     * action. With nothing scheduled there is no invented suggestion.
     */
    fun nextAction(exams: List<ExamEntry>, now: Long): NextAction? {
        val nearest = upcomingDeadlines(exams, now, limit = 1).firstOrNull() ?: return null
        return NextAction(
            title = "Review ${nearest.exam.title}",
            detail = "Nearest deadline · ${nearest.countdown.detail}",
            examId = nearest.exam.id,
        )
    }

    fun focusedMinutesOn(sessions: List<FocusSessionEntry>, day: String): Int =
        sessions
            .filter { it.completed && dateKey(it.startedAt) == day }
            .sumOf { it.durationMinutes }

    fun isValidCheckIn(choice: String): Boolean = choice in CheckInChoices.all

    fun normalizeCheckInNote(note: String): String =
        note.trim().take(MAX_CHECK_IN_NOTE)

    fun formatClock(remainingMillis: Long): String {
        val totalSeconds = (remainingMillis.coerceAtLeast(0L) + 999L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d".format(Locale.US, minutes, seconds)
    }

    fun formatFocusTime(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val hours = safe / 60
        val rest = safe % 60
        return when {
            hours > 0 && rest > 0 -> "$hours h $rest min"
            hours > 0 -> "$hours h"
            else -> "$rest min"
        }
    }

    /** Days since 1970-01-01 for a civil date, independent of DST and timezone. */
    private fun epochDay(millis: Long): Long {
        val calendar = Calendar.getInstance().apply { timeInMillis = millis }
        return epochDay(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH) + 1,
            day = calendar.get(Calendar.DAY_OF_MONTH),
        )
    }

    private fun epochDay(year: Int, month: Int, day: Int): Long {
        var y = year
        if (month <= 2) y -= 1
        val era = (if (y >= 0) y else y - 399) / 400
        val yearOfEra = y - era * 400
        val monthPrime = (month + 9) % 12
        val dayOfYear = (153 * monthPrime + 2) / 5 + day - 1
        val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
        return era * 146097L + dayOfEra - 719468L
    }
}
