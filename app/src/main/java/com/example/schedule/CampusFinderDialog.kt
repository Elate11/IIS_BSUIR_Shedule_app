package com.example.schedule

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

private data class RoomSlot(
    val start: String,
    val end: String,
    val startMin: Int,
    val endMin: Int,
    val subject: String,
    val type: String,
    val groupOrTeacher: String
)

private data class RoomRecord(
    val auditory: String,
    val buildingKey: String,
    val floor: String,
    val slotsToday: List<RoomSlot>,
    val activeSlot: RoomSlot?,
    val nextSlot: RoomSlot?,
    val typeAbbrev: String = "",
    val typeName: String = "",
    val capacity: Int? = null,
    val department: String = ""
)

private data class BsuirBuildingInfo(
    val key: String,
    val label: String,
    val address: String
)

private val bsuirBuildings = listOf(
    BsuirBuildingInfo("1", "1 корп.", "ул. П. Бровки, 6"),
    BsuirBuildingInfo("2", "2 корп.", "ул. П. Бровки, 4"),
    BsuirBuildingInfo("3", "3 корп.", "ул. П. Бровки, 10"),
    BsuirBuildingInfo("4", "4 корп.", "ул. Гикало, 9"),
    BsuirBuildingInfo("5", "5 корп.", "ул. Платонова, 39"),
    BsuirBuildingInfo("7", "7 корп.", "ул. Козлова, 28"),
    BsuirBuildingInfo("8", "8 корп.", "ул. Козлова, 28")
)

private fun parseTimeMin(timeStr: String?): Int? {
    if (timeStr.isNullOrBlank()) return null
    val p = timeStr.trim().split(":")
    if (p.size < 2) return null
    val h = p[0].toIntOrNull() ?: return null
    val m = p[1].toIntOrNull() ?: return null
    return h * 60 + m
}

private fun parseBuildingKey(auditory: String): String {
    val clean = auditory.replace(Regex("(?i)ауд\\.?\\s*"), "").trim()
    val dash = clean.substringAfterLast("-", "")
    val digit = dash.firstOrNull { it.isDigit() }
    return digit?.toString() ?: ""
}

private fun parseFloor(auditory: String): String {
    val clean = auditory.replace(Regex("(?i)ауд\\.?\\s*"), "").trim()
    val roomNum = clean.substringBefore("-").filter { it.isDigit() }
    return when {
        roomNum.length >= 3 -> "${roomNum.first()} эт."
        else -> ""
    }
}

/**
 * Clean, Apple-minimalist BSUIR Navigator (full-screen overlay):
 * - Edge-to-edge full-screen surface matching the app's typography & surface restraint
 * - Tab 0: Find any teacher (with real photos, live room + progress bar, today's timeline)
 * - Tab 1: Buildings & Auditories (clean typographic room grid, tap any room to inspect today's schedule)
 */
@Composable
fun CampusFinderScreen(
    isDarkTheme: Boolean,
    MinBorder: Color,
    MinTextPrimary: Color,
    MinTextSecondary: Color,
    MinAccent: Color,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val surfaceBg = if (isDarkTheme) Color(0xFF0E0F14) else Color(0xFFF6F6F9)
    val elevatedBg = if (isDarkTheme) Color(0xFF171922) else Color.White
    val subtleFill = MinTextPrimary.copy(alpha = if (isDarkTheme) 0.06f else 0.05f)
    val hairline = MinBorder.copy(alpha = 0.65f)

    var selectedTab by remember { mutableIntStateOf(0) }

    // --- Tab 0: Teachers ---
    var teachers by remember { mutableStateOf(BsuirApi.getCachedAllEmployees()) }
    var teacherQuery by remember { mutableStateOf("") }
    var selectedTeacher by remember { mutableStateOf<BsuirEmployee?>(null) }
    var teacherSchedule by remember { mutableStateOf<BsuirScheduleResponse?>(null) }
    var loadingTeacher by remember { mutableStateOf(false) }

    // --- Tab 1: Buildings & Auditories ---
    var selectedBuilding by remember { mutableStateOf("Все") }
    var roomQuery by remember { mutableStateOf("") }
    var rooms by remember { mutableStateOf<List<RoomRecord>>(emptyList()) }
    var selectedRoom by remember { mutableStateOf<RoomRecord?>(null) }
    var scanningRooms by remember { mutableStateOf(false) }

    val dayNamesRu = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")
    val dayShortRu = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    val (todayDow, todayWeek) = remember { getBsuirWeekForCalendarDay(7) }
    val todayKey = dayNamesRu.getOrElse(todayDow - 1) { "Понедельник" }
    val todayShort = dayShortRu.getOrElse(todayDow - 1) { "Пн" }
    val nowCal = Calendar.getInstance()
    val nowMin = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
    val todayDateStr = "%02d.%02d.%04d".format(
        nowCal.get(Calendar.DAY_OF_MONTH),
        nowCal.get(Calendar.MONTH) + 1,
        nowCal.get(Calendar.YEAR)
    )

    LaunchedEffect(Unit) {
        BsuirApi.initCache(context)
        if (teachers.isEmpty()) {
            val loaded = BsuirApi.getAllEmployees()
            if (loaded.isNotEmpty()) teachers = loaded
        }
    }

    LaunchedEffect(teachers) {
        if (teachers.isNotEmpty()) {
            TeacherAvatarCache.prefetch(
                context,
                teachers.take(36).mapNotNull { it.photoLink }
            )
        }
    }

    fun scanRoomsFromCache() {
        scope.launch {
            scanningRooms = true
            val built = withContext(Dispatchers.IO) {
                BsuirApi.initCache(context)
                val allAuditoriesApi = BsuirApi.getCachedAllAuditories().ifEmpty {
                    BsuirApi.getAllAuditories()
                }
                val gson = Gson()
                val cacheDir = File(context.applicationContext.filesDir, "bsuir_schedule_cache")
                val files = cacheDir.listFiles { f ->
                    f.name.startsWith("sched_") && f.name.endsWith(".json")
                }?.toList() ?: emptyList()

                val slotsByRoom = mutableMapOf<String, MutableList<RoomSlot>>()

                for (f in files) {
                    try {
                        val resp = gson.fromJson(f.readText(), BsuirScheduleResponse::class.java) ?: continue
                        val sched = (if (!resp.schedules.isNullOrEmpty()) resp.schedules else resp.nextSchedules) ?: continue
                        val dayLessons = sched[todayKey] ?: emptyList()
                        for (l in dayLessons) {
                            val auds = l.auditories ?: continue
                            val matchesWeek = l.weekNumber == null || l.weekNumber.contains(todayWeek)
                            val activeDate = l.announcement == true || isLessonActiveOnDate(
                                l.dateLesson, l.startLessonDate, l.endLessonDate, todayDateStr
                            )
                            val st = parseTimeMin(l.startLessonTime)
                            val et = parseTimeMin(l.endLessonTime)
                            val empName = l.employees?.firstOrNull()?.let { e ->
                                listOfNotNull(e.lastName, e.firstName?.firstOrNull()?.let { "$it." })
                                    .joinToString(" ")
                            }.orEmpty()
                            val grpName = l.studentGroups?.mapNotNull { it.name }?.take(2)?.joinToString(", ").orEmpty()
                            val meta = empName.ifBlank { grpName }

                            for (rawAud in auds) {
                                val aud = rawAud.replace(Regex("(?i)ауд\\.?\\s*"), "").trim()
                                if (aud.isBlank()) continue
                                val bucket = slotsByRoom.getOrPut(aud) { mutableListOf() }
                                if (matchesWeek && activeDate && st != null && et != null) {
                                    val slot = RoomSlot(
                                        start = l.startLessonTime.orEmpty(),
                                        end = l.endLessonTime.orEmpty(),
                                        startMin = st,
                                        endMin = et,
                                        subject = l.subject.orEmpty().ifBlank { "Занятие" },
                                        type = l.lessonTypeAbbrev.orEmpty(),
                                        groupOrTeacher = meta
                                    )
                                    if (bucket.none { it.startMin == slot.startMin && it.subject == slot.subject }) {
                                        bucket.add(slot)
                                    }
                                }
                            }
                        }
                    } catch (_: Throwable) {
                    }
                }

                // Merge all official BSUIR auditories from /api/v1/auditories with local schedule slots
                val metaByRoom = LinkedHashMap<String, BsuirAuditoryDto>()
                for (dto in allAuditoriesApi) {
                    val key = dto.displayName
                    if (key.isNotBlank() && !metaByRoom.containsKey(key)) {
                        metaByRoom[key] = dto
                    }
                }

                val allKeys = LinkedHashSet<String>()
                allKeys.addAll(slotsByRoom.keys)
                allKeys.addAll(metaByRoom.keys)

                allKeys.map { aud ->
                    val dto = metaByRoom[aud]
                    val slots = slotsByRoom[aud] ?: emptyList()
                    val sorted = slots.sortedBy { it.startMin }
                    val active = sorted.firstOrNull { nowMin in it.startMin until it.endMin }
                    val next = sorted.firstOrNull { it.startMin > nowMin }
                    val bKey = dto?.buildingDigit?.takeIf { it.isNotBlank() } ?: parseBuildingKey(aud)
                    RoomRecord(
                        auditory = aud,
                        buildingKey = bKey,
                        floor = parseFloor(aud),
                        slotsToday = sorted,
                        activeSlot = active,
                        nextSlot = next,
                        typeAbbrev = dto?.auditoryType?.abbrev.orEmpty(),
                        typeName = dto?.auditoryType?.name.orEmpty(),
                        capacity = dto?.capacity,
                        department = dto?.department?.abbrev.orEmpty()
                    )
                }.sortedWith(compareBy<RoomRecord> { it.buildingKey.ifBlank { "99" } }.thenBy { it.auditory })
            }
            rooms = built
            scanningRooms = false
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1 && rooms.isEmpty()) {
            scanRoomsFromCache()
        }
    }

    BackHandler(enabled = true) {
        when {
            selectedTab == 0 && selectedTeacher != null -> {
                AppHapticManager.playTick()
                selectedTeacher = null
            }
            selectedTab == 1 && selectedRoom != null -> {
                AppHapticManager.playTick()
                selectedRoom = null
            }
            else -> onDismiss()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
            // Minimal iOS-style top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                        .clickable {
                            AppHapticManager.playClick()
                            when {
                                selectedTab == 0 && selectedTeacher != null -> selectedTeacher = null
                                selectedTab == 1 && selectedRoom != null -> selectedRoom = null
                                else -> onDismiss()
                            }
                        }
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Назад",
                        tint = MinTextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    AutoResizedText(
                        text = when {
                            selectedTab == 0 && selectedTeacher != null -> "Преподаватель"
                            selectedTab == 1 && selectedRoom != null -> "Ауд. ${selectedRoom?.auditory.orEmpty()}"
                            else -> "Поиск"
                        },
                        fontSize = 26.sp,
                        minFontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MinTextPrimary,
                        maxLines = 1
                    )
                }

                Text(
                    text = "$todayWeek нед. · $todayShort",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MinTextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Clean segmented switch (only on root level)
            if (selectedTeacher == null && selectedRoom == null) {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    AppleSegmentedControl(
                        items = listOf("Преподаватели", "Аудитории"),
                        selectedIndex = selectedTab,
                        onSelectIndex = { idx ->
                            AppHapticManager.playClick()
                            selectedTab = idx
                        },
                        isDarkTheme = isDarkTheme,
                        accentColor = MinTextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (selectedTab == 0) {
                // =========================================================
                // TAB 0: TEACHERS (clean editorial list + live detail view)
                // =========================================================
                val emp = selectedTeacher
                if (emp != null) {
                    if (loadingTeacher) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MinAccent, strokeWidth = 2.dp)
                        }
                    } else {
                        val sched = teacherSchedule?.let {
                            if (!it.schedules.isNullOrEmpty()) it.schedules else it.nextSchedules
                        } ?: emptyMap()
                        val todayLessons = (sched[todayKey] ?: emptyList()).filter { l ->
                            (l.weekNumber == null || l.weekNumber.contains(todayWeek)) &&
                                (l.announcement == true || isLessonActiveOnDate(l.dateLesson, l.startLessonDate, l.endLessonDate, todayDateStr))
                        }.sortedBy { parseTimeMin(it.startLessonTime) ?: 9999 }

                        val activeNow = todayLessons.firstOrNull { l ->
                            val s = parseTimeMin(l.startLessonTime) ?: return@firstOrNull false
                            val e = parseTimeMin(l.endLessonTime) ?: return@firstOrNull false
                            nowMin in s until e
                        }
                        val nextLesson = todayLessons.firstOrNull { l ->
                            val s = parseTimeMin(l.startLessonTime) ?: return@firstOrNull false
                            s > nowMin
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TeacherAvatar(emp, subtleFill, MinTextPrimary, size = 56)
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            emp.fullName.ifBlank { emp.fio.orEmpty() },
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MinTextPrimary
                                        )
                                        val sub = listOfNotNull(
                                            emp.degree?.takeIf { it.isNotBlank() },
                                            emp.rank?.takeIf { it.isNotBlank() },
                                            emp.academicDepartment?.firstOrNull()?.takeIf { it.isNotBlank() }
                                        ).joinToString(" · ")
                                        if (sub.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(sub, fontSize = 13.sp, color = MinTextSecondary)
                                        }
                                    }
                                }
                            }

                            // Quiet typographic live location card
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(elevatedBg)
                                        .border(1.dp, if (activeNow != null) MinAccent.copy(alpha = 0.45f) else hairline, RoundedCornerShape(18.dp))
                                        .padding(16.dp)
                                ) {
                                    if (activeNow != null) {
                                        val aud = activeNow.auditories?.joinToString(", ").orEmpty().ifBlank { "—" }
                                        val sMin = parseTimeMin(activeNow.startLessonTime) ?: nowMin
                                        val eMin = parseTimeMin(activeNow.endLessonTime) ?: (nowMin + 80)
                                        val prog = ((nowMin - sMin).toFloat() / (eMin - sMin).coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val left = (eMin - nowMin).coerceAtLeast(1)

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text("СЕЙЧАС В АУДИТОРИИ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MinAccent, letterSpacing = 0.8.sp)
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(aud, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                                            }
                                            Text("ещё $left мин", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MinTextSecondary, maxLines = 1, softWrap = false)
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        LinearProgressIndicator(
                                            progress = { prog },
                                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                            color = MinAccent,
                                            trackColor = subtleFill
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            "${activeNow.subject.orEmpty()} (${activeNow.lessonTypeAbbrev.orEmpty()}) · ${activeNow.startLessonTime}–${activeNow.endLessonTime}",
                                            fontSize = 14.sp,
                                            color = MinTextPrimary
                                        )
                                        val grps = activeNow.studentGroups?.mapNotNull { it.name }?.joinToString(", ").orEmpty()
                                        if (grps.isNotBlank()) {
                                            Text("Группы: $grps", fontSize = 12.5.sp, color = MinTextSecondary)
                                        }
                                    } else if (nextLesson != null) {
                                        val aud = nextLesson.auditories?.joinToString(", ").orEmpty().ifBlank { "—" }
                                        Text("СЛЕДУЮЩАЯ ПАРА", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MinTextSecondary, letterSpacing = 0.8.sp)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("${nextLesson.startLessonTime} · Ауд. $aud", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                                        Text(nextLesson.subject.orEmpty(), fontSize = 14.sp, color = MinTextSecondary)
                                    } else {
                                        Text("На сегодня занятий больше нет", fontSize = 15.sp, color = MinTextSecondary)
                                    }
                                }
                            }

                            if (todayLessons.isNotEmpty()) {
                                item {
                                    Text(
                                        "Сегодня, $todayKey",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MinTextSecondary
                                    )
                                }
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(elevatedBg)
                                            .border(1.dp, hairline, RoundedCornerShape(18.dp))
                                    ) {
                                        val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.35f
                                        todayLessons.forEachIndexed { idx, l ->
                                            val aud = l.auditories?.joinToString(", ").orEmpty().ifBlank { "—" }
                                            val grps = l.studentGroups?.mapNotNull { it.name }?.joinToString(", ").orEmpty()
                                            if (isLargeFont) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                                                    androidx.compose.foundation.layout.FlowRow(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Text("${l.startLessonTime.orEmpty()}–${l.endLessonTime.orEmpty()}", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                                                        Text(aud, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MinAccent)
                                                    }
                                                    Text(
                                                        "${l.subject.orEmpty()} ${l.lessonTypeAbbrev.orEmpty()}".trim(),
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MinTextPrimary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (grps.isNotBlank()) {
                                                        Text(grps, fontSize = 12.sp, color = MinTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            } else {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.widthIn(min = 56.dp)) {
                                                    Text(l.startLessonTime.orEmpty(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary, maxLines = 1, softWrap = false)
                                                    Text(l.endLessonTime.orEmpty(), fontSize = 12.sp, color = MinTextSecondary, maxLines = 1, softWrap = false)
                                                }
                                                Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                                    Text(
                                                        "${l.subject.orEmpty()} ${l.lessonTypeAbbrev.orEmpty()}".trim(),
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MinTextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (grps.isNotBlank()) {
                                                        Text(grps, fontSize = 12.sp, color = MinTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                                Text(aud, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MinAccent)
                                            }
                                            }
                                            if (idx < todayLessons.lastIndex) {
                                                HorizontalDivider(color = hairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Search bar
                    MinimalSearchBar(
                        query = teacherQuery,
                        placeholder = "Фамилия преподавателя",
                        onQueryChange = { teacherQuery = it },
                        bg = subtleFill,
                        textPrimary = MinTextPrimary,
                        textSecondary = MinTextSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val filtered = remember(teachers, teacherQuery) {
                        val q = teacherQuery.trim()
                        if (q.isBlank()) teachers else {
                            teachers.filter {
                                it.fullName.contains(q, ignoreCase = true) ||
                                    (it.fio?.contains(q, ignoreCase = true) == true) ||
                                    (it.academicDepartment?.any { d -> d.contains(q, ignoreCase = true) } == true)
                            }
                        }
                    }

                    Text(
                        "Всего преподавателей · ${filtered.size}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MinTextSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)
                    ) {
                        items(filtered, key = { it.urlId ?: "${it.id}_${it.fullName}" }) { emp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppHapticManager.playClick()
                                        selectedTeacher = emp
                                        val uid = emp.urlId
                                        if (!uid.isNullOrBlank()) {
                                            loadingTeacher = true
                                            scope.launch {
                                                teacherSchedule = BsuirApi.getOrFetchEmployeeSchedule(uid)
                                                loadingTeacher = false
                                            }
                                        }
                                    }
                                    .padding(vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TeacherAvatar(emp, subtleFill, MinTextPrimary, size = 40)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        emp.fullName.ifBlank { emp.fio.orEmpty() },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MinTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val dept = listOfNotNull(emp.rank, emp.academicDepartment?.firstOrNull())
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    if (dept.isNotBlank()) {
                                        Text(dept, fontSize = 12.5.sp, color = MinTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            HorizontalDivider(color = hairline, thickness = 0.5.dp)
                        }
                    }
                }
            } else {
                // =========================================================
                // TAB 1: BUILDINGS & ROOMS (clean typographic grid, zero traffic-light slop)
                // =========================================================
                val room = selectedRoom
                if (room != null) {
                    val bInfo = bsuirBuildings.firstOrNull { it.key == room.buildingKey }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(elevatedBg)
                                    .border(1.dp, hairline, RoundedCornerShape(18.dp))
                                    .padding(16.dp)
                            ) {
                                Text(
                                    listOfNotNull(
                                        bInfo?.label,
                                        room.floor.takeIf { it.isNotBlank() },
                                        room.typeName.takeIf { it.isNotBlank() },
                                        room.capacity?.let { "$it мест" }
                                    ).joinToString(" · ").ifBlank { "Аудитория БГУИР" },
                                    fontSize = 13.sp,
                                    color = MinTextSecondary
                                )
                                if (bInfo != null) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(bInfo.address, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MinTextPrimary)
                                }
                                if (room.department.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(room.department, fontSize = 13.sp, color = MinTextSecondary)
                                }
                            }
                        }

                        item {
                            Text("Занятия сегодня ($todayKey)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MinTextSecondary)
                        }

                        if (room.slotsToday.isEmpty()) {
                            item {
                                Text(
                                    "По загруженным расписаниям на сегодня пар в этой аудитории не найдено.",
                                    fontSize = 14.sp,
                                    color = MinTextSecondary
                                )
                            }
                        } else {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(elevatedBg)
                                        .border(1.dp, hairline, RoundedCornerShape(18.dp))
                                ) {
                                    room.slotsToday.forEachIndexed { idx, slot ->
                                        val isCurrent = nowMin in slot.startMin until slot.endMin
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 13.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.widthIn(min = 56.dp)) {
                                                Text(
                                                    slot.start,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isCurrent) MinAccent else MinTextPrimary,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Text(slot.end, fontSize = 12.sp, color = MinTextSecondary, maxLines = 1, softWrap = false)
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "${slot.subject} ${slot.type}".trim(),
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (isCurrent) MinAccent else MinTextPrimary
                                                )
                                                if (slot.groupOrTeacher.isNotBlank()) {
                                                    Text(slot.groupOrTeacher, fontSize = 12.5.sp, color = MinTextSecondary)
                                                }
                                            }
                                        }
                                        if (idx < room.slotsToday.lastIndex) {
                                            HorizontalDivider(color = hairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    MinimalSearchBar(
                        query = roomQuery,
                        placeholder = "Номер аудитории (напр. 305-4)",
                        onQueryChange = { roomQuery = it },
                        bg = subtleFill,
                        textPrimary = MinTextPrimary,
                        textSecondary = MinTextSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Building selector chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val chipKeys = listOf("Все" to "Все") + bsuirBuildings.map { it.key to it.label }
                        chipKeys.forEach { (key, label) ->
                            val selected = selectedBuilding == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) MinTextPrimary else subtleFill)
                                    .clickable {
                                        AppHapticManager.playClick()
                                        selectedBuilding = key
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (selected) surfaceBg else MinTextPrimary
                                )
                            }
                        }
                    }

                    // Show building address when a specific building is selected
                    val activeBuilding = bsuirBuildings.firstOrNull { it.key == selectedBuilding }
                    if (activeBuilding != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(elevatedBg)
                                .border(1.dp, hairline, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(activeBuilding.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary, modifier = Modifier.padding(end = 8.dp))
                            Text(activeBuilding.address, fontSize = 13.sp, color = MinTextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (scanningRooms) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MinAccent, strokeWidth = 2.dp)
                        }
                    } else {
                        val filtered = remember(rooms, selectedBuilding, roomQuery) {
                            rooms.filter { r ->
                                (selectedBuilding == "Все" || r.buildingKey == selectedBuilding) &&
                                    (roomQuery.isBlank() || r.auditory.contains(roomQuery.trim(), ignoreCase = true))
                            }
                        }
                        val freeRooms = remember(filtered) { filtered.filter { it.activeSlot == null } }
                        val busyRooms = remember(filtered) { filtered.filter { it.activeSlot != null } }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (busyRooms.isNotEmpty()) {
                                item {
                                    Text(
                                        "Сейчас идут пары · ${busyRooms.size}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MinTextSecondary
                                    )
                                }
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(elevatedBg)
                                            .border(1.dp, hairline, RoundedCornerShape(16.dp))
                                    ) {
                                        val isLargeFontRooms = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.35f
                                        busyRooms.forEachIndexed { idx, r ->
                                            val active = r.activeSlot ?: return@forEachIndexed
                                            if (isLargeFontRooms) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            AppHapticManager.playClick()
                                                            selectedRoom = r
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                                                    androidx.compose.foundation.layout.FlowRow(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Text(r.auditory, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                                                        Text("до ${active.end}", fontSize = 12.5.sp, color = MinTextSecondary)
                                                    }
                                                    Text(
                                                        "${active.subject} ${active.type}".trim(),
                                                        fontSize = 14.sp,
                                                        color = MinTextSecondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            } else {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        AppHapticManager.playClick()
                                                        selectedRoom = r
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    r.auditory,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MinTextPrimary,
                                                    modifier = Modifier.widthIn(min = 74.dp),
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    "${active.subject} ${active.type}".trim(),
                                                    fontSize = 14.sp,
                                                    color = MinTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    "до ${active.end}",
                                                    fontSize = 12.5.sp,
                                                    color = MinTextSecondary
                                                )
                                            }
                                            }
                                            if (idx < busyRooms.lastIndex) {
                                                HorizontalDivider(color = hairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 14.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            if (freeRooms.isNotEmpty()) {
                                item {
                                    if (busyRooms.isNotEmpty()) Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Свободные сейчас · ${freeRooms.size}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MinTextSecondary
                                    )
                                }
                                // Clean 3-column typographic room tile grid
                                items(freeRooms.chunked(3)) { rowRooms ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowRooms.forEach { r ->
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(elevatedBg)
                                                    .border(1.dp, hairline, RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        AppHapticManager.playClick()
                                                        selectedRoom = r
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 11.dp)
                                            ) {
                                                AutoResizedText(
                                                    text = r.auditory,
                                                    fontSize = 15.sp,
                                                    minFontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MinTextPrimary,
                                                    maxLines = 1
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                AutoResizedText(
                                                    text = r.nextSlot?.let { "до ${it.start}" }
                                                        ?: r.typeAbbrev.ifBlank { r.floor.ifBlank { "свободна" } },
                                                    fontSize = 11.5.sp,
                                                    minFontSize = 9.sp,
                                                    color = MinTextSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        repeat(3 - rowRooms.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            if (filtered.isEmpty()) {
                                item {
                                    Text(
                                        "Аудитории появятся из кэша загруженных расписаний — открой нужные группы или преподавателей.",
                                        fontSize = 14.sp,
                                        color = MinTextSecondary,
                                        modifier = Modifier.padding(top = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
}

@Composable
private fun TeacherAvatar(
    emp: BsuirEmployee,
    fallbackBg: Color,
    textPrimary: Color,
    size: Int
) {
    val context = LocalContext.current
    val photo = TeacherAvatarCache.normalizeUrl(emp.photoLink)
    val initial = (emp.lastName?.firstOrNull() ?: emp.fio?.firstOrNull() ?: '?').toString()
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(fallbackBg),
        contentAlignment = Alignment.Center
    ) {
        Text(initial, fontSize = (size * 0.38f).sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
        if (photo != null) {
            val request = remember(photo) { TeacherAvatarCache.avatarRequest(context, photo) }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun MinimalSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    bg: Color,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier
) {
    val customInput = LocalAppInputColors.current
    val resolvedBg = if (customInput.containerColor != Color.Unspecified) customInput.containerColor else bg
    val resolvedText = if (customInput.textColor != Color.Unspecified) customInput.textColor else textPrimary
    val resolvedSecondary = if (customInput.textColor != Color.Unspecified) customInput.textColor.copy(alpha = 0.62f) else textSecondary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(resolvedBg)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = resolvedSecondary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(placeholder, fontSize = 15.sp, color = resolvedSecondary)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 15.sp, color = resolvedText, fontFamily = CustomFontManager.activeFontFamily),
                cursorBrush = SolidColor(resolvedText),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Очистить",
                tint = resolvedSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onQueryChange("") }
            )
        }
    }
}


