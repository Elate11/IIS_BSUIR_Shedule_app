@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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
import androidx.compose.foundation.gestures.awaitFirstDown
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


data class SubjectMarks(val name: String, val marks: List<Int>)

data class NoteAttachment(
    val id: String = java.util.UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0L
)

data class Note(
    val id: String = java.util.UUID.randomUUID().toString(),
    val subject: String,
    val text: String,
    val date: String,
    val time: String? = null,
    val isEvent: Boolean = false,
    val isPinned: Boolean = false,
    val lessonType: String = "",
    val attachments: List<NoteAttachment> = emptyList(),
    val calendarEventId: Long? = null,
    val reminderAtMillis: Long? = null
)

private fun normalizeNoteLessonType(raw: String?): String {
    val upper = raw.orEmpty().trim().uppercase()
    return when {
        upper.contains("ЛР") || upper.contains("ЛАБ") -> "ЛР"
        upper.contains("ПЗ") || upper.contains("ПРАК") || upper.contains("СЕМИНАР") -> "ПЗ"
        upper.contains("ЛК") || upper.contains("ЛЕКЦ") -> "ЛК"
        else -> upper
    }
}

private fun parseNoteTimeMinutesOrNull(raw: String?): Int? {
    val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val parts = trimmed.split(":")
    if (parts.size < 2) return null
    val h = parts[0].trim().toIntOrNull() ?: return null
    val m = parts[1].trim().toIntOrNull() ?: return null
    return h * 60 + m
}

/**
 * Matches a schedule lesson card to notes strictly for that subject, date, and (when specified)
 * pair time or lesson type. Unlinked ("Общее") notes and pinned notes on other dates never bleed across.
 */
fun findLessonNotePreview(
    notes: List<Note>,
    lesson: Lesson,
    dateFormatted: String,
    dayLessons: List<Lesson>
): String? {
    val lessonSubject = lesson.title.trim()
    if (lessonSubject.isBlank() || dateFormatted.isBlank()) return null

    val sameDaySubjectNotes = notes.filter { note ->
        val noteSubj = note.subject.trim()
        noteSubj.isNotBlank() &&
            !noteSubj.equals("Общее", ignoreCase = true) &&
            !noteSubj.equals("Все", ignoreCase = true) &&
            noteSubj.equals(lessonSubject, ignoreCase = true) &&
            note.date.trim() == dateFormatted.trim()
    }
    if (sameDaySubjectNotes.isEmpty()) return null

    val sameSubjectDayLessons = dayLessons.filter {
        it.title.trim().equals(lessonSubject, ignoreCase = true)
    }
    val lessonTimeMin = parseNoteTimeMinutesOrNull(lesson.startTime)
    val lessonTypeShort = normalizeNoteLessonType(lesson.lessonType)

    val matchingNotes = sameDaySubjectNotes.filter { note ->
        val noteTimeMin = parseNoteTimeMinutesOrNull(note.time)
        val noteTypeShort = normalizeNoteLessonType(note.lessonType)

        val matchesAnyTimeToday = noteTimeMin != null &&
            sameSubjectDayLessons.any { parseNoteTimeMinutesOrNull(it.startTime) == noteTimeMin }
        val matchesAnyTypeToday = noteTypeShort.isNotBlank() &&
            sameSubjectDayLessons.any { normalizeNoteLessonType(it.lessonType) == noteTypeShort }

        when {
            matchesAnyTimeToday -> {
                if (lessonTimeMin != noteTimeMin) return@filter false
                if (noteTypeShort.isNotBlank()) {
                    val sameTimeMatchesType = sameSubjectDayLessons.any {
                        parseNoteTimeMinutesOrNull(it.startTime) == noteTimeMin &&
                            normalizeNoteLessonType(it.lessonType) == noteTypeShort
                    }
                    !sameTimeMatchesType || lessonTypeShort == noteTypeShort
                } else {
                    true
                }
            }
            matchesAnyTypeToday -> {
                lessonTypeShort == noteTypeShort
            }
            else -> {
                noteTypeShort.isBlank() || lessonTypeShort.isBlank() || lessonTypeShort == noteTypeShort
            }
        }
    }

    return matchingNotes
        .sortedByDescending { it.isPinned }
        .firstOrNull()
        ?.text
        ?.trim()
        ?.takeIf { it.isNotBlank() }
}

data class AcademicMarkInfo(
    val mark: Int,
    val taskNumber: Int? = null,
    val lessonType: String? = null,
    val dateString: String? = null,
    val controlPoint: String? = null,
    val lessonId: Int? = null
)

data class AcademicPercentageMarkInfo(
    val date: String = "",
    val number: Double = 0.0
)

data class AcademicOmissionInfo(
    val lessonType: String = "",
    val date: String = "",
    val hours: Int = 0
)

data class AcademicDeadlineEntry(
    val date: String = "",
    val taskNumber: Int? = null
)

data class AcademicDeadlineInfo(
    val totalLabs: Int? = null,
    val submittedLabs: Int = 0,
    val deadlines: List<AcademicDeadlineEntry>? = emptyList()
)

private fun normalizeAcademicLessonType(rawAbbrev: String?): String? {
    val clean = rawAbbrev?.trim() ?: ""
    if (clean.isBlank()) return null
    val upper = clean.uppercase()
    return when {
        upper.contains("ЛР") || upper.contains("ЛАБ") || upper == "LR" -> "ЛР"
        upper.contains("ПЗ") || upper.contains("ПРАКТ") || upper == "PZ" -> "ПЗ"
        upper.contains("ЛК") || upper.contains("ЛЕК") || upper == "LK" -> "ЛК"
        upper.contains("СЕМ") || upper == "SEM" -> "СЕМ"
        upper.contains("КП") || upper.contains("КР") || upper.contains("КУРС") -> "КП"
        upper.contains("КОНС") -> "Конс"
        else -> clean
    }
}

private fun normalizeAcademicDateKey(rawDate: String?): String {
    val clean = rawDate?.trim()?.take(10) ?: ""
    val dotParts = clean.split('.')
    return if (dotParts.size == 3 && dotParts[2].length == 4) {
        "${dotParts[2]}-${dotParts[1].padStart(2, '0')}-${dotParts[0].padStart(2, '0')}"
    } else {
        clean
    }
}

private fun formatAcademicDisplayDate(rawDate: String?): String {
    val clean = rawDate?.trim()?.take(10) ?: ""
    val dashParts = clean.split('-')
    return if (dashParts.size == 3 && dashParts[0].length == 4) {
        "${dashParts[2].padStart(2, '0')}.${dashParts[1].padStart(2, '0')}.${dashParts[0]}"
    } else {
        clean
    }
}

private data class ParsedDisrespectfulOmission(
    val subjectId: Int,
    val subjectAbbrev: String,
    val lessonType: String,
    val dateKey: String,
    val displayDate: String,
    val hours: Int
)

private fun parseDisrespectfulOmissionsJson(rawJson: String?): List<ParsedDisrespectfulOmission> {
    if (rawJson.isNullOrBlank()) return emptyList()
    return try {
        val trimmed = rawJson.trim()
        val arr = when {
            trimmed.startsWith("[") -> org.json.JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val rootObj = org.json.JSONObject(trimmed)
                rootObj.optJSONArray("omissions")
                    ?: rootObj.optJSONArray("omissionDtoList")
                    ?: rootObj.optJSONArray("items")
                    ?: org.json.JSONArray()
            }
            else -> org.json.JSONArray()
        }
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val hrs = obj.optInt("hours", obj.optInt("omissionCount", obj.optInt("count", 0)))
                if (hrs <= 0) continue
                val dateRaw = obj.optString("date", obj.optString("dateString", "")).takeIf { it != "null" } ?: ""
                val subjObj = obj.optJSONObject("subject")
                val subjId = subjObj?.optInt("id", -1) ?: obj.optInt("subjectId", -1)
                val subjAbbrev = subjObj?.optString("abbrev", "")?.takeIf { it != "null" } ?: ""
                val ltRaw = obj.optString("lessonTypeAbbrev", "").takeIf { it != "null" } ?: ""
                val normType = normalizeAcademicLessonType(ltRaw) ?: ltRaw.trim()
                add(
                    ParsedDisrespectfulOmission(
                        subjectId = subjId,
                        subjectAbbrev = subjAbbrev.trim(),
                        lessonType = normType,
                        dateKey = normalizeAcademicDateKey(dateRaw),
                        displayDate = formatAcademicDisplayDate(dateRaw),
                        hours = hrs
                    )
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parseDeadlineTimestamp(date: String): Long =
    runCatching {
        java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.ROOT).apply {
            isLenient = false
        }.parse(date.trim())?.time
    }.getOrNull() ?: Long.MAX_VALUE

private fun startOfTodayTimestamp(): Long = java.util.Calendar.getInstance().run {
    set(java.util.Calendar.HOUR_OF_DAY, 0)
    set(java.util.Calendar.MINUTE, 0)
    set(java.util.Calendar.SECOND, 0)
    set(java.util.Calendar.MILLISECOND, 0)
    timeInMillis
}

data class AcademicSubjectProgress(
    val id: Int? = null,
    val name: String,
    val abbrev: String = name,
    val totalLabs: Int = 0,
    val submittedLabs: Int = 0,
    val marks: List<AcademicMarkInfo> = emptyList(),
    val averageMark: Double? = null,
    val hasLabs: Boolean = totalLabs > 0,
    val percentageMarks: List<AcademicPercentageMarkInfo> = emptyList(),
    val lessonTypes: List<String>? = emptyList(),
    val omissions: List<AcademicOmissionInfo>? = emptyList(),
    val deadlineInfo: AcademicDeadlineInfo? = null
)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AcademicSubjectDetailDialog(
    subj: AcademicSubjectProgress,
    minCardBg: Color,
    minBorder: Color,
    minTextPrimary: Color,
    minTextSecondary: Color,
    currentAccent: Color,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    val popupBg = if (minCardBg.alpha < 0.9f) {
        if (isDarkTheme) AppleTokens.Tile2 else AppleTokens.CanvasWhite
    } else {
        minCardBg
    }
    val errorColor = if (isDarkTheme) Color(0xFFF44336) else Color(0xFFB71C1C)
    val typeOrder = listOf("ЛР", "ПЗ", "ЛК", "СЕМ", "КП", "Конс")
    val allTypesList = remember(subj) {
        val rawTypes = subj.lessonTypes.orEmpty().ifEmpty {
            subj.marks.mapNotNull { normalizeAcademicLessonType(it.lessonType) ?: it.lessonType }.distinct()
        }
        rawTypes.distinct().sortedBy { type ->
            val idx = typeOrder.indexOf(type)
            if (idx >= 0) idx else 99
        }
    }
    val omissionsList = subj.omissions.orEmpty()
    val percentageList = subj.percentageMarks.orEmpty()
    val deadlineInfo = subj.deadlineInfo
    val hasAnySection = subj.marks.isNotEmpty() || omissionsList.isNotEmpty() || percentageList.isNotEmpty() || deadlineInfo != null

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = subj.name.ifBlank { subj.abbrev },
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = minTextPrimary
                    )
                    if (allTypesList.isNotEmpty() || subj.averageMark != null) {
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allTypesList.forEach { t ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = t,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = minTextPrimary
                                    )
                                }
                            }
                            subj.averageMark?.let { avg ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(currentAccent.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Ср. ${String.format(java.util.Locale.US, "%.2f", avg)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = currentAccent
                                    )
                                }
                            }
                        }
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

            if (subj.marks.isNotEmpty()) {
                val marksByType = remember(subj.marks) {
                    subj.marks.groupBy { m ->
                        normalizeAcademicLessonType(m.lessonType)
                            ?: if ((m.taskNumber ?: 0) > 0) "ЛР" else "Другое"
                    }.entries.sortedBy { entry ->
                        val idx = typeOrder.indexOf(entry.key)
                        if (idx >= 0) idx else 99
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Отметки",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = minTextSecondary
                    )
                    marksByType.forEach { (typeKey, marksInType) ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = typeKey,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = currentAccent
                            )
                            val lessonGroups = marksInType.groupBy { m ->
                                if (m.lessonId != null) "id:${m.lessonId}" else "dt:${m.dateString.orEmpty()}"
                            }.values
                            lessonGroups.forEach { lessonMarks ->
                                val dateText = lessonMarks.firstOrNull()?.dateString?.takeIf { it.isNotBlank() } ?: "Без даты"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dateText,
                                        fontSize = 14.sp,
                                        color = minTextSecondary,
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                    androidx.compose.foundation.layout.FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        lessonMarks.forEach { m ->
                                            val markTint = gradebookMarkColor(m.mark.toString(), minTextSecondary, isDarkTheme)
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(markTint.copy(alpha = 0.14f))
                                                    .border(1.dp, markTint.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = m.mark.toString(),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = markTint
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

            if (omissionsList.isNotEmpty()) {
                if (subj.marks.isNotEmpty()) {
                    HorizontalDivider(color = minBorder.copy(alpha = 0.6f), thickness = 1.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Пропуски",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = minTextSecondary
                    )
                    omissionsList.forEach { omission ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = listOf(omission.lessonType, omission.date).filter { it.isNotBlank() }.joinToString(" · "),
                                fontSize = 14.sp,
                                color = minTextPrimary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = "${omission.hours}ч",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = errorColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (percentageList.isNotEmpty()) {
                if (subj.marks.isNotEmpty() || omissionsList.isNotEmpty()) {
                    HorizontalDivider(color = minBorder.copy(alpha = 0.6f), thickness = 1.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(currentAccent.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "КПР",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = currentAccent
                        )
                    }
                    percentageList.forEach { pMark ->
                        val pctStr = if (pMark.number % 1.0 == 0.0) {
                            pMark.number.toInt().toString()
                        } else {
                            pMark.number.toString()
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pMark.date.ifBlank { "Этап" },
                                fontSize = 14.sp,
                                color = minTextSecondary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = "$pctStr%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = minTextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (deadlineInfo != null) {
                if (subj.marks.isNotEmpty() || omissionsList.isNotEmpty() || percentageList.isNotEmpty()) {
                    HorizontalDivider(color = minBorder.copy(alpha = 0.6f), thickness = 1.dp)
                }
                val todayStart = remember { startOfTodayTimestamp() }
                val sortedDeadlines = remember(deadlineInfo) {
                    deadlineInfo.deadlines.orEmpty().sortedBy { parseDeadlineTimestamp(it.date) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Дедлайны",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = minTextSecondary
                    )
                    Text(
                        text = deadlineInfo.totalLabs?.let { total ->
                            "ЛР: ${deadlineInfo.submittedLabs}/$total"
                        } ?: "Сдано ЛР: ${deadlineInfo.submittedLabs}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = minTextPrimary
                    )
                    if (sortedDeadlines.isEmpty()) {
                        Text(
                            text = "Преподаватель не указал дедлайны или количество ЛР",
                            fontSize = 13.sp,
                            color = errorColor
                        )
                    } else {
                        sortedDeadlines.forEach { deadline ->
                            val isOverdue = parseDeadlineTimestamp(deadline.date) < todayStart
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = deadline.taskNumber?.let { "Задание $it" } ?: "",
                                    fontSize = 14.sp,
                                    color = minTextSecondary,
                                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Срок: ${deadline.date}",
                                        fontSize = 14.sp,
                                        color = minTextPrimary
                                    )
                                    if (isOverdue) {
                                        Text(
                                            text = "Просрочено",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = errorColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!hasAnySection) {
                Text(
                    text = "Нет дополнительных данных по предмету",
                    fontSize = 14.sp,
                    color = minTextSecondary
                )
            }
        }
    }
}

@Composable
fun AppleSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    isDarkTheme: Boolean = false,
    accentColor: Color? = null,
    trackColor: Color? = null,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier
) {
    val trackBg = trackColor ?: if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFE5E5EA)
    val thumbBg = if (isDarkTheme) Color(0xFF2C2C2E) else Color.White
    val textActive = accentColor ?: if (isDarkTheme) Color.White else AppleTokens.Ink
    val textInactive = if (isDarkTheme) Color.White.copy(alpha = 0.55f) else AppleTokens.InkMuted48

    val scrollSegments = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.30f && items.size >= 3

    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .background(trackBg)
            .padding(2.dp)
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = (if (scrollSegments) {
                androidx.compose.ui.Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            } else {
                androidx.compose.ui.Modifier.fillMaxWidth()
            }).height(IntrinsicSize.Min),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, title ->
                val isSelected = index == selectedIndex
                androidx.compose.foundation.layout.Box(
                    modifier = (if (scrollSegments) {
                        androidx.compose.ui.Modifier.widthIn(min = 96.dp)
                    } else {
                        androidx.compose.ui.Modifier.weight(1f)
                    })
                        .fillMaxHeight()
                        .heightIn(min = 36.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                        .background(if (isSelected) thumbBg else Color.Transparent)
                        .then(
                            if (isSelected) {
                                androidx.compose.ui.Modifier.shadow(
                                    elevation = 2.dp,
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                    spotColor = Color.Black.copy(alpha = 0.12f),
                                    ambientColor = Color.Black.copy(alpha = 0.05f)
                                )
                            } else androidx.compose.ui.Modifier
                        )
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                AppHapticManager.playClick()
                                onSelectIndex(index)
                            }
                        )
                        .padding(horizontal = if (scrollSegments) 14.dp else 6.dp, vertical = 6.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    AutoResizedText(
                        text = title,
                        fontSize = 13.sp,
                        minFontSize = 9.5.sp,
                        fontWeight = if (isSelected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
                        color = if (isSelected) textActive else textInactive,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun MinMarksScreen(
    MinBg: androidx.compose.ui.graphics.Color,
    MinCardBg: androidx.compose.ui.graphics.Color,
    MinBorder: androidx.compose.ui.graphics.Color,
    MinTextPrimary: androidx.compose.ui.graphics.Color,
    MinTextSecondary: androidx.compose.ui.graphics.Color,
    currentAccent: androidx.compose.ui.graphics.Color,
    isDarkTheme: Boolean = true,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var subjectsList by remember { mutableStateOf<List<AcademicSubjectProgress>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            kotlinx.coroutines.delay(2500L)
            isRefreshing = false
        }
    }
    var studentRating by remember { mutableStateOf<Double?>(null) }
    var studentRatingPosition by remember { mutableStateOf<Int?>(null) }
    var selectedFilter by remember { mutableIntStateOf(0) } // 0: Все, 1: Лабораторные, 2: С оценками
    var searchQuery by remember { mutableStateOf("") }
    var isAuthorized by remember { mutableStateOf(false) }
    var currentGroup by remember { mutableStateOf("") }
    var selectedSubjectForDialog by remember { mutableStateOf<AcademicSubjectProgress?>(null) }

    androidx.activity.compose.BackHandler { onBack() }

    val coroutineScope = rememberCoroutineScope()

    val loadData: (Boolean) -> Unit = remember(context) {
        { isUserRefresh ->
            coroutineScope.launch {
                if (isUserRefresh) isRefreshing = true else if (subjectsList.isEmpty()) isLoading = true
                withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        val prefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
                        val token = SecureAuthStorage.getAuthToken(context)
                        val loginGroup = prefs.getString("login_group", "").takeIf { !it.isNullOrBlank() }
                            ?: prefs.getString("selectedGroup", "310101") ?: "310101"

                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            isAuthorized = token.isNotBlank()
                            currentGroup = loginGroup
                        }

                        // Version check for cache invalidation when lesson-type breakdown, taskCount, or KPR percentages are updated
                        val cachedVersion = prefs.getInt("academic_progress_version", 1)
                        if (cachedVersion < 5) {
                            prefs.edit().remove("cached_academic_progress").putInt("academic_progress_version", 5).apply()
                        }

                        // 1. Try to load cached academic progress only if authorized
                        if (token.isNotBlank()) {
                            val cachedJson = prefs.getString("cached_academic_progress", null)
                            if (cachedJson != null && subjectsList.isEmpty()) {
                                try {
                                    val type = object : com.google.gson.reflect.TypeToken<List<AcademicSubjectProgress>>() {}.type
                                    val cached: List<AcademicSubjectProgress>? = com.google.gson.Gson().fromJson(cachedJson, type)
                                    if (!cached.isNullOrEmpty()) {
                                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            subjectsList = cached.sortedBy { it.name.trim().lowercase() }
                                            isLoading = false
                                        }
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                        }

                        // Helper to extract student rating
                        val extractRatingFromJson: (String) -> Unit = { bodyStr ->
                            try {
                                val trimmed = bodyStr.trim()
                                if (trimmed.startsWith("{")) {
                                    val root = org.json.JSONObject(trimmed)
                                    if (root.has("rating")) {
                                        val r = root.optDouble("rating")
                                        if (r > 0.0) studentRating = r
                                    }
                                    if (root.has("place") || root.has("position")) {
                                        val p = root.optInt("place", root.optInt("position", 0))
                                        if (p > 0) studentRatingPosition = p
                                    }
                                }
                            } catch (e: Exception) {}
                        }
                        if (token.isNotBlank()) {
                            listOfNotNull(
                                prefs.getString("cached_gradebook", null),
                                prefs.getString("cached_profile", null)
                            ).forEach { extractRatingFromJson(it) }
                        }

                        var fetchedFromApi = false

                        // 2. Fetch from BSUIR IIS personal-rating endpoint if token is present
                        if (token.isNotBlank()) {
                            try {
                                val ratingResp = com.example.schedule.BsuirApi.getPersonalRating(token, context)
                                if (ratingResp?.subjects != null && ratingResp.subjects.isNotEmpty()) {
                                    var disrespectfulRaw = prefs.getString("cached_disrespectful_omissions", null)
                                    try {
                                        val disReq = com.example.schedule.NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/disrespectful-omissions-by-student", token)
                                        com.example.schedule.NetworkClient.executeWithAuth(disReq, context).use { disResp ->
                                            val disBody = disResp.body?.string()?.trim()
                                            if (disResp.isSuccessful && !disBody.isNullOrBlank()) {
                                                disrespectfulRaw = disBody
                                                prefs.edit().putString("cached_disrespectful_omissions", disBody).apply()
                                            }
                                        }
                                    } catch (_: Exception) {}
                                    val disrespectfulOmissions = parseDisrespectfulOmissionsJson(disrespectfulRaw)
                                    val lessonsById = ratingResp.subjects
                                        .flatMap { it.lessonTypes.orEmpty() }
                                        .flatMap { it.lessons.orEmpty() }
                                        .mapNotNull { l -> l.id?.let { id -> id to l } }
                                        .toMap()

                                    val deadlinesMap = ratingResp.deadlines?.associate { (it.termHoursId ?: -1) to (it.taskCount ?: it.labCount ?: 0) } ?: emptyMap()
                                    val scheduleLessons = try {
                                        val dm = DataManager(context)
                                        dm.getLessonsForTarget(loginGroup).ifEmpty { dm.getLessons() }
                                    } catch (_: Exception) { emptyList() }
                                    val parsed = ratingResp.subjects.map { subj ->
                                        val sName = subj.name ?: subj.abbrev ?: ""
                                        val sAbbrev = subj.abbrev ?: subj.name ?: ""

                                        val labTypes = subj.lessonTypes?.filter {
                                            val norm = normalizeAcademicLessonType(it.abbrev)
                                            if (norm != null) norm == "ЛР" else (it.id ?: 0) == 4
                                        } ?: emptyList()

                                        var totalLabs = 0
                                        for (lt in labTypes) {
                                            val dlCount = deadlinesMap[lt.termHoursId] ?: 0
                                            if (dlCount > totalLabs) totalLabs = dlCount
                                        }
                                        if (totalLabs == 0 && labTypes.isNotEmpty()) {
                                            val allTaskNumbers = labTypes.flatMap { lt ->
                                                lt.lessons?.flatMap { l -> (l.marks?.mapNotNull { it.taskNumber } ?: emptyList()) } ?: emptyList()
                                            }
                                            totalLabs = if (allTaskNumbers.isNotEmpty()) allTaskNumbers.maxOrNull() ?: 4 else {
                                                labTypes.sumOf { it.lessons?.size ?: 0 }.coerceIn(2, 8)
                                            }
                                        }

                                        val submittedTasks = mutableSetOf<Int>()
                                        var genericSubmitted = 0
                                        for (lt in labTypes) {
                                            lt.lessons?.forEach { l ->
                                                val validMarks = l.marks?.filter { (it.mark ?: 0) > 0 } ?: emptyList()
                                                if (validMarks.isNotEmpty()) {
                                                    validMarks.forEach { m ->
                                                        val taskNum = m.taskNumber
                                                        if (taskNum != null && taskNum > 0) submittedTasks.add(taskNum)
                                                        else genericSubmitted++
                                                    }
                                                }
                                            }
                                        }
                                        val submittedLabs = (if (submittedTasks.isNotEmpty()) submittedTasks.size else genericSubmitted).coerceAtMost(if (totalLabs > 0) totalLabs else 99)

                                        val matchingDeadlineGroups = ratingResp.deadlines.orEmpty().filter { dl ->
                                            labTypes.any { it.termHoursId == dl.termHoursId }
                                        }
                                        val hasLabLessons = labTypes.any { !it.lessons.isNullOrEmpty() }
                                        val explicitLabCountZero = matchingDeadlineGroups.isNotEmpty() &&
                                            matchingDeadlineGroups.all { (it.labCount ?: it.taskCount) == 0 }
                                        val subjDeadlineInfo = if (hasLabLessons && !explicitLabCountZero) {
                                            val apiTotalLabs = matchingDeadlineGroups
                                                .mapNotNull { it.labCount ?: it.taskCount }
                                                .maxOrNull()
                                                ?.takeIf { it > 0 }
                                            val deadlineEntries = matchingDeadlineGroups
                                                .flatMap { it.deadlines.orEmpty() }
                                                .mapNotNull { dl ->
                                                    val lessonDate = lessonsById[dl.lessonId]?.dateString?.takeIf { it.isNotBlank() }
                                                    lessonDate?.let { AcademicDeadlineEntry(date = it, taskNumber = dl.taskNumber) }
                                                }
                                            AcademicDeadlineInfo(
                                                totalLabs = apiTotalLabs,
                                                submittedLabs = submittedLabs,
                                                deadlines = deadlineEntries
                                            )
                                        } else {
                                            null
                                        }

                                        val scheduleNonLabTypes = scheduleLessons
                                            .filter { sl ->
                                                sl.title.trim().equals(sAbbrev.trim(), ignoreCase = true) ||
                                                    sl.subjectFullName.trim().equals(sName.trim(), ignoreCase = true)
                                            }
                                            .mapNotNull { normalizeAcademicLessonType(it.lessonType) }
                                            .filter { it != "ЛР" }
                                            .distinct()

                                        val marksList = mutableListOf<AcademicMarkInfo>()
                                        val allSubjectTypes = linkedSetOf<String>()
                                        val subjectOmissions = mutableListOf<AcademicOmissionInfo>()
                                        val matchedOmissionKeys = mutableSetOf<Triple<String, String, String>>()
                                        val subjOmissionsPool = disrespectfulOmissions.filter { om ->
                                            (subj.id != null && om.subjectId == subj.id) ||
                                                (om.subjectAbbrev.isNotBlank() && om.subjectAbbrev.equals(sAbbrev.trim(), ignoreCase = true))
                                        }

                                        subj.lessonTypes?.forEach { lt ->
                                            val normAbbrev = normalizeAcademicLessonType(lt.abbrev)
                                            val ltId = lt.id ?: 0
                                            val resolvedType = normAbbrev ?: when {
                                                ltId == 4 -> "ЛР"
                                                scheduleNonLabTypes.size == 1 -> scheduleNonLabTypes.first()
                                                ltId == 1 -> "ЛК"
                                                ltId == 2 -> "ПЗ"
                                                ltId == 3 -> "СЕМ"
                                                else -> "Другое"
                                            }
                                            allSubjectTypes.add(resolvedType)

                                            lt.lessons.orEmpty()
                                                .groupBy { normalizeAcademicDateKey(it.dateString) }
                                                .forEach { (dateKey, lessonsOnDate) ->
                                                    if (dateKey.isNotBlank()) {
                                                        val matchingOms = subjOmissionsPool.filter { om ->
                                                            om.dateKey == dateKey &&
                                                                (om.lessonType.equals(resolvedType, ignoreCase = true) ||
                                                                    om.lessonType.equals(lt.abbrev?.trim().orEmpty(), ignoreCase = true))
                                                        }
                                                        val hoursSum = matchingOms.sumOf { it.hours }
                                                        if (hoursSum > 0) {
                                                            val targetLesson = lessonsOnDate.firstOrNull { (it.gradebookOmissions ?: 0) > 0 } ?: lessonsOnDate.first()
                                                            subjectOmissions.add(
                                                                AcademicOmissionInfo(
                                                                    lessonType = resolvedType,
                                                                    date = targetLesson.dateString?.takeIf { it.isNotBlank() } ?: formatAcademicDisplayDate(dateKey),
                                                                    hours = hoursSum
                                                                )
                                                            )
                                                            matchingOms.forEach { om ->
                                                                matchedOmissionKeys.add(Triple(om.lessonType.uppercase(), om.dateKey, om.displayDate))
                                                            }
                                                        }
                                                    }
                                                }

                                            lt.lessons?.forEach { l ->
                                                l.marks?.forEach { m ->
                                                    val mVal = m.mark ?: 0
                                                    if (mVal > 0) {
                                                        val finalType = normAbbrev ?: if ((m.taskNumber ?: 0) > 0) "ЛР" else resolvedType
                                                        marksList.add(
                                                            AcademicMarkInfo(
                                                                mark = mVal,
                                                                taskNumber = m.taskNumber,
                                                                lessonType = finalType,
                                                                dateString = l.dateString,
                                                                controlPoint = l.controlPoint,
                                                                lessonId = l.id
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        subjOmissionsPool
                                            .filter { om -> Triple(om.lessonType.uppercase(), om.dateKey, om.displayDate) !in matchedOmissionKeys }
                                            .groupBy { it.lessonType to it.displayDate }
                                            .forEach { (key, list) ->
                                                val totalHrs = list.sumOf { it.hours }
                                                if (totalHrs > 0) {
                                                    subjectOmissions.add(
                                                        AcademicOmissionInfo(
                                                            lessonType = key.first,
                                                            date = key.second,
                                                            hours = totalHrs
                                                        )
                                                    )
                                                }
                                            }

                                        val avg = if (marksList.isNotEmpty()) marksList.map { it.mark }.average() else null
                                        val sNameNorm = sName.trim()
                                        val sAbbrevNorm = sAbbrev.trim()
                                        val subjPercentages = ratingResp.percentageMarks
                                            ?.filter { pm ->
                                                val disc = pm.discipline?.trim() ?: ""
                                                pm.number != null && disc.isNotBlank() && (
                                                    disc.equals(sAbbrevNorm, ignoreCase = true) ||
                                                        disc.equals(sNameNorm, ignoreCase = true)
                                                    )
                                            }
                                            ?.map { pm ->
                                                AcademicPercentageMarkInfo(
                                                    date = pm.date?.trim() ?: "",
                                                    number = pm.number ?: 0.0
                                                )
                                            } ?: emptyList()

                                        AcademicSubjectProgress(
                                            id = subj.id,
                                            name = sName,
                                            abbrev = sAbbrev,
                                            totalLabs = totalLabs,
                                            submittedLabs = submittedLabs,
                                            marks = marksList,
                                            averageMark = avg,
                                            percentageMarks = subjPercentages,
                                            lessonTypes = allSubjectTypes.toList(),
                                            omissions = subjectOmissions,
                                            deadlineInfo = subjDeadlineInfo
                                        )
                                    }

                                    if (parsed.isNotEmpty()) {
                                        val sortedParsed = parsed.sortedBy { it.name.trim().lowercase() }
                                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            subjectsList = sortedParsed
                                        }
                                        prefs.edit().putString("cached_academic_progress", com.google.gson.Gson().toJson(sortedParsed)).apply()
                                        fetchedFromApi = true
                                    }
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }

                            // Also try markbook for rating / GPA
                            try {
                                val markbookJson = com.example.schedule.BsuirApi.getMarkBook(token, context)
                                if (!markbookJson.isNullOrBlank()) {
                                    extractRatingFromJson(markbookJson)
                                    val mObj = org.json.JSONObject(markbookJson)
                                    if (mObj.has("averageMark")) {
                                        val mbGpa = mObj.optDouble("averageMark")
                                        if (mbGpa > 0.0 && studentRating == null) {
                                            studentRating = mbGpa
                                        }
                                    }
                                }
                            } catch (e: Exception) {}

                            // Also try group rating
                            if (studentRatingPosition == null && loginGroup.isNotBlank()) {
                                for (ratingUrl in listOf(
                                    "https://iis.bsuir.by/api/v1/rating/last?studentGroup=$loginGroup",
                                    "https://iis.bsuir.by/api/v1/rating/group?studentGroup=$loginGroup"
                                )) {
                                    try {
                                        val rReq = com.example.schedule.NetworkClient.buildGetRequest(ratingUrl, token)
                                        com.example.schedule.NetworkClient.executeWithAuth(rReq, context).use { rResp ->
                                            val rBody = rResp.body?.string()
                                            if (rResp.isSuccessful && !rBody.isNullOrBlank()) {
                                                extractRatingFromJson(rBody)
                                            }
                                        }
                                    } catch (e: Exception) {}
                                    if (studentRatingPosition != null) break
                                }
                            }
                        }

                        // 3. Fallback: If not fetched from API and subjectsList is still empty, load from group schedule
                        if (!fetchedFromApi && subjectsList.isEmpty() && loginGroup.isNotBlank()) {
                            try {
                                val schedResp = if (loginGroup.any { it.isLetter() }) {
                                    com.example.schedule.BsuirApi.getEmployeeSchedule(loginGroup)
                                } else {
                                    com.example.schedule.BsuirApi.getGroupSchedule(loginGroup)
                                }

                                val scheduleSubjects = mutableMapOf<String, Boolean>()
                                val schedules = (if (!schedResp?.schedules.isNullOrEmpty()) schedResp?.schedules else schedResp?.nextSchedules) ?: emptyMap()
                                schedules.forEach { (_, dayLessons) ->
                                    dayLessons.forEach { l ->
                                        val sName = l.subject?.takeIf { it.isNotBlank() } ?: l.subjectFullName ?: ""
                                        if (sName.isNotBlank()) {
                                            val isLab = l.lessonTypeAbbrev?.contains("ЛР", ignoreCase = true) == true
                                            val existingHasLab = scheduleSubjects[sName] ?: false
                                            scheduleSubjects[sName] = existingHasLab || isLab
                                        }
                                    }
                                }
                                schedResp?.exams?.forEach { exam ->
                                    val sName = exam.subject?.takeIf { it.isNotBlank() } ?: exam.subjectFullName ?: ""
                                    if (sName.isNotBlank() && !scheduleSubjects.containsKey(sName)) {
                                        scheduleSubjects[sName] = false
                                    }
                                }

                                if (scheduleSubjects.isNotEmpty()) {
                                    val fallbackList = scheduleSubjects.map { (name, hasLabs) ->
                                        AcademicSubjectProgress(
                                            name = name,
                                            abbrev = name,
                                            totalLabs = if (hasLabs) 6 else 0,
                                            submittedLabs = 0,
                                            marks = emptyList(),
                                            averageMark = null
                                        )
                                    }.sortedBy { it.name.trim().lowercase() }

                                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        subjectsList = fallbackList
                                    }
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }

                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            isLoading = false
                            isRefreshing = false
                        }
                    } catch (e: Exception) {
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            isLoading = false
                            isRefreshing = false
                        }
                    } finally {
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            isLoading = false
                            isRefreshing = false
                        }
                    }
                }
            }
        }
    }

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                loadData(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        loadData(false)
    }

    val overallGpa = remember(subjectsList) {
        val allMarks = subjectsList.flatMap { it.marks }.map { it.mark.toDouble() }
        if (allMarks.isNotEmpty()) allMarks.average() else 0.0
    }
    val totalAssignedLabs = remember(subjectsList) {
        subjectsList.sumOf { it.totalLabs }
    }
    val totalSubmittedLabs = remember(subjectsList) {
        subjectsList.sumOf { it.submittedLabs }
    }
    val labsCompletionPercent = remember(totalAssignedLabs, totalSubmittedLabs) {
        if (totalAssignedLabs > 0) ((totalSubmittedLabs.toFloat() / totalAssignedLabs.toFloat()) * 100f).toInt() else 0
    }
    val gradedSubjectsCount = remember(subjectsList) {
        subjectsList.count { it.marks.isNotEmpty() }
    }
    val labSubjectsCount = remember(subjectsList) {
        subjectsList.count { it.hasLabs }
    }

    val filteredSubjects = remember(subjectsList, searchQuery) {
        if (searchQuery.isBlank()) subjectsList else {
            subjectsList.filter { subj ->
                subj.name.contains(searchQuery, ignoreCase = true) || subj.abbrev.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val appleBg = MinBg
    val appleTextPrimary = MinTextPrimary
    val appleTextSecondary = MinTextSecondary
    val appleAccent = currentAccent

    val refreshRotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isRefreshing) 360f else 0f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(800, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "refreshAnim"
    )

    val marksListState = androidx.compose.foundation.lazy.rememberLazyListState()

    androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .background(appleBg)
    ) {
        ApplePullToRefreshContainer(
            isRefreshing = isRefreshing,
            onRefresh = {
                if (!isRefreshing) {
                    loadData(true)
                }
            },
            accentColor = appleAccent,
            indicatorColor = appleTextPrimary,
            canScrollBackward = { marksListState.canScrollBackward }
        ) { pullOffsetDp ->
            androidx.compose.foundation.lazy.LazyColumn(
                state = marksListState,
                modifier = androidx.compose.ui.Modifier
                    .fillMaxSize()
                    .offset(y = pullOffsetDp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 28.dp,
                    bottom = 48.dp
                ),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)
            ) {
            // 1. Header with Title
            item {
                androidx.compose.foundation.layout.Row(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                ) {
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier.weight(1f)
                    ) {
                        AutoResizedText(
                            text = "Успеваемость",
                            style = AppleTypography.heroDisplayLarge(),
                            fontSize = 32.sp,
                            minFontSize = 18.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = appleTextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            // 2. Hero KPI Cards: Overall GPA + Laboratory Progress
            item {
                androidx.compose.foundation.layout.Row(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    // Card 1: Средний балл
                    AppleCard(
                        modifier = androidx.compose.ui.Modifier.weight(1f),
                        isDarkTheme = isDarkTheme,
                        cardBg = Color.Transparent,
                        cardBorder = Color.Transparent,
                        hasProductShadow = false
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Outlined.Analytics,
                                contentDescription = null,
                                tint = appleTextSecondary,
                                modifier = androidx.compose.ui.Modifier.size(16.dp)
                            )
                            AutoResizedText(
                                text = "Средний балл",
                                style = AppleTypography.finePrint(),
                                fontSize = 12.sp,
                                minFontSize = 8.5.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                color = appleTextSecondary,
                                maxLines = 1,
                                modifier = androidx.compose.ui.Modifier.weight(1f)
                            )
                        }
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))

                        AutoResizedText(
                            text = if (overallGpa > 0.0) String.format(java.util.Locale.US, "%.2f", overallGpa) else "—",
                            style = AppleTypography.heroDisplayLarge(),
                            fontSize = 32.sp,
                            minFontSize = 20.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = appleTextPrimary,
                            maxLines = 1
                        )

                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                                .background(appleAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.10f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            val badgeLabel = when {
                                overallGpa >= 8.0 -> "Отлично"
                                overallGpa >= 6.5 -> "Хорошо"
                                overallGpa >= 5.0 -> "Удовлетвор."
                                else -> "Нет оценок"
                            }
                            AutoResizedText(
                                text = if (gradedSubjectsCount > 0) "$badgeLabel · $gradedSubjectsCount предм." else badgeLabel,
                                style = AppleTypography.finePrint(),
                                fontSize = 11.sp,
                                minFontSize = 8.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                color = appleAccent,
                                maxLines = 1
                            )
                        }
                    }

                    // Card 2: Лабораторные работы
                    AppleCard(
                        modifier = androidx.compose.ui.Modifier.weight(1f),
                        isDarkTheme = isDarkTheme,
                        cardBg = Color.Transparent,
                        cardBorder = Color.Transparent,
                        hasProductShadow = false
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = appleTextSecondary,
                                modifier = androidx.compose.ui.Modifier.size(16.dp)
                            )
                            AutoResizedText(
                                text = "Лабораторные",
                                style = AppleTypography.finePrint(),
                                fontSize = 12.sp,
                                minFontSize = 8.5.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                color = appleTextSecondary,
                                maxLines = 1,
                                modifier = androidx.compose.ui.Modifier.weight(1f)
                            )
                        }
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))

                        androidx.compose.foundation.layout.Row(
                            verticalAlignment = androidx.compose.ui.Alignment.Bottom
                        ) {
                            AutoResizedText(
                                text = "$totalSubmittedLabs",
                                style = AppleTypography.heroDisplayLarge(),
                                fontSize = 32.sp,
                                minFontSize = 20.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = appleTextPrimary,
                                maxLines = 1
                            )
                            AutoResizedText(
                                text = " / $totalAssignedLabs",
                                style = AppleTypography.callout(),
                                fontSize = 17.sp,
                                minFontSize = 11.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                                color = appleTextSecondary,
                                maxLines = 1,
                                modifier = androidx.compose.ui.Modifier.padding(bottom = 3.dp, start = 3.dp)
                            )
                        }

                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(10.dp))

                        // Apple capsule progress bar (themed accent)
                        val labProgressFraction = if (totalAssignedLabs > 0) {
                            (totalSubmittedLabs.toFloat() / totalAssignedLabs.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                                .background(if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f))
                        ) {
                            androidx.compose.foundation.layout.Box(
                                modifier = androidx.compose.ui.Modifier
                                    .fillMaxWidth(fraction = labProgressFraction)
                                    .fillMaxHeight()
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                                    .background(appleAccent)
                            )
                        }

                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(6.dp))
                        AutoResizedText(
                            text = if (labProgressFraction >= 1f) "Все сданы (100%)" else "$labsCompletionPercent% сдано",
                            style = AppleTypography.footnote(),
                            fontSize = 11.5.sp,
                            minFontSize = 8.5.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = appleAccent,
                            maxLines = 1
                        )
                    }
                }
            }

            // 3. Authorization banner (if offline/guest)
            if (!isAuthorized) {
                item {
                    AppleCard(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        isDarkTheme = isDarkTheme,
                        cardBg = Color.Transparent,
                        cardBorder = Color.Transparent,
                        hasProductShadow = false
                    ) {
                        androidx.compose.foundation.layout.Row(
                            verticalAlignment = androidx.compose.ui.Alignment.Top,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                        ) {
                            androidx.compose.foundation.layout.Box(
                                modifier = androidx.compose.ui.Modifier
                                    .size(36.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(appleAccent.copy(alpha = 0.15f)),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                androidx.compose.material3.Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Outlined.Lock,
                                    contentDescription = "Авторизация",
                                    tint = appleAccent,
                                    modifier = androidx.compose.ui.Modifier.size(18.dp)
                                )
                            }
                            androidx.compose.foundation.layout.Column(
                                modifier = androidx.compose.ui.Modifier.weight(1f)
                            ) {
                                androidx.compose.material3.Text(
                                    text = "Синхронизация с ИИС БГУИР",
                                    style = AppleTypography.subheadline().copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                                    color = appleTextPrimary
                                )
                                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(2.dp))
                                androidx.compose.material3.Text(
                                    text = "Войдите в профиле в свой аккаунт ИИС БГУИР, чтобы загрузить персональные отметки и точное количество сданных лабораторных.",
                                    style = AppleTypography.footnote().copy(fontSize = 12.5.sp),
                                    color = appleTextSecondary
                                )
                            }
                        }
                    }
                }
            }



            // 5. Search Bar (if list is not empty)
            if (subjectsList.size > 3) {
                item {
                    AppleSearchInput(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Поиск",
                        isDarkTheme = isDarkTheme,
                        inputBg = MinCardBg,
                        inputBorder = MinBorder,
                        inputTextColor = appleTextPrimary,
                        inputIconColor = appleTextSecondary,
                        cursorColor = appleAccent
                    )
                }
            }

            // 6. Loading Indicator
            if (isLoading && subjectsList.isEmpty()) {
                item {
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = appleAccent,
                            modifier = androidx.compose.ui.Modifier.size(36.dp)
                        )
                    }
                }
            } else if (filteredSubjects.isEmpty()) {
                item {
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        androidx.compose.foundation.layout.Column(
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            androidx.compose.material3.Text(
                                text = if (searchQuery.isNotBlank()) "Ничего не найдено" else "Нет предметов",
                                style = AppleTypography.subheadline().copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                                color = appleTextPrimary
                            )
                            androidx.compose.material3.Text(
                                text = if (searchQuery.isNotBlank()) "Попробуйте изменить поисковый запрос" else "Данные по предметам пока отсутствуют",
                                style = AppleTypography.footnote(),
                                color = appleTextSecondary
                            )
                        }
                    }
                }
            } else {
                // 7. Subject Cards List
                items(filteredSubjects.size) { idx ->
                    val subj = filteredSubjects[idx]
                    AppleCard(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        isDarkTheme = isDarkTheme,
                        cardBg = Color.Transparent,
                        cardBorder = Color.Transparent,
                        onClick = { selectedSubjectForDialog = subj },
                        hasProductShadow = false
                    ) {
                        // Top row: Subject Title & Average Mark Pill
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                        ) {
                            val shortName = subj.abbrev.takeIf { it.isNotBlank() } ?: subj.name
                            androidx.compose.foundation.layout.Column(
                                modifier = androidx.compose.ui.Modifier.weight(1f)
                            ) {
                                androidx.compose.material3.Text(
                                    text = shortName,
                                    style = AppleTypography.subheadline().copy(
                                        fontSize = 17.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                    ),
                                    color = appleTextPrimary,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }

                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(12.dp))

                            // Average pill
                            if (subj.averageMark != null) {
                                val avgVal = subj.averageMark
                                androidx.compose.foundation.layout.Box(
                                    modifier = androidx.compose.ui.Modifier
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    contentAlignment = androidx.compose.ui.Alignment.Center
                                ) {
                                    androidx.compose.material3.Text(
                                        text = String.format(java.util.Locale.US, "%.1f", avgVal),
                                        style = AppleTypography.subheadline().copy(
                                            fontSize = 14.sp,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                        ),
                                        color = appleAccent
                                    )
                                }
                            } else {
                                androidx.compose.material3.Text(
                                    text = "—",
                                    style = AppleTypography.subheadline().copy(
                                        fontSize = 14.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Normal
                                    ),
                                    color = appleTextSecondary.copy(alpha = 0.45f)
                                )
                            }
                        }

                        // Middle row: Lab Progress Scale (if subject has labs)
                        if (subj.hasLabs) {
                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(10.dp))
                            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                            androidx.compose.foundation.layout.FlowRow(
                                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                            ) {
                                androidx.compose.material3.Text(
                                    text = "Лабораторные: ${subj.submittedLabs} из ${subj.totalLabs} сдано",
                                    style = AppleTypography.footnote().copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                                    ),
                                    color = appleTextSecondary
                                )

                                val labFrac = (subj.submittedLabs.toFloat() / subj.totalLabs.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                val labPercent = (labFrac * 100f).toInt()
                                androidx.compose.material3.Text(
                                    text = "$labPercent%",
                                    style = AppleTypography.finePrint().copy(
                                        fontSize = 12.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                    ),
                                    color = appleAccent
                                )
                            }

                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(6.dp))

                            // Apple capsule progress bar (themed accent)
                            val subFrac = (subj.submittedLabs.toFloat() / subj.totalLabs.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            androidx.compose.foundation.layout.Box(
                                modifier = androidx.compose.ui.Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                                    .background(if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f))
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    modifier = androidx.compose.ui.Modifier
                                        .fillMaxWidth(fraction = subFrac)
                                        .fillMaxHeight()
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                                        .background(appleAccent)
                                )
                            }
                        }

                        // Bottom row: Marks divided by lesson types (ЛР, ПЗ, ЛК) & КПР percentages
                        val subjPercentages = subj.percentageMarks.orEmpty()
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(12.dp))
                        if (subj.marks.isNotEmpty()) {
                            val marksByLessonType = remember(subj.marks) {
                                val groups = subj.marks.groupBy { mark ->
                                    normalizeAcademicLessonType(mark.lessonType)
                                        ?: if ((mark.taskNumber ?: 0) > 0) "ЛР" else "Другое"
                                }
                                val order = listOf("ЛР", "ПЗ", "ЛК", "СЕМ", "КП")
                                groups.entries.sortedBy { entry ->
                                    val idx = order.indexOf(entry.key)
                                    if (idx >= 0) idx else 99
                                }
                            }

                            androidx.compose.foundation.layout.Column(
                                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                            ) {
                                marksByLessonType.forEach { (typeKey, marksInGroup) ->
                                    androidx.compose.foundation.layout.Row(
                                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                    ) {
                                        // Category Pill Badge (no background, no border)
                                        androidx.compose.foundation.layout.Box(
                                            modifier = androidx.compose.ui.Modifier
                                                .widthIn(min = 40.dp)
                                                .heightIn(min = 26.dp),
                                            contentAlignment = androidx.compose.ui.Alignment.CenterStart
                                        ) {
                                            androidx.compose.material3.Text(
                                                text = typeKey,
                                                style = AppleTypography.finePrint().copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                                ),
                                                color = appleAccent,
                                                maxLines = 1
                                            )
                                        }

                                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(8.dp))

                                        // Horizontal scroll of marks for this specific lesson type
                                        androidx.compose.foundation.layout.Row(
                                            modifier = androidx.compose.ui.Modifier
                                                .weight(1f)
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(7.dp),
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                        ) {
                                            marksInGroup.forEach { markInfo ->
                                                val mVal = markInfo.mark

                                                androidx.compose.foundation.layout.Box(
                                                    modifier = androidx.compose.ui.Modifier
                                                        .defaultMinSize(minWidth = 34.dp, minHeight = 34.dp)
                                                        .padding(horizontal = 4.dp),
                                                    contentAlignment = androidx.compose.ui.Alignment.Center
                                                ) {
                                                    androidx.compose.material3.Text(
                                                        text = mVal.toString(),
                                                        style = AppleTypography.subheadline().copy(
                                                            fontSize = 16.sp,
                                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                                        ),
                                                        color = appleTextPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (subjPercentages.isNotEmpty()) {
                            if (subj.marks.isNotEmpty()) {
                                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(10.dp))
                            }
                            androidx.compose.foundation.layout.Row(
                                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                                verticalAlignment = androidx.compose.ui.Alignment.Top
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    modifier = androidx.compose.ui.Modifier
                                        .widthIn(min = 40.dp)
                                        .heightIn(min = 24.dp),
                                    contentAlignment = androidx.compose.ui.Alignment.CenterStart
                                ) {
                                    androidx.compose.material3.Text(
                                        text = "КПР",
                                        style = AppleTypography.finePrint().copy(
                                            fontSize = 12.sp,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                        ),
                                        color = appleAccent,
                                        maxLines = 1
                                    )
                                }

                                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(8.dp))

                                androidx.compose.foundation.layout.Column(
                                    modifier = androidx.compose.ui.Modifier.weight(1f),
                                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                                ) {
                                    subjPercentages.forEach { pMark ->
                                        val pctStr = if (pMark.number % 1.0 == 0.0) {
                                            pMark.number.toInt().toString()
                                        } else {
                                            pMark.number.toString()
                                        }
                                        androidx.compose.foundation.layout.Row(
                                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                        ) {
                                            androidx.compose.material3.Text(
                                                text = pMark.date.ifBlank { "Этап" },
                                                style = AppleTypography.footnote().copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Normal
                                                ),
                                                color = appleTextSecondary,
                                                modifier = androidx.compose.ui.Modifier.weight(1f).padding(end = 8.dp)
                                            )
                                            androidx.compose.material3.Text(
                                                text = "$pctStr%",
                                                style = AppleTypography.subheadline().copy(
                                                    fontSize = 14.5.sp,
                                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                                ),
                                                color = appleTextPrimary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (subj.marks.isEmpty()) {
                            androidx.compose.material3.Text(
                                text = "Нет текущих отметок",
                                style = AppleTypography.finePrint().copy(
                                    fontSize = 12.5.sp
                                ),
                                color = appleTextSecondary.copy(alpha = 0.55f)
                            )
                        }
                    }
                }
            }
        }
        }

        selectedSubjectForDialog?.let { subj ->
            AcademicSubjectDetailDialog(
                subj = subj,
                minCardBg = MinCardBg,
                minBorder = MinBorder,
                minTextPrimary = appleTextPrimary,
                minTextSecondary = appleTextSecondary,
                currentAccent = appleAccent,
                isDarkTheme = isDarkTheme,
                onDismiss = { selectedSubjectForDialog = null }
            )
        }
    }
}

data class RealOmissionLesson(
    val subject: String,
    val lessonType: String,
    val dateString: String,
    val hours: Int,
    val isRespectful: Boolean,
    val note: String,
    val teacher: String,
    val monthName: String
)

data class RealExcuseDocument(
    val title: String,
    val note: String,
    val hoursClosed: Int,
    val dates: List<String>,
    val subjects: List<String>
)

@Composable
fun MinAbsencesScreen(MinBg: androidx.compose.ui.graphics.Color, MinCardBg: androidx.compose.ui.graphics.Color, MinBorder: androidx.compose.ui.graphics.Color, MinTextPrimary: androidx.compose.ui.graphics.Color, MinTextSecondary: androidx.compose.ui.graphics.Color, currentAccent: androidx.compose.ui.graphics.Color, isDarkTheme: Boolean = true, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var totalHours by remember { mutableStateOf(0) }
    var unexcusedHours by remember { mutableStateOf(0) }
    var monthlyData by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var monthlyUnexcusedData by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var allLessons by remember { mutableStateOf<List<RealOmissionLesson>>(emptyList()) }
    var excuseDocuments by remember { mutableStateOf<List<RealExcuseDocument>>(emptyList()) }
    var selectedMonth by remember { mutableStateOf<String?>(null) }
    var statusText by remember { mutableStateOf("Загрузка данных из ИИС БГУИР...") }
    var isLoading by remember { mutableStateOf(true) }
    var isNotAuthorized by remember { mutableStateOf(false) }

    var showOrviDialog by remember { mutableStateOf(false) }
    var isSubmittingOrvi by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            val prefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
            val token = SecureAuthStorage.getAuthToken(context)

            val currentUserFio = (prefs.getString("login_fio", null) ?: prefs.getString("user_fio", "") ?: "").trim()

            // Helper to parse omissions JSON
            fun parseOmissionsJson(body: String): Pair<Int, List<RealOmissionLesson>> {
                val nowCal = java.util.Calendar.getInstance()
                val curMonthNum = nowCal.get(java.util.Calendar.MONTH) + 1 // 1..12
                val monthNamesAll = arrayOf("Янв", "Фев", "Мар", "Апр", "Май", "Июн", "Июл", "Авг", "Сен", "Окт", "Ноя", "Дек")
                val jsonArray = if (body.trim().startsWith("[")) {
                    org.json.JSONArray(body)
                } else if (body.trim().startsWith("{")) {
                    val obj = org.json.JSONObject(body)
                    obj.optJSONArray("omissions") ?: obj.optJSONArray("items") ?: org.json.JSONArray()
                } else {
                    org.json.JSONArray()
                }

                // If multiple student entries exist (e.g. headman account), filter to current user
                var studentEntriesCount = 0
                var hasMatchingStudent = false
                if (currentUserFio.isNotBlank()) {
                    for (i in 0 until jsonArray.length()) {
                        val entry = jsonArray.optJSONObject(i) ?: continue
                        val st = entry.optJSONObject("student")
                        if (st != null) {
                            studentEntriesCount++
                            val stFio = st.optString("fio", st.optString("fullName", "")).trim()
                            if (stFio.isNotBlank() && (stFio.equals(currentUserFio, ignoreCase = true) || stFio.contains(currentUserFio, ignoreCase = true) || currentUserFio.contains(stFio, ignoreCase = true))) {
                                hasMatchingStudent = true
                            }
                        }
                    }
                }

                var tHours = 0
                var uHoursCurrentMonth = 0
                val parsedLessons = mutableListOf<RealOmissionLesson>()

                for (i in 0 until jsonArray.length()) {
                    val entry = jsonArray.optJSONObject(i) ?: continue
                    val student = entry.optJSONObject("student")
                    if (student != null && studentEntriesCount > 1 && hasMatchingStudent) {
                        val stFio = student.optString("fio", student.optString("fullName", "")).trim()
                        val matches = stFio.isNotBlank() && (stFio.equals(currentUserFio, ignoreCase = true) || stFio.contains(currentUserFio, ignoreCase = true) || currentUserFio.contains(stFio, ignoreCase = true))
                        if (!matches) continue
                    }
                    val lessonsArray = student?.optJSONArray("lessons")
                    
                    val items = mutableListOf<org.json.JSONObject>()
                    if (lessonsArray != null) {
                        for (j in 0 until lessonsArray.length()) {
                            lessonsArray.optJSONObject(j)?.let { items.add(it) }
                        }
                    } else if (entry.has("gradeBookOmissions") || entry.has("missedHours") || entry.has("omissions") || entry.has("omissionCount") || entry.has("nameLesson") || entry.has("subject")) {
                        items.add(entry)
                    }
                    
                    for (lesson in items) {
                        val omissions = lesson.optInt("gradeBookOmissions", lesson.optInt("missedHours", lesson.optInt("omissions", lesson.optInt("omissionCount", 0))))
                        val isRespectful = lesson.optBoolean("isRespectfulOmission", lesson.optBoolean("respectful", false))
                        val dateString = lesson.optString("dateString", lesson.optString("date", "")).takeIf { it != "null" } ?: ""
                        val subject = lesson.optString("nameLesson", lesson.optString("subject", lesson.optString("lessonName", "Учебное занятие"))).takeIf { it != "null" } ?: "Учебное занятие"
                        val lessonType = lesson.optString("lessonType", lesson.optString("type", "ПЗ")).takeIf { it != "null" } ?: "ПЗ"
                        val note = lesson.optString("note", lesson.optString("reason", lesson.optString("comment", ""))).takeIf { it != "null" } ?: ""
                        val teacher = lesson.optString("teacher", lesson.optString("employee", "")).takeIf { it != "null" } ?: ""

                        var mName = "Другое"
                        var lessonMonthIndex: Int? = null
                        if (dateString.length >= 5) {
                            val parts = dateString.split(".", "-")
                            lessonMonthIndex = if (parts.size >= 2) {
                                if (parts[0].length == 4) parts[1].toIntOrNull() else parts[1].toIntOrNull()
                            } else null
                            if (lessonMonthIndex != null && lessonMonthIndex in 1..12) {
                                mName = monthNamesAll[lessonMonthIndex - 1]
                            }
                        }

                        tHours += omissions
                        if (!isRespectful && (lessonMonthIndex == null || lessonMonthIndex == curMonthNum)) {
                            uHoursCurrentMonth += omissions
                        }

                        if (omissions > 0) {
                            parsedLessons.add(
                                RealOmissionLesson(
                                    subject = subject,
                                    lessonType = lessonType,
                                    dateString = dateString,
                                    hours = omissions,
                                    isRespectful = isRespectful,
                                    note = note,
                                    teacher = teacher,
                                    monthName = mName
                                )
                            )
                        }
                    }
                }
                return tHours to parsedLessons
            }

            // Immediately load cached omissions if available
            val cachedOmissions = prefs.getString("cached_omissions", null)
            val cachedCerts = prefs.getString("cached_omissions_by_student", null)
            if (!cachedOmissions.isNullOrBlank()) {
                try {
                    val (cachedTotal, cachedParsed) = parseOmissionsJson(cachedOmissions)
                    val respectfulList = cachedParsed.filter { it.isRespectful }
                    val docsMap = mutableMapOf<String, MutableList<RealOmissionLesson>>()
                    for (rl in respectfulList) {
                        val key = if (rl.note.isNotBlank()) rl.note else "Справка / Заявление в деканат"
                        docsMap.getOrPut(key) { mutableListOf() }.add(rl)
                    }
                    val cachedDocs = docsMap.map { (key, list) ->
                        RealExcuseDocument(
                            title = if (key.contains("справ", ignoreCase = true) || key.contains("095", ignoreCase = true)) "Медицинская справка" else if (key.contains("заявл", ignoreCase = true)) "Заявление деканата" else "Оправдательный документ",
                            note = key,
                            hoursClosed = list.sumOf { it.hours },
                            dates = list.map { it.dateString }.filter { it.isNotBlank() }.distinct().take(4),
                            subjects = list.map { it.subject }.filter { it.isNotBlank() }.distinct().take(3)
                        )
                    }
                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                        totalHours = cachedTotal
                        unexcusedHours = prefs.getInt("cached_unexcused_hours", 0)
                        allLessons = cachedParsed
                        if (cachedDocs.isNotEmpty()) {
                            excuseDocuments = cachedDocs
                        }
                        statusText = ""
                        isLoading = false
                    }
                } catch (_: Exception) {}
            }

            if (!cachedCerts.isNullOrBlank()) {
                try {
                    val extraDocs = mutableListOf<RealExcuseDocument>()
                    val certJson = if (cachedCerts.trim().startsWith("{")) org.json.JSONObject(cachedCerts) else org.json.JSONObject()
                    val dtoList = certJson.optJSONArray("omissionDtoList") 
                        ?: certJson.optJSONArray("omissions")
                        ?: if (cachedCerts.trim().startsWith("[")) org.json.JSONArray(cachedCerts) else null

                    if (dtoList != null && dtoList.length() > 0) {
                        for (k in 0 until dtoList.length()) {
                            val item = dtoList.optJSONObject(k) ?: continue
                            val name = item.optString("name", item.optString("title", "Справка")).takeIf { it != "null" && it.isNotBlank() } ?: "Справка"
                            val note = item.optString("note", item.optString("reason", "")).takeIf { it != "null" } ?: ""
                            val dFrom = (item.optString("dateFrom", item.optString("dateStart", "")).takeIf { it != "null" } ?: "").take(10)
                            val dTo = (item.optString("dateTo", item.optString("dateEnd", "")).takeIf { it != "null" } ?: "").take(10)
                            val term = item.optString("term", item.optString("semester", "")).takeIf { it != "null" } ?: ""
                            val hrs = item.optInt("omissionCount", item.optInt("hours", item.optInt("hoursClosed", 0)))
                            val rangeStr = if (dFrom.isNotBlank() && dTo.isNotBlank()) "С $dFrom по $dTo" else dFrom
                            extraDocs.add(
                                RealExcuseDocument(
                                    title = name,
                                    note = listOf(rangeStr, note, if (term.isNotBlank()) "$term семестр" else "").filter { it.isNotBlank() }.joinToString(" • "),
                                    hoursClosed = hrs,
                                    dates = listOfNotNull(dFrom.takeIf { it.isNotBlank() }, dTo.takeIf { it.isNotBlank() }),
                                    subjects = emptyList()
                                )
                            )
                        }
                    }
                    if (extraDocs.isNotEmpty()) {
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            excuseDocuments = (extraDocs + excuseDocuments).distinctBy { it.title + it.note }
                            isLoading = false
                        }
                    }
                } catch (_: Exception) {}
            }

            try {
                if (token.isBlank()) {
                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                        if (allLessons.isEmpty()) {
                            isNotAuthorized = true
                            statusText = "Войдите в аккаунт ИИС БГУИР в профиле, чтобы загрузить ваши реальные пропуски и справки."
                        }
                        isLoading = false
                    }
                    return@withContext
                }

                val request = com.example.schedule.NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/omissions", token)
                var omissionsLoaded = false
                try {
                    com.example.schedule.NetworkClient.executeWithAuth(request, context).use { response ->
                        val body = response.body?.string()

                        if (response.isSuccessful && !body.isNullOrBlank()) {
                            try {
                                prefs.edit().putString("cached_omissions", body).apply()
                                val (tHours, parsedLessons) = parseOmissionsJson(body)
                                val curMonthNum = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1
                                val uHoursCurrentMonth = parsedLessons.filter { !it.isRespectful && (it.dateString.isBlank() || it.monthName == arrayOf("Янв", "Фев", "Мар", "Апр", "Май", "Июн", "Июл", "Авг", "Сен", "Окт", "Ноя", "Дек")[curMonthNum - 1]) }.sumOf { it.hours }

                                // Extract excuse documents from respectful omissions
                                val respectfulList = parsedLessons.filter { it.isRespectful }
                                val docsMap = mutableMapOf<String, MutableList<RealOmissionLesson>>()
                                for (rl in respectfulList) {
                                    val key = if (rl.note.isNotBlank()) rl.note else "Справка / Заявление в деканат"
                                    docsMap.getOrPut(key) { mutableListOf() }.add(rl)
                                }

                                val parsedDocs = docsMap.map { (key, list) ->
                                    val docHours = list.sumOf { it.hours }
                                    val docDates = list.map { it.dateString }.filter { it.isNotBlank() }.distinct().take(4)
                                    val docSubjects = list.map { it.subject }.filter { it.isNotBlank() }.distinct().take(3)
                                    RealExcuseDocument(
                                        title = if (key.contains("справ", ignoreCase = true) || key.contains("095", ignoreCase = true)) "Медицинская справка" else if (key.contains("заявл", ignoreCase = true)) "Заявление деканата" else "Оправдательный документ",
                                        note = key,
                                        hoursClosed = docHours,
                                        dates = docDates,
                                        subjects = docSubjects
                                    )
                                }.toMutableList()

                                withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    prefs.edit().putInt("cached_unexcused_hours", uHoursCurrentMonth).apply()
                                    totalHours = tHours
                                    unexcusedHours = uHoursCurrentMonth
                                    allLessons = parsedLessons
                                    excuseDocuments = parsedDocs.distinctBy { it.title + it.note }
                                    statusText = ""
                                    isLoading = false
                                    isNotAuthorized = false
                                }
                                omissionsLoaded = true
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        } else if (response.code in listOf(401, 403)) {
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                if (allLessons.isEmpty()) {
                                    isNotAuthorized = true
                                    statusText = "Сессия ИИС БГУИР устарела. Пожалуйста, перезайдите в профиле."
                                }
                                isLoading = false
                            }
                            return@withContext
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                // Additionally fetch /api/v1/omissions-by-student (real medical certificates & excuse records)
                try {
                    val certReq = com.example.schedule.NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/omissions-by-student", token)
                    com.example.schedule.NetworkClient.executeWithAuth(certReq, context).use { certResp ->
                        val certBody = certResp.body?.string()
                        if (certResp.isSuccessful && !certBody.isNullOrBlank()) {
                            prefs.edit().putString("cached_omissions_by_student", certBody).apply()
                            val extraDocs = mutableListOf<RealExcuseDocument>()
                            val certJson = if (certBody.trim().startsWith("{")) org.json.JSONObject(certBody) else org.json.JSONObject()
                            val dtoList = certJson.optJSONArray("omissionDtoList") 
                                ?: certJson.optJSONArray("omissions")
                                ?: if (certBody.trim().startsWith("[")) org.json.JSONArray(certBody) else null

                            if (dtoList != null && dtoList.length() > 0) {
                                for (k in 0 until dtoList.length()) {
                                    val item = dtoList.optJSONObject(k) ?: continue
                                    val name = item.optString("name", item.optString("title", "Справка")).takeIf { it != "null" && it.isNotBlank() } ?: "Справка"
                                    val note = item.optString("note", item.optString("reason", "")).takeIf { it != "null" } ?: ""
                                    val dFrom = (item.optString("dateFrom", item.optString("dateStart", "")).takeIf { it != "null" } ?: "").take(10)
                                    val dTo = (item.optString("dateTo", item.optString("dateEnd", "")).takeIf { it != "null" } ?: "").take(10)
                                    val term = item.optString("term", item.optString("semester", "")).takeIf { it != "null" } ?: ""
                                    val hrs = item.optInt("omissionCount", item.optInt("hours", item.optInt("hoursClosed", 0)))
                                    val rangeStr = if (dFrom.isNotBlank() && dTo.isNotBlank()) "С $dFrom по $dTo" else dFrom
                                    extraDocs.add(
                                        RealExcuseDocument(
                                            title = name,
                                            note = listOf(rangeStr, note, if (term.isNotBlank()) "$term семестр" else "").filter { it.isNotBlank() }.joinToString(" • "),
                                            hoursClosed = hrs,
                                            dates = listOfNotNull(dFrom.takeIf { it.isNotBlank() }, dTo.takeIf { it.isNotBlank() }),
                                            subjects = emptyList()
                                        )
                                    )
                                }
                            }
                            if (extraDocs.isNotEmpty()) {
                                withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    excuseDocuments = (extraDocs + excuseDocuments).distinctBy { it.title + it.note }
                                    isNotAuthorized = false
                                    isLoading = false
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}

                // Additionally fetch /api/v1/disrespectful-omissions-by-student to ensure exact disrespectful hours
                try {
                    val nowCal = java.util.Calendar.getInstance()
                    val curMonthNum = nowCal.get(java.util.Calendar.MONTH) + 1
                    val curYearNum = nowCal.get(java.util.Calendar.YEAR)
                    val monthPrefixesRu = arrayOf("янв", "фев", "мар", "апр", "май", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
                    val curMonthRuPrefix = when (curMonthNum) {
                        1 -> "янв"; 2 -> "фев"; 3 -> "мар"; 4 -> "апр"; 5 -> "ма"; 6 -> "июн"
                        7 -> "июл"; 8 -> "авг"; 9 -> "сен"; 10 -> "окт"; 11 -> "ноя"; 12 -> "дек"; else -> ""
                    }
                    val disReq = com.example.schedule.NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/disrespectful-omissions-by-student", token)
                    com.example.schedule.NetworkClient.executeWithAuth(disReq, context).use { disResp ->
                        val disBody = disResp.body?.string()?.trim()
                        if (disResp.isSuccessful && !disBody.isNullOrBlank()) {
                            val arr = when {
                                disBody.startsWith("[") -> org.json.JSONArray(disBody)
                                disBody.startsWith("{") -> {
                                    val rootObj = org.json.JSONObject(disBody)
                                    rootObj.optJSONArray("omissions")
                                        ?: rootObj.optJSONArray("omissionDtoList")
                                        ?: rootObj.optJSONArray("items")
                                        ?: org.json.JSONArray()
                                }
                                else -> org.json.JSONArray()
                            }
                            var curMonthDisSum = 0
                            var allDisSum = 0
                            for (k in 0 until arr.length()) {
                                val obj = arr.optJSONObject(k) ?: continue
                                val hrs = obj.optInt("omissionCount", obj.optInt("hours", obj.optInt("count", 0)))
                                val mNum = obj.optInt("month", -1)
                                val mNameRaw = obj.optString("monthName", obj.optString("month", "")).lowercase().trim()
                                val dt = obj.optString("date", obj.optString("dateString", "")).takeIf { it != "null" } ?: ""

                                if (hrs > 0) {
                                    allDisSum += hrs
                                }

                                val isThisMonth = when {
                                    mNum in 1..12 -> mNum == curMonthNum
                                    curMonthRuPrefix.isNotEmpty() && mNameRaw.startsWith(curMonthRuPrefix) -> true
                                    dt.length >= 7 -> {
                                        val parts = dt.split(".", "-")
                                        val parsedM = if (parts.size >= 2) parts[1].toIntOrNull() else null
                                        val parsedY = if (parts.size >= 3) (if (parts[0].length == 4) parts[0].toIntOrNull() else parts[2].take(4).toIntOrNull()) else curYearNum
                                        parsedM == curMonthNum && parsedY == curYearNum
                                    }
                                    else -> false
                                }
                                if (isThisMonth && hrs > 0) {
                                    curMonthDisSum += hrs
                                }
                            }

                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                if (arr.length() > 0) {
                                    unexcusedHours = curMonthDisSum
                                    prefs.edit().putInt("cached_unexcused_hours", curMonthDisSum).apply()
                                }
                                if (totalHours == 0 && allDisSum > 0) {
                                    totalHours = allDisSum
                                } else if (totalHours < unexcusedHours) {
                                    totalHours = unexcusedHours
                                }
                                isNotAuthorized = false
                                isLoading = false
                            }
                        }
                    }
                } catch (_: Exception) {}

                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isLoading = false
                }
            } catch (e: Exception) {
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    if (allLessons.isEmpty()) {
                        statusText = "Ошибка сети: ${e.message}"
                    }
                    isLoading = false
                }
            }
        }
    }

    val excusedHours = (totalHours - unexcusedHours).coerceAtLeast(0)
    val filteredByMonthLessons = remember(allLessons, selectedMonth) {
        if (selectedMonth == null) allLessons else allLessons.filter { it.monthName == selectedMonth }
    }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .background(MinBg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 32.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(20.dp)
    ) {
        // Header
        item {
            androidx.compose.foundation.layout.Row(
                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.Icon(
                    Icons.Outlined.KeyboardArrowLeft,
                    contentDescription = "Назад",
                    tint = MinTextPrimary,
                    modifier = androidx.compose.ui.Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onBack() }
                )
                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(12.dp))
                androidx.compose.material3.Text(
                    "Пропуски и справки",
                    fontSize = 26.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = MinTextPrimary
                )
            }
        }

        if (isLoading) {
            item {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(250.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = currentAccent)
                }
            }
        } else if (isNotAuthorized) {
            item {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MinCardBg)
                        .border(1.dp, MinBorder, RoundedCornerShape(18.dp))
                        .padding(24.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                ) {
                    androidx.compose.material3.Icon(
                        Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = currentAccent,
                        modifier = androidx.compose.ui.Modifier.size(42.dp)
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(14.dp))
                    androidx.compose.material3.Text(
                        "Авторизация в ИИС БГУИР",
                        fontSize = 18.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = MinTextPrimary
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                    androidx.compose.material3.Text(
                        statusText,
                        fontSize = 13.sp,
                        color = MinTextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            // Stats Overview Cards (without background or border)
            item {
                androidx.compose.foundation.layout.Row(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
                ) {
                    // Unexcused Card (Current month only)
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        AutoResizedText(
                            "$unexcusedHours ч",
                            fontSize = 24.sp,
                            minFontSize = 14.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = currentAccent,
                            maxLines = 1
                        )
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(4.dp))
                        AutoResizedText(
                            "За этот месяц",
                            fontSize = 11.sp,
                            minFontSize = 8.5.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            color = MinTextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2
                        )
                    }

                    // Excused (Closed by docs) Card
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        AutoResizedText(
                            "$excusedHours ч",
                            fontSize = 24.sp,
                            minFontSize = 14.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = currentAccent,
                            maxLines = 1
                        )
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(4.dp))
                        AutoResizedText(
                            "По справкам",
                            fontSize = 11.sp,
                            minFontSize = 8.5.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            color = MinTextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2
                        )
                    }

                    // Total Card
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        AutoResizedText(
                            "$totalHours ч",
                            fontSize = 24.sp,
                            minFontSize = 14.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = currentAccent,
                            maxLines = 1
                        )
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(4.dp))
                        AutoResizedText(
                            "Всего за семестр",
                            fontSize = 11.sp,
                            minFontSize = 8.5.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            color = MinTextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }

            // Real Excusing Documents Section ("Оправдательные документы")
            item {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.material3.Text(
                        "Оправдательные документы",
                        fontSize = 19.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = MinTextPrimary
                    )

                    // Button: Заявка на ОРВИ / пропуск
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(currentAccent)
                            .clickable {
                                AppHapticManager.playClick()
                                showOrviDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        androidx.compose.foundation.layout.Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Outlined.Add,
                                contentDescription = null,
                                tint = MinCardBg,
                                modifier = androidx.compose.ui.Modifier.size(18.dp)
                            )
                            AutoResizedText(
                                "Подать заявку на ОРВИ",
                                fontSize = 14.sp,
                                minFontSize = 10.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = MinCardBg,
                                maxLines = 1
                            )
                        }
                    }

                    if (excuseDocuments.isEmpty() && totalHours > 0) {
                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = androidx.compose.ui.Alignment.CenterStart
                        ) {
                            androidx.compose.material3.Text(
                                "Все пропуски на текущий момент без уважительной причины. Сдайте справку в деканат для списания часов.",
                                fontSize = 13.sp,
                                color = MinTextSecondary
                            )
                        }
                    } else if (excuseDocuments.isEmpty() && totalHours == 0) {
                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = androidx.compose.ui.Alignment.CenterStart
                        ) {
                            androidx.compose.material3.Text(
                                "Отлично! У вас 0 пропусков за этот месяц.",
                                fontSize = 14.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                color = (if (isDarkTheme) androidx.compose.ui.graphics.Color(0xFF4CC38A) else androidx.compose.ui.graphics.Color(0xFF16A34A))
                            )
                        }
                    } else {
                        excuseDocuments.forEachIndexed { idx, doc ->
                            androidx.compose.foundation.layout.Column(
                                modifier = androidx.compose.ui.Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            ) {
                                androidx.compose.foundation.layout.Row(
                                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                ) {
                                    androidx.compose.material3.Icon(
                                        Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = (if (isDarkTheme) androidx.compose.ui.graphics.Color(0xFF4CC38A) else androidx.compose.ui.graphics.Color(0xFF16A34A)),
                                        modifier = androidx.compose.ui.Modifier.size(22.dp)
                                    )
                                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(12.dp))
                                    androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        androidx.compose.material3.Text(
                                            doc.title,
                                            fontSize = 15.sp,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                            color = MinTextPrimary
                                        )
                                        androidx.compose.material3.Text(
                                            doc.note,
                                            fontSize = 12.sp,
                                            color = MinTextSecondary
                                        )
                                    }
                                    if (doc.hoursClosed > 0) {
                                        androidx.compose.material3.Text(
                                            "${doc.hoursClosed} ч списано",
                                            fontSize = 12.sp,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                            color = (if (isDarkTheme) androidx.compose.ui.graphics.Color(0xFF4CC38A) else androidx.compose.ui.graphics.Color(0xFF16A34A))
                                        )
                                    }
                                }

                                if (doc.subjects.isNotEmpty()) {
                                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(6.dp))
                                    androidx.compose.material3.Text(
                                        "Предметы: " + doc.subjects.joinToString(", "),
                                        fontSize = 11.sp,
                                        color = MinTextSecondary.copy(alpha = 0.8f)
                                    )
                                }
                                if (idx < excuseDocuments.size - 1) {
                                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(10.dp))
                                    androidx.compose.material3.HorizontalDivider(color = MinBorder.copy(alpha = 0.3f), thickness = 0.5.dp)
                                }
                            }
                        }
                    }


                }
            }

            // Real Detailed Missed Lessons List
            if (filteredByMonthLessons.isNotEmpty()) {
                item {
                    androidx.compose.material3.Text(
                        if (selectedMonth != null) "Пропуски за $selectedMonth" else "Детализация пропущенных занятий",
                        fontSize = 19.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = MinTextPrimary
                    )
                }

                items(filteredByMonthLessons.size) { index ->
                    val lesson = filteredByMonthLessons[index]
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            androidx.compose.foundation.layout.Row(
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                modifier = androidx.compose.ui.Modifier.weight(1f)
                            ) {
                                androidx.compose.material3.Text(
                                    lesson.lessonType,
                                    fontSize = 12.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    color = MinTextSecondary
                                )
                                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(8.dp))
                                androidx.compose.material3.Text(
                                    lesson.subject,
                                    fontSize = 14.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    color = MinTextPrimary,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                            
                            androidx.compose.material3.Text(
                                "${lesson.hours} ч",
                                fontSize = 14.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = if (lesson.isRespectful) (if (isDarkTheme) androidx.compose.ui.graphics.Color(0xFF4CC38A) else androidx.compose.ui.graphics.Color(0xFF16A34A)) else currentAccent
                            )
                        }

                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(4.dp))
                        androidx.compose.foundation.layout.FlowRow(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                        ) {
                            androidx.compose.material3.Text(
                                lesson.dateString + if (lesson.teacher.isNotBlank()) " • ${lesson.teacher}" else "",
                                fontSize = 12.sp,
                                color = MinTextSecondary,
                                modifier = androidx.compose.ui.Modifier.padding(end = 8.dp)
                            )
                            androidx.compose.material3.Text(
                                if (lesson.isRespectful) "Уважительная" else "Без уважительной",
                                fontSize = 11.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                color = if (lesson.isRespectful) (if (isDarkTheme) androidx.compose.ui.graphics.Color(0xFF4CC38A) else androidx.compose.ui.graphics.Color(0xFF16A34A)) else currentAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        if (lesson.note.isNotBlank()) {
                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(4.dp))
                            androidx.compose.material3.Text(
                                "Основание: ${lesson.note}",
                                fontSize = 11.sp,
                                color = MinTextSecondary.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOrviDialog) {
        val nowCal = java.util.Calendar.getInstance()
        val defaultStart = "%02d.%02d.%04d".format(nowCal.get(java.util.Calendar.DAY_OF_MONTH), nowCal.get(java.util.Calendar.MONTH) + 1, nowCal.get(java.util.Calendar.YEAR))
        val endCal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_MONTH, 4) }
        val defaultEnd = "%02d.%02d.%04d".format(endCal.get(java.util.Calendar.DAY_OF_MONTH), endCal.get(java.util.Calendar.MONTH) + 1, endCal.get(java.util.Calendar.YEAR))

        var startDateStr by remember { mutableStateOf(defaultStart) }
        var endDateStr by remember { mutableStateOf(defaultEnd) }
        var placeOfStay by remember { mutableStateOf("") }
        var isSigned by remember { mutableStateOf(false) }
        var signaturePoints by remember { mutableStateOf<List<List<androidx.compose.ui.geometry.Offset>>>(emptyList()) }
        var currentStroke by remember { mutableStateOf<List<androidx.compose.ui.geometry.Offset>>(emptyList()) }
        var isPosting by remember { mutableStateOf(false) }
        var isSignatureFullscreen by remember { mutableStateOf(false) }
        var showStartDatePicker by remember { mutableStateOf(false) }
        var showEndDatePicker by remember { mutableStateOf(false) }

        // Fetch permanent address default if available
        LaunchedEffect(Unit) {
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                val prefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
                val token = SecureAuthStorage.getAuthToken(context)
                try {
                    val req = NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/student-details/permanent-address", token)
                    NetworkClient.executeWithAuth(req, context).use { resp ->
                        val body = resp.body?.string()?.trim()
                        if (resp.isSuccessful && !body.isNullOrBlank()) {
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                if (placeOfStay.isBlank()) placeOfStay = body.removeSurrounding("\"")
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        if (isSignatureFullscreen) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { isSignatureFullscreen = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
            ) {
                val dialogWindowProvider = androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider
                LaunchedEffect(dialogWindowProvider) {
                    dialogWindowProvider?.window?.let { window ->
                        applyEdgeToEdgeWindow(window)
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                            window.attributes = window.attributes.apply {
                                blurBehindRadius = 64
                            }
                        }
                    }
                }
                val sigBg = if (MinBg == Color.Transparent) (if (isDarkTheme) Color(0xFF0E0F14) else Color(0xFFF6F6F9)) else MinBg
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .background(sigBg)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        // Top Header Row
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            androidx.compose.foundation.layout.Column(
                                modifier = androidx.compose.ui.Modifier.weight(1f).padding(end = 12.dp)
                            ) {
                                androidx.compose.material3.Text(
                                    "Ваша подпись",
                                    fontSize = 22.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    color = MinTextPrimary
                                )
                                androidx.compose.material3.Text(
                                    "Распишитесь пальцем на экране ниже",
                                    fontSize = 13.sp,
                                    color = MinTextSecondary
                                )
                            }
                            androidx.compose.material3.Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Закрыть",
                                tint = MinTextSecondary,
                                modifier = androidx.compose.ui.Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { isSignatureFullscreen = false }
                            )
                        }

                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))

                        // Fullscreen Drawing Canvas Box
                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MinCardBg)
                                .border(1.5.dp, if (signaturePoints.isNotEmpty() || currentStroke.isNotEmpty()) currentAccent else MinBorder, RoundedCornerShape(20.dp))
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            isSigned = false
                                            currentStroke = listOf(offset)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            currentStroke = currentStroke + change.position
                                        },
                                        onDragEnd = {
                                            if (currentStroke.isNotEmpty()) {
                                                signaturePoints = signaturePoints + listOf(currentStroke)
                                                currentStroke = emptyList()
                                            }
                                        }
                                    )
                                }
                        ) {
                            androidx.compose.foundation.Canvas(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
                                val strokeColor = if (isDarkTheme) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Black
                                for (stroke in signaturePoints) {
                                    for (i in 0 until stroke.size - 1) {
                                        drawLine(
                                            color = strokeColor,
                                            start = stroke[i],
                                            end = stroke[i + 1],
                                            strokeWidth = 5f,
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                                        )
                                    }
                                }
                                for (i in 0 until currentStroke.size - 1) {
                                    drawLine(
                                        color = strokeColor,
                                        start = currentStroke[i],
                                        end = currentStroke[i + 1],
                                        strokeWidth = 5f,
                                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                                    )
                                }
                            }

                            if (signaturePoints.isEmpty() && currentStroke.isEmpty()) {
                                androidx.compose.material3.Text(
                                    "Поле для подписи (проведите пальцем)",
                                    color = MinTextSecondary.copy(alpha = 0.4f),
                                    fontSize = 15.sp,
                                    modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.Center)
                                )
                            }
                        }

                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))

                        // Action Buttons Bar
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            androidx.compose.foundation.layout.Box(
                                modifier = androidx.compose.ui.Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MinCardBg)
                                    .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        signaturePoints = emptyList()
                                        currentStroke = emptyList()
                                        isSigned = false
                                    },
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                androidx.compose.material3.Text(
                                    "Очистить",
                                    fontSize = 15.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                    color = MinTextPrimary
                                )
                            }

                            val hasSignature = signaturePoints.isNotEmpty() || currentStroke.isNotEmpty()
                            androidx.compose.foundation.layout.Box(
                                modifier = androidx.compose.ui.Modifier
                                    .weight(1.5f)
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (hasSignature) currentAccent else MinBorder.copy(alpha = 0.4f))
                                    .clickable(enabled = hasSignature) {
                                        AppHapticManager.playClick()
                                        isSigned = true
                                        isSignatureFullscreen = false
                                    },
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                androidx.compose.material3.Text(
                                    "Сохранить подпись",
                                    fontSize = 15.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    color = if (hasSignature) MinCardBg else MinTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        androidx.compose.ui.window.Dialog(onDismissRequest = { showOrviDialog = false }) {
            androidx.compose.foundation.layout.Column(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MinCardBg)
                    .border(1.dp, MinBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Text(
                        "Оформление заявления по ОРВИ",
                        fontSize = 17.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = MinTextPrimary
                    )
                    androidx.compose.material3.Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Закрыть",
                        tint = MinTextSecondary,
                        modifier = androidx.compose.ui.Modifier.size(20.dp).clickable { showOrviDialog = false }
                    )
                }

                // Дата начала
                androidx.compose.material3.Text("Дата начала", fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = MinTextSecondary)
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MinBg)
                        .border(1.dp, MinBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = startDateStr,
                            onValueChange = { startDateStr = it },
                            textStyle = androidx.compose.ui.text.TextStyle(color = MinTextPrimary, fontSize = 14.sp),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(currentAccent),
                            modifier = androidx.compose.ui.Modifier.weight(1f)
                        )
                        androidx.compose.material3.Icon(
                            Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = currentAccent,
                            modifier = androidx.compose.ui.Modifier
                                .size(20.dp)
                                .clickable {
                                    AppHapticManager.playClick()
                                    showStartDatePicker = true
                                }
                        )
                    }
                }

                // Дата окончания
                androidx.compose.material3.Text("Дата окончания", fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = MinTextSecondary)
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MinBg)
                        .border(1.dp, MinBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = endDateStr,
                            onValueChange = { endDateStr = it },
                            textStyle = androidx.compose.ui.text.TextStyle(color = MinTextPrimary, fontSize = 14.sp),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(currentAccent),
                            modifier = androidx.compose.ui.Modifier.weight(1f)
                        )
                        androidx.compose.material3.Icon(
                            Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = currentAccent,
                            modifier = androidx.compose.ui.Modifier
                                .size(20.dp)
                                .clickable {
                                    AppHapticManager.playClick()
                                    showEndDatePicker = true
                                }
                        )
                    }
                }

                // Место пребывания
                androidx.compose.material3.Text("Место пребывания", fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = MinTextSecondary)
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MinBg)
                        .border(1.dp, MinBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = placeOfStay,
                        onValueChange = { placeOfStay = it },
                        textStyle = androidx.compose.ui.text.TextStyle(color = MinTextPrimary, fontSize = 14.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(currentAccent),
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (placeOfStay.isEmpty()) {
                                androidx.compose.material3.Text(
                                    "Республика Беларусь, г. Минск...",
                                    color = MinTextSecondary.copy(alpha = 0.5f),
                                    fontSize = 14.sp
                                )
                            }
                            inner()
                        }
                    )
                }

                // Инструкция и статус подписи
                androidx.compose.material3.Text(
                    "Подпись заявления:",
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    color = MinTextSecondary
                )

                // Карточка открытия полноэкранного холста подписи
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MinBg)
                        .border(1.dp, if (isSigned) currentAccent else MinBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            AppHapticManager.playClick()
                            isSignatureFullscreen = true
                        }
                ) {
                    if (signaturePoints.isNotEmpty() || currentStroke.isNotEmpty()) {
                        androidx.compose.foundation.Canvas(modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(12.dp)) {
                            val strokeColor = if (isDarkTheme) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Black
                            for (stroke in signaturePoints) {
                                for (i in 0 until stroke.size - 1) {
                                    drawLine(
                                        color = strokeColor,
                                        start = stroke[i],
                                        end = stroke[i + 1],
                                        strokeWidth = 3f,
                                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                                    )
                                }
                            }
                        }
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier
                                .align(androidx.compose.ui.Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(currentAccent.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = currentAccent,
                                modifier = androidx.compose.ui.Modifier.size(14.dp)
                            )
                            androidx.compose.material3.Text(
                                "Нажмите для изменения",
                                fontSize = 11.sp,
                                color = currentAccent,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                            )
                        }
                    } else {
                        androidx.compose.foundation.layout.Column(
                            modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.Center),
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Outlined.Draw,
                                contentDescription = null,
                                tint = currentAccent,
                                modifier = androidx.compose.ui.Modifier.size(28.dp)
                            )
                            androidx.compose.material3.Text(
                                "Нажмите, чтобы расписаться на весь экран",
                                fontSize = 13.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                color = MinTextPrimary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = androidx.compose.ui.Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }

                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(4.dp))

                // Кнопка Отправить заявку
                val canSubmit = placeOfStay.isNotBlank() && isSigned && !isPosting
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (canSubmit) currentAccent else MinBorder.copy(alpha = 0.5f))
                        .clickable(enabled = canSubmit) {
                            AppHapticManager.playClick()
                            isPosting = true
                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                val prefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
                                val token = SecureAuthStorage.getAuthToken(context)
                                var ok = false
                                var errorMsg = ""
                                try {
                                    // Generate base64 PNG signature
                                    val bmp = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
                                    val canvas = android.graphics.Canvas(bmp)
                                    val paint = android.graphics.Paint().apply {
                                        color = android.graphics.Color.BLACK
                                        strokeWidth = 5f
                                        style = android.graphics.Paint.Style.STROKE
                                        strokeCap = android.graphics.Paint.Cap.ROUND
                                    }
                                    for (stroke in signaturePoints) {
                                        for (i in 0 until stroke.size - 1) {
                                            canvas.drawLine(stroke[i].x, stroke[i].y, stroke[i + 1].x, stroke[i + 1].y, paint)
                                        }
                                    }
                                    val baos = java.io.ByteArrayOutputStream()
                                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, baos)
                                    val sigBase64 = "data:image/png;base64," + android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)

                                    // ISO formatted dates YYYY-MM-DD
                                    fun toIso(d: String): String {
                                        val parts = d.split(".", "-")
                                        return if (parts.size == 3 && parts[0].length <= 2) {
                                            "%04d-%02d-%02d".format(parts[2].toInt(), parts[1].toInt(), parts[0].toInt())
                                        } else d
                                    }

                                    val payload = org.json.JSONObject().apply {
                                        put("file", org.json.JSONObject.NULL)
                                        put("startDate", toIso(startDateStr))
                                        put("endDate", toIso(endDateStr))
                                        put("placeOfStay", placeOfStay.trim())
                                        put("signature", sigBase64)
                                    }
                                    val reqBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
                                    val reqBuilder = Request.Builder()
                                        .url("https://iis.bsuir.by/api/v1/omissions/create")
                                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36")
                                        .addHeader("Accept", "application/json, text/plain, */*")
                                        .addHeader("Origin", "https://iis.bsuir.by")
                                        .addHeader("Referer", "https://iis.bsuir.by/")
                                        .post(reqBody)
                                    if (token.isNotBlank()) reqBuilder.addHeader("Cookie", token)
                                    NetworkClient.executeWithAuth(reqBuilder.build(), context).use { resp ->
                                        ok = resp.isSuccessful
                                        if (!ok) {
                                            val errBody = try { resp.body?.string()?.trim() ?: "" } catch (_: Exception) { "" }
                                            val serverMsg = try {
                                                if (errBody.startsWith("{")) {
                                                    val obj = org.json.JSONObject(errBody)
                                                    obj.optString("message", obj.optString("error", "")).takeIf { it.isNotBlank() && it != "null" }
                                                } else errBody.takeIf { it.isNotBlank() && it.length < 180 }
                                            } catch (_: Exception) { null }
                                            errorMsg = when {
                                                resp.code == 409 -> "Вы превысили лимит дней на заявление студента в текущем месяце"
                                                resp.code in listOf(401, 403) -> "Сессия ИИС устарела. Перезайдите в профиле."
                                                !serverMsg.isNullOrBlank() -> serverMsg
                                                else -> "Ошибка отправки (код ${resp.code})"
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    errorMsg = "Ошибка сети: ${e.localizedMessage ?: "проверьте подключение"}"
                                }

                                withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    isPosting = false
                                    if (ok) {
                                        showOrviDialog = false
                                        android.widget.Toast.makeText(context, "Заявка успешно отправлена", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        val msg = if (errorMsg.isNotBlank()) errorMsg else "Не удалось отправить заявку"
                                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    androidx.compose.material3.Text(
                        if (isPosting) "Отправка..." else "Отправить заявку",
                        fontSize = 15.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = if (canSubmit) MinCardBg else MinTextSecondary
                    )
                }
            }
        }

        if (showStartDatePicker) {
            val parts = startDateStr.split(".", "-")
            val pDay = parts.getOrNull(0)?.toIntOrNull() ?: nowCal.get(java.util.Calendar.DAY_OF_MONTH)
            val pMonth = parts.getOrNull(1)?.toIntOrNull() ?: (nowCal.get(java.util.Calendar.MONTH) + 1)
            val pYear = parts.getOrNull(2)?.toIntOrNull() ?: nowCal.get(java.util.Calendar.YEAR)
            IosDatePickerDialog(
                initialDay = pDay,
                initialMonth = pMonth,
                initialYear = pYear,
                onDismiss = { showStartDatePicker = false },
                onDateSelected = { d, m, y ->
                    startDateStr = "%02d.%02d.%04d".format(d, m, y)
                    showStartDatePicker = false
                },
                MinTextPrimary = MinTextPrimary,
                MinTextSecondary = MinTextSecondary,
                MinCardBg = MinCardBg,
                MinAccent = currentAccent,
                MinBg = MinBg
            )
        }

        if (showEndDatePicker) {
            val parts = endDateStr.split(".", "-")
            val pDay = parts.getOrNull(0)?.toIntOrNull() ?: endCal.get(java.util.Calendar.DAY_OF_MONTH)
            val pMonth = parts.getOrNull(1)?.toIntOrNull() ?: (endCal.get(java.util.Calendar.MONTH) + 1)
            val pYear = parts.getOrNull(2)?.toIntOrNull() ?: endCal.get(java.util.Calendar.YEAR)
            IosDatePickerDialog(
                initialDay = pDay,
                initialMonth = pMonth,
                initialYear = pYear,
                onDismiss = { showEndDatePicker = false },
                onDateSelected = { d, m, y ->
                    endDateStr = "%02d.%02d.%04d".format(d, m, y)
                    showEndDatePicker = false
                },
                MinTextPrimary = MinTextPrimary,
                MinTextSecondary = MinTextSecondary,
                MinCardBg = MinCardBg,
                MinAccent = currentAccent,
                MinBg = MinBg
            )
        }
    }
}

data class GroupCuratorInfo(
    val fio: String,
    val position: String = "Куратор",
    val phone: String = "",
    val email: String = "",
    val urlId: String = ""
)

data class GroupStudentInfo(
    val fio: String,
    val position: Int,
    val role: String? = null,
    val averageMark: Double? = null,
    val rating: Double? = null,
    val isCurrentUser: Boolean = false
)

@Composable
fun MinGroupScreen(
    MinBg: androidx.compose.ui.graphics.Color,
    MinCardBg: androidx.compose.ui.graphics.Color,
    MinBorder: androidx.compose.ui.graphics.Color,
    MinTextPrimary: androidx.compose.ui.graphics.Color,
    MinTextSecondary: androidx.compose.ui.graphics.Color,
    currentAccent: androidx.compose.ui.graphics.Color = MinTextPrimary,
    isDarkTheme: Boolean = true,
    onBack: () -> Unit
) {
    var students by remember { mutableStateOf<List<GroupStudentInfo>>(emptyList()) }
    var curator by remember { mutableStateOf<GroupCuratorInfo?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val styleType = LocalStyleType.current
    val isTechno = styleType == StyleType.Techno
    val prefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    val userGroup = remember { prefs.getString("login_group", "")?.ifBlank { prefs.getString("selectedGroup", "") ?: "" } ?: "" }

    fun parseUserGroupInfo(jsonStr: String, currentUserFio: String): Pair<GroupCuratorInfo?, List<GroupStudentInfo>> {
        try {
            val root = org.json.JSONObject(jsonStr.trim())
            var cur: GroupCuratorInfo? = null
            val curObj = root.optJSONObject("studentGroupCuratorDto")
            if (curObj != null) {
                val cFio = curObj.optString("fio", "").trim()
                if (cFio.isNotBlank()) {
                    cur = GroupCuratorInfo(
                        fio = cFio,
                        position = curObj.optString("position", "Куратор").ifBlank { "Куратор" },
                        phone = curObj.optString("phone", "").trim(),
                        email = curObj.optString("email", "").trim(),
                        urlId = curObj.optString("urlId", "").trim()
                    )
                }
            }
            val studentsList = mutableListOf<GroupStudentInfo>()
            val arr = root.optJSONArray("groupInfoStudentDto")
            if (arr != null && arr.length() > 0) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val fio = item.optString("fio", "").trim()
                    if (fio.isBlank()) continue
                    val role = item.optString("position", "").trim()
                    val isCur = currentUserFio.isNotBlank() && (
                        fio.equals(currentUserFio, ignoreCase = true) ||
                        fio.contains(currentUserFio, ignoreCase = true) ||
                        currentUserFio.contains(fio, ignoreCase = true)
                    )
                    studentsList.add(
                        GroupStudentInfo(
                            fio = fio,
                            position = i + 1,
                            role = role.takeIf { it.isNotBlank() },
                            isCurrentUser = isCur
                        )
                    )
                }
            }
            return Pair(cur, studentsList)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return Pair(null, emptyList())
    }

    fun extractStudentsFromAnySource(jsonStr: String, currentUserFio: String): List<GroupStudentInfo> {
        val list = mutableListOf<GroupStudentInfo>()
        val setOfFios = mutableSetOf<String>()
        val studentRatings = mutableMapOf<String, Pair<Double?, Double?>>()
        try {
            val trimmed = jsonStr.trim()
            val arraysToProcess = mutableListOf<org.json.JSONArray>()

            if (trimmed.startsWith("[")) {
                try { arraysToProcess.add(org.json.JSONArray(trimmed)) } catch (e: Exception) {}
            } else if (trimmed.startsWith("{")) {
                try {
                    val root = org.json.JSONObject(trimmed)
                    val keys = listOf("students", "rating", "items", "groupStudents", "grades", "list", "omissions", "studentGroups", "markPages")
                    for (k in keys) {
                        val arr = root.optJSONArray(k)
                        if (arr != null) arraysToProcess.add(arr)
                    }
                    val it = root.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        val arr = root.optJSONArray(k)
                        if (arr != null && !arraysToProcess.contains(arr)) {
                            arraysToProcess.add(arr)
                        }
                    }
                } catch (e: Exception) {}
            }

            for (arr in arraysToProcess) {
                for (i in 0 until arr.length()) {
                    val item = arr.opt(i)
                    if (item is String && item.isNotBlank() && !item.all { it.isDigit() }) {
                        setOfFios.add(item.trim())
                    } else if (item is org.json.JSONObject) {
                        val st = item.optJSONObject("student")
                        var fio = item.optString("fio", "").ifBlank {
                            item.optString("fullName", "").ifBlank {
                                item.optString("studentFio", "").ifBlank {
                                    item.optString("name", "").ifBlank {
                                        st?.optString("fio", "") ?: st?.optString("fullName", "") ?: ""
                                    }
                                }
                            }
                        }
                        if (fio.isBlank()) {
                            val fn = st?.optString("firstName", "") ?: item.optString("firstName", "")
                            val ln = st?.optString("lastName", "") ?: item.optString("lastName", "")
                            val mn = st?.optString("middleName", "") ?: item.optString("middleName", "")
                            if (ln.isNotBlank()) fio = "$ln $fn $mn".trim()
                        }

                        if (fio.isNotBlank() && !fio.all { it.isDigit() }) {
                            setOfFios.add(fio.trim())
                            val avg = if (item.has("averageMark")) item.optDouble("averageMark") else if (st?.has("averageMark") == true) st.optDouble("averageMark") else null
                            val ratingVal = if (item.has("rating")) item.optDouble("rating") else if (st?.has("rating") == true) st.optDouble("rating") else null
                            if (avg != null || ratingVal != null) {
                                studentRatings[fio.trim()] = (avg to ratingVal)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        var pos = 1
        for (fio in setOfFios.sorted()) {
            val ratings = studentRatings[fio]
            val isCur = currentUserFio.isNotBlank() && (fio.contains(currentUserFio, ignoreCase = true) || currentUserFio.contains(fio, ignoreCase = true))
            list.add(
                GroupStudentInfo(
                    fio = fio,
                    position = pos++,
                    averageMark = ratings?.first?.takeIf { it > 0.0 },
                    rating = ratings?.second?.takeIf { it > 0.0 },
                    isCurrentUser = isCur
                )
            )
        }
        return list
    }

    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            kotlinx.coroutines.delay(2500L)
            isRefreshing = false
        }
    }

    suspend fun performFetch(forceReauth: Boolean = false) {
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            var token = SecureAuthStorage.getAuthToken(context)
            val currentFio = prefs.getString("login_fio", "")?.ifBlank { prefs.getString("user_fio", "") ?: "" } ?: ""
            val gradebookNum = prefs.getString("gradebook_number", "") ?: ""
            val savedPass = SecureAuthStorage.getSavedPassword(context)

            // 1. Immediately check local cached sources
            if (students.isEmpty()) {
                val cachedUserGroup = prefs.getString("cached_user_group_info", null)
                if (!cachedUserGroup.isNullOrBlank()) {
                    val (cachedCur, cachedSts) = parseUserGroupInfo(cachedUserGroup, currentFio)
                    if (cachedSts.isNotEmpty() || cachedCur != null) {
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            if (cachedCur != null) curator = cachedCur
                            if (cachedSts.isNotEmpty()) students = cachedSts
                            isLoading = false
                        }
                    }
                }
                if (students.isEmpty()) {
                    val cachedGroup = prefs.getString("cached_group_students", null)
                    val cachedMarks = prefs.getString("cached_marks", null)
                    val cachedProfile = prefs.getString("cached_profile", null)

                    for (cachedJson in listOfNotNull(cachedGroup, cachedMarks, cachedProfile)) {
                        val parsedCache = extractStudentsFromAnySource(cachedJson, currentFio)
                        if (parsedCache.isNotEmpty()) {
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                students = parsedCache
                                isLoading = false
                            }
                            break
                        }
                    }
                }
            }

            // Function to perform re-login if token expired or missing
            suspend fun doRelogin(): String? {
                if (gradebookNum.isBlank() || savedPass.isBlank()) return null
                try {
                    val loginJson = org.json.JSONObject().apply {
                        put("username", gradebookNum.trim())
                        put("password", savedPass)
                    }
                    val body = loginJson.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
                    val req = okhttp3.Request.Builder()
                        .url("https://iis.bsuir.by/api/v1/auth/login")
                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                        .addHeader("Accept", "application/json, text/plain, */*")
                        .post(body)
                        .build()
                    com.example.schedule.NetworkClient.client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            var newToken = ""
                            val cookies = resp.headers("Set-Cookie")
                            for (cookie in cookies) {
                                if (cookie.contains("SESSION") || cookie.contains("JSESSIONID") || cookie.contains("jwt") || cookie.contains("token")) {
                                    newToken = cookie.substringBefore(";")
                                    break
                                }
                            }
                            if (newToken.isEmpty()) newToken = resp.body?.string() ?: ""
                            if (newToken.isNotEmpty()) {
                                SecureAuthStorage.setAuthToken(context, newToken)
                                return newToken
                            }
                        }
                    }
                } catch (e: Exception) {}
                return null
            }

            if (forceReauth || token.isBlank()) {
                val fresh = doRelogin()
                if (fresh != null) token = fresh
            }

            var fetchedSuccessfully = false
            val urlsToTry = mutableListOf<String>()
            // Real official BSUIR endpoint returning curator + all 30 students:
            urlsToTry.add("https://iis.bsuir.by/api/v1/student-groups/user-group-info")
            if (userGroup.isNotBlank()) {
                urlsToTry.add("https://iis.bsuir.by/api/v1/student-groups/user-group-info?studentGroup=$userGroup")
            }
            urlsToTry.add("https://iis.bsuir.by/api/v1/grade-book/group-students")
            urlsToTry.add("https://iis.bsuir.by/api/v1/omissions")
            if (userGroup.isNotBlank()) {
                urlsToTry.add("https://iis.bsuir.by/api/v1/rating/group?studentGroup=$userGroup")
                urlsToTry.add("https://iis.bsuir.by/api/v1/rating/last?studentGroup=$userGroup")
            }

            for (attempt in 1..2) {
                for (url in urlsToTry) {
                    try {
                        val client = com.example.schedule.NetworkClient.client
                        val request = okhttp3.Request.Builder()
                            .url(url)
                            .addHeader("Cookie", token)
                            .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                            .addHeader("Accept", "application/json, text/plain, */*")
                            .build()

                        client.newCall(request).execute().use { response ->
                            val body = response.body?.string()
                            if (response.code in listOf(401, 403) && attempt == 1) {
                                val refreshedToken = doRelogin()
                                if (refreshedToken != null) {
                                    token = refreshedToken
                                }
                            } else if (response.isSuccessful && !body.isNullOrBlank()) {
                                if (body.contains("groupInfoStudentDto") || body.contains("studentGroupCuratorDto")) {
                                    val (newCur, newSts) = parseUserGroupInfo(body, currentFio)
                                    if (newSts.isNotEmpty() || newCur != null) {
                                        prefs.edit().putString("cached_user_group_info", body).apply()
                                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            if (newCur != null) curator = newCur
                                            if (newSts.isNotEmpty()) students = newSts
                                            errorMessage = null
                                            isLoading = false
                                            isRefreshing = false
                                        }
                                        fetchedSuccessfully = true
                                        return@use
                                    }
                                }
                                val parsed = extractStudentsFromAnySource(body, currentFio)
                                if (parsed.size >= 1) {
                                    prefs.edit().putString("cached_group_students", body).apply()
                                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        students = parsed
                                        errorMessage = null
                                        isLoading = false
                                        isRefreshing = false
                                    }
                                    fetchedSuccessfully = true
                                    return@use
                                }
                            }
                        }
                    } catch (e: Exception) {}
                    if (fetchedSuccessfully) break
                }
                if (fetchedSuccessfully) break
            }

            withContext(kotlinx.coroutines.Dispatchers.Main) {
                isLoading = false
                isRefreshing = false
                if (!fetchedSuccessfully && students.isEmpty()) {
                    if (currentFio.isNotBlank()) {
                        students = listOf(GroupStudentInfo(fio = currentFio, position = 1, isCurrentUser = true))
                        errorMessage = null
                    } else {
                        errorMessage = "Не удалось загрузить список группы"
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        performFetch()
    }

    val filteredStudents = remember(students, searchQuery) {
        if (searchQuery.isBlank()) {
            students
        } else {
            students.filter { it.fio.contains(searchQuery, ignoreCase = true) || (it.role != null && it.role.contains(searchQuery, ignoreCase = true)) }
        }
    }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = androidx.compose.ui.Modifier.fillMaxSize().background(MinBg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 36.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
    ) {
        item {
            // Header with Back Button and Title
            androidx.compose.foundation.layout.Row(
                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.Icon(
                    Icons.Outlined.KeyboardArrowLeft,
                    contentDescription = "Назад",
                    tint = MinTextPrimary,
                    modifier = androidx.compose.ui.Modifier.size(32.dp).clickable { onBack() }
                )
                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(8.dp))
                androidx.compose.foundation.layout.FlowRow(
                    modifier = androidx.compose.ui.Modifier.weight(1f).padding(end = 8.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                ) {
                    androidx.compose.material3.Text(
                        if (isTechno) "> СПИСОК ГРУППЫ_" else "Список группы",
                        fontSize = 24.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = MinTextPrimary,
                        fontFamily = if (isTechno) vt323FontFamily else null,
                        modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.CenterVertically)
                    )
                    if (userGroup.isNotBlank()) {
                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier
                                .align(androidx.compose.ui.Alignment.CenterVertically)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                .background(currentAccent.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            androidx.compose.material3.Text(
                                userGroup,
                                fontSize = 13.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = currentAccent,
                                fontFamily = if (isTechno) vt323FontFamily else null,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                val scope = rememberCoroutineScope()
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.Refresh,
                    contentDescription = "Обновить",
                    tint = if (isRefreshing) currentAccent else MinTextSecondary,
                    modifier = androidx.compose.ui.Modifier.size(24.dp).clickable {
                        if (!isRefreshing) {
                            isRefreshing = true
                            isLoading = true
                            scope.launch { performFetch(forceReauth = true) }
                        }
                    }
                )
            }
            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))

            // Search Bar
            if (students.isNotEmpty()) {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(if (isTechno) Color(0xFF0A0A0A) else MinCardBg)
                        .border(
                            1.dp,
                            if (isTechno) Color(0xFF00FF41).copy(alpha = 0.4f) else MinBorder,
                            androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Icon(
                            androidx.compose.material.icons.Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MinTextSecondary,
                            modifier = androidx.compose.ui.Modifier.size(18.dp)
                        )
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(10.dp))
                        androidx.compose.foundation.text.BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = MinTextPrimary,
                                fontSize = 15.sp,
                                fontFamily = if (isTechno) vt323FontFamily else null
                            ),
                            singleLine = true,
                            modifier = androidx.compose.ui.Modifier.weight(1f).padding(vertical = 8.dp),
                            decorationBox = { innerTextField ->
                                if (searchQuery.isEmpty()) {
                                    androidx.compose.material3.Text(
                                        "Поиск",
                                        color = MinTextSecondary.copy(alpha = 0.6f),
                                        fontSize = 15.sp,
                                        fontFamily = if (isTechno) vt323FontFamily else null
                                    )
                                }
                                innerTextField()
                            }
                        )
                        if (searchQuery.isNotEmpty()) {
                            androidx.compose.material3.Icon(
                                androidx.compose.material.icons.Icons.Outlined.Close,
                                contentDescription = "Очистить",
                                tint = MinTextSecondary,
                                modifier = androidx.compose.ui.Modifier.size(18.dp).clickable { searchQuery = "" }
                            )
                        }
                    }
                }
                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(12.dp))
            }
        }

        // Curator Card Section
        curator?.let { cur ->
            item {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    androidx.compose.foundation.layout.Column(
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                    ) {
                        // Top row with Curator avatar & info
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            // Avatar circle with initials
                            androidx.compose.foundation.layout.Box(
                                modifier = androidx.compose.ui.Modifier
                                    .size(44.dp),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                val initials = cur.fio.split(" ").filter { it.isNotBlank() }.take(2).mapNotNull { it.firstOrNull()?.uppercase() }.joinToString("")
                                androidx.compose.material3.Text(
                                    initials.ifBlank { "К" },
                                    fontSize = 16.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    color = currentAccent
                                )
                            }

                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(12.dp))

                            androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                androidx.compose.material3.Text(
                                    "Куратор группы",
                                    fontSize = 11.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                    color = currentAccent
                                )
                                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(2.dp))
                                androidx.compose.material3.Text(
                                    cur.fio,
                                    fontSize = 16.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    color = MinTextPrimary
                                )
                                if (cur.position.isNotBlank() && cur.position != "Куратор") {
                                    androidx.compose.material3.Text(
                                        cur.position,
                                        fontSize = 12.sp,
                                        color = MinTextSecondary
                                    )
                                }
                            }
                        }

                        // Action buttons row for phone & email - clean without background/border
                        androidx.compose.foundation.layout.Column(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            if (cur.phone.isNotBlank()) {
                                val formattedPhone = if (cur.phone.length == 13 && cur.phone.startsWith("+375")) {
                                    "${cur.phone.substring(0, 4)} (${cur.phone.substring(4, 6)}) ${cur.phone.substring(6, 9)}-${cur.phone.substring(9, 11)}-${cur.phone.substring(11, 13)}"
                                } else cur.phone

                                androidx.compose.foundation.layout.Row(
                                    modifier = androidx.compose.ui.Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                val intent = android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:${cur.phone}"))
                                                context.startActivity(intent)
                                            } catch (e: Exception) {}
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                ) {
                                    androidx.compose.material3.Icon(
                                        Icons.Outlined.Phone,
                                        contentDescription = null,
                                        tint = Color(0xFF34C759),
                                        modifier = androidx.compose.ui.Modifier.size(20.dp)
                                    )
                                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(12.dp))
                                    androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        androidx.compose.material3.Text(
                                            "Телефон куратора",
                                            fontSize = 11.sp,
                                            color = MinTextSecondary,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                                        )
                                        androidx.compose.material3.Text(
                                            formattedPhone,
                                            fontSize = 15.sp,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            color = MinTextPrimary
                                        )
                                    }
                                    androidx.compose.material3.Icon(
                                        Icons.Outlined.Call,
                                        contentDescription = "Позвонить",
                                        tint = currentAccent,
                                        modifier = androidx.compose.ui.Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (cur.email.isNotBlank()) {
                                androidx.compose.foundation.layout.Row(
                                    modifier = androidx.compose.ui.Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:${cur.email}"))
                                                context.startActivity(intent)
                                            } catch (e: Exception) {}
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                ) {
                                    androidx.compose.material3.Icon(
                                        Icons.Outlined.Email,
                                        contentDescription = null,
                                        tint = Color(0xFF007AFF),
                                        modifier = androidx.compose.ui.Modifier.size(20.dp)
                                    )
                                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(12.dp))
                                    androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        androidx.compose.material3.Text(
                                            "Электронная почта",
                                            fontSize = 11.sp,
                                            color = MinTextSecondary,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                                        )
                                        androidx.compose.material3.Text(
                                            cur.email,
                                            fontSize = 15.sp,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            color = MinTextPrimary
                                        )
                                    }
                                    androidx.compose.material3.Icon(
                                        Icons.Outlined.Send,
                                        contentDescription = "Написать",
                                        tint = currentAccent,
                                        modifier = androidx.compose.ui.Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        androidx.compose.material3.HorizontalDivider(color = MinBorder.copy(alpha = 0.4f), thickness = 0.5.dp)
                    }
                }
            }
        }

        // Student counter subheader
        if (students.isNotEmpty()) {
            item {
                androidx.compose.material3.Text(
                    "Студентов в группе: ${filteredStudents.size}${if (searchQuery.isNotEmpty()) " (из ${students.size})" else ""}",
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    color = MinTextSecondary,
                    fontFamily = if (isTechno) vt323FontFamily else null
                )
                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(4.dp))
            }
        }

        if (isLoading && students.isEmpty()) {
            item {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(200.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = currentAccent)
                }
            }
        } else if (errorMessage != null && students.isEmpty()) {
            item {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(200.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    androidx.compose.material3.Text(
                        errorMessage ?: "Ошибка",
                        color = androidx.compose.ui.graphics.Color(0xFFF44336),
                        fontSize = 16.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontFamily = if (isTechno) vt323FontFamily else null
                    )
                }
            }
        } else if (filteredStudents.isEmpty()) {
            item {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(200.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    androidx.compose.material3.Text(
                        if (searchQuery.isNotEmpty()) "Никого не найдено" else "Список пуст",
                        color = MinTextSecondary,
                        fontSize = 16.sp,
                        fontFamily = if (isTechno) vt323FontFamily else null
                    )
                }
            }
        } else {
            items(filteredStudents.size) { index ->
                val student = filteredStudents[index]

                val roleBadgeInfo = when {
                    student.role == null -> null
                    student.role.contains("Староста", ignoreCase = true) && !student.role.contains("Зам", ignoreCase = true) ->
                        Pair("Староста", Color(0xFFFFB800))
                    student.role.contains("Зам", ignoreCase = true) || student.role.contains("Заместитель", ignoreCase = true) ->
                        Pair("Зам. старосты", Color(0xFFFF9500))
                    student.role.contains("Спорт", ignoreCase = true) ->
                        Pair("Спорторг", Color(0xFF34C759))
                    student.role.contains("Культ", ignoreCase = true) ->
                        Pair("Культорг", Color(0xFFAF52DE))
                    student.role.contains("Проф", ignoreCase = true) ->
                        Pair("Профорг", Color(0xFF007AFF))
                    student.role.contains("БРСМ", ignoreCase = true) ->
                        Pair("БРСМ", Color(0xFFFF3B30))
                    else ->
                        Pair(student.role, currentAccent)
                }

                // Clean list item without box background under name
                androidx.compose.foundation.layout.Row(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    // Position number
                    androidx.compose.material3.Text(
                        "${student.position}",
                        fontSize = 14.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = if (student.isCurrentUser) currentAccent else MinTextSecondary.copy(alpha = 0.5f),
                        modifier = androidx.compose.ui.Modifier.widthIn(min = 28.dp).padding(end = 6.dp),
                        fontFamily = if (isTechno) vt323FontFamily else null
                    )

                    // Student Name & Role Badge
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier.weight(1f)
                    ) {
                        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                        ) {
                            androidx.compose.material3.Text(
                                student.fio,
                                fontSize = 15.sp,
                                fontWeight = if (student.isCurrentUser) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium,
                                color = if (isTechno) Color(0xFF00FF41) else if (student.isCurrentUser) currentAccent else MinTextPrimary,
                                fontFamily = if (isTechno) vt323FontFamily else null
                            )
                            if (student.isCurrentUser) {
                                androidx.compose.foundation.layout.Box(
                                    modifier = androidx.compose.ui.Modifier
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                                        .background(currentAccent)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    androidx.compose.material3.Text(
                                        "ВЫ",
                                        fontSize = 10.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        if (roleBadgeInfo != null) {
                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(2.dp))
                            androidx.compose.material3.Text(
                                roleBadgeInfo.first,
                                fontSize = 12.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = roleBadgeInfo.second,
                                fontFamily = if (isTechno) vt323FontFamily else null
                            )
                        }
                    }

                    // Average mark / Rating badge if present
                    if (student.averageMark != null && student.averageMark > 0.0) {
                        val markColor = when {
                            isTechno -> Color(0xFF00FF41)
                            student.averageMark >= 8.0 -> if (isDarkTheme) Color(0xFF4CAF50) else Color(0xFF2E7D32)
                            student.averageMark >= 6.0 -> if (isDarkTheme) Color(0xFFFF9800) else Color(0xFFE65100)
                            else -> if (isDarkTheme) Color(0xFFF44336) else Color(0xFFC62828)
                        }

                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                .background(markColor.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            androidx.compose.material3.Text(
                                String.format(java.util.Locale.US, "%.1f", student.averageMark),
                                fontSize = 13.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = markColor,
                                fontFamily = if (isTechno) vt323FontFamily else null
                            )
                        }
                    }
                }

                // Subtle divider between student rows
                if (index < filteredStudents.size - 1) {
                    androidx.compose.material3.HorizontalDivider(
                        color = if (isDarkTheme) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f),
                        thickness = 0.5.dp,
                        modifier = androidx.compose.ui.Modifier.padding(start = 28.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MinStudyScreen(MinBg: androidx.compose.ui.graphics.Color, MinCardBg: androidx.compose.ui.graphics.Color, MinBorder: androidx.compose.ui.graphics.Color, MinTextPrimary: androidx.compose.ui.graphics.Color, MinTextSecondary: androidx.compose.ui.graphics.Color, currentAccent: androidx.compose.ui.graphics.Color, isDarkTheme: Boolean = true, onBack: () -> Unit) {
    MinStudyCertificatesAndSheetsScreen(
        MinBg = MinBg,
        MinCardBg = MinCardBg,
        MinBorder = MinBorder,
        MinTextPrimary = MinTextPrimary,
        MinTextSecondary = MinTextSecondary,
        currentAccent = currentAccent,
        isDarkTheme = isDarkTheme,
        onBack = onBack
    )
}

private data class GradebookSubjectItem(
    val subject: String,
    val fullSubject: String,
    val mark: String,
    val displayMark: String,
    val formOfControl: String,
    val date: String,
    val teacher: String,
    val hours: String,
    val credits: Int,
    val retakesCount: Int,
    val commonMark: Double?,
    val commonRetakes: Double?
)

private data class GradebookSemesterItem(
    val title: String,
    val subjects: List<GradebookSubjectItem>
)

private fun gradebookMarkColor(
    mark: String,
    minTextSecondary: Color,
    isDarkTheme: Boolean
): Color = when {
    mark.isBlank() || mark.startsWith("—") -> minTextSecondary
    mark.lowercase() in listOf("9", "10", "зачет", "зачёт", "зач", "зач.") ->
        if (isDarkTheme) Color(0xFF4CC38A) else Color(0xFF2E7D32)
    mark in listOf("7", "8") ->
        if (isDarkTheme) Color(0xFF2196F3) else Color(0xFF1565C0)
    mark in listOf("4", "5", "6") ->
        if (isDarkTheme) Color(0xFFFF9800) else Color(0xFFE65100)
    else ->
        if (isDarkTheme) Color(0xFFF44336) else Color(0xFFB71C1C)
}

private data class GradebookParsedData(
    val averageMark: Double?,
    val semesters: List<GradebookSemesterItem>
)

private fun parseGradebookBody(bodyStr: String): GradebookParsedData {
    fun JSONObject.optCleanString(key: String): String {
        if (isNull(key)) return ""
        val value = optString(key, "").trim()
        return if (value.equals("null", ignoreCase = true)) "" else value
    }

    fun JSONObject.optNullableDouble(key: String): Double? {
        if (isNull(key)) return null
        val value = optDouble(key, Double.NaN)
        return if (value.isNaN()) null else value
    }

    fun parseMarksArray(marksArray: org.json.JSONArray): List<GradebookSubjectItem> {
        val subjects = mutableListOf<GradebookSubjectItem>()
        for (i in 0 until marksArray.length()) {
            val markObj = marksArray.optJSONObject(i) ?: continue
            val fullSubject = markObj.optCleanString("fullSubject")
            val subject = markObj.optCleanString("subject").ifBlank { fullSubject }.ifBlank { "Неизвестно" }
            val rawMark = markObj.optCleanString("mark")
            val formOfControl = markObj.optCleanString("formOfControl")
            val displayMark = if (rawMark.isBlank()) {
                if (formOfControl.isNotBlank()) "— ($formOfControl)" else "—"
            } else {
                rawMark
            }
            subjects.add(
                GradebookSubjectItem(
                    subject = subject,
                    fullSubject = fullSubject,
                    mark = rawMark,
                    displayMark = displayMark,
                    formOfControl = formOfControl,
                    date = markObj.optCleanString("date"),
                    teacher = markObj.optCleanString("teacher"),
                    hours = markObj.optCleanString("hours"),
                    credits = if (markObj.isNull("credits")) 0 else markObj.optInt("credits", 0),
                    retakesCount = if (markObj.isNull("retakesCount")) 0 else markObj.optInt("retakesCount", 0),
                    commonMark = markObj.optNullableDouble("commonMark"),
                    commonRetakes = markObj.optNullableDouble("commonRetakes")
                )
            )
        }
        return subjects
    }

    val jsonObj = JSONObject(bodyStr)
    val parsedSemesters = mutableListOf<Pair<Int, GradebookSemesterItem>>()
    val markPagesObj = jsonObj.optJSONObject("markPages")
    val markPagesArr = jsonObj.optJSONArray("markPages")
    if (markPagesObj != null) {
        val keys = markPagesObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val page = markPagesObj.optJSONObject(key) ?: continue
            val marksArray = page.optJSONArray("marks") ?: org.json.JSONArray()
            val semNum = key.toIntOrNull() ?: page.optInt("semester", 1)
            parsedSemesters.add(semNum to GradebookSemesterItem("Семестр $semNum", parseMarksArray(marksArray)))
        }
    } else if (markPagesArr != null) {
        for (i in 0 until markPagesArr.length()) {
            val page = markPagesArr.optJSONObject(i) ?: continue
            val semNum = page.optInt("semester", i + 1)
            val marksArray = page.optJSONArray("marks") ?: org.json.JSONArray()
            parsedSemesters.add(semNum to GradebookSemesterItem("Семестр $semNum", parseMarksArray(marksArray)))
        }
    }
    val rootAverage = if (jsonObj.isNull("averageMark")) {
        null
    } else {
        jsonObj.optDouble("averageMark", Double.NaN).takeIf { !it.isNaN() && it > 0.0 }
    }
    parsedSemesters.sortBy { it.first }
    return GradebookParsedData(
        averageMark = rootAverage,
        semesters = parsedSemesters.map { it.second }
    )
}

@Composable
private fun GradebookDetailRow(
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
private fun GradebookSubjectDetailDialog(
    item: GradebookSubjectItem,
    minCardBg: Color,
    minBorder: Color,
    minTextPrimary: Color,
    minTextSecondary: Color,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    val popupBg = if (minCardBg.alpha < 0.9f) {
        if (isDarkTheme) AppleTokens.Tile2 else AppleTokens.CanvasWhite
    } else {
        minCardBg
    }
    val markTint = gradebookMarkColor(item.mark.ifBlank { item.displayMark }, minTextSecondary, isDarkTheme)
    val errorColor = if (isDarkTheme) Color(0xFFF44336) else Color(0xFFB71C1C)
    val hasExtraDetails = item.date.isNotBlank() ||
        item.teacher.isNotBlank() ||
        item.hours.isNotBlank() ||
        item.credits != 0 ||
        (item.commonMark != null && item.commonMark > 0.0) ||
        item.commonRetakes != null ||
        item.retakesCount > 0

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = item.fullSubject.ifBlank { item.subject },
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = minTextPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(markTint.copy(alpha = 0.14f))
                        .border(1.dp, markTint.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.mark.ifBlank { "—" },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = markTint
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (item.formOfControl.isNotBlank()) {
                        Text(
                            text = item.formOfControl,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = minTextPrimary
                        )
                    }
                    if (item.retakesCount > 0) {
                        Text(
                            text = "Пересдач: ${item.retakesCount}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = errorColor
                        )
                    }
                }
            }

            HorizontalDivider(color = minBorder.copy(alpha = 0.6f), thickness = 1.dp)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (item.date.isNotBlank()) {
                    GradebookDetailRow("Дата", item.date, minTextPrimary, minTextSecondary)
                }
                if (item.teacher.isNotBlank()) {
                    GradebookDetailRow("Преподаватель", item.teacher, minTextPrimary, minTextSecondary)
                }
                if (item.hours.isNotBlank()) {
                    GradebookDetailRow("Часов", item.hours, minTextPrimary, minTextSecondary)
                }
                if (item.credits != 0) {
                    GradebookDetailRow("Зач. единиц", item.credits.toString(), minTextPrimary, minTextSecondary)
                }
                item.commonMark?.takeIf { it > 0.0 }?.let { avg ->
                    GradebookDetailRow("Средний балл", String.format(java.util.Locale.US, "%.2f", avg), minTextPrimary, minTextSecondary)
                }
                item.commonRetakes?.let { retakesProb ->
                    val percent = kotlin.math.round(retakesProb * 10000.0) / 100.0
                    GradebookDetailRow("Шанс пересдачи", "$percent%", minTextPrimary, minTextSecondary)
                }
                if (!hasExtraDetails) {
                    Text(
                        text = "Дополнительная информация отсутствует",
                        fontSize = 14.sp,
                        color = minTextSecondary
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MinGradebookScreen(
    MinBg: androidx.compose.ui.graphics.Color,
    MinCardBg: androidx.compose.ui.graphics.Color,
    MinBorder: androidx.compose.ui.graphics.Color,
    MinTextPrimary: androidx.compose.ui.graphics.Color,
    MinTextSecondary: androidx.compose.ui.graphics.Color,
    isDarkTheme: Boolean = true,
    currentAccent: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFF0A84FF),
    onBack: () -> Unit
) {
    var semesters by remember { mutableStateOf<List<GradebookSemesterItem>>(emptyList()) }
    var overallAverageMark by remember { mutableStateOf<Double?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedSubject by remember { mutableStateOf<GradebookSubjectItem?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    suspend fun loadGradebook(isUserRefresh: Boolean) {
        withContext(Dispatchers.Main) {
            if (isUserRefresh) {
                isRefreshing = true
            } else if (semesters.isEmpty()) {
                isLoading = true
            }
        }

        withContext(Dispatchers.IO) {
            var hasCachedData = semesters.isNotEmpty()
            try {
                val prefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
                val token = SecureAuthStorage.getAuthToken(context).takeIf { it.isNotBlank() }

                val cachedBody = prefs.getString("cached_gradebook", null)
                    ?: prefs.getString("cached_profile", null)?.takeIf { it.contains("markPages") }
                if (!cachedBody.isNullOrBlank()) {
                    try {
                        val cachedParsed = parseGradebookBody(cachedBody)
                        hasCachedData = true
                        withContext(Dispatchers.Main) {
                            overallAverageMark = cachedParsed.averageMark
                            semesters = cachedParsed.semesters
                            errorMessage = null
                            isLoading = false
                        }
                    } catch (_: Exception) {}
                }

                if (token.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        if (!hasCachedData) {
                            errorMessage = "Необходима авторизация"
                        }
                        isLoading = false
                        isRefreshing = false
                    }
                    return@withContext
                }

                withContext(Dispatchers.Main) {
                    isRefreshing = true
                }

                val request = com.example.schedule.NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/markbook", token)
                com.example.schedule.NetworkClient.executeWithAuth(request, context).use { response ->
                    val body = response.body?.string() ?: ""
                    if (response.isSuccessful && body.isNotBlank()) {
                        try {
                            val parsedData = parseGradebookBody(body)
                            prefs.edit().putString("cached_gradebook", body).apply()
                            withContext(Dispatchers.Main) {
                                overallAverageMark = parsedData.averageMark
                                semesters = parsedData.semesters
                                errorMessage = null
                                isLoading = false
                                isRefreshing = false
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                if (!hasCachedData) {
                                    errorMessage = "Ошибка парсинга данных: ${e.message}"
                                } else if (isUserRefresh) {
                                    android.widget.Toast.makeText(context, "Ошибка обновления данных", android.widget.Toast.LENGTH_SHORT).show()
                                }
                                isLoading = false
                                isRefreshing = false
                            }
                        }
                    } else {
                        val errMsg = if (response.code in listOf(401, 403)) {
                            "Сессия ИИС БГУИР устарела. Перезайдите в профиле."
                        } else {
                            "Не удалось загрузить зачётку (код ${response.code})"
                        }
                        withContext(Dispatchers.Main) {
                            if (!hasCachedData) {
                                errorMessage = errMsg
                            } else if (isUserRefresh) {
                                android.widget.Toast.makeText(context, errMsg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                            isLoading = false
                            isRefreshing = false
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (!hasCachedData) {
                        errorMessage = "Нет подключения к интернету"
                    } else if (isUserRefresh) {
                        android.widget.Toast.makeText(context, "Нет подключения к интернету", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    isLoading = false
                    isRefreshing = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        loadGradebook(isUserRefresh = false)
    }

    val refreshRotation = if (isRefreshing) {
        val infiniteTransition = rememberInfiniteTransition(label = "gradebookRefresh")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "gradebookRefreshAngle"
        )
        angle
    } else {
        0f
    }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .background(MinBg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 40.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.KeyboardArrowLeft,
                    contentDescription = "Назад",
                    tint = MinTextPrimary,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onBack() }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Зачетка",
                    fontSize = 33.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = MinTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = "Обновить",
                    tint = if (isRefreshing) currentAccent else MinTextSecondary,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .rotate(refreshRotation)
                        .clickable {
                            if (!isRefreshing) {
                                AppHapticManager.playClick()
                                scope.launch { loadGradebook(isUserRefresh = true) }
                            }
                        }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (isLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator(color = MinTextPrimary)
                }
            }
        } else if (errorMessage != null && semesters.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    Text(
                        errorMessage ?: "",
                        color = androidx.compose.ui.graphics.Color(0xFFF44336),
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (semesters.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    Text("Нет данных о сессиях", color = MinTextSecondary, fontSize = 18.sp)
                }
            }
        } else {
            val effectiveOverallAverage = overallAverageMark ?: semesters
                .flatMap { it.subjects }
                .mapNotNull { it.displayMark.toIntOrNull() }
                .takeIf { it.isNotEmpty() }
                ?.average()

            if (effectiveOverallAverage != null && effectiveOverallAverage > 0.0) {
                item {
                    val overallAvgColor = if (isDarkTheme) {
                        if (effectiveOverallAverage >= 8) Color(0xFF4CC38A)
                        else if (effectiveOverallAverage >= 6) Color(0xFFFF9800)
                        else Color(0xFFF44336)
                    } else {
                        if (effectiveOverallAverage >= 8) Color(0xFF2E7D32)
                        else if (effectiveOverallAverage >= 6) Color(0xFFE65100)
                        else Color(0xFFB71C1C)
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                        androidx.compose.foundation.layout.FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Общий средний балл",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MinTextPrimary
                            )
                            Text(
                                String.format(java.util.Locale.US, "%.2f", effectiveOverallAverage),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = overallAvgColor
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MinBorder.copy(alpha = 0.6f), thickness = 1.dp)
                    }
                }
            }

            semesters.forEach { semester ->
                item {
                    Text(semester.title, fontSize = 24.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MinTextPrimary)
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        semester.subjects.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        selectedSubject = item
                                    }
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    item.subject,
                                    fontSize = 22.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                    color = MinTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                val markColor = gradebookMarkColor(item.displayMark, MinTextSecondary, isDarkTheme)
                                Text(
                                    item.displayMark,
                                    fontSize = 24.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    color = markColor
                                )
                            }
                            if (index < semester.subjects.size - 1) {
                                androidx.compose.material3.HorizontalDivider(color = MinBorder.copy(alpha = 0.5f), thickness = 1.dp)
                            }
                        }

                        val validMarks = semester.subjects.mapNotNull { it.displayMark.toIntOrNull() }
                        if (validMarks.isNotEmpty()) {
                            val average = validMarks.average()
                            val avgColor = if (isDarkTheme) { if (average >= 8) androidx.compose.ui.graphics.Color(0xFF4CC38A) else if (average >= 6) androidx.compose.ui.graphics.Color(0xFFFF9800) else androidx.compose.ui.graphics.Color(0xFFF44336) } else { if (average >= 8) androidx.compose.ui.graphics.Color(0xFF2E7D32) else if (average >= 6) androidx.compose.ui.graphics.Color(0xFFE65100) else androidx.compose.ui.graphics.Color(0xFFB71C1C) }

                            androidx.compose.material3.HorizontalDivider(color = MinBorder.copy(alpha = 0.5f), thickness = 1.dp, modifier = Modifier.padding(vertical = 12.dp))
                            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                            androidx.compose.foundation.layout.FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Средний балл", fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MinTextPrimary)
                                Text(String.format(java.util.Locale.US, "%.2f", average), fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = avgColor)
                            }
                        }
                    }
                }
            }
        }
    }

    selectedSubject?.let { subjectItem ->
        GradebookSubjectDetailDialog(
            item = subjectItem,
            minCardBg = MinCardBg,
            minBorder = MinBorder,
            minTextPrimary = MinTextPrimary,
            minTextSecondary = MinTextSecondary,
            isDarkTheme = isDarkTheme,
            onDismiss = { selectedSubject = null }
        )
    }
}



