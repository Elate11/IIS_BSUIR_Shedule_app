package com.example.schedule

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Interactive 6-slide Spotify Wrapped / Apple Replay experience built from the student's real
 * BSUIR schedule, buildings, subjects, notes, materials, and exams, with 1-tap PNG poster export.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun StudyWrappedScreen(
    accentColor: Color,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedPeriod by remember { mutableStateOf(WrappedPeriod.SEMESTER) }
    var report by remember { mutableStateOf<StudyWrappedReport?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }

    val totalPages = 6
    val pagerState = rememberPagerState(pageCount = { totalPages })

    LaunchedEffect(selectedPeriod) {
        isLoading = true
        report = StudyWrappedAnalytics.generateForCurrentStudent(context, selectedPeriod)
        isLoading = false
    }

    // Distinct rich atmospheric palette per story slide
    val slideGradients = remember(accentColor) {
        listOf(
            listOf(Color(0xFF0A1424), Color(0xFF12263F), Color(0xFF080C14)),
            listOf(Color(0xFF0C1E17), Color(0xFF163B2A), Color(0xFF090F0D)),
            listOf(Color(0xFF1B102E), Color(0xFF331B57), Color(0xFF0D0916)),
            listOf(Color(0xFF281214), Color(0xFF471C22), Color(0xFF120A0C)),
            listOf(Color(0xFF1E190B), Color(0xFF3B2E11), Color(0xFF100E09)),
            listOf(Color(0xFF0B0E17), Color(0xFF171D31), Color(0xFF090C12))
        )
    }
    val slideAccents = remember(accentColor) {
        listOf(
            accentColor,
            Color(0xFF4ADE80),
            Color(0xFFC084FC),
            Color(0xFFFF6961),
            Color(0xFFFFB340),
            accentColor
        )
    }
    val curPage = pagerState.currentPage.coerceIn(0, totalPages - 1)
    val curSlideAccent = slideAccents[curPage]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(slideGradients[curPage]))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Story progress indicator bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                repeat(totalPages) { idx ->
                    val fill by animateFloatAsState(
                        targetValue = if (idx <= curPage) 1f else 0f,
                        animationSpec = spring(dampingRatio = 1.0f, stiffness = 420f),
                        label = "wrappedStep_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(curSlideAccent)
                        )
                    }
                }
            }

            // 2. Top bar: Period switcher + Close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WrappedPeriod.entries.forEach { p ->
                        val isSel = selectedPeriod == p
                        val fg = if (isSel && curSlideAccent.luminance() > 0.56f) Color(0xFF151820) else Color.White
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isSel) curSlideAccent else Color.Transparent)
                                .clickable {
                                    AppHapticManager.playClick()
                                    selectedPeriod = p
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = p.label,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSel) fg else Color.White.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable {
                            AppHapticManager.playClick()
                            onClose()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Закрыть",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // 3. Story Content Pager
            if (isLoading || report == null) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = curSlideAccent, strokeWidth = 3.dp)
                        Text("Собираем твои учебные итоги...", color = Color.White.copy(alpha = 0.80f), fontSize = 14.sp)
                    }
                }
            } else {
                val r = report!!
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    val slideAccent = slideAccents[page]
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(page) {
                                // Tap left 28% for previous slide, right 72% for next slide (on slides 0..4)
                                detectTapGestures { offset ->
                                    if (page < totalPages - 1) {
                                        if (offset.x < size.width * 0.28f && page > 0) {
                                            AppHapticManager.playTick()
                                            scope.launch { pagerState.animateScrollToPage(page - 1) }
                                        } else if (offset.x >= size.width * 0.28f) {
                                            AppHapticManager.playTick()
                                            scope.launch { pagerState.animateScrollToPage(page + 1) }
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 22.dp, vertical = 12.dp)
                    ) {
                        when (page) {
                            0 -> WrappedSlideIntro(r, slideAccent)
                            1 -> WrappedSlideSubjects(r, slideAccent)
                            2 -> WrappedSlideBuildings(r, slideAccent)
                            3 -> WrappedSlideRhythm(r, slideAccent)
                            4 -> WrappedSlideProductivity(r, slideAccent)
                            else -> WrappedSlideSummaryPoster(
                                report = r,
                                accent = slideAccent,
                                isExporting = isExporting,
                                onShare = {
                                    isExporting = true
                                    scope.launch {
                                        runCatching {
                                            val bmp = StudyWrappedAnalytics.renderSharePosterBitmap(context, r, slideAccent.toArgb())
                                            StudyWrappedAnalytics.sharePoster(context, bmp)
                                        }.onFailure {
                                            Toast.makeText(context, "Не удалось поделиться картинкой", Toast.LENGTH_SHORT).show()
                                        }
                                        isExporting = false
                                    }
                                },
                                onSave = {
                                    isExporting = true
                                    scope.launch {
                                        val ok = runCatching {
                                            val bmp = StudyWrappedAnalytics.renderSharePosterBitmap(context, r, slideAccent.toArgb())
                                            StudyWrappedAnalytics.savePosterToGallery(context, bmp)
                                        }.getOrDefault(false)
                                        isExporting = false
                                        Toast.makeText(
                                            context,
                                            if (ok) "Сохранено в Галерею (Pictures/IIS_BSUIR)" else "Ошибка сохранения",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }
                    }
                }

                // Bottom navigation hint / dots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (curPage < totalPages - 1) "Свайп или тап → дальше" else "Готово к отправке в чат",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                    Text(
                        text = "${curPage + 1} / $totalPages",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = curSlideAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedSlideIntro(r: StudyWrappedReport, accent: Color) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.22f))
                .border(1.dp, accent.copy(alpha = 0.50f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = "IIS БГУИР WRAPPED · ${r.period.badge}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                letterSpacing = 0.08.em
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Группа ${r.targetLabel}" + if (r.subgroup != 0) " · ${r.subgroup} подгр." else "",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.72f)
        )
        Text(
            text = r.periodRangeLabel,
            fontSize = 13.5.sp,
            color = Color.White.copy(alpha = 0.50f)
        )
        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = "${r.totalHours.roundToInt()} ч",
            fontSize = 68.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            lineHeight = 1.0.em
        )
        Text(
            text = "${r.totalLessons} пар за ${r.studyDaysCount} учебных дней",
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = r.funEquivalent,
            fontSize = 14.sp,
            color = Color.White.copy(alpha = 0.72f)
        )
        Spacer(modifier = Modifier.height(30.dp))

        // Archetype highlight card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "ТВОЙ АРХЕТИП · ${r.archetype.badge}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    letterSpacing = 0.08.em
                )
            }
            Text(
                text = r.archetype.title,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = r.archetype.subtitle,
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.78f),
                lineHeight = 1.35.em
            )
        }
    }
}

@Composable
private fun WrappedSlideSubjects(r: StudyWrappedReport, accent: Color) {
    val barColors = listOf(Color(0xFF4ADE80), Color(0xFFC084FC), Color(0xFFFB923C))
    val maxCnt = r.topSubjects.firstOrNull()?.count?.coerceAtLeast(1) ?: 1

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Outlined.School, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Главные пожиратели\nтвоего времени",
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            lineHeight = 1.15.em
        )
        Spacer(modifier = Modifier.height(24.dp))

        if (r.topSubjects.isEmpty()) {
            Text("В этом периоде занятий не найдено", color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                r.topSubjects.forEachIndexed { idx, subj ->
                    val col = barColors[idx % barColors.size]
                    val frac = (subj.count.toFloat() / maxCnt).coerceIn(0.14f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, col.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${idx + 1}  ${subj.name}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = "${subj.hours.roundToInt()} ч",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = col
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(frac)
                                    .clip(CircleShape)
                                    .background(col)
                            )
                        }
                        Text(
                            text = "${subj.count} пар · чаще всего ${subj.primaryType}",
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.70f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WrappedMiniChip("ЛК", "${r.lecturesCount}", Color(0xFF4ADE80), Modifier.weight(1f))
            WrappedMiniChip("ПЗ", "${r.practicesCount}", Color(0xFFC084FC), Modifier.weight(1f))
            WrappedMiniChip("ЛР", "${r.labsCount}", Color(0xFFFB923C), Modifier.weight(1f))
        }
    }
}

@Composable
private fun WrappedSlideBuildings(r: StudyWrappedReport, accent: Color) {
    val home = r.topBuildings.firstOrNull()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Outlined.LocationCity, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Твой второй дом\nв БГУИР",
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            lineHeight = 1.15.em
        )
        Spacer(modifier = Modifier.height(24.dp))

        if (home != null) {
            Text(
                text = home.label,
                fontSize = 54.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                lineHeight = 1.05.em
            )
            Text(
                text = "${home.sharePercent}% всех твоих пар (${home.count} зан.)",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(22.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                r.topBuildings.forEach { b ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(b.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Text("${b.sharePercent}% · ${b.count} пар", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent)
                    }
                }
            }
        } else {
            Text("Аудитории не указаны в расписании", color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(20.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(accent.copy(alpha = 0.14f))
                .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Text("Перебежек между корпусами", fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
            Text("${r.buildingTransitionsCount}", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(
                text = if (r.buildingTransitionsCount > 0) "Смена корпуса между соседними парами в один день" else "Всё в одном корпусе — без марафонов!",
                fontSize = 12.5.sp,
                color = Color.White.copy(alpha = 0.70f)
            )
        }
    }
}

@Composable
private fun WrappedSlideRhythm(r: StudyWrappedReport, accent: Color) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Outlined.Timer, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Ритм учёбы\nи выживания",
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            lineHeight = 1.15.em
        )
        Spacer(modifier = Modifier.height(22.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WrappedStatTile("Самый жёсткий день", r.hardestDayName, "~${r.hardestDayLessons} пар", accent, Modifier.weight(1f))
            WrappedStatTile("Самый чилловый", r.chillestDayName, "отдых", Color(0xFF4ADE80), Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WrappedStatTile("Подъёмов к 09:00", "${r.earlyMorningCount}", "ранний старт ${r.earliestStartTime}", Color(0xFFFFB340), Modifier.weight(1f))
            WrappedStatTile("Окон между парами", "${r.windowsCount}", "поздний финиш ${r.latestEndTime}", Color(0xFF64D2FF), Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Чаще всего видишь на парах", fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.65f))
            Text(r.topTeacherName, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            if (r.topTeacherCount > 0) {
                Text("${r.topTeacherCount} занятий за период", fontSize = 13.sp, color = accent, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun WrappedSlideProductivity(r: StudyWrappedReport, accent: Color) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Твоя база\nи сессия",
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            lineHeight = 1.15.em
        )
        Spacer(modifier = Modifier.height(24.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WrappedStatTile("Заметок создано", "${r.notesCount}", "в твоём списке", Color(0xFF64D2FF), Modifier.weight(1f))
            WrappedStatTile("Ссылок и файлов", "${r.materialsCount}", "в материалах пар", Color(0xFF4ADE80), Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WrappedStatTile("Экзаменов / зачётов", "${r.examsCount}", "в ближайшей сессии", accent, Modifier.weight(1f))
            WrappedStatTile("Свободных дней", "${r.freeDaysCount}", "без пар за период", Color(0xFFC084FC), Modifier.weight(1f))
        }
        if (r.unexcusedHours > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFFF453A).copy(alpha = 0.16f))
                    .border(1.dp, Color(0xFFFF6961).copy(alpha = 0.40f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Неуважительные пропуски (ИИС)", fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.Medium)
                Text("${r.unexcusedHours} ч", fontSize = 18.sp, color = Color(0xFFFF6961), fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun WrappedSlideSummaryPoster(
    report: StudyWrappedReport,
    accent: Color,
    isExporting: Boolean,
    onShare: () -> Unit,
    onSave: () -> Unit
) {
    val onAccentText = if (accent.luminance() > 0.56f) Color(0xFF151820) else Color.White
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        // Preview of the Shareable Bento Summary Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF12182B), Color(0xFF1A1F36), Color(0xFF121622))
                    )
                )
                .border(1.5.dp, accent.copy(alpha = 0.50f), RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("IIS БГУИР WRAPPED", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = accent, letterSpacing = 0.08.em)
                Text("${report.targetLabel} · ${report.period.badge}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(report.archetype.title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text(report.periodRangeLabel, fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.60f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WrappedMiniChip("На парах", "${report.totalHours.roundToInt()} ч", Color(0xFF4ADE80), Modifier.weight(1f))
                WrappedMiniChip("Всего пар", "${report.totalLessons}", Color(0xFF64D2FF), Modifier.weight(1f))
                WrappedMiniChip("Корпус", report.topBuildings.firstOrNull()?.label?.replace(" корпус", " к.") ?: "—", Color(0xFFC084FC), Modifier.weight(1f))
            }

            if (report.topSubjects.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("ТОП ПРЕДМЕТОВ", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.55f))
                    report.topSubjects.take(3).forEachIndexed { idx, s ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "${idx + 1}. ${s.name}",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text("${s.count} пар · ${s.hours.roundToInt()} ч", fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.72f))
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Жёсткий день: ${report.hardestDayName}", fontSize = 12.sp, color = Color(0xFFFF6961), fontWeight = FontWeight.SemiBold)
                Text("ЛК ${report.lecturesCount} · ПЗ ${report.practicesCount} · ЛР ${report.labsCount}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Share & Save to Gallery Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .clickable(enabled = !isExporting) {
                        AppHapticManager.playClick()
                        onShare()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, tint = onAccentText, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(7.dp))
                AutoResizedText("Поделиться", fontSize = 15.sp, minFontSize = 11.sp, fontWeight = FontWeight.Bold, color = onAccentText, maxLines = 1)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable(enabled = !isExporting) {
                        AppHapticManager.playClick()
                        onSave()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                AutoResizedText("В галерею", fontSize = 14.5.sp, minFontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
            }
        }
    }
}

@Composable
private fun WrappedMiniChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.32f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        AutoResizedText(value, fontSize = 18.sp, minFontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
        AutoResizedText(label, fontSize = 11.sp, minFontSize = 9.sp, color = Color.White.copy(alpha = 0.72f), maxLines = 1)
    }
}

@Composable
private fun WrappedStatTile(title: String, value: String, subtitle: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, color.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        AutoResizedText(value, fontSize = 24.sp, minFontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
        Text(subtitle, fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
