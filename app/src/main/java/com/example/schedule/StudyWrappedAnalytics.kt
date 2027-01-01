package com.example.schedule

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class WrappedPeriod(val label: String, val badge: String) {
    WEEK("Эта неделя", "НЕДЕЛЯ"),
    SEMESTER("Семестр", "СЕМЕСТР")
}

data class WrappedSubjectStat(
    val name: String,
    val count: Int,
    val hours: Float,
    val primaryType: String
)

data class WrappedBuildingStat(
    val label: String,
    val count: Int,
    val sharePercent: Int
)

data class WrappedArchetype(
    val title: String,
    val subtitle: String,
    val badge: String
)

data class StudyWrappedReport(
    val period: WrappedPeriod,
    val targetLabel: String,
    val subgroup: Int,
    val periodRangeLabel: String,
    val totalLessons: Int,
    val totalMinutes: Int,
    val totalHours: Float,
    val studyDaysCount: Int,
    val freeDaysCount: Int,
    val lecturesCount: Int,
    val practicesCount: Int,
    val labsCount: Int,
    val otherCount: Int,
    val topSubjects: List<WrappedSubjectStat>,
    val topBuildings: List<WrappedBuildingStat>,
    val buildingTransitionsCount: Int,
    val hardestDayName: String,
    val hardestDayLessons: Int,
    val chillestDayName: String,
    val earlyMorningCount: Int,
    val lateEveningCount: Int,
    val windowsCount: Int,
    val earliestStartTime: String,
    val latestEndTime: String,
    val topTeacherName: String,
    val topTeacherCount: Int,
    val notesCount: Int,
    val materialsCount: Int,
    val examsCount: Int,
    val unexcusedHours: Int,
    val archetype: WrappedArchetype,
    val funEquivalent: String
)

object StudyWrappedAnalytics {

    data class LessonSlot(
        val startTime: String,
        val endTime: String,
        val subject: String,
        val lessonType: String,
        val auditory: String,
        val teacher: String,
        val dayOfWeek: Int, // 1=Mon .. 7=Sun
        val weeks: List<Int>,
        val subgroup: Int,
        val dateLesson: String? = null,
        val startLessonDate: String? = null,
        val endLessonDate: String? = null,
        val isAnnouncement: Boolean = false
    )

    private val DAY_NAMES_RU = listOf(
        "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"
    )

    fun extractBuildingLabel(rawAuditory: String, subject: String = ""): String {
        val raw = rawAuditory.trim()
        if (raw.isBlank()) {
            return if (subject.contains("Физ", ignoreCase = true)) "Спортзал" else ""
        }
        val low = raw.lowercase()
        if (low.contains("спорт") || low.contains("зал") || low.contains("манеж") || low.contains("стадион") || low.contains("бассейн")) {
            return "Спортзал"
        }
        // Matches patterns like "209-4 к.", "315-5к", "102-1 корп.", "401-2"
        val dashMatch = Regex("-\\s*(\\d+)\\s*(?:к\\.?|корп\\.?)?", RegexOption.IGNORE_CASE).find(raw)
        if (dashMatch != null) {
            val num = dashMatch.groupValues[1]
            return "$num корпус"
        }
        val corpMatch = Regex("(\\d+)\\s*(?:к\\.|корп)", RegexOption.IGNORE_CASE).find(raw)
        if (corpMatch != null) {
            return "${corpMatch.groupValues[1]} корпус"
        }
        return ""
    }

    fun parseTimeMinutes(t: String?): Int? {
        val clean = t?.trim().orEmpty()
        val parts = clean.split(":")
        if (parts.size < 2) return null
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun classifyTypeBucket(rawType: String): String {
        val t = rawType.trim().uppercase()
        return when {
            t.contains("ЛК") || t.contains("ЛЕКЦ") -> "ЛК"
            t.contains("ПЗ") || t.contains("ПРАКТ") -> "ПЗ"
            t.contains("ЛР") || t.contains("ЛАБ") -> "ЛР"
            else -> "ДР"
        }
    }

    fun computeArchetype(
        totalLessons: Int,
        labsCount: Int,
        lecturesCount: Int,
        earlyMorningCount: Int,
        lateEveningCount: Int,
        studyDaysCount: Int,
        buildingTransitionsCount: Int,
        examsCount: Int
    ): WrappedArchetype {
        if (totalLessons == 0) {
            return WrappedArchetype(
                title = "Мастер отдыха",
                subtitle = "Пар в этом периоде не нашлось — идеальное время восстановиться",
                badge = "ЧИЛЛ"
            )
        }
        val labShare = labsCount.toFloat() / totalLessons
        val lecShare = lecturesCount.toFloat() / totalLessons
        val earlyShare = if (studyDaysCount > 0) earlyMorningCount.toFloat() / studyDaysCount else 0f
        val lateShare = lateEveningCount.toFloat() / totalLessons

        return when {
            labShare >= 0.34f -> WrappedArchetype(
                title = "Король лабораторок",
                subtitle = "Больше трети пар — ЛР. Код, отчёты и очереди на защиту — твоя стихия",
                badge = "ЛР-ПРОФИ"
            )
            buildingTransitionsCount >= 10 -> WrappedArchetype(
                title = "Марафонец корпусов",
                subtitle = "$buildingTransitionsCount перебежек между корпусами БГУИР — кардио лучше зала",
                badge = "СПРИНТЕР"
            )
            earlyShare >= 0.45f -> WrappedArchetype(
                title = "Герой первой пары",
                subtitle = "Ранние подъёмы к 09:00 стали образом жизни",
                badge = "ЖАВОРОНОК"
            )
            lateShare >= 0.22f -> WrappedArchetype(
                title = "Вечерний стратег",
                subtitle = "Самые жаркие пары начинаются, когда другие уже дома",
                badge = "СОВА"
            )
            lecShare >= 0.48f -> WrappedArchetype(
                title = "Хранитель конспектов",
                subtitle = "Почти половина расписания — лекции. Терпение стального уровня",
                badge = "ТЕОРЕТИК"
            )
            examsCount >= 4 -> WrappedArchetype(
                title = "Боец сессии",
                subtitle = "Плотный график и $examsCount экзаменов впереди — всё по плечу",
                badge = "СЕССИЯ"
            )
            else -> WrappedArchetype(
                title = "Мастер баланса",
                subtitle = "Гармоничный ритм из лекций, практик и лабораторных",
                badge = "БАЛАНС"
            )
        }
    }

    fun buildReportFromDailyOccurrences(
        period: WrappedPeriod,
        targetLabel: String,
        subgroup: Int,
        periodRangeLabel: String,
        dailyOccurrences: List<Pair<Int, List<LessonSlot>>>, // list of (dayOfWeek 1..7, lessons on that concrete day)
        notesCount: Int = 0,
        materialsCount: Int = 0,
        examsCount: Int = 0,
        unexcusedHours: Int = 0
    ): StudyWrappedReport {
        var totalLessons = 0
        var totalMinutes = 0
        var studyDays = 0
        var freeDays = 0
        var lectures = 0
        var practices = 0
        var labs = 0
        var other = 0
        var buildingTransitions = 0
        var earlyMornings = 0
        var lateEvenings = 0
        var windowsCount = 0
        var earliestMin = Int.MAX_VALUE
        var earliestStr = "—"
        var latestMin = -1
        var latestStr = "—"

        val subjectCounts = HashMap<String, Int>()
        val subjectMinutes = HashMap<String, Int>()
        val subjectTypeCounts = HashMap<String, HashMap<String, Int>>()
        val buildingCounts = HashMap<String, Int>()
        val teacherCounts = HashMap<String, Int>()
        val dayLessonTotals = IntArray(8)
        val dayOccurrences = IntArray(8)

        for ((dow, rawDayLessons) in dailyOccurrences) {
            if (dow in 1..7) dayOccurrences[dow]++
            val dayLessons = rawDayLessons
                .filter { !it.isAnnouncement }
                .sortedBy { parseTimeMinutes(it.startTime) ?: 9999 }

            if (dayLessons.isEmpty()) {
                freeDays++
                continue
            }
            studyDays++
            if (dow in 1..7) dayLessonTotals[dow] += dayLessons.size

            val firstStart = parseTimeMinutes(dayLessons.first().startTime)
            if (firstStart != null && firstStart <= 9 * 60 + 10) {
                earlyMornings++
            }

            var prevBuilding = ""
            var prevEndMin: Int? = null

            for (lesson in dayLessons) {
                totalLessons++
                val sMin = parseTimeMinutes(lesson.startTime)
                val eMin = parseTimeMinutes(lesson.endTime)
                val dur = if (sMin != null && eMin != null && eMin > sMin) (eMin - sMin).coerceIn(30, 240) else 85
                totalMinutes += dur

                if (sMin != null && sMin < earliestMin) {
                    earliestMin = sMin
                    earliestStr = lesson.startTime
                }
                if (eMin != null && eMin > latestMin) {
                    latestMin = eMin
                    latestStr = lesson.endTime
                }
                if (sMin != null && sMin >= 17 * 60) {
                    lateEvenings++
                }
                if (prevEndMin != null && sMin != null && sMin - prevEndMin >= 45) {
                    windowsCount++
                }
                prevEndMin = eMin

                val bucket = classifyTypeBucket(lesson.lessonType)
                when (bucket) {
                    "ЛК" -> lectures++
                    "ПЗ" -> practices++
                    "ЛР" -> labs++
                    else -> other++
                }

                val subj = lesson.subject.trim().ifBlank { "Занятие" }
                subjectCounts[subj] = (subjectCounts[subj] ?: 0) + 1
                subjectMinutes[subj] = (subjectMinutes[subj] ?: 0) + dur
                val tMap = subjectTypeCounts.getOrPut(subj) { HashMap() }
                tMap[bucket] = (tMap[bucket] ?: 0) + 1

                val bld = extractBuildingLabel(lesson.auditory, subj)
                if (bld.isNotBlank()) {
                    buildingCounts[bld] = (buildingCounts[bld] ?: 0) + 1
                    if (prevBuilding.isNotBlank() && prevBuilding != bld && prevBuilding != "Спортзал" && bld != "Спортзал") {
                        buildingTransitions++
                    }
                    prevBuilding = bld
                }

                val teacher = lesson.teacher.trim()
                if (teacher.isNotBlank() && !teacher.equals("Не указан", ignoreCase = true)) {
                    teacherCounts[teacher] = (teacherCounts[teacher] ?: 0) + 1
                }
            }
        }

        val topSubjects = subjectCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { subjectMinutes[it.key] ?: 0 }.thenByDescending { it.value })
            .take(3)
            .map { (name, cnt) ->
                val domType = subjectTypeCounts[name]?.maxByOrNull { it.value }?.key ?: "ЛК"
                WrappedSubjectStat(
                    name = name,
                    count = cnt,
                    hours = (subjectMinutes[name] ?: (cnt * 85)) / 60f,
                    primaryType = domType
                )
            }

        val totalBuildingHits = buildingCounts.values.sum().coerceAtLeast(1)
        val topBuildings = buildingCounts.entries
            .sortedByDescending { it.value }
            .take(3)
            .map { (bld, cnt) ->
                WrappedBuildingStat(
                    label = bld,
                    count = cnt,
                    sharePercent = ((cnt * 100f) / totalBuildingHits).roundToInt().coerceIn(1, 100)
                )
            }

        var hardestDow = 1
        var hardestScore = -1f
        var chillestDow = 6
        var chillestScore = Float.MAX_VALUE
        for (dow in 1..6) {
            if (dayOccurrences[dow] == 0) continue
            val avg = dayLessonTotals[dow].toFloat() / dayOccurrences[dow]
            if (avg > hardestScore) {
                hardestScore = avg
                hardestDow = dow
            }
            if (avg < chillestScore) {
                chillestScore = avg
                chillestDow = dow
            }
        }

        val topTeacherEntry = teacherCounts.maxByOrNull { it.value }
        val totalHours = totalMinutes / 60f
        val archetype = computeArchetype(
            totalLessons = totalLessons,
            labsCount = labs,
            lecturesCount = lectures,
            earlyMorningCount = earlyMornings,
            lateEveningCount = lateEvenings,
            studyDaysCount = studyDays,
            buildingTransitionsCount = buildingTransitions,
            examsCount = examsCount
        )

        val movies = (totalHours / 2f).roundToInt().coerceAtLeast(1)
        val fullDays = totalHours / 24f
        val funEquivalent = when {
            totalLessons == 0 -> "Свобода — 0 часов на парах"
            totalHours >= 48f -> "≈ ${String.format(Locale.US, "%.1f", fullDays)} суток нон-стоп или $movies фильмов"
            else -> "≈ $movies полнометражных фильмов подряд"
        }

        return StudyWrappedReport(
            period = period,
            targetLabel = targetLabel,
            subgroup = subgroup,
            periodRangeLabel = periodRangeLabel,
            totalLessons = totalLessons,
            totalMinutes = totalMinutes,
            totalHours = totalHours,
            studyDaysCount = studyDays,
            freeDaysCount = freeDays,
            lecturesCount = lectures,
            practicesCount = practices,
            labsCount = labs,
            otherCount = other,
            topSubjects = topSubjects,
            topBuildings = topBuildings,
            buildingTransitionsCount = buildingTransitions,
            hardestDayName = DAY_NAMES_RU.getOrElse(hardestDow - 1) { "Понедельник" },
            hardestDayLessons = if (hardestScore > 0f) hardestScore.roundToInt().coerceAtLeast(1) else 0,
            chillestDayName = DAY_NAMES_RU.getOrElse(chillestDow - 1) { "Суббота" },
            earlyMorningCount = earlyMornings,
            lateEveningCount = lateEvenings,
            windowsCount = windowsCount,
            earliestStartTime = earliestStr,
            latestEndTime = latestStr,
            topTeacherName = topTeacherEntry?.key ?: "—",
            topTeacherCount = topTeacherEntry?.value ?: 0,
            notesCount = notesCount,
            materialsCount = materialsCount,
            examsCount = examsCount,
            unexcusedHours = unexcusedHours,
            archetype = archetype,
            funEquivalent = funEquivalent
        )
    }

    suspend fun generateForCurrentStudent(
        context: Context,
        period: WrappedPeriod
    ): StudyWrappedReport = withContext(Dispatchers.IO) {
        BsuirApi.initCache(context)
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val groupPrefs = context.getSharedPreferences("group_prefs", Context.MODE_PRIVATE)
        val profilePrefs = context.getSharedPreferences("profile_prefs", Context.MODE_PRIVATE)

        val target = prefs.getString("selectedGroup", null)
            ?.takeIf { it.isNotBlank() && it != "114001" }
            ?: prefs.getString("login_group", null)?.takeIf { it.isNotBlank() }
            ?: "510902"
        val subgroup = groupPrefs.getInt("subgroup", 0)

        val resp = if (target.any { it.isLetter() }) {
            BsuirApi.getCachedEmployeeSchedule(target) ?: BsuirApi.getEmployeeSchedule(target)
        } else {
            BsuirApi.getCachedGroupSchedule(target) ?: BsuirApi.getGroupSchedule(target)
        }

        val schedules = (if (!resp?.schedules.isNullOrEmpty()) resp?.schedules else resp?.nextSchedules) ?: emptyMap()
        val examsCount = resp?.exams?.count {
            val t = it.lessonTypeAbbrev.orEmpty()
            t.contains("Экз", ignoreCase = true) || t.contains("Зач", ignoreCase = true)
        } ?: 0

        // Map schedule into unified LessonSlots
        val allSlots = mutableListOf<LessonSlot>()
        if (schedules.isNotEmpty()) {
            schedules.forEach { (dayName, list) ->
                val dow = DAY_NAMES_RU.indexOfFirst { it.equals(dayName.trim(), ignoreCase = true) } + 1
                if (dow !in 1..7) return@forEach
                list.forEach { bl ->
                    val emp = bl.employees?.firstOrNull()
                    val tName = if (emp != null) {
                        val fn = emp.firstName?.firstOrNull()?.let { "$it." } ?: ""
                        val mn = emp.middleName?.firstOrNull()?.let { "$it." } ?: ""
                        "${emp.lastName.orEmpty()} $fn $mn".trim()
                    } else ""
                    val subj = bl.subject?.takeIf { it.isNotBlank() } ?: bl.subjectFullName.orEmpty()
                    allSlots.add(
                        LessonSlot(
                            startTime = bl.startLessonTime.orEmpty(),
                            endTime = bl.endLessonTime.orEmpty(),
                            subject = subj,
                            lessonType = bl.lessonTypeAbbrev.orEmpty(),
                            auditory = bl.auditories?.firstOrNull().orEmpty(),
                            teacher = tName,
                            dayOfWeek = dow,
                            weeks = bl.weekNumber ?: listOf(1, 2, 3, 4),
                            subgroup = bl.numSubgroup ?: 0,
                            dateLesson = bl.dateLesson,
                            startLessonDate = bl.startLessonDate,
                            endLessonDate = bl.endLessonDate,
                            isAnnouncement = bl.announcement == true
                        )
                    )
                }
            }
        } else {
            val dm = DataManager(context)
            val fallback = dm.getLessonsForTarget(target).ifEmpty { dm.getLessons() }
            fallback.forEach { l ->
                allSlots.add(
                    LessonSlot(
                        startTime = l.startTime,
                        endTime = l.endTime,
                        subject = l.title,
                        lessonType = l.lessonType,
                        auditory = l.auditory,
                        teacher = l.teacherName,
                        dayOfWeek = l.dayOfWeek,
                        weeks = l.weeks,
                        subgroup = l.subgroup,
                        dateLesson = l.dateLesson,
                        startLessonDate = l.startLessonDate,
                        endLessonDate = l.endLessonDate,
                        isAnnouncement = l.isAnnouncement
                    )
                )
            }
        }

        // Load ended-lesson rules from PR #7 so ended subjects are respected accurately!
        val endedRules: List<EndedLessonRule> = runCatching {
            val raw = prefs.getString("ended_lesson_rules_json", null)
            if (raw.isNullOrBlank()) emptyList()
            else {
                val type = object : TypeToken<List<EndedLessonRule>>() {}.type
                Gson().fromJson<List<EndedLessonRule>>(raw, type) ?: emptyList()
            }
        }.getOrDefault(emptyList())

        fun isEndedOnDate(slot: LessonSlot, dateYmd: Int): Boolean {
            val bucket = classifyTypeBucket(slot.lessonType)
            if (bucket !in listOf("ЛК", "ПЗ", "ЛР")) return false
            return endedRules.any { rule ->
                rule.target.equals(target.trim(), ignoreCase = true) &&
                    rule.subject.equals(slot.subject.trim(), ignoreCase = true) &&
                    rule.lessonType.equals(bucket, ignoreCase = true) &&
                    (rule.subgroup == 0 || slot.subgroup == 0 || rule.subgroup == slot.subgroup) &&
                    dateYmd >= rule.fromDateYmd
            }
        }

        val todayCal = Calendar.getInstance()
        val sdfFull = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
        val sdfShort = SimpleDateFormat("dd.MM", Locale.getDefault())

        // Compute concrete calendar range
        val dayIndices: List<Int>
        val rangeLabel: String
        if (period == WrappedPeriod.WEEK) {
            val todayDow = ((todayCal.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1 // 1=Mon..7=Sun
            val mondayOffset = -(todayDow - 1)
            dayIndices = (0..6).map { 7 + mondayOffset + it }
            val startCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, mondayOffset) }
            val endCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, mondayOffset + 6) }
            rangeLabel = "${sdfShort.format(startCal.time)} — ${sdfShort.format(endCal.time)}"
        } else {
            // Semester range: parse resp.startDate..resp.endDate or fall back to 16 weeks (112 days) around current term
            val parsedStart = runCatching { resp?.startDate?.let { sdfFull.parse(it) } }.getOrNull()
            val parsedEnd = runCatching { resp?.endDate?.let { sdfFull.parse(it) } }.getOrNull()
            val startCal = Calendar.getInstance()
            val endCal = Calendar.getInstance()
            if (parsedStart != null && parsedEnd != null && parsedEnd.time > parsedStart.time) {
                startCal.time = parsedStart
                endCal.time = parsedEnd
            } else {
                startCal.add(Calendar.DAY_OF_MONTH, -56)
                endCal.add(Calendar.DAY_OF_MONTH, 55)
            }
            val startDayOffset = ((startCal.timeInMillis - todayCal.timeInMillis) / 86_400_000L).toInt().coerceIn(-180, 180)
            val totalDays = (((endCal.timeInMillis - startCal.timeInMillis) / 86_400_000L).toInt() + 1).coerceIn(7, 150)
            dayIndices = (0 until totalDays).map { 7 + startDayOffset + it }
            rangeLabel = "${sdfShort.format(startCal.time)} — ${sdfShort.format(endCal.time)}"
        }

        val dailyOccurrences = dayIndices.map { idx ->
            val offset = idx - 7
            val (dow, weekNum) = getBsuirWeekForCalendarDay(idx)
            val dayCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            val dateStr = "%02d.%02d.%04d".format(
                dayCal.get(Calendar.DAY_OF_MONTH),
                dayCal.get(Calendar.MONTH) + 1,
                dayCal.get(Calendar.YEAR)
            )
            val dateYmd = dayCal.get(Calendar.YEAR) * 10000 +
                (dayCal.get(Calendar.MONTH) + 1) * 100 +
                dayCal.get(Calendar.DAY_OF_MONTH)

            val activeForDay = allSlots.filter { slot ->
                slot.dayOfWeek == dow &&
                    (slot.weeks.isEmpty() || slot.weeks.contains(weekNum)) &&
                    (subgroup == 0 || slot.subgroup == 0 || slot.subgroup == subgroup) &&
                    isLessonActiveOnDate(slot.dateLesson, slot.startLessonDate, slot.endLessonDate, dateStr) &&
                    !isEndedOnDate(slot, dateYmd)
            }.distinctBy { "${it.startTime}|${it.endTime}|${it.subject}|${it.lessonType}|${it.subgroup}" }

            dow to activeForDay
        }

        // Count notes & materials
        val notesCount = runCatching {
            val notesPrefs = context.getSharedPreferences("notes_prefs", Context.MODE_PRIVATE)
            val raw = notesPrefs.getString("notes_list", null)
            if (raw.isNullOrBlank()) 0
            else {
                val type = object : TypeToken<List<Note>>() {}.type
                (Gson().fromJson<List<Note>>(raw, type) ?: emptyList()).size
            }
        }.getOrDefault(0)

        val materialsCount = runCatching {
            val matPrefs = context.getSharedPreferences("subject_materials_prefs", Context.MODE_PRIVATE)
            val raw = matPrefs.getString("materials_json_v1", null)
            if (raw.isNullOrBlank()) 0 else org.json.JSONArray(raw).length()
        }.getOrDefault(0)

        val unexcusedHours = profilePrefs.getInt("cached_unexcused_hours", 0)

        val targetDisplay = resp?.employeeDto?.let {
            "${it.lastName.orEmpty()} ${it.firstName?.firstOrNull() ?: ""}.".trim()
        }?.takeIf { it.isNotBlank() } ?: target

        buildReportFromDailyOccurrences(
            period = period,
            targetLabel = targetDisplay,
            subgroup = subgroup,
            periodRangeLabel = rangeLabel,
            dailyOccurrences = dailyOccurrences,
            notesCount = notesCount,
            materialsCount = materialsCount,
            examsCount = examsCount,
            unexcusedHours = unexcusedHours
        )
    }

    /**
     * Renders a crisp 1080x1350 (4:5) high-resolution Spotify-Wrapped-style shareable PNG poster.
     */
    fun renderSharePosterBitmap(context: Context, report: StudyWrappedReport, accentArgb: Int): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // Rich dark gradient canvas + glowing color blobs
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF0A0D16.toInt(), 0xFF14182B.toInt(), 0xFF0C121D.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val glow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.85f, h * 0.14f, 460f,
                intArrayOf((0x66 shl 24) or (accentArgb and 0xFFFFFF), 0x00000000),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(w * 0.85f, h * 0.14f, 460f, glow1)

        val glow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.15f, h * 0.88f, 480f,
                intArrayOf(0x557E22CE, 0x00000000),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(w * 0.15f, h * 0.88f, 480f, glow2)

        val boldTf = CustomFontManager.resolveAndroidTypeface(context, bold = true)
        val regTf = CustomFontManager.resolveAndroidTypeface(context, bold = false)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTf
            color = 0xFFFFFFFF.toInt()
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regTf
            color = 0xFFA7B0C6.toInt()
        }
        val accentPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTf
            color = accentArgb
        }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1AFFFFFF }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0x26FFFFFF
        }

        val pad = 64f
        var y = 104f

        // Header brand pill
        accentPaint.textSize = 30f
        c.drawText("IIS БГУИР · WRAPPED · ${report.period.badge}", pad, y, accentPaint)
        y += 52f
        mutedPaint.textSize = 30f
        val subTxt = buildString {
            append("Группа ${report.targetLabel}")
            if (report.subgroup != 0) append(" · ${report.subgroup} подгр.")
            append(" · ${report.periodRangeLabel}")
        }
        c.drawText(subTxt, pad, y, mutedPaint)

        // Hero Archetype + Big Hours
        y += 96f
        titlePaint.textSize = 72f
        val drawnArch = TextUtils.ellipsize(report.archetype.title, titlePaint, w - pad * 2f, TextUtils.TruncateAt.END).toString()
        c.drawText(drawnArch, pad, y, titlePaint)
        y += 46f
        mutedPaint.textSize = 28f
        val drawnSub = TextUtils.ellipsize(report.archetype.subtitle, mutedPaint, w - pad * 2f, TextUtils.TruncateAt.END).toString()
        c.drawText(drawnSub, pad, y, mutedPaint)

        // 2-col hero Bento stats
        y += 54f
        val gap = 24f
        val halfW = (w - pad * 2f - gap) / 2f
        val boxH = 190f

        fun drawStatBox(left: Float, top: Float, width: Float, height: Float, label: String, value: String, sub: String, valColor: Int) {
            val r = RectF(left, top, left + width, top + height)
            c.drawRoundRect(r, 34f, 34f, cardFill)
            c.drawRoundRect(r, 34f, 34f, cardStroke)
            mutedPaint.textSize = 25f
            c.drawText(label, left + 30f, top + 52f, mutedPaint)
            titlePaint.textSize = 62f
            titlePaint.color = valColor
            val vFit = TextUtils.ellipsize(value, titlePaint, width - 56f, TextUtils.TruncateAt.END).toString()
            c.drawText(vFit, left + 30f, top + 124f, titlePaint)
            titlePaint.color = 0xFFFFFFFF.toInt()
            mutedPaint.textSize = 23f
            val sFit = TextUtils.ellipsize(sub, mutedPaint, width - 56f, TextUtils.TruncateAt.END).toString()
            c.drawText(sFit, left + 30f, top + 164f, mutedPaint)
        }

        val hoursStr = "${report.totalHours.roundToInt()} ч"
        drawStatBox(pad, y, halfW, boxH, "НА ПАРАХ", hoursStr, "${report.totalLessons} пар · ${report.studyDaysCount} учебн. дн.", 0xFF4ADE80.toInt())
        val topBld = report.topBuildings.firstOrNull()
        drawStatBox(
            pad + halfW + gap, y, halfW, boxH,
            "ВТОРОЙ ДОМ",
            topBld?.label ?: "—",
            if (topBld != null) "${topBld.sharePercent}% времени · перебежек: ${report.buildingTransitionsCount}" else "Нет данных",
            0xFF64D2FF.toInt()
        )
        y += boxH + gap

        // Top Subjects Card
        val subjBoxH = 290f
        val subjRect = RectF(pad, y, w - pad, y + subjBoxH)
        c.drawRoundRect(subjRect, 34f, 34f, cardFill)
        c.drawRoundRect(subjRect, 34f, 34f, cardStroke)
        mutedPaint.textSize = 25f
        c.drawText("ГЛАВНЫЕ ПРЕДМЕТЫ", pad + 32f, y + 52f, mutedPaint)

        val barColors = listOf(0xFF4ADE80.toInt(), 0xFFC084FC.toInt(), 0xFFFB923C.toInt())
        val maxSubjCount = report.topSubjects.firstOrNull()?.count?.coerceAtLeast(1) ?: 1
        var sy = y + 106f
        report.topSubjects.take(3).forEachIndexed { i, st ->
            titlePaint.textSize = 33f
            val label = "${i + 1}. ${st.name}"
            val fitName = TextUtils.ellipsize(label, titlePaint, w - pad * 2f - 240f, TextUtils.TruncateAt.END).toString()
            c.drawText(fitName, pad + 32f, sy, titlePaint)
            mutedPaint.textSize = 26f
            val rightTxt = "${st.count} пар · ${st.hours.roundToInt()} ч"
            val rw = mutedPaint.measureText(rightTxt)
            c.drawText(rightTxt, w - pad - 32f - rw, sy, mutedPaint)
            val barLeft = pad + 32f
            val barMaxW = w - pad * 2f - 64f
            val frac = (st.count.toFloat() / maxSubjCount).coerceIn(0.12f, 1f)
            val trackP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF }
            val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColors[i % barColors.size] }
            c.drawRoundRect(RectF(barLeft, sy + 14f, barLeft + barMaxW, sy + 28f), 7f, 7f, trackP)
            c.drawRoundRect(RectF(barLeft, sy + 14f, barLeft + barMaxW * frac, sy + 28f), 7f, 7f, fillP)
            sy += 68f
        }
        y += subjBoxH + gap

        // Bottom 2-col: Rhythm + Type Split
        drawStatBox(
            pad, y, halfW, boxH,
            "САМЫЙ ЖЁСТКИЙ ДЕНЬ",
            report.hardestDayName,
            "Ранних к 09:00: ${report.earlyMorningCount} · окон: ${report.windowsCount}",
            0xFFFF6961.toInt()
        )
        drawStatBox(
            pad + halfW + gap, y, halfW, boxH,
            "ТИПЫ ЗАНЯТИЙ",
            "ЛК ${report.lecturesCount} · ПЗ ${report.practicesCount}",
            "ЛР: ${report.labsCount} · Экзаменов: ${report.examsCount}",
            0xFFC084FC.toInt()
        )
        y += boxH + 64f

        // Footer
        mutedPaint.textSize = 26f
        c.drawText(report.funEquivalent, pad, y, mutedPaint)
        val tag = "IIS BSUIR Schedule"
        accentPaint.textSize = 26f
        val tw = accentPaint.measureText(tag)
        c.drawText(tag, w - pad - tw, y, accentPaint)

        return bmp
    }

    suspend fun savePosterToGallery(context: Context, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "IIS_BSUIR_Wrapped_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/IIS_BSUIR")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                true
            } else {
                val dir = File(context.filesDir, "wrapped_posters").apply { mkdirs() }
                val file = File(dir, fileName)
                file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                true
            }
        }.getOrDefault(false)
    }

    suspend fun sharePoster(context: Context, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "wrapped_posters").apply { mkdirs() }
        val outFile = File(dir, "iis_bsuir_wrapped_share.png")
        outFile.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Мой учебный Wrapped в ИИС БГУИР")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(Intent.createChooser(intent, "Поделиться итогами Wrapped"))
        }
    }
}
