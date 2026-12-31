package com.example.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

class SmartNoteTitleTest {

    @Test
    fun extractsTopicAndSubjectFromPaperWithDefinitions() {
        val (title, body) = extractSmartNoteTitle("написать бумажку по твимс с определениями", "ТВиМС")
        assertEquals("Определения по ТВиМС", title)
        assertEquals("написать бумажку по твимс с определениями", body)
    }

    @Test
    fun extractsTopicAndSubjectFromFormulasNote() {
        val (title, _) = extractSmartNoteTitle("подготовить шпору по физике с формулами", "Физика")
        assertEquals("Формулы по физике", title)
    }

    @Test
    fun stripsActionVerbAndFormatsSubjectAcronym() {
        val (title, _) = extractSmartNoteTitle("нужно сдать лабу 3 по аисд", "АиСД")
        assertEquals("Лаба 3 по АиСД", title)
    }

    @Test
    fun extractsPresentationTopic() {
        val (title, _) = extractSmartNoteTitle("сделать презентацию по философии про канта", "Философия")
        assertEquals("Презентация про канта по философии", title)
    }

    @Test
    fun preservesAlreadyConciseMultilineHeading() {
        val (title, body) = extractSmartNoteTitle("Билеты к экзамену\nПовторить темы 1-15", "Матан")
        assertEquals("Билеты к экзамену", title)
        assertEquals("Повторить темы 1-15", body)
    }

    @Test
    fun handlesEmptyTextGracefully() {
        val (title, body) = extractSmartNoteTitle("   ", "Общее")
        assertEquals("Без названия", title)
        assertEquals("", body)
    }
}
