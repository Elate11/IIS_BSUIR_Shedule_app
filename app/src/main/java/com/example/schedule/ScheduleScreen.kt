@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.example.schedule

import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Request

import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.padding
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import coil.compose.SubcomposeAsyncImageContent
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import androidx.compose.foundation.horizontalScroll
import dev.chrisbanes.haze.haze
import androidx.compose.ui.window.Dialog
import dev.chrisbanes.haze.hazeChild
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateColor
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.animateColor
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONObject
import java.io.IOException

import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldDefaults
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import coil.request.ImageRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.content.Intent
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.combinedClickable


private fun isExamOrConsultation(lesson: Lesson): Boolean {
    val t = lesson.lessonType
    return t.contains("Экзамен", ignoreCase = true) ||
        t.contains("Консультац", ignoreCase = true) ||
        t.contains("Зачет", ignoreCase = true) ||
        t.contains("Зачёт", ignoreCase = true)
}

private fun lessonStartTimeMinutes(t: String): Int {
    val parts = t.trim().split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: 99
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 99
    return h * 60 + m
}

private fun applyActiveStateForToday(lesson: Lesson, nowTotalSeconds: Int): Lesson {
    if (isExamOrConsultation(lesson)) return lesson.copy(isActive = false, progress = null)
    return try {
        val sParts = lesson.startTime.split(":").map { it.trim().toInt() }
        val eParts = lesson.endTime.split(":").map { it.trim().toInt() }
        val sSec = (sParts[0] * 60 + sParts[1]) * 60
        val eSec = (eParts[0] * 60 + eParts[1]) * 60
        val durSec = (eSec - sSec).coerceAtLeast(60)
        if (nowTotalSeconds in sSec until eSec) {
            val prog = ((nowTotalSeconds - sSec).toFloat() / durSec.toFloat()).coerceIn(0f, 1f)
            lesson.copy(isActive = true, progress = prog)
        } else if (nowTotalSeconds >= eSec) {
            lesson.copy(isActive = false, progress = 1f)
        } else {
            lesson.copy(isActive = false, progress = null)
        }
    } catch (e: Exception) {
        lesson.copy(isActive = false, progress = null)
    }
}

private fun buildLessonsForDay(
    lessons: List<Lesson>,
    sessionExams: List<Lesson>,
    selectedSubgroup: Int,
    dayOfWeek: Int,
    weekNum: Int,
    dateFormatted: String
): List<Lesson> {
    val candidateLessons = lessons.filter {
        (it.subgroup == 0 || it.subgroup == selectedSubgroup || selectedSubgroup == 0) &&
            it.dayOfWeek == dayOfWeek &&
            (it.weeks.isEmpty() || it.weeks.contains(weekNum)) &&
            (it.isAnnouncement || isLessonActiveOnDate(it.dateLesson, it.startLessonDate, it.endLessonDate, dateFormatted))
    }

    val examLessonsForDate = sessionExams.filter { exam ->
        (exam.subgroup == 0 || exam.subgroup == selectedSubgroup || selectedSubgroup == 0) &&
            !exam.dateLesson.isNullOrBlank() &&
            isLessonActiveOnDate(exam.dateLesson, null, null, dateFormatted)
    }

    return (candidateLessons + examLessonsForDate).distinctBy {
        "${it.startTime}|${it.endTime}|${it.title}|${it.lessonType}|${it.subgroup}|${it.auditory}|${it.note.orEmpty()}|${it.isAnnouncement}"
    }.sortedBy {
        lessonStartTimeMinutes(it.startTime)
    }
}

private sealed class WeeklyScheduleRow(open val dayIdx: Int) {
    data class WeekHeader(override val dayIdx: Int, val weekNum: Int) : WeeklyScheduleRow(dayIdx)
    data class DayHeader(
        override val dayIdx: Int,
        val dateFormatted: String,
        val headerTitle: String,
        val isToday: Boolean
    ) : WeeklyScheduleRow(dayIdx)
    data class LessonRow(
        override val dayIdx: Int,
        val dateFormatted: String,
        val lesson: Lesson
    ) : WeeklyScheduleRow(dayIdx)
    data class EmptyDay(override val dayIdx: Int) : WeeklyScheduleRow(dayIdx)
}

private sealed class FullWeeklyRow(open val weekNum: Int, open val dayOfWeek: Int) {
    data class WeekHeader(override val weekNum: Int, override val dayOfWeek: Int) : FullWeeklyRow(weekNum, dayOfWeek)
    data class DayHeader(
        override val weekNum: Int,
        override val dayOfWeek: Int,
        val dayTitle: String,
        val isTodayDay: Boolean
    ) : FullWeeklyRow(weekNum, dayOfWeek)
    data class LessonRow(
        override val weekNum: Int,
        override val dayOfWeek: Int,
        val lesson: Lesson,
        val isTodayDay: Boolean
    ) : FullWeeklyRow(weekNum, dayOfWeek)
}

private fun getBsuirWeekForDateString(dateStr: String?): Int? {
    val clean = dateStr?.trim()?.take(10) ?: return null
    val parts = clean.split('.')
    if (parts.size != 3) return null
    val d = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val y = parts[2].toIntOrNull() ?: return null
    return try {
        val cal = java.util.Calendar.getInstance().apply {
            set(y, m - 1, d, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        var dow = cal.get(java.util.Calendar.DAY_OF_WEEK) - 1
        if (dow == 0) dow = 7
        val sep1Year = if (m - 1 < java.util.Calendar.AUGUST) y - 1 else y
        val sep1Cal = java.util.Calendar.getInstance().apply {
            set(sep1Year, java.util.Calendar.SEPTEMBER, 1, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        var sep1Dow = sep1Cal.get(java.util.Calendar.DAY_OF_WEEK) - 1
        if (sep1Dow == 0) sep1Dow = 7
        sep1Cal.add(java.util.Calendar.DAY_OF_MONTH, -(sep1Dow - 1))
        val targetMonday = (cal.clone() as java.util.Calendar).apply {
            add(java.util.Calendar.DAY_OF_MONTH, -(dow - 1))
        }
        val diffWeeks = ((targetMonday.timeInMillis - sep1Cal.timeInMillis) / (7L * 24 * 60 * 60 * 1000)).toInt()
        ((diffWeeks % 4 + 4) % 4) + 1
    } catch (_: Exception) {
        null
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MinScheduleScreen(MinBg: Color, actualBg: Color, MinCardBg: Color, MinBorder: Color, MinTextPrimary: Color, MinTextSecondary: Color, MinAccent: Color, isDarkTheme: Boolean, selectedGroup: String, onGroupSelected: (String) -> Unit, selectedSubgroup: Int, onSubgroupChange: (Int) -> Unit, displayTitle: String? = null, onOpenCampusFinder: () -> Unit = {}, isActiveTab: Boolean = true, navigationBackStack: androidx.compose.runtime.snapshots.SnapshotStateList<String> = remember { mutableStateListOf() }) {
    var showScheduleSettings by remember { mutableStateOf(false) }
    var inlineTeacherData by remember { mutableStateOf<Pair<String, String>?>(null) }
    var expanded by remember { mutableStateOf(selectedGroup.isBlank()) }
    fun navigateToTarget(newTarget: String) {
        val cleanNew = newTarget.trim()
        if (cleanNew.isBlank()) return
        val current = selectedGroup.trim()
        if (current.isNotBlank() && !current.equals(cleanNew, ignoreCase = true)) {
            if (navigationBackStack.lastOrNull()?.equals(current, ignoreCase = true) != true) {
                navigationBackStack.add(current)
                if (navigationBackStack.size > 20) navigationBackStack.removeAt(0)
            }
        }
        inlineTeacherData = null
        onGroupSelected(cleanNew)
    }
    val effectiveGroup = inlineTeacherData?.first ?: selectedGroup
    val effectiveTitle = inlineTeacherData?.second ?: displayTitle

    val carouselDays = remember {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_MONTH, -7)
        val list = mutableListOf<Pair<Int, String>>()
        val weekDayNames = arrayOf("Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб")
        for (i in 0..90) {
            val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
            val w = weekDayNames[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]
            list.add(d to w)
            cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        list
    }
    
    var selectedDayIndex by remember { mutableStateOf(7) }

    
    val days = carouselDays.map { it.first }
    val weekDays = carouselDays.map { it.second }
    
    val context = androidx.compose.ui.platform.LocalContext.current
    val dataManager = remember { DataManager(context) }
    val prefs = remember { context.getSharedPreferences("group_prefs", android.content.Context.MODE_PRIVATE) }
    var groupHistory by remember {
        mutableStateOf<List<String>>(
            run {
                val orderedJson = prefs.getString("group_history_ordered", null)
                if (!orderedJson.isNullOrBlank()) {
                    try {
                        val arr = org.json.JSONArray(orderedJson)
                        (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
                    } catch (_: Exception) {
                        prefs.getStringSet("group_history", emptySet())?.toList() ?: emptyList()
                    }
                } else {
                    prefs.getStringSet("group_history", emptySet())?.toList() ?: emptyList()
                }
            }
        )
    }
    fun saveHistory(newList: List<String>) {
        val trimmed = newList.distinct().take(6)
        groupHistory = trimmed
        val arr = org.json.JSONArray()
        trimmed.forEach { arr.put(it) }
        prefs.edit()
            .putString("group_history_ordered", arr.toString())
            .putStringSet("group_history", trimmed.toSet())
            .apply()
    }
    var defaultScheduleTarget by remember {
        mutableStateOf(prefs.getString("default_schedule_target", null)?.takeIf { it.isNotBlank() })
    }
    fun toggleDefaultSchedule(target: String) {
        val next = if (defaultScheduleTarget.equals(target, ignoreCase = true)) null else target
        defaultScheduleTarget = next
        prefs.edit().apply {
            if (next == null) remove("default_schedule_target") else putString("default_schedule_target", next)
        }.apply()
    }
    val schedulePrefs = remember { context.getSharedPreferences("schedule_prefs", android.content.Context.MODE_PRIVATE) }
    var isDateRailVisible by remember { mutableStateOf(schedulePrefs.getBoolean("date_rail_visible", true)) }
    val appDisplayPrefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    var showInlineLessonProgress by remember {
        mutableStateOf(appDisplayPrefs.getBoolean("inline_lesson_progress_enabled", false))
    }
    var bubbleCardConfig by remember {
        mutableStateOf(BubbleCardPrefs.read(appDisplayPrefs))
    }
    var endedLessonRules by remember {
        mutableStateOf(loadEndedLessonRules(schedulePrefs))
    }
    var hideEndedLessonsEnabled by remember {
        mutableStateOf(appDisplayPrefs.getBoolean("hide_ended_lessons_enabled", false))
    }
    fun updateEndedLessonRules(next: List<EndedLessonRule>) {
        endedLessonRules = next
        saveEndedLessonRules(schedulePrefs, next)
    }
    DisposableEffect(schedulePrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == PREF_ENDED_LESSON_RULES) {
                endedLessonRules = loadEndedLessonRules(sp)
            }
        }
        schedulePrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { schedulePrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var weeklyScrollScheduleEnabled by remember {
        mutableStateOf(appDisplayPrefs.getBoolean("weekly_scroll_schedule_enabled", false))
    }
    var fullWeeklyScheduleEnabled by remember {
        mutableStateOf(appDisplayPrefs.getBoolean("full_weekly_schedule_enabled", false))
    }
    var accelerometerEnabled by remember {
        mutableStateOf(appDisplayPrefs.getBoolean("accelerometer_enabled", true))
    }
    DisposableEffect(appDisplayPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            when (key) {
                "inline_lesson_progress_enabled" -> {
                    showInlineLessonProgress = sp.getBoolean("inline_lesson_progress_enabled", false)
                }
                "weekly_scroll_schedule_enabled" -> {
                    weeklyScrollScheduleEnabled = sp.getBoolean("weekly_scroll_schedule_enabled", false)
                }
                "full_weekly_schedule_enabled" -> {
                    fullWeeklyScheduleEnabled = sp.getBoolean("full_weekly_schedule_enabled", false)
                }
                "accelerometer_enabled" -> {
                    accelerometerEnabled = sp.getBoolean("accelerometer_enabled", true)
                }
                "hide_ended_lessons_enabled" -> {
                    hideEndedLessonsEnabled = sp.getBoolean("hide_ended_lessons_enabled", false)
                }
                else -> {
                    if (BubbleCardPrefs.isBubblePrefKey(key)) {
                        bubbleCardConfig = BubbleCardPrefs.read(sp)
                    }
                }
            }
        }
        appDisplayPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { appDisplayPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val scheduleScrollScope = rememberCoroutineScope()
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var isScheduleRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        SubjectMaterialsStore.autoRestoreIfNeeded(context)
    }

    LaunchedEffect(isScheduleRefreshing) {
        if (isScheduleRefreshing) {
            kotlinx.coroutines.delay(2500L)
            isScheduleRefreshing = false
        }
    }
    var scheduleRefreshTrigger by remember { mutableIntStateOf(0) }
    val scheduleListState = androidx.compose.foundation.lazy.rememberLazyListState()
    var isOfflineCacheMode by remember { mutableStateOf(false) }
    var lastSyncTimeLabel by remember { mutableStateOf("") }

    // Smart scroll-direction detector to softly hide floating pills while scrolling down
    var floatingPillsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(scheduleListState) {
        var prevIndex = scheduleListState.firstVisibleItemIndex
        var prevOffset = scheduleListState.firstVisibleItemScrollOffset
        snapshotFlow { scheduleListState.firstVisibleItemIndex to scheduleListState.firstVisibleItemScrollOffset }
            .collect { (idx, off) ->
                if (idx == 0 && off < 40) {
                    floatingPillsVisible = true
                } else if (idx > prevIndex || (idx == prevIndex && off > prevOffset + 24)) {
                    floatingPillsVisible = false
                } else if (idx < prevIndex || (idx == prevIndex && off < prevOffset - 16)) {
                    floatingPillsVisible = true
                }
                prevIndex = idx
                prevOffset = off
            }
    }
    var lessons by remember(effectiveGroup, scheduleRefreshTrigger) {
        val localTarget = dataManager.getLessonsForTarget(effectiveGroup)
        mutableStateOf(localTarget)
    }
    var isScheduleLoadError by remember(effectiveGroup, scheduleRefreshTrigger) { mutableStateOf(false) }
    var isSessionMode by remember { mutableStateOf(false) }
    var sessionExams by remember(effectiveGroup) { mutableStateOf(dataManager.getExams(effectiveGroup)) }
    var sessionPeriod by remember(effectiveGroup) { mutableStateOf(dataManager.getSessionPeriod(effectiveGroup)) }

    var allGroups by remember { mutableStateOf(BsuirApi.getCachedAllGroups()) }
    var allEmployees by remember { mutableStateOf(BsuirApi.getCachedAllEmployees()) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            BsuirApi.initCache(context)
            val grps = BsuirApi.getAllGroups()
            val emps = BsuirApi.getAllEmployees()
            withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (grps.isNotEmpty()) allGroups = grps
                if (emps.isNotEmpty()) allEmployees = emps
            }
        }
    }

    val validDayIndices = remember { (0..90).toList() }
    val dayInfo = remember(selectedDayIndex) { getBsuirWeekForCalendarDay(selectedDayIndex) }
    val selectedDayOfWeek = dayInfo.first
    val currentWeek = dayInfo.second

    fun parseScheduleResponse(resp: BsuirScheduleResponse?): Pair<List<Lesson>, List<Lesson>> {
        val newLessons = mutableListOf<Lesson>()
        val schedMap = (if (!resp?.schedules.isNullOrEmpty()) resp?.schedules else resp?.nextSchedules) ?: emptyMap()
        schedMap.forEach { (dayName, dayLessons) ->
            val dn = dayName.lowercase().trim()
            val dow = if ("пон" in dn || "mon" in dn) 1
                else if ("втор" in dn || "tue" in dn) 2
                else if ("сред" in dn || "wed" in dn) 3
                else if ("чет" in dn || "thu" in dn) 4
                else if ("пят" in dn || "fri" in dn) 5
                else if ("суб" in dn || "sat" in dn) 6
                else if ("вос" in dn || "sun" in dn) 7
                else 0
            dayLessons.forEach { bl ->
                val teacher = bl.employees?.firstOrNull()
                val teacherShort = if (teacher != null) {
                    val ln = teacher.lastName ?: ""
                    val fn = teacher.firstName?.take(1)?.let { "$it." } ?: ""
                    val mn = teacher.middleName?.take(1)?.let { "$it." } ?: ""
                    "$ln $fn$mn".trim()
                } else ""
                val aud = bl.auditories?.filter { it.isNotBlank() }?.joinToString(", ") ?: ""
                val isAnn = bl.announcement == true
                val subjectTitle = bl.subject?.takeIf { it.isNotBlank() }
                    ?: bl.note?.takeIf { it.isNotBlank() }
                    ?: bl.subjectFullName?.takeIf { it.isNotBlank() }
                    ?: if (isAnn) "Объявление" else "Занятие"
                val lType = bl.lessonTypeAbbrev?.takeIf { it.isNotBlank() }
                    ?: if (isAnn) "Инфо" else ""
                val parts = mutableListOf<String>()
                if (lType.isNotBlank()) parts.add(lType)
                if (teacherShort.isNotBlank()) parts.add(teacherShort)
                if (aud.isNotBlank()) parts.add(aud)
                if (!bl.note.isNullOrBlank() && subjectTitle != bl.note) {
                    parts.add(bl.note)
                }
                val detailsStr = if (parts.isNotEmpty()) parts.joinToString(" • ") else ""

                val groupsList = bl.studentGroups?.mapNotNull { it.name?.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                newLessons.add(Lesson(
                    startTime = bl.startLessonTime ?: "",
                    endTime = bl.endLessonTime ?: "",
                    title = subjectTitle,
                    details = detailsStr,
                    isActive = false,
                    progress = null,
                    subjectFullName = bl.subjectFullName ?: subjectTitle,
                    lessonType = lType,
                    teacherName = teacherShort,
                    teacherFullName = teacher?.fullName ?: teacherShort,
                    teacherPhoto = teacher?.photoLink?.ifBlank { null }
                        ?: (teacher?.id?.let { "https://iis.bsuir.by/api/v1/employees/photo/$it" } ?: ""),
                    teacherUrlId = teacher?.urlId ?: "",
                    auditory = aud,
                    subgroup = bl.numSubgroup ?: 0,
                    weeks = bl.weekNumber ?: emptyList(),
                    dayOfWeek = dow,
                    dateLesson = bl.dateLesson,
                    startLessonDate = bl.startLessonDate,
                    endLessonDate = bl.endLessonDate,
                    note = bl.note,
                    isAnnouncement = isAnn,
                    studentGroups = groupsList
                ))
            }
        }
        val parsedExams = mutableListOf<Lesson>()
        resp?.exams?.forEach { bl ->
            val teacher = bl.employees?.firstOrNull()
            val teacherShort = if (teacher != null) {
                val ln = teacher.lastName ?: ""
                val fn = teacher.firstName?.take(1)?.let { "$it." } ?: ""
                val mn = teacher.middleName?.take(1)?.let { "$it." } ?: ""
                "$ln $fn$mn".trim()
            } else ""
            val aud = bl.auditories?.filter { it.isNotBlank() }?.joinToString(", ") ?: ""
            val lType = bl.lessonTypeAbbrev?.takeIf { it.isNotBlank() } ?: "Экзамен"
            val parts = mutableListOf<String>()
            parts.add(lType)
            if (teacherShort.isNotBlank()) parts.add(teacherShort)
            if (aud.isNotBlank()) parts.add(aud)
            val detailsStr = parts.joinToString(" • ")
            val examGroups = bl.studentGroups?.mapNotNull { it.name?.trim() }?.filter { it.isNotBlank() } ?: emptyList()

            parsedExams.add(Lesson(
                startTime = bl.startLessonTime ?: "",
                endTime = bl.endLessonTime ?: "",
                title = bl.subject?.takeIf { it.isNotBlank() } ?: bl.subjectFullName ?: "Экзамен",
                details = detailsStr,
                isActive = false,
                progress = null,
                subjectFullName = bl.subjectFullName ?: "",
                lessonType = lType,
                teacherName = teacherShort,
                teacherFullName = teacher?.fullName ?: teacherShort,
                teacherPhoto = teacher?.photoLink?.ifBlank { null }
                        ?: (teacher?.id?.let { "https://iis.bsuir.by/api/v1/employees/photo/$it" } ?: ""),
                teacherUrlId = teacher?.urlId ?: "",
                auditory = aud,
                subgroup = bl.numSubgroup ?: 0,
                weeks = bl.weekNumber ?: listOf(1, 2, 3, 4),
                dayOfWeek = 0,
                dateLesson = bl.dateLesson,
                startLessonDate = bl.startLessonDate,
                endLessonDate = bl.endLessonDate,
                note = bl.note,
                studentGroups = examGroups
            ))
        }
        return newLessons to parsedExams
    }

    LaunchedEffect(effectiveGroup, scheduleRefreshTrigger) {
        isScheduleLoadError = false
        if (effectiveGroup.isBlank()) {
            lessons = emptyList()
            sessionExams = emptyList()
            sessionPeriod = "" to ""
            isOfflineCacheMode = false
            isScheduleRefreshing = false
            return@LaunchedEffect
        }
        try {
            BsuirApi.initCache(context)
            val realLoginGrp = prefs.getString("login_group", null)?.takeIf { it.isNotBlank() && it != "114001" }
            val targetGrp = if (effectiveGroup == "114001" && realLoginGrp != null) realLoginGrp else effectiveGroup
            if (targetGrp != effectiveGroup && inlineTeacherData == null) {
                onGroupSelected(targetGrp)
                return@LaunchedEffect
            }

            // 1. Instant local load from device memory (DataManager & BsuirApi disk cache)
            if (scheduleRefreshTrigger == 0) {
                val cachedTargetLessons = dataManager.getLessonsForTarget(targetGrp)
                val cachedTargetExams = dataManager.getExams(targetGrp)
                val cachedTargetPeriod = dataManager.getSessionPeriod(targetGrp)
                val diskResp = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if (effectiveGroup.any { it.isLetter() }) {
                        BsuirApi.getCachedEmployeeSchedule(effectiveGroup)
                    } else {
                        BsuirApi.getCachedGroupSchedule(effectiveGroup)
                    }
                }
                if (diskResp != null) {
                    val (diskLessons, diskExams) = parseScheduleResponse(diskResp)
                    if (diskLessons.isNotEmpty()) {
                        lessons = diskLessons
                        dataManager.saveLessonsForTarget(targetGrp, diskLessons)
                    } else if (cachedTargetLessons.isNotEmpty()) {
                        lessons = cachedTargetLessons
                    }
                    if (diskExams.isNotEmpty()) {
                        sessionExams = diskExams
                        dataManager.saveExams(targetGrp, diskExams)
                    } else {
                        sessionExams = cachedTargetExams
                    }
                    val dStart = diskResp.startExamsDate?.takeIf { it.isNotBlank() } ?: cachedTargetPeriod.first
                    val dEnd = diskResp.endExamsDate?.takeIf { it.isNotBlank() } ?: cachedTargetPeriod.second
                    sessionPeriod = dStart to dEnd
                } else {
                    if (cachedTargetLessons.isNotEmpty()) {
                        lessons = cachedTargetLessons
                    }
                    sessionExams = cachedTargetExams
                    sessionPeriod = cachedTargetPeriod
                }
            }

            // 2. Background network sync with a strict 6s timeout so the spinning indicator NEVER gets stuck
            val fetchResult = kotlinx.coroutines.withTimeoutOrNull(6000L) {
                if (effectiveGroup.any { it.isLetter() }) {
                    BsuirApi.getEmployeeScheduleWithSource(effectiveGroup)
                } else {
                    BsuirApi.getGroupScheduleWithSource(effectiveGroup)
                }
            }
            val response = fetchResult?.data
            val syncedFromNetwork = fetchResult?.fromNetwork == true

            val (newLessons, parsedExams) = parseScheduleResponse(response)

            if (response != null && syncedFromNetwork) {
                isScheduleLoadError = false
                isOfflineCacheMode = false
                lastSyncTimeLabel = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                val startEx = response.startExamsDate ?: ""
                val endEx = response.endExamsDate ?: ""
                dataManager.saveSessionPeriod(targetGrp, startEx, endEx)
                sessionPeriod = startEx to endEx

                dataManager.saveExams(targetGrp, parsedExams)
                sessionExams = parsedExams
            } else {
                isOfflineCacheMode = true
                val savedAt = context.getSharedPreferences("schedule_prefs", android.content.Context.MODE_PRIVATE)
                    .getLong("lessons_updated_at_${targetGrp.trim()}", 0L)
                if (savedAt > 0L) {
                    lastSyncTimeLabel = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(savedAt))
                }
                sessionExams = if (parsedExams.isNotEmpty()) parsedExams else dataManager.getExams(targetGrp)
                sessionPeriod = dataManager.getSessionPeriod(targetGrp)
            }

            if (newLessons.isNotEmpty()) {
                isScheduleLoadError = false
                if (syncedFromNetwork) {
                    dataManager.saveLessonsForTarget(targetGrp, newLessons)
                }
                lessons = newLessons
                // Structured background prefetch tied to this LaunchedEffect lifecycle (auto-cancels on leave/switch)
                if (syncedFromNetwork) {
                    launch(kotlinx.coroutines.Dispatchers.IO) {
                        try {
                            val teachers = newLessons.mapNotNull { it.teacherUrlId.takeIf { id -> id.isNotBlank() } }.distinct().take(12)
                            teachers.forEach { uid ->
                                BsuirApi.getOrFetchEmployeeSchedule(uid)
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
            } else if (lessons.isEmpty()) {
                val cached = dataManager.getLessonsForTarget(targetGrp)
                lessons = cached
                if (response == null && cached.isEmpty() && sessionExams.isEmpty()) {
                    isScheduleLoadError = true
                }
            }
        } catch (_: Exception) {
            if (lessons.isEmpty() && sessionExams.isEmpty()) {
                isScheduleLoadError = true
            }
        } finally {
            isScheduleRefreshing = false
        }
    }

    var currentTimeMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    // Умный таймер: тикает каждую секунду только пока реально идут пары сегодня,
    // между парами спит до следующей пары/минуты, а ночью или в выходной не тратит ресурсы.
    LaunchedEffect(lessons, selectedSubgroup, endedLessonRules, effectiveGroup) {
        var wasLiveNotifActive = LiveClassNotificationManager.isEnabled(context)
        while (true) {
            val nowMillis = System.currentTimeMillis()
            currentTimeMillis = nowMillis

            val todayInfo = getBsuirWeekForCalendarDay(7) // день = 7 это сегодня
            val todayDow = todayInfo.first
            val todayWeek = todayInfo.second
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
            val todayStr = "%02d.%02d.%04d".format(
                cal.get(java.util.Calendar.DAY_OF_MONTH),
                cal.get(java.util.Calendar.MONTH) + 1,
                cal.get(java.util.Calendar.YEAR)
            )
            val nowSec = (cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)) * 60 + cal.get(java.util.Calendar.SECOND)

            val todayLessons = lessons.filter {
                !isExamOrConsultation(it) &&
                    (it.subgroup == 0 || it.subgroup == selectedSubgroup || selectedSubgroup == 0) &&
                    it.dayOfWeek == todayDow &&
                    (it.weeks.isEmpty() || it.weeks.contains(todayWeek)) &&
                    (it.isAnnouncement || isLessonActiveOnDate(it.dateLesson, it.startLessonDate, it.endLessonDate, todayStr)) &&
                    findMatchingEndedRule(endedLessonRules, effectiveGroup, it, todayStr) == null
            }.distinctBy {
                "${it.startTime}|${it.endTime}|${it.title}|${it.lessonType}|${it.subgroup}|${it.auditory}|${it.note.orEmpty()}|${it.isAnnouncement}"
            }

            val parsedRanges = todayLessons.mapNotNull { l ->
                try {
                    val s = l.startTime.split(":").map { it.trim().toInt() }
                    val e = l.endTime.split(":").map { it.trim().toInt() }
                    (s[0] * 60 + s[1]) * 60 to (e[0] * 60 + e[1]) * 60
                } catch (_: Exception) {
                    null
                }
            }

            val liveNotifEnabled = LiveClassNotificationManager.isEnabled(context)
            if (liveNotifEnabled) {
                wasLiveNotifActive = true
                try {
                    LiveClassNotificationManager.updateLiveNotification(context, todayLessons)
                } catch (_: Exception) {}
            } else if (wasLiveNotifActive) {
                wasLiveNotifActive = false
                try {
                    LiveClassNotificationManager.cancelNotification(context)
                } catch (_: Exception) {}
            }

            if (parsedRanges.isEmpty()) {
                // Сегодня пар нет (например, воскресенье или каникулы) — спим до смены суток
                val msUntilMidnight = ((24 * 3600 - nowSec + 5) * 1000L).coerceAtLeast(60_000L)
                kotlinx.coroutines.delay(msUntilMidnight)
                continue
            }

            val hasActiveClassNow = parsedRanges.any { (s, e) -> nowSec in s until e }
            if (hasActiveClassNow) {
                kotlinx.coroutines.delay(1000L)
                continue
            }

            val nextStartSec = parsedRanges.filter { it.first > nowSec }.minOfOrNull { it.first }
            if (nextStartSec != null) {
                // До следующей пары (или до первой пары утром): не тикаем каждую секунду
                val msUntilNext = ((nextStartSec - nowSec) * 1000L).coerceAtLeast(1000L)
                val maxSleepMs = if (liveNotifEnabled) 15_000L else 60_000L
                kotlinx.coroutines.delay(minOf(msUntilNext, maxSleepMs))
            } else {
                // Все пары на сегодня уже закончились — спим до полуночи
                val msUntilMidnight = ((24 * 3600 - nowSec + 5) * 1000L).coerceAtLeast(60_000L)
                kotlinx.coroutines.delay(msUntilMidnight)
            }
        }
    }

    val filteredSessionExams = remember(sessionExams) {
        sessionExams.sortedWith(
            compareBy<Lesson> { lesson ->
                lesson.dateLesson?.let { dStr ->
                    try {
                        val parts = dStr.split(".")
                        if (parts.size == 3) {
                            "${parts[2]}${parts[1]}${parts[0]}"
                        } else dStr
                    } catch (e: Exception) { dStr }
                } ?: ""
            }.thenBy { it.startTime }
        )
    }

    val groupedExams = remember(filteredSessionExams) {
        filteredSessionExams.groupBy { it.dateLesson?.trim() ?: "Без даты" }
    }

    val selectedDateFormatted = remember(selectedDayIndex) {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_MONTH, -7 + selectedDayIndex)
        "%02d.%02d.%04d".format(
            cal.get(java.util.Calendar.DAY_OF_MONTH),
            cal.get(java.util.Calendar.MONTH) + 1,
            cal.get(java.util.Calendar.YEAR)
        )
    }

    val filteredLessons = remember(lessons, sessionExams, selectedSubgroup, selectedDayOfWeek, currentWeek, selectedDayIndex, selectedDateFormatted, currentTimeMillis, hideEndedLessonsEnabled, endedLessonRules, effectiveGroup) {
        val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
        val nowMinutes = nowCal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + nowCal.get(java.util.Calendar.MINUTE)
        val nowSeconds = nowCal.get(java.util.Calendar.SECOND)
        val nowTotalSeconds = nowMinutes * 60 + nowSeconds
        val isTodaySelected = (selectedDayIndex == 7)

        buildLessonsForDay(
            lessons = lessons,
            sessionExams = sessionExams,
            selectedSubgroup = selectedSubgroup,
            dayOfWeek = selectedDayOfWeek,
            weekNum = currentWeek,
            dateFormatted = selectedDateFormatted
        ).filter { lesson ->
            !hideEndedLessonsEnabled || findMatchingEndedRule(endedLessonRules, effectiveGroup, lesson, selectedDateFormatted) == null
        }.map { lesson ->
            if (isTodaySelected) {
                applyActiveStateForToday(lesson, nowTotalSeconds)
            } else {
                lesson.copy(isActive = false, progress = null)
            }
        }
    }

    val weeklyScheduleData = remember(lessons, sessionExams, selectedSubgroup, weeklyScrollScheduleEnabled, hideEndedLessonsEnabled, endedLessonRules, effectiveGroup) {
        if (!weeklyScrollScheduleEnabled) {
            emptyList<WeeklyScheduleRow>() to emptyMap<Int, Int>()
        } else {
            val rows = mutableListOf<WeeklyScheduleRow>()
            val dayToLazyIdx = mutableMapOf<Int, Int>()
            val baseCal = java.util.Calendar.getInstance()
            var isFirstDay = true
            var lazyIdx = 1 // 0 is the top header item in LazyColumn

            for (dayIdx in 7..90) {
                val (dow, weekNum) = getBsuirWeekForCalendarDay(dayIdx)
                if (dow == 7) continue // Skip Sundays in weekly scroll mode

                val dayCal = (baseCal.clone() as java.util.Calendar).apply {
                    add(java.util.Calendar.DAY_OF_MONTH, dayIdx - 7)
                }
                val dateStr = "%02d.%02d.%04d".format(
                    dayCal.get(java.util.Calendar.DAY_OF_MONTH),
                    dayCal.get(java.util.Calendar.MONTH) + 1,
                    dayCal.get(java.util.Calendar.YEAR)
                )

                val isNewWeek = isFirstDay || dow == 1
                if (isNewWeek) {
                    dayToLazyIdx[dayIdx] = lazyIdx
                    rows.add(WeeklyScheduleRow.WeekHeader(dayIdx = dayIdx, weekNum = weekNum))
                    lazyIdx++
                } else {
                    dayToLazyIdx[dayIdx] = lazyIdx
                }
                isFirstDay = false

                rows.add(
                    WeeklyScheduleRow.DayHeader(
                        dayIdx = dayIdx,
                        dateFormatted = dateStr,
                        headerTitle = formatExamDateHeader(dateStr),
                        isToday = (dayIdx == 7)
                    )
                )
                lazyIdx++

                val dayLessons = buildLessonsForDay(
                    lessons = lessons,
                    sessionExams = sessionExams,
                    selectedSubgroup = selectedSubgroup,
                    dayOfWeek = dow,
                    weekNum = weekNum,
                    dateFormatted = dateStr
                ).filter { l ->
                    !hideEndedLessonsEnabled || findMatchingEndedRule(endedLessonRules, effectiveGroup, l, dateStr) == null
                }
                if (dayLessons.isNotEmpty()) {
                    dayLessons.forEach { l ->
                        rows.add(WeeklyScheduleRow.LessonRow(dayIdx = dayIdx, dateFormatted = dateStr, lesson = l))
                        lazyIdx++
                    }
                } else {
                    rows.add(WeeklyScheduleRow.EmptyDay(dayIdx = dayIdx))
                    lazyIdx++
                }
            }

            // Map past days (0..6) to the first day and Sundays to the nearest valid day
            val firstTarget = dayToLazyIdx[7] ?: dayToLazyIdx[8] ?: 1
            for (pastIdx in 0..6) {
                dayToLazyIdx[pastIdx] = firstTarget
            }
            for (dayIdx in 7..90) {
                if (!dayToLazyIdx.containsKey(dayIdx)) {
                    dayToLazyIdx[dayIdx] = dayToLazyIdx[dayIdx + 1] ?: dayToLazyIdx[dayIdx - 1] ?: firstTarget
                }
            }

            rows.toList() to dayToLazyIdx.toMap()
        }
    }
    val weeklyRows = weeklyScheduleData.first
    val weeklyDayToItemIndex = weeklyScheduleData.second

    val railWeekDowToDayIndices = remember {
        val map = mutableMapOf<Pair<Int, Int>, MutableList<Int>>()
        for (idx in 0..90) {
            val (dow, weekNum) = getBsuirWeekForCalendarDay(idx)
            map.getOrPut(weekNum to dow) { mutableListOf() }.add(idx)
        }
        map.mapValues { it.value.toList() }
    }

    fun findRailDayIndexForFullWeek(weekNum: Int, dow: Int, anchorIdx: Int): Int {
        val candidates = railWeekDowToDayIndices[weekNum to dow].orEmpty()
        if (candidates.isEmpty()) return anchorIdx
        return candidates.minWithOrNull(
            compareBy<Int> { kotlin.math.abs(it - anchorIdx) }
                .thenBy { if (it >= 7) 0 else 1 }
        ) ?: anchorIdx
    }

    fun formatRailDayIndexDate(dayIdx: Int): String {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_MONTH, -7 + dayIdx)
        return "%02d.%02d.%04d".format(
            cal.get(java.util.Calendar.DAY_OF_MONTH),
            cal.get(java.util.Calendar.MONTH) + 1,
            cal.get(java.util.Calendar.YEAR)
        )
    }

    val fullWeeklyFilterAnchorIdx = if (hideEndedLessonsEnabled) selectedDayIndex else 7
    val fullWeeklyScheduleData = remember(lessons, selectedSubgroup, fullWeeklyScheduleEnabled, hideEndedLessonsEnabled, endedLessonRules, effectiveGroup, fullWeeklyFilterAnchorIdx) {
        if (!fullWeeklyScheduleEnabled) {
            emptyList<FullWeeklyRow>() to emptyMap<Pair<Int, Int>, Int>()
        } else {
            val todayInfo = getBsuirWeekForCalendarDay(7)
            val todayDow = todayInfo.first
            val todayWeek = todayInfo.second
            val dayNames = mapOf(
                1 to "Понедельник",
                2 to "Вторник",
                3 to "Среда",
                4 to "Четверг",
                5 to "Пятница",
                6 to "Суббота"
            )
            val rows = mutableListOf<FullWeeklyRow>()
            val pairToLazyIdx = mutableMapOf<Pair<Int, Int>, Int>()
            var lazyIdx = 1 // 0 is the top header item in LazyColumn

            for (weekNum in 1..4) {
                val weekHeaderIdx = lazyIdx
                var firstActiveDowInWeek: Int? = null
                val weekDayEntries = mutableListOf<Pair<Int, List<Lesson>>>()

                for (dow in 1..6) {
                    val dayDateForFilter = if (hideEndedLessonsEnabled) {
                        formatRailDayIndexDate(findRailDayIndexForFullWeek(weekNum, dow, fullWeeklyFilterAnchorIdx))
                    } else null
                    val dayLessons = lessons.filter { lesson ->
                        (lesson.subgroup == 0 || lesson.subgroup == selectedSubgroup || selectedSubgroup == 0) &&
                            lesson.dayOfWeek == dow &&
                            (if (!lesson.dateLesson.isNullOrBlank()) {
                                getBsuirWeekForDateString(lesson.dateLesson) == weekNum
                            } else {
                                lesson.weeks.isEmpty() || lesson.weeks.contains(weekNum)
                            }) &&
                            (!hideEndedLessonsEnabled || findMatchingEndedRule(endedLessonRules, effectiveGroup, lesson, dayDateForFilter) == null)
                    }.distinctBy {
                        "${it.startTime}|${it.endTime}|${it.title}|${it.lessonType}|${it.subgroup}|${it.auditory}|${it.note.orEmpty()}|${it.isAnnouncement}"
                    }.sortedBy {
                        lessonStartTimeMinutes(it.startTime)
                    }
                    if (dayLessons.isNotEmpty()) {
                        if (firstActiveDowInWeek == null) firstActiveDowInWeek = dow
                        weekDayEntries.add(dow to dayLessons)
                    }
                }

                if (weekDayEntries.isNotEmpty()) {
                    val headerDow = firstActiveDowInWeek ?: 1
                    rows.add(FullWeeklyRow.WeekHeader(weekNum = weekNum, dayOfWeek = headerDow))
                    lazyIdx++

                    weekDayEntries.forEachIndexed { idxInWeek, (dow, dayLessons) ->
                        pairToLazyIdx[weekNum to dow] = if (idxInWeek == 0) weekHeaderIdx else lazyIdx
                        val isTodayDay = (weekNum == todayWeek && dow == todayDow)
                        rows.add(
                            FullWeeklyRow.DayHeader(
                                weekNum = weekNum,
                                dayOfWeek = dow,
                                dayTitle = dayNames[dow] ?: "",
                                isTodayDay = isTodayDay
                            )
                        )
                        lazyIdx++

                        dayLessons.forEach { l ->
                            rows.add(
                                FullWeeklyRow.LessonRow(
                                    weekNum = weekNum,
                                    dayOfWeek = dow,
                                    lesson = l,
                                    isTodayDay = isTodayDay
                                )
                            )
                            lazyIdx++
                        }
                    }

                    // Fill any empty days (including Sunday) in this week to nearest day in this week
                    val presentDows = weekDayEntries.map { it.first }
                    for (dow in 1..7) {
                        if (!pairToLazyIdx.containsKey(weekNum to dow)) {
                            val nearestDow = presentDows.firstOrNull { it >= dow } ?: presentDows.last()
                            pairToLazyIdx[weekNum to dow] = pairToLazyIdx[weekNum to nearestDow] ?: weekHeaderIdx
                        }
                    }
                }
            }

            // Fallback mapping for any week without lessons
            if (rows.isNotEmpty()) {
                for (weekNum in 1..4) {
                    for (dow in 1..7) {
                        if (!pairToLazyIdx.containsKey(weekNum to dow)) {
                            pairToLazyIdx[weekNum to dow] = 1
                        }
                    }
                }
            }

            rows.toList() to pairToLazyIdx.toMap()
        }
    }
    val fullWeeklyRows = fullWeeklyScheduleData.first
    val fullWeeklyPairToItemIndex = fullWeeklyScheduleData.second

    val weeklyDayLessonsMap = remember(weeklyRows) {
        weeklyRows.filterIsInstance<WeeklyScheduleRow.LessonRow>()
            .groupBy({ it.dateFormatted }, { it.lesson })
    }

    val fullWeeklyDayLessonsMap = remember(fullWeeklyRows) {
        fullWeeklyRows.filterIsInstance<FullWeeklyRow.LessonRow>()
            .groupBy({ it.weekNum to it.dayOfWeek }, { it.lesson })
    }

    LaunchedEffect(weeklyScrollScheduleEnabled, isSessionMode, weeklyRows) {
        if (weeklyScrollScheduleEnabled && !isSessionMode && weeklyRows.isNotEmpty()) {
            snapshotFlow { scheduleListState.firstVisibleItemIndex to scheduleListState.isScrollInProgress }
                .collect { (firstIdx, isScrolling) ->
                    if (isScrolling && !isProgrammaticScroll) {
                        val visibleDayIdx = if (firstIdx <= 0) {
                            7
                        } else {
                            weeklyRows.getOrNull((firstIdx - 1).coerceIn(0, weeklyRows.lastIndex))?.dayIdx
                        }
                        if (visibleDayIdx != null && visibleDayIdx != selectedDayIndex) {
                            selectedDayIndex = visibleDayIdx
                        }
                    }
                }
        }
    }

    LaunchedEffect(fullWeeklyScheduleEnabled, isSessionMode, fullWeeklyRows) {
        if (fullWeeklyScheduleEnabled && !isSessionMode && fullWeeklyRows.isNotEmpty()) {
            snapshotFlow { scheduleListState.firstVisibleItemIndex to scheduleListState.isScrollInProgress }
                .collect { (firstIdx, isScrolling) ->
                    if (isScrolling && !isProgrammaticScroll) {
                        val visibleRow = if (firstIdx <= 0) {
                            fullWeeklyRows.firstOrNull()
                        } else {
                            fullWeeklyRows.getOrNull((firstIdx - 1).coerceIn(0, fullWeeklyRows.lastIndex))
                        }
                        if (visibleRow != null) {
                            val targetDayIdx = findRailDayIndexForFullWeek(
                                weekNum = visibleRow.weekNum,
                                dow = visibleRow.dayOfWeek,
                                anchorIdx = selectedDayIndex
                            )
                            if (targetDayIdx != selectedDayIndex) {
                                selectedDayIndex = targetDayIdx
                            }
                        }
                    }
                }
        }
    }

    LaunchedEffect(weeklyScrollScheduleEnabled) {
        if (weeklyScrollScheduleEnabled) {
            selectedDayIndex = 7
            scheduleListState.scrollToItem(0)
        }
    }

    LaunchedEffect(fullWeeklyScheduleEnabled, fullWeeklyRows) {
        if (fullWeeklyScheduleEnabled) {
            scheduleListState.scrollToItem(0)
            val firstRow = fullWeeklyRows.firstOrNull()
            if (firstRow != null) {
                val upcomingCandidates = railWeekDowToDayIndices[firstRow.weekNum to firstRow.dayOfWeek].orEmpty()
                val startRailIdx = upcomingCandidates.firstOrNull { it >= 7 }
                    ?: upcomingCandidates.firstOrNull()
                    ?: 7
                selectedDayIndex = startRailIdx
            } else {
                selectedDayIndex = 7
            }
        }
    }

    var selectedLessonForSheet by remember { mutableStateOf<Lesson?>(null) }
    var selectedLessonIsEnded by remember { mutableStateOf(false) }
    var selectedLessonDateStr by remember { mutableStateOf<String?>(null) }
    var selectedLessonMatchedRule by remember { mutableStateOf<EndedLessonRule?>(null) }
    var noteLessonToAdd by remember { mutableStateOf<Lesson?>(null) }
    var noteLessonDateStr by remember { mutableStateOf<String?>(null) }
    var noteLessonIsEnded by remember { mutableStateOf(false) }
    var noteLessonMatchedRule by remember { mutableStateOf<EndedLessonRule?>(null) }
    var pendingEndAction by remember { mutableStateOf<Pair<Boolean, EndedLessonRule>?>(null) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val (tiltX, tiltY) = rememberDeviceTilt(enabled = accelerometerEnabled, onShake = {
        selectedDayIndex = 7
        if (fullWeeklyScheduleEnabled && !isSessionMode) {
            val todayInfo = getBsuirWeekForCalendarDay(7)
            val targetDow = if (todayInfo.first == 7) 1 else todayInfo.first
            val targetLazyIdx = fullWeeklyPairToItemIndex[todayInfo.second to targetDow] ?: 1
            isProgrammaticScroll = true
            scheduleScrollScope.launch {
                try {
                    scheduleListState.animateScrollToItem(targetLazyIdx)
                } finally {
                    isProgrammaticScroll = false
                }
            }
        } else if (weeklyScrollScheduleEnabled && !isSessionMode) {
            isProgrammaticScroll = true
            scheduleScrollScope.launch {
                try {
                    scheduleListState.animateScrollToItem(0)
                } finally {
                    isProgrammaticScroll = false
                }
            }
        }
        AppHapticManager.playClick()
    })
    val notesPrefs = remember { context.getSharedPreferences("notes_prefs", android.content.Context.MODE_PRIVATE) }
    var scheduleNotesVersion by remember { mutableIntStateOf(0) }
    val allScheduleNotes = remember(notesPrefs.getString("notes_data", ""), scheduleNotesVersion, selectedDayIndex) {
        try {
            val type = object : com.google.gson.reflect.TypeToken<List<Note>>() {}.type
            com.google.gson.Gson().fromJson<List<Note>>(notesPrefs.getString("notes_data", "[]"), type) ?: emptyList()
        } catch (e: Exception) { emptyList() }
    }

    val hasSportLessonToday = remember(filteredLessons) {
        filteredLessons.any {
            it.title.contains("физ", ignoreCase = true) ||
            it.lessonType.contains("физ", ignoreCase = true) ||
            it.subjectFullName.contains("физ", ignoreCase = true)
        }
    }

    // Уведомление в шторку о спортивной форме при наступлении дня с физкультурой
    LaunchedEffect(hasSportLessonToday, selectedDayIndex) {
        if (selectedDayIndex == 7 && hasSportLessonToday) {
            SportReminderScheduler.checkAndNotifyIfMorning(context, true)
        }
    }

    LaunchedEffect(Unit) {
        SportReminderScheduler.scheduleDailyReminder(context)
    }

    LaunchedEffect(lessons, sessionExams, allEmployees) {
        val combined = lessons + sessionExams
        val directUrls = combined.mapNotNull { TeacherAvatarCache.normalizeUrl(it.teacherPhoto) }
        val extraUrls = if (allEmployees.isNotEmpty()) {
            combined.mapNotNull { l ->
                if (TeacherAvatarCache.normalizeUrl(l.teacherPhoto) != null) null
                else allEmployees.firstOrNull { e ->
                    (l.teacherUrlId.isNotBlank() && e.urlId.equals(l.teacherUrlId, ignoreCase = true)) ||
                        (l.teacherFullName.isNotBlank() && e.fullName.equals(l.teacherFullName, ignoreCase = true))
                }?.photoLink
            }
        } else emptyList()
        TeacherAvatarCache.prefetch(context, directUrls + extraUrls)
    }

    val blurRadius by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (selectedLessonForSheet != null) 16.dp else 0.dp,
        animationSpec = androidx.compose.animation.core.tween(300),
        label = "blur"
    )
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selectedLessonForSheet != null) 0.95f else 1f,
        animationSpec = androidx.compose.animation.core.tween(300),
        label = "scale"
    )

    val styleType = LocalStyleType.current
    val isDialogOpen = selectedLessonForSheet != null || showScheduleSettings || noteLessonToAdd != null || pendingEndAction != null

    androidx.activity.compose.BackHandler(
        enabled = isActiveTab && (isDialogOpen || (expanded && selectedGroup.isNotBlank()) || inlineTeacherData != null || isSessionMode || navigationBackStack.isNotEmpty())
    ) {
        if (pendingEndAction != null) {
            pendingEndAction = null
        } else if (selectedLessonForSheet != null) {
            selectedLessonForSheet = null
            selectedLessonIsEnded = false
            selectedLessonDateStr = null
            selectedLessonMatchedRule = null
        } else if (noteLessonToAdd != null) {
            noteLessonToAdd = null
            noteLessonDateStr = null
            noteLessonIsEnded = false
            noteLessonMatchedRule = null
        } else if (showScheduleSettings) {
            showScheduleSettings = false
        } else if (expanded && selectedGroup.isNotBlank()) {
            expanded = false
        } else if (inlineTeacherData != null) {
            inlineTeacherData = null
        } else if (isSessionMode) {
            isSessionMode = false
        } else if (navigationBackStack.isNotEmpty()) {
            AppHapticManager.playTick()
            val previousTarget = navigationBackStack.removeAt(navigationBackStack.lastIndex)
            inlineTeacherData = null
            onGroupSelected(previousTarget)
        }
    }

    Box(modifier = Modifier.fillMaxSize().let { if (isDialogOpen) it.blur(16.dp) else it }) {
        ApplePullToRefreshContainer(
            isRefreshing = isScheduleRefreshing,
            onRefresh = {
                if (!isScheduleRefreshing) {
                    isScheduleRefreshing = true
                    scheduleRefreshTrigger++
                }
            },
            accentColor = MinAccent,
            indicatorColor = MinTextPrimary,
            canScrollBackward = { scheduleListState.canScrollBackward }
        ) { pullOffsetDp ->
            val railPadScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.32f)
            val dateRailReservedEnd = (50f * railPadScale).dp
            LazyColumn(
                state = scheduleListState,
                modifier = Modifier.fillMaxSize()
                    .offset(y = pullOffsetDp)
                    .padding(end = if (isSessionMode || !isDateRailVisible) 16.dp else dateRailReservedEnd)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        if (styleType == StyleType.Techno) {
                            rotationX = (-tiltY * 3.5f).coerceIn(-6f, 6f)
                            rotationY = (tiltX * 4.5f).coerceIn(-7f, 7f)
                            cameraDistance = 10f * density
                        }
                    },
                contentPadding = PaddingValues(start = 20.dp, end = 2.dp, top = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
        item {
            Column {
                Box(modifier = Modifier.fillMaxWidth()) {
                    val weekText = if (isSessionMode) "Сессия" else if (currentWeek == 0) "Каникулы" else "$currentWeek учебная неделя"
                    val weekTextTechno = if (isSessionMode) "> СЕССИЯ_" else if (currentWeek == 0) "> КАНИКУЛЫ_" else "> $currentWeek УЧЕБНАЯ НЕДЕЛЯ_"
                    Text(
                        if (styleType == StyleType.Techno) weekTextTechno else weekText,
                        fontSize = if (styleType == StyleType.Techno) 19.sp else 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MinTextSecondary,
                        letterSpacing = if (styleType == StyleType.Techno) 1.sp else 0.sp,
                        fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    IconButton(
                        onClick = {
                            AppHapticManager.playClick()
                            onOpenCampusFinder()
                        },
                        modifier = Modifier.align(Alignment.CenterEnd).size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonSearch,
                            contentDescription = "Навигатор БГУИР",
                            tint = MinTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (isOfflineCacheMode && lessons.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val cacheText = if (lastSyncTimeLabel.isNotBlank()) "Офлайн · кэш от $lastSyncTimeLabel" else "Офлайн · из кэша"
                        Text(
                            text = cacheText,
                            fontSize = 11.5.sp,
                            color = MinTextSecondary.copy(alpha = 0.72f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                val context2 = androidx.compose.ui.platform.LocalContext.current
                var inputText by remember(selectedGroup) { mutableStateOf(selectedGroup) }
                val groupSearchFocusRequester = remember { FocusRequester() }
                LaunchedEffect(selectedGroup) {
                    if (selectedGroup.isBlank()) {
                        expanded = true
                    }
                }
                LaunchedEffect(expanded, selectedGroup) {
                    if (expanded && selectedGroup.isBlank()) {
                        kotlinx.coroutines.delay(180L)
                        runCatching { groupSearchFocusRequester.requestFocus() }
                    }
                }
                var groupAliases by remember {
                    mutableStateOf<Map<String, String>>(
                        try {
                            val jsonStr = prefs.getString("group_aliases", "{}") ?: "{}"
                            val obj = org.json.JSONObject(jsonStr)
                            val map = mutableMapOf<String, String>()
                            val keys = obj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val v = obj.optString(k, "").trim()
                                if (v.isNotBlank()) map[k] = v
                            }
                            map.toMap()
                        } catch (_: Exception) { emptyMap() }
                    )
                }
                var renamingGroupTarget by remember { mutableStateOf<String?>(null) }
                var renameAliasInput by remember { mutableStateOf("") }
                var infoTarget by remember { mutableStateOf<ScheduleInfoTarget?>(null) }

                fun saveGroupAlias(groupNum: String, alias: String) {
                    val clean = alias.trim()
                    val updated = groupAliases.toMutableMap()
                    if (clean.isBlank()) updated.remove(groupNum) else updated[groupNum] = clean
                    groupAliases = updated.toMap()
                    val obj = org.json.JSONObject()
                    updated.forEach { (k, v) -> obj.put(k, v) }
                    prefs.edit().putString("group_aliases", obj.toString()).apply()
                }

                // Header row: group number or teacher name + back button
                val headerTitle = remember(effectiveTitle, selectedGroup, allEmployees, groupHistory) {
                    if (!effectiveTitle.isNullOrBlank()) {
                        effectiveTitle
                    } else if (selectedGroup.isBlank()) {
                        "Выбор группы"
                    } else if (selectedGroup.any { it.isLetter() }) {
                        val fromList = allEmployees.firstOrNull { it.urlId.equals(selectedGroup, ignoreCase = true) }?.fullName?.takeIf { it.isNotBlank() }
                        val fromCache = BsuirApi.getCachedEmployeeSchedule(selectedGroup)?.employeeDto?.fullName?.takeIf { it.isNotBlank() }
                        val fromHistory = groupHistory.firstOrNull { it.startsWith("teacher:$selectedGroup|") }?.substringAfter("|")?.takeIf { it.isNotBlank() }
                        fromList ?: fromCache ?: fromHistory ?: selectedGroup
                    } else {
                        selectedGroup
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) { expanded = !expanded },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (styleType == StyleType.Techno) "> ${headerTitle}_" else headerTitle,
                            fontSize = if (headerTitle.length > 12) 24.sp else 33.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MinTextPrimary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MinTextSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Expandable panel
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        val customInput = LocalAppInputColors.current
                        val fieldBg = if (customInput.containerColor != Color.Unspecified) customInput.containerColor else if (isDarkTheme) Color(0xFF1C1D24) else Color(0xFFFFFFFF)
                        val fieldText = if (customInput.textColor != Color.Unspecified) customInput.textColor else MinTextPrimary
                        val fieldPlaceholder = if (customInput.textColor != Color.Unspecified) customInput.textColor.copy(alpha = 0.6f) else MinTextSecondary.copy(alpha = 0.6f)
                        val fieldBorder = if (isDarkTheme) MinAccent.copy(alpha = 0.40f) else MinAccent.copy(alpha = 0.55f)
                        
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(groupSearchFocusRequester)
                                .shadow(
                                    elevation = if (isDarkTheme) 8.dp else 3.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    spotColor = MinAccent.copy(alpha = 0.25f),
                                    ambientColor = MinAccent.copy(alpha = 0.10f)
                                ),
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle.Default.copy(
                                color = fieldText,
                                fontWeight = FontWeight.Bold,
                                fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null
                            ),
                            placeholder = {
                                Text(
                                    "Введите номер группы или преподавателя",
                                    color = fieldPlaceholder,
                                    fontSize = 14.sp
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = fieldText,
                                unfocusedTextColor = fieldText,
                                focusedContainerColor = fieldBg,
                                unfocusedContainerColor = fieldBg,
                                focusedBorderColor = MinAccent,
                                unfocusedBorderColor = fieldBorder,
                                cursorColor = MinAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    val cleanInput = inputText.trim()
                                    if (cleanInput.isNotBlank()) {
                                        val matchedGroup = allGroups.firstOrNull { it.name.equals(cleanInput, ignoreCase = true) }?.name
                                        val matchedEmp = if (matchedGroup == null) {
                                            allEmployees.firstOrNull {
                                                it.fullName.equals(cleanInput, ignoreCase = true) ||
                                                it.urlId.equals(cleanInput, ignoreCase = true) ||
                                                it.lastName.equals(cleanInput, ignoreCase = true) ||
                                                it.fullName.contains(cleanInput, ignoreCase = true)
                                            }
                                        } else null
                                        if (matchedEmp != null && !matchedEmp.urlId.isNullOrBlank()) {
                                            val eUrl = matchedEmp.urlId
                                            val eName = matchedEmp.fullName
                                            navigateToTarget(eUrl)
                                            saveHistory(listOf("teacher:$eUrl|$eName") + groupHistory.filter { it != eName })
                                        } else {
                                            val finalTarget = matchedGroup ?: cleanInput
                                            navigateToTarget(finalTarget)
                                            saveHistory(listOf(finalTarget) + groupHistory)
                                        }
                                        expanded = false
                                    }
                                }
                            )
                        )

                        val trimmedInput = inputText.trim()
                        val matchingGroups = remember(trimmedInput, allGroups) {
                            if (trimmedInput.isEmpty()) emptyList()
                            else allGroups.filter { it.name?.contains(trimmedInput, ignoreCase = true) == true }.take(5)
                        }

                        val matchingEmployees = remember(trimmedInput, allEmployees) {
                            if (trimmedInput.length < 2) emptyList()
                            else allEmployees.filter { 
                                it.fullName.contains(trimmedInput, ignoreCase = true) || 
                                (it.lastName != null && it.lastName.contains(trimmedInput, ignoreCase = true)) ||
                                (it.urlId != null && it.urlId.contains(trimmedInput, ignoreCase = true))
                            }.take(5)
                        }

                        // Autocomplete suggestions
                        if (matchingGroups.isNotEmpty() || matchingEmployees.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Подсказки",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MinAccent,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            
                            matchingGroups.forEach { grp ->
                                val gName = grp.name ?: ""
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            AppHapticManager.playClick()
                                            inputText = gName
                                            navigateToTarget(gName)
                                            saveHistory(listOf(gName) + groupHistory)
                                            expanded = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.Search,
                                        contentDescription = null,
                                        tint = MinAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        gName,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MinTextPrimary
                                    )
                                    if (!grp.facultyAbbrev.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "(${grp.facultyAbbrev} • ${grp.course ?: 1} курс)",
                                            fontSize = 12.sp,
                                            color = MinTextSecondary
                                        )
                                    }
                                }
                            }

                            matchingEmployees.forEach { emp ->
                                val eFullName = emp.fullName
                                val eUrlId = emp.urlId ?: ""
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            AppHapticManager.playClick()
                                            val target = eUrlId.ifBlank { eFullName }
                                            inputText = eFullName
                                            navigateToTarget(target)
                                            val historyToken = if (eUrlId.isNotBlank()) "teacher:$eUrlId|$eFullName" else eFullName
                                            saveHistory(listOf(historyToken) + groupHistory.filter { it != eFullName })
                                            expanded = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = MinAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            eFullName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MinTextPrimary
                                        )
                                        if (!emp.degree.isNullOrBlank()) {
                                            Text(
                                                emp.degree,
                                                fontSize = 11.sp,
                                                color = MinTextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // History list
                        if (groupHistory.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Недавние",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MinTextSecondary.copy(alpha = 0.7f),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            groupHistory.forEach { entry ->
                                val teacherParts = if (entry.startsWith("teacher:")) {
                                    val raw = entry.removePrefix("teacher:")
                                    val sep = raw.indexOf('|')
                                    if (sep >= 0) raw.substring(0, sep) to raw.substring(sep + 1) else null
                                } else {
                                    // Backward-compatible lookup if old history stored teacher's fullName directly
                                    val matchedEmp = allEmployees.firstOrNull {
                                        it.fullName.equals(entry.trim(), ignoreCase = true) && !it.urlId.isNullOrBlank()
                                    }
                                    matchedEmp?.urlId?.takeIf { it.isNotBlank() }?.let { it to matchedEmp.fullName }
                                }
                                val isTeacherEntry = teacherParts != null
                                val entryTarget = teacherParts?.first ?: entry
                                val isDefaultEntry = !defaultScheduleTarget.isNullOrBlank() && defaultScheduleTarget.equals(entryTarget, ignoreCase = true)
                                val displayPrimary = teacherParts?.second ?: entry
                                val groupAlias = if (!isTeacherEntry) groupAliases[entry] else null

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            AppHapticManager.playClick()
                                            if (teacherParts != null) {
                                                inputText = teacherParts.second
                                                navigateToTarget(teacherParts.first)
                                                saveHistory(listOf(entry) + groupHistory)
                                            } else {
                                                inputText = entry
                                                navigateToTarget(entry)
                                                saveHistory(listOf(entry) + groupHistory)
                                            }
                                            expanded = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (isTeacherEntry) Icons.Outlined.Person else Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = if (isTeacherEntry) MinAccent else MinTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            displayPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MinTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!groupAlias.isNullOrBlank()) {
                                            Text(
                                                text = groupAlias,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MinAccent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            AppHapticManager.playClick()
                                            infoTarget = ScheduleInfoTarget(
                                                isGroup = !isTeacherEntry,
                                                targetId = entryTarget,
                                                fallbackTitle = displayPrimary
                                            )
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.ErrorOutline,
                                            contentDescription = if (isTeacherEntry) "Информация о преподавателе" else "Информация о группе",
                                            tint = MinTextSecondary.copy(alpha = 0.7f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    if (!isTeacherEntry) {
                                        IconButton(
                                            onClick = {
                                                AppHapticManager.playClick()
                                                renameAliasInput = groupAliases[entry] ?: ""
                                                renamingGroupTarget = entry
                                            },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.Edit,
                                                contentDescription = "Название группы",
                                                tint = MinTextSecondary.copy(alpha = 0.7f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            if (isDefaultEntry) {
                                                toggleDefaultSchedule(entryTarget)
                                            }
                                            saveHistory(groupHistory.filter { it != entry })
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "Удалить",
                                            tint = MinTextSecondary.copy(alpha = 0.6f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        renamingGroupTarget?.let { targetGroup ->
                            Dialog(onDismissRequest = { renamingGroupTarget = null }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(MinCardBg)
                                        .border(1.dp, MinBorder, RoundedCornerShape(24.dp))
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Название для $targetGroup",
                                            color = MinTextPrimary,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        IconButton(
                                            onClick = { renamingGroupTarget = null },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = MinTextSecondary)
                                        }
                                    }
                                    val renameInputColors = LocalAppInputColors.current
                                    val renameBg = if (renameInputColors.containerColor != Color.Unspecified) renameInputColors.containerColor else Color.Transparent
                                    val renameText = if (renameInputColors.textColor != Color.Unspecified) renameInputColors.textColor else MinTextPrimary
                                    OutlinedTextField(
                                        value = renameAliasInput,
                                        onValueChange = { renameAliasInput = it },
                                        singleLine = true,
                                        placeholder = {
                                            Text("Например: Моя группа", color = renameText.copy(alpha = 0.55f))
                                        },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = renameText,
                                            unfocusedTextColor = renameText,
                                            focusedContainerColor = renameBg,
                                            unfocusedContainerColor = renameBg,
                                            focusedBorderColor = MinAccent,
                                            unfocusedBorderColor = MinBorder,
                                            cursorColor = MinAccent
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(onClick = { renamingGroupTarget = null }) {
                                            Text("Отмена", color = MinTextSecondary)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MinAccent)
                                                .clickable {
                                                    AppHapticManager.playClick()
                                                    saveGroupAlias(targetGroup, renameAliasInput)
                                                    renamingGroupTarget = null
                                                }
                                                .padding(horizontal = 16.dp, vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("Сохранить", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        }
                                    }
                                }
                            }
                        }

                        infoTarget?.let { target ->
                            val isTargetDefault = !defaultScheduleTarget.isNullOrBlank() &&
                                defaultScheduleTarget.equals(target.targetId, ignoreCase = true)
                            ScheduleTargetInfoDialog(
                                target = target,
                                allGroups = allGroups,
                                allEmployees = allEmployees,
                                minCardBg = MinCardBg,
                                minBorder = MinBorder,
                                minTextPrimary = MinTextPrimary,
                                minTextSecondary = MinTextSecondary,
                                currentAccent = MinAccent,
                                isDarkTheme = isDarkTheme,
                                isDefault = isTargetDefault,
                                onToggleDefault = { toggleDefaultSchedule(target.targetId) },
                                onDismiss = { infoTarget = null }
                            )
                        }
                    }
                }

                if (!isSessionMode) {
                    Spacer(modifier = Modifier.height(14.dp))
                    if (LocalMaterialKit3Enabled.current) {
                        MaterialKitSegmentedButtonGroup(
                            items = listOf("Все", "1 подгр.", "2 подгр."),
                            selectedIndex = selectedSubgroup.coerceIn(0, 2),
                            onSelectIndex = { idx -> onSubgroupChange(idx) },
                            isDarkTheme = isDarkTheme,
                            accentColor = MinAccent,
                            containerColor = MinCardBg.copy(alpha = if (isDarkTheme) 0.78f else 0.90f),
                            borderColor = MinBorder,
                            showCheckmark = false,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val chipSelectedFg = if (MinAccent.luminance() > 0.65f) Color(0xFF1D1D1F) else Color.White
                            listOf(0 to "Все", 1 to "1 подгр.", 2 to "2 подгр.").forEach { (sg, label) ->
                                val isSel = selectedSubgroup == sg
                                AppleOptionChip(
                                    label = label,
                                    isSelected = isSel,
                                    onClick = { onSubgroupChange(sg) },
                                    modifier = if (isSel) Modifier.shadow(
                                        elevation = if (isDarkTheme) 12.dp else 6.dp,
                                        shape = RoundedCornerShape(AppleTokens.RadiusPill),
                                        spotColor = MinAccent.copy(alpha = 0.45f),
                                        ambientColor = Color.Black.copy(alpha = 0.2f)
                                    ) else Modifier,
                                    isDarkTheme = isDarkTheme,
                                    accentColor = MinAccent,
                                    unselectedBg = MinCardBg,
                                    unselectedTextColor = MinTextPrimary,
                                    selectedTextColor = chipSelectedFg,
                                    borderColorOverride = MinBorder
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isSessionMode) {
            if (sessionPeriod.first.isNotBlank() || sessionPeriod.second.isNotBlank()) {
                item {
                    val pStart = sessionPeriod.first.ifBlank { "?" }
                    val pEnd = sessionPeriod.second.ifBlank { "?" }
                    val sessionInputColors = LocalAppInputColors.current
                    val sessionBannerBg = if (sessionInputColors.containerColor != Color.Unspecified) sessionInputColors.containerColor else MinCardBg
                    val sessionBannerText = if (sessionInputColors.textColor != Color.Unspecified) sessionInputColors.textColor else MinTextPrimary
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppleTokens.RadiusMd))
                            .background(sessionBannerBg)
                            .border(1.dp, MinBorder, RoundedCornerShape(AppleTokens.RadiusMd))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.DateRange,
                                contentDescription = null,
                                tint = MinAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Период сессии: $pStart – $pEnd",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = sessionBannerText
                            )
                        }
                    }
                }
            }

            if (filteredSessionExams.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp, start = 20.dp, end = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (isScheduleLoadError) "Ошибка загрузки" else "Экзамены не найдены",
                            color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else MinTextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val statusText = if (isScheduleLoadError) {
                            "Не удалось загрузить расписание.\nПроверьте подключение к интернету"
                        } else if (sessionPeriod.first.isNotBlank() && sessionPeriod.second.isNotBlank()) {
                            "Сессия: с ${sessionPeriod.first} по ${sessionPeriod.second}\nРасписание ещё не опубликовано деканатом"
                        } else {
                            "Для выбранной группы нет назначенных экзаменов"
                        }
                        Text(
                            text = statusText,
                            color = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.7f) else MinTextSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                            textAlign = TextAlign.Center
                        )
                        if (isScheduleLoadError) {
                            Spacer(modifier = Modifier.height(16.dp))
                            androidx.compose.material3.Button(
                                onClick = {
                                    AppHapticManager.playClick()
                                    scheduleRefreshTrigger++
                                },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.2f) else MinAccent
                                )
                            ) {
                                Text(
                                    text = "Повторить",
                                    color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else Color.White,
                                    fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null
                                )
                            }
                        }
                    }
                }
            } else {
                groupedExams.forEach { (dateStr, examsForDay) ->
                    item {
                        val formattedHeader = remember(dateStr) { formatExamDateHeader(dateStr) }
                        Text(
                            text = formattedHeader,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MinTextPrimary,
                            modifier = Modifier.padding(start = 14.dp, top = 16.dp, bottom = 4.dp)
                        )
                    }
                    examsForDay.forEach { exam ->
                        item {
                            SessionExamCard(
                                exam = exam,
                                MinTextPrimary = MinTextPrimary,
                                MinTextSecondary = MinTextSecondary,
                                MinAccent = MinAccent,
                                isDarkTheme = isDarkTheme,
                                MinCardBg = MinCardBg,
                                MinBorder = MinBorder,
                                currentTimeMillis = currentTimeMillis,
                                bubbleConfig = bubbleCardConfig,
                                onClick = {
                                    AppHapticManager.playClick()
                                    selectedLessonIsEnded = false
                                    selectedLessonDateStr = exam.dateLesson
                                    selectedLessonMatchedRule = null
                                    selectedLessonForSheet = exam
                                },
                                onTeacherClick = { urlId, name ->
                                    navigateToTarget(urlId)
                                    saveHistory(listOf("teacher:$urlId|$name") + groupHistory.filter { it != name })
                                }
                            )
                        }
                    }
                }
            }
        } else if (isScheduleLoadError && lessons.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 60.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Ошибка загрузки",
                        color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else MinTextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Не удалось загрузить расписание.\nПроверьте подключение к интернету",
                        color = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.7f) else MinTextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    androidx.compose.material3.Button(
                        onClick = {
                            AppHapticManager.playClick()
                            scheduleRefreshTrigger++
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.2f) else MinAccent
                        )
                    ) {
                        Text(
                            text = "Повторить",
                            color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else Color.White,
                            fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null
                        )
                    }
                }
            }
        } else if (fullWeeklyScheduleEnabled) {
            if (fullWeeklyRows.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp, start = 20.dp, end = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            if (effectiveGroup.isBlank()) "Выберите группу" else "Отличный день",
                            color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else MinTextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            if (effectiveGroup.isBlank()) "Введите номер группы или преподавателя в поиске выше" else "Пар не найдено",
                            color = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.7f) else MinTextSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(
                    count = fullWeeklyRows.size,
                    key = { idx ->
                        when (val r = fullWeeklyRows[idx]) {
                            is FullWeeklyRow.WeekHeader -> "fw_w_${r.weekNum}"
                            is FullWeeklyRow.DayHeader -> "fw_d_${r.weekNum}_${r.dayOfWeek}"
                            is FullWeeklyRow.LessonRow -> "fw_l_${r.weekNum}_${r.dayOfWeek}_${r.lesson.startTime}_${r.lesson.title}_${r.lesson.subgroup}_$idx"
                        }
                    },
                    contentType = { idx ->
                        when (fullWeeklyRows[idx]) {
                            is FullWeeklyRow.WeekHeader -> "week_hdr"
                            is FullWeeklyRow.DayHeader -> "day_hdr"
                            is FullWeeklyRow.LessonRow -> "lesson"
                        }
                    }
                ) { rowIdx ->
                    when (val row = fullWeeklyRows[rowIdx]) {
                        is FullWeeklyRow.WeekHeader -> {
                            val weekLabel = "${row.weekNum} учебная неделя"
                            val weekDisplay = if (styleType == StyleType.Techno) "> ${weekLabel.uppercase()}_" else weekLabel
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (rowIdx == 0) 4.dp else 18.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.35f) else MinBorder
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                                        .background(
                                            if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.12f)
                                            else MinAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = weekDisplay,
                                        fontSize = if (styleType == StyleType.Techno) 15.sp else 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else MinAccent,
                                        fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null
                                    )
                                }
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.35f) else MinBorder
                                )
                            }
                        }
                        is FullWeeklyRow.DayHeader -> {
                            val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.30f
                            if (isLargeFont) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${row.dayTitle} · ${row.weekNum} нед.",
                                        fontSize = if (styleType == StyleType.Techno) 20.sp else 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else if (row.isTodayDay) MinAccent else MinTextPrimary,
                                        fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null
                                    )
                                    if (row.isTodayDay) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                                                .background(MinAccent.copy(alpha = if (isDarkTheme) 0.18f else 0.12f))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "Сегодня",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MinAccent
                                            )
                                        }
                                    }
                                }
                            } else {
                                androidx.compose.foundation.layout.FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${row.dayTitle} · ${row.weekNum} нед.",
                                        fontSize = if (styleType == StyleType.Techno) 20.sp else 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else if (row.isTodayDay) MinAccent else MinTextPrimary,
                                        fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                    if (row.isTodayDay) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                                                .background(MinAccent.copy(alpha = if (isDarkTheme) 0.18f else 0.12f))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "Сегодня",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MinAccent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        is FullWeeklyRow.LessonRow -> {
                            val displayLesson = if (row.isTodayDay) {
                                val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
                                val nowTotalSeconds = (nowCal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + nowCal.get(java.util.Calendar.MINUTE)) * 60 + nowCal.get(java.util.Calendar.SECOND)
                                applyActiveStateForToday(row.lesson, nowTotalSeconds)
                            } else {
                                row.lesson
                            }
                            val matchedDayIdx = remember(row.weekNum, row.dayOfWeek, selectedDayIndex) {
                                findRailDayIndexForFullWeek(row.weekNum, row.dayOfWeek, selectedDayIndex)
                            }
                            val matchedDateFormatted = remember(matchedDayIdx) {
                                formatRailDayIndexDate(matchedDayIdx)
                            }
                            val dayLessonsForPair = fullWeeklyDayLessonsMap[row.weekNum to row.dayOfWeek].orEmpty()
                            val matchedNotePreview = remember(
                                allScheduleNotes,
                                displayLesson.title,
                                displayLesson.startTime,
                                displayLesson.lessonType,
                                displayLesson.subgroup,
                                matchedDateFormatted,
                                dayLessonsForPair
                            ) {
                                findLessonNotePreview(allScheduleNotes, displayLesson, matchedDateFormatted, dayLessonsForPair)
                            }
                            val matchedEndedRule = remember(endedLessonRules, effectiveGroup, displayLesson, matchedDateFormatted) {
                                findMatchingEndedRule(endedLessonRules, effectiveGroup, displayLesson, matchedDateFormatted)
                            }
                            val isLessonEnded = matchedEndedRule != null
                            MinLessonCard(
                                lesson = displayLesson,
                                MinTextPrimary = MinTextPrimary,
                                MinTextSecondary = MinTextSecondary,
                                MinBorder = MinBorder,
                                MinAccent = MinAccent,
                                MinCardBg = MinCardBg,
                                hasNotes = matchedNotePreview != null,
                                notePreview = matchedNotePreview,
                                isDarkTheme = isDarkTheme,
                                currentTimeMillis = currentTimeMillis,
                                showInlineProgress = showInlineLessonProgress,
                                bubbleConfig = bubbleCardConfig,
                                isEnded = isLessonEnded,
                                onClick = {
                                    AppHapticManager.playClick()
                                    selectedDayIndex = matchedDayIdx
                                    selectedLessonIsEnded = isLessonEnded
                                    selectedLessonDateStr = matchedDateFormatted
                                    selectedLessonMatchedRule = matchedEndedRule
                                    selectedLessonForSheet = displayLesson
                                },
                                onLongClick = {
                                    selectedDayIndex = matchedDayIdx
                                    noteLessonDateStr = matchedDateFormatted
                                    noteLessonIsEnded = isLessonEnded
                                    noteLessonMatchedRule = matchedEndedRule
                                    noteLessonToAdd = displayLesson
                                },
                                onTeacherClick = { urlId, name ->
                                    navigateToTarget(urlId)
                                    saveHistory(listOf("teacher:$urlId|$name") + groupHistory.filter { it != name })
                                }
                            )
                        }
                    }
                }
            }
        } else if (weeklyScrollScheduleEnabled) {
            items(
                count = weeklyRows.size,
                key = { idx ->
                    when (val r = weeklyRows[idx]) {
                        is WeeklyScheduleRow.WeekHeader -> "w_w_${r.dayIdx}_${r.weekNum}"
                        is WeeklyScheduleRow.DayHeader -> "w_d_${r.dayIdx}_${r.dateFormatted}"
                        is WeeklyScheduleRow.LessonRow -> "w_l_${r.dayIdx}_${r.lesson.startTime}_${r.lesson.title}_${r.lesson.subgroup}_$idx"
                        is WeeklyScheduleRow.EmptyDay -> "w_e_${r.dayIdx}"
                    }
                },
                contentType = { idx ->
                    when (weeklyRows[idx]) {
                        is WeeklyScheduleRow.WeekHeader -> "week_hdr"
                        is WeeklyScheduleRow.DayHeader -> "day_hdr"
                        is WeeklyScheduleRow.LessonRow -> "lesson"
                        is WeeklyScheduleRow.EmptyDay -> "empty_day"
                    }
                }
            ) { rowIdx ->
                when (val row = weeklyRows[rowIdx]) {
                    is WeeklyScheduleRow.WeekHeader -> {
                        val weekLabel = if (row.weekNum == 0) "Каникулы" else "${row.weekNum} учебная неделя"
                        val weekDisplay = if (styleType == StyleType.Techno) "> ${weekLabel.uppercase()}_" else weekLabel
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (rowIdx == 0) 4.dp else 18.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.35f) else MinBorder
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                                    .background(
                                        if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.12f)
                                        else MinAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = weekDisplay,
                                    fontSize = if (styleType == StyleType.Techno) 15.sp else 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else MinAccent,
                                    fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.35f) else MinBorder
                            )
                        }
                    }
                    is WeeklyScheduleRow.DayHeader -> {
                        val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.30f
                        if (isLargeFont) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = row.headerTitle,
                                    fontSize = if (styleType == StyleType.Techno) 20.sp else 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else if (row.isToday) MinAccent else MinTextPrimary,
                                    fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null
                                )
                                if (row.isToday) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                                            .background(MinAccent.copy(alpha = if (isDarkTheme) 0.18f else 0.12f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "Сегодня",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MinAccent
                                        )
                                    }
                                }
                            }
                        } else {
                            androidx.compose.foundation.layout.FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = row.headerTitle,
                                    fontSize = if (styleType == StyleType.Techno) 20.sp else 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else if (row.isToday) MinAccent else MinTextPrimary,
                                    fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                if (row.isToday) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterVertically)
                                            .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                                            .background(MinAccent.copy(alpha = if (isDarkTheme) 0.18f else 0.12f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "Сегодня",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MinAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                    is WeeklyScheduleRow.EmptyDay -> {
                        Text(
                            text = "Пар нет",
                            fontSize = 13.sp,
                            color = MinTextSecondary.copy(alpha = 0.65f),
                            fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    is WeeklyScheduleRow.LessonRow -> {
                        val displayLesson = if (row.dayIdx == 7) {
                            val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
                            val nowTotalSeconds = (nowCal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + nowCal.get(java.util.Calendar.MINUTE)) * 60 + nowCal.get(java.util.Calendar.SECOND)
                            applyActiveStateForToday(row.lesson, nowTotalSeconds)
                        } else {
                            row.lesson
                        }
                        val dayLessonsForDate = weeklyDayLessonsMap[row.dateFormatted].orEmpty()
                        val matchedNotePreview = remember(
                            allScheduleNotes,
                            displayLesson.title,
                            displayLesson.startTime,
                            displayLesson.lessonType,
                            displayLesson.subgroup,
                            row.dateFormatted,
                            dayLessonsForDate
                        ) {
                            findLessonNotePreview(allScheduleNotes, displayLesson, row.dateFormatted, dayLessonsForDate)
                        }
                        val matchedEndedRule = remember(endedLessonRules, effectiveGroup, displayLesson, row.dateFormatted) {
                            findMatchingEndedRule(endedLessonRules, effectiveGroup, displayLesson, row.dateFormatted)
                        }
                        val isLessonEnded = matchedEndedRule != null
                        MinLessonCard(
                            lesson = displayLesson,
                            MinTextPrimary = MinTextPrimary,
                            MinTextSecondary = MinTextSecondary,
                            MinBorder = MinBorder,
                            MinAccent = MinAccent,
                            MinCardBg = MinCardBg,
                            hasNotes = matchedNotePreview != null,
                            notePreview = matchedNotePreview,
                            isDarkTheme = isDarkTheme,
                            currentTimeMillis = currentTimeMillis,
                            showInlineProgress = showInlineLessonProgress,
                            bubbleConfig = bubbleCardConfig,
                            isEnded = isLessonEnded,
                            onClick = {
                                AppHapticManager.playClick()
                                selectedDayIndex = row.dayIdx
                                selectedLessonIsEnded = isLessonEnded
                                selectedLessonDateStr = row.dateFormatted
                                selectedLessonMatchedRule = matchedEndedRule
                                selectedLessonForSheet = displayLesson
                            },
                            onLongClick = {
                                selectedDayIndex = row.dayIdx
                                noteLessonDateStr = row.dateFormatted
                                noteLessonIsEnded = isLessonEnded
                                noteLessonMatchedRule = matchedEndedRule
                                noteLessonToAdd = displayLesson
                            },
                            onTeacherClick = { urlId, name ->
                                navigateToTarget(urlId)
                                saveHistory(listOf("teacher:$urlId|$name") + groupHistory.filter { it != name })
                            }
                        )
                    }
                }
            }
        } else if (filteredLessons.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 60.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (effectiveGroup.isBlank()) "Выберите группу" else "Отличный день",
                        color = if (styleType == StyleType.Techno) Color(0xFF00FF41) else MinTextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        if (effectiveGroup.isBlank()) "Введите номер группы или преподавателя в поиске выше" else "Пар не найдено",
                        color = if (styleType == StyleType.Techno) Color(0xFF00FF41).copy(alpha = 0.7f) else MinTextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            filteredLessons.forEachIndexed { idx, lesson ->
                if (idx > 0) {
                    val prevEndMin = lessonStartTimeMinutes(filteredLessons[idx - 1].endTime)
                    val curStartMin = lessonStartTimeMinutes(lesson.startTime)
                    val gapMin = if (prevEndMin in 1 until 9999 && curStartMin in 1 until 9999) {
                        curStartMin - prevEndMin
                    } else 0
                    if (gapMin >= 30) {
                        item(key = "gap_${selectedDateFormatted}_$idx") {
                            val gapLabel = if (gapMin >= 60) {
                                val h = gapMin / 60
                                val m = gapMin % 60
                                if (m > 0) "окно $h ч $m мин" else "окно $h ч"
                            } else {
                                "окно $gapMin мин"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    thickness = 0.6.dp,
                                    color = MinBorder.copy(alpha = 0.55f)
                                )
                                Text(
                                    text = gapLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MinTextSecondary.copy(alpha = 0.75f),
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    thickness = 0.6.dp,
                                    color = MinBorder.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }
                }
                item(key = "${selectedDateFormatted}_${idx}_${lesson.title}_${lesson.startTime}_${lesson.lessonType}_${lesson.subgroup}") {
                    val parallaxDepth = 1f + (idx % 3) * 0.35f
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                if (styleType == StyleType.Techno) {
                                    rotationX = (-tiltY * 3.2f * parallaxDepth).coerceIn(-6f, 6f)
                                    rotationY = (tiltX * 4.2f * parallaxDepth).coerceIn(-7f, 7f)
                                    cameraDistance = 12f * density
                                    translationX = tiltX * 6.dp.toPx() * parallaxDepth
                                    translationY = tiltY * 4.5.dp.toPx() * parallaxDepth
                                }
                            }
                    ) {
                        val matchedNotePreview = remember(
                            allScheduleNotes,
                            lesson.title,
                            lesson.startTime,
                            lesson.lessonType,
                            lesson.subgroup,
                            selectedDateFormatted,
                            filteredLessons
                        ) {
                            findLessonNotePreview(allScheduleNotes, lesson, selectedDateFormatted, filteredLessons)
                        }
                        val matchedEndedRule = remember(endedLessonRules, effectiveGroup, lesson, selectedDateFormatted) {
                            findMatchingEndedRule(endedLessonRules, effectiveGroup, lesson, selectedDateFormatted)
                        }
                        val isLessonEnded = matchedEndedRule != null
                        MinLessonCard(
                            lesson = lesson,
                            MinTextPrimary = MinTextPrimary,
                            MinTextSecondary = MinTextSecondary,
                            MinBorder = MinBorder,
                            MinAccent = MinAccent,
                            MinCardBg = MinCardBg,
                            hasNotes = matchedNotePreview != null,
                            notePreview = matchedNotePreview,
                            isDarkTheme = isDarkTheme,
                            currentTimeMillis = currentTimeMillis,
                            showInlineProgress = showInlineLessonProgress,
                            bubbleConfig = bubbleCardConfig,
                            isEnded = isLessonEnded,
                            onClick = {
                                AppHapticManager.playClick()
                                selectedLessonIsEnded = isLessonEnded
                                selectedLessonDateStr = selectedDateFormatted
                                selectedLessonMatchedRule = matchedEndedRule
                                selectedLessonForSheet = lesson
                            },
                            onLongClick = {
                                noteLessonDateStr = selectedDateFormatted
                                noteLessonIsEnded = isLessonEnded
                                noteLessonMatchedRule = matchedEndedRule
                                noteLessonToAdd = lesson
                            },
                            onTeacherClick = { urlId, name ->
                                navigateToTarget(urlId)
                                saveHistory(listOf("teacher:$urlId|$name") + groupHistory.filter { it != name })
                            }
                        )
                    }
                }
            }
        }
        
        if (styleType == StyleType.Techno) {
            item {
                val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition()
                val alpha by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 0f,
                    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                        animation = androidx.compose.animation.core.tween(800),
                        repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                    ),
                    label = "BlinkingMatrixText"
                )
                Box(modifier = Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
                    val asciiArt = """
                  _        _      
  _ __ ___   __ _| |_ _ __(_)_  __
 | '_ ` _ \ / _` | __| '__| \ \/ /
 | | | | | | (_| | |_| |  | |>  < 
 |_| |_| |_|\__,_|\__|_|  |_/_/\_\
 
  _                   
 | |__   __ _ ___     
 | '_ \ / _` / __|    
 | | | | (_| \__ \    
 |_| |_|\__,_|___/    
 
  _   _  ___  _   _   
 | | | |/ _ \| | | |  
 | |_| | (_) | |_| |  
  \__, |\___/ \__,_|  
  |___/               
                    """.trimIndent()
                    Text(
                        text = asciiArt,
                        color = Color(0xFF00FF41).copy(alpha = alpha),
                        fontFamily = vt323FontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(lineHeight = 1.15.em)
                    )
                }
            }
        }
        }
    }

    noteLessonToAdd?.let { targetLesson ->
        val selectedDayCal = remember(selectedDayIndex) {
            java.util.Calendar.getInstance().apply {
                add(java.util.Calendar.DAY_OF_MONTH, -7 + selectedDayIndex)
            }
        }
        val currentDayStr = String.format("%02d.%02d.%04d", selectedDayCal.get(java.util.Calendar.DAY_OF_MONTH), selectedDayCal.get(java.util.Calendar.MONTH) + 1, selectedDayCal.get(java.util.Calendar.YEAR))
        val effectiveLessonDateStr = noteLessonDateStr?.takeIf { it.isNotBlank() } ?: currentDayStr
        val endableType = remember(targetLesson.lessonType) { normalizeEndableLessonType(targetLesson.lessonType) }
        val activeMatchedRule = remember(endedLessonRules, effectiveGroup, targetLesson, effectiveLessonDateStr) {
            findMatchingEndedRule(endedLessonRules, effectiveGroup, targetLesson, effectiveLessonDateStr)
        }
        val isTargetEnded = activeMatchedRule != null || noteLessonIsEnded
        val closeNoteDialog = {
            noteLessonToAdd = null
            noteLessonDateStr = null
            noteLessonIsEnded = false
            noteLessonMatchedRule = null
        }

        if (isTargetEnded) {
            val ruleForUndo = activeMatchedRule ?: noteLessonMatchedRule
            Dialog(onDismissRequest = closeNoteDialog) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MinCardBg)
                        .border(1.dp, MinBorder, RoundedCornerShape(18.dp))
                        .clickable {
                            AppHapticManager.playClick()
                            if (ruleForUndo != null) {
                                pendingEndAction = false to ruleForUndo
                            } else {
                                val fallbackYmd = parseLessonDateYmd(effectiveLessonDateStr) ?: 0
                                if (endableType != null && fallbackYmd > 0) {
                                    pendingEndAction = false to EndedLessonRule(
                                        target = effectiveGroup.trim(),
                                        subject = targetLesson.title.trim(),
                                        lessonType = endableType,
                                        subgroup = targetLesson.subgroup,
                                        fromDateYmd = fallbackYmd,
                                        fromDateStr = effectiveLessonDateStr
                                    )
                                }
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Restore,
                            contentDescription = null,
                            tint = MinAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        AutoResizedText(
                            text = "Отменить завершение",
                            color = MinTextPrimary,
                            fontSize = 15.sp,
                            minFontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        } else {
            var noteText by remember(targetLesson) { mutableStateOf("") }
            var isPinnedQuick by remember(targetLesson) { mutableStateOf(false) }
            val nextLessonTarget = remember(targetLesson, effectiveGroup, selectedSubgroup, selectedDayCal) {
                findNextLessonForSubject(
                    context = context,
                    group = effectiveGroup,
                    subject = targetLesson.title,
                    subgroup = selectedSubgroup,
                    baseCalendar = selectedDayCal,
                    afterTime = targetLesson.startTime.ifBlank { null }
                )
            }
            var targetDateStr by remember(targetLesson, effectiveLessonDateStr) {
                mutableStateOf(effectiveLessonDateStr)
            }
            var targetTimeStr by remember(targetLesson) {
                mutableStateOf(targetLesson.startTime.ifBlank { "09:00" })
            }
            var targetLessonTypeStr by remember(targetLesson) {
                mutableStateOf(targetLesson.lessonType)
            }

            Dialog(onDismissRequest = closeNoteDialog) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MinCardBg)
                            .border(1.dp, MinBorder, RoundedCornerShape(24.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Заметка • ${targetLesson.title}",
                                color = MinTextPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = closeNoteDialog, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = MinTextSecondary)
                            }
                        }

                        // Quick target date selector: Next Pair vs Selected Day
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (nextLessonTarget != null) {
                                val isNextSel = targetDateStr == nextLessonTarget.dateFormatted
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isNextSel) MinAccent.copy(alpha = 0.16f) else MinTextPrimary.copy(alpha = 0.06f))
                                        .border(1.dp, if (isNextSel) MinAccent else MinBorder, CircleShape)
                                        .clickable {
                                            AppHapticManager.playClick()
                                            targetDateStr = nextLessonTarget.dateFormatted
                                            targetTimeStr = nextLessonTarget.timeFormatted
                                            targetLessonTypeStr = nextLessonTarget.lessonType
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Outlined.EventAvailable, contentDescription = null, tint = if (isNextSel) MinAccent else MinTextSecondary, modifier = Modifier.size(15.dp))
                                    Text(
                                        "К след. паре (${nextLessonTarget.dateFormatted.take(5)})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isNextSel) MinAccent else MinTextPrimary
                                    )
                                }
                            }

                            val isCurrentDaySel = targetDateStr == effectiveLessonDateStr
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isCurrentDaySel) MinAccent.copy(alpha = 0.16f) else MinTextPrimary.copy(alpha = 0.06f))
                                    .border(1.dp, if (isCurrentDaySel) MinAccent else MinBorder, CircleShape)
                                    .clickable {
                                        AppHapticManager.playClick()
                                        targetDateStr = effectiveLessonDateStr
                                        targetTimeStr = targetLesson.startTime.ifBlank { "09:00" }
                                        targetLessonTypeStr = targetLesson.lessonType
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = if (isCurrentDaySel) MinAccent else MinTextSecondary, modifier = Modifier.size(14.dp))
                                Text(
                                    "Этот день (${effectiveLessonDateStr.take(5)})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isCurrentDaySel) MinAccent else MinTextPrimary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isPinnedQuick) Color(0xFFFF9500).copy(alpha = 0.16f) else MinTextPrimary.copy(alpha = 0.06f))
                                    .border(1.dp, if (isPinnedQuick) Color(0xFFFF9500) else MinBorder, CircleShape)
                                    .clickable {
                                        AppHapticManager.playClick()
                                        isPinnedQuick = !isPinnedQuick
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Outlined.PushPin, contentDescription = null, tint = if (isPinnedQuick) Color(0xFFFF9500) else MinTextSecondary, modifier = Modifier.size(14.dp))
                                Text(
                                    "Закрепить",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isPinnedQuick) Color(0xFFFF9500) else MinTextPrimary
                                )
                            }
                        }

                        val quickNoteInput = LocalAppInputColors.current
                        val quickNoteBg = if (quickNoteInput.containerColor != Color.Unspecified) quickNoteInput.containerColor else Color.Transparent
                        val quickNoteText = if (quickNoteInput.textColor != Color.Unspecified) quickNoteInput.textColor else MinTextPrimary
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            placeholder = { Text("Что нужно сделать к паре...", color = quickNoteText.copy(alpha = 0.55f), fontSize = 15.sp) },
                            textStyle = androidx.compose.material3.LocalTextStyle.current.copy(fontSize = 16.sp, color = quickNoteText),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = quickNoteText,
                                unfocusedTextColor = quickNoteText,
                                focusedBorderColor = MinAccent,
                                unfocusedBorderColor = MinBorder,
                                focusedContainerColor = quickNoteBg,
                                unfocusedContainerColor = quickNoteBg,
                                cursorColor = MinAccent
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MinTextPrimary.copy(alpha = 0.08f))
                                    .clickable(onClick = closeNoteDialog)
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AutoResizedText("Отмена", color = MinTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, minFontSize = 11.sp)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1.2f)
                                    .heightIn(min = 46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (noteText.isNotBlank()) MinAccent else MinTextPrimary.copy(alpha = 0.08f))
                                    .clickable(enabled = noteText.isNotBlank()) {
                                        AppHapticManager.playClick()
                                        val resolvedType = when {
                                            targetLessonTypeStr.contains("ЛР", true) -> "ЛР"
                                            targetLessonTypeStr.contains("ПЗ", true) -> "ПЗ"
                                            targetLessonTypeStr.contains("ЛК", true) -> "ЛК"
                                            else -> targetLessonTypeStr.take(4).trim()
                                        }
                                        val draftQuickNote = Note(
                                            subject = targetLesson.title,
                                            text = noteText.trim(),
                                            date = targetDateStr,
                                            time = targetTimeStr,
                                            isPinned = isPinnedQuick,
                                            lessonType = resolvedType
                                        )
                                        val syncedCalId = GoogleCalendarSync.syncNoteByDate(context, draftQuickNote)
                                        val newNote = draftQuickNote.copy(calendarEventId = syncedCalId)
                                        val currentNotesRaw = notesPrefs.getString("notes_data", "[]") ?: "[]"
                                        val type = object : com.google.gson.reflect.TypeToken<List<Note>>() {}.type
                                        val currentNotes: List<Note> = com.google.gson.Gson().fromJson(currentNotesRaw, type) ?: emptyList()
                                        val updatedNotes = currentNotes + newNote
                                        notesPrefs.edit().putString("notes_data", com.google.gson.Gson().toJson(updatedNotes)).apply()
                                        scheduleNotesVersion++
                                        closeNoteDialog()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Сохранить",
                                    color = if (noteText.isNotBlank()) MinCardBg else MinTextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    if (endableType != null) {
                        val dateYmd = parseLessonDateYmd(effectiveLessonDateStr)
                        if (dateYmd != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MinCardBg)
                                    .border(1.dp, MinBorder, RoundedCornerShape(18.dp))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        pendingEndAction = true to EndedLessonRule(
                                            target = effectiveGroup.trim(),
                                            subject = targetLesson.title.trim(),
                                            lessonType = endableType,
                                            subgroup = targetLesson.subgroup,
                                            fromDateYmd = dateYmd,
                                            fromDateStr = effectiveLessonDateStr
                                        )
                                    }
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.EventBusy,
                                        contentDescription = null,
                                        tint = MinTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    AutoResizedText(
                                        text = "Отметить как завершённые",
                                        color = MinTextPrimary,
                                        fontSize = 15.sp,
                                        minFontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingEndAction?.let { (isEnding, rule) ->
        val confirmBg = if (MinCardBg.alpha < 0.9f) {
            if (isDarkTheme) AppleTokens.Tile2 else AppleTokens.CanvasWhite
        } else {
            MinCardBg
        }
        val subgroupText = if (rule.subgroup > 0) ", ${rule.subgroup} подгр." else ""
        Dialog(onDismissRequest = { pendingEndAction = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = if (isDarkTheme) 24.dp else 12.dp, shape = RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(confirmBg)
                    .border(1.dp, MinBorder, RoundedCornerShape(24.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isEnding) "Отметить как завершённые?" else "Отменить завершение?",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MinTextPrimary
                    )
                    Text(
                        text = if (isEnding) {
                            "Занятия «${rule.subject}» (${rule.lessonType}$subgroupText) с ${rule.fromDateStr.take(5)} и далее будут отмечены как завершённые."
                        } else {
                            "Занятия «${rule.subject}» (${rule.lessonType}$subgroupText) вернутся в обычное состояние."
                        },
                        fontSize = 14.sp,
                        color = MinTextSecondary,
                        lineHeight = 19.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MinTextPrimary.copy(alpha = 0.08f))
                            .clickable {
                                AppHapticManager.playClick()
                                pendingEndAction = null
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AutoResizedText("Нет", color = MinTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, minFontSize = 11.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MinAccent)
                            .clickable {
                                AppHapticManager.playClick()
                                val nextRules = if (isEnding) {
                                    addOrMergeEndedLessonRule(endedLessonRules, rule)
                                } else {
                                    removeEndedLessonRule(endedLessonRules, rule)
                                }
                                updateEndedLessonRules(nextRules)
                                pendingEndAction = null
                                noteLessonToAdd = null
                                noteLessonDateStr = null
                                noteLessonIsEnded = false
                                noteLessonMatchedRule = null
                                selectedLessonForSheet = null
                                selectedLessonIsEnded = false
                                selectedLessonDateStr = null
                                selectedLessonMatchedRule = null
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AutoResizedText(
                            text = "Да",
                            color = if (MinAccent.luminance() > 0.65f) Color(0xFF1D1D1F) else Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            minFontSize = 11.sp
                        )
                    }
                }
            }
        }
    }

    selectedLessonForSheet?.let { lesson ->
        val fullLessonDetails = remember(lesson) {
            context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
                .getBoolean("full_lesson_details_enabled", false)
        }
        var displayedGroups by remember(lesson) {
            mutableStateOf(lesson.studentGroups)
        }
        LaunchedEffect(lesson) {
            if (lesson.teacherUrlId.isNotBlank()) {
                val resolved = BsuirApi.resolveAllGroupsForLesson(
                    teacherUrlId = lesson.teacherUrlId,
                    dayOfWeekInt = lesson.dayOfWeek,
                    startTime = lesson.startTime,
                    subjectTitle = lesson.title,
                    lessonType = lesson.lessonType,
                    fallbackGroups = lesson.studentGroups,
                    currentGroup = selectedGroup,
                    dateLesson = lesson.dateLesson
                )
                if (resolved.isNotEmpty() && resolved != displayedGroups) {
                    displayedGroups = resolved
                }
            }
        }

        // Lesson Details: always use Classic Center Dialog (even when Material Kit 3 style is enabled)
        val isM3Sheet = false
        val sheetBg = if (isM3Sheet) {
            if (isDarkTheme) Color(0xFF1D2027) else Color(0xFF21242C)
        } else {
            Color(0xFF161820).copy(alpha = 0.94f)
        }
        val sheetShape = if (isM3Sheet) {
            RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        } else {
            RoundedCornerShape(24.dp)
        }
        Dialog(
            onDismissRequest = { selectedLessonForSheet = null },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = { selectedLessonForSheet = null }
                    )
                    .padding(horizontal = if (isM3Sheet) 0.dp else 20.dp),
                contentAlignment = if (isM3Sheet) Alignment.BottomCenter else Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 680.dp)
                        .clip(sheetShape)
                        .background(sheetBg)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .then(if (isM3Sheet) Modifier.navigationBarsPadding() else Modifier)
                        .padding(horizontal = 22.dp, vertical = 14.dp)
                ) {
                    if (isM3Sheet) {
                        // M3 Drag Handle Pill
                        Box(
                            modifier = Modifier
                                .padding(bottom = 14.dp)
                                .size(width = 36.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.28f))
                        )
                    }

                    val fullTitle = lesson.subjectFullName.ifEmpty { lesson.title }
                    Text(
                        text = fullTitle,
                        fontSize = if (fullTitle.length > 35) 20.sp else if (fullTitle.length > 20) 22.sp else 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = androidx.compose.ui.graphics.Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = if (fullLessonDetails) Int.MAX_VALUE else 2,
                        overflow = if (fullLessonDetails) TextOverflow.Clip else TextOverflow.Ellipsis,
                        lineHeight = 1.2.em,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (lesson.lessonType.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MinAccent.copy(alpha = 0.18f))
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    lesson.lessonType,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MinAccent,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                    if (lesson.teacherFullName.isNotBlank() || lesson.teacherName.isNotBlank()) {
                        val tName = lesson.teacherFullName.ifBlank { lesson.teacherName }
                        var resolvedPhotoUrl by remember(lesson) {
                            val direct = lesson.teacherPhoto.takeIf { it.isNotBlank() && !it.endsWith("/photo/") }
                            val fromCache = direct ?: BsuirApi.getCachedAllEmployees().firstOrNull { e ->
                                (lesson.teacherUrlId.isNotBlank() && e.urlId.equals(lesson.teacherUrlId, ignoreCase = true)) ||
                                    e.fullName.equals(tName, ignoreCase = true) ||
                                    e.fio.equals(lesson.teacherName, ignoreCase = true)
                            }?.photoLink?.takeIf { it.isNotBlank() }
                            mutableStateOf(fromCache)
                        }
                        LaunchedEffect(lesson) {
                            if (resolvedPhotoUrl.isNullOrBlank()) {
                                val emps = BsuirApi.getAllEmployees()
                                val found = emps.firstOrNull { e ->
                                    (lesson.teacherUrlId.isNotBlank() && e.urlId.equals(lesson.teacherUrlId, ignoreCase = true)) ||
                                        e.fullName.equals(tName, ignoreCase = true) ||
                                        e.fio.equals(lesson.teacherName, ignoreCase = true)
                                }?.photoLink?.takeIf { it.isNotBlank() }
                                if (found != null) resolvedPhotoUrl = found
                            }
                        }
                        val openTeacherAction = {
                            if (lesson.teacherUrlId.isNotBlank()) {
                                navigateToTarget(lesson.teacherUrlId)
                                saveHistory(listOf("teacher:${lesson.teacherUrlId}|$tName") + groupHistory.filter { it != tName })
                                selectedLessonForSheet = null
                            }
                        }
                        Text("Преподаватель", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color(0xFFAAAAAA), textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(8.dp))
                        val avatarInitial = tName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(1.5.dp, if (lesson.teacherUrlId.isNotBlank()) MinAccent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.25f), CircleShape)
                                .then(if (lesson.teacherUrlId.isNotBlank()) Modifier.clickable { openTeacherAction() } else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                avatarInitial,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            resolvedPhotoUrl?.takeIf { it.isNotBlank() }?.let { photoUrl ->
                                val avatarReq = remember(photoUrl) {
                                    TeacherAvatarCache.avatarRequest(context, photoUrl)
                                }
                                coil.compose.AsyncImage(
                                    model = avatarReq,
                                    contentDescription = tName,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            tName,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (lesson.teacherUrlId.isNotBlank()) MinAccent else androidx.compose.ui.graphics.Color.White,
                            textAlign = TextAlign.Center,
                            modifier = if (lesson.teacherUrlId.isNotBlank()) Modifier.clickable { openTeacherAction() } else Modifier
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (lesson.auditory.isNotBlank()) {
                        Text("Аудитория", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color(0xFFAAAAAA), textAlign = TextAlign.Center)
                        Text("ауд. ${lesson.auditory}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Text("Время и подгруппа", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color(0xFFAAAAAA), textAlign = TextAlign.Center)
                    val sheetTimeRange = if (lesson.endTime.isNotBlank()) "${lesson.startTime} — ${lesson.endTime}" else lesson.startTime.ifBlank { "—" }
                    Text("$sheetTimeRange • ${if (lesson.subgroup == 0) "Вся группа" else "${lesson.subgroup} подгруппа"}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(10.dp))

                    if (lesson.isActive && !isExamOrConsultation(lesson) && !selectedLessonIsEnded) {
                        val sheetTimeBreakdown = remember(currentTimeMillis, lesson.startTime, lesson.endTime) {
                            try {
                                val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
                                val nowSec = nowCal.get(java.util.Calendar.HOUR_OF_DAY) * 3600 +
                                             nowCal.get(java.util.Calendar.MINUTE) * 60 +
                                             nowCal.get(java.util.Calendar.SECOND)

                                val sParts = lesson.startTime.split(":").map { it.trim().toInt() }
                                val eParts = lesson.endTime.split(":").map { it.trim().toInt() }
                                val startSec = sParts[0] * 3600 + sParts[1] * 60
                                val endSec = eParts[0] * 3600 + eParts[1] * 60

                                val totalSec = (endSec - startSec).coerceAtLeast(60)
                                val elapsedSec = (nowSec - startSec).coerceIn(0, totalSec)
                                val remainingSec = (endSec - nowSec).coerceAtLeast(0)
                                val remMinutes = (remainingSec + 59) / 60

                                val isStandardPair = totalSec >= 70 * 60
                                val halfDurationSec = if (isStandardPair) 40 * 60 else (totalSec - 5 * 60) / 2
                                val breakDurationSec = 5 * 60
                                val breakStartSec = halfDurationSec
                                val breakEndSec = breakStartSec + breakDurationSec

                                val isBreak: Boolean
                                val statusText: String

                                if (isStandardPair) {
                                    if (elapsedSec < breakStartSec) {
                                        val toBreakSec = breakStartSec - elapsedSec
                                        val toBreakMin = (toBreakSec + 59) / 60
                                        isBreak = false
                                        statusText = if (toBreakSec < 60) {
                                            "До конца пары: $remMinutes мин (перерыв через $toBreakSec сек)"
                                        } else {
                                            "До конца пары: $remMinutes мин (перерыв через $toBreakMin мин)"
                                        }
                                    } else if (elapsedSec < breakEndSec) {
                                        val breakRemSec = breakEndSec - elapsedSec
                                        val bMin = breakRemSec / 60
                                        val bSec = breakRemSec % 60
                                        val bStr = if (bMin > 0) "$bMin мин $bSec сек" else "$bSec сек"
                                        isBreak = true
                                        statusText = "Перерыв $bStr · До конца пары: $remMinutes мин"
                                    } else {
                                        isBreak = false
                                        statusText = if (remMinutes <= 3) {
                                            val rSec = remainingSec % 60
                                            "2-я часть • До конца пары: $remMinutes мин ($rSec сек)"
                                        } else {
                                            "2-я часть • До конца пары: $remMinutes мин"
                                        }
                                    }
                                } else {
                                    isBreak = false
                                    statusText = "До конца пары: $remMinutes мин"
                                }

                                val calculatedProg = (elapsedSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)
                                Triple(statusText, isBreak, calculatedProg)
                            } catch (e: Exception) {
                                val rem = ((1f - (lesson.progress ?: 0f)) * 85).toInt().coerceAtLeast(1)
                                Triple("До конца пары: $rem мин", false, lesson.progress ?: 0f)
                            }
                        }

                        val (stText, isBrk, actProg) = sheetTimeBreakdown
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = stText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isBrk) androidx.compose.ui.graphics.Color(0xFFFF9500) else MinAccent,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                                    val cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                                    val barBg = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.15f)
                                    val barColor = if (isBrk) androidx.compose.ui.graphics.Color(0xFFFF9500) else MinAccent
                                    drawRoundRect(color = barBg, size = size, cornerRadius = cornerRadius)
                                    val activeWidth = size.width * actProg.coerceIn(0f, 1f)
                                    if (activeWidth > 0f) {
                                        drawRoundRect(color = barColor, size = androidx.compose.ui.geometry.Size(activeWidth, size.height), cornerRadius = cornerRadius)
                                    }
                                    val notchX = size.width * (40f / 85f)
                                    drawRoundRect(
                                        color = androidx.compose.ui.graphics.Color(0xFF16171D),
                                        topLeft = androidx.compose.ui.geometry.Offset(notchX, 0f),
                                        size = androidx.compose.ui.geometry.Size(2.dp.toPx(), size.height)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (displayedGroups.isNotEmpty()) {
                        Text("Группы на занятии", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color(0xFFAAAAAA), textAlign = TextAlign.Center)
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            displayedGroups.forEach { grpName ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MinAccent.copy(alpha = 0.16f))
                                        .clickable {
                                            navigateToTarget(grpName)
                                            selectedLessonForSheet = null
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = grpName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MinAccent
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    val iisLessonNote = lesson.note?.trim()?.takeIf { it.isNotBlank() && !it.equals(lesson.title.trim(), ignoreCase = true) }
                    if (iisLessonNote != null) {
                        Text("Примечание ИИС", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color(0xFFAAAAAA), textAlign = TextAlign.Center)
                        Text(
                            text = iisLessonNote,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MinAccent,
                            textAlign = TextAlign.Center,
                            maxLines = if (fullLessonDetails) Int.MAX_VALUE else 5,
                            overflow = if (fullLessonDetails) TextOverflow.Clip else TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    val isInfoLesson = lesson.isAnnouncement || lesson.lessonType.equals("Инфо", ignoreCase = true)
                    if (lesson.dateLesson != null && !isInfoLesson) {
                        Text("Дата", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color(0xFFAAAAAA), textAlign = TextAlign.Center)
                        Text(formatExamDateHeader(lesson.dateLesson), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(10.dp))
                    } else {
                        if (lesson.weeks.isNotEmpty()) {
                            Text("Учебные недели", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color(0xFFAAAAAA), textAlign = TextAlign.Center)
                            Text(lesson.weeks.joinToString(", "), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White, textAlign = TextAlign.Center)
                        }

                        val formatShortLessonDate: (String?) -> String? = { raw ->
                            val trimmed = raw?.trim()?.takeIf { it.isNotBlank() }
                            if (trimmed == null) null else {
                                val parts = trimmed.split(".")
                                if (parts.size >= 2) "${parts[0].padStart(2, '0')}.${parts[1].padStart(2, '0')}" else trimmed
                            }
                        }
                        val firstDateStr = formatShortLessonDate(lesson.startLessonDate?.takeIf { it.isNotBlank() } ?: lesson.dateLesson)
                        val lastDateStr = formatShortLessonDate(lesson.endLessonDate?.takeIf { it.isNotBlank() } ?: lesson.dateLesson)
                        val datesDisplay = when {
                            firstDateStr != null && lastDateStr != null && firstDateStr != lastDateStr -> "$firstDateStr - $lastDateStr"
                            firstDateStr != null -> firstDateStr
                            lastDateStr != null -> lastDateStr
                            else -> null
                        }
                        if (datesDisplay != null) {
                            if (lesson.weeks.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            Text("Даты", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color(0xFFAAAAAA), textAlign = TextAlign.Center)
                            Text(datesDisplay, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White, textAlign = TextAlign.Center)
                        }
                        
                        val upcomingDates = remember(lesson) {
                            val dates = mutableListOf<Pair<Int, String>>()
                            val cal = java.util.Calendar.getInstance()
                            for (offset in 1..75) {
                                val info = getBsuirWeekForCalendarDay(7 + offset)
                                val dow = info.first
                                val w = info.second
                                if (dow == lesson.dayOfWeek && (lesson.weeks.isEmpty() || lesson.weeks.contains(w))) {
                                    val itemCal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_MONTH, offset) }
                                    val dateStr = String.format("%02d.%02d", itemCal.get(java.util.Calendar.DAY_OF_MONTH), itemCal.get(java.util.Calendar.MONTH) + 1)
                                    dates.add((7 + offset) to dateStr)
                                    if (dates.size == 3) break
                                }
                            }
                            dates
                        }
                        if (upcomingDates.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Ближайшие занятия", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color(0xFFEEEEEE), textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                upcomingDates.forEach { (targetIndex, dateStr) ->
                                    Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).border(2.dp, MinTextPrimary, RoundedCornerShape(8.dp)).clickable {
                                        selectedDayIndex = targetIndex
                                        selectedLessonForSheet = null
                                    }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                        Text(dateStr, fontSize = 20.sp, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    val sheetEndableType = remember(lesson.lessonType) { normalizeEndableLessonType(lesson.lessonType) }
                    val sheetEffectiveDateStr = selectedLessonDateStr?.takeIf { it.isNotBlank() }
                        ?: lesson.dateLesson?.takeIf { it.isNotBlank() }
                        ?: selectedDateFormatted
                    val sheetMatchedRule = remember(endedLessonRules, effectiveGroup, lesson, sheetEffectiveDateStr) {
                        findMatchingEndedRule(endedLessonRules, effectiveGroup, lesson, sheetEffectiveDateStr)
                    }
                    val isSheetEnded = sheetMatchedRule != null || selectedLessonIsEnded
                    val addNoteFg = if (MinAccent.luminance() > 0.56f) Color(0xFF151820) else Color.White

                    if (!isSheetEnded) {
                        Spacer(modifier = Modifier.height(16.dp))
                        val addNoteInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        val addNotePressed by addNoteInteraction.collectIsPressedAsState()
                        val addNoteCorner by androidx.compose.animation.core.animateDpAsState(
                            targetValue = if (addNotePressed) 14.dp else 26.dp,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                            label = "m3AddNoteCorner"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(addNoteCorner))
                                .background(MinAccent)
                                .clickable(
                                    interactionSource = addNoteInteraction,
                                    indication = null
                                ) {
                                    AppHapticManager.playClick()
                                    val target = lesson
                                    selectedLessonForSheet = null
                                    noteLessonDateStr = sheetEffectiveDateStr
                                    noteLessonIsEnded = false
                                    noteLessonMatchedRule = null
                                    noteLessonToAdd = target
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "+ Добавить заметку к паре",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = addNoteFg
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (sheetEndableType != null) {
                        val sheetDateYmd = parseLessonDateYmd(sheetEffectiveDateStr)
                        val endBtnInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        val endBtnPressed by endBtnInteraction.collectIsPressedAsState()
                        val endBtnCorner by androidx.compose.animation.core.animateDpAsState(
                            targetValue = if (endBtnPressed) 14.dp else 26.dp,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                            label = "m3EndLessonCorner"
                        )
                        Spacer(modifier = Modifier.height(if (isSheetEnded) 16.dp else 4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(endBtnCorner))
                                .background(MinAccent)
                                .clickable(
                                    interactionSource = endBtnInteraction,
                                    indication = null
                                ) {
                                    AppHapticManager.playClick()
                                    if (isSheetEnded) {
                                        val ruleToUndo = sheetMatchedRule ?: selectedLessonMatchedRule
                                        if (ruleToUndo != null) {
                                            pendingEndAction = false to ruleToUndo
                                        } else if (sheetDateYmd != null) {
                                            pendingEndAction = false to EndedLessonRule(
                                                target = effectiveGroup.trim(),
                                                subject = lesson.title.trim(),
                                                lessonType = sheetEndableType,
                                                subgroup = lesson.subgroup,
                                                fromDateYmd = sheetDateYmd,
                                                fromDateStr = sheetEffectiveDateStr
                                            )
                                        }
                                    } else if (sheetDateYmd != null) {
                                        pendingEndAction = true to EndedLessonRule(
                                            target = effectiveGroup.trim(),
                                            subject = lesson.title.trim(),
                                            lessonType = sheetEndableType,
                                            subgroup = lesson.subgroup,
                                            fromDateYmd = sheetDateYmd,
                                            fromDateStr = sheetEffectiveDateStr
                                        )
                                    }
                                }
                                .padding(vertical = 14.dp, horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSheetEnded) Icons.Outlined.Restore else Icons.Outlined.EventBusy,
                                    contentDescription = null,
                                    tint = addNoteFg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isSheetEnded) "Отменить завершение" else "Отметить как завершённые",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = addNoteFg
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (!isInfoLesson) {
                        Spacer(modifier = Modifier.height(10.dp))
                        SubjectMaterialsSection(
                            subjectTitle = lesson.title,
                            subjectFullName = lesson.subjectFullName,
                            accentColor = MinAccent
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
    }
    }

    // -------------------------------------------------------------
    // Ergonomic Side Vertical Date Slider (Apple Floating Date Rail)
    // -------------------------------------------------------------
    if (!isSessionMode) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val railWidthPx = with(density) { (80f * density.fontScale.coerceIn(1f, 1.32f)).dp.toPx() }
        val railOffsetPx by animateFloatAsState(
            targetValue = if (isDateRailVisible) 0f else railWidthPx,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f),
            label = "dateRailOffset"
        )

        // 1. Sliding Date Rail Container (swipes right to hide)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .offset { androidx.compose.ui.unit.IntOffset(x = kotlin.math.round(railOffsetPx).toInt(), y = 0) }
                .padding(top = 16.dp, bottom = 40.dp, end = 2.dp)
                .pointerInput(isDateRailVisible) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                            var totalX = 0f
                            var totalY = 0f
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val dx = change.position.x - change.previousPosition.x
                                val dy = change.position.y - change.previousPosition.y
                                totalX += dx
                                totalY += dy
                                if (totalX > 25f && kotlin.math.abs(totalX) > kotlin.math.abs(totalY) && isDateRailVisible) {
                                    change.consume()
                                    AppHapticManager.playClick()
                                    isDateRailVisible = false
                                    schedulePrefs.edit().putBoolean("date_rail_visible", false).apply()
                                    break
                                }
                            }
                        }
                    }
                },
            contentAlignment = Alignment.CenterEnd
        ) {
            AppleVerticalDateRail(
                days = days,
                weekDays = weekDays,
                selectedDayIndex = selectedDayIndex,
                onDaySelected = { index ->
                    if (index != selectedDayIndex) {
                        AppHapticManager.playTick()
                    }
                    selectedDayIndex = index
                    if (fullWeeklyScheduleEnabled && !isSessionMode) {
                        val (rawDow, rawWeek) = getBsuirWeekForCalendarDay(index)
                        val (targetDow, targetWeek) = if (rawDow == 7) {
                            getBsuirWeekForCalendarDay((index + 1).coerceAtMost(90))
                        } else {
                            rawDow to rawWeek
                        }
                        val targetLazyIdx = fullWeeklyPairToItemIndex[targetWeek to targetDow] ?: 1
                        isProgrammaticScroll = true
                        scheduleScrollScope.launch {
                            try {
                                scheduleListState.animateScrollToItem(targetLazyIdx)
                            } finally {
                                isProgrammaticScroll = false
                            }
                        }
                    } else if (weeklyScrollScheduleEnabled && !isSessionMode) {
                        val targetLazyIdx = weeklyDayToItemIndex[index] ?: 1
                        isProgrammaticScroll = true
                        scheduleScrollScope.launch {
                            try {
                                scheduleListState.animateScrollToItem(targetLazyIdx)
                            } finally {
                                isProgrammaticScroll = false
                            }
                        }
                    }
                },
                isDarkTheme = isDarkTheme,
                selectedColor = MinAccent,
                todayIndex = 7
            )
        }

        // 2. Edge return trigger zone & subtle Apple handle when hidden (swipes left or taps to return)
        AnimatedVisibility(
            visible = !isDateRailVisible,
            enter = androidx.compose.animation.fadeIn(tween(200)),
            exit = androidx.compose.animation.fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(48.dp)
                    .pointerInput(isDateRailVisible) {
                        awaitPointerEventScope {
                            while (true) {
                                val down = awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                                var totalX = 0f
                                var totalY = 0f
                                while (true) {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val dx = change.position.x - change.previousPosition.x
                                    val dy = change.position.y - change.previousPosition.y
                                    totalX += dx
                                    totalY += dy
                                    if (totalX < -25f && kotlin.math.abs(totalX) > kotlin.math.abs(totalY) && !isDateRailVisible) {
                                        change.consume()
                                        AppHapticManager.playClick()
                                        isDateRailVisible = true
                                        schedulePrefs.edit().putBoolean("date_rail_visible", true).apply()
                                        break
                                    }
                                }
                            }
                        }
                    }
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            AppHapticManager.playClick()
                            isDateRailVisible = true
                            schedulePrefs.edit().putBoolean("date_rail_visible", true).apply()
                        }
                    ),
                contentAlignment = Alignment.CenterEnd
            ) {
                // Subtle Apple edge pill handle
                Box(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(width = 4.dp, height = 48.dp)
                        .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                        .background(
                            if (isDarkTheme) Color.White.copy(alpha = 0.35f)
                            else Color.Black.copy(alpha = 0.25f)
                        )
                )
            }
        }
    }

    // Quick floating "Сегодня" M3 Expressive tonal pill (bottom-left)
    AnimatedVisibility(
        visible = selectedDayIndex != 7 && !isSessionMode && floatingPillsVisible,
        enter = androidx.compose.animation.fadeIn(tween(180)) + androidx.compose.animation.slideInVertically(tween(220)) { it / 2 },
        exit = androidx.compose.animation.fadeOut(tween(160)) + androidx.compose.animation.slideOutVertically(tween(180)) { it / 2 },
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(bottom = 28.dp, start = 20.dp)
    ) {
        val isM3Pills = LocalMaterialKit3Enabled.current
        val todayInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val todayPressed by todayInteraction.collectIsPressedAsState()
        val todayCorner by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (!isM3Pills) AppleTokens.RadiusPill else if (todayPressed) 12.dp else 24.dp,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
            label = "todayM3Corner"
        )
        val todayScale by animateFloatAsState(
            targetValue = if (isM3Pills && todayPressed) 0.95f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
            label = "todayM3Scale"
        )
        val todayBg = if (isM3Pills) {
            if (isDarkTheme) Color(0xFF222836).copy(alpha = 0.96f) else Color(0xFFE4EBF8).copy(alpha = 0.97f)
        } else {
            if (isDarkTheme) Color(0xFF1C1E28).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.95f)
        }
        Box(
            modifier = Modifier
                .scale(todayScale)
                .shadow(
                    elevation = if (isDarkTheme) 12.dp else 6.dp,
                    shape = RoundedCornerShape(todayCorner),
                    ambientColor = Color.Black.copy(alpha = 0.18f)
                )
                .clip(RoundedCornerShape(todayCorner))
                .background(todayBg)
                .clickable(
                    interactionSource = todayInteraction,
                    indication = null
                ) {
                    AppHapticManager.playTick()
                    selectedDayIndex = 7
                    if (fullWeeklyScheduleEnabled || weeklyScrollScheduleEnabled) {
                        val todayIdx = if (fullWeeklyScheduleEnabled) {
                            val (td, tw) = getBsuirWeekForCalendarDay(7)
                            fullWeeklyPairToItemIndex[tw to td] ?: 1
                        } else {
                            weeklyDayToItemIndex[7] ?: 1
                        }
                        isProgrammaticScroll = true
                        scheduleScrollScope.launch {
                            try {
                                scheduleListState.animateScrollToItem(todayIdx)
                            } finally {
                                isProgrammaticScroll = false
                            }
                        }
                    } else {
                        scheduleScrollScope.launch {
                            scheduleListState.animateScrollToItem(0)
                        }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Today,
                    contentDescription = "Сегодня",
                    tint = MinAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Сегодня",
                    style = AppleTypography.bodyStrong().copy(fontSize = 14.sp),
                    color = MinTextPrimary
                )
            }
        }
    }

    val hasSession = isSessionMode || isSessionPeriodActive(sessionPeriod.first, sessionPeriod.second, sessionExams)
    AnimatedVisibility(
        visible = hasSession && (floatingPillsVisible || isSessionMode),
        enter = androidx.compose.animation.fadeIn(tween(180)) + androidx.compose.animation.slideInVertically(tween(220)) { it / 2 },
        exit = androidx.compose.animation.fadeOut(tween(160)) + androidx.compose.animation.slideOutVertically(tween(180)) { it / 2 },
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = 28.dp, end = 20.dp)
    ) {
        val isM3SessionFab = LocalMaterialKit3Enabled.current
        val fabInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val fabPressed by fabInteraction.collectIsPressedAsState()
        val fabScale by animateFloatAsState(
            targetValue = if (fabPressed) 0.95f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
            label = "sessionFabScale"
        )
        val fabCorner by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (!isM3SessionFab) AppleTokens.RadiusPill else if (fabPressed) 12.dp else 20.dp,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
            label = "sessionFabM3Corner"
        )

        val sessionBtnColors = LocalAppButtonColors.current
        val sessionFabBg = if (sessionBtnColors.containerColor != Color.Unspecified) sessionBtnColors.containerColor else MinAccent
        val sessionFabFg = if (sessionBtnColors.contentColor != Color.Unspecified) sessionBtnColors.contentColor else Color.White
        Box(
            modifier = Modifier
                .scale(fabScale)
                .shadow(
                    elevation = if (isDarkTheme) 14.dp else 8.dp,
                    shape = RoundedCornerShape(fabCorner),
                    spotColor = sessionFabBg.copy(alpha = 0.45f),
                    ambientColor = Color.Black.copy(alpha = 0.2f)
                )
                .clip(RoundedCornerShape(fabCorner))
                .background(sessionFabBg)
                .clickable(
                    interactionSource = fabInteraction,
                    indication = null,
                    onClick = {
                        AppHapticManager.playClick()
                        isSessionMode = !isSessionMode
                    }
                )
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isSessionMode) Icons.Outlined.CalendarToday else Icons.Outlined.School,
                    contentDescription = if (isSessionMode) "Расписание" else "Сессия",
                    tint = sessionFabFg,
                    modifier = Modifier.size(19.dp)
                )
                AutoResizedText(
                    text = if (isSessionMode) "Расписание" else "Сессия",
                    style = AppleTypography.bodyStrong(),
                    fontSize = 14.5.sp,
                    minFontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = sessionFabFg,
                    maxLines = 1
                )
            }
        }
    }

    if (showScheduleSettings) {
        val transition = rememberInfiniteTransition(label = "glassSettingsShimmer")
        val shimmerAlpha by transition.animateFloat(
            initialValue = 0.20f,
            targetValue = 0.50f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "settingsShimmerAlpha"
        )

        AlertDialog(
            onDismissRequest = { showScheduleSettings = false },
            title = {
                AutoResizedText(
                    "Настройки расписания",
                    fontSize = 26.sp,
                    minFontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = androidx.compose.ui.graphics.Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Подгруппа", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White)
                    Spacer(modifier = Modifier.height(16.dp))

                    val subgroupOptions = listOf("Все", "1 подгр.", "2 подгр.")
                    val targetSubgroup = selectedSubgroup.coerceIn(0, 2)
                    val animatedSubgroup by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = targetSubgroup.toFloat(),
                        animationSpec = androidx.compose.animation.core.spring(
                            dampingRatio = 0.52f,
                            stiffness = 200f
                        ),
                        label = "subgroupDroplet"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        val subgroupScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.45f)
                        val itemHeightDp = (54f * subgroupScale).dp
                        val itemSpacingDp = 10.dp
                        val stepDp = itemHeightDp + itemSpacingDp
                        val stepPx = with(androidx.compose.ui.platform.LocalDensity.current) { stepDp.toPx() }

                        // 1. Sliding Outline Box
                        if (styleType != StyleType.Techno) {
                            val velocity = (targetSubgroup - animatedSubgroup)
                            val absVel = kotlin.math.abs(velocity).coerceIn(0f, 2.5f)

                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        translationY = animatedSubgroup * stepPx
                                        scaleY = 1f + 0.30f * absVel
                                        scaleX = 1f / kotlin.math.sqrt(1f + 0.30f * absVel)
                                    }
                                    .fillMaxWidth()
                                    .height(itemHeightDp)
                                    .background(Color.Transparent, RoundedCornerShape(16.dp))
                                    .border(2.dp, MinAccent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            )
                        }

                        // 2. Subgroup options track
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(itemSpacingDp)
                        ) {
                            subgroupOptions.forEachIndexed { index, title ->
                                val isSelected = selectedSubgroup == index
                                val targetTextColor = when {
                                    styleType == StyleType.Techno -> if (isSelected) Color(0xFF00FF41) else Color(0xFF00FF41).copy(alpha = 0.7f)
                                    isSelected -> Color.White
                                    else -> Color.White.copy(alpha = 0.6f)
                                }
                                val textColor by animateColorAsState(targetValue = targetTextColor, animationSpec = tween(250))

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(itemHeightDp)
                                        .clip(RoundedCornerShape(if (styleType == StyleType.Techno) 6.dp else 16.dp))
                                        .then(
                                            if (styleType == StyleType.Techno) {
                                                Modifier
                                            } else {
                                                Modifier.background(Color.Transparent)
                                            }
                                        )
                                        .drawWithContent {
                                            if (styleType == StyleType.Techno) {
                                                val r = 6.dp.toPx()
                                                val cornerR = androidx.compose.ui.geometry.CornerRadius(r, r)
                                                if (isSelected) {
                                                    drawRoundRect(
                                                        color = Color(0xFF00FF41).copy(alpha = 0.18f),
                                                        cornerRadius = cornerR
                                                    )
                                                    drawRoundRect(
                                                        color = Color(0xFF00FF41),
                                                        cornerRadius = cornerR,
                                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                                                    )
                                                } else {
                                                    drawRoundRect(
                                                        color = Color(0xFF00FF41).copy(alpha = 0.3f),
                                                        cornerRadius = cornerR,
                                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                                                    )
                                                }
                                            }
                                            drawContent()
                                        }
                                        .clickable {
                                            AppHapticManager.playClick()
                                            onSubgroupChange(index)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        title,
                                        fontSize = 22.sp,
                                        color = textColor,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Bold,
                                        fontFamily = if (styleType == StyleType.Techno) vt323FontFamily else null
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            containerColor = androidx.compose.ui.graphics.Color.Transparent
        )
    }
    }
}

internal const val PREF_ENDED_LESSON_RULES = "ended_lessons_rules"

internal data class EndedLessonRule(
    val target: String,
    val subject: String,
    val lessonType: String,
    val subgroup: Int,
    val fromDateYmd: Int,
    val fromDateStr: String
)

private fun normalizeEndableLessonType(rawType: String?): String? {
    val clean = rawType?.trim()?.uppercase().orEmpty()
    return when {
        clean == "ЛК" || clean.contains("ЛЕКЦ") -> "ЛК"
        clean == "ПЗ" || clean.contains("ПРАКТ") -> "ПЗ"
        clean == "ЛР" || clean.contains("ЛАБ") -> "ЛР"
        else -> null
    }
}

private fun parseLessonDateYmd(dateStr: String?): Int? {
    if (dateStr.isNullOrBlank()) return null
    val parts = dateStr.trim().split(".")
    if (parts.size != 3) return null
    val d = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val y = parts[2].toIntOrNull() ?: return null
    return y * 10000 + m * 100 + d
}

private fun loadEndedLessonRules(prefs: android.content.SharedPreferences): List<EndedLessonRule> {
    val raw = prefs.getString(PREF_ENDED_LESSON_RULES, null) ?: return emptyList()
    return try {
        val type = object : com.google.gson.reflect.TypeToken<List<EndedLessonRule>>() {}.type
        com.google.gson.Gson().fromJson<List<EndedLessonRule>>(raw, type) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveEndedLessonRules(prefs: android.content.SharedPreferences, rules: List<EndedLessonRule>) {
    try {
        prefs.edit().putString(PREF_ENDED_LESSON_RULES, com.google.gson.Gson().toJson(rules)).apply()
    } catch (_: Exception) {}
}

private fun findMatchingEndedRule(
    rules: List<EndedLessonRule>,
    target: String,
    lesson: Lesson,
    dateStr: String?
): EndedLessonRule? {
    if (rules.isEmpty()) return null
    val endableType = normalizeEndableLessonType(lesson.lessonType) ?: return null
    val dateYmd = parseLessonDateYmd(dateStr) ?: return null
    val cleanTarget = target.trim()
    val cleanSubject = lesson.title.trim()
    return rules
        .filter { rule ->
            rule.target.equals(cleanTarget, ignoreCase = true) &&
                rule.subject.equals(cleanSubject, ignoreCase = true) &&
                rule.lessonType == endableType &&
                (rule.subgroup == 0 || rule.subgroup == lesson.subgroup) &&
                dateYmd >= rule.fromDateYmd
        }
        .minByOrNull { it.fromDateYmd }
}

private fun addOrMergeEndedLessonRule(
    rules: List<EndedLessonRule>,
    newRule: EndedLessonRule
): List<EndedLessonRule> {
    val sameKey = rules.filter {
        it.target.equals(newRule.target, ignoreCase = true) &&
            it.subject.equals(newRule.subject, ignoreCase = true) &&
            it.lessonType == newRule.lessonType &&
            it.subgroup == newRule.subgroup
    }
    val existingEarliest = sameKey.minByOrNull { it.fromDateYmd }
    val others = rules.filterNot { it in sameKey }
    val kept = if (existingEarliest != null && existingEarliest.fromDateYmd <= newRule.fromDateYmd) {
        existingEarliest
    } else {
        newRule
    }
    return others + kept
}

private fun removeEndedLessonRule(
    rules: List<EndedLessonRule>,
    targetRule: EndedLessonRule
): List<EndedLessonRule> {
    return rules.filterNot {
        it.target.equals(targetRule.target, ignoreCase = true) &&
            it.subject.equals(targetRule.subject, ignoreCase = true) &&
            it.lessonType == targetRule.lessonType &&
            (it.subgroup == targetRule.subgroup || it.subgroup == 0) &&
            it.fromDateYmd <= targetRule.fromDateYmd
    }
}

internal fun formatImageCacheSize(bytes: Long): String {
    if (bytes <= 0L) return "0 Б"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(java.util.Locale.US, "%.0f КБ", kb.coerceAtLeast(1.0))
    val mb = kb / 1024.0
    return String.format(java.util.Locale.US, "%.1f МБ", mb)
}

private data class ScheduleInfoTarget(
    val isGroup: Boolean,
    val targetId: String,
    val fallbackTitle: String
)

private fun resolveEmployeePhotoUrl(emp: BsuirEmployee?): String? {
    if (emp == null) return null
    val direct = TeacherAvatarCache.normalizeUrl(emp.photoLink)
    if (direct != null) return direct
    return emp.id?.takeIf { it > 0 }?.let { "https://iis.bsuir.by/api/v1/employees/photo/$it" }
}

private fun mergeGroupInfo(primary: BsuirStudentGroup?, fallback: BsuirStudentGroup?): BsuirStudentGroup? {
    if (primary == null) return fallback
    if (fallback == null) return primary
    return BsuirStudentGroup(
        name = primary.name?.takeIf { it.isNotBlank() } ?: fallback.name,
        facultyAbbrev = primary.facultyAbbrev?.takeIf { it.isNotBlank() } ?: fallback.facultyAbbrev,
        specialityAbbrev = primary.specialityAbbrev?.takeIf { it.isNotBlank() } ?: fallback.specialityAbbrev,
        course = primary.course?.takeIf { it > 0 } ?: fallback.course,
        id = primary.id ?: fallback.id,
        specialityName = primary.specialityName?.takeIf { it.isNotBlank() } ?: fallback.specialityName
    )
}

private fun mergeEmployeeInfo(primary: BsuirEmployee?, fallback: BsuirEmployee?): BsuirEmployee? {
    if (primary == null) return fallback
    if (fallback == null) return primary
    return BsuirEmployee(
        firstName = primary.firstName?.takeIf { it.isNotBlank() } ?: fallback.firstName,
        lastName = primary.lastName?.takeIf { it.isNotBlank() } ?: fallback.lastName,
        middleName = primary.middleName?.takeIf { it.isNotBlank() } ?: fallback.middleName,
        photoLink = primary.photoLink?.takeIf { it.isNotBlank() } ?: fallback.photoLink,
        degree = primary.degree?.takeIf { it.isNotBlank() } ?: fallback.degree,
        rank = primary.rank?.takeIf { it.isNotBlank() } ?: fallback.rank,
        id = primary.id ?: fallback.id,
        urlId = primary.urlId?.takeIf { it.isNotBlank() } ?: fallback.urlId,
        fio = primary.fio?.takeIf { it.isNotBlank() } ?: fallback.fio,
        academicDepartment = primary.academicDepartment?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
            ?: fallback.academicDepartment
    )
}

@Composable
private fun ScheduleInfoDetailRow(
    label: String,
    value: String,
    minTextPrimary: Color,
    minTextSecondary: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = minTextSecondary,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = minTextPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ScheduleTargetInfoDialog(
    target: ScheduleInfoTarget,
    allGroups: List<BsuirStudentGroup>,
    allEmployees: List<BsuirEmployee>,
    minCardBg: Color,
    minBorder: Color,
    minTextPrimary: Color,
    minTextSecondary: Color,
    currentAccent: Color,
    isDarkTheme: Boolean,
    isDefault: Boolean = false,
    onToggleDefault: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val popupBg = if (minCardBg.alpha < 0.9f) {
        if (isDarkTheme) AppleTokens.Tile2 else AppleTokens.CanvasWhite
    } else {
        minCardBg
    }

    var groupInfo by remember(target) {
        mutableStateOf<BsuirStudentGroup?>(
            if (target.isGroup) {
                val fromMemory = allGroups.firstOrNull { it.name.equals(target.targetId, ignoreCase = true) }
                val fromSaved = BsuirApi.getCachedGroupInfo(target.targetId)
                val fromSched = BsuirApi.getCachedGroupSchedule(target.targetId)?.studentGroupDto
                mergeGroupInfo(mergeGroupInfo(fromMemory, fromSched), fromSaved)
            } else null
        )
    }
    var employeeInfo by remember(target) {
        mutableStateOf<BsuirEmployee?>(
            if (!target.isGroup) {
                val fromMemory = allEmployees.firstOrNull {
                    it.urlId.equals(target.targetId, ignoreCase = true) ||
                        it.fullName.equals(target.fallbackTitle, ignoreCase = true)
                }
                val fromSaved = BsuirApi.getCachedEmployeeInfo(target.targetId)
                val fromSched = BsuirApi.getCachedEmployeeSchedule(target.targetId)?.employeeDto
                mergeEmployeeInfo(mergeEmployeeInfo(fromMemory, fromSched), fromSaved)
            } else null
        )
    }
    var isLoading by remember(target) { mutableStateOf(false) }
    var fullScreenPhotoUrl by remember(target) { mutableStateOf<String?>(null) }

    LaunchedEffect(target) {
        if (target.isGroup) {
            val cachedAll = withContext(Dispatchers.IO) {
                val fromAll = BsuirApi.getCachedAllGroups().firstOrNull { it.name.equals(target.targetId, ignoreCase = true) }
                val fromSaved = BsuirApi.getCachedGroupInfo(target.targetId)
                val fromSched = BsuirApi.getCachedGroupSchedule(target.targetId)?.studentGroupDto
                mergeGroupInfo(mergeGroupInfo(mergeGroupInfo(groupInfo, fromAll), fromSched), fromSaved)
            }
            if (cachedAll != null) {
                groupInfo = cachedAll
                withContext(Dispatchers.IO) { BsuirApi.saveGroupInfo(cachedAll) }
            }
            val needsFetch = cachedAll == null ||
                cachedAll.specialityName.isNullOrBlank() ||
                cachedAll.facultyAbbrev.isNullOrBlank()
            if (needsFetch) {
                isLoading = cachedAll == null
                val fetched = withContext(Dispatchers.IO) {
                    val fromSched = BsuirApi.getGroupSchedule(target.targetId)?.studentGroupDto
                    val base = mergeGroupInfo(fromSched, cachedAll)
                    val resolved = if (base == null || base.specialityName.isNullOrBlank()) {
                        val fromAllLive = BsuirApi.getAllGroups().firstOrNull { it.name.equals(target.targetId, ignoreCase = true) }
                        mergeGroupInfo(fromAllLive, base)
                    } else base
                    if (resolved != null) BsuirApi.saveGroupInfo(resolved)
                    resolved
                }
                if (fetched != null) groupInfo = fetched
                isLoading = false
            }
        } else {
            val cachedAll = withContext(Dispatchers.IO) {
                val fromAll = BsuirApi.getCachedAllEmployees().firstOrNull {
                    it.urlId.equals(target.targetId, ignoreCase = true) ||
                        it.fullName.equals(target.fallbackTitle, ignoreCase = true)
                }
                val fromSaved = BsuirApi.getCachedEmployeeInfo(target.targetId)
                val fromSched = BsuirApi.getCachedEmployeeSchedule(target.targetId)?.employeeDto
                mergeEmployeeInfo(mergeEmployeeInfo(mergeEmployeeInfo(employeeInfo, fromAll), fromSched), fromSaved)
            }
            if (cachedAll != null) {
                employeeInfo = cachedAll
                withContext(Dispatchers.IO) { BsuirApi.saveEmployeeInfo(cachedAll) }
            }
            val needsFetch = cachedAll == null ||
                resolveEmployeePhotoUrl(cachedAll).isNullOrBlank() ||
                cachedAll.academicDepartment.isNullOrEmpty()
            if (needsFetch) {
                isLoading = cachedAll == null
                val fetched = withContext(Dispatchers.IO) {
                    val fromSched = BsuirApi.getEmployeeSchedule(target.targetId)?.employeeDto
                    val base = mergeEmployeeInfo(fromSched, cachedAll)
                    val resolved = if (base == null || resolveEmployeePhotoUrl(base).isNullOrBlank()) {
                        val fromAllLive = BsuirApi.getAllEmployees().firstOrNull {
                            it.urlId.equals(target.targetId, ignoreCase = true) ||
                                it.fullName.equals(target.fallbackTitle, ignoreCase = true)
                        }
                        mergeEmployeeInfo(fromAllLive, base)
                    } else base
                    if (resolved != null) BsuirApi.saveEmployeeInfo(resolved)
                    resolved
                }
                if (fetched != null) employeeInfo = fetched
                isLoading = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = if (isDarkTheme) 24.dp else 12.dp, shape = RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(popupBg)
                .border(1.dp, minBorder, RoundedCornerShape(24.dp))
                .padding(22.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (target.isGroup) {
                val grp = groupInfo
                val title = grp?.name?.takeIf { it.isNotBlank() } ?: target.fallbackTitle
                val course = grp?.course ?: 0
                val faculty = grp?.facultyAbbrev?.trim().orEmpty()
                val specName = grp?.specialityName?.trim().orEmpty()
                val specCode = grp?.specialityAbbrev?.trim().orEmpty()
                val hasExtraDetails = faculty.isNotBlank() || specName.isNotBlank() || specCode.isNotBlank()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = minTextPrimary
                        )
                        if (course > 0) {
                            Text(
                                text = "$course курс",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = currentAccent
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Закрыть",
                            tint = minTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = minBorder.copy(alpha = 0.6f), thickness = 1.dp)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (faculty.isNotBlank()) {
                        ScheduleInfoDetailRow("Факультет", faculty, minTextPrimary, minTextSecondary)
                    }
                    if (specName.isNotBlank()) {
                        ScheduleInfoDetailRow("Специальность", specName, minTextPrimary, minTextSecondary)
                    }
                    if (specCode.isNotBlank()) {
                        ScheduleInfoDetailRow("Код", specCode, minTextPrimary, minTextSecondary)
                    }
                    if (!hasExtraDetails) {
                        if (isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = currentAccent
                                )
                            }
                        } else {
                            Text(
                                text = "Дополнительная информация отсутствует",
                                fontSize = 14.sp,
                                color = minTextSecondary
                            )
                        }
                    }
                }
            } else {
                val emp = employeeInfo
                val fullName = emp?.fullName?.takeIf { it.isNotBlank() }
                    ?: emp?.fio?.takeIf { it.isNotBlank() }
                    ?: target.fallbackTitle
                val rank = emp?.rank?.trim().orEmpty()
                val degree = emp?.degree?.trim().orEmpty()
                val departments = emp?.academicDepartment?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
                val photoUrl = remember(emp) { resolveEmployeePhotoUrl(emp) }
                val hasExtraDetails = degree.isNotBlank() || departments.isNotEmpty()
                var photoLoaded by remember(photoUrl) { mutableStateOf(false) }

                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val photoRequest = remember(photoUrl, context) {
                            photoUrl?.let { url ->
                                TeacherAvatarCache.avatarRequest(context, url, sizePx = 512)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(currentAccent.copy(alpha = 0.14f))
                                .border(1.dp, minBorder, CircleShape)
                                .clickable(enabled = photoLoaded && !photoUrl.isNullOrBlank()) {
                                    AppHapticManager.playClick()
                                    fullScreenPhotoUrl = photoUrl
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (photoRequest != null) {
                                coil.compose.SubcomposeAsyncImage(
                                    model = photoRequest,
                                    contentDescription = fullName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                ) {
                                    val isSuccess = painter.state is coil.compose.AsyncImagePainter.State.Success
                                    LaunchedEffect(isSuccess) {
                                        photoLoaded = isSuccess
                                    }
                                    if (isSuccess) {
                                        SubcomposeAsyncImageContent()
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.Person,
                                                contentDescription = null,
                                                tint = currentAccent,
                                                modifier = Modifier.size(38.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = currentAccent,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Text(
                            text = fullName,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = minTextPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (rank.isNotBlank()) {
                            Text(
                                text = rank,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = currentAccent,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(30.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Закрыть",
                            tint = minTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = minBorder.copy(alpha = 0.6f), thickness = 1.dp)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (degree.isNotBlank()) {
                        ScheduleInfoDetailRow("Степень", degree, minTextPrimary, minTextSecondary)
                    }
                    departments.forEach { dept ->
                        ScheduleInfoDetailRow("Кафедра", dept, minTextPrimary, minTextSecondary)
                    }
                    if (!hasExtraDetails) {
                        if (isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = currentAccent
                                )
                            }
                        } else {
                            Text(
                                text = "Дополнительная информация отсутствует",
                                fontSize = 14.sp,
                                color = minTextSecondary
                            )
                        }
                    }
                }
            }

            val defaultBtnBg = if (isDefault) {
                Color(0xFFFF3B30).copy(alpha = if (isDarkTheme) 0.18f else 0.12f)
            } else {
                currentAccent.copy(alpha = if (isDarkTheme) 0.18f else 0.12f)
            }
            val defaultBtnFg = if (isDefault) {
                if (isDarkTheme) Color(0xFFFF453A) else Color(0xFFD70015)
            } else {
                currentAccent
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .heightIn(min = 46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(defaultBtnBg)
                    .clickable {
                        AppHapticManager.playClick()
                        onToggleDefault()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isDefault) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = defaultBtnFg,
                        modifier = Modifier.size(18.dp)
                    )
                    AutoResizedText(
                        text = if (isDefault) "Не открывать по умолчанию" else "Открывать по умолчанию",
                        color = defaultBtnFg,
                        fontSize = 15.sp,
                        minFontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }

    fullScreenPhotoUrl?.let { photoUrl ->
        FullScreenPhotoDialog(
            photoUrl = photoUrl,
            contentDescription = employeeInfo?.fullName?.takeIf { it.isNotBlank() } ?: target.fallbackTitle,
            onDismiss = { fullScreenPhotoUrl = null }
        )
    }
}

@Composable
private fun FullScreenPhotoDialog(
    photoUrl: String,
    contentDescription: String,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var scale by remember(photoUrl) { mutableFloatStateOf(1f) }
    var offset by remember(photoUrl) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val photoRequest = remember(photoUrl, context) {
        coil.request.ImageRequest.Builder(context)
            .data(photoUrl)
            .diskCacheKey(photoUrl)
            .memoryCacheKey(photoUrl)
            .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
            .diskCachePolicy(coil.request.CachePolicy.ENABLED)
            .crossfade(false)
            .build()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.01f) {
                                scale = 1f
                                offset = androidx.compose.ui.geometry.Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        },
                        onTap = {
                            if (scale <= 1.01f) {
                                onDismiss()
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                        val newOffset = if (newScale > 1.01f) {
                            val maxX = (size.width * (newScale - 1f)) / 2f
                            val maxY = (size.height * (newScale - 1f)) / 2f
                            androidx.compose.ui.geometry.Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                            )
                        } else {
                            androidx.compose.ui.geometry.Offset.Zero
                        }
                        scale = newScale
                        offset = newOffset
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            coil.compose.SubcomposeAsyncImage(
                model = photoRequest,
                contentDescription = contentDescription,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            ) {
                when (painter.state) {
                    is coil.compose.AsyncImagePainter.State.Success -> {
                        SubcomposeAsyncImageContent()
                    }
                    is coil.compose.AsyncImagePainter.State.Error -> {
                        Icon(
                            Icons.Outlined.Person,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(96.dp)
                        )
                    }
                    else -> {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp
                        )
                    }
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Закрыть",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
fun MinLessonCard(
    lesson: Lesson,
    MinTextPrimary: Color,
    MinTextSecondary: Color,
    MinBorder: Color,
    MinAccent: Color,
    MinCardBg: Color,
    hasNotes: Boolean = false,
    notePreview: String? = null,
    isDarkTheme: Boolean = true,
    currentTimeMillis: Long = System.currentTimeMillis(),
    showInlineProgress: Boolean = false,
    bubbleConfig: BubbleCardConfig = BubbleCardConfig(),
    isEnded: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onTeacherClick: (String, String) -> Unit = { _, _ -> }
) {
    val styleType = LocalStyleType.current
    val isTechno = styleType == StyleType.Techno
    if (bubbleConfig.enabled && !isTechno) {
        MaterialKitBubbleLessonCard(
            lesson = lesson,
            minAccent = MinAccent,
            isDarkTheme = isDarkTheme,
            currentTimeMillis = currentTimeMillis,
            hasNotes = hasNotes,
            notePreview = notePreview,
            config = bubbleConfig,
            isEnded = isEnded,
            onClick = onClick,
            onLongClick = onLongClick
        )
        return
    }
    val monoFont = if (isTechno) vt323FontFamily else null
    val technoAccent = Color(0xFF00FF41)

    val cardBg = if (isTechno) Color(0xFF0A0A0A) else if (isDarkTheme) AppleTokens.Tile1 else AppleTokens.CanvasWhite
    val cardBorder = if (isTechno) Color(0xFF00FF41).copy(alpha = 0.3f) else if (isDarkTheme) AppleTokens.HairlineDark else AppleTokens.HairlineLight
    val cardShape = RoundedCornerShape(if (isTechno) 6.dp else AppleTokens.RadiusLg)

    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "lessonCardScale"
    )

    val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.35f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(cardShape)
            .background(Color.Transparent)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    AppHapticManager.playClick()
                    onClick()
                },
                onLongClick = {
                    AppHapticManager.playClick()
                    onLongClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        val displayTitle = if (lesson.subgroup != 0) "${lesson.title} (${lesson.subgroup} п.)" else lesson.title
        val teacherDisplayName = remember(lesson.teacherName, lesson.teacherFullName) {
            val src = if (lesson.teacherFullName.isNotBlank()) lesson.teacherFullName else lesson.teacherName
            val parts = src.split(" ").filter { it.isNotBlank() }
            if (parts.size >= 3) {
                val fInit = parts[1].firstOrNull()?.let { "$it." } ?: ""
                val mInit = parts[2].firstOrNull()?.let { "$it." } ?: ""
                "${parts[0]} $fInit $mInit".trim()
            } else if (parts.size == 2) {
                val fInit = parts[1].firstOrNull()?.let { "$it." } ?: ""
                "${parts[0]} $fInit".trim()
            } else {
                src
            }
        }
        val cleanAuditory = remember(lesson.auditory, lesson.title, lesson.lessonType) {
            val raw = lesson.auditory.trim()
            when {
                raw.isNotBlank() -> raw.replace(Regex("^(ауд\\.?\\s*|aud\\.?\\s*)", RegexOption.IGNORE_CASE), "").trim()
                lesson.title.contains("Физ", ignoreCase = true) || lesson.lessonType.contains("Физ", ignoreCase = true) -> "спортзал"
                else -> "—"
            }
        }
        val isExamType = lesson.lessonType.contains("Экзамен", ignoreCase = true) ||
            lesson.lessonType.trim().equals("Экз", ignoreCase = true)
        val isConsultation = lesson.lessonType.contains("Консульт", ignoreCase = true) ||
            lesson.lessonType.trim().equals("Конс", ignoreCase = true)
        val isCredit = lesson.lessonType.contains("Зачет", ignoreCase = true) ||
            lesson.lessonType.contains("Зачёт", ignoreCase = true) ||
            lesson.lessonType.contains("Дифф", ignoreCase = true) ||
            lesson.lessonType.trim().equals("Зач", ignoreCase = true)
        val showTopSessionBadge = isExamType || isConsultation || isCredit
        val topSessionLabel = when {
            isExamType -> "Экзамен"
            isConsultation -> "Консультация"
            isCredit -> if (lesson.lessonType.contains("Дифф", ignoreCase = true)) "Дифф. зачет" else "Зачет"
            else -> ""
        }
        val lessonTypeBadge = when {
            showTopSessionBadge -> ""
            lesson.lessonType.contains("ЛК", ignoreCase = true) -> "ЛК"
            lesson.lessonType.contains("ПЗ", ignoreCase = true) -> "ПЗ"
            lesson.lessonType.contains("ЛР", ignoreCase = true) -> "ЛР"
            else -> lesson.lessonType.take(3)
        }
        val (badgeBg, badgeText) = when {
            isExamType -> if (isDarkTheme) Color(0xFFFF453A).copy(alpha = 0.20f) to Color(0xFFFF6961) else Color(0xFFFF3B30).copy(alpha = 0.12f) to Color(0xFFD70015)
            isConsultation -> if (isDarkTheme) Color(0xFF0A84FF).copy(alpha = 0.20f) to Color(0xFF64D2FF) else Color(0xFF007AFF).copy(alpha = 0.12f) to Color(0xFF0066CC)
            isCredit -> if (isDarkTheme) Color(0xFFFF9F0A).copy(alpha = 0.20f) to Color(0xFFFFB340) else Color(0xFFFF9500).copy(alpha = 0.12f) to Color(0xFFC97800)
            lessonTypeBadge.equals("ЛК", ignoreCase = true) -> if (isDarkTheme) Color(0xFF1E4620).copy(alpha = 0.85f) to Color(0xFF4ADE80) else Color(0xFFDCFCE7) to Color(0xFF15803D)
            lessonTypeBadge.equals("ЛР", ignoreCase = true) -> if (isDarkTheme) Color(0xFF5C2B0A).copy(alpha = 0.85f) to Color(0xFFFB923C) else Color(0xFFFFEDD5) to Color(0xFFC2410C)
            lessonTypeBadge.equals("ПЗ", ignoreCase = true) -> if (isDarkTheme) Color(0xFF3B1E54).copy(alpha = 0.85f) to Color(0xFFC084FC) else Color(0xFFF3E8FF) to Color(0xFF7E22CE)
            else -> if (lesson.isActive) MinAccent to MinCardBg else MinCardBg to MinTextSecondary
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            if (showTopSessionBadge && topSessionLabel.isNotBlank()) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                            .background(badgeBg)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = topSessionLabel,
                            style = AppleTypography.finePrint().copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = badgeText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (isEnded) 0.45f else 1f }
            ) {
            if (isLargeFont) {
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val timeLabel = if (lesson.endTime.isNotBlank()) "${lesson.startTime.ifBlank { "—" }}–${lesson.endTime}" else lesson.startTime.ifBlank { "—" }
                    Text(
                        text = timeLabel,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isTechno) technoAccent else if (lesson.isActive) MinAccent else MinTextPrimary,
                        fontFamily = monoFont,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (lessonTypeBadge.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeBg)
                                .border(
                                    1.dp,
                                    if (lessonTypeBadge.uppercase() in listOf("ЛК", "ЛР", "ПЗ", "ЭКЗ", "КОНС", "ЗАЧ")) badgeText.copy(alpha = 0.35f)
                                    else if (lesson.isActive) Color.Transparent else MinBorder,
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lessonTypeBadge,
                                style = AppleTypography.finePrint().copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = badgeText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (cleanAuditory.isNotBlank()) {
                        val audInputColors = LocalAppInputColors.current
                        val audChipBg = if (audInputColors.containerColor != Color.Unspecified) audInputColors.containerColor else MinCardBg
                        val audChipText = if (isTechno) technoAccent else if (audInputColors.textColor != Color.Unspecified) audInputColors.textColor else MinTextPrimary
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .clip(RoundedCornerShape(8.dp))
                                .background(audChipBg)
                                .border(1.dp, MinBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cleanAuditory,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = audChipText,
                                fontFamily = monoFont,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = displayTitle,
                    style = AppleTypography.bodyStrong().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                    color = if (isTechno) technoAccent else MinTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (teacherDisplayName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = teacherDisplayName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = if (isTechno) technoAccent.copy(alpha = 0.8f) else MinTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
            // 1. Time Column
            Column(
                modifier = Modifier.widthIn(min = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = lesson.startTime.ifBlank { "—" },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isTechno) technoAccent else if (lesson.isActive) MinAccent else MinTextPrimary,
                    fontFamily = monoFont,
                    maxLines = 1,
                    softWrap = false
                )
                if (lesson.endTime.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = lesson.endTime,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = if (isTechno) technoAccent.copy(alpha = 0.6f) else MinTextSecondary,
                        fontFamily = monoFont,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // 2. Pill / Indicator for Lesson Type
            if (lessonTypeBadge.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeBg)
                        .border(
                            1.dp,
                            if (lessonTypeBadge.uppercase() in listOf("ЛК", "ЛР", "ПЗ", "ЭКЗ", "КОНС", "ЗАЧ")) badgeText.copy(alpha = 0.35f)
                            else if (lesson.isActive) Color.Transparent else MinBorder,
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lessonTypeBadge,
                        style = AppleTypography.finePrint().copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = badgeText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            // 3. Central Column: Title, Teacher & Progress
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = displayTitle,
                    style = AppleTypography.bodyStrong().copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = if (isTechno) technoAccent else MinTextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )

                if (teacherDisplayName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = teacherDisplayName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = if (isTechno) technoAccent.copy(alpha = 0.8f) else MinTextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4. Auditory chip (without "ауд.")
            if (cleanAuditory.isNotBlank()) {
                val audInputColors = LocalAppInputColors.current
                val audChipBg = if (audInputColors.containerColor != Color.Unspecified) audInputColors.containerColor else MinCardBg
                val audChipText = if (isTechno) technoAccent else if (audInputColors.textColor != Color.Unspecified) audInputColors.textColor else MinTextPrimary
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(audChipBg)
                        .border(1.dp, MinBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cleanAuditory,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = audChipText,
                        fontFamily = monoFont,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
            }
            }

            val isInfoLesson = lesson.isAnnouncement || lesson.lessonType.equals("Инфо", ignoreCase = true)
            if (isEnded) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Занятия закончены",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isTechno) technoAccent.copy(alpha = 0.65f) else MinTextSecondary.copy(alpha = 0.85f),
                    fontFamily = monoFont
                )
            }
            if (showInlineProgress && lesson.isActive && !isExamOrConsultation(lesson) && !isInfoLesson && !isEnded) {
                val inlineBreakdown = remember(currentTimeMillis, lesson.startTime, lesson.endTime, lesson.progress) {
                    try {
                        val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
                        val nowSec = nowCal.get(java.util.Calendar.HOUR_OF_DAY) * 3600 +
                            nowCal.get(java.util.Calendar.MINUTE) * 60 +
                            nowCal.get(java.util.Calendar.SECOND)

                        val sParts = lesson.startTime.split(":").map { it.trim().toInt() }
                        val eParts = lesson.endTime.split(":").map { it.trim().toInt() }
                        val startSec = sParts[0] * 3600 + sParts[1] * 60
                        val endSec = eParts[0] * 3600 + eParts[1] * 60

                        val totalSec = (endSec - startSec).coerceAtLeast(60)
                        val elapsedSec = (nowSec - startSec).coerceIn(0, totalSec)
                        val remainingSec = (endSec - nowSec).coerceAtLeast(0)
                        val remMinutes = (remainingSec + 59) / 60

                        val isStandardPair = totalSec >= 70 * 60
                        val halfDurationSec = if (isStandardPair) 40 * 60 else (totalSec - 5 * 60) / 2
                        val breakDurationSec = 5 * 60
                        val breakStartSec = halfDurationSec
                        val breakEndSec = breakStartSec + breakDurationSec

                        val isBreak: Boolean
                        val statusText: String
                        if (isStandardPair) {
                            if (elapsedSec < breakStartSec) {
                                val toBreakSec = breakStartSec - elapsedSec
                                val toBreakMin = (toBreakSec + 59) / 60
                                isBreak = false
                                statusText = if (toBreakSec < 60) {
                                    "До конца пары: $remMinutes мин (перерыв через $toBreakSec сек)"
                                } else {
                                    "До конца пары: $remMinutes мин (перерыв через $toBreakMin мин)"
                                }
                            } else if (elapsedSec < breakEndSec) {
                                val breakRemSec = breakEndSec - elapsedSec
                                val bMin = breakRemSec / 60
                                val bSec = breakRemSec % 60
                                val bStr = if (bMin > 0) "$bMin мин $bSec сек" else "$bSec сек"
                                isBreak = true
                                statusText = "Перерыв $bStr · До конца пары: $remMinutes мин"
                            } else {
                                isBreak = false
                                statusText = if (remMinutes <= 3) {
                                    val rSec = remainingSec % 60
                                    "2-я часть • До конца пары: $remMinutes мин ($rSec сек)"
                                } else {
                                    "2-я часть • До конца пары: $remMinutes мин"
                                }
                            }
                        } else {
                            isBreak = false
                            statusText = "До конца пары: $remMinutes мин"
                        }

                        val calculatedProg = (elapsedSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)
                        Triple(statusText, isBreak, calculatedProg)
                    } catch (e: Exception) {
                        val rem = ((1f - (lesson.progress ?: 0f)) * 85).toInt().coerceAtLeast(1)
                        Triple("До конца пары: $rem мин", false, lesson.progress ?: 0f)
                    }
                }

                val (inlineStatusText, inlineIsBreak, inlineProg) = inlineBreakdown
                val inlineBarColor = if (inlineIsBreak) Color(0xFFFF9500) else if (isTechno) technoAccent else MinAccent

                Spacer(modifier = Modifier.height(8.dp))
                Canvas(modifier = Modifier.fillMaxWidth().height(4.dp)) {
                    val cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    val barBg = if (isTechno) technoAccent.copy(alpha = 0.20f) else MinTextSecondary.copy(alpha = if (isDarkTheme) 0.22f else 0.16f)
                    drawRoundRect(color = barBg, size = size, cornerRadius = cornerRadius)
                    val activeWidth = size.width * inlineProg.coerceIn(0f, 1f)
                    if (activeWidth > 0f) {
                        drawRoundRect(
                            color = inlineBarColor,
                            size = androidx.compose.ui.geometry.Size(activeWidth, size.height),
                            cornerRadius = cornerRadius
                        )
                    }
                    val notchX = size.width * (40f / 85f)
                    drawRoundRect(
                        color = cardBg,
                        topLeft = androidx.compose.ui.geometry.Offset(notchX, 0f),
                        size = androidx.compose.ui.geometry.Size(2.dp.toPx(), size.height)
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = inlineStatusText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = inlineBarColor,
                    fontFamily = monoFont,
                    lineHeight = 1.25.em,
                    overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple)
                )
            }

            val iisNote = lesson.note?.trim()?.takeIf { it.isNotBlank() && !it.equals(lesson.title.trim(), ignoreCase = true) }
                ?: if (lesson.isAnnouncement && !lesson.dateLesson.isNullOrBlank()) "Дата: ${lesson.dateLesson}" else null
            val userNote = notePreview?.trim()?.takeIf { it.isNotBlank() }
            if (iisNote != null || userNote != null) {
                val pillShape = RoundedCornerShape(AppleTokens.RadiusPill)
                val dotColor = if (isTechno) technoAccent else MinAccent
                val noteBorder = if (isTechno) technoAccent.copy(alpha = 0.35f) else MinBorder
                val noteBg = if (isTechno) Color(0xFF0A0A0A) else MinCardBg

                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (iisNote != null) {
                        val sessionIslandBg = if (isTechno) technoAccent else MinAccent
                        val sessionIslandFg = if (isTechno || MinAccent.luminance() > 0.65f) Color(0xFF1D1D1F) else Color.White
                        Row(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(sessionIslandBg)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(sessionIslandFg)
                            )
                            Text(
                                text = iisNote,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = sessionIslandFg,
                                fontFamily = monoFont,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (userNote != null) {
                        Row(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(noteBg)
                                .border(1.dp, noteBorder, pillShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = userNote,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isTechno) technoAccent else MinAccent,
                                fontFamily = monoFont,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

fun isSessionPeriodActive(startExamsDate: String?, endExamsDate: String?, exams: List<Lesson>): Boolean {
    val sdf = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
    val now = java.util.Calendar.getInstance()
    now.set(java.util.Calendar.HOUR_OF_DAY, 0)
    now.set(java.util.Calendar.MINUTE, 0)
    now.set(java.util.Calendar.SECOND, 0)
    now.set(java.util.Calendar.MILLISECOND, 0)
    val todayMillis = now.timeInMillis

    var startMillis: Long? = null
    var endMillis: Long? = null

    if (!startExamsDate.isNullOrBlank()) {
        try {
            startMillis = sdf.parse(startExamsDate.trim())?.time
        } catch (_: Exception) {}
    }

    if (!endExamsDate.isNullOrBlank()) {
        try {
            endMillis = sdf.parse(endExamsDate.trim())?.time?.plus(24 * 60 * 60 * 1000L - 1)
        } catch (_: Exception) {}
    }

    if (startMillis == null && exams.isNotEmpty()) {
        val examDates = exams.mapNotNull { ex ->
            ex.dateLesson?.let {
                try { sdf.parse(it.trim())?.time } catch (_: Exception) { null }
            }
        }
        startMillis = examDates.minOrNull()
        endMillis = examDates.maxOrNull()?.plus(24 * 60 * 60 * 1000L - 1)
    }

    // As soon as BSUIR publishes exam schedule (exams.isNotEmpty()), show the Session toggle.
    if (exams.isNotEmpty()) {
        return true
    }

    if (startMillis == null) return false

    return if (endMillis != null) {
        todayMillis in startMillis..endMillis
    } else {
        todayMillis >= startMillis
    }
}

fun formatExamDateHeader(dateStr: String): String {
    if (dateStr.isBlank() || dateStr == "Без даты") return "Без даты"
    return try {
        val inFormat = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale("ru"))
        val date = inFormat.parse(dateStr.trim())
        if (date != null) {
            val outFormat = java.text.SimpleDateFormat("d MMMM, EEEE", java.util.Locale("ru"))
            val res = outFormat.format(date)
            res.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale("ru")) else it.toString() }
        } else dateStr
    } catch (e: Exception) {
        dateStr
    }
}

@Composable
fun SessionExamCard(
    exam: Lesson,
    MinTextPrimary: Color,
    MinTextSecondary: Color,
    MinAccent: Color,
    isDarkTheme: Boolean,
    MinCardBg: Color = if (isDarkTheme) AppleTokens.Tile2 else AppleTokens.SurfacePearl,
    MinBorder: Color = if (isDarkTheme) AppleTokens.HairlineDark else AppleTokens.HairlineLight,
    currentTimeMillis: Long = System.currentTimeMillis(),
    bubbleConfig: BubbleCardConfig = BubbleCardConfig(),
    onClick: () -> Unit,
    onTeacherClick: ((String, String) -> Unit)? = null
) {
    val isTechno = LocalStyleType.current == StyleType.Techno
    if (bubbleConfig.enabled && !isTechno) {
        MaterialKitBubbleLessonCard(
            lesson = exam,
            minAccent = MinAccent,
            isDarkTheme = isDarkTheme,
            currentTimeMillis = currentTimeMillis,
            hasNotes = false,
            notePreview = exam.note,
            config = bubbleConfig,
            onClick = onClick
        )
        return
    }
    val cardShape = RoundedCornerShape(AppleTokens.RadiusLg)
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "examCardScale"
    )

    val isExamType = exam.lessonType.contains("Экзамен", ignoreCase = true)
    val isConsultation = exam.lessonType.contains("Консульт", ignoreCase = true)
    val isCredit = exam.lessonType.contains("Зачет", ignoreCase = true) || exam.lessonType.contains("Дифф", ignoreCase = true)

    val badgeColor = when {
        isExamType -> if (isDarkTheme) Color(0xFFFF453A).copy(alpha = 0.20f) else Color(0xFFFF3B30).copy(alpha = 0.12f)
        isConsultation -> if (isDarkTheme) Color(0xFF0A84FF).copy(alpha = 0.20f) else Color(0xFF007AFF).copy(alpha = 0.12f)
        isCredit -> if (isDarkTheme) Color(0xFFFF9F0A).copy(alpha = 0.20f) else Color(0xFFFF9500).copy(alpha = 0.12f)
        else -> if (isDarkTheme) AppleTokens.Tile2 else AppleTokens.SurfacePearl
    }
    val badgeTextColor = when {
        isExamType -> if (isDarkTheme) Color(0xFFFF6961) else Color(0xFFD70015)
        isConsultation -> if (isDarkTheme) Color(0xFF64D2FF) else Color(0xFF0066CC)
        isCredit -> if (isDarkTheme) Color(0xFFFFB340) else Color(0xFFC97800)
        else -> if (isDarkTheme) AppleTokens.BodyOnDark else AppleTokens.Ink
    }

    val badgeLabel = when {
        isExamType -> "Экзамен"
        isConsultation -> "Консультация"
        isCredit -> if (exam.lessonType.contains("Дифф", ignoreCase = true)) "Дифф. зачет" else "Зачет"
        exam.lessonType.isNotBlank() -> exam.lessonType
        else -> "Экзамен"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(cardShape)
            .background(Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    AppHapticManager.playClick()
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Type badge pill centered above the lesson row
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(AppleTokens.RadiusPill))
                .background(badgeColor)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badgeLabel,
                style = AppleTypography.finePrint().copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = badgeTextColor,
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        val isExamLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.35f
        val examDisplayTitle = if (exam.subgroup != 0) "${exam.title} (${exam.subgroup} п.)" else exam.title
        val cleanExamAuditory = remember(exam.auditory, exam.title, exam.lessonType) {
            val raw = exam.auditory.trim()
            when {
                raw.isNotBlank() -> raw.replace(Regex("^(ауд\\.?\\s*|aud\\.?\\s*)", RegexOption.IGNORE_CASE), "").trim()
                exam.title.contains("Физ", ignoreCase = true) || exam.lessonType.contains("Физ", ignoreCase = true) -> "спортзал"
                else -> "—"
            }
        }

        if (isExamLargeFont) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val timeStr = if (exam.endTime.isNotBlank()) "${exam.startTime.ifBlank { "—" }}–${exam.endTime}" else exam.startTime.ifBlank { "—" }
                    Text(
                        text = timeStr,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MinTextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (cleanExamAuditory.isNotBlank()) {
                        val examInputColors = LocalAppInputColors.current
                        val examAudBg = if (examInputColors.containerColor != Color.Unspecified) examInputColors.containerColor else MinCardBg
                        val examAudText = if (examInputColors.textColor != Color.Unspecified) examInputColors.textColor else MinTextPrimary
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(examAudBg)
                                .border(1.dp, MinBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cleanExamAuditory,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = examAudText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Text(
                    text = examDisplayTitle,
                    style = AppleTypography.bodyStrong().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                    color = MinTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (exam.teacherName.isNotBlank() || exam.teacherFullName.isNotBlank()) {
                    val teacherDisplay = exam.teacherName.ifBlank { exam.teacherFullName }
                    Text(
                        text = teacherDisplay,
                        style = AppleTypography.subheadline().copy(fontSize = 13.sp),
                        color = MinTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            enabled = onTeacherClick != null && exam.teacherUrlId.isNotBlank(),
                            onClick = {
                                if (onTeacherClick != null && exam.teacherUrlId.isNotBlank()) {
                                    AppHapticManager.playClick()
                                    onTeacherClick(exam.teacherUrlId, exam.teacherFullName.ifBlank { exam.teacherName })
                                }
                            }
                        )
                    )
                }
                if (!exam.note.isNullOrBlank()) {
                    Text(
                        text = exam.note,
                        fontSize = 11.5.sp,
                        color = MinAccent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Time Column
            Column(
                modifier = Modifier.widthIn(min = 58.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = exam.startTime.ifBlank { "—" },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MinTextPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                if (exam.endTime.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = exam.endTime,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = MinTextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // 2. Subject and Teacher
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = examDisplayTitle,
                    style = AppleTypography.bodyStrong().copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MinTextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )

                if (exam.teacherName.isNotBlank() || exam.teacherFullName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    val teacherDisplay = exam.teacherName.ifBlank { exam.teacherFullName }
                    Text(
                        text = teacherDisplay,
                        style = AppleTypography.subheadline().copy(fontSize = 13.sp),
                        color = MinTextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            enabled = onTeacherClick != null && exam.teacherUrlId.isNotBlank(),
                            onClick = {
                                if (onTeacherClick != null && exam.teacherUrlId.isNotBlank()) {
                                    AppHapticManager.playClick()
                                    onTeacherClick(exam.teacherUrlId, exam.teacherFullName.ifBlank { exam.teacherName })
                                }
                            }
                        )
                    )
                }

                if (!exam.note.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = exam.note,
                        fontSize = 11.5.sp,
                        color = MinAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4. Auditory chip
            if (cleanExamAuditory.isNotBlank()) {
                val examInputColors = LocalAppInputColors.current
                val examAudBg = if (examInputColors.containerColor != Color.Unspecified) examInputColors.containerColor else MinCardBg
                val examAudText = if (examInputColors.textColor != Color.Unspecified) examInputColors.textColor else MinTextPrimary
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(examAudBg)
                        .border(1.dp, MinBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cleanExamAuditory,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = examAudText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        }
    }
}

