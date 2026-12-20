package com.aurelia.study.domain

import com.aurelia.study.domain.logic.DeadlineStatus
import com.aurelia.study.domain.logic.TodayLogic
import com.aurelia.study.domain.model.CheckInChoices
import com.aurelia.study.domain.model.ExamEntry
import com.aurelia.study.domain.model.FocusSessionEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TodayLogicTest {

    private fun date(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 0,
        minute: Int = 0,
    ): Long = Calendar.getInstance().apply {
        clear()
        set(year, month - 1, day, hour, minute, 0)
    }.timeInMillis

    private fun exam(
        id: String,
        title: String,
        date: Long,
        createdAt: Long = 1L,
    ) = ExamEntry(id = id, title = title, date = date, createdAt = createdAt)

    @Test
    fun deadlineTodayIsTodayWithHoursLeft() {
        val now = date(2026, 1, 10, 12, 0)
        val countdown = TodayLogic.countdownFor(now, date(2026, 1, 10))

        assertEquals(DeadlineStatus.TODAY, countdown.status)
        assertTrue(countdown.isToday)
        assertEquals(0L, countdown.days)
        assertEquals(12L, countdown.hours)
        assertEquals("Today", countdown.label)
        assertEquals("12h left today", countdown.detail)
    }

    @Test
    fun deadlineTodayAtStartOfDayStillHasTheWholeDayLeft() {
        val now = date(2026, 1, 10, 0, 0)
        val countdown = TodayLogic.countdownFor(now, date(2026, 1, 10))

        assertEquals(DeadlineStatus.TODAY, countdown.status)
        assertEquals(0L, countdown.days)
        assertEquals(24L, countdown.hours)
        assertEquals("24h left today", countdown.detail)
    }

    @Test
    fun futureDeadlineCountsToEndOfThatDay() {
        val now = date(2026, 1, 10, 12, 0)
        val countdown = TodayLogic.countdownFor(now, date(2026, 1, 11))

        assertEquals(DeadlineStatus.UPCOMING, countdown.status)
        assertEquals(1L, countdown.days)
        assertEquals(12L, countdown.hours)
        assertEquals("in 1d 12h", countdown.label)
    }

    @Test
    fun passedDeadlineStaysNeutral() {
        val now = date(2026, 1, 10, 12, 0)
        val countdown = TodayLogic.countdownFor(now, date(2026, 1, 9))

        assertEquals(DeadlineStatus.PASSED, countdown.status)
        assertTrue(countdown.hasPassed)
        assertEquals("Date passed", countdown.label)
    }

    @Test
    fun upcomingExcludesPassedAndSortsNearestFirst() {
        val now = date(2026, 1, 10, 12, 0)
        val exams = listOf(
            exam("later", "Later", date(2026, 1, 12)),
            exam("past", "Past", date(2026, 1, 9)),
            exam("soon", "Soon", date(2026, 1, 10)),
            exam("next", "Next", date(2026, 1, 11)),
        )

        val upcoming = TodayLogic.upcomingDeadlines(exams, now)

        assertEquals(listOf("soon", "next", "later"), upcoming.map { it.exam.id })
    }

    @Test
    fun nextActionPicksNearestUpcomingDeadline() {
        val now = date(2026, 1, 10, 12, 0)
        val exams = listOf(
            exam("far", "History", date(2026, 1, 20)),
            exam("near", "Physics", date(2026, 1, 11)),
            exam("past", "Old", date(2026, 1, 1)),
        )

        val action = TodayLogic.nextAction(exams, now)

        assertNotNull(action)
        val found = action!!
        assertEquals("near", found.examId)
        assertEquals("Review Physics", found.title)
        assertTrue(found.detail.startsWith("Nearest deadline"))
    }

    @Test
    fun nextActionIsNullWhenNothingIsUpcoming() {
        val now = date(2026, 1, 10, 12, 0)
        val exams = listOf(exam("past", "Old", date(2026, 1, 1)))

        assertNull(TodayLogic.nextAction(exams, now))
        assertNull(TodayLogic.nextAction(emptyList(), now))
    }

    @Test
    fun checkInAcceptsOnlyTheFourNeutralChoices() {
        CheckInChoices.all.forEach { choice ->
            assertTrue(TodayLogic.isValidCheckIn(choice))
        }
        assertFalse(TodayLogic.isValidCheckIn(""))
        assertFalse(TodayLogic.isValidCheckIn("A+"))
        assertFalse(TodayLogic.isValidCheckIn("full"))
    }

    @Test
    fun checkInNoteIsTrimmedAndCapped() {
        assertEquals("Good day", TodayLogic.normalizeCheckInNote("  Good day  "))
        assertEquals("", TodayLogic.normalizeCheckInNote("   "))
        assertEquals(
            TodayLogic.MAX_CHECK_IN_NOTE,
            TodayLogic.normalizeCheckInNote("x".repeat(TodayLogic.MAX_CHECK_IN_NOTE + 50)).length,
        )
    }

    @Test
    fun focusedMinutesCountsOnlyCompletedSessionsOnThatDay() {
        val today = "2026-01-10"
        val sessions = listOf(
            FocusSessionEntry(
                id = "a",
                startedAt = date(2026, 1, 10, 9, 0),
                durationMinutes = 25,
                completed = true,
            ),
            FocusSessionEntry(
                id = "b",
                startedAt = date(2026, 1, 10, 14, 0),
                durationMinutes = 15,
                completed = true,
            ),
            FocusSessionEntry(
                id = "c",
                startedAt = date(2026, 1, 10, 16, 0),
                durationMinutes = 50,
                completed = false,
            ),
            FocusSessionEntry(
                id = "d",
                startedAt = date(2026, 1, 9, 10, 0),
                durationMinutes = 50,
                completed = true,
            ),
        )

        assertEquals(40, TodayLogic.focusedMinutesOn(sessions, today))
    }

    @Test
    fun clockAndFocusFormatting() {
        assertEquals("25:00", TodayLogic.formatClock(25 * 60_000L))
        assertEquals("00:01", TodayLogic.formatClock(1L))
        assertEquals("00:00", TodayLogic.formatClock(0L))
        assertEquals("0 min", TodayLogic.formatFocusTime(0))
        assertEquals("25 min", TodayLogic.formatFocusTime(25))
        assertEquals("1 h", TodayLogic.formatFocusTime(60))
        assertEquals("1 h 5 min", TodayLogic.formatFocusTime(65))
    }

    @Test
    fun dateKeyAndStartOfDayUseLocalCalendar() {
        val millis = date(2026, 1, 10, 15, 30)
        assertEquals("2026-01-10", TodayLogic.dateKey(millis))
        assertEquals(date(2026, 1, 10), TodayLogic.startOfDay(millis))
        assertEquals(date(2026, 1, 11), TodayLogic.endOfDay(date(2026, 1, 10)))
    }
}
