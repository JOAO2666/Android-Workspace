package com.androidworkspace.ui.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class TodoQuickInputParserTest {

    @Test
    fun parse_extractsPriorityTokensCaseInsensitivelyWithTrailingPunctuation() {
        val low = TodoQuickInputParser.parse("Cleanup logs !low")
        assertEquals("Cleanup logs", low.title)
        assertEquals(TodoPriority.LOW, low.priority)

        val med = TodoQuickInputParser.parse("Check docs !MED,")
        assertEquals("Check docs", med.title)
        assertEquals(TodoPriority.MEDIUM, med.priority)

        val medium = TodoQuickInputParser.parse("Check docs !Medium.")
        assertEquals("Check docs", medium.title)
        assertEquals(TodoPriority.MEDIUM, medium.priority)

        val high = TodoQuickInputParser.parse("Fix auth !HIGH;")
        assertEquals("Fix auth", high.title)
        assertEquals(TodoPriority.HIGH, high.priority)

        val urgent = TodoQuickInputParser.parse("Hotfix crash !urgent:")
        assertEquals("Hotfix crash", urgent.title)
        assertEquals(TodoPriority.URGENT, urgent.priority)
    }

    @Test
    fun parse_extractsCategoryTokens() {
        assertEquals(TodoCategory.GENERAL, TodoQuickInputParser.parse("Task #general").category)
        assertEquals(TodoCategory.CODING, TodoQuickInputParser.parse("Task #CODING").category)
        assertEquals(TodoCategory.BUGFIX, TodoQuickInputParser.parse("Task #Bugfix,").category)
        assertEquals(TodoCategory.REVIEW, TodoQuickInputParser.parse("Task #review.").category)
        assertEquals(TodoCategory.IDEAS, TodoQuickInputParser.parse("Task #ideas").category)
    }

    @Test
    fun parse_extractsDueDateTokensAsEndOfLocalDay() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 10, 9, 15, 30)
            set(Calendar.MILLISECOND, 123)
        }
        val nowMillis = nowCal.timeInMillis

        fun expectedEndOfDay(offsetDays: Int): Long {
            return Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, offsetDays)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val today = TodoQuickInputParser.parse("Ship PR @today", nowMillis)
        assertEquals("Ship PR", today.title)
        assertEquals(expectedEndOfDay(0), today.dueDateMillis)

        val tomorrow = TodoQuickInputParser.parse("Write tests @TOMORROW,", nowMillis)
        assertEquals("Write tests", tomorrow.title)
        assertEquals(expectedEndOfDay(1), tomorrow.dueDateMillis)

        val nextWeek = TodoQuickInputParser.parse("Plan sprint @nextweek.", nowMillis)
        assertEquals("Plan sprint", nextWeek.title)
        assertEquals(expectedEndOfDay(7), nextWeek.dueDateMillis)
    }

    @Test
    fun parse_preservesUrlsEmailsAndNonMatchingTokensVerbatim() {
        val input = "Fix! https://x.com/a#review mail a@today.com issue #123 !high #bugfix @today"
        val parsed = TodoQuickInputParser.parse(input, 1_700_000_000_000L)
        assertEquals(
            "Fix! https://x.com/a#review mail a@today.com issue #123",
            parsed.title
        )
        assertEquals(TodoPriority.HIGH, parsed.priority)
        assertEquals(TodoCategory.BUGFIX, parsed.category)
    }

    @Test
    fun parse_emptyOrMetadataOnlyInputReturnsEmptyTitle() {
        val empty = TodoQuickInputParser.parse("   ")
        assertEquals("", empty.title)
        assertEquals(TodoPriority.MEDIUM, empty.priority)
        assertEquals(TodoCategory.GENERAL, empty.category)
        assertNull(empty.dueDateMillis)

        val metadataOnly = TodoQuickInputParser.parse("!urgent #coding @today")
        assertEquals("", metadataOnly.title)
        assertEquals(TodoPriority.URGENT, metadataOnly.priority)
        assertEquals(TodoCategory.CODING, metadataOnly.category)
    }
}
