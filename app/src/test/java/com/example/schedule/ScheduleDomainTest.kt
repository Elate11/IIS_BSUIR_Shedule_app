package com.example.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleDomainTest {

    @Test
    fun `isLessonActiveOnDate matches exact dateLesson`() {
        assertTrue(isLessonActiveOnDate("15.05.2026", null, null, "15.05.2026"))
        assertFalse(isLessonActiveOnDate("15.05.2026", null, null, "16.05.2026"))
    }

    @Test
    fun `isLessonActiveOnDate respects start and end date bounds`() {
        assertFalse(isLessonActiveOnDate(null, "01.09.2026", "31.12.2026", "31.08.2026"))
        assertTrue(isLessonActiveOnDate(null, "01.09.2026", "31.12.2026", "01.09.2026"))
        assertTrue(isLessonActiveOnDate(null, "01.09.2026", "31.12.2026", "15.10.2026"))
        assertTrue(isLessonActiveOnDate(null, "01.09.2026", "31.12.2026", "31.12.2026"))
        assertFalse(isLessonActiveOnDate(null, "01.09.2026", "31.12.2026", "01.01.2027"))
    }

    @Test
    fun `isLessonActiveOnDate handles malformed or empty dates safely`() {
        assertTrue(isLessonActiveOnDate(null, null, null, "15.10.2026"))
        assertTrue(isLessonActiveOnDate("", "", "", "invalid"))
    }

    @Test
    fun `getBsuirWeekForCalendarDay always returns valid day and week bounds`() {
        for (offset in -30..60) {
            val (dow, week) = getBsuirWeekForCalendarDay(7 + offset)
            assertTrue("dow=$dow out of 1..7", dow in 1..7)
            assertTrue("week=$week out of 1..4", week in 1..4)
        }
    }

    @Test
    fun `parseAppTabOrder preserves custom order and heals duplicates or missing tabs`() {
        val defaultOrder = parseAppTabOrder(null)
        assertEquals(listOf(AppTab.Schedule, AppTab.Marks, AppTab.Notes, AppTab.Profile), defaultOrder)

        val custom = parseAppTabOrder("profile,schedule,notes,marks")
        assertEquals(listOf(AppTab.Profile, AppTab.Schedule, AppTab.Notes, AppTab.Marks), custom)

        val corrupted = parseAppTabOrder("notes,notes,unknown_tab,profile")
        assertEquals(listOf(AppTab.Notes, AppTab.Profile, AppTab.Schedule, AppTab.Marks), corrupted)
    }

    @Test
    fun `BsuirAuditoryDto formats displayName with building digit`() {
        val room1 = BsuirAuditoryDto(
            id = 1,
            name = "611",
            note = null,
            capacity = 30,
            auditoryType = null,
            buildingNumber = BsuirBuildingNumber(2, "2 к."),
            department = null
        )
        assertEquals("611-2", room1.displayName)

        val roomAlreadyFormatted = room1.copy(name = "611-2")
        assertEquals("611-2", roomAlreadyFormatted.displayName)

        val roomBlank = room1.copy(name = "  ")
        assertEquals("", roomBlank.displayName)
    }

    @Test
    fun `BsuirEmployee fullName trims missing parts cleanly`() {
        val emp = BsuirEmployee(
            firstName = "Иван",
            lastName = "Иванов",
            middleName = null,
            photoLink = null,
            degree = null,
            rank = null,
            id = 1,
            urlId = "i-ivanov",
            fio = null,
            academicDepartment = null
        )
        assertEquals("Иванов Иван", emp.fullName)
    }

    @Test
    fun `TeacherAvatarCache normalizeUrl rejects empty or placeholder photo URLs`() {
        assertNull(TeacherAvatarCache.normalizeUrl(null))
        assertNull(TeacherAvatarCache.normalizeUrl("   "))
        assertNull(TeacherAvatarCache.normalizeUrl("https://iis.bsuir.by/api/v1/employees/photo/"))
        assertEquals(
            "https://iis.bsuir.by/api/v1/employees/photo/12345",
            TeacherAvatarCache.normalizeUrl(" https://iis.bsuir.by/api/v1/employees/photo/12345 ")
        )
    }

    @Test
    fun `BsuirApi sanitizeCacheKey strips path traversal and unsafe characters`() {
        val safe = BsuirApi.sanitizeCacheKey("../../etc/passwd?a=1")
        assertFalse(safe.contains("/"))
        assertFalse(safe.contains("?"))
        assertFalse(safe.contains("="))
    }

    @Test
    fun `BsuirApi computeProjectedWeek wraps cleanly across 1 to 4 cycle`() {
        val oneWeekMs = 7L * 24L * 60L * 60L * 1000L
        assertEquals(2, BsuirApi.computeProjectedWeek(2, 1000L, 1000L))
        assertEquals(3, BsuirApi.computeProjectedWeek(2, 1000L, 1000L + oneWeekMs))
        assertEquals(1, BsuirApi.computeProjectedWeek(4, 1000L, 1000L + oneWeekMs))
        assertEquals(2, BsuirApi.computeProjectedWeek(2, 1000L, 1000L + 4 * oneWeekMs))
        assertEquals(4, BsuirApi.computeProjectedWeek(1, 1000L + oneWeekMs, 1000L))
    }

    @Test
    fun `CrashGuard redactSensitiveData scrubs passwords tokens and session cookies`() {
        val sample = """
            Cookie: JSESSIONID=ABC123SECRET999; path=/
            Header Authorization: BearerTopSecretToken
            Body {"username":"123456","password":"MySuperSecretPassword!","auth_token":"tok_xyz"}
        """.trimIndent()
        val scrubbed = CrashGuard.redactSensitiveData(sample)
        assertFalse("JSESSIONID leaked: $scrubbed", scrubbed.contains("ABC123SECRET999"))
        assertFalse("password leaked: $scrubbed", scrubbed.contains("MySuperSecretPassword!"))
        assertFalse("auth_token leaked: $scrubbed", scrubbed.contains("tok_xyz"))
        assertFalse("Authorization leaked: $scrubbed", scrubbed.contains("BearerTopSecretToken"))
        assertTrue(scrubbed.contains("[REDACTED]"))
    }
}
