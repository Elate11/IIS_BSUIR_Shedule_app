package com.example.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyWrappedTest {

    @Test
    fun extractsBuildingsAccuratelyFromBsuirAuditories() {
        assertEquals("4 корпус", StudyWrappedAnalytics.extractBuildingLabel("209-4 к."))
        assertEquals("5 корпус", StudyWrappedAnalytics.extractBuildingLabel("512-5к"))
        assertEquals("2 корпус", StudyWrappedAnalytics.extractBuildingLabel("104-2 корп."))
        assertEquals("Спортзал", StudyWrappedAnalytics.extractBuildingLabel("спортзал"))
        assertEquals("Спортзал", StudyWrappedAnalytics.extractBuildingLabel("", "ФизК"))
    }

    @Test
    fun computesTopSubjectsBuildingsTransitionsAndArchetype() {
        val mon = listOf(
            StudyWrappedAnalytics.LessonSlot("09:00", "10:25", "АиСД", "ЛР", "209-4 к.", "Хмелёв А. В.", 1, listOf(1), 1),
            StudyWrappedAnalytics.LessonSlot("10:35", "12:00", "АиСД", "ЛР", "512-5 к.", "Хмелёв А. В.", 1, listOf(1), 1),
            StudyWrappedAnalytics.LessonSlot("13:35", "15:00", "ТВиМС", "ЛК", "209-4 к.", "Лапицкая Н. В.", 1, listOf(1), 0)
        )
        val tue = listOf(
            StudyWrappedAnalytics.LessonSlot("09:00", "10:25", "АиСД", "ЛР", "209-4 к.", "Хмелёв А. В.", 2, listOf(1), 1)
        )
        val report = StudyWrappedAnalytics.buildReportFromDailyOccurrences(
            period = WrappedPeriod.WEEK,
            targetLabel = "510902",
            subgroup = 1,
            periodRangeLabel = "01.01 — 07.01",
            dailyOccurrences = listOf(
                1 to mon,
                2 to tue,
                3 to emptyList(),
                4 to emptyList(),
                5 to emptyList(),
                6 to emptyList(),
                7 to emptyList()
            ),
            notesCount = 5,
            materialsCount = 3,
            examsCount = 4
        )
        assertEquals(4, report.totalLessons)
        assertEquals(2, report.studyDaysCount)
        assertEquals(5, report.freeDaysCount)
        assertEquals(3, report.labsCount)
        assertEquals(1, report.lecturesCount)
        assertEquals("АиСД", report.topSubjects.first().name)
        assertEquals("4 корпус", report.topBuildings.first().label)
        assertEquals(2, report.buildingTransitionsCount) // 4->5 and 5->4 on Monday
        assertEquals(1, report.windowsCount) // 12:00 -> 13:35 (95 min window)
        assertEquals(2, report.earlyMorningCount)
        assertEquals("Понедельник", report.hardestDayName)
        assertEquals("Хмелёв А. В.", report.topTeacherName)
        assertEquals("Король лабораторок", report.archetype.title)
        assertTrue(report.totalHours > 5.5f)
    }

    @Test
    fun handlesEmptyScheduleGracefully() {
        val report = StudyWrappedAnalytics.buildReportFromDailyOccurrences(
            period = WrappedPeriod.WEEK,
            targetLabel = "510902",
            subgroup = 0,
            periodRangeLabel = "01.01 — 07.01",
            dailyOccurrences = (1..7).map { it to emptyList() }
        )
        assertEquals(0, report.totalLessons)
        assertEquals("Мастер отдыха", report.archetype.title)
    }
}
