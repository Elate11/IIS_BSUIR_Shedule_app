package com.example.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

class SubjectMaterialsTest {

    @Test
    fun normalizesSubjectKeyAcrossSubgroupsAndWhitespace() {
        assertEquals("твимс", SubjectMaterialsStore.normalizeSubjectKey("ТВиМС (1 п.)", "Теория вероятностей"))
        assertEquals("твимс", SubjectMaterialsStore.normalizeSubjectKey("  ТВиМС  ", ""))
        assertEquals("аисд", SubjectMaterialsStore.normalizeSubjectKey("АиСД (2 п)"))
    }

    @Test
    fun normalizesUrlsWithoutScheme() {
        assertEquals(
            "https://docs.google.com/spreadsheets/d/abc",
            SubjectMaterialsStore.normalizeUrl("docs.google.com/spreadsheets/d/abc")
        )
        assertEquals(
            "https://github.com/Elate11/IIS_BSUIR_Shedule_app",
            SubjectMaterialsStore.normalizeUrl("https://github.com/Elate11/IIS_BSUIR_Shedule_app")
        )
        assertEquals("tg://resolve?domain=bsuir", SubjectMaterialsStore.normalizeUrl("tg://resolve?domain=bsuir"))
    }

    @Test
    fun infersFriendlyTitlesForCommonStudentLinks() {
        assertEquals("Google Таблица", SubjectMaterialsStore.inferLinkTitle("https://docs.google.com/spreadsheets/d/123"))
        assertEquals("Google Документ", SubjectMaterialsStore.inferLinkTitle("https://docs.google.com/document/d/456"))
        assertEquals("GitHub · bsuir-labs", SubjectMaterialsStore.inferLinkTitle("https://github.com/student/bsuir-labs"))
        assertEquals("Telegram · @bsuir_news", SubjectMaterialsStore.inferLinkTitle("https://t.me/bsuir_news/42"))
        assertEquals("Moodle БГУИР", SubjectMaterialsStore.inferLinkTitle("https://lms.bsuir.by/course/view.php?id=99"))
        assertEquals("habr.com", SubjectMaterialsStore.inferLinkTitle("www.habr.com/ru/articles/123/"))
    }

    @Test
    fun formatsFileSizesCleanly() {
        assertEquals("512 Б", SubjectMaterialsStore.formatFileSize(512))
        assertEquals("240 КБ", SubjectMaterialsStore.formatFileSize(240 * 1024))
        assertEquals("1.5 МБ", SubjectMaterialsStore.formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun calendarVaultDescriptionRoundTripsLinksLosslessly() {
        val input = listOf(
            SubjectMaterial(
                id = "m1",
                subjectKey = "твимс",
                type = SubjectMaterialType.LINK,
                title = "Таблица баллов",
                target = "https://docs.google.com/spreadsheets/d/abc123",
                addedAt = 1700000000000L
            ),
            SubjectMaterial(
                id = "m2",
                subjectKey = "аисд",
                type = SubjectMaterialType.LINK,
                title = "GitHub · labs",
                target = "https://github.com/student/labs",
                addedAt = 1700000001000L
            ),
            SubjectMaterial(
                id = "m3",
                subjectKey = "аисд",
                type = SubjectMaterialType.FILE,
                title = "method.pdf",
                target = "/data/user/0/com.example.schedule/files/method.pdf",
                addedAt = 1700000002000L
            )
        )
        val desc = SubjectMaterialsStore.buildCalendarVaultDescription(input)
        val parsed = SubjectMaterialsStore.parseCalendarVaultDescription(desc)
        assertEquals(2, parsed.size)
        assertEquals("твимс", parsed[0].subjectKey)
        assertEquals("Таблица баллов", parsed[0].title)
        assertEquals("https://docs.google.com/spreadsheets/d/abc123", parsed[0].target)
        assertEquals("аисд", parsed[1].subjectKey)
        assertEquals("GitHub · labs", parsed[1].title)
        assertEquals("https://github.com/student/labs", parsed[1].target)
        // Must NEVER be mis-parsed as a regular Note by GoogleCalendarSync
        assertEquals(
            null,
            GoogleCalendarSync.parseCalendarEventToNote(
                eventId = 999L,
                title = "IIS БГУИР · Материалы и ссылки",
                description = desc,
                dtStartMillis = 1598918400000L
            )
        )
    }
}
