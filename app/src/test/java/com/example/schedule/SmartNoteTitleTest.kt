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
    fun extractsAdjectivePlusNounTopicFromPaper() {
        val (title, _) = extractSmartNoteTitle("написать бумажку по твимс с основными определениями", "ТВиМС")
        assertEquals("Основные определения по ТВиМС", title)
    }

    @Test
    fun extractsTopicAndSubjectFromFormulasNote() {
        val (title, _) = extractSmartNoteTitle("подготовить шпору по физике с формулами", "Физика")
        assertEquals("Формулы по физике", title)
    }

    @Test
    fun extractsTopicWhenWithPrecedesSubject() {
        val (title, _) = extractSmartNoteTitle("сделать листок с уравнениями и графиками по матану", "Матан")
        assertEquals("Уравнения и графики по матану", title)
    }

    @Test
    fun stripsActionVerbAndFormatsSubjectAcronym() {
        val (title, _) = extractSmartNoteTitle("нужно сдать лабу 3 по аисд", "АиСД")
        assertEquals("Лаба 3 по АиСД", title)
    }

    @Test
    fun normalizesNumberBeforeLabAndTrimsSubordinateClause() {
        val (title, body) = extractSmartNoteTitle(
            "надо срочно сдать 4 лабу по оаип до пятницы, а то не допустят",
            "ОАиП"
        )
        assertEquals("Лаба 4 по ОАиП", title)
        assertEquals("надо срочно сдать 4 лабу по оаип до пятницы, а то не допустят", body)
    }

    @Test
    fun extractsPresentationTopicNaturally() {
        val (title, _) = extractSmartNoteTitle("сделать презентацию по философии про канта", "Философия")
        assertEquals("Презентация по философии: про канта", title)
    }

    @Test
    fun extractsExplicitNaTemuTopic() {
        val (title, _) = extractSmartNoteTitle("написать реферат по кс на тему криптография", "КС")
        assertEquals("Реферат по КС: криптография", title)
    }

    @Test
    fun doesNotMangleMeetingWithFriend() {
        val (title, body) = extractSmartNoteTitle("встретиться с другом в 18:00", "Общее")
        assertEquals("Встретиться с другом в 18:00", title)
        assertEquals("", body)
    }

    @Test
    fun doesNotMangleTimeRangeWithPrepositionS() {
        val (title, body) = extractSmartNoteTitle("контрольная по матану с 10:00 до 11:30", "Матан")
        assertEquals("Контрольная по матану", title)
        assertEquals("контрольная по матану с 10:00 до 11:30", body)
    }

    @Test
    fun doesNotMangleLectureRangeWithPrepositionS() {
        val (title, _) = extractSmartNoteTitle("написать конспект по твимс с 1 по 5 лекцию", "ТВиМС")
        assertEquals("Конспект по ТВиМС с 1 по 5 лекцию", title)
    }

    @Test
    fun doesNotDuplicateShortStandaloneReminder() {
        val (title, body) = extractSmartNoteTitle("купить молоко", "Общее")
        assertEquals("Купить молоко", title)
        assertEquals("", body)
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
