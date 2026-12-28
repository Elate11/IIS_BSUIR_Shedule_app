package com.example.schedule

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    val nextSlot: RoomSlot?
)

private data class BsuirBuildingInfo(
    val key: String,
    val label: String,
    val address: String,
    val mapQuery: String
)

private val bsuirBuildings = listOf(
    BsuirBuildingInfo("1", "1 корп.", "ул. П. Бровки, 6", "БГУИР 1 корпус, ул. Петруся Бровки 6, Минск"),
    BsuirBuildingInfo("2", "2 корп.", "ул. П. Бровки, 4", "БГУИР 2 корпус, ул. Петруся Бровки 4, Минск"),
    BsuirBuildingInfo("3", "3 корп.", "ул. П. Бровки, 10", "БГУИР 3 корпус, ул. Петруся Бровки 10, Минск"),
    BsuirBuildingInfo("4", "4 корп.", "ул. Гикало, 9", "БГУИР 4 корпус, ул. Гикало 9, Минск"),
    BsuirBuildingInfo("5", "5 корп.", "ул. Платонова, 39", "БГУИР 5 корпус, ул. Платонова 39, Минск"),
    BsuirBuildingInfo("7", "7 корп.", "ул. Козлова, 28", "БГУИР 7 корпус, ул. Козлова 28, Минск"),
    BsuirBuildingInfo("8", "8 корп.", "ул. Козлова, 28", "БГУИР 8 корпус, ул. Козлова 28, Минск")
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
 * Clean, Apple-minimalist BSUIR Navigator:
 * - Full-screen sheet matching the app's typography & surface restraint
 * - Tab 0: Find any teacher (with real photos, live room + progress bar, today's timeline)
 * - Tab 1: Buildings & Auditories (real BSUIR addresses + Maps route, clean typographic room grid,
 *   tap any room to inspect its full schedule for today)
 */
@Composable
fun CampusFinderDialog(
    isDarkTheme: Boolean,
    MinBorder: Color,
    MinTextPrimary: Color,
    MinTextSecondary: Color,
    MinAccent: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val surfaceBg = if (isDarkTheme) Color(0xFF0E0F14) else Color(0xFFF6F6F9)
    val elevatedBg = if (isDarkTheme) Color(0xFF171922) else Color.White
    val subtleFill = MinTextPrimary.copy(alpha = if (isDarkTheme) 0.06f else 0.05f)
    val hairline = MinBorder.copy(alpha = 0.65f)
    val accentFg = if (MinAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White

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
    val (todayDow, todayWeek) = remember { getBsuirWeekForCalendarDay(7) }
    val todayKey = dayNamesRu.getOrElse(todayDow - 1) { "Понедельник" }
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

    fun scanRoomsFromCache() {
        scope.launch {
            scanningRooms = true
            val built = withContext(Dispatchers.IO) {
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

                slotsByRoom.entries.map { (aud, slots) ->
                    val sorted = slots.sortedBy { it.startMin }
                    val active = sorted.firstOrNull { nowMin in it.startMin until it.endMin }
                    val next = sorted.firstOrNull { it.startMin > nowMin }
                    RoomRecord(
                        auditory = aud,
                        buildingKey = parseBuildingKey(aud),
                        floor = parseFloor(aud),
                        slotsToday = sorted,
                        activeSlot = active,
                        nextSlot = next
                    )
                }.sortedWith(compareBy<RoomRecord> { it.buildingKey }.thenBy { it.auditory })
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

    Dialog(
        onDismissRequest = {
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
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(surfaceBg)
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
                    modifier = Modifier.clickable {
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
                    Text(
                        text = when {
                            selectedTab == 0 && selectedTeacher != null -> "Преподаватель"
                            selectedTab == 1 && selectedRoom != null -> "Ауд. ${selectedRoom!!.auditory}"
                            else -> "Поиск"
                        },
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MinTextPrimary
                    )
                }

                Text(
                    text = "$todayWeek нед. · ${todayKey.take(2)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MinTextSecondary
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
                if (selectedTeacher != null) {
                    val emp = selectedTeacher!!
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
                                            Column {
                                                Text("СЕЙЧАС В АУДИТОРИИ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MinAccent, letterSpacing = 0.8.sp)
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(aud, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                                            }
                                            Text("ещё $left мин", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MinTextSecondary)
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
                                        todayLessons.forEachIndexed { idx, l ->
                                            val aud = l.auditories?.joinToString(", ").orEmpty().ifBlank { "—" }
                                            val grps = l.studentGroups?.mapNotNull { it.name }?.joinToString(", ").orEmpty()
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.width(52.dp)) {
                                                    Text(l.startLessonTime.orEmpty(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                                                    Text(l.endLessonTime.orEmpty(), fontSize = 12.sp, color = MinTextSecondary)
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
                        if (q.isBlank()) teachers.take(40) else {
                            teachers.filter {
                                it.fullName.contains(q, ignoreCase = true) ||
                                    (it.fio?.contains(q, ignoreCase = true) == true)
                            }.take(60)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)
                    ) {
                        items(filtered, key = { it.urlId ?: it.fullName }) { emp ->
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
                if (selectedRoom != null) {
                    val room = selectedRoom!!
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            listOfNotNull(bInfo?.label, room.floor.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { "Аудитория БГУИР" },
                                            fontSize = 13.sp,
                                            color = MinTextSecondary
                                        )
                                        if (bInfo != null) {
                                            Text(bInfo.address, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MinTextPrimary)
                                        }
                                    }
                                    if (bInfo != null) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(subtleFill)
                                                .clickable {
                                                    AppHapticManager.playClick()
                                                    try {
                                                        val uri = Uri.parse("geo:0,0?q=${Uri.encode(bInfo.mapQuery)}")
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                                    } catch (_: Throwable) {
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Outlined.NearMe, contentDescription = null, tint = MinAccent, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Карта", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MinAccent)
                                        }
                                    }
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
                                            Column(modifier = Modifier.width(54.dp)) {
                                                Text(
                                                    slot.start,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isCurrent) MinAccent else MinTextPrimary
                                                )
                                                Text(slot.end, fontSize = 12.sp, color = MinTextSecondary)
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

                    // Show real BSUIR building address + Maps button when a specific building is selected
                    val activeBuilding = bsuirBuildings.firstOrNull { it.key == selectedBuilding }
                    if (activeBuilding != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(elevatedBg)
                                .border(1.dp, hairline, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(activeBuilding.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                                Text(activeBuilding.address, fontSize = 12.5.sp, color = MinTextSecondary)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(subtleFill)
                                    .clickable {
                                        AppHapticManager.playClick()
                                        try {
                                            val uri = Uri.parse("geo:0,0?q=${Uri.encode(activeBuilding.mapQuery)}")
                                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        } catch (_: Throwable) {
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.NearMe, contentDescription = null, tint = MinAccent, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Маршрут", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MinAccent)
                            }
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
                            if (freeRooms.isNotEmpty()) {
                                item {
                                    Text(
                                        "Свободные сейчас · ${freeRooms.size}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MinTextSecondary
                                    )
                                }
                                // Clean 3-column typographic room tile grid (NO green dots, NO repetitive labels!)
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
                                                Text(
                                                    r.auditory,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MinTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = r.nextSlot?.let { "до ${it.start}" } ?: "весь день",
                                                    fontSize = 11.5.sp,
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

                            if (busyRooms.isNotEmpty()) {
                                item {
                                    Spacer(modifier = Modifier.height(4.dp))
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
                                        busyRooms.forEachIndexed { idx, r ->
                                            val active = r.activeSlot!!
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
                                                    modifier = Modifier.width(74.dp),
                                                    maxLines = 1
                                                )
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
                                            if (idx < busyRooms.lastIndex) {
                                                HorizontalDivider(color = hairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 14.dp))
                                            }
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
}

@Composable
private fun TeacherAvatar(
    emp: BsuirEmployee,
    fallbackBg: Color,
    textPrimary: Color,
    size: Int
) {
    val photo = emp.photoLink?.takeIf { it.isNotBlank() }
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
            AsyncImage(
                model = photo,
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = textSecondary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(placeholder, fontSize = 15.sp, color = textSecondary)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 15.sp, color = textPrimary),
                cursorBrush = SolidColor(textPrimary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Очистить",
                tint = textSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onQueryChange("") }
            )
        }
    }
}

/**
 * Compact minimal route popup when tapping an auditory chip (e.g. "305-4") directly on a lesson card.
 */
@Composable
fun AuditoryRouteDialog(
    auditory: String,
    isDarkTheme: Boolean,
    MinBorder: Color,
    MinTextPrimary: Color,
    MinTextSecondary: Color,
    MinAccent: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val firstRoom = remember(auditory) { auditory.split(",").firstOrNull()?.trim().orEmpty() }
    val buildingKey = remember(firstRoom) { parseBuildingKey(firstRoom) }
    val floor = remember(firstRoom) { parseFloor(firstRoom) }
    val buildingInfo = remember(buildingKey) { bsuirBuildings.firstOrNull { it.key == buildingKey } }

    val cardBg = if (isDarkTheme) Color(0xFF161822) else Color.White
    val btnColors = LocalAppButtonColors.current
    val routeBg = if (btnColors.containerColor != Color.Unspecified) btnColors.containerColor else MinAccent
    val routeFg = if (btnColors.contentColor != Color.Unspecified) btnColors.contentColor else {
        if (routeBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, MinBorder, RoundedCornerShape(22.dp))
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Ауд. $auditory",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MinTextPrimary
                    )
                    val meta = listOfNotNull(
                        buildingInfo?.label,
                        floor.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(meta, fontSize = 14.sp, color = MinTextSecondary)
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = MinTextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MinBorder.copy(alpha = 0.6f), thickness = 0.7.dp)
            Spacer(modifier = Modifier.height(12.dp))

            if (buildingInfo != null) {
                Text("Адрес корпуса", fontSize = 12.sp, color = MinTextSecondary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(buildingInfo.address, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MinTextPrimary)
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(routeBg)
                        .clickable {
                            AppHapticManager.playClick()
                            try {
                                val uri = Uri.parse("geo:0,0?q=${Uri.encode(buildingInfo.mapQuery)}")
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            } catch (_: Throwable) {
                            }
                            onDismiss()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Outlined.NearMe, contentDescription = null, tint = routeFg, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Открыть маршрут", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = routeFg)
                }
            } else {
                Text(
                    "Номер корпуса не распознан — открыть на карте главный корпус БГУИР (ул. П. Бровки, 6).",
                    fontSize = 13.5.sp,
                    color = MinTextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(routeBg)
                        .clickable {
                            AppHapticManager.playClick()
                            try {
                                val uri = Uri.parse("geo:0,0?q=${Uri.encode("БГУИР 1 корпус, ул. Петруся Бровки 6, Минск")}")
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            } catch (_: Throwable) {
                            }
                            onDismiss()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Outlined.NearMe, contentDescription = null, tint = routeFg, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("БГУИР на карте", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = routeFg)
                }
            }
        }
    }
}

