package com.example.schedule

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertLink
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.TableChart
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class SubjectMaterialType(val id: String) {
    LINK("link"),
    FILE("file");

    companion object {
        fun fromId(id: String?): SubjectMaterialType =
            entries.firstOrNull { it.id == id } ?: LINK
    }
}

data class SubjectMaterial(
    val id: String,
    val subjectKey: String,
    val type: SubjectMaterialType,
    val title: String,
    val target: String, // URL for LINK, internal file path for FILE
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
)

object SubjectMaterialsStore {
    private const val PREFS_NAME = "subject_materials_prefs"
    private const val KEY_ALL_ITEMS = "materials_json_v1"
    private const val KEY_VAULT_EVENT_ID = "materials_calendar_vault_event_id"
    private const val FILES_SUBDIR = "subject_materials"
    const val CALENDAR_META_START = "[IIS_BSUIR_MATERIALS v1]"
    private const val CALENDAR_META_END = "[/IIS_BSUIR_MATERIALS]"
    private const val VAULT_TITLE = "IIS БГУИР · Материалы и ссылки"

    @Volatile
    private var autoRestoreAttemptedThisSession = false

    /**
     * Produces a stable key shared across all lesson types (ЛК, ПЗ, ЛР, Экзамен, Консультация)
     * of the same subject.
     */
    fun normalizeSubjectKey(title: String, fullName: String = ""): String {
        val base = title.trim().ifBlank { fullName.trim() }
        return base
            .replace(Regex("\\s*\\(\\d+\\s*п\\.?\\)\\s*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val low = trimmed.lowercase()
        return if (
            low.startsWith("http://") ||
            low.startsWith("https://") ||
            low.startsWith("tg://") ||
            low.startsWith("mailto:")
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun extractHost(url: String): String {
        val cleaned = url.trim()
            .substringAfter("://", url.trim())
            .substringBefore("/")
            .substringBefore("?")
            .removePrefix("www.")
            .lowercase()
        return cleaned
    }

    fun inferLinkTitle(url: String): String {
        val normalized = normalizeUrl(url)
        val low = normalized.lowercase()
        val host = extractHost(normalized)
        return when {
            low.contains("docs.google.com/spreadsheets") -> "Google Таблица"
            low.contains("docs.google.com/document") -> "Google Документ"
            low.contains("docs.google.com/presentation") -> "Презентация Google"
            low.contains("docs.google.com/forms") -> "Google Форма"
            low.contains("drive.google.com") -> "Google Диск"
            host == "github.com" -> {
                val pathParts = normalized.substringAfter("github.com/", "").split("/").filter { it.isNotBlank() }
                if (pathParts.size >= 2) "GitHub · ${pathParts[1].substringBefore("?")}" else "GitHub"
            }
            host.contains("gitlab") -> "GitLab"
            host == "t.me" || host.contains("telegram") -> {
                val handle = normalized.substringAfter("t.me/", "").substringBefore("/").substringBefore("?")
                if (handle.isNotBlank() && !handle.startsWith("+")) "Telegram · @$handle" else "Telegram"
            }
            host.contains("lms.bsuir") || low.contains("moodle") -> "Moodle БГУИР"
            host.contains("iis.bsuir") -> "ИИС БГУИР"
            host.contains("notion.") -> "Notion"
            host.contains("youtube.com") || host == "youtu.be" -> "YouTube"
            host.contains("figma.com") -> "Figma"
            host.isNotBlank() -> host
            else -> "Ссылка"
        }
    }

    fun formatFileSize(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1024L -> "$bytes Б"
        bytes < 1024L * 1024L -> "${bytes / 1024L} КБ"
        else -> String.format(java.util.Locale.US, "%.1f МБ", bytes / (1024f * 1024f))
    }

    private fun loadAll(context: Context): MutableList<SubjectMaterial> {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_ALL_ITEMS, null) ?: return mutableListOf()
        val list = mutableListOf<SubjectMaterial>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val type = SubjectMaterialType.fromId(obj.optString("type"))
                val target = obj.optString("target")
                if (type == SubjectMaterialType.FILE && target.isNotBlank() && !File(target).exists()) {
                    continue
                }
                list.add(
                    SubjectMaterial(
                        id = obj.optString("id"),
                        subjectKey = obj.optString("subjectKey"),
                        type = type,
                        title = obj.optString("title"),
                        target = target,
                        mimeType = obj.optString("mimeType", ""),
                        sizeBytes = obj.optLong("sizeBytes", 0L),
                        addedAt = obj.optLong("addedAt", 0L)
                    )
                )
            }
        }
        return list
    }

    private fun saveAll(context: Context, items: List<SubjectMaterial>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("subjectKey", item.subjectKey)
                    put("type", item.type.id)
                    put("title", item.title)
                    put("target", item.target)
                    put("mimeType", item.mimeType)
                    put("sizeBytes", item.sizeBytes)
                    put("addedAt", item.addedAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ALL_ITEMS, arr.toString())
            .apply()
    }

    fun getForSubject(context: Context, subjectKey: String): List<SubjectMaterial> {
        if (subjectKey.isBlank()) return emptyList()
        return loadAll(context)
            .filter { it.subjectKey == subjectKey }
            .sortedByDescending { it.addedAt }
    }

    fun addLink(
        context: Context,
        subjectKey: String,
        rawUrl: String,
        customTitle: String
    ): SubjectMaterial? {
        if (subjectKey.isBlank()) return null
        val url = normalizeUrl(rawUrl)
        if (url.isBlank()) return null
        val resolvedTitle = customTitle.trim().ifBlank { inferLinkTitle(url) }
        val item = SubjectMaterial(
            id = UUID.randomUUID().toString(),
            subjectKey = subjectKey,
            type = SubjectMaterialType.LINK,
            title = resolvedTitle,
            target = url
        )
        val all = loadAll(context)
        all.add(0, item)
        saveAll(context, all)
        return item
    }

    suspend fun addFileFromUri(
        context: Context,
        subjectKey: String,
        uri: Uri
    ): SubjectMaterial? = withContext(Dispatchers.IO) {
        if (subjectKey.isBlank()) return@withContext null
        runCatching {
            val cr = context.contentResolver
            var displayName = "Файл"
            var reportedSize = 0L
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        val n = cursor.getString(nameIdx)
                        if (!n.isNullOrBlank()) displayName = n
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }
            val mimeType = cr.getType(uri)
                ?: MimeTypeMap.getFileExtensionFromUrl(displayName)
                    ?.lowercase()
                    ?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
                ?: "*/*"

            val dir = File(context.filesDir, FILES_SUBDIR).apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9а-яА-ЯёЁ._-]"), "_").take(80)
            val id = UUID.randomUUID().toString()
            val destFile = File(dir, "${id.take(8)}_$safeName")

            cr.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            val actualSize = destFile.length().takeIf { it > 0L } ?: reportedSize
            val item = SubjectMaterial(
                id = id,
                subjectKey = subjectKey,
                type = SubjectMaterialType.FILE,
                title = displayName,
                target = destFile.absolutePath,
                mimeType = mimeType,
                sizeBytes = actualSize
            )
            val all = loadAll(context)
            all.add(0, item)
            saveAll(context, all)
            // Best-effort copy into public Documents/IIS_BSUIR/ so PDFs & files also survive app uninstall
            mirrorFileToPublicDocuments(context, subjectKey, displayName, mimeType, destFile)
            item
        }.getOrNull()
    }

    private fun mirrorFileToPublicDocuments(
        context: Context,
        subjectKey: String,
        displayName: String,
        mimeType: String,
        sourceFile: File
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val safeSubj = subjectKey.replace(Regex("[^a-zA-Z0-9а-яА-ЯёЁ_-]"), "_").take(32).ifBlank { "Общее" }
            val relPath = "${Environment.DIRECTORY_DOCUMENTS}/IIS_BSUIR/$safeSubj"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
            }
            val collection = MediaStore.Files.getContentUri("external")
            val destUri = context.contentResolver.insert(collection, values) ?: return
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                sourceFile.inputStream().use { inp -> inp.copyTo(out) }
            }
        }
    }

    private fun escapeField(s: String): String =
        s.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n").replace("\r", "")

    private fun unescapeField(s: String): String {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    'p' -> { sb.append('|'); i += 2 }
                    'n' -> { sb.append('\n'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    else -> { sb.append(s[i]); i++ }
                }
            } else {
                sb.append(s[i])
                i++
            }
        }
        return sb.toString()
    }

    // Pure JVM serialization for Google Calendar cloud backup (zero Android stub dependencies, unit-testable)
    fun buildCalendarVaultDescription(items: List<SubjectMaterial>): String {
        val linkItems = items.filter { it.type == SubjectMaterialType.LINK }
        val sb = StringBuilder()
        if (linkItems.isNotEmpty()) {
            sb.append("Сохранённые ссылки по предметам (авто-бэкап ИИС БГУИР):\n")
            linkItems.groupBy { it.subjectKey }.forEach { (subj, list) ->
                sb.append("\n• ").append(subj.uppercase()).append(":\n")
                list.forEach { m ->
                    sb.append("  - ").append(m.title).append(": ").append(m.target).append("\n")
                }
            }
            sb.append("\n")
        } else {
            sb.append("Хранилище материалов ИИС БГУИР\n\n")
        }
        sb.append(CALENDAR_META_START).append("\n")
        linkItems.forEach { m ->
            sb.append(escapeField(m.id)).append("|")
                .append(escapeField(m.subjectKey)).append("|")
                .append(escapeField(m.title)).append("|")
                .append(escapeField(m.target)).append("|")
                .append(m.addedAt).append("\n")
        }
        sb.append(CALENDAR_META_END)
        return sb.toString()
    }

    fun parseCalendarVaultDescription(description: String?): List<SubjectMaterial> {
        if (description.isNullOrBlank()) return emptyList()
        val startIdx = description.indexOf(CALENDAR_META_START)
        if (startIdx < 0) return emptyList()
        val payloadStart = startIdx + CALENDAR_META_START.length
        val endIdx = description.indexOf(CALENDAR_META_END, payloadStart)
        val rawPayload = (if (endIdx > payloadStart) description.substring(payloadStart, endIdx) else description.substring(payloadStart)).trim()
        if (rawPayload.isBlank()) return emptyList()

        val out = mutableListOf<SubjectMaterial>()
        rawPayload.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            val parts = trimmed.split("|")
            if (parts.size >= 4) {
                val id = unescapeField(parts[0]).trim().ifBlank { UUID.randomUUID().toString() }
                val subj = unescapeField(parts[1]).trim()
                val title = unescapeField(parts[2]).trim()
                val url = normalizeUrl(unescapeField(parts[3]))
                val addedAt = parts.getOrNull(4)?.trim()?.toLongOrNull() ?: System.currentTimeMillis()
                if (subj.isNotBlank() && url.isNotBlank()) {
                    out.add(
                        SubjectMaterial(
                            id = id,
                            subjectKey = subj,
                            type = SubjectMaterialType.LINK,
                            title = title.ifBlank { inferLinkTitle(url) },
                            target = url,
                            addedAt = addedAt
                        )
                    )
                }
            }
        }
        return out
    }

    fun hasCalendarPermissions(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private fun findExistingVaultEventId(context: Context): Long? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedId = sp.getLong(KEY_VAULT_EVENT_ID, -1L)
        if (cachedId > 0L) {
            val exists = runCatching {
                context.contentResolver.query(
                    CalendarContract.Events.CONTENT_URI,
                    arrayOf(CalendarContract.Events._ID),
                    "${CalendarContract.Events._ID} = ? AND (${CalendarContract.Events.DELETED} IS NULL OR ${CalendarContract.Events.DELETED} = 0)",
                    arrayOf(cachedId.toString()),
                    null
                )?.use { it.moveToFirst() } ?: false
            }.getOrDefault(false)
            if (exists) return cachedId
        }
        return runCatching {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events._ID),
                "(${CalendarContract.Events.DELETED} IS NULL OR ${CalendarContract.Events.DELETED} = 0) AND ${CalendarContract.Events.DESCRIPTION} LIKE ?",
                arrayOf("%$CALENDAR_META_START%"),
                "${CalendarContract.Events._ID} DESC"
            )?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else null
            }
        }.getOrNull()?.also { foundId ->
            sp.edit().putLong(KEY_VAULT_EVENT_ID, foundId).apply()
        }
    }

    /**
     * Silently mirrors all saved subject links into a single quiet, zero-reminder Google Calendar vault event
     * so they survive app uninstallation and even switching phones.
     */
    suspend fun syncBackupToCalendar(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (!hasCalendarPermissions(context)) return@withContext false
        val calId = GoogleCalendarSync.getPrimaryCalendarId(context) ?: return@withContext false
        val allItems = loadAll(context)
        val description = buildCalendarVaultDescription(allItems)
        val existingId = findExistingVaultEventId(context)

        // Quiet historical all-day anchor (01.09.2020 UTC) with zero reminders so it never clutters today
        val anchorStartMs = 1598918400000L
        val anchorEndMs = anchorStartMs + 86_400_000L

        return@withContext runCatching {
            val values = ContentValues().apply {
                put(CalendarContract.Events.TITLE, VAULT_TITLE)
                put(CalendarContract.Events.DESCRIPTION, description)
                put(CalendarContract.Events.DTSTART, anchorStartMs)
                put(CalendarContract.Events.DTEND, anchorEndMs)
                put(CalendarContract.Events.ALL_DAY, 1)
                put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
                put(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_FREE)
                put(CalendarContract.Events.HAS_ALARM, 0)
            }
            if (existingId != null && existingId > 0L) {
                val uri = android.content.ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
                context.contentResolver.update(uri, values, null, null) > 0
            } else {
                values.put(CalendarContract.Events.CALENDAR_ID, calId)
                val inserted = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                val newId = inserted?.lastPathSegment?.toLongOrNull()
                if (newId != null && newId > 0L) {
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putLong(KEY_VAULT_EVENT_ID, newId)
                        .apply()
                    true
                } else false
            }
        }.getOrDefault(false)
    }

    /**
     * Restores all backed-up subject links from Google Calendar after app reinstall (deduplicated).
     * Returns the count of newly restored materials.
     */
    suspend fun restoreFromCalendar(context: Context): Int = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return@withContext 0
        }
        val restored = mutableListOf<SubjectMaterial>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events._ID, CalendarContract.Events.DESCRIPTION),
                "(${CalendarContract.Events.DELETED} IS NULL OR ${CalendarContract.Events.DELETED} = 0) AND ${CalendarContract.Events.DESCRIPTION} LIKE ?",
                arrayOf("%$CALENDAR_META_START%"),
                "${CalendarContract.Events._ID} DESC"
            )?.use { cursor ->
                var firstIdSaved = false
                while (cursor.moveToNext()) {
                    val evId = cursor.getLong(0)
                    val desc = cursor.getString(1)
                    if (!firstIdSaved && evId > 0L) {
                        firstIdSaved = true
                        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            .edit()
                            .putLong(KEY_VAULT_EVENT_ID, evId)
                            .apply()
                    }
                    restored.addAll(parseCalendarVaultDescription(desc))
                }
            }
        }
        if (restored.isEmpty()) return@withContext 0

        val current = loadAll(context)
        val existingKeys = current.map { "${it.subjectKey}|${it.target.trim().lowercase()}" }.toMutableSet()
        var addedCount = 0
        for (item in restored) {
            val dedupKey = "${item.subjectKey}|${item.target.trim().lowercase()}"
            if (existingKeys.add(dedupKey)) {
                current.add(item)
                addedCount++
            }
        }
        if (addedCount > 0) {
            saveAll(context, current)
        }
        addedCount
    }

    /**
     * Runs once per app session automatically when Calendar permission is available,
     * seamlessly restoring materials after accidental uninstall/reinstall.
     */
    suspend fun autoRestoreIfNeeded(context: Context): Int {
        if (autoRestoreAttemptedThisSession) return 0
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return 0
        }
        autoRestoreAttemptedThisSession = true
        return restoreFromCalendar(context)
    }

    fun delete(context: Context, id: String) {
        val all = loadAll(context)
        val removed = all.firstOrNull { it.id == id } ?: return
        all.removeAll { it.id == id }
        saveAll(context, all)
        if (removed.type == SubjectMaterialType.FILE && removed.target.isNotBlank()) {
            runCatching { File(removed.target).delete() }
        }
    }

    fun openMaterial(context: Context, material: SubjectMaterial) {
        try {
            val intent = when (material.type) {
                SubjectMaterialType.LINK -> {
                    Intent(Intent.ACTION_VIEW, Uri.parse(normalizeUrl(material.target))).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                SubjectMaterialType.FILE -> {
                    val file = File(material.target)
                    if (!file.exists()) {
                        Toast.makeText(context, "Файл не найден", Toast.LENGTH_SHORT).show()
                        return
                    }
                    val contentUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    val resolvedMime = material.mimeType.ifBlank {
                        val ext = file.extension.lowercase()
                        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
                    }
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(contentUri, resolvedMime)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            val msg = if (material.type == SubjectMaterialType.FILE) {
                "Нет приложения для открытия этого файла"
            } else {
                "Не удалось открыть ссылку"
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
}

private fun materialVisualSpec(material: SubjectMaterial, accent: Color): Pair<ImageVector, Color> {
    if (material.type == SubjectMaterialType.FILE) {
        val lowName = material.title.lowercase()
        val lowMime = material.mimeType.lowercase()
        return when {
            lowName.endsWith(".pdf") || lowMime.contains("pdf") -> Icons.Outlined.PictureAsPdf to Color(0xFFFF6961)
            lowMime.startsWith("image/") || lowName.endsWith(".jpg") || lowName.endsWith(".jpeg") || lowName.endsWith(".png") || lowName.endsWith(".webp") ->
                Icons.Outlined.Image to Color(0xFF64D2FF)
            lowName.endsWith(".xls") || lowName.endsWith(".xlsx") || lowName.endsWith(".csv") ->
                Icons.Outlined.TableChart to Color(0xFF4ADE80)
            else -> Icons.Outlined.Description to Color(0xFFFFB340)
        }
    }
    val low = material.target.lowercase()
    return when {
        low.contains("spreadsheets") -> Icons.Outlined.TableChart to Color(0xFF4ADE80)
        low.contains("github.com") || low.contains("gitlab") -> Icons.Outlined.Code to Color(0xFFC084FC)
        low.contains("t.me") || low.contains("telegram") -> Icons.Outlined.Send to Color(0xFF5AC8FA)
        low.contains("lms.bsuir") || low.contains("moodle") || low.contains("iis.bsuir") -> Icons.Outlined.School to Color(0xFF60A5FA)
        low.contains("youtube.com") || low.contains("youtu.be") -> Icons.Outlined.PlayCircleOutline to Color(0xFFFF6961)
        low.contains("drive.google.com") || low.contains("docs.google.com") -> Icons.Outlined.FolderOpen to Color(0xFFFFB340)
        else -> Icons.Outlined.InsertLink to accent
    }
}

/**
 * Embedded inside the Lesson Detail Dialog: pins links (Google Sheets, Moodle, GitHub, Telegram)
 * and local files (PDF, DOCX, images) directly to a subject so every pair of that subject shares them.
 */
@Composable
fun SubjectMaterialsSection(
    subjectTitle: String,
    subjectFullName: String,
    accentColor: Color
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val subjectKey = remember(subjectTitle, subjectFullName) {
        SubjectMaterialsStore.normalizeSubjectKey(subjectTitle, subjectFullName)
    }
    if (subjectKey.isBlank()) return

    var items by remember(subjectKey) {
        mutableStateOf(SubjectMaterialsStore.getForSubject(context, subjectKey))
    }
    var showAddLinkForm by remember(subjectKey) { mutableStateOf(false) }
    var linkUrlInput by remember(subjectKey) { mutableStateOf("") }
    var linkTitleInput by remember(subjectKey) { mutableStateOf("") }
    var isImportingFile by remember { mutableStateOf(false) }
    var isSyncingCloud by remember { mutableStateOf(false) }

    LaunchedEffect(subjectKey) {
        val restored = SubjectMaterialsStore.autoRestoreIfNeeded(context)
        if (restored > 0) {
            items = SubjectMaterialsStore.getForSubject(context, subjectKey)
        } else {
            items = SubjectMaterialsStore.getForSubject(context, subjectKey)
        }
    }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.READ_CALENDAR] == true
        if (granted) {
            isSyncingCloud = true
            scope.launch {
                val restored = SubjectMaterialsStore.restoreFromCalendar(context)
                SubjectMaterialsStore.syncBackupToCalendar(context)
                items = SubjectMaterialsStore.getForSubject(context, subjectKey)
                isSyncingCloud = false
                val msg = if (restored > 0) "Восстановлено из календаря: $restored" else "Синхронизировано с календарём"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Нужен доступ к календарю для облачного бэкапа ссылок", Toast.LENGTH_SHORT).show()
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isImportingFile = true
            scope.launch {
                val added = SubjectMaterialsStore.addFileFromUri(context, subjectKey, uri)
                isImportingFile = false
                if (added != null) {
                    items = SubjectMaterialsStore.getForSubject(context, subjectKey)
                } else {
                    Toast.makeText(context, "Не удалось прикрепить файл", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val btnContentOnAccent = if (accentColor.luminance() > 0.56f) Color(0xFF151820) else Color.White

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Материалы и ссылки",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (items.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${items.size}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(enabled = !isSyncingCloud) {
                            AppHapticManager.playClick()
                            if (SubjectMaterialsStore.hasCalendarPermissions(context)) {
                                isSyncingCloud = true
                                scope.launch {
                                    val restored = SubjectMaterialsStore.restoreFromCalendar(context)
                                    val synced = SubjectMaterialsStore.syncBackupToCalendar(context)
                                    items = SubjectMaterialsStore.getForSubject(context, subjectKey)
                                    isSyncingCloud = false
                                    val msg = when {
                                        restored > 0 -> "Восстановлено из календаря: $restored"
                                        synced -> "Ссылки сохранены в облако календаря"
                                        else -> "Не найден календарь для синхронизации"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                calendarPermLauncher.launch(
                                    arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSyncingCloud) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = accentColor)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CloudSync,
                            contentDescription = "Синхронизация и восстановление из календаря",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Materials List or Empty Hint
        if (items.isEmpty() && !showAddLinkForm) {
            Text(
                text = "Прикрепите методичку, таблицу баллов, Moodle, GitHub или PDF — будет доступно на всех парах этого предмета",
                fontSize = 12.5.sp,
                color = Color(0xFFA2A6B5),
                lineHeight = 17.sp
            )
        } else if (items.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items.forEach { item ->
                    val (itemIcon, itemColor) = materialVisualSpec(item, accentColor)
                    val subtitle = remember(item) {
                        if (item.type == SubjectMaterialType.LINK) {
                            SubjectMaterialsStore.extractHost(item.target).ifBlank { item.target }
                        } else {
                            val ext = File(item.title).extension.uppercase()
                            val sizeStr = SubjectMaterialsStore.formatFileSize(item.sizeBytes)
                            listOf(ext, sizeStr).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Файл" }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(13.dp))
                            .clickable {
                                AppHapticManager.playClick()
                                SubjectMaterialsStore.openMaterial(context, item)
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(itemColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = itemIcon,
                                contentDescription = null,
                                tint = itemColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                fontSize = 11.5.sp,
                                color = Color(0xFF9EA2B0),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (item.type == SubjectMaterialType.LINK) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.07f))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText(item.title, item.target))
                                        Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Скопировать ссылку",
                                    tint = Color(0xFFC5C9D6),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = Color(0xFF8F94A4),
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF453A).copy(alpha = 0.14f))
                                .clickable {
                                    AppHapticManager.playClick()
                                    SubjectMaterialsStore.delete(context, item.id)
                                    items = SubjectMaterialsStore.getForSubject(context, subjectKey)
                                    scope.launch { SubjectMaterialsStore.syncBackupToCalendar(context) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Удалить",
                                tint = Color(0xFFFF6961),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        // Inline Add Link Form
        AnimatedVisibility(visible = showAddLinkForm) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1F2330))
                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // URL row with 1-tap Paste button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF282D3D))
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (linkUrlInput.isEmpty()) {
                            Text("https://docs.google.com/...", fontSize = 13.sp, color = Color(0xFF7D8294))
                        }
                        BasicTextField(
                            value = linkUrlInput,
                            onValueChange = { linkUrlInput = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                            cursorBrush = SolidColor(accentColor),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor.copy(alpha = 0.18f))
                            .clickable {
                                AppHapticManager.playClick()
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                                if (!clip.isNullOrBlank()) {
                                    linkUrlInput = clip
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = "Вставить", tint = accentColor, modifier = Modifier.size(13.dp))
                            Text("Вставить", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = accentColor)
                        }
                    }
                }

                // Optional custom title field
                val inferredPlaceholder = remember(linkUrlInput) {
                    if (linkUrlInput.isNotBlank()) "Название (авто: ${SubjectMaterialsStore.inferLinkTitle(linkUrlInput)})"
                    else "Название (необязательно)"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF282D3D))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    if (linkTitleInput.isEmpty()) {
                        Text(inferredPlaceholder, fontSize = 13.sp, color = Color(0xFF7D8294), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    BasicTextField(
                        value = linkTitleInput,
                        onValueChange = { linkTitleInput = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(accentColor),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                AppHapticManager.playClick()
                                showAddLinkForm = false
                                linkUrlInput = ""
                                linkTitleInput = ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Отмена", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC8CCD8))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 38.dp)
                            .clip(CircleShape)
                            .background(if (linkUrlInput.isNotBlank()) accentColor else Color.White.copy(alpha = 0.10f))
                            .clickable(enabled = linkUrlInput.isNotBlank()) {
                                AppHapticManager.playClick()
                                val added = SubjectMaterialsStore.addLink(context, subjectKey, linkUrlInput, linkTitleInput)
                                if (added != null) {
                                    items = SubjectMaterialsStore.getForSubject(context, subjectKey)
                                    linkUrlInput = ""
                                    linkTitleInput = ""
                                    showAddLinkForm = false
                                    scope.launch { SubjectMaterialsStore.syncBackupToCalendar(context) }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Сохранить",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (linkUrlInput.isNotBlank()) btnContentOnAccent else Color(0xFF7D8294)
                        )
                    }
                }
            }
        }

        // Action Buttons: + Ссылка | + Файл / PDF
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor.copy(alpha = 0.34f), CircleShape)
                    .clickable {
                        AppHapticManager.playClick()
                        showAddLinkForm = !showAddLinkForm
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.Link, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                AutoResizedText("Ссылка", fontSize = 13.sp, minFontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .clickable(enabled = !isImportingFile) {
                        AppHapticManager.playClick()
                        filePickerLauncher.launch(arrayOf("*/*"))
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isImportingFile) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = accentColor)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Загрузка...", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                } else {
                    Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    AutoResizedText("Файл / PDF", fontSize = 13.sp, minFontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                }
            }
        }
    }
}
