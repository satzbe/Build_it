package com.example.buildit

import com.example.buildit.domain.AttachedFile
import com.example.buildit.domain.DayJournal
import com.example.buildit.domain.DayPart
import com.example.buildit.domain.DayText
import com.example.buildit.domain.DayTextTask
import com.example.buildit.domain.PlannedTask
import com.example.buildit.domain.ReminderPlanner
import com.example.buildit.domain.ReminderStyle
import com.example.buildit.domain.dayPart
import com.example.buildit.domain.quarterStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class JournalTest {
    private val date = LocalDate.parse("2027-04-07")
    private val tasks = listOf(PlannedTask("train", "07:30", 60, "Gym"), PlannedTask("snack", "17:30", 15, "Snack"))

    @Test fun taskNotesAndFilesStayWithTheirTask() {
        val file = AttachedFile("content://a", "plan.pdf", "train")
        val journal = DayJournal().withTaskNote("train", "Squat\n5x5").attach(file).attach(file)
        assertEquals("Squat\n5x5", journal.taskNotes["train"])
        assertEquals(listOf(file), journal.filesFor("train"))
        assertTrue(journal.filesFor(null).isEmpty())
        assertEquals(DayJournal(), journal.withTaskNote("train", " ").detach(file))
    }

    @Test fun wholeDayTextKeepsLineBreaks() {
        val text = DayText.build(
            "7 Apr", listOf(DayTextTask("07:30 Gym", true, listOf("Squat\nBench"))), listOf("Water: 6"),
            "Day notes", "Peanuts\nTea", listOf("plan.pdf")
        )
        assertEquals("7 Apr\n\n[x] 07:30 Gym\n    Squat\n    Bench\n\nWater: 6\n\nDay notes\nPeanuts\nTea\n\nplan.pdf", text)
    }

    @Test fun chosenTaskRingsAtItsStartTime() {
        val alarms = ReminderPlanner.forDay(date, tasks, emptySet(), ReminderStyle.KEY_ONES, null, setOf("snack"))
            .filter { it.key.contains(ReminderPlanner.ALARM_MARK) }
        assertEquals(listOf("snack"), alarms.map { it.nextTaskId })
        assertEquals(LocalDateTime.parse("2027-04-07T17:30"), alarms.single().at)
    }

    @Test fun noAlarmForATickedTaskOrWithRemindersOff() {
        val ticked = ReminderPlanner.forDay(date, tasks, setOf("snack"), ReminderStyle.KEY_ONES, null, setOf("snack"))
        assertTrue(ticked.none { it.key.contains(ReminderPlanner.ALARM_MARK) })
        assertTrue(ReminderPlanner.forDay(date, tasks, emptySet(), ReminderStyle.OFF, null, setOf("snack")).isEmpty())
    }

    @Test fun greetingAndQuarterFollowTheClockAndCalendar() {
        assertEquals(DayPart.MORNING, dayPart(LocalTime.of(7, 0)))
        assertEquals(DayPart.AFTERNOON, dayPart(LocalTime.of(12, 0)))
        assertEquals(DayPart.EVENING, dayPart(LocalTime.of(17, 0)))
        assertEquals(DayPart.EVENING, dayPart(LocalTime.of(1, 0)))
        assertEquals(LocalDate.parse("2027-04-01"), quarterStart(date))
        assertEquals(LocalDate.parse("2027-10-01"), quarterStart(LocalDate.parse("2027-12-31")))
    }
}
