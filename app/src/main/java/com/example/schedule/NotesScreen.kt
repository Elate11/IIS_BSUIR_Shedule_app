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


fun copyAttachmentToStorage(context: android.content.Context, uri: android.net.Uri): NoteAttachment? {
    try {
        var fileName = "attachment"
        var fileSize = 0L
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (nameIdx != -1) fileName = cursor.getString(nameIdx) ?: "attachment"
                    if (sizeIdx != -1) fileSize = cursor.getLong(sizeIdx)
                }
            }
        } catch (e: Exception) {}

        val mimeType = context.contentResolver.getType(uri) ?: when {
            fileName.endsWith(".pdf", true) -> "application/pdf"
            fileName.endsWith(".jpg", true) || fileName.endsWith(".jpeg", true) -> "image/jpeg"
            fileName.endsWith(".png", true) -> "image/png"
            fileName.endsWith(".webp", true) -> "image/webp"
            fileName.endsWith(".docx", true) || fileName.endsWith(".doc", true) -> "application/msword"
            fileName.endsWith(".txt", true) -> "text/plain"
            else -> "*/*"
        }

        val attachmentsDir = java.io.File(context.filesDir, "note_attachments").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val savedFile = java.io.File(attachmentsDir, "${System.currentTimeMillis()}_$safeName")
        context.contentResolver.openInputStream(uri)?.use { input ->
            savedFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        return NoteAttachment(
            id = java.util.UUID.randomUUID().toString(),
            uri = android.net.Uri.fromFile(savedFile).toString(),
            name = fileName,
            mimeType = mimeType,
            sizeBytes = if (fileSize > 0) fileSize else savedFile.length()
        )
    } catch (e: Exception) {
        e.printStackTrace()
        return null
    }
}

fun openAttachmentFile(context: android.content.Context, attachment: NoteAttachment) {
    try {
        val fileUri = android.net.Uri.parse(attachment.uri)
        val targetUri = if (fileUri.scheme == "file") {
            val file = java.io.File(fileUri.path ?: "")
            androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } else {
            fileUri
        }
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(targetUri, attachment.mimeType.ifBlank { "*/*" })
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        try {
            val fileUri = android.net.Uri.parse(attachment.uri)
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(fileUri, "*/*")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (ex: Exception) {
            android.widget.Toast.makeText(context, "Не удалось открыть файл: ${attachment.name}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) String.format(java.util.Locale.US, "%.1f МБ", mb)
    else String.format(java.util.Locale.US, "%.0f КБ", kb)
}

@Composable
fun NotionAttachmentChip(
    attachment: NoteAttachment,
    isDarkTheme: Boolean,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val chipBg = if (isDarkTheme) Color(0xFF22232C) else Color(0xFFEFEFF4)
    val chipBorder = if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color(0xFFD8D8E0)
    val ext = attachment.name.substringAfterLast('.', "").lowercase()

    val iconVector = when {
        ext in listOf("png", "jpg", "jpeg", "webp", "gif", "svg") -> Icons.Outlined.Image
        ext in listOf("pdf") -> Icons.Outlined.PictureAsPdf
        ext in listOf("doc", "docx", "txt", "rtf", "odt") -> Icons.Outlined.Description
        else -> Icons.Outlined.InsertDriveFile
    }

    val iconTint = when {
        ext in listOf("png", "jpg", "jpeg", "webp") -> Color(0xFF30B0C7)
        ext in listOf("pdf") -> Color(0xFFFF453A)
        ext in listOf("doc", "docx", "txt") -> Color(0xFF007AFF)
        else -> Color(0xFFFF9F0A)
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(chipBg)
            .border(1.dp, chipBorder, RoundedCornerShape(10.dp))
            .clickable {
             AppHapticManager.playClick()
             onClick()
         }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            iconVector,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.widthIn(max = 140.dp)) {
            Text(
                attachment.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDarkTheme) Color(0xFFEEEEEE) else Color(0xFF1C1C1E),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            if (attachment.sizeBytes > 0) {
                Text(
                    formatFileSize(attachment.sizeBytes),
                    fontSize = 10.sp,
                    color = if (isDarkTheme) Color(0xFFAAAAAA) else Color(0xFF8E8E93)
                )
            }
        }
        if (onDelete != null) {
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Удалить файл",
                tint = if (isDarkTheme) Color(0xFFAAAAAA) else Color(0xFF8E8E93),
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .clickable { onDelete() }
                    .padding(1.dp)
            )
        }
    }
}

fun parseNoteDateMillis(dateStr: String): Long {
    return try {
        val parts = dateStr.split(".")
        if (parts.size == 3) {
            val d = parts[0].toInt()
            val m = parts[1].toInt() - 1
            val y = parts[2].toInt()
            val cal = java.util.Calendar.getInstance()
            cal.set(y, m, d, 12, 0, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            cal.timeInMillis
        } else 0L
    } catch (e: Exception) { 0L }
}

fun calculateReminderTime(timing: String, d: Int, m: Int, y: Int, hour: Int = 9, minute: Int = 0, customHours: Int = 3): Long {
    val cal = java.util.Calendar.getInstance()
    when {
        timing == "custom_hours" || timing.startsWith("custom_hours_") -> {
            val hrs = if (timing.startsWith("custom_hours_")) timing.removePrefix("custom_hours_").toIntOrNull() ?: customHours else customHours
            cal.set(y, m, d, hour, minute, 0)
            cal.add(java.util.Calendar.HOUR_OF_DAY, -hrs)
        }
        timing == "1_day_before_18" -> {
            cal.set(y, m, d, 18, 0, 0)
            cal.add(java.util.Calendar.DAY_OF_MONTH, -1)
        }
        timing == "1_day_before_21" -> {
            cal.set(y, m, d, 21, 0, 0)
            cal.add(java.util.Calendar.DAY_OF_MONTH, -1)
        }
        timing == "same_day_08" -> {
            cal.set(y, m, d, 8, 0, 0)
        }
        timing == "same_day_09" -> {
            cal.set(y, m, d, 9, 0, 0)
        }
        timing == "2_hours_before" -> {
            cal.set(y, m, d, hour, minute, 0)
            cal.add(java.util.Calendar.HOUR_OF_DAY, -2)
        }
        timing == "1_hour_before" -> {
            cal.set(y, m, d, hour, minute, 0)
            cal.add(java.util.Calendar.HOUR_OF_DAY, -1)
        }
        timing == "15_min_before" -> {
            cal.set(y, m, d, hour, minute, 0)
            cal.add(java.util.Calendar.MINUTE, -15)
        }
        else -> {
            cal.set(y, m, d, 18, 0, 0)
            cal.add(java.util.Calendar.DAY_OF_MONTH, -1)
        }
    }
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

object GoogleCalendarSync {
    private const val META_PREFIX = "[IIS_BSUIR_NOTE v1"

    fun buildCalendarDescription(note: Note): String {
        val cleanBody = note.text.trimEnd()
        val safeSubject = note.subject.replace("|", "/").replace("]", ")").trim()
        val safeType = note.lessonType.replace("|", "/").replace("]", ")").trim()
        val safeTime = note.time.orEmpty().replace("|", "").replace("]", "").trim()
        val metaLine = "$META_PREFIX | id=${note.id} | subject=$safeSubject | type=$safeType | event=${if (note.isEvent) 1 else 0} | pinned=${if (note.isPinned) 1 else 0} | time=$safeTime]"
        return if (cleanBody.isEmpty()) metaLine else "$cleanBody\n\n$metaLine"
    }

    fun parseCalendarEventToNote(
        eventId: Long,
        title: String?,
        description: String?,
        dtStartMillis: Long
    ): Note? {
        val rawTitle = title?.trim().orEmpty()
        val rawDesc = description?.trim().orEmpty()
        if (rawTitle.isEmpty() && rawDesc.isEmpty()) return null
        // Never import the Subject Materials backup vault event as a Note
        if (rawDesc.contains(SubjectMaterialsStore.CALENDAR_META_START)) return null

        val cal = java.util.Calendar.getInstance().apply { timeInMillis = dtStartMillis }
        val dateStr = "%02d.%02d.%04d".format(
            cal.get(java.util.Calendar.DAY_OF_MONTH),
            cal.get(java.util.Calendar.MONTH) + 1,
            cal.get(java.util.Calendar.YEAR)
        )
        val calTimeStr = "%02d:%02d".format(
            cal.get(java.util.Calendar.HOUR_OF_DAY),
            cal.get(java.util.Calendar.MINUTE)
        )

        // 1. Lossless extraction for tagged IIS BSUIR notes ([IIS_BSUIR_NOTE v1 | ...])
        val metaIdx = rawDesc.lastIndexOf(META_PREFIX)
        if (metaIdx >= 0) {
            val endIdx = rawDesc.indexOf(']', metaIdx)
            if (endIdx > metaIdx) {
                val metaContent = rawDesc.substring(metaIdx + META_PREFIX.length, endIdx)
                val fields = mutableMapOf<String, String>()
                metaContent.split("|").forEach { part ->
                    val eq = part.indexOf('=')
                    if (eq > 0) {
                        val k = part.substring(0, eq).trim()
                        val v = part.substring(eq + 1).trim()
                        if (k.isNotEmpty()) fields[k] = v
                    }
                }
                val body = rawDesc.substring(0, metaIdx).trimEnd()
                val subject = fields["subject"]?.takeIf { it.isNotBlank() }
                    ?: rawTitle.substringBefore(": ", "Общее").trim().ifBlank { "Общее" }
                val noteId = fields["id"]?.takeIf { it.isNotBlank() } ?: "cal_$eventId"
                val lessonType = fields["type"].orEmpty()
                val isEvent = fields["event"] == "1"
                val isPinned = fields["pinned"] == "1"
                val timeStr = fields["time"]?.takeIf { it.isNotBlank() } ?: calTimeStr
                val text = body.ifBlank {
                    rawTitle.substringAfter(": ", rawTitle).trim()
                }
                if (text.isBlank()) return null
                return Note(
                    id = noteId,
                    subject = subject,
                    text = text,
                    date = dateStr,
                    time = timeStr,
                    isEvent = isEvent,
                    isPinned = isPinned,
                    lessonType = lessonType,
                    calendarEventId = eventId
                )
            }
        }

        // 2. Legacy recovery for events saved by older app versions:
        //    TITLE == "<subject>: <first line of DESCRIPTION>" and DESCRIPTION == note.text
        val colonIdx = rawTitle.indexOf(": ")
        if (colonIdx in 1..60 && rawDesc.isNotBlank()) {
            val subjectCandidate = rawTitle.substring(0, colonIdx).trim()
            val titleSuffix = rawTitle.substring(colonIdx + 2).trim()
            val firstDescLine = rawDesc.lines().firstOrNull()?.trim().orEmpty()
            if (subjectCandidate.isNotBlank() && titleSuffix.isNotEmpty() && firstDescLine == titleSuffix) {
                val inferredType = when {
                    rawDesc.contains("ЛР", ignoreCase = true) || rawDesc.contains("лаб", ignoreCase = true) -> "ЛР"
                    rawDesc.contains("ПЗ", ignoreCase = true) || rawDesc.contains("практ", ignoreCase = true) -> "ПЗ"
                    rawDesc.contains("ЛК", ignoreCase = true) || rawDesc.contains("лекц", ignoreCase = true) -> "ЛК"
                    else -> ""
                }
                return Note(
                    id = "cal_legacy_$eventId",
                    subject = subjectCandidate,
                    text = rawDesc,
                    date = dateStr,
                    time = calTimeStr,
                    isEvent = true,
                    isPinned = false,
                    lessonType = inferredType,
                    calendarEventId = eventId
                )
            }
        }

        return null
    }

    fun getPrimaryCalendarId(context: android.content.Context): Long? {
        if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val projection = arrayOf(
            android.provider.CalendarContract.Calendars._ID,
            android.provider.CalendarContract.Calendars.IS_PRIMARY,
            android.provider.CalendarContract.Calendars.ACCOUNT_TYPE
        )
        try {
            context.contentResolver.query(
                android.provider.CalendarContract.Calendars.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                var primaryId: Long? = null
                var googleId: Long? = null
                var firstId: Long? = null
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val isPrimary = cursor.getInt(1) == 1
                    val accountType = cursor.getString(2)
                    if (firstId == null) firstId = id
                    if (isPrimary) primaryId = id
                    if (accountType == "com.google") googleId = id
                }
                return primaryId ?: googleId ?: firstId
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    fun syncEvent(context: android.content.Context, note: Note, d: Int, m: Int, y: Int): Long? {
        if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return null
        }
        try {
            val calId = getPrimaryCalendarId(context) ?: return null
            val timeParts = note.time?.split(":")
            val hour = timeParts?.getOrNull(0)?.trim()?.toIntOrNull()?.coerceIn(0, 23) ?: 9
            val minute = timeParts?.getOrNull(1)?.trim()?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            val startCal = java.util.Calendar.getInstance().apply {
                set(y, m, d, hour, minute, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val endCal = java.util.Calendar.getInstance().apply {
                timeInMillis = startCal.timeInMillis + 90L * 60L * 1000L
            }

            val firstLine = note.text.lines().firstOrNull()?.trim().orEmpty()
            val values = android.content.ContentValues().apply {
                put(android.provider.CalendarContract.Events.DTSTART, startCal.timeInMillis)
                put(android.provider.CalendarContract.Events.DTEND, endCal.timeInMillis)
                put(android.provider.CalendarContract.Events.TITLE, "${note.subject}: $firstLine")
                put(android.provider.CalendarContract.Events.DESCRIPTION, buildCalendarDescription(note))
                put(android.provider.CalendarContract.Events.CALENDAR_ID, calId)
                put(android.provider.CalendarContract.Events.EVENT_TIMEZONE, java.util.TimeZone.getDefault().id)
            }

            if (note.calendarEventId != null) {
                try {
                    val updateUri = android.content.ContentUris.withAppendedId(android.provider.CalendarContract.Events.CONTENT_URI, note.calendarEventId)
                    val rows = context.contentResolver.update(updateUri, values, null, null)
                    if (rows > 0) return note.calendarEventId
                } catch (_: Exception) {}
            }

            val uri = context.contentResolver.insert(android.provider.CalendarContract.Events.CONTENT_URI, values)
            return uri?.lastPathSegment?.toLongOrNull()
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    fun syncNoteByDate(context: android.content.Context, note: Note): Long? {
        val parts = note.date.split(".")
        val d = parts.getOrNull(0)?.toIntOrNull()
        val m = parts.getOrNull(1)?.toIntOrNull()?.let { it - 1 }
        val y = parts.getOrNull(2)?.toIntOrNull()
        return if (d != null && m != null && y != null) {
            syncEvent(context, note, d, m, y)
        } else {
            val now = java.util.Calendar.getInstance()
            syncEvent(
                context,
                note,
                now.get(java.util.Calendar.DAY_OF_MONTH),
                now.get(java.util.Calendar.MONTH),
                now.get(java.util.Calendar.YEAR)
            )
        }
    }

    fun extractNotesFromCalendar(
        context: android.content.Context,
        existingNotes: List<Note>
    ): List<Note> {
        if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val existingEventIds = existingNotes.mapNotNull { it.calendarEventId }.toHashSet()
        val existingIds = existingNotes.map { it.id }.toHashSet()
        val existingFingerprints = existingNotes.map {
            "${it.subject.trim().lowercase()}|${it.date.trim()}|${it.text.trim().lowercase()}"
        }.toHashSet()

        val recovered = mutableListOf<Note>()
        val projection = arrayOf(
            android.provider.CalendarContract.Events._ID,
            android.provider.CalendarContract.Events.TITLE,
            android.provider.CalendarContract.Events.DESCRIPTION,
            android.provider.CalendarContract.Events.DTSTART,
            android.provider.CalendarContract.Events.DELETED
        )
        try {
            context.contentResolver.query(
                android.provider.CalendarContract.Events.CONTENT_URI,
                projection,
                "${android.provider.CalendarContract.Events.DELETED} != 1",
                null,
                "${android.provider.CalendarContract.Events.DTSTART} DESC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(0)
                    if (eventId in existingEventIds) continue
                    val title = cursor.getString(1)
                    val desc = cursor.getString(2)
                    val dtStart = cursor.getLong(3)
                    val isDeleted = cursor.getInt(4) == 1
                    if (isDeleted || dtStart <= 0L) continue

                    val parsed = parseCalendarEventToNote(eventId, title, desc, dtStart) ?: continue
                    if (parsed.id in existingIds) continue
                    val fp = "${parsed.subject.trim().lowercase()}|${parsed.date.trim()}|${parsed.text.trim().lowercase()}"
                    if (fp in existingFingerprints) continue

                    existingEventIds.add(eventId)
                    existingIds.add(parsed.id)
                    existingFingerprints.add(fp)
                    recovered.add(parsed)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return recovered
    }

    fun syncUnsyncedNotesToCalendar(
        context: android.content.Context,
        notes: List<Note>
    ): Pair<List<Note>, Int> {
        if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return notes to 0
        }
        var syncedCount = 0
        val updated = notes.map { note ->
            if (note.calendarEventId != null) {
                note
            } else {
                val calId = syncNoteByDate(context, note)
                if (calId != null) {
                    syncedCount++
                    note.copy(calendarEventId = calId)
                } else {
                    note
                }
            }
        }
        return updated to syncedCount
    }

    fun deleteEvent(context: android.content.Context, eventId: Long?) {
        if (eventId == null) return
        if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return
        }
        try {
            val deleteUri = android.content.ContentUris.withAppendedId(android.provider.CalendarContract.Events.CONTENT_URI, eventId)
            context.contentResolver.delete(deleteUri, null, null)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

@Composable
private fun NoteReminderModePanel(
    visible: Boolean,
    isCustomMode: Boolean,
    customDay: Int,
    customMonth0: Int,
    customYear: Int,
    customHour: Int,
    customMinute: Int,
    chipBg: Color,
    textC: Color,
    secC: Color,
    eventColor: Color,
    accentColor: Color,
    onSelectSettings: () -> Unit,
    onSelectCustom: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    AnimatedVisibility(visible = visible) {
        val appPrefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
        val savedTiming = appPrefs.getString("event_reminder_timing", "15_min_before") ?: "15_min_before"
        val savedCustomHrs = appPrefs.getInt("custom_reminder_hours", 3)
        val settingsTimingLabel = when (savedTiming) {
            "15_min_before" -> "За 15 мин до события"
            "1_hour_before" -> "За 1 час до события"
            "2_hours_before" -> "За 2 часа до события"
            "1_day_before_18" -> "За 1 день (18:00)"
            "1_day_before_21" -> "За 1 день (21:00)"
            "same_day_08" -> "В день события (08:00)"
            "same_day_09" -> "В день события (09:00)"
            "custom_hours" -> "За $savedCustomHrs ч. до события"
            else -> "По настройкам приложения"
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(chipBg)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (!isCustomMode) eventColor.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable {
                        AppHapticManager.playClick()
                        onSelectSettings()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Согласно настройкам",
                        color = if (!isCustomMode) eventColor else textC,
                        fontWeight = if (!isCustomMode) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 14.sp
                    )
                    Text(
                        settingsTimingLabel,
                        color = secC,
                        fontSize = 12.sp
                    )
                }
                if (!isCustomMode) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = eventColor, modifier = Modifier.size(18.dp))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isCustomMode) accentColor.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable {
                        AppHapticManager.playClick()
                        onSelectCustom()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "В определённую дату и время",
                        color = if (isCustomMode) accentColor else textC,
                        fontWeight = if (isCustomMode) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 14.sp
                    )
                    Text(
                        if (isCustomMode) {
                            "%02d.%02d.%04d в %02d:%02d".format(customDay, customMonth0 + 1, customYear, customHour, customMinute)
                        } else {
                            "Выбрать точную дату и время"
                        },
                        color = secC,
                        fontSize = 12.sp
                    )
                }
                if (isCustomMode) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Outlined.KeyboardArrowRight, contentDescription = null, tint = secC, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MinNotesScreen(MinBg: Color, MinCardBg: Color, MinBorder: Color, MinTextPrimary: Color, MinTextSecondary: Color, MinAccent: Color, selectedGroup: String = "310101", isDarkTheme: Boolean = true) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("notes_prefs", android.content.Context.MODE_PRIVATE) }
    val gson = remember { com.google.gson.Gson() }

    var predefinedSubjects by remember { mutableStateOf<List<String>>(emptyList()) }
    var isNotesRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isNotesRefreshing) {
        if (isNotesRefreshing) {
            kotlinx.coroutines.delay(2500L)
            isNotesRefreshing = false
        }
    }
    var notesRefreshTrigger by remember { mutableIntStateOf(0) }
    val notesListState = androidx.compose.foundation.lazy.rememberLazyListState()
    
    androidx.compose.runtime.LaunchedEffect(selectedGroup, notesRefreshTrigger) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val appPrefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
                val targetGroup = if (selectedGroup.isNotBlank() && selectedGroup != "114001") selectedGroup else appPrefs.getString("login_group", "310101") ?: "310101"
                val token = SecureAuthStorage.getAuthToken(context)

                val sessionSubjects = mutableSetOf<String>()

                // 1. Fetch from group schedule (сессия и расписание текущего семестра)
                if (targetGroup.isNotBlank()) {
                    try {
                        val scheduleResp = if (targetGroup.any { it.isLetter() }) {
                            com.example.schedule.BsuirApi.getEmployeeSchedule(targetGroup)
                        } else {
                            com.example.schedule.BsuirApi.getGroupSchedule(targetGroup)
                        }
                        
                        scheduleResp?.exams?.forEach { examLesson ->
                            val sName = examLesson.subject?.takeIf { it.isNotBlank() } ?: examLesson.subjectFullName
                            if (!sName.isNullOrBlank()) sessionSubjects.add(sName.trim())
                        }

                        val actualSchedules = (if (!scheduleResp?.schedules.isNullOrEmpty()) scheduleResp?.schedules else scheduleResp?.nextSchedules) ?: emptyMap()
                    actualSchedules.forEach { (_, dayLessons) ->
                            dayLessons.forEach { lesson ->
                                val sName = lesson.subject?.takeIf { it.isNotBlank() } ?: lesson.subjectFullName
                                if (!sName.isNullOrBlank()) sessionSubjects.add(sName.trim())
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                // Current semester schedule subjects only
                if (sessionSubjects.isNotEmpty()) {
                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                        predefinedSubjects = sessionSubjects.toList().sorted()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isNotesRefreshing = false
                }
            }
        }
    }

    var selectedSubject by remember { mutableStateOf("Все") }
    var selectedLessonTypeFilter by remember { mutableStateOf("Все") }
    var noteText by remember { mutableStateOf("") }
    var isEventNote by remember { mutableStateOf(false) }
    var showNewNoteTimePicker by remember { mutableStateOf(false) }
    var showNewNoteDatePicker by remember { mutableStateOf(false) }

    val todayCal = remember { java.util.Calendar.getInstance() }
    var selectedDay by remember { mutableStateOf(todayCal.get(java.util.Calendar.DAY_OF_MONTH)) }
    var selectedMonth by remember { mutableStateOf(todayCal.get(java.util.Calendar.MONTH)) }
    var selectedYear by remember { mutableStateOf(todayCal.get(java.util.Calendar.YEAR)) }
    var selectedHour by remember { mutableStateOf(todayCal.get(java.util.Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableStateOf(todayCal.get(java.util.Calendar.MINUTE)) }
    var viewMonth by remember { mutableStateOf(todayCal.get(java.util.Calendar.MONTH)) }
    var viewYear by remember { mutableStateOf(todayCal.get(java.util.Calendar.YEAR)) }

    var pendingAttachments by remember { mutableStateOf<List<NoteAttachment>>(emptyList()) }
    val scope = rememberCoroutineScope()

    val newFilePickerLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val copiedList = uris.mapNotNull { uri ->
                    copyAttachmentToStorage(context, uri)
                }
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    pendingAttachments = pendingAttachments + copiedList
                }
            }
        }
    }

    var scaleLevel by remember { mutableFloatStateOf(1.0f) }
    var isGridMode by remember { mutableStateOf(prefs.getBoolean("notes_grid_mode", false)) }
    var searchQuery by remember { mutableStateOf("") }
    var showNewNoteDialog by remember { mutableStateOf(false) }

    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    var isCalendarRestoring by remember { mutableStateOf(false) }
    var pendingManualCalendarRestore by remember { mutableStateOf(false) }

    fun runCalendarSyncAndRestore(showFeedbackToast: Boolean) {
        if (isCalendarRestoring) return
        isCalendarRestoring = true
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val type = object : com.google.gson.reflect.TypeToken<List<Note>>() {}.type
            val currentLocal: List<Note> = try {
                com.google.gson.Gson().fromJson<List<Note>>(prefs.getString("notes_data", "[]"), type) ?: emptyList()
            } catch (_: Exception) { emptyList() }

            val extracted = GoogleCalendarSync.extractNotesFromCalendar(context, currentLocal)
            val merged = currentLocal + extracted
            val (finalNotes, backedUpCount) = GoogleCalendarSync.syncUnsyncedNotesToCalendar(context, merged)

            if (extracted.isNotEmpty() || backedUpCount > 0) {
                prefs.edit().putString("notes_data", com.google.gson.Gson().toJson(finalNotes)).apply()
            }
            withContext(kotlinx.coroutines.Dispatchers.Main) {
                notes = finalNotes
                isCalendarRestoring = false
                if (showFeedbackToast) {
                    val msg = when {
                        extracted.isNotEmpty() && backedUpCount > 0 ->
                            "Восстановлено: ${extracted.size} · сохранено в календарь: $backedUpCount"
                        extracted.isNotEmpty() ->
                            "Восстановлено заметок из календаря: ${extracted.size}"
                        backedUpCount > 0 ->
                            "Сохранено в календарь: $backedUpCount"
                        else ->
                            "Календарь синхронизирован · новых заметок нет"
                    }
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                } else if (extracted.isNotEmpty()) {
                    android.widget.Toast.makeText(
                        context,
                        "Восстановлено заметок из календаря: ${extracted.size}",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val readGranted = grants[android.Manifest.permission.READ_CALENDAR] == true ||
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (readGranted) {
            val manual = pendingManualCalendarRestore
            pendingManualCalendarRestore = false
            runCalendarSyncAndRestore(showFeedbackToast = manual)
        } else {
            pendingManualCalendarRestore = false
        }
    }

    // Load local notes and auto-extract from Google Calendar on fresh install / empty notes
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val loaded: List<Note> = try {
            val type = object : com.google.gson.reflect.TypeToken<List<Note>>() {}.type
            com.google.gson.Gson().fromJson<List<Note>>(prefs.getString("notes_data", "[]"), type) ?: emptyList()
        } catch (_: Exception) { emptyList() }
        notes = loaded

        val hasRead = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasWrite = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!hasRead || !hasWrite) {
            calendarPermissionLauncher.launch(arrayOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.WRITE_CALENDAR))
        } else if (loaded.isEmpty() || loaded.any { it.calendarEventId == null }) {
            runCalendarSyncAndRestore(showFeedbackToast = false)
        }
    }
    var noteToDelete by remember { mutableStateOf<Note?>(null) }
    var noteToEdit by remember { mutableStateOf<Note?>(null) }

    var isCalendarExpanded by remember { mutableStateOf(false) }
    var radialExpanded by remember { mutableStateOf(false) }
    var subjectDropdownExpanded by remember { mutableStateOf(false) }

    androidx.activity.compose.BackHandler(enabled = noteToDelete != null || noteToEdit != null || showNewNoteDialog || radialExpanded || isCalendarExpanded || subjectDropdownExpanded) {
        if (noteToDelete != null) {
            noteToDelete = null
        } else if (noteToEdit != null) {
            noteToEdit = null
        } else if (showNewNoteDialog) {
            showNewNoteDialog = false
        } else if (radialExpanded) {
            radialExpanded = false
        } else if (subjectDropdownExpanded) {
            subjectDropdownExpanded = false
        } else if (isCalendarExpanded) {
            isCalendarExpanded = false
        }
    }

    fun formatDate(d: Int, m: Int, y: Int) = "%02d.%02d.%04d".format(d, m + 1, y)

    fun scheduleAlarm(
        context: android.content.Context,
        note: Note,
        d: Int,
        m: Int,
        y: Int,
        hour: Int,
        minute: Int,
        exactTriggerTimeMillis: Long? = null
    ) {
        val triggerTime = exactTriggerTimeMillis ?: run {
            val appPrefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
            val timing = appPrefs.getString("event_reminder_timing", "15_min_before") ?: "15_min_before"
            val customHours = appPrefs.getInt("custom_reminder_hours", 3)
            calculateReminderTime(timing, d, m, y, hour, minute, customHours)
        }

        val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = android.content.Intent(context, NoteReminderReceiver::class.java).apply {
            putExtra("SUBJECT", note.subject)
            putExtra("TEXT", note.text)
            putExtra("IS_EVENT", note.isEvent)
        }
        if (triggerTime > System.currentTimeMillis()) {
            val pendingIntent = android.app.PendingIntent.getBroadcast(
                context, note.id.hashCode(), intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            try {
                alarmManager.setExact(android.app.AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            } catch (e: SecurityException) { }
        }
    }

    fun saveNotes(list: List<Note>) { notes = list; prefs.edit().putString("notes_data", gson.toJson(list)).apply() }

    val allSubjects = remember(predefinedSubjects) { listOf("Общее") + predefinedSubjects.filter { it != "Общее" } }
    val subjects = remember(notes, allSubjects) {
        val list = mutableListOf("Все")
        if (notes.any { it.isPinned }) list.add("Закрепленные")
        if (notes.any { it.isEvent }) list.add("События")
        list.addAll(allSubjects)
        list.distinct()
    }
    val highlightedDates = remember(notes, selectedSubject) {
        val list = when (selectedSubject) {
            "Все" -> notes
            "Закрепленные" -> notes.filter { it.isPinned }
            "События" -> notes.filter { it.isEvent }
            else -> notes.filter { it.subject == selectedSubject }
        }
        list.map { it.date }.toSet()
    }
    
    // Helper to extract or infer lesson type from a note
    fun inferNoteLessonType(note: Note): String {
        val explicit = note.lessonType.trim().uppercase()
        if (explicit.contains("ЛР") || explicit.contains("ЛАБ")) return "ЛР"
        if (explicit.contains("ЛК") || explicit.contains("ЛЕК")) return "ЛК"
        if (explicit.contains("ПЗ") || explicit.contains("ПРАК")) return "ПЗ"
        
        // Infer from note text if not explicitly set
        val txt = note.text.uppercase()
        return when {
            txt.contains("ЛР") || txt.contains("ЛАБ") || txt.contains("ЛАБОРАТОР") -> "ЛР"
            txt.contains("ПЗ") || txt.contains("ПРАКТ") || txt.contains("СЕМИНАР") -> "ПЗ"
            txt.contains("ЛК") || txt.contains("ЛЕКЦ") -> "ЛК"
            else -> ""
        }
    }

    // Filter and sort notes
    val filteredNotes = remember(notes, selectedSubject, selectedLessonTypeFilter, searchQuery) {
        var list = when (selectedSubject) {
            "Все" -> notes
            "Закрепленные" -> notes.filter { it.isPinned }
            "События" -> notes.filter { it.isEvent }
            else -> notes.filter { it.subject == selectedSubject }
        }
        if (selectedLessonTypeFilter != "Все") {
            list = list.filter { note ->
                inferNoteLessonType(note) == selectedLessonTypeFilter
            }
        }
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            list = list.filter { note ->
                note.text.lowercase().contains(q) ||
                note.subject.lowercase().contains(q) ||
                note.date.contains(q) ||
                inferNoteLessonType(note).lowercase().contains(q)
            }
        }
        list.sortedBy { parseNoteDateMillis(it.date) }
    }

    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val pinnedNotes = remember(filteredNotes) { filteredNotes.filter { it.isPinned } }
    val regularNotes = remember(filteredNotes) { filteredNotes.filter { !it.isPinned } }

    if (noteToDelete != null) {
        val deleteDialogBg = MinCardBg
        val deleteBorder = MinBorder
        val deleteTitleColor = MinTextPrimary
        val deleteSubColor = MinTextSecondary

        Dialog(onDismissRequest = { noteToDelete = null }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = if (isDarkTheme) 24.dp else 12.dp, shape = RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(deleteDialogBg)
                    .border(1.dp, deleteBorder, RoundedCornerShape(24.dp))
                    .padding(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Удалить заметку?",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = deleteTitleColor
                        )
                        Text(
                            "Вы уверены, что хотите удалить эту заметку? Это действие также удалит синхронизированное событие из Google Календаря.",
                            fontSize = 14.sp,
                            color = deleteSubColor,
                            lineHeight = 1.32.em
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                AppHapticManager.playClick()
                                noteToDelete = null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MinTextPrimary.copy(alpha = 0.08f),
                                contentColor = deleteTitleColor
                            )
                        ) {
                            AutoResizedText("Отмена", fontWeight = FontWeight.Bold, minFontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                AppHapticManager.playClick()
                                noteToDelete?.let { target ->
                                    GoogleCalendarSync.deleteEvent(context, target.calendarEventId)
                                    saveNotes(notes.filter { it.id != target.id })
                                }
                                noteToDelete = null
                            },
                            modifier = Modifier.weight(1.1f).heightIn(min = 46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF3B30),
                                contentColor = Color.White
                            )
                        ) {
                            AutoResizedText("Удалить", fontWeight = FontWeight.Bold, minFontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    // Notion Note Edit Dialog (Adaptive Light / Dark Theme)
    val editingNote = noteToEdit
    if (editingNote != null) {
        var editText by remember(editingNote) { mutableStateOf(editingNote.text) }
        var editSubject by remember(editingNote) { mutableStateOf(editingNote.subject) }
        var editLessonType by remember(editingNote) { mutableStateOf(inferNoteLessonType(editingNote)) }
        var editIsEvent by remember(editingNote) { mutableStateOf(editingNote.isEvent) }
        var editIsPinned by remember(editingNote) { mutableStateOf(editingNote.isPinned) }
        var editAttachments by remember(editingNote) { mutableStateOf(editingNote.attachments ?: emptyList()) }
        var editSubjectExpanded by remember { mutableStateOf(false) }
        val initDateParts = remember(editingNote) { editingNote.date.split(".") }
        var editDay by remember(editingNote) { mutableStateOf(initDateParts.getOrNull(0)?.toIntOrNull() ?: selectedDay) }
        var editMonth by remember(editingNote) { mutableStateOf((initDateParts.getOrNull(1)?.toIntOrNull()?.minus(1)) ?: selectedMonth) }
        var editYear by remember(editingNote) { mutableStateOf(initDateParts.getOrNull(2)?.toIntOrNull() ?: selectedYear) }
        var showEditDatePicker by remember { mutableStateOf(false) }
        var editHour by remember(editingNote) { mutableStateOf(editingNote.time?.split(":")?.getOrNull(0)?.toIntOrNull() ?: 12) }
        var editMinute by remember(editingNote) { mutableStateOf(editingNote.time?.split(":")?.getOrNull(1)?.toIntOrNull() ?: 0) }
        var showEditTimePicker by remember { mutableStateOf(false) }
        var editReminderCustomMode by remember(editingNote) {
            mutableStateOf(editingNote.isEvent && editingNote.reminderAtMillis != null)
        }
        var showEditReminderModeOptions by remember(editingNote) { mutableStateOf(false) }
        var showEditCustomReminderDatePicker by remember { mutableStateOf(false) }
        var showEditCustomReminderTimePicker by remember { mutableStateOf(false) }
        val initCustomRemCal = remember(editingNote) {
            java.util.Calendar.getInstance().apply {
                val remMs = editingNote.reminderAtMillis
                if (remMs != null && remMs > 0L) {
                    timeInMillis = remMs
                } else {
                    set(
                        initDateParts.getOrNull(2)?.toIntOrNull() ?: selectedYear,
                        (initDateParts.getOrNull(1)?.toIntOrNull()?.minus(1)) ?: selectedMonth,
                        initDateParts.getOrNull(0)?.toIntOrNull() ?: selectedDay,
                        editingNote.time?.split(":")?.getOrNull(0)?.toIntOrNull() ?: 12,
                        editingNote.time?.split(":")?.getOrNull(1)?.toIntOrNull() ?: 0,
                        0
                    )
                }
            }
        }
        var editCustomReminderDay by remember(noteToEdit) { mutableIntStateOf(initCustomRemCal.get(java.util.Calendar.DAY_OF_MONTH)) }
        var editCustomReminderMonth by remember(noteToEdit) { mutableIntStateOf(initCustomRemCal.get(java.util.Calendar.MONTH)) }
        var editCustomReminderYear by remember(noteToEdit) { mutableIntStateOf(initCustomRemCal.get(java.util.Calendar.YEAR)) }
        var editCustomReminderHour by remember(noteToEdit) { mutableIntStateOf(initCustomRemCal.get(java.util.Calendar.HOUR_OF_DAY)) }
        var editCustomReminderMinute by remember(noteToEdit) { mutableIntStateOf(initCustomRemCal.get(java.util.Calendar.MINUTE)) }

        val editFilePickerLauncher = rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) {
                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    val copiedList = uris.mapNotNull { uri ->
                        copyAttachmentToStorage(context, uri)
                    }
                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                        editAttachments = editAttachments + copiedList
                    }
                }
            }
        }

        val editDialogBg = MinCardBg
        val editSubBg = MinTextPrimary.copy(alpha = 0.08f)
        val editBorder = Color.Transparent
        val editFieldBg = editSubBg
        val editTextColor = MinTextPrimary
        val editSecTextColor = MinTextSecondary

        androidx.compose.ui.window.Dialog(onDismissRequest = { noteToEdit = null }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 24.dp, shape = RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(editDialogBg)
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AutoResizedText(
                            "Редактировать",
                            fontSize = 22.sp,
                            minFontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = editTextColor,
                            maxLines = 1,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        IconButton(onClick = { noteToEdit = null }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = editSecTextColor)
                        }
                    }

                    val nextEditTarget = remember(editSubject, selectedGroup) {
                        findNextLessonForSubject(context, selectedGroup, editSubject)
                    }
                    // Oval badges summary in editor
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Subject Selector Pill
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MinAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.12f))
                                .border(1.dp, MinAccent.copy(alpha = 0.3f), CircleShape)
                                .clickable { 
                                    AppHapticManager.playClick()
                                    editSubjectExpanded = !editSubjectExpanded 
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(editSubject, color = MinAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = MinAccent, modifier = Modifier.size(16.dp))
                            }
                        }

                        // Date Pill
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(editSubBg)
                                .border(1.dp, editBorder, CircleShape)
                                .clickable {
                                    AppHapticManager.playClick()
                                    showEditDatePicker = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(formatDate(editDay, editMonth, editYear), color = editSecTextColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }

                        // Time Pill
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(editSubBg)
                                .border(1.dp, editBorder, CircleShape)
                                .clickable {
                                    showEditTimePicker = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "%02d:%02d".format(editHour, editMinute),
                                color = editSecTextColor,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }

                        if (nextEditTarget != null) {
                            val isNextApplied = editDay == nextEditTarget.day && editMonth == nextEditTarget.month0Based && editYear == nextEditTarget.year
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isNextApplied) MinAccent.copy(alpha = 0.16f) else editSubBg)
                                    .border(1.dp, if (isNextApplied) MinAccent.copy(alpha = 0.4f) else editBorder, CircleShape)
                                    .clickable {
                                        AppHapticManager.playClick()
                                        editDay = nextEditTarget.day
                                        editMonth = nextEditTarget.month0Based
                                        editYear = nextEditTarget.year
                                        editHour = nextEditTarget.hour
                                        editMinute = nextEditTarget.minute
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    "К след. паре (${nextEditTarget.dateFormatted.take(5)})",
                                    color = if (isNextApplied) MinAccent else editSecTextColor,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    // Type of Lesson Selector (Все, ЛР, ЛК, ПЗ)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Тип:", color = editSecTextColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        listOf("" to "Обычная", "ЛР" to "ЛР", "ЛК" to "ЛК", "ПЗ" to "ПЗ").forEach { (typeVal, typeLabel) ->
                            val isSel = editLessonType == typeVal
                            val badgeColor = when (typeVal) {
                                "ЛР" -> Color(0xFF34C759)
                                "ЛК" -> Color(0xFF007AFF)
                                "ПЗ" -> Color(0xFFFF9500)
                                else -> MinAccent
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) badgeColor.copy(alpha = 0.18f) else editSubBg)
                                    .border(1.dp, if (isSel) badgeColor.copy(alpha = 0.6f) else editBorder, RoundedCornerShape(10.dp))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        editLessonType = typeVal
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = typeLabel,
                                    color = if (isSel) badgeColor else editSecTextColor,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = editSubjectExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Transparent)
                                .border(1.dp, editBorder, RoundedCornerShape(14.dp))
                                .padding(6.dp)
                        ) {
                            allSubjects.forEach { s ->
                                val isSel = s == editSubject
                                Text(
                                    s,
                                    color = if (isSel) MinAccent else editTextColor,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) MinAccent.copy(alpha = 0.12f) else Color.Transparent)
                                        .clickable {
                                            AppHapticManager.playClick()
                                            editSubject = s
                                            editSubjectExpanded = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Spacious Notion Text Editor Field
                    val customNoteInput = LocalAppInputColors.current
                    val resolvedNoteFieldBg = if (customNoteInput.containerColor != Color.Unspecified) customNoteInput.containerColor else editFieldBg
                    val resolvedNoteFieldText = if (customNoteInput.textColor != Color.Unspecified) customNoteInput.textColor else editTextColor
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        placeholder = { Text("Введите заметку...", color = resolvedNoteFieldText.copy(alpha = 0.55f)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 320.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = resolvedNoteFieldText,
                            unfocusedTextColor = resolvedNoteFieldText,
                            cursorColor = MinAccent,
                            focusedBorderColor = MinAccent,
                            unfocusedBorderColor = editBorder,
                            focusedContainerColor = resolvedNoteFieldBg,
                            unfocusedContainerColor = resolvedNoteFieldBg
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )

                    // Attachments Section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.foundation.layout.FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "Файлы и вложения (${editAttachments.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = editSecTextColor,
                                modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(editSubBg)
                                    .border(1.dp, editBorder, RoundedCornerShape(8.dp))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        editFilePickerLauncher.launch(arrayOf("*/*"))
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = MinAccent, modifier = Modifier.size(14.dp))
                                Text("+ Прикрепить", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MinAccent, maxLines = 1, softWrap = false)
                            }
                        }

                        if (editAttachments.isNotEmpty()) {
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                editAttachments.forEach { att ->
                                    NotionAttachmentChip(
                                        attachment = att,
                                        isDarkTheme = isDarkTheme,
                                        onDelete = {
                                            AppHapticManager.playClick()
                                            editAttachments = editAttachments.filter { it.id != att.id }
                                        },
                                        onClick = { openAttachmentFile(context, att) }
                                    )
                                }
                            }
                        }
                    }

                    // Toggles Row
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Pin Toggle Button
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (editIsPinned) Color(0xFFFF9500).copy(alpha = if (isDarkTheme) 0.18f else 0.14f) else editSubBg)
                                .border(1.dp, if (editIsPinned) Color(0xFFFF9500).copy(alpha = 0.45f) else editBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    AppHapticManager.playClick()
                                    editIsPinned = !editIsPinned
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    tint = if (editIsPinned) Color(0xFFFF9500) else editSecTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Закрепить",
                                    color = if (editIsPinned) Color(0xFFFF9500) else editTextColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        // Event / Reminder Toggle Button
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (editIsEvent) Color(0xFFFFB800).copy(alpha = if (isDarkTheme) 0.18f else 0.14f) else editSubBg)
                                .border(1.dp, if (editIsEvent) Color(0xFFFFB800).copy(alpha = 0.45f) else editBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    AppHapticManager.playClick()
                                    editIsEvent = !editIsEvent
                                    editReminderCustomMode = false
                                    showEditReminderModeOptions = false
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (editIsEvent) Icons.Outlined.NotificationsActive else Icons.Outlined.Notifications,
                                    contentDescription = null,
                                    tint = if (editIsEvent) Color(0xFFFFB800) else editSecTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Напомнить",
                                    color = if (editIsEvent) Color(0xFFFFB800) else editTextColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        if (editIsEvent) {
                            val editRemColor = if (editReminderCustomMode) MinAccent else Color(0xFFFFB800)
                            val editRemLabel = if (editReminderCustomMode) {
                                "%02d.%02d %02d:%02d".format(editCustomReminderDay, editCustomReminderMonth + 1, editCustomReminderHour, editCustomReminderMinute)
                            } else {
                                "По настройкам"
                            }
                            Box(
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(editRemColor.copy(alpha = if (isDarkTheme) 0.18f else 0.14f))
                                    .border(1.dp, editRemColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        showEditReminderModeOptions = !showEditReminderModeOptions
                                    }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (showEditReminderModeOptions) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = editRemColor,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        editRemLabel,
                                        color = editRemColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    NoteReminderModePanel(
                        visible = editIsEvent && showEditReminderModeOptions,
                        isCustomMode = editReminderCustomMode,
                        customDay = editCustomReminderDay,
                        customMonth0 = editCustomReminderMonth,
                        customYear = editCustomReminderYear,
                        customHour = editCustomReminderHour,
                        customMinute = editCustomReminderMinute,
                        chipBg = editSubBg,
                        textC = editTextColor,
                        secC = editSecTextColor,
                        eventColor = Color(0xFFFFB800),
                        accentColor = MinAccent,
                        onSelectSettings = {
                            editReminderCustomMode = false
                            showEditReminderModeOptions = false
                        },
                        onSelectCustom = {
                            if (!editReminderCustomMode) {
                                editCustomReminderDay = editDay
                                editCustomReminderMonth = editMonth
                                editCustomReminderYear = editYear
                                editCustomReminderHour = editHour
                                editCustomReminderMinute = editMinute
                            }
                            showEditReminderModeOptions = false
                            showEditCustomReminderDatePicker = true
                        }
                    )

                    // Action Buttons Row (Delete & Save styled as matching pill)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                AppHapticManager.playClick()
                                GoogleCalendarSync.deleteEvent(context, editingNote.calendarEventId)
                                saveNotes(notes.filter { it.id != editingNote.id })
                                noteToEdit = null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDarkTheme) Color(0xFFFF3B30).copy(alpha = 0.15f) else Color(0xFFFF3B30).copy(alpha = 0.10f),
                                contentColor = Color(0xFFFF3B30)
                            )
                        ) {
                            AutoResizedText("Удалить", fontWeight = FontWeight.Bold, minFontSize = 11.sp)
                        }

                        // Save button matching Event button aesthetic
                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MinAccent.copy(alpha = if (isDarkTheme) 0.20f else 0.15f))
                                .border(1.dp, MinAccent.copy(alpha = if (isDarkTheme) 0.50f else 0.40f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .clickable {
                                    if (editText.isNotBlank() || editAttachments.isNotEmpty()) {
                                        AppHapticManager.playClick()
                                        
                                        var newCalEventId = editingNote.calendarEventId
                                        val day = editDay
                                        val month = editMonth
                                        val year = editYear
                                        val newDateStr = formatDate(day, month, year)

                                        val editCustomTriggerMillis = if (editIsEvent && editReminderCustomMode) {
                                            java.util.Calendar.getInstance().apply {
                                                set(editCustomReminderYear, editCustomReminderMonth, editCustomReminderDay, editCustomReminderHour, editCustomReminderMinute, 0)
                                                set(java.util.Calendar.MILLISECOND, 0)
                                            }.timeInMillis
                                        } else {
                                            null
                                        }
                                        val draftUpdated = editingNote.copy(
                                            text = editText,
                                            subject = editSubject,
                                            date = newDateStr,
                                            isEvent = editIsEvent,
                                            isPinned = editIsPinned,
                                            lessonType = editLessonType,
                                            time = "%02d:%02d".format(editHour, editMinute),
                                            attachments = editAttachments,
                                            calendarEventId = newCalEventId,
                                            reminderAtMillis = editCustomTriggerMillis
                                        )
                                        val syncedId = GoogleCalendarSync.syncEvent(context, draftUpdated, day, month, year)
                                        if (syncedId != null) newCalEventId = syncedId
                                        val updated = draftUpdated.copy(calendarEventId = newCalEventId)
                                        saveNotes(notes.map { if (it.id == updated.id) updated else it })
                                        if (editIsEvent) {
                                            scheduleAlarm(
                                                context = context,
                                                note = updated,
                                                d = day,
                                                m = month,
                                                y = year,
                                                hour = editHour,
                                                minute = editMinute,
                                                exactTriggerTimeMillis = editCustomTriggerMillis
                                            )
                                        }
                                        noteToEdit = null
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = "Сохранить", tint = MinAccent, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }

        if (showEditDatePicker) {
            IosDatePickerDialog(
                initialDay = editDay,
                initialMonth = editMonth + 1,
                initialYear = editYear,
                highlightedDates = highlightedDates,
                onDismiss = { showEditDatePicker = false },
                onDateSelected = { d, m, y ->
                    editDay = d
                    editMonth = m - 1
                    editYear = y
                },
                MinTextPrimary = MinTextPrimary,
                MinTextSecondary = MinTextSecondary,
                MinCardBg = MinCardBg,
                MinAccent = MinAccent,
                MinBg = MinBg
            )
        }

        if (showEditTimePicker) {
            IosTimePickerDialog(
                initialHour = editHour,
                initialMinute = editMinute,
                onDismiss = { showEditTimePicker = false },
                onTimeSelected = { h, m ->
                    editHour = h
                    editMinute = m
                },
                MinTextPrimary = MinTextPrimary,
                MinTextSecondary = MinTextSecondary,
                MinCardBg = MinCardBg,
                MinAccent = MinAccent
            )
        }

        if (showEditCustomReminderDatePicker) {
            IosDatePickerDialog(
                initialDay = editCustomReminderDay,
                initialMonth = editCustomReminderMonth + 1,
                initialYear = editCustomReminderYear,
                highlightedDates = highlightedDates,
                onDismiss = { showEditCustomReminderDatePicker = false },
                onDateSelected = { d, m, y ->
                    editCustomReminderDay = d
                    editCustomReminderMonth = m - 1
                    editCustomReminderYear = y
                    editReminderCustomMode = true
                    showEditCustomReminderTimePicker = true
                },
                MinTextPrimary = MinTextPrimary,
                MinTextSecondary = MinTextSecondary,
                MinCardBg = MinCardBg,
                MinAccent = MinAccent,
                MinBg = MinBg
            )
        }

        if (showEditCustomReminderTimePicker) {
            IosTimePickerDialog(
                initialHour = editCustomReminderHour,
                initialMinute = editCustomReminderMinute,
                onDismiss = { showEditCustomReminderTimePicker = false },
                onTimeSelected = { h, m ->
                    editCustomReminderHour = h
                    editCustomReminderMinute = m
                    editReminderCustomMode = true
                },
                MinTextPrimary = MinTextPrimary,
                MinTextSecondary = MinTextSecondary,
                MinCardBg = MinCardBg,
                MinAccent = MinAccent
            )
        }
    }

    val styleType = LocalStyleType.current
    var newNoteText by remember { mutableStateOf("") }
    var newNoteSubject by remember { mutableStateOf("Общее") }
    var newNoteLessonType by remember { mutableStateOf("") }
    var newNoteIsEvent by remember { mutableStateOf(false) }
    var newNoteIsPinned by remember { mutableStateOf(false) }
    var newSubjectExpanded by remember { mutableStateOf(false) }
    var newCalendarExpanded by remember { mutableStateOf(false) }
    var newReminderCustomMode by remember { mutableStateOf(false) }
    var showReminderModeOptions by remember { mutableStateOf(false) }
    var showCustomReminderDatePicker by remember { mutableStateOf(false) }
    var showCustomReminderTimePicker by remember { mutableStateOf(false) }
    var customReminderDay by remember { mutableIntStateOf(todayCal.get(java.util.Calendar.DAY_OF_MONTH)) }
    var customReminderMonth by remember { mutableIntStateOf(todayCal.get(java.util.Calendar.MONTH)) }
    var customReminderYear by remember { mutableIntStateOf(todayCal.get(java.util.Calendar.YEAR)) }
    var customReminderHour by remember { mutableIntStateOf(todayCal.get(java.util.Calendar.HOUR_OF_DAY)) }
    var customReminderMinute by remember { mutableIntStateOf(todayCal.get(java.util.Calendar.MINUTE)) }

    // Helper lambda for rendering a single modern Apple Note Card
    val renderNoteCard = @Composable { note: Note, isCompact: Boolean ->
        val (noteTitle, noteBody) = remember(note.text, note.subject) {
            extractSmartNoteTitle(note.text, note.subject)
        }
        val noteAttachments = note.attachments ?: emptyList()
        val labelColor = MinTextPrimary
        val dotColor = when {
            note.isEvent -> Color(0xFFFFB800)
            note.isPinned -> Color(0xFFFF9500)
            else -> MinAccent
        }
        val cardBg = MinCardBg

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardBg)
                .combinedClickable(
                    onClick = { AppHapticManager.playClick(); noteToEdit = note },
                    onLongClick = { AppHapticManager.playClick(); noteToDelete = note }
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                    Text(
                        text = note.subject,
                        color = MinTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                val inferredType = inferNoteLessonType(note)
                if (inferredType.isNotBlank()) {
                    val badgeColor = when (inferredType) {
                        "ЛР" -> Color(0xFF34C759)
                        "ЛК" -> Color(0xFF007AFF)
                        "ПЗ" -> Color(0xFFFF9500)
                        else -> MinAccent
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(badgeColor.copy(alpha = 0.16f))
                            .border(0.5.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = inferredType,
                            color = badgeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = if (note.time != null) "${note.date} ${note.time}" else note.date,
                    color = MinTextSecondary.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    maxLines = 1
                )
                if (note.isPinned || note.isEvent || noteAttachments.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (note.isPinned) Icon(Icons.Outlined.PushPin, null, tint = Color(0xFFFF9500), modifier = Modifier.size(14.dp))
                        if (note.isEvent) Icon(Icons.Outlined.NotificationsActive, null, tint = Color(0xFFFFB800), modifier = Modifier.size(14.dp))
                        if (noteAttachments.isNotEmpty()) {
                            Icon(Icons.Outlined.AttachFile, null, tint = MinTextSecondary, modifier = Modifier.size(14.dp))
                            Text("${noteAttachments.size}", color = MinTextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
            Text(
                text = noteTitle,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = labelColor,
                maxLines = if (isCompact) 2 else 3,
                lineHeight = 1.32.em
            )
            if (noteBody.isNotBlank()) {
                Text(
                    text = noteBody,
                    fontSize = 14.sp,
                    color = MinTextSecondary,
                    maxLines = if (isCompact) 3 else 2,
                    lineHeight = 1.32.em
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ApplePullToRefreshContainer(
            isRefreshing = isNotesRefreshing,
            onRefresh = {
                if (!isNotesRefreshing) {
                    isNotesRefreshing = true
                    runCalendarSyncAndRestore(showFeedbackToast = false)
                    notesRefreshTrigger++
                }
            },
            accentColor = MinAccent,
            indicatorColor = MinTextPrimary,
            canScrollBackward = { notesListState.canScrollBackward }
        ) { pullOffsetDp ->
            LazyColumn(
                state = notesListState,
                modifier = Modifier
                    .fillMaxSize()
                    .offset(y = pullOffsetDp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 36.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // Header with Title & View Mode Toggle
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        AutoResizedText("Заметки", fontSize = 32.sp, minFontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
                        val notesCountStr = "${filteredNotes.size} ${if (filteredNotes.size % 10 == 1 && filteredNotes.size % 100 != 11) "заметка" else if (filteredNotes.size % 10 in 2..4 && filteredNotes.size % 100 !in 12..14) "заметки" else "заметок"}"
                        val eventsCount = notes.count { it.isEvent }
                        Text(
                            if (eventsCount > 0) "$notesCountStr • $eventsCount ${if (eventsCount == 1) "событие" else if (eventsCount in 2..4) "события" else "событий"}" else notesCountStr,
                            fontSize = 14.sp,
                            color = MinTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Restore & Sync Notes with Google Calendar
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MinCardBg)
                                .border(1.dp, if (isCalendarRestoring) MinAccent else MinBorder, CircleShape)
                                .clickable(enabled = !isCalendarRestoring) {
                                    AppHapticManager.playClick()
                                    val hasRead = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (!hasRead) {
                                        pendingManualCalendarRestore = true
                                        calendarPermissionLauncher.launch(arrayOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.WRITE_CALENDAR))
                                    } else {
                                        runCalendarSyncAndRestore(showFeedbackToast = true)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCalendarRestoring) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MinAccent,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Outlined.EventRepeat,
                                    contentDescription = "Восстановить заметки из календаря",
                                    tint = MinTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Grid / List View Toggle Button
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MinCardBg)
                                .border(1.dp, MinBorder, CircleShape)
                                .clickable {
                                    AppHapticManager.playClick()
                                    val nextGrid = !isGridMode
                                    isGridMode = nextGrid
                                    prefs.edit().putBoolean("notes_grid_mode", nextGrid).apply()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isGridMode) Icons.Outlined.GridView else Icons.Outlined.ViewAgenda,
                                contentDescription = "Вид",
                                tint = if (isGridMode) MinAccent else MinTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Apple Search Bar
            item {
                AppleSearchInput(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Поиск",
                    isDarkTheme = isDarkTheme,
                    inputBg = MinCardBg,
                    inputBorder = MinBorder,
                    inputTextColor = MinTextPrimary,
                    inputIconColor = MinTextSecondary,
                    cursorColor = MinAccent
                )
            }

            // Subject Dropdown Selector (replaces horizontal carousel)
            item {
                val selectedLabel = when (selectedSubject) {
                    "Все" -> "Все предметы (${notes.size})"
                    "Закрепленные" -> "Закрепленные (${notes.count { it.isPinned }})"
                    "События" -> "События (${notes.count { it.isEvent }})"
                    else -> selectedSubject
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MinCardBg)
                            .border(1.dp, if (subjectDropdownExpanded) MinAccent.copy(alpha = 0.5f) else MinBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                AppHapticManager.playClick()
                                subjectDropdownExpanded = !subjectDropdownExpanded
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "Предмет:",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MinTextSecondary
                            )
                            Text(
                                selectedLabel,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedSubject == "Все") MinTextPrimary else MinAccent,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (subjectDropdownExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Выбрать предмет",
                            tint = if (subjectDropdownExpanded) MinAccent else MinTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(visible = subjectDropdownExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MinCardBg)
                                .border(1.dp, MinBorder, RoundedCornerShape(14.dp))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            subjects.forEach { subject ->
                                val itemLabel = when (subject) {
                                    "Все" -> "Все предметы (${notes.size})"
                                    "Закрепленные" -> "Закрепленные (${notes.count { it.isPinned }})"
                                    "События" -> "События (${notes.count { it.isEvent }})"
                                    else -> subject
                                }
                                val isSelected = selectedSubject == subject
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) MinAccent.copy(alpha = 0.14f) else Color.Transparent)
                                        .clickable {
                                            AppHapticManager.playClick()
                                            selectedSubject = subject
                                            subjectDropdownExpanded = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        itemLabel,
                                        fontSize = 15.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) MinAccent else MinTextPrimary
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = MinAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Lesson Type Filter Segment (Все, ЛР, ЛК, ПЗ)
            item {
                val useHorizontalScroll = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.30f
                Row(
                    modifier = if (useHorizontalScroll) {
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lessonTypes = listOf("Все", "ЛР", "ЛК", "ПЗ")
                    lessonTypes.forEach { typeOption ->
                        val isSel = selectedLessonTypeFilter == typeOption
                        val activeColor = when (typeOption) {
                            "ЛР" -> Color(0xFF34C759)
                            "ЛК" -> Color(0xFF007AFF)
                            "ПЗ" -> Color(0xFFFF9500)
                            else -> MinAccent
                        }
                        val count = if (typeOption == "Все") {
                            notes.size
                        } else {
                            notes.count { inferNoteLessonType(it) == typeOption }
                        }

                        Box(
                            modifier = (if (useHorizontalScroll) {
                                Modifier.widthIn(min = 72.dp)
                            } else {
                                Modifier.weight(1f)
                            })
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) activeColor.copy(alpha = if (isDarkTheme) 0.22f else 0.16f) else MinCardBg)
                                .border(1.dp, if (isSel) activeColor.copy(alpha = 0.6f) else MinBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    AppHapticManager.playClick()
                                    selectedLessonTypeFilter = typeOption
                                }
                                .padding(horizontal = if (useHorizontalScroll) 14.dp else 6.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AutoResizedText(
                                text = if (count > 0 && typeOption != "Все") "$typeOption ($count)" else typeOption,
                                fontSize = 13.sp,
                                minFontSize = 9.5.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSel) activeColor else MinTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Notes Content / Empty State
            if (filteredNotes.isEmpty()) {
                item {
                    AppleNotesEmptyState(
                        isSearch = searchQuery.isNotBlank(),
                        isDarkTheme = isDarkTheme,
                        MinTextPrimary = MinTextPrimary,
                        MinTextSecondary = MinTextSecondary
                    )
                }
            } else {
                // 1. PINNED NOTES SECTION
                if (pinnedNotes.isNotEmpty()) {
                    item {
                        Text(
                            "Закреплённые",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MinTextSecondary
                        )
                    }

                    if (isGridMode) {
                        val chunks = pinnedNotes.chunked(2)
                        items(chunks.size) { chunkIdx ->
                            val pair = chunks[chunkIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    renderNoteCard(pair[0], true)
                                }
                                if (pair.size > 1) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        renderNoteCard(pair[1], true)
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(pinnedNotes, key = { it.id }) { note ->
                            renderNoteCard(note, false)
                        }
                    }
                }

                // 2. REGULAR NOTES SECTION
                if (regularNotes.isNotEmpty()) {
                    if (pinnedNotes.isNotEmpty()) {
                        item {
                            Text(
                                "Заметки",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MinTextSecondary
                            )
                        }
                    }

                    if (isGridMode) {
                        val chunks = regularNotes.chunked(2)
                        items(chunks.size) { chunkIdx ->
                            val pair = chunks[chunkIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    renderNoteCard(pair[0], true)
                                }
                                if (pair.size > 1) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        renderNoteCard(pair[1], true)
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(regularNotes, key = { it.id }) { note ->
                            renderNoteCard(note, false)
                        }
                    }
                }
            }
        }
        }

        // Floating Action Button (Material Kit 3 Expressive vs Classic)
        val isM3Fab = LocalMaterialKit3Enabled.current
        val fabInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val fabPressed by fabInteraction.collectIsPressedAsState()
        val fabCorner by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (!isM3Fab) 28.dp else if (fabPressed) 28.dp else 18.dp,
            animationSpec = spring(dampingRatio = 0.66f, stiffness = 580f),
            label = "notesFabCorner"
        )
        val fabScale by animateFloatAsState(
            targetValue = if (isM3Fab && fabPressed) 0.94f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
            label = "notesFabScale"
        )
        val notesFabFg = if (isM3Fab) {
            if (MinAccent.luminance() > 0.56f) Color(0xFF151820) else Color.White
        } else MinCardBg
        FloatingActionButton(
            onClick = {
                AppHapticManager.playClick()
                newNoteText = ""
                pendingAttachments = emptyList()
                newNoteIsEvent = false
                newNoteIsPinned = false
                newReminderCustomMode = false
                showReminderModeOptions = false
                newNoteLessonType = if (selectedLessonTypeFilter != "Все") selectedLessonTypeFilter else ""
                newNoteSubject = if (selectedSubject != "Все" && selectedSubject != "Закрепленные" && selectedSubject != "События") selectedSubject else "Общее"
                val nextTarget = findNextLessonForSubject(context, selectedGroup, newNoteSubject)
                if (nextTarget != null) {
                    selectedDay = nextTarget.day
                    selectedMonth = nextTarget.month0Based
                    selectedYear = nextTarget.year
                    selectedHour = nextTarget.hour
                    selectedMinute = nextTarget.minute
                } else {
                    val nowCal = java.util.Calendar.getInstance()
                    selectedDay = nowCal.get(java.util.Calendar.DAY_OF_MONTH)
                    selectedMonth = nowCal.get(java.util.Calendar.MONTH)
                    selectedYear = nowCal.get(java.util.Calendar.YEAR)
                    selectedHour = nowCal.get(java.util.Calendar.HOUR_OF_DAY)
                    selectedMinute = nowCal.get(java.util.Calendar.MINUTE)
                }
                customReminderDay = selectedDay
                customReminderMonth = selectedMonth
                customReminderYear = selectedYear
                customReminderHour = selectedHour
                customReminderMinute = selectedMinute
                showNewNoteDialog = true
            },
            interactionSource = fabInteraction,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 28.dp, end = 20.dp)
                .scale(fabScale)
                .size(58.dp),
            shape = RoundedCornerShape(fabCorner),
            containerColor = MinAccent,
            contentColor = notesFabFg,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp, pressedElevation = 3.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "Создать заметку",
                modifier = Modifier.size(28.dp)
            )
        }
    }

    // Bottom sheet for creating a new note
    if (showNewNoteDialog) {
        val sheetBg = MinCardBg
        val chipBg = MinTextPrimary.copy(alpha = 0.08f)
        val textC = MinTextPrimary
        val secC = MinTextSecondary
        val pinColor = Color(0xFFFF9500)
        val eventColor = Color(0xFFFFB800)

        val saveNewNote: () -> Unit = {
            if (newNoteText.isNotBlank() || pendingAttachments.isNotEmpty()) {
                AppHapticManager.playClick()
                val resolvedType = if (newNoteLessonType.isNotBlank()) {
                    newNoteLessonType
                } else {
                    val txt = newNoteText.uppercase()
                    when {
                        txt.contains("ЛР") || txt.contains("ЛАБ") || txt.contains("ЛАБОРАТОР") -> "ЛР"
                        txt.contains("ПЗ") || txt.contains("ПРАКТ") || txt.contains("СЕМИНАР") -> "ПЗ"
                        txt.contains("ЛК") || txt.contains("ЛЕКЦ") -> "ЛК"
                        else -> ""
                    }
                }
                val customTriggerMillis = if (newNoteIsEvent && newReminderCustomMode) {
                    java.util.Calendar.getInstance().apply {
                        set(customReminderYear, customReminderMonth, customReminderDay, customReminderHour, customReminderMinute, 0)
                        set(java.util.Calendar.MILLISECOND, 0)
                    }.timeInMillis
                } else {
                    null
                }
                val draftNote = Note(
                    subject = newNoteSubject,
                    text = newNoteText,
                    date = formatDate(selectedDay, selectedMonth, selectedYear),
                    time = "%02d:%02d".format(selectedHour, selectedMinute),
                    isEvent = newNoteIsEvent,
                    isPinned = newNoteIsPinned,
                    lessonType = resolvedType,
                    attachments = pendingAttachments,
                    reminderAtMillis = customTriggerMillis
                )
                val calId = GoogleCalendarSync.syncEvent(context, draftNote, selectedDay, selectedMonth, selectedYear)
                val note = draftNote.copy(calendarEventId = calId)
                saveNotes(notes + note)
                if (newNoteIsEvent) {
                    scheduleAlarm(
                        context = context,
                        note = note,
                        d = selectedDay,
                        m = selectedMonth,
                        y = selectedYear,
                        hour = selectedHour,
                        minute = selectedMinute,
                        exactTriggerTimeMillis = customTriggerMillis
                    )
                }
                newNoteText = ""
                pendingAttachments = emptyList()
                newReminderCustomMode = false
                showReminderModeOptions = false
                showNewNoteDialog = false
            }
        }

        val sheetChip = @Composable { label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, active: Boolean, tint: Color, onClick: () -> Unit ->
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) tint.copy(alpha = 0.16f) else chipBg)
                    .clickable { AppHapticManager.playClick(); onClick() }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (icon != null) Icon(icon, null, tint = if (active) tint else secC, modifier = Modifier.size(16.dp))
                Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (active) tint else textC, maxLines = 1)
            }
        }

        Dialog(
            onDismissRequest = { showNewNoteDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            val noteDialogView = androidx.compose.ui.platform.LocalView.current
            androidx.compose.runtime.SideEffect {
                val w = (noteDialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
                if (w != null) applyEdgeToEdgeWindow(w)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { showNewNoteDialog = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(sheetBg)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) { }
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(top = 10.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(secC.copy(alpha = 0.35f))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Отмена",
                            fontSize = 16.sp,
                            color = secC,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.clickable { showNewNoteDialog = false }.padding(vertical = 6.dp)
                        )
                        Text(
                            "Новая заметка",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textC,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        Text(
                            "Готово",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (newNoteText.isNotBlank() || pendingAttachments.isNotEmpty()) MinAccent else secC.copy(alpha = 0.5f),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.clickable { saveNewNote() }.padding(vertical = 6.dp)
                        )
                    }

                    androidx.compose.foundation.text.BasicTextField(
                        value = newNoteText,
                        onValueChange = { newNoteText = it },
                        textStyle = androidx.compose.ui.text.TextStyle(color = textC, fontSize = 18.sp, lineHeight = 1.4.em),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(MinAccent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp, max = 240.dp),
                        decorationBox = { inner ->
                            Box {
                                if (newNoteText.isEmpty()) {
                                    Text("Заметка", fontSize = 18.sp, color = secC.copy(alpha = 0.7f))
                                }
                                inner()
                            }
                        }
                    )

                    val nextNewTarget = remember(newNoteSubject, selectedGroup) {
                        findNextLessonForSubject(context, selectedGroup, newNoteSubject)
                    }
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sheetChip(
                            newNoteSubject,
                            if (newSubjectExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            true,
                            MinAccent
                        ) {
                            newSubjectExpanded = !newSubjectExpanded
                        }
                        sheetChip("%02d.%02d.%04d".format(selectedDay, selectedMonth + 1, selectedYear), Icons.Outlined.CalendarToday, false, MinAccent) {
                            showNewNoteDatePicker = true
                        }
                        sheetChip("%02d:%02d".format(selectedHour, selectedMinute), Icons.Outlined.AccessTime, false, MinAccent) {
                            showNewNoteTimePicker = true
                        }
                        if (nextNewTarget != null) {
                            val isNextApplied = selectedDay == nextNewTarget.day && selectedMonth == nextNewTarget.month0Based && selectedYear == nextNewTarget.year
                            sheetChip(
                                "К след. паре (${nextNewTarget.dateFormatted.take(5)})",
                                Icons.Outlined.EventAvailable,
                                isNextApplied,
                                MinAccent
                            ) {
                                selectedDay = nextNewTarget.day
                                selectedMonth = nextNewTarget.month0Based
                                selectedYear = nextNewTarget.year
                                selectedHour = nextNewTarget.hour
                                selectedMinute = nextNewTarget.minute
                                viewMonth = nextNewTarget.month0Based
                                viewYear = nextNewTarget.year
                            }
                        }
                    }

                    // Lesson type chips (ЛР, ЛК, ПЗ) for new note
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Тип:", color = secC, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        listOf("" to "Обычная", "ЛР" to "ЛР", "ЛК" to "ЛК", "ПЗ" to "ПЗ").forEach { (typeVal, typeLabel) ->
                            val isSel = newNoteLessonType == typeVal
                            val badgeColor = when (typeVal) {
                                "ЛР" -> Color(0xFF34C759)
                                "ЛК" -> Color(0xFF007AFF)
                                "ПЗ" -> Color(0xFFFF9500)
                                else -> MinAccent
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) badgeColor.copy(alpha = 0.18f) else chipBg)
                                    .border(1.dp, if (isSel) badgeColor.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        newNoteLessonType = typeVal
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = typeLabel,
                                    color = if (isSel) badgeColor else secC,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = newSubjectExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(chipBg)
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            allSubjects.forEach { s ->
                                val isSel = s == newNoteSubject
                                Text(
                                    s,
                                    color = if (isSel) MinAccent else textC,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 15.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSel) MinAccent.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable {
                                            AppHapticManager.playClick()
                                            newNoteSubject = s
                                            newSubjectExpanded = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sheetChip("Закрепить", Icons.Outlined.PushPin, newNoteIsPinned, pinColor) { newNoteIsPinned = !newNoteIsPinned }
                        sheetChip("Напомнить", if (newNoteIsEvent) Icons.Outlined.NotificationsActive else Icons.Outlined.Notifications, newNoteIsEvent, eventColor) {
                            newNoteIsEvent = !newNoteIsEvent
                            newReminderCustomMode = false
                            showReminderModeOptions = false
                        }
                        if (newNoteIsEvent) {
                            val reminderChipLabel = if (newReminderCustomMode) {
                                "%02d.%02d %02d:%02d".format(customReminderDay, customReminderMonth + 1, customReminderHour, customReminderMinute)
                            } else {
                                "По настройкам"
                            }
                            sheetChip(
                                reminderChipLabel,
                                if (showReminderModeOptions) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.Schedule,
                                true,
                                if (newReminderCustomMode) MinAccent else eventColor
                            ) {
                                showReminderModeOptions = !showReminderModeOptions
                            }
                        }
                        sheetChip(if (pendingAttachments.isEmpty()) "Файл" else "Файлы (${pendingAttachments.size})", Icons.Outlined.AttachFile, pendingAttachments.isNotEmpty(), MinAccent) {
                            newFilePickerLauncher.launch(arrayOf("*/*"))
                        }
                    }

                    NoteReminderModePanel(
                        visible = newNoteIsEvent && showReminderModeOptions,
                        isCustomMode = newReminderCustomMode,
                        customDay = customReminderDay,
                        customMonth0 = customReminderMonth,
                        customYear = customReminderYear,
                        customHour = customReminderHour,
                        customMinute = customReminderMinute,
                        chipBg = chipBg,
                        textC = textC,
                        secC = secC,
                        eventColor = eventColor,
                        accentColor = MinAccent,
                        onSelectSettings = {
                            newReminderCustomMode = false
                            showReminderModeOptions = false
                        },
                        onSelectCustom = {
                            if (!newReminderCustomMode) {
                                customReminderDay = selectedDay
                                customReminderMonth = selectedMonth
                                customReminderYear = selectedYear
                                customReminderHour = selectedHour
                                customReminderMinute = selectedMinute
                            }
                            showReminderModeOptions = false
                            showCustomReminderDatePicker = true
                        }
                    )

                    if (pendingAttachments.isNotEmpty()) {
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pendingAttachments.forEach { att ->
                                NotionAttachmentChip(
                                    attachment = att,
                                    isDarkTheme = isDarkTheme,
                                    onDelete = {
                                        AppHapticManager.playClick()
                                        pendingAttachments = pendingAttachments.filter { it.id != att.id }
                                    },
                                    onClick = { openAttachmentFile(context, att) }
                                )
                            }
                        }
                    }

                    val canSave = newNoteText.isNotBlank() || pendingAttachments.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (canSave) MinAccent else chipBg)
                            .clickable(enabled = canSave) { saveNewNote() }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Сохранить", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (canSave) MinCardBg else secC)
                    }
                }
            }
        }
    }

    if (showNewNoteDatePicker) {
        IosDatePickerDialog(
            initialDay = selectedDay,
            initialMonth = selectedMonth + 1,
            initialYear = selectedYear,
            highlightedDates = highlightedDates,
            onDismiss = { showNewNoteDatePicker = false },
            onDateSelected = { d, m, y ->
                selectedDay = d
                selectedMonth = m - 1
                selectedYear = y
                viewMonth = m - 1
                viewYear = y
            },
            MinTextPrimary = MinTextPrimary,
            MinTextSecondary = MinTextSecondary,
            MinCardBg = MinCardBg,
            MinAccent = MinAccent,
            MinBg = MinBg
        )
    }

    if (showNewNoteTimePicker) {
        IosTimePickerDialog(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            onDismiss = { showNewNoteTimePicker = false },
            onTimeSelected = { h, m ->
                selectedHour = h
                selectedMinute = m
            },
            MinTextPrimary = MinTextPrimary,
            MinTextSecondary = MinTextSecondary,
            MinCardBg = MinCardBg,
            MinAccent = MinAccent
        )
    }

    if (showCustomReminderDatePicker) {
        IosDatePickerDialog(
            initialDay = customReminderDay,
            initialMonth = customReminderMonth + 1,
            initialYear = customReminderYear,
            highlightedDates = highlightedDates,
            onDismiss = { showCustomReminderDatePicker = false },
            onDateSelected = { d, m, y ->
                customReminderDay = d
                customReminderMonth = m - 1
                customReminderYear = y
                newReminderCustomMode = true
                showCustomReminderTimePicker = true
            },
            MinTextPrimary = MinTextPrimary,
            MinTextSecondary = MinTextSecondary,
            MinCardBg = MinCardBg,
            MinAccent = MinAccent,
            MinBg = MinBg
        )
    }

    if (showCustomReminderTimePicker) {
        IosTimePickerDialog(
            initialHour = customReminderHour,
            initialMinute = customReminderMinute,
            onDismiss = { showCustomReminderTimePicker = false },
            onTimeSelected = { h, m ->
                customReminderHour = h
                customReminderMinute = m
                newReminderCustomMode = true
            },
            MinTextPrimary = MinTextPrimary,
            MinTextSecondary = MinTextSecondary,
            MinCardBg = MinCardBg,
            MinAccent = MinAccent
        )
    }
}

@Composable
fun AppleNotesEmptyState(
    isSearch: Boolean,
    isDarkTheme: Boolean,
    MinTextPrimary: Color,
    MinTextSecondary: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MinTextPrimary.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isSearch) Icons.Outlined.SearchOff else Icons.Outlined.EditNote,
                contentDescription = null,
                tint = MinTextSecondary.copy(alpha = 0.6f),
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (isSearch) "Ничего не найдено" else "Нет заметок",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MinTextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isSearch) "Попробуйте изменить поисковый запрос" else "Нажмите «+», чтобы создать первую заметку",
            fontSize = 14.sp,
            color = MinTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun MinNotesCalendar(
    viewMonth: Int, viewYear: Int,
    selectedDay: Int, selectedMonth: Int, selectedYear: Int,
    highlightedDates: Set<String>,
    minDateCalendar: java.util.Calendar? = null,
    maxDateCalendar: java.util.Calendar? = null,
    MinTextPrimary: Color, MinTextSecondary: Color,
    MinBorder: Color, MinAccent: Color, MinBg: Color,
    onDaySelected: (Int, Int, Int) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val monthNames = listOf("Январь","Февраль","Март","Апрель","Май","Июнь","Июль","Август","Сентябрь","Октябрь","Ноябрь","Декабрь")
    val dayNames = listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")
    val cal = remember(viewYear, viewMonth) { java.util.Calendar.getInstance().apply { set(viewYear, viewMonth, 1) } }
    val firstDayOfWeek = (cal.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
    val daysInMonth = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, MinBorder, RoundedCornerShape(16.dp)).padding(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(32.dp).clip(CircleShape).clickable {
                AppHapticManager.playClick()
                onPrevMonth()
            }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.KeyboardArrowLeft, contentDescription = null, tint = MinTextPrimary, modifier = Modifier.size(20.dp))
            }
            Text("${monthNames[viewMonth]} $viewYear", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary, style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple))
            Box(modifier = Modifier.size(32.dp).clip(CircleShape).clickable {
                AppHapticManager.playClick()
                onNextMonth()
            }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.KeyboardArrowRight, contentDescription = null, tint = MinTextPrimary, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            dayNames.forEach { day ->
                Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 16.sp, color = MinTextSecondary, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        val rows = (firstDayOfWeek + daysInMonth + 6) / 7
        val todayCal = remember { java.util.Calendar.getInstance() }
        val curDay = todayCal.get(java.util.Calendar.DAY_OF_MONTH)
        val curMonth = todayCal.get(java.util.Calendar.MONTH)
        val curYear = todayCal.get(java.util.Calendar.YEAR)

        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val dayNum = row * 7 + col - firstDayOfWeek + 1
                    val inMonth = dayNum in 1..daysInMonth
                    val isWithinMin = !inMonth || minDateCalendar == null || {
                        val c = java.util.Calendar.getInstance().apply { set(viewYear, viewMonth, dayNum, 0, 0, 0); set(java.util.Calendar.MILLISECOND, 0) }
                        val minC = (minDateCalendar.clone() as java.util.Calendar).apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }
                        c.timeInMillis >= minC.timeInMillis
                    }()
                    val isWithinMax = !inMonth || maxDateCalendar == null || {
                        val c = java.util.Calendar.getInstance().apply { set(viewYear, viewMonth, dayNum, 23, 59, 59); set(java.util.Calendar.MILLISECOND, 999) }
                        val maxC = (maxDateCalendar.clone() as java.util.Calendar).apply { set(java.util.Calendar.HOUR_OF_DAY, 23); set(java.util.Calendar.MINUTE, 59); set(java.util.Calendar.SECOND, 59); set(java.util.Calendar.MILLISECOND, 999) }
                        c.timeInMillis <= maxC.timeInMillis
                    }()
                    val isValid = inMonth && isWithinMin && isWithinMax
                    val dateStr = if (inMonth) "%02d.%02d.%04d".format(dayNum, viewMonth + 1, viewYear) else ""
                    val isHighlighted = isValid && highlightedDates.contains(dateStr)
                    val isSelected = isValid && dayNum == selectedDay && viewMonth == selectedMonth && viewYear == selectedYear
                    val isToday = inMonth && dayNum == curDay && viewMonth == curMonth && viewYear == curYear

                    val cellBg = when {
                        isSelected -> MinAccent
                        isHighlighted -> MinAccent.copy(alpha = 0.15f)
                        else -> Color.Transparent
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f).aspectRatio(1f).padding(2.dp).clip(CircleShape)
                            .background(cellBg)
                            .then(if (isValid) Modifier.clickable { onDaySelected(dayNum, viewMonth, viewYear) } else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (inMonth) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(
                                    dayNum.toString(),
                                    fontSize = 16.sp,
                                    fontWeight = if (isSelected || isHighlighted || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) MinBg else if (isValid) MinTextPrimary else MinTextSecondary.copy(alpha = 0.3f)
                                )
                                if (isToday) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) MinBg else if (isValid) MinAccent else MinTextSecondary.copy(alpha = 0.3f))
                                    )
                                } else if (isHighlighted && !isSelected) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(modifier = Modifier.size(3.dp).clip(CircleShape).background(MinAccent))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

