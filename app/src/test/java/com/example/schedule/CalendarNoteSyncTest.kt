package com.example.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CalendarNoteSyncTest {

    @Test
    fun roundTripTaggedNotePreservesAllFields() {
        val original = Note(
            id = "note-uuid-123",
            subject = "АиСД",
            text = "Сдать ЛР 3\nПодготовить отчёт и блок-схему",
            date = "15.01.2027",
            time = "12:00",
            isEvent = false,
            isPinned = true,
            lessonType = "ЛР"
        )
        val desc = GoogleCalendarSync.buildCalendarDescription(original)
        val cal = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val restored = GoogleCalendarSync.parseCalendarEventToNote(
            eventId = 42L,
            title = "АиСД: Сдать ЛР 3",
            description = desc,
            dtStartMillis = cal.timeInMillis
        )

        assertNotNull(restored)
        assertEquals("note-uuid-123", restored!!.id)
        assertEquals("АиСД", restored.subject)
        assertEquals("Сдать ЛР 3\nПодготовить отчёт и блок-схему", restored.text)
        assertEquals("15.01.2027", restored.date)
        assertEquals("12:00", restored.time)
        assertFalse(restored.isEvent)
        assertTrue(restored.isPinned)
        assertEquals("ЛР", restored.lessonType)
        assertEquals(42L, restored.calendarEventId)
    }

    @Test
    fun extractsLegacyUnsignaturedAppEvent() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 28, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val restored = GoogleCalendarSync.parseCalendarEventToNote(
            eventId = 99L,
            title = "СЯП: Защита ЛР 5",
            description = "Защита ЛР 5\nПринести код на флешке",
            dtStartMillis = cal.timeInMillis
        )

        assertNotNull(restored)
        assertEquals("СЯП", restored!!.subject)
        assertEquals("Защита ЛР 5\nПринести код на флешке", restored.text)
        assertEquals("28.12.2026", restored.date)
        assertEquals("09:00", restored.time)
        assertTrue(restored.isEvent)
        assertEquals("ЛР", restored.lessonType)
        assertEquals(99L, restored.calendarEventId)
    }

    @Test
    fun ignoresUnrelatedPersonalCalendarEvents() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 18, 0, 0)
        }
        val birthday = GoogleCalendarSync.parseCalendarEventToNote(
            eventId = 101L,
            title = "Новый год",
            description = "Поздравить друзей",
            dtStartMillis = cal.timeInMillis
        )
        val doctor = GoogleCalendarSync.parseCalendarEventToNote(
            eventId = 102L,
            title = "Стоматолог: клиника",
            description = "Кабинет 204, взять паспорт",
            dtStartMillis = cal.timeInMillis
        )

        assertNull(birthday)
        assertNull(doctor)
    }
}
