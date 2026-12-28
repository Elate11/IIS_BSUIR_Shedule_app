package com.example.schedule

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

private data class AuditoryStatus(
    val auditory: String,
    val building: String,
    val isBusyNow: Boolean,
    val busyInfo: String? = null,
    val nextFreeOrBusy: String? = null
)

private fun parseTimeMinutes(timeStr: String?): Int? {
    if (timeStr.isNullOrBlank()) return null
    val p = timeStr.trim().split(":")
    if (p.size < 2) return null
    val h = p[0].toIntOrNull() ?: return null
    val m = p[1].toIntOrNull() ?: return null
    return h * 60 + m
}

private fun extractBuilding(auditory: String): String {
    val clean = auditory.replace(Regex("(?i)ауд\\.?\\s*"), "").trim()
    val dash = clean.substringAfterLast("-", "")
    val digit = dash.firstOrNull { it.isDigit() }
    return if (digit != null) "${digit} к." else "Др."
}

/**
 * Campus Finder dialog:
 * 1) "Где преподаватель?" — find any BSUIR teacher's live room & today's classes
 * 2) "Свободные аудитории" — scan cached schedules (and quick-sync popular rooms) to see free/busy auditories right now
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
    val solidBg = if (isDarkTheme) Color(0xFF13141B) else Color(0xFFF6F7FA)
    val cardBg = if (isDarkTheme) Color(0xFF1C1E28) else Color.White
    val accentFg = if (MinAccent.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Teacher, 1 = Auditories

    // --- Tab 0: Teacher Finder ---
    var teachers by remember { mutableStateOf(BsuirApi.getCachedAllEmployees()) }
    var teacherQuery by remember { mutableStateOf("") }
    var selectedTeacher by remember { mutableStateOf<BsuirEmployee?>(null) }
    var teacherSchedule by remember { mutableStateOf<BsuirScheduleResponse?>(null) }
    var loadingTeacher by remember { mutableStateOf(false) }

    // --- Tab 1: Free Auditories ---
    var selectedBuilding by remember { mutableStateOf("Все") }
    var audSearch by remember { mutableStateOf("") }
    var audStatuses by remember { mutableStateOf<List<AuditoryStatus>>(emptyList()) }
    var scannedFilesCount by remember { mutableIntStateOf(0) }
    var scanningAuds by remember { mutableStateOf(false) }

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

    fun scanCachedAuditories() {
        scope.launch {
            scanningAuds = true
            val result = withContext(Dispatchers.IO) {
                val gson = Gson()
                val cacheDir = File(context.applicationContext.filesDir, "bsuir_schedule_cache")
                val files = cacheDir.listFiles { f ->
                    f.name.startsWith("sched_") && f.name.endsWith(".json")
                }?.toList() ?: emptyList()

                val allAuds = mutableSetOf<String>()
                val busyMap = mutableMapOf<String, String>()
                val nextMap = mutableMapOf<String, Pair<Int, String>>()

                for (f in files) {
                    try {
                        val resp = gson.fromJson(f.readText(), BsuirScheduleResponse::class.java) ?: continue
                        val sched = (if (!resp.schedules.isNullOrEmpty()) resp.schedules else resp.nextSchedules) ?: continue
                        val dayLessons = sched[todayKey] ?: emptyList()
                        for (l in dayLessons) {
                            val auds = l.auditories ?: continue
                            for (rawAud in auds) {
                                val aud = rawAud.replace(Regex("(?i)ауд\\.?\\s*"), "").trim()
                                if (aud.isBlank()) continue
                                allAuds.add(aud)
                                val matchesWeek = l.weekNumber == null || l.weekNumber.contains(todayWeek)
                                val activeDate = l.announcement == true || isLessonActiveOnDate(
                                    l.dateLesson, l.startLessonDate, l.endLessonDate, todayDateStr
                                )
                                if (!matchesWeek || !activeDate) continue
                                val st = parseTimeMinutes(l.startLessonTime) ?: continue
                                val et = parseTimeMinutes(l.endLessonTime) ?: continue
                                val label = "${l.subject.orEmpty().ifBlank { "Занятие" }} (${l.startLessonTime}-${l.endLessonTime})"
                                if (nowMin in st until et) {
                                    busyMap[aud] = label
                                } else if (st > nowMin) {
                                    val prev = nextMap[aud]
                                    if (prev == null || st < prev.first) {
                                        nextMap[aud] = st to "занята с ${l.startLessonTime}"
                                    }
                                }
                            }
                        }
                    } catch (_: Throwable) {
                    }
                }

                val list = allAuds.map { aud ->
                    val busy = busyMap[aud]
                    AuditoryStatus(
                        auditory = aud,
                        building = extractBuilding(aud),
                        isBusyNow = busy != null,
                        busyInfo = busy,
                        nextFreeOrBusy = if (busy == null) nextMap[aud]?.second ?: "свободна до конца дня" else null
                    )
                }.sortedWith(compareBy<AuditoryStatus> { it.isBusyNow }.thenBy { it.building }.thenBy { it.auditory })

                files.size to list
            }
            scannedFilesCount = result.first
            audStatuses = result.second
            scanningAuds = false
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1 && audStatuses.isEmpty()) {
            scanCachedAuditories()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.84f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(solidBg)
                    .border(1.dp, MinBorder, RoundedCornerShape(24.dp))
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Навигатор БГУИР", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = MinTextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Mode switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        0 to ("Преподаватель" to Icons.Outlined.PersonSearch),
                        1 to ("Аудитории" to Icons.Outlined.MeetingRoom)
                    ).forEach { (idx, pair) ->
                        val active = selectedTab == idx
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) MinAccent else cardBg)
                                .border(1.dp, if (active) MinAccent else MinBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    AppHapticManager.playClick()
                                    selectedTab = idx
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                pair.second,
                                contentDescription = null,
                                tint = if (active) accentFg else MinTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                pair.first,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) accentFg else MinTextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (selectedTab == 0) {
                    // --- TAB 0: WHERE IS TEACHER NOW ---
                    OutlinedTextField(
                        value = teacherQuery,
                        onValueChange = {
                            teacherQuery = it
                            selectedTeacher = null
                        },
                        placeholder = { Text("Фамилия преподавателя...", color = MinTextSecondary) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MinTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MinAccent,
                            unfocusedBorderColor = MinBorder,
                            focusedTextColor = MinTextPrimary,
                            unfocusedTextColor = MinTextPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (selectedTeacher != null) {
                        val emp = selectedTeacher!!
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(emp.fullName.ifBlank { emp.fio.orEmpty() }, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                                val dept = emp.academicDepartment?.joinToString(", ").orEmpty()
                                if (dept.isNotBlank()) {
                                    Text(dept, fontSize = 12.sp, color = MinTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            TextButton(onClick = { selectedTeacher = null }) {
                                Text("К списку", color = MinAccent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        if (loadingTeacher) {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = MinAccent)
                            }
                        } else {
                            val sched = teacherSchedule?.let {
                                if (!it.schedules.isNullOrEmpty()) it.schedules else it.nextSchedules
                            } ?: emptyMap()
                            val todayLessons = (sched[todayKey] ?: emptyList()).filter { l ->
                                (l.weekNumber == null || l.weekNumber.contains(todayWeek)) &&
                                    (l.announcement == true || isLessonActiveOnDate(l.dateLesson, l.startLessonDate, l.endLessonDate, todayDateStr))
                            }.sortedBy { parseTimeMinutes(it.startLessonTime) ?: 9999 }

                            val activeNow = todayLessons.firstOrNull { l ->
                                val s = parseTimeMinutes(l.startLessonTime) ?: return@firstOrNull false
                                val e = parseTimeMinutes(l.endLessonTime) ?: return@firstOrNull false
                                nowMin in s until e
                            }
                            val nextLesson = todayLessons.firstOrNull { l ->
                                val s = parseTimeMinutes(l.startLessonTime) ?: return@firstOrNull false
                                s > nowMin
                            }

                            // Live status card
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (activeNow != null) Color(0xFF22C55E).copy(alpha = 0.16f) else cardBg)
                                    .border(
                                        1.dp,
                                        if (activeNow != null) Color(0xFF22C55E).copy(alpha = 0.55f) else MinBorder,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(14.dp)
                            ) {
                                if (activeNow != null) {
                                    val aud = activeNow.auditories?.joinToString(", ").orEmpty().ifBlank { "аудитория не указана" }
                                    val grps = activeNow.studentGroups?.mapNotNull { it.name }?.joinToString(", ").orEmpty()
                                    val left = ((parseTimeMinutes(activeNow.endLessonTime) ?: nowMin) - nowMin).coerceAtLeast(1)
                                    Text("● СЕЙЧАС НА ПАРЕ · осталось $left мин", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF22C55E))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Ауд. $aud", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                                    Text(
                                        "${activeNow.subject.orEmpty()} (${activeNow.lessonTypeAbbrev.orEmpty()}) · ${activeNow.startLessonTime}–${activeNow.endLessonTime}",
                                        fontSize = 13.5.sp,
                                        color = MinTextSecondary
                                    )
                                    if (grps.isNotBlank()) {
                                        Text("Группы: $grps", fontSize = 12.5.sp, color = MinTextSecondary)
                                    }
                                } else if (nextLesson != null) {
                                    val aud = nextLesson.auditories?.joinToString(", ").orEmpty().ifBlank { "—" }
                                    Text("Сейчас пары нет", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MinAccent)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        "Ближайшая в ${nextLesson.startLessonTime} · Ауд. $aud (${nextLesson.subject.orEmpty()})",
                                        fontSize = 13.5.sp,
                                        color = MinTextPrimary
                                    )
                                } else {
                                    Text("На сегодня ($todayKey, $todayWeek нед.) пар больше нет", fontSize = 14.sp, color = MinTextSecondary)
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Сегодня ($todayKey, $todayWeek нед.)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MinTextSecondary)
                            Spacer(modifier = Modifier.height(6.dp))

                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(todayLessons) { l ->
                                    val aud = l.auditories?.joinToString(", ").orEmpty().ifBlank { "—" }
                                    val grps = l.studentGroups?.mapNotNull { it.name }?.joinToString(", ").orEmpty()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(cardBg)
                                            .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.width(56.dp)) {
                                            Text(l.startLessonTime.orEmpty(), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                                            Text(l.endLessonTime.orEmpty(), fontSize = 11.5.sp, color = MinTextSecondary)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${l.subject.orEmpty()} (${l.lessonTypeAbbrev.orEmpty()})", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                                            if (grps.isNotBlank()) {
                                                Text(grps, fontSize = 12.sp, color = MinTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        Text(aud, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = MinAccent)
                                    }
                                }
                            }
                        }
                    } else {
                        val filtered = remember(teachers, teacherQuery) {
                            val q = teacherQuery.trim()
                            val list = if (q.isBlank()) teachers.take(40) else {
                                teachers.filter {
                                    it.fullName.contains(q, ignoreCase = true) ||
                                        (it.fio?.contains(q, ignoreCase = true) == true)
                                }.take(50)
                            }
                            list
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filtered) { emp ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(cardBg)
                                        .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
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
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MinAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            (emp.lastName?.firstOrNull() ?: emp.fio?.firstOrNull() ?: '?').toString(),
                                            color = MinAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(emp.fullName.ifBlank { emp.fio.orEmpty() }, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                                        val rank = listOfNotNull(emp.rank, emp.degree).filter { it.isNotBlank() }.joinToString(", ")
                                        if (rank.isNotBlank()) {
                                            Text(rank, fontSize = 12.sp, color = MinTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // --- TAB 1: FREE AUDITORIES ---
                    OutlinedTextField(
                        value = audSearch,
                        onValueChange = { audSearch = it },
                        placeholder = { Text("Поиск аудитории (напр. 305-4)...", color = MinTextSecondary) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MinTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MinAccent,
                            unfocusedBorderColor = MinBorder,
                            focusedTextColor = MinTextPrimary,
                            unfocusedTextColor = MinTextPrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val buildings = remember(audStatuses) {
                        listOf("Все") + audStatuses.map { it.building }.distinct().sorted()
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        buildings.forEach { b ->
                            AppleOptionChip(
                                label = b,
                                isSelected = selectedBuilding == b,
                                onClick = {
                                    AppHapticManager.playClick()
                                    selectedBuilding = b
                                },
                                isDarkTheme = isDarkTheme,
                                accentColor = MinAccent,
                                unselectedBg = Color.Transparent,
                                unselectedTextColor = MinTextPrimary,
                                selectedTextColor = accentFg,
                                borderColorOverride = MinBorder
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Просканировано расписаний в кэше: $scannedFilesCount · $todayKey, $todayWeek нед.",
                        fontSize = 12.sp,
                        color = MinTextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (scanningAuds) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MinAccent)
                        }
                    } else {
                        val filteredAuds = remember(audStatuses, selectedBuilding, audSearch) {
                            audStatuses.filter { item ->
                                (selectedBuilding == "Все" || item.building == selectedBuilding) &&
                                    (audSearch.isBlank() || item.auditory.contains(audSearch.trim(), ignoreCase = true))
                            }
                        }
                        if (filteredAuds.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                Text(
                                    "Аудитории появятся после загрузки расписания групп или преподавателей",
                                    color = MinTextSecondary,
                                    fontSize = 13.5.sp
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                items(filteredAuds) { item ->
                                    val statusColor = if (item.isBusyNow) Color(0xFFEF4444) else Color(0xFF22C55E)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(cardBg)
                                            .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(statusColor)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.auditory, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary)
                                            Text(
                                                item.busyInfo ?: item.nextFreeOrBusy ?: "",
                                                fontSize = 12.sp,
                                                color = MinTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            if (item.isBusyNow) "Занята" else "Свободна",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor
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
}
