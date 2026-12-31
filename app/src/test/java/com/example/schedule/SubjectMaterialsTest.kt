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
}
