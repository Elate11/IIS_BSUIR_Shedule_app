package com.example.schedule

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ImportedFontEntry(
    val id: String,
    val displayName: String,
    val filePath: String
)

data class BuiltInFontOption(
    val id: String,
    val label: String,
    val subtitle: String
)

/**
 * Global custom font manager supporting 22 built-in fonts (12 Cyrillic Google Fonts,
 * Google Sans, VT323, and native Android typeface families) plus user-imported .ttf / .otf files.
 * Persists selection & imported fonts across restarts and updates activeFontFamily reactively
 * across the entire app (MaterialTheme, LocalTextStyle, AppleTypography, inputs & dialogs).
 */
object CustomFontManager {
    const val FONT_GOOGLE_SANS = "google_sans"
    const val FONT_INTER = "inter"
    const val FONT_MONTSERRAT = "montserrat"
    const val FONT_MANROPE = "manrope"
    const val FONT_NUNITO = "nunito"
    const val FONT_RUBIK = "rubik"
    const val FONT_RALEWAY = "raleway"
    const val FONT_COMFORTAA = "comfortaa"
    const val FONT_PLAYFAIR = "playfair"
    const val FONT_OSWALD = "oswald"
    const val FONT_UNBOUNDED = "unbounded"
    const val FONT_JETBRAINS_MONO = "jetbrains_mono"
    const val FONT_CAVEAT = "caveat"
    const val FONT_VT323 = "vt323"
    const val FONT_SYSTEM_SANS = "system_sans"
    const val FONT_SYSTEM_LIGHT = "system_light"
    const val FONT_SYSTEM_CONDENSED = "system_condensed"
    const val FONT_SYSTEM_BLACK = "system_black"
    const val FONT_SERIF = "serif"
    const val FONT_MONOSPACE = "monospace"
    const val FONT_CASUAL = "casual"
    const val FONT_CURSIVE = "cursive"

    private const val PREF_ACTIVE_FONT_ID = "selected_app_font_id"
    private const val PREF_IMPORTED_FONTS = "imported_custom_fonts_json"
    private const val FONTS_DIR_NAME = "custom_fonts"

    val builtInOptions: List<BuiltInFontOption> = listOf(
        BuiltInFontOption(FONT_GOOGLE_SANS, "Google Sans", "Стандартный"),
        BuiltInFontOption(FONT_INTER, "Inter", "Чистый современный UI"),
        BuiltInFontOption(FONT_MONTSERRAT, "Montserrat", "Геометричный"),
        BuiltInFontOption(FONT_MANROPE, "Manrope", "Современный гротеск"),
        BuiltInFontOption(FONT_NUNITO, "Nunito", "Мягкий округлый"),
        BuiltInFontOption(FONT_RUBIK, "Rubik", "Стильный нео-гротеск"),
        BuiltInFontOption(FONT_RALEWAY, "Raleway", "Элегантный тонкий"),
        BuiltInFontOption(FONT_COMFORTAA, "Comfortaa", "Плавный скруглённый"),
        BuiltInFontOption(FONT_PLAYFAIR, "Playfair Display", "Журнальный с засечками"),
        BuiltInFontOption(FONT_OSWALD, "Oswald", "Узкий акцентный"),
        BuiltInFontOption(FONT_UNBOUNDED, "Unbounded", "Широкий дисплейный"),
        BuiltInFontOption(FONT_JETBRAINS_MONO, "JetBrains Mono", "Моноширинный кодерский"),
        BuiltInFontOption(FONT_CAVEAT, "Caveat", "Рукописный"),
        BuiltInFontOption(FONT_VT323, "VT323", "Пиксельный техно"),
        BuiltInFontOption(FONT_SYSTEM_SANS, "Системный", "Шрифт Android"),
        BuiltInFontOption(FONT_SYSTEM_LIGHT, "Android Light", "Тонкий системный"),
        BuiltInFontOption(FONT_SYSTEM_CONDENSED, "Android Condensed", "Узкий системный"),
        BuiltInFontOption(FONT_SYSTEM_BLACK, "Android Black", "Массивный жирный"),
        BuiltInFontOption(FONT_SERIF, "Serif", "Классический с засечками"),
        BuiltInFontOption(FONT_MONOSPACE, "Monospace", "Системный моно"),
        BuiltInFontOption(FONT_CASUAL, "Casual", "Неформальный"),
        BuiltInFontOption(FONT_CURSIVE, "Курсив", "Системный рукописный")
    )

    private var defaultGoogleSans: FontFamily = FontFamily.Default
    private val fileFontCache = mutableMapOf<String, FontFamily>()
    private val builtInFontCache = mutableMapOf<String, FontFamily>()

    var activeFontId by mutableStateOf(FONT_GOOGLE_SANS)
        private set

    var activeFontFamily by mutableStateOf<FontFamily>(FontFamily.Default)
        private set

    var importedFonts by mutableStateOf<List<ImportedFontEntry>>(emptyList())
        private set

    fun init(context: Context, googleSans: FontFamily) {
        defaultGoogleSans = googleSans
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val loaded = loadImportedList(prefs).filter { File(it.filePath).exists() }
        importedFonts = loaded
        val savedId = prefs.getString(PREF_ACTIVE_FONT_ID, FONT_GOOGLE_SANS) ?: FONT_GOOGLE_SANS
        applySelectionInternal(savedId)
    }

    fun getActiveFontLabel(): String {
        builtInOptions.firstOrNull { it.id == activeFontId }?.let { return it.label }
        importedFonts.firstOrNull { it.id == activeFontId }?.let { return it.displayName }
        return "Google Sans"
    }

    private fun resFontFamily(resId: Int): FontFamily = FontFamily(
        Font(resId, FontWeight.Light),
        Font(resId, FontWeight.Normal),
        Font(resId, FontWeight.Medium),
        Font(resId, FontWeight.SemiBold),
        Font(resId, FontWeight.Bold)
    )

    private fun systemTypefaceFamily(name: String, fallback: FontFamily = FontFamily.SansSerif): FontFamily {
        return try {
            FontFamily(Typeface.create(name, Typeface.NORMAL))
        } catch (_: Throwable) {
            fallback
        }
    }

    fun resolveFontFamily(id: String): FontFamily {
        builtInFontCache[id]?.let { return it }
        val resolved = when (id) {
            FONT_GOOGLE_SANS -> defaultGoogleSans
            FONT_INTER -> resFontFamily(R.font.font_inter)
            FONT_MONTSERRAT -> resFontFamily(R.font.font_montserrat)
            FONT_MANROPE -> resFontFamily(R.font.font_manrope)
            FONT_NUNITO -> resFontFamily(R.font.font_nunito)
            FONT_RUBIK -> resFontFamily(R.font.font_rubik)
            FONT_RALEWAY -> resFontFamily(R.font.font_raleway)
            FONT_COMFORTAA -> resFontFamily(R.font.font_comfortaa)
            FONT_PLAYFAIR -> resFontFamily(R.font.font_playfair)
            FONT_OSWALD -> resFontFamily(R.font.font_oswald)
            FONT_UNBOUNDED -> resFontFamily(R.font.font_unbounded)
            FONT_JETBRAINS_MONO -> resFontFamily(R.font.font_jetbrains_mono)
            FONT_CAVEAT -> resFontFamily(R.font.font_caveat)
            FONT_VT323 -> vt323FontFamily
            FONT_SYSTEM_SANS -> FontFamily.SansSerif
            FONT_SYSTEM_LIGHT -> systemTypefaceFamily("sans-serif-light")
            FONT_SYSTEM_CONDENSED -> systemTypefaceFamily("sans-serif-condensed")
            FONT_SYSTEM_BLACK -> systemTypefaceFamily("sans-serif-black")
            FONT_SERIF -> FontFamily.Serif
            FONT_MONOSPACE -> FontFamily.Monospace
            FONT_CASUAL -> systemTypefaceFamily("casual", FontFamily.Cursive)
            FONT_CURSIVE -> FontFamily.Cursive
            else -> {
                val entry = importedFonts.firstOrNull { it.id == id } ?: return defaultGoogleSans
                return loadFontFamilyFromFile(entry.filePath) ?: defaultGoogleSans
            }
        }
        if (id != FONT_GOOGLE_SANS) {
            builtInFontCache[id] = resolved
        }
        return resolved
    }

    fun loadFontFamilyFromFile(filePath: String): FontFamily? {
        fileFontCache[filePath]?.let { return it }
        return try {
            val file = File(filePath)
            if (!file.exists() || file.length() < 64L) return null
            val tf = Typeface.createFromFile(file) ?: return null
            FontFamily(tf).also { fileFontCache[filePath] = it }
        } catch (_: Throwable) {
            null
        }
    }

    fun selectFont(context: Context, id: String): FontFamily {
        val prefs = context.applicationContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString(PREF_ACTIVE_FONT_ID, id).apply()
        return applySelectionInternal(id)
    }

    private fun applySelectionInternal(id: String): FontFamily {
        val resolved = resolveFontFamily(id)
        val isKnownBuiltIn = builtInOptions.any { it.id == id }
        val isKnownImported = importedFonts.any { it.id == id && File(it.filePath).exists() }
        activeFontId = if (isKnownBuiltIn || isKnownImported) id else FONT_GOOGLE_SANS
        activeFontFamily = resolved
        return resolved
    }

    internal fun sanitizeDisplayName(rawName: String?): String {
        val stripped = rawName.orEmpty()
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .replace(Regex("[_\\-]+"), " ")
            .trim()
        return stripped.take(36).ifBlank { "Мой шрифт" }
    }

    fun importCustomFont(context: Context, uri: Uri): ImportedFontEntry? {
        val appCtx = context.applicationContext
        val rawName = queryDisplayName(appCtx, uri)
        val ext = rawName?.substringAfterLast('.', "")?.lowercase()
            ?.takeIf { it in setOf("ttf", "otf", "ttc") } ?: "ttf"
        val displayName = sanitizeDisplayName(rawName)

        val fontsDir = File(appCtx.filesDir, FONTS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
        val id = "custom_${System.currentTimeMillis()}"
        val targetFile = File(fontsDir, "$id.$ext")
        val tmpFile = File(fontsDir, "$id.$ext.tmp")

        return try {
            appCtx.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            if (tmpFile.length() < 128L || tmpFile.length() > 25L * 1024L * 1024L) {
                tmpFile.delete()
                return null
            }

            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }

            // Validate typeface can actually be parsed by Android before accepting
            val parsedFamily = loadFontFamilyFromFile(targetFile.absolutePath)
            if (parsedFamily == null) {
                targetFile.delete()
                return null
            }

            val entry = ImportedFontEntry(
                id = id,
                displayName = displayName,
                filePath = targetFile.absolutePath
            )
            val updated = listOf(entry) + importedFonts
            importedFonts = updated
            saveImportedList(appCtx, updated)
            selectFont(appCtx, id)
            entry
        } catch (_: Throwable) {
            tmpFile.delete()
            targetFile.delete()
            null
        }
    }

    fun deleteCustomFont(context: Context, id: String) {
        val appCtx = context.applicationContext
        val target = importedFonts.firstOrNull { it.id == id } ?: return
        try {
            File(target.filePath).delete()
        } catch (_: Throwable) {
        }
        fileFontCache.remove(target.filePath)
        val updated = importedFonts.filter { it.id != id }
        importedFonts = updated
        saveImportedList(appCtx, updated)
        if (activeFontId == id) {
            selectFont(appCtx, FONT_GOOGLE_SANS)
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Throwable) {
            uri.lastPathSegment
        }
    }

    private fun loadImportedList(prefs: android.content.SharedPreferences): List<ImportedFontEntry> {
        val raw = prefs.getString(PREF_IMPORTED_FONTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("displayName", "").trim()
                    val path = obj.optString("filePath", "").trim()
                    if (id.isNotBlank() && path.isNotBlank()) {
                        add(ImportedFontEntry(id, name.ifBlank { "Мой шрифт" }, path))
                    }
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveImportedList(context: Context, list: List<ImportedFontEntry>) {
        val arr = JSONArray()
        list.forEach { entry ->
            arr.put(JSONObject().apply {
                put("id", entry.id)
                put("displayName", entry.displayName)
                put("filePath", entry.filePath)
            })
        }
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_IMPORTED_FONTS, arr.toString())
            .apply()
    }
}
