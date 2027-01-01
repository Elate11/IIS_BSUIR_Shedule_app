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
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.combinedClickable

val vt323FontFamily = androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(com.example.schedule.R.font.vt323))


fun getBsuirWeekForCalendarDay(selectedDayIndex: Int): Pair<Int, Int> {
    val cal = java.util.Calendar.getInstance()
    cal.add(java.util.Calendar.DAY_OF_MONTH, -7 + selectedDayIndex)

    var dow = cal.get(java.util.Calendar.DAY_OF_WEEK) - 1
    if (dow == 0) dow = 7

    val year = cal.get(java.util.Calendar.YEAR)
    val month = cal.get(java.util.Calendar.MONTH)
    val sep1Year = if (month < java.util.Calendar.AUGUST) year - 1 else year

    val sep1Cal = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.YEAR, sep1Year)
        set(java.util.Calendar.MONTH, java.util.Calendar.SEPTEMBER)
        set(java.util.Calendar.DAY_OF_MONTH, 1)
        set(java.util.Calendar.HOUR_OF_DAY, 12)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }

    var sep1Dow = sep1Cal.get(java.util.Calendar.DAY_OF_WEEK) - 1
    if (sep1Dow == 0) sep1Dow = 7
    sep1Cal.add(java.util.Calendar.DAY_OF_MONTH, -(sep1Dow - 1))

    val targetMonday = (cal.clone() as java.util.Calendar).apply {
        set(java.util.Calendar.HOUR_OF_DAY, 12)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
        add(java.util.Calendar.DAY_OF_MONTH, -(dow - 1))
    }

    val diffMillis = targetMonday.timeInMillis - sep1Cal.timeInMillis
    val diffWeeks = (diffMillis / (7L * 24 * 60 * 60 * 1000)).toInt()
    val weekNum = ((diffWeeks % 4 + 4) % 4) + 1
    return Pair(dow, weekNum)
}

data class NextLessonTarget(
    val day: Int,
    val month0Based: Int,
    val year: Int,
    val hour: Int,
    val minute: Int,
    val dateFormatted: String,
    val timeFormatted: String,
    val lessonType: String
)

fun findNextLessonForSubject(
    context: android.content.Context,
    group: String,
    subject: String,
    subgroup: Int = 0,
    baseCalendar: java.util.Calendar = java.util.Calendar.getInstance(),
    afterTime: String? = null
): NextLessonTarget? {
    val dm = DataManager(context)
    val allLessons = dm.getLessonsForTarget(group).ifEmpty { dm.getLessons() }
    val cleanSubj = subject.trim()
    if (allLessons.isEmpty() || cleanSubj.isBlank() || cleanSubj == "Общее" || cleanSubj == "Все") return null
    val subjectLessons = allLessons.filter { l ->
        l.title.equals(cleanSubj, ignoreCase = true) &&
            (subgroup == 0 || l.subgroup == 0 || l.subgroup == subgroup)
    }
    if (subjectLessons.isEmpty()) return null

    // Helper to calculate BSUIR DOW (1=Mon..7=Sun) and Week (1..4) for any Calendar date
    fun getWeekInfo(cal: java.util.Calendar): Pair<Int, Int> {
        var dow = cal.get(java.util.Calendar.DAY_OF_WEEK) - 1
        if (dow == 0) dow = 7

        val year = cal.get(java.util.Calendar.YEAR)
        val month = cal.get(java.util.Calendar.MONTH)
        val sep1Year = if (month < java.util.Calendar.AUGUST) year - 1 else year

        val sep1Cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.YEAR, sep1Year)
            set(java.util.Calendar.MONTH, java.util.Calendar.SEPTEMBER)
            set(java.util.Calendar.DAY_OF_MONTH, 1)
            set(java.util.Calendar.HOUR_OF_DAY, 12)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        var sep1Dow = sep1Cal.get(java.util.Calendar.DAY_OF_WEEK) - 1
        if (sep1Dow == 0) sep1Dow = 7
        sep1Cal.add(java.util.Calendar.DAY_OF_MONTH, -(sep1Dow - 1))

        val targetMonday = (cal.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 12)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.DAY_OF_MONTH, -(dow - 1))
        }

        val diffMillis = targetMonday.timeInMillis - sep1Cal.timeInMillis
        val diffWeeks = (diffMillis / (7L * 24 * 60 * 60 * 1000)).toInt()
        val weekNum = ((diffWeeks % 4 + 4) % 4) + 1
        return Pair(dow, weekNum)
    }

    // 1. If afterTime is specified, first check if there is another lesson later TODAY (after afterTime)
    if (!afterTime.isNullOrBlank()) {
        val (baseDow, baseWk) = getWeekInfo(baseCalendar)
        val laterToday = subjectLessons
            .filter { l ->
                l.dayOfWeek == baseDow &&
                    (l.weeks.isEmpty() || l.weeks.contains(baseWk)) &&
                    l.startTime > afterTime
            }
            .sortedWith(
                compareBy<Lesson> { if (it.lessonType.contains("ЛР", true) || it.lessonType.contains("ПЗ", true)) 0 else 1 }
                    .thenBy { it.startTime }
            )
            .firstOrNull()

        if (laterToday != null) {
            val d = baseCalendar.get(java.util.Calendar.DAY_OF_MONTH)
            val m = baseCalendar.get(java.util.Calendar.MONTH)
            val y = baseCalendar.get(java.util.Calendar.YEAR)
            val timeParts = laterToday.startTime.split(":")
            val h = timeParts.getOrNull(0)?.trim()?.toIntOrNull() ?: 9
            val min = timeParts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
            return NextLessonTarget(
                day = d,
                month0Based = m,
                year = y,
                hour = h,
                minute = min,
                dateFormatted = "%02d.%02d.%04d".format(d, m + 1, y),
                timeFormatted = "%02d:%02d".format(h, min),
                lessonType = laterToday.lessonType
            )
        }
    }

    // 2. Otherwise search STRICTLY FUTURE days starting from baseCalendar + 1 day
    for (offset in 1..60) {
        val nextCal = (baseCalendar.clone() as java.util.Calendar).apply {
            add(java.util.Calendar.DAY_OF_MONTH, offset)
        }
        val (dow, wk) = getWeekInfo(nextCal)
        val matching = subjectLessons
            .filter { it.dayOfWeek == dow && (it.weeks.isEmpty() || it.weeks.contains(wk)) }
            .sortedWith(
                compareBy<Lesson> { if (it.lessonType.contains("ЛР", true) || it.lessonType.contains("ПЗ", true)) 0 else 1 }
                    .thenBy { it.startTime }
            )
            .firstOrNull()
        if (matching != null) {
            val cal = nextCal
            val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
            val m = cal.get(java.util.Calendar.MONTH)
            val y = cal.get(java.util.Calendar.YEAR)
            val timeParts = matching.startTime.split(":")
            val h = timeParts.getOrNull(0)?.trim()?.toIntOrNull() ?: 9
            val min = timeParts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
            return NextLessonTarget(
                day = d,
                month0Based = m,
                year = y,
                hour = h,
                minute = min,
                dateFormatted = "%02d.%02d.%04d".format(d, m + 1, y),
                timeFormatted = "%02d:%02d".format(h, min),
                lessonType = matching.lessonType
            )
        }
    }
    return null
}

fun fetchAndStoreStudentProfile(context: android.content.Context) {
    val prefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
    val client = NetworkClient.client

    // 1. Try /api/v1/profiles/personal-cv
    try {
        val req = NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/profiles/personal-cv")
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) {
                val body = resp.body?.string()
                if (!body.isNullOrBlank()) {
                    val json = org.json.JSONObject(body)
                    val fio = json.optString("fio", "").ifBlank {
                        val fn = json.optString("firstName", "")
                        val ln = json.optString("lastName", "")
                        val mn = json.optString("middleName", "")
                        "$ln $fn $mn".trim()
                    }
                    val group = json.optString("studentGroup", "").ifBlank {
                        json.optString("group", "").ifBlank {
                            json.optJSONObject("studentGroup")?.optString("name", "") ?: ""
                        }
                    }
                    val photo = json.optString("photoUrl", "").ifBlank { json.optString("photoLink", "") }
                    val faculty = json.optString("faculty", "").ifBlank { json.optString("facultyAbbrev", "") }
                    val course = json.optInt("course", 0)

                    val edit = prefs.edit()
                    if (fio.isNotBlank()) edit.putString("login_fio", fio).putString("user_fio", fio)
                    if (group.isNotBlank()) {
                        edit.putString("login_group", group)
                        edit.putString("selectedGroup", group)
                    }
                    if (photo.isNotBlank()) edit.putString("login_photo", photo)
                    if (faculty.isNotBlank() || course > 0) {
                        edit.putString("login_desc", "$faculty${if (course > 0) ", $course курс" else ""}".trim())
                    }
                    edit.apply()
                }
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }

    // 2. Try /api/v1/markbook if group is still empty or to supplement data
    val currentSavedGroup = prefs.getString("login_group", "") ?: ""
    if (currentSavedGroup.isBlank()) {
        try {
            val req = NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/markbook")
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string()
                    if (!body.isNullOrBlank()) {
                        val json = org.json.JSONObject(body)
                        val student = json.optJSONObject("student")
                        val group = student?.optString("group", "")?.ifBlank {
                            student.optString("studentGroup", "")
                        } ?: json.optJSONObject("markBookGroupDto")?.optString("studentGroup", "") ?: json.optString("studentGroup", "")

                        val fio = student?.optString("fio", "")?.ifBlank {
                            val fn = student.optString("firstName", "")
                            val ln = student.optString("lastName", "")
                            val mn = student.optString("middleName", "")
                            "$ln $fn $mn".trim()
                        } ?: ""

                        val edit = prefs.edit()
                        if (group.isNotBlank()) {
                            edit.putString("login_group", group)
                            edit.putString("selectedGroup", group)
                        }
                        if (fio.isNotBlank()) edit.putString("login_fio", fio).putString("user_fio", fio)
                        edit.apply()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // 3. Try /api/v1/omissions if still missing
    val afterGroup = prefs.getString("login_group", "") ?: ""
    if (afterGroup.isBlank()) {
        try {
            val req = NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/omissions")
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string()
                    if (!body.isNullOrBlank()) {
                        val json = org.json.JSONObject(body)
                        val group = json.optString("studentGroup", "")
                        if (group.isNotBlank()) {
                            prefs.edit().putString("login_group", group).putString("selectedGroup", group).apply()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}


object AppHapticManager {
    var isEnabled: Boolean = true
    var strength: Float = 0.6f
    private var appContext: android.content.Context? = null

    fun init(context: android.content.Context) {
        appContext = context.applicationContext
    }

    fun playClick() {
        val ctx = appContext ?: return
        if (!isEnabled || strength <= 0.05f) return
        try {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    val duration = (12 + (strength * 28)).toLong()
                    val amplitude = (strength * 255).toInt().coerceIn(1, 255)
                    vibrator.vibrate(android.os.VibrationEffect.createOneShot(duration, amplitude))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate((25 * strength).toLong().coerceAtLeast(1L))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Ultra-crisp subtle tick haptic (like iOS Taptic wheel) for date rail scrubbing & slider detents.
     */
    fun playTick() {
        val ctx = appContext ?: return
        if (!isEnabled || strength <= 0.05f) return
        try {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    vibrator.vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_TICK))
                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    val amp = (strength * 140).toInt().coerceIn(1, 255)
                    vibrator.vibrate(android.os.VibrationEffect.createOneShot(6L, amp))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(6L)
                }
            }
        } catch (_: Throwable) {
        }
    }
}







@kotlin.OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun applyEdgeToEdgeWindow(window: android.view.Window) {
    @Suppress("DEPRECATION")
    window.clearFlags(
        android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
            android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
    )
    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
    androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
    window.statusBarColor = android.graphics.Color.TRANSPARENT
    window.navigationBarColor = android.graphics.Color.TRANSPARENT
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
        val attrs = window.attributes
        val mode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (attrs.layoutInDisplayCutoutMode != mode) {
            attrs.layoutInDisplayCutoutMode = mode
            window.attributes = attrs
        }
    }
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        applyEdgeToEdgeWindow(window)
        
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
        
        NetworkClient.init(applicationContext)
        BsuirApi.initCache(applicationContext)
        AppHapticManager.init(applicationContext)
        LiveClassNotificationManager.scheduleNextBackgroundTick(applicationContext)
        SportReminderScheduler.scheduleDailyReminder(applicationContext)
        ScheduleChangeWatcher.schedulePeriodicCheck(applicationContext)
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        AppHapticManager.isEnabled = prefs.getBoolean("vibration_enabled", true)
        AppHapticManager.strength = prefs.getFloat("vibration_strength", 0.6f)
        setContent {
            LaunchedEffect(Unit) {
                delay(12_000L)
                CrashGuard.markHealthySession(applicationContext)
            }
            MaterialTheme {
                MinimalistApp()
            }
        }
    }
}

data class Particle(
    val x: Float,
    val y: Float,
    val alpha: Float = 1f,
    val size: Float,
    val vx: Float,
    val vy: Float
)

// Matrix digital rain background effect
@Composable
fun MatrixRainLayer(content: @Composable () -> Unit) {
    val matrixGreen = Color(0xFF00FF41)
    val matrixChars = "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワヲン0123456789ABCDEFZ<>[]{}|"

    data class RainDrop(
        val x: Float,
        var y: Float,
        val speed: Float,
        val length: Int,
        val chars: CharArray
    )

    var screenWidth by remember { mutableFloatStateOf(0f) }
    var screenHeight by remember { mutableFloatStateOf(0f) }
    val fontSize = 16f
    val colWidth = fontSize * 1.2f

    var drops by remember { mutableStateOf<List<RainDrop>>(emptyList()) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val textPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            typeface = android.graphics.Typeface.MONOSPACE
        }
    }

    LaunchedEffect(screenWidth, screenHeight) {
        if (screenWidth == 0f) return@LaunchedEffect
        val colCount = (screenWidth / colWidth).toInt().coerceAtLeast(1)
        drops = List(colCount) { i ->
            val len = (8..24).random()
            RainDrop(
                x = i * colWidth,
                y = (-screenHeight * (0.5f + kotlin.random.Random.nextFloat())),
                speed = 3f + kotlin.random.Random.nextFloat() * 5f,
                length = len,
                chars = CharArray(len) { matrixChars.random() }
            )
        }
    }

    // Animate with zero per-frame list allocations
    LaunchedEffect(drops) {
        if (drops.isEmpty()) return@LaunchedEffect
        while (true) {
            androidx.compose.runtime.withFrameMillis { tick ->
                for (drop in drops) {
                    val newY = drop.y + drop.speed
                    drop.y = if (newY > screenHeight + drop.length * fontSize) {
                        -drop.length * fontSize - kotlin.random.Random.nextFloat() * screenHeight * 0.5f
                    } else newY
                    if (kotlin.random.Random.nextFloat() < 0.1f && drop.chars.isNotEmpty()) {
                        drop.chars[kotlin.random.Random.nextInt(drop.chars.size)] = matrixChars.random()
                    }
                }
                frameTick = tick
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Canvas(modifier = Modifier.fillMaxSize().onGloballyPositioned { coordinates ->
            screenWidth = coordinates.size.width.toFloat()
            screenHeight = coordinates.size.height.toFloat()
        }) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick
            textPaint.textSize = fontSize * density
            val native = drawContext.canvas.nativeCanvas
            for (drop in drops) {
                val len = drop.chars.size
                for (i in 0 until len) {
                    val charY = drop.y + i * fontSize
                    if (charY < 0f || charY > size.height) continue
                    val isHead = i == len - 1
                    val alphaInt = if (isHead) 255 else ((i.toFloat() / len) * 178f).toInt().coerceIn(0, 255)
                    textPaint.color = android.graphics.Color.argb(alphaInt, 0, 255, 65)
                    native.drawText(drop.chars, i, 1, drop.x, charY, textPaint)
                }
            }
        }
        content()
    }
}

@Composable
fun AutoResizedText(
    text: String,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    fontSize: androidx.compose.ui.unit.TextUnit = 14.sp,
    minFontSize: androidx.compose.ui.unit.TextUnit = 8.5.sp,
    fontWeight: androidx.compose.ui.text.font.FontWeight? = null,
    fontFamily: androidx.compose.ui.text.font.FontFamily? = null,
    textAlign: androidx.compose.ui.text.style.TextAlign? = null,
    maxLines: Int = 1,
    style: androidx.compose.ui.text.TextStyle = androidx.compose.material3.LocalTextStyle.current
) {
    val currentFontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val effectiveMinSp = (minFontSize.value / currentFontScale.coerceAtLeast(1f)).coerceAtLeast(7.5f)
    var resizedFontSize by androidx.compose.runtime.remember(text, fontSize, currentFontScale, maxLines) {
        androidx.compose.runtime.mutableStateOf(fontSize)
    }
    var readyToDraw by androidx.compose.runtime.remember(text, fontSize, currentFontScale, maxLines) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    val safeStyle = style.copy(lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified)

    androidx.compose.material3.Text(
        text = text,
        color = color,
        modifier = modifier.drawWithContent {
            if (readyToDraw) drawContent()
        },
        fontSize = resizedFontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily ?: CustomFontManager.activeFontFamily,
        textAlign = textAlign,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        style = safeStyle,
        onTextLayout = { result ->
            if (result.didOverflowWidth || result.didOverflowHeight) {
                if (resizedFontSize.value > effectiveMinSp) {
                    val step = if (resizedFontSize.value - effectiveMinSp > 4f) 0.75f else 0.5f
                    resizedFontSize = (resizedFontSize.value - step).coerceAtLeast(effectiveMinSp).sp
                } else {
                    readyToDraw = true
                }
            } else {
                readyToDraw = true
            }
        }
    )
}

@Composable
fun ParticleTrailLayer(isDarkTheme: Boolean, particleSizeMultiplier: Float, customParticleColor: Color?, content: @Composable () -> Unit) {
    var particles by remember { mutableStateOf(listOf<Particle>()) }
    val particleColor = customParticleColor ?: if (isDarkTheme) Color.White else Color.Black
    val currentMultiplier by rememberUpdatedState(particleSizeMultiplier)

    LaunchedEffect(Unit) {
        while (true) {
            delay(16)
            if (particles.isNotEmpty()) {
                particles = particles.mapNotNull { p ->
                    val newAlpha = p.alpha - 0.02f
                    if (newAlpha <= 0f) null
                    else p.copy(
                        x = p.x + p.vx,
                        y = p.y + p.vy,
                        alpha = newAlpha
                    )
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val changes = event.changes
                        if (changes.any { it.pressed }) {
                            val positions = changes.filter { it.pressed }.map { it.position }
                            val newParticles = positions.flatMap { pos ->
                                List(8) {
                                    Particle(
                                        x = pos.x + (Math.random() - 0.5f).toFloat() * 60f,
                                        y = pos.y + (Math.random() - 0.5f).toFloat() * 60f,
                                        size = (Math.random() * 15 + 10).toFloat(), // Unscaled size
                                        vx = (Math.random() - 0.5f).toFloat() * 12f,
                                        vy = (Math.random() - 0.5f).toFloat() * 12f
                                    )
                                }
                            }
                            particles = (particles + newParticles).takeLast(300)
                        }
                    }
                }
            }
    ) {
        content()

        Canvas(modifier = Modifier.fillMaxSize()) {
            particles.forEach { p ->
                drawCircle(
                    color = particleColor.copy(alpha = p.alpha * 0.3f),
                    radius = p.size * currentMultiplier,
                    center = Offset(p.x, p.y)
                )
            }
        }
    }
}

private class SnowflakeState(
    var xNorm: Float,
    var yNorm: Float,
    val radiusDp: Float,
    val speedNorm: Float,
    val driftAmpNorm: Float,
    val driftFreq: Float,
    val phase: Float,
    val alpha: Float,
    val isCrystal: Boolean
)

@Composable
fun SnowfallOverlay(
    amount: Float,
    sizeMultiplier: Float = 1.0f,
    speedMultiplier: Float = 1.0f,
    targetFps: Int = 60,
    isLightBackground: Boolean,
    isPhotoBackground: Boolean,
    modifier: Modifier = Modifier
) {
    val maxFlakes = 160
    val flakes = remember {
        val rnd = kotlin.random.Random(20261219)
        List(maxFlakes) {
            SnowflakeState(
                xNorm = rnd.nextFloat(),
                yNorm = rnd.nextFloat(),
                radiusDp = 1.6f + rnd.nextFloat() * 3.0f,
                speedNorm = 0.045f + rnd.nextFloat() * 0.095f,
                driftAmpNorm = 0.008f + rnd.nextFloat() * 0.022f,
                driftFreq = 0.55f + rnd.nextFloat() * 1.15f,
                phase = rnd.nextFloat() * (Math.PI.toFloat() * 2f),
                alpha = 0.48f + rnd.nextFloat() * 0.42f,
                isCrystal = rnd.nextFloat() < 0.22f
            )
        }
    }
    var frameTick by remember { mutableStateOf(0L) }
    var elapsedSec by remember { mutableStateOf(0f) }
    val currentSpeed by rememberUpdatedState(speedMultiplier.coerceIn(0.2f, 4.0f))
    val currentTargetFps by rememberUpdatedState(targetFps.coerceIn(10, 120))

    LaunchedEffect(Unit) {
        var lastUpdateNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastUpdateNanos == 0L) {
                    lastUpdateNanos = nanos
                } else {
                    val minFrameIntervalNanos = 1_000_000_000L / currentTargetFps.toLong()
                    val elapsedNanos = nanos - lastUpdateNanos
                    if (elapsedNanos >= minFrameIntervalNanos) {
                        val dt = (elapsedNanos / 1_000_000_000f).coerceIn(0f, 0.1f)
                        val scaledDt = dt * currentSpeed
                        elapsedSec += scaledDt
                        for (f in flakes) {
                            f.yNorm += f.speedNorm * scaledDt
                            if (f.yNorm > 1.04f) {
                                f.yNorm = -0.04f
                            }
                        }
                        lastUpdateNanos = nanos
                        frameTick = nanos
                    }
                }
            }
        }
    }

    val activeCount = amount.toInt().coerceIn(10, maxFlakes)
    val darkRimColor = Color(0xFF1E3A5A)
    val lightBodyColor = Color(0xFF72ACE3)
    val darkGlowColor = Color(0xFF9AD0FF)
    val photoShadowColor = Color(0xFF0E1D30)
    val brightSnowColor = Color(0xFFF6FAFF)

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frameTick so Canvas redraws each animation frame
        @Suppress("UNUSED_EXPRESSION")
        frameTick

        val w = size.width
        val h = size.height
        val densityPx = density
        val count = activeCount.coerceAtMost(flakes.size)

        val scaleFactor = sizeMultiplier.coerceIn(0.4f, 3.0f)

        for (i in 0 until count) {
            val f = flakes[i]
            val sway = kotlin.math.sin((elapsedSec * f.driftFreq + f.phase).toDouble()).toFloat() * f.driftAmpNorm
            val cx = ((f.xNorm + sway) % 1f).let { if (it < 0f) it + 1f else it } * w
            val cy = f.yNorm * h
            val r = f.radiusDp * densityPx * scaleFactor
            val center = Offset(cx, cy)

            if (isLightBackground) {
                drawCircle(
                    color = darkRimColor.copy(alpha = f.alpha * 0.45f),
                    radius = r * 1.28f,
                    center = center
                )
                drawCircle(
                    color = lightBodyColor.copy(alpha = f.alpha * 0.78f),
                    radius = r,
                    center = center
                )
                drawCircle(
                    color = Color.White.copy(alpha = f.alpha * 0.90f),
                    radius = r * 0.45f,
                    center = center
                )
            } else {
                if (isPhotoBackground) {
                    drawCircle(
                        color = photoShadowColor.copy(alpha = f.alpha * 0.42f),
                        radius = r * 1.38f,
                        center = Offset(cx, cy + 0.6f * densityPx)
                    )
                } else {
                    drawCircle(
                        color = darkRimColor.copy(alpha = f.alpha * 0.25f),
                        radius = r * 1.35f,
                        center = center
                    )
                    drawCircle(
                        color = darkGlowColor.copy(alpha = f.alpha * 0.22f),
                        radius = r * 1.6f,
                        center = center
                    )
                }
                drawCircle(
                    color = brightSnowColor.copy(alpha = f.alpha * 0.90f),
                    radius = r,
                    center = center
                )
            }

            if (f.isCrystal && r >= 2.6f * densityPx) {
                val arm = r * 1.85f
                val strokeColor = if (isLightBackground) {
                    darkRimColor.copy(alpha = f.alpha * 0.45f)
                } else {
                    brightSnowColor.copy(alpha = f.alpha * 0.75f)
                }
                val strokeW = (0.9f * densityPx * scaleFactor.coerceIn(0.7f, 1.8f)).coerceAtLeast(1f)
                val rotBase = elapsedSec * 0.35f + f.phase
                for (ray in 0 until 3) {
                    val angle = rotBase + ray * (Math.PI.toFloat() / 3f)
                    val dx = kotlin.math.cos(angle.toDouble()).toFloat() * arm
                    val dy = kotlin.math.sin(angle.toDouble()).toFloat() * arm
                    drawLine(
                        color = strokeColor,
                        start = Offset(cx - dx, cy - dy),
                        end = Offset(cx + dx, cy + dy),
                        strokeWidth = strokeW
                    )
                }
            }
        }
    }
}

private fun bakeGarlandMicroDotBitmap(sizePx: Int = 36): android.graphics.Bitmap {
    val bmp = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val cx = sizePx * 0.5f
    val r = sizePx * 0.48f
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    p.shader = android.graphics.RadialGradient(
        cx, cx, r,
        intArrayOf(0xD9FFF6DC.toInt(), 0x8CFFE5A3.toInt(), 0x24FFC857.toInt(), 0x00FFC857),
        floatArrayOf(0f, 0.22f, 0.55f, 1f),
        android.graphics.Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cx, r, p)
    return bmp
}

private fun bakeGarlandBloomBitmap(bulbColorArgb: Int, isLightBg: Boolean, sizePx: Int = 96): android.graphics.Bitmap {
    val bmp = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val cx = sizePx * 0.5f
    val r = sizePx * 0.48f
    val rgb = bulbColorArgb and 0x00FFFFFF
    val peak = if (isLightBg) 0.34f else 0.54f
    val a0 = ((peak * 0.55f) * 255f).toInt().coerceIn(0, 255)
    val a1 = (peak * 255f).toInt().coerceIn(0, 255)
    val a2 = ((peak * 0.32f) * 255f).toInt().coerceIn(0, 255)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    p.shader = android.graphics.RadialGradient(
        cx, cx, r,
        intArrayOf((a0 shl 24) or 0xFFFFFF, (a1 shl 24) or rgb, (a2 shl 24) or rgb, rgb),
        floatArrayOf(0f, 0.22f, 0.55f, 1f),
        android.graphics.Shader.TileMode.CLAMP
    )
    c.drawCircle(cx, cx, r, p)
    return bmp
}

private fun bakeGarlandBulbBitmap(
    bulbColor: Color,
    socketColorArgb: Int,
    socketRimArgb: Int,
    widthPx: Int = 56,
    heightPx: Int = 84
): android.graphics.Bitmap {
    val bmp = android.graphics.Bitmap.createBitmap(widthPx, heightPx, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    val cx = widthPx * 0.5f
    val capH = heightPx * 0.20f
    val capW = widthPx * 0.44f
    val bulbRx = widthPx * 0.36f
    val bulbRy = heightPx * 0.36f
    val neckY = capH * 0.92f
    val bulbCy = capH + bulbRy * 0.78f
    val tipY = bulbCy + bulbRy

    val path = android.graphics.Path().apply {
        moveTo(cx - bulbRx * 0.52f, neckY)
        cubicTo(
            cx - bulbRx * 1.25f, bulbCy - bulbRy * 0.12f,
            cx - bulbRx * 1.05f, bulbCy + bulbRy * 0.65f,
            cx, tipY
        )
        cubicTo(
            cx + bulbRx * 1.05f, bulbCy + bulbRy * 0.65f,
            cx + bulbRx * 1.25f, bulbCy - bulbRy * 0.12f,
            cx + bulbRx * 0.52f, neckY
        )
        close()
    }

    val midColor = androidx.compose.ui.graphics.lerp(bulbColor, Color.White, 0.35f).copy(alpha = 0.96f).toArgb()
    val edgeColor = bulbColor.copy(alpha = 0.94f).toArgb()
    val rimDark = androidx.compose.ui.graphics.lerp(bulbColor, Color.Black, 0.18f).copy(alpha = 0.92f).toArgb()
    p.shader = android.graphics.RadialGradient(
        cx - bulbRx * 0.12f, bulbCy - bulbRy * 0.14f, bulbRy * 1.25f,
        intArrayOf(0xFAFFFDF5.toInt(), midColor, edgeColor, rimDark),
        floatArrayOf(0f, 0.38f, 0.85f, 1f),
        android.graphics.Shader.TileMode.CLAMP
    )
    c.drawPath(path, p)

    // Crisp curved specular highlight
    p.shader = null
    p.color = 0xB8FFFFFF.toInt()
    c.drawOval(
        android.graphics.RectF(
            cx - bulbRx * 0.48f,
            bulbCy - bulbRy * 0.45f,
            cx - bulbRx * 0.06f,
            bulbCy + bulbRy * 0.17f
        ),
        p
    )

    // Matte socket with brass collar ring
    p.color = socketColorArgb
    c.drawRoundRect(
        android.graphics.RectF(cx - capW * 0.5f, 1f, cx + capW * 0.5f, capH + 2f),
        4f, 4f, p
    )
    p.color = socketRimArgb
    p.strokeWidth = 2.4f
    p.style = android.graphics.Paint.Style.STROKE
    c.drawLine(cx - capW * 0.44f, capH * 0.82f, cx + capW * 0.44f, capH * 0.82f, p)
    return bmp
}

@Composable
fun GarlandOverlay(
    speedMultiplier: Float = 1.0f,
    sizeMultiplier: Float = 1.0f,
    targetFps: Int = 60,
    isLightBackground: Boolean,
    modifier: Modifier = Modifier
) {
    val currentSpeed by rememberUpdatedState(speedMultiplier.coerceIn(0.25f, 3.5f))
    val currentTargetFps by rememberUpdatedState(targetFps.coerceIn(10, 120))
    var phaseSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastUpdateNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastUpdateNanos == 0L) {
                    lastUpdateNanos = nanos
                } else {
                    val minFrameIntervalNanos = 1_000_000_000L / currentTargetFps.toLong()
                    val elapsedNanos = nanos - lastUpdateNanos
                    if (elapsedNanos >= minFrameIntervalNanos) {
                        val dt = (elapsedNanos / 1_000_000_000f).coerceIn(0f, 0.08f)
                        phaseSec += dt * currentSpeed
                        lastUpdateNanos = nanos
                    }
                }
            }
        }
    }

    // Warm curated festive palette (incandescent gold, amber, ruby, champagne, pine, ice-blue)
    val palette = remember(isLightBackground) {
        if (isLightBackground) {
            listOf(
                Color(0xFFFFB020), // warm tungsten gold
                Color(0xFFE5484D), // deep festive ruby
                Color(0xFFFFC857), // champagne amber
                Color(0xFF2EA86A), // frosted pine green
                Color(0xFFFF9F1C), // cozy honey
                Color(0xFF3E92CC)  // winter ice blue
            )
        } else {
            listOf(
                Color(0xFFFFD479), // warm tungsten gold
                Color(0xFFFF6B6B), // cozy ruby coral
                Color(0xFFFFE6A7), // soft champagne
                Color(0xFF52E09B), // pine emerald
                Color(0xFFFFB347), // warm amber
                Color(0xFF7CC6FF)  // crystal ice blue
            )
        }
    }

    val mainWireArgb = remember(isLightBackground) {
        (if (isLightBackground) Color(0xFF2A332E).copy(alpha = 0.78f) else Color(0xFF3B4942).copy(alpha = 0.85f)).toArgb()
    }
    val backWireArgb = remember(isLightBackground) {
        (if (isLightBackground) Color(0xFF3A443E).copy(alpha = 0.32f) else Color(0xFF566B60).copy(alpha = 0.38f)).toArgb()
    }
    val wireShadowArgb = remember(isLightBackground) {
        Color.Black.copy(alpha = if (isLightBackground) 0.12f else 0.35f).toArgb()
    }
    val socketArgb = remember(isLightBackground) {
        (if (isLightBackground) Color(0xFF232A27) else Color(0xFF2F3834)).toArgb()
    }
    val socketRimArgb = remember(isLightBackground) {
        Color(0xFFD4AF37).copy(alpha = if (isLightBackground) 0.55f else 0.70f).toArgb()
    }

    // Pre-baked GPU sprites (0 RadialGradient shaders and 0 cubic Path allocations per frame!)
    val microDotSprite = remember { bakeGarlandMicroDotBitmap() }
    val bloomSprites = remember(isLightBackground, palette) {
        Array(palette.size) { idx -> bakeGarlandBloomBitmap(palette[idx].toArgb(), isLightBackground) }
    }
    val bulbSprites = remember(isLightBackground, palette) {
        Array(palette.size) { idx -> bakeGarlandBulbBitmap(palette[idx], socketArgb, socketRimArgb) }
    }

    // Reusable zero-allocation drawing objects & cached wire paths
    val backWirePath = remember { android.graphics.Path() }
    val mainWirePath = remember { android.graphics.Path() }
    val wirePaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
        }
    }
    val bmpPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    }
    val sparkPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
        }
    }
    val dstRect = remember { android.graphics.RectF() }
    val cachedGeom = remember { FloatArray(3) } // [width, density, scaleFactor]

    val scaleFactor = sizeMultiplier.coerceIn(0.5f, 1.8f)
    val canvasHeight = (46f + 22f * scaleFactor).dp

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(canvasHeight)
            .graphicsLayer { }
    ) {
        val w = size.width
        val densityPx = density
        val widthDp = w / densityPx
        if (widthDp <= 10f) return@Canvas

        val numSwags = kotlin.math.round(widthDp / 195f).toInt().coerceIn(2, 6)
        val swagWidth = w / numSwags
        val swagWidthDp = widthDp / numSwags
        val peakY = 1.5f * densityPx
        val droop = (16f + (swagWidthDp - 140f) * 0.06f).coerceIn(14f, 24f) * densityPx
        val wireStroke = (1.6f * densityPx).coerceAtLeast(1.2f)
        val backSwags = (numSwags - 1).coerceAtLeast(1)

        // Rebuild wire paths ONLY when width/density/scale actually changes
        if (cachedGeom[0] != w || cachedGeom[1] != densityPx || cachedGeom[2] != scaleFactor) {
            cachedGeom[0] = w
            cachedGeom[1] = densityPx
            cachedGeom[2] = scaleFactor

            backWirePath.rewind()
            backWirePath.moveTo(0f, peakY + 2f * densityPx)
            val bw = w / backSwags
            for (s in 0 until backSwags) {
                val x0 = s * bw
                backWirePath.quadTo(x0 + bw * 0.5f, peakY + droop * 1.45f, x0 + bw, peakY + 2f * densityPx)
            }

            mainWirePath.rewind()
            mainWirePath.moveTo(0f, peakY)
            for (s in 0 until numSwags) {
                val x0 = s * swagWidth
                mainWirePath.quadTo(x0 + swagWidth * 0.5f, peakY + 2f * droop, x0 + swagWidth, peakY)
            }
        }

        val nc = drawContext.canvas.nativeCanvas
        val phase = phaseSec

        // 1. Background strand + shimmering fairy dots (pre-baked sprite, 0 shader allocations)
        wirePaint.color = backWireArgb
        wirePaint.strokeWidth = (1.0f * densityPx).coerceAtLeast(0.8f)
        nc.drawPath(backWirePath, wirePaint)

        val microDots = (numSwags * 5).coerceIn(8, 28)
        val dotHalf = (1.3f * scaleFactor * 5.2f * densityPx).coerceAtLeast(3f)
        for (m in 0 until microDots) {
            val u = (m + 0.5f) / microDots
            val mx = u * w
            val localT = (u * backSwags) % 1f
            val my = (peakY + 2f * densityPx) + 2f * (droop * 0.72f) * localT * (1f - localT)
            val shimmer = 0.35f + 0.65f * (0.5f + 0.5f * kotlin.math.sin((phase * 2.1f + m * 1.9f).toDouble()).toFloat())
            bmpPaint.alpha = (shimmer * 255f).toInt().coerceIn(20, 255)
            dstRect.set(mx - dotHalf, my - dotHalf, mx + dotHalf, my + dotHalf)
            nc.drawBitmap(microDotSprite, null, dstRect, bmpPaint)
        }

        // 2. Main draped cord with gentle shadow
        wirePaint.color = wireShadowArgb
        wirePaint.strokeWidth = wireStroke * 1.45f
        nc.drawPath(mainWirePath, wirePaint)

        wirePaint.color = mainWireArgb
        wirePaint.strokeWidth = wireStroke
        nc.drawPath(mainWirePath, wirePaint)

        // 3. Glass teardrop bulbs using pre-baked bloom & bulb sprites (0 shaders, 0 Path allocations!)
        val effectiveSpacingDp = maxOf(34f, 18f * scaleFactor + 18f)
        val bulbsPerSwag = kotlin.math.round(swagWidthDp / effectiveSpacingDp).toInt().coerceIn(4, 9)
        val cordLen = (3.0f + 1.0f * scaleFactor) * densityPx
        val bulbRx = (3.4f * scaleFactor) * densityPx
        val bulbRy = (5.4f * scaleFactor) * densityPx
        val capH = (2.8f * scaleFactor) * densityPx
        val bulbSpriteHalfW = bulbRx / 0.72f
        val bulbSpriteH = (capH + bulbRy * 1.88f)
        val leadStroke = (1.05f * densityPx).coerceAtLeast(0.9f)
        val sparkW = (0.85f * densityPx).coerceAtLeast(0.7f)

        var globalIdx = 0
        for (s in 0 until numSwags) {
            val x0 = s * swagWidth
            for (b in 0 until bulbsPerSwag) {
                val t = if (bulbsPerSwag == 1) 0.5f else 0.08f + (0.84f * b / (bulbsPerSwag - 1))
                val attachX = x0 + swagWidth * t
                val attachY = peakY + 4f * droop * t * (1f - t)

                val swayRad = kotlin.math.sin((phase * 1.25f + globalIdx * 0.85f).toDouble()).toFloat() * 0.06f +
                    (t - 0.5f) * 0.14f
                val dxDir = kotlin.math.sin(swayRad.toDouble()).toFloat()
                val dyDir = kotlin.math.cos(swayRad.toDouble()).toFloat()

                val capTopX = attachX + dxDir * cordLen
                val capTopY = attachY + dyDir * cordLen
                val bulbCx = attachX + dxDir * (cordLen + capH + bulbRy * 0.78f)
                val bulbCy = attachY + dyDir * (cordLen + capH + bulbRy * 0.78f)

                val colorIdx = globalIdx % palette.size
                val wave = 0.5f + 0.5f * kotlin.math.sin((phase * 1.8f - globalIdx * 0.72f).toDouble()).toFloat()
                val shimmer = 0.5f + 0.5f * kotlin.math.sin((phase * 3.1f + globalIdx * 2.13f).toDouble()).toFloat()
                val glow = 0.58f + 0.30f * wave + 0.12f * shimmer

                // Thin drop lead
                wirePaint.color = mainWireArgb
                wirePaint.strokeWidth = leadStroke
                nc.drawLine(attachX, attachY, capTopX, capTopY, wirePaint)

                // Volumetric bloom halo blit
                val bloomR = (bulbRy * (3.6f + 0.8f * glow)).coerceAtLeast(6f)
                bmpPaint.alpha = (glow * 255f).toInt().coerceIn(80, 255)
                dstRect.set(bulbCx - bloomR, bulbCy - bloomR, bulbCx + bloomR, bulbCy + bloomR)
                nc.drawBitmap(bloomSprites[colorIdx], null, dstRect, bmpPaint)

                // Pre-baked glass bulb + socket + highlight rotated smoothly along pendulum sway
                bmpPaint.alpha = ((0.76f + 0.24f * glow) * 255f).toInt().coerceIn(160, 255)
                val swayDeg = -swayRad * (180f / Math.PI.toFloat())
                nc.save()
                nc.translate(capTopX, capTopY)
                nc.rotate(swayDeg)
                dstRect.set(-bulbSpriteHalfW, 0f, bulbSpriteHalfW, bulbSpriteH)
                nc.drawBitmap(bulbSprites[colorIdx], null, dstRect, bmpPaint)
                nc.restore()

                // Subtle 4-point star sparkle at peak twinkle
                if (glow > 0.86f) {
                    val sparkAlpha = ((glow - 0.86f) / 0.14f).coerceIn(0f, 1f) * (if (isLightBackground) 0.45f else 0.72f)
                    val sparkLen = bulbRy * (1.15f + 0.55f * sparkAlpha)
                    val sa = (sparkAlpha * 255f).toInt().coerceIn(0, 255)
                    sparkPaint.color = (sa shl 24) or 0xFFFBF0
                    sparkPaint.strokeWidth = sparkW
                    nc.drawLine(bulbCx - sparkLen, bulbCy, bulbCx + sparkLen, bulbCy, sparkPaint)
                    nc.drawLine(bulbCx, bulbCy - sparkLen, bulbCx, bulbCy + sparkLen, sparkPaint)
                }

                globalIdx++
            }
        }
    }
}

object IntroVideoPreviewTrigger {
    var requestReplay by mutableStateOf(false)
}

@Composable
fun BsuirIntroVideoSplash(
    onFinished: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var isFadingOut by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    val fadeAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFadingOut) 0f else 1f,
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 360,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        ),
        finishedListener = {
            if (isFadingOut) onFinished()
        },
        label = "introFadeAlpha"
    )
    val fadeScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFadingOut) 1.04f else 1f,
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 360,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        ),
        label = "introFadeScale"
    )

    // 60fps animation clock + safety fallback timer
    LaunchedEffect(Unit) {
        val startNanos = System.nanoTime()
        while (!isFadingOut) {
            androidx.compose.runtime.withFrameNanos { now ->
                elapsedSec = ((now - startNanos) / 1_000_000_000f).coerceAtLeast(0f)
                if (elapsedSec >= 4.0f && !isFadingOut) {
                    isFadingOut = true
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = fadeAlpha
                scaleX = fadeScale
                scaleY = fadeScale
            }
            .background(Color(0xFF101116))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                if (!isFadingOut) {
                    isFadingOut = true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 1. Instant 60fps vector/canvas backdrop (spotlight, sonar radio-waves, particles & glowing logo)
        // Guarantees 0ms visual start even while hardware MediaPlayer warms up
        val t = elapsedSec
        val logoScale = remember(t) {
            val u = (t / 0.82f).coerceIn(0f, 1f)
            val s = 1.15f
            val u1 = u - 1f
            val back = u1 * u1 * ((s + 1f) * u1 + s) + 1f
            0.84f + 0.16f * back
        }
        val logoAlpha = remember(t) {
            ((t / 0.45f).coerceIn(0f, 1f))
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val bloomAlpha = ((t / 0.7f).coerceIn(0f, 1f)) * 0.32f
            drawCircle(
                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2997FF).copy(alpha = bloomAlpha),
                        Color(0xFF12326B).copy(alpha = bloomAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.62f
                ),
                radius = size.minDimension * 0.62f,
                center = Offset(cx, cy)
            )

            // Expanding sonar / radio wave rings from top-right of logo
            val waveOrigin = Offset(cx + 38.dp.toPx(), cy - 22.dp.toPx())
            for (wIdx in 0..2) {
                val wStart = 0.16f + wIdx * 0.22f
                if (t > wStart) {
                    val wt = ((t - wStart) / 1.35f).coerceIn(0f, 1f)
                    if (wt < 1f) {
                        val easeOut = 1f - (1f - wt) * (1f - wt) * (1f - wt)
                        val rad = 24.dp.toPx() + easeOut * 195.dp.toPx()
                        val ringAlpha = (1f - wt) * (1f - wt) * 0.34f
                        drawCircle(
                            color = Color(0xFF38A3FF).copy(alpha = ringAlpha),
                            radius = rad,
                            center = waveOrigin,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
        }

        // Crisp tinted BSUIR logo in the center
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id = R.drawable.bsuir_logo),
            contentDescription = null,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFF38A3FF)),
            modifier = Modifier
                .width(168.dp)
                .graphicsLayer {
                    scaleX = logoScale
                    scaleY = logoScale
                    alpha = logoAlpha
                }
        )

        // 2. Hardware MP4 video layer (R.raw.intro_video)
        androidx.compose.ui.viewinterop.AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                android.view.TextureView(ctx).apply {
                    isOpaque = false
                    alpha = 0f
                    var mediaPlayer: android.media.MediaPlayer? = null
                    var introSurface: android.view.Surface? = null

                    fun applyCenterCropTransform(viewWidth: Int, viewHeight: Int, videoW: Int, videoH: Int) {
                        if (viewWidth <= 0 || viewHeight <= 0 || videoW <= 0 || videoH <= 0) return
                        val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
                        val videoRatio = videoW.toFloat() / videoH.toFloat()
                        val scaleX: Float
                        val scaleY: Float
                        if (videoRatio > viewRatio) {
                            scaleX = videoRatio / viewRatio
                            scaleY = 1f
                        } else {
                            scaleX = 1f
                            scaleY = viewRatio / videoRatio
                        }
                        val matrix = android.graphics.Matrix()
                        matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
                        setTransform(matrix)
                    }

                    surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(surfaceTexture: android.graphics.SurfaceTexture, width: Int, height: Int) {
                            try {
                                ctx.resources.openRawResourceFd(com.example.schedule.R.raw.intro_video)?.use { afd ->
                                    val mp = android.media.MediaPlayer()
                                    val surface = android.view.Surface(surfaceTexture)
                                    mediaPlayer = mp
                                    introSurface = surface
                                    mp.setSurface(surface)
                                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                    mp.isLooping = false
                                    mp.setVolume(0f, 0f)
                                    mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                        applyCenterCropTransform(width, height, vw, vh)
                                    }
                                    mp.setOnInfoListener { _, what, _ ->
                                        if (what == android.media.MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                            alpha = 1f
                                        }
                                        false
                                    }
                                    mp.setOnPreparedListener { player ->
                                        applyCenterCropTransform(width, height, player.videoWidth, player.videoHeight)
                                        player.start()
                                    }
                                    mp.setOnCompletionListener {
                                        isFadingOut = true
                                    }
                                    mp.setOnErrorListener { _, _, _ ->
                                        isFadingOut = true
                                        true
                                    }
                                    mp.prepareAsync()
                                }
                            } catch (_: Exception) {
                                isFadingOut = true
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(surfaceTexture: android.graphics.SurfaceTexture, width: Int, height: Int) {
                            mediaPlayer?.let { mp ->
                                applyCenterCropTransform(width, height, mp.videoWidth, mp.videoHeight)
                            }
                        }

                        override fun onSurfaceTextureDestroyed(surfaceTexture: android.graphics.SurfaceTexture): Boolean {
                            try {
                                mediaPlayer?.stop()
                            } catch (_: Exception) {}
                            try {
                                mediaPlayer?.release()
                            } catch (_: Exception) {}
                            try {
                                introSurface?.release()
                            } catch (_: Exception) {}
                            mediaPlayer = null
                            introSurface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surfaceTexture: android.graphics.SurfaceTexture) {
                            if (alpha < 1f) alpha = 1f
                        }
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MinimalistApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sharedPreferences = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    var showIntroVideo by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(sharedPreferences.getBoolean("intro_video_enabled", true))
    }
    LaunchedEffect(IntroVideoPreviewTrigger.requestReplay) {
        if (IntroVideoPreviewTrigger.requestReplay) {
            showIntroVideo = true
            IntroVideoPreviewTrigger.requestReplay = false
        }
    }
    val groupPrefs = remember { context.getSharedPreferences("group_prefs", android.content.Context.MODE_PRIVATE) }
    var selectedSubgroup by remember { mutableStateOf(groupPrefs.getInt("subgroup", 0)) }

    var isDarkTheme by remember { mutableStateOf(sharedPreferences.getBoolean("isDarkTheme", true)) }
    var systemDynamicThemeEnabled by remember {
        mutableStateOf(sharedPreferences.getBoolean("system_dynamic_theme_enabled", false))
    }

    var particlesEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("particlesEnabled", true)) }
    var particleSizeMultiplier by remember { mutableStateOf(sharedPreferences.getFloat("particleSizeMultiplier", 1f)) }
    var transitionsEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("transitionsEnabled", true)) }
    var transitionType by remember {
        mutableStateOf(
            runCatching { TransitionType.valueOf(sharedPreferences.getString("transitionType", "Slide") ?: "Slide") }
                .getOrDefault(TransitionType.Slide)
        )
    }
    var transitionSpeedMultiplier by remember { mutableStateOf(sharedPreferences.getFloat("transitionSpeedMultiplier", 1f)) }
    val GoogleSans = remember {
        androidx.compose.ui.text.font.FontFamily(
            androidx.compose.ui.text.font.Font(com.example.schedule.R.font.google_sans_regular, androidx.compose.ui.text.font.FontWeight.Normal),
            androidx.compose.ui.text.font.Font(com.example.schedule.R.font.google_sans_bold, androidx.compose.ui.text.font.FontWeight.Bold)
        )
    }
    LaunchedEffect(context, GoogleSans) {
        CustomFontManager.init(context, GoogleSans)
    }
    var fontFamily: androidx.compose.ui.text.font.FontFamily by remember { mutableStateOf(CustomFontManager.activeFontFamily) }
    LaunchedEffect(CustomFontManager.activeFontFamily) {
        fontFamily = CustomFontManager.activeFontFamily
    }
    var textSizeMultiplier by remember {
        mutableStateOf(sharedPreferences.getFloat("textSizeMultiplier", 1.25f).coerceIn(0.8f, 1.4f))
    }
    var isLoggedIn by remember { mutableStateOf(sharedPreferences.getBoolean("is_logged_in", false)) }
    var selectedGroup by remember { mutableStateOf(
        groupPrefs.getString("default_schedule_target", null)?.takeIf { it.isNotBlank() }
            ?: sharedPreferences.getString("selectedGroup", null)?.takeIf { it != "114001" && it.isNotBlank() }
            ?: sharedPreferences.getString("login_group", null)?.takeIf { it != "114001" && it.isNotBlank() }
            ?: ""
    ) }
    val scheduleBackStack = remember { androidx.compose.runtime.mutableStateListOf<String>() }

    androidx.compose.runtime.LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                fetchAndStoreStudentProfile(context)
                val hasDefaultSchedule = !groupPrefs.getString("default_schedule_target", null).isNullOrBlank()
                val syncedGroup = sharedPreferences.getString("login_group", null)?.takeIf { it.isNotBlank() }
                if (!hasDefaultSchedule && !syncedGroup.isNullOrBlank()) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        selectedGroup = syncedGroup
                    }
                }
            }
        }
    }
    if (!isLoggedIn) {
        Box(modifier = Modifier.fillMaxSize()) {
            MinLoginScreen(
                MinBg = Color(0xFF101116),
                MinBorder = Color(0xFF222222),
                MinTextPrimary = Color(0xFFEEEEEE),
                MinTextSecondary = Color(0xFF888888),
                isDarkTheme = true,
                onLoginSuccess = { gradebook, token ->
                    if (token.isBlank()) {
                        // Guest mode: clear all previous private data so personal grades/FIO are never exposed
                        NetworkClient.clearCookies(context)
                        sharedPreferences.edit()
                            .putBoolean("is_logged_in", true)
                            .remove("auth_token")
                            .remove("login_fio")
                            .remove("login_group")
                            .remove("login_photo")
                            .remove("login_desc")
                            .remove("cached_academic_progress")
                            .remove("cached_gradebook")
                            .remove("cached_profile")
                            .remove("gradebook_number")
                            .remove("saved_password")
                            .apply()
                        val existingGroup = groupPrefs.getString("default_schedule_target", null)?.takeIf { it.isNotBlank() }
                            ?: sharedPreferences.getString("selectedGroup", null)?.takeIf { it.isNotBlank() && it != "114001" }
                        selectedGroup = existingGroup ?: ""
                        isLoggedIn = true
                    } else {
                        val realGroup = sharedPreferences.getString("login_group", null)
                        val groupStr = if (!realGroup.isNullOrBlank()) realGroup else (if (gradebook.length >= 6) gradebook.take(6) else gradebook)
                        SecureAuthStorage.setAuthToken(context, token)
                        sharedPreferences.edit().putBoolean("is_logged_in", true)
                             .putString("gradebook", gradebook)
                             .remove("auth_token")
                             .putString("selectedGroup", groupStr)
                             .putString("login_group", groupStr)
                             .apply()
                        selectedGroup = groupStr
                        isLoggedIn = true
                    }
                }
            )
            if (showIntroVideo) {
                BsuirIntroVideoSplash(onFinished = { showIntroVideo = false })
            }
        }
        return
    }
    var customPrimaryColor by remember { mutableStateOf(sharedPreferences.getInt("customPrimaryColor", -1).let { if (it == -1) null else Color(it) }) }
    var customBackgroundColor by remember { mutableStateOf(sharedPreferences.getInt("customBackgroundColor", -1).let { if (it == -1) null else Color(it) }) }
    var customParticleColor by remember { mutableStateOf(sharedPreferences.getInt("customParticleColor", -1).let { if (it == -1) null else Color(it) }) }

    androidx.compose.runtime.LaunchedEffect(isDarkTheme) { sharedPreferences.edit().putBoolean("isDarkTheme", isDarkTheme).apply() }


    androidx.compose.runtime.LaunchedEffect(particlesEnabled) { sharedPreferences.edit().putBoolean("particlesEnabled", particlesEnabled).apply() }
    androidx.compose.runtime.LaunchedEffect(particleSizeMultiplier) { sharedPreferences.edit().putFloat("particleSizeMultiplier", particleSizeMultiplier).apply() }
    androidx.compose.runtime.LaunchedEffect(transitionsEnabled) { sharedPreferences.edit().putBoolean("transitionsEnabled", transitionsEnabled).apply() }
    androidx.compose.runtime.LaunchedEffect(transitionType) { sharedPreferences.edit().putString("transitionType", transitionType.name).apply() }
    androidx.compose.runtime.LaunchedEffect(transitionSpeedMultiplier) { sharedPreferences.edit().putFloat("transitionSpeedMultiplier", transitionSpeedMultiplier).apply() }
    androidx.compose.runtime.LaunchedEffect(customPrimaryColor) {
        sharedPreferences.edit().putInt("customPrimaryColor", customPrimaryColor?.toArgb() ?: -1).apply()
        ScheduleWidgetProvider.updateAllWidgets(context)
    }
    androidx.compose.runtime.LaunchedEffect(customBackgroundColor) {
        sharedPreferences.edit().putInt("customBackgroundColor", customBackgroundColor?.toArgb() ?: -1).apply()
        ScheduleWidgetProvider.updateAllWidgets(context)
    }
    androidx.compose.runtime.LaunchedEffect(customParticleColor) { sharedPreferences.edit().putInt("customParticleColor", customParticleColor?.toArgb() ?: -1).apply() }
    androidx.compose.runtime.LaunchedEffect(textSizeMultiplier) {
        sharedPreferences.edit().putFloat("textSizeMultiplier", textSizeMultiplier.coerceIn(0.8f, 1.4f)).commit()
    }
    androidx.compose.runtime.LaunchedEffect(selectedGroup) {
        if (selectedGroup.isNotBlank()) {
            sharedPreferences.edit().putString("selectedGroup", selectedGroup).apply()
            ScheduleWidgetProvider.updateAllWidgets(context)
        } else {
            sharedPreferences.edit().remove("selectedGroup").apply()
        }
    }
    androidx.compose.runtime.LaunchedEffect(isDarkTheme) {
        sharedPreferences.edit().putBoolean("isDarkTheme", isDarkTheme).apply()
        ScheduleWidgetProvider.updateAllWidgets(context)
    }
    
    var bgMode by remember { mutableStateOf(sharedPreferences.getString("bgMode", "Solid") ?: "Solid") }
    var bgImageUri by remember {
        val saved = sharedPreferences.getString("bgImageUri", null)
        val defaultBgFile = java.io.File(context.filesDir, "custom_background.png")
        val cleanSaved = saved?.substringBefore("?")
        val initialUri = if (cleanSaved != null && java.io.File(cleanSaved).exists()) {
            saved
        } else if (defaultBgFile.exists()) {
            defaultBgFile.absolutePath
        } else {
            saved
        }
        mutableStateOf(initialUri)
    }
    var bgBlur by remember { mutableStateOf(sharedPreferences.getFloat("bgBlur", 0f)) }
    var bgDim by remember { mutableStateOf(sharedPreferences.getFloat("bgDim", 0f)) }
    var bgEmoji by remember { mutableStateOf(sharedPreferences.getString("bgEmoji", "😎") ?: "😎") }
    var bgBrightness by remember { mutableStateOf(sharedPreferences.getFloat("bgBrightness", 0f)) }
    var bgContrast by remember { mutableStateOf(sharedPreferences.getFloat("bgContrast", 1f)) }
    var bgSaturation by remember { mutableStateOf(sharedPreferences.getFloat("bgSaturation", 1f)) }
    var bgWarmth by remember { mutableStateOf(sharedPreferences.getFloat("bgWarmth", 0f)) }
    var bgVideoUri by remember {
        val saved = sharedPreferences.getString("bgVideoUri", null)
        val defaultVideo = java.io.File(context.filesDir, "custom_background_video.mp4")
        val initial = if (saved != null && java.io.File(saved.substringBefore("?")).exists()) saved
            else if (defaultVideo.exists()) defaultVideo.absolutePath else null
        mutableStateOf(initial)
    }
    var bgVideoSpeed by remember { mutableStateOf(sharedPreferences.getFloat("bgVideoSpeed", 1.0f)) }
    var bgVideoMuted by remember { mutableStateOf(sharedPreferences.getBoolean("bgVideoMuted", true)) }
    var bgVideoZoom by remember { mutableStateOf(sharedPreferences.getFloat("bgVideoZoom", 1.0f)) }
    var bgVideoOffsetX by remember { mutableStateOf(sharedPreferences.getFloat("bgVideoOffsetX", 0.0f)) }
    var bgVideoOffsetY by remember { mutableStateOf(sharedPreferences.getFloat("bgVideoOffsetY", 0.0f)) }
    var bgVideoRotation by remember { mutableStateOf(sharedPreferences.getInt("bgVideoRotation", 0)) }
    var customButtonColorsEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("custom_button_colors_enabled", false)) }
    var customButtonBgColor by remember {
        mutableStateOf(sharedPreferences.getInt("custom_button_bg_color", -1).let { if (it == -1) null else Color(it) })
    }
    var customButtonTextColor by remember {
        mutableStateOf(sharedPreferences.getInt("custom_button_text_color", -1).let { if (it == -1) null else Color(it) })
    }
    var customInputColorsEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("custom_input_colors_enabled", false)) }
    var customInputBgColor by remember {
        mutableStateOf(sharedPreferences.getInt("custom_input_bg_color", -1).let { if (it == -1) null else Color(it) })
    }
    var customInputTextColor by remember {
        mutableStateOf(sharedPreferences.getInt("custom_input_text_color", -1).let { if (it == -1) null else Color(it) })
    }
    var navTabOrderRaw by remember { mutableStateOf(sharedPreferences.getString("nav_tab_order", "schedule,marks,notes,profile") ?: "schedule,marks,notes,profile") }
    var homeTabId by remember { mutableStateOf(sharedPreferences.getString("home_tab_id", "schedule") ?: "schedule") }
    var snowfallEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("snowfall_enabled", false)) }
    var snowfallAmount by remember { mutableStateOf(sharedPreferences.getFloat("snowfall_amount", 60f)) }
    var snowfallSize by remember { mutableStateOf(sharedPreferences.getFloat("snowfall_size", 1.0f)) }
    var snowfallFps by remember { mutableStateOf(sharedPreferences.getFloat("snowfall_fps", 60f)) }
    var snowfallSpeed by remember { mutableStateOf(sharedPreferences.getFloat("snowfall_speed", 1.0f)) }
    var snowfallInteractive by remember { mutableStateOf(sharedPreferences.getBoolean("snowfall_interactive", true)) }
    var snowfallAccel by remember { mutableStateOf(sharedPreferences.getBoolean("snowfall_accel", true)) }
    var snowfallDriftHeight by remember { mutableStateOf(sharedPreferences.getFloat("snowfall_drift_height", 0.22f)) }
    var snowfallAccumSpeed by remember { mutableStateOf(sharedPreferences.getFloat("snowfall_accum_speed", 1.5f)) }
    var garlandEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("garland_enabled", false)) }
    var garlandSpeed by remember { mutableStateOf(sharedPreferences.getFloat("garland_speed", 1.0f)) }
    var garlandSize by remember { mutableStateOf(sharedPreferences.getFloat("garland_size", 1.0f)) }
    var garlandFps by remember { mutableStateOf(sharedPreferences.getFloat("garland_fps", 60f)) }
    var beerEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("beer_enabled", false)) }
    var beerFillLevel by remember { mutableStateOf(sharedPreferences.getFloat("beer_fill_level", 0.78f)) }
    var beerBubbles by remember { mutableStateOf(sharedPreferences.getFloat("beer_bubbles", 65f)) }
    var beerAccel by remember { mutableStateOf(sharedPreferences.getBoolean("beer_accel", true)) }
    var beerDrinkEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("beer_drink_enabled", true)) }
    var beerRefillNonce by remember { mutableIntStateOf(sharedPreferences.getInt("beer_refill_nonce", 0)) }
    var driedFishEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("dried_fish_enabled", false)) }
    var driedFishSize by remember { mutableStateOf(sharedPreferences.getFloat("dried_fish_size", 1.0f)) }
    var materialKit3Enabled by remember { mutableStateOf(sharedPreferences.getBoolean("material_kit_3_enabled", true)) }

    androidx.compose.runtime.DisposableEffect(sharedPreferences) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            when (key) {
                "bgBrightness" -> bgBrightness = sp.getFloat("bgBrightness", 0f)
                "bgContrast" -> bgContrast = sp.getFloat("bgContrast", 1f)
                "bgSaturation" -> bgSaturation = sp.getFloat("bgSaturation", 1f)
                "bgWarmth" -> bgWarmth = sp.getFloat("bgWarmth", 0f)
                "bgVideoUri" -> bgVideoUri = sp.getString("bgVideoUri", null)
                "bgVideoSpeed" -> bgVideoSpeed = sp.getFloat("bgVideoSpeed", 1.0f)
                "bgVideoMuted" -> bgVideoMuted = sp.getBoolean("bgVideoMuted", true)
                "bgVideoZoom" -> bgVideoZoom = sp.getFloat("bgVideoZoom", 1.0f)
                "bgVideoOffsetX" -> bgVideoOffsetX = sp.getFloat("bgVideoOffsetX", 0.0f)
                "bgVideoOffsetY" -> bgVideoOffsetY = sp.getFloat("bgVideoOffsetY", 0.0f)
                "bgVideoRotation" -> bgVideoRotation = sp.getInt("bgVideoRotation", 0)
                "custom_button_colors_enabled" -> customButtonColorsEnabled = sp.getBoolean("custom_button_colors_enabled", false)
                "custom_button_bg_color" -> customButtonBgColor = sp.getInt("custom_button_bg_color", -1).let { if (it == -1) null else Color(it) }
                "custom_button_text_color" -> customButtonTextColor = sp.getInt("custom_button_text_color", -1).let { if (it == -1) null else Color(it) }
                "custom_input_colors_enabled" -> customInputColorsEnabled = sp.getBoolean("custom_input_colors_enabled", false)
                "custom_input_bg_color" -> customInputBgColor = sp.getInt("custom_input_bg_color", -1).let { if (it == -1) null else Color(it) }
                "custom_input_text_color" -> customInputTextColor = sp.getInt("custom_input_text_color", -1).let { if (it == -1) null else Color(it) }
                "nav_tab_order" -> navTabOrderRaw = sp.getString("nav_tab_order", "schedule,marks,notes,profile") ?: "schedule,marks,notes,profile"
                "home_tab_id" -> homeTabId = sp.getString("home_tab_id", "schedule") ?: "schedule"
                "snowfall_enabled" -> snowfallEnabled = sp.getBoolean("snowfall_enabled", false)
                "snowfall_amount" -> snowfallAmount = sp.getFloat("snowfall_amount", 60f)
                "snowfall_size" -> snowfallSize = sp.getFloat("snowfall_size", 1.0f)
                "snowfall_speed" -> snowfallSpeed = sp.getFloat("snowfall_speed", 1.0f)
                "snowfall_fps" -> snowfallFps = sp.getFloat("snowfall_fps", 60f)
                "snowfall_interactive" -> snowfallInteractive = sp.getBoolean("snowfall_interactive", true)
                "snowfall_accel" -> snowfallAccel = sp.getBoolean("snowfall_accel", true)
                "snowfall_drift_height" -> snowfallDriftHeight = sp.getFloat("snowfall_drift_height", 0.22f)
                "snowfall_accum_speed" -> snowfallAccumSpeed = sp.getFloat("snowfall_accum_speed", 1.5f)
                "garland_enabled" -> garlandEnabled = sp.getBoolean("garland_enabled", false)
                "garland_speed" -> garlandSpeed = sp.getFloat("garland_speed", 1.0f)
                "garland_size" -> garlandSize = sp.getFloat("garland_size", 1.0f)
                "garland_fps" -> garlandFps = sp.getFloat("garland_fps", 60f)
                "beer_enabled" -> beerEnabled = sp.getBoolean("beer_enabled", false)
                "beer_fill_level" -> beerFillLevel = sp.getFloat("beer_fill_level", 0.78f)
                "beer_bubbles" -> beerBubbles = sp.getFloat("beer_bubbles", 65f)
                "beer_accel" -> beerAccel = sp.getBoolean("beer_accel", true)
                "beer_drink_enabled" -> beerDrinkEnabled = sp.getBoolean("beer_drink_enabled", true)
                "beer_refill_nonce" -> beerRefillNonce = sp.getInt("beer_refill_nonce", 0)
                "dried_fish_enabled" -> driedFishEnabled = sp.getBoolean("dried_fish_enabled", false)
                "dried_fish_size" -> driedFishSize = sp.getFloat("dried_fish_size", 1.0f)
                "material_kit_3_enabled" -> materialKit3Enabled = sp.getBoolean("material_kit_3_enabled", true)
            }
        }
        sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    androidx.compose.runtime.LaunchedEffect(bgMode) { sharedPreferences.edit().putString("bgMode", bgMode).apply() }
    androidx.compose.runtime.LaunchedEffect(bgImageUri) { sharedPreferences.edit().putString("bgImageUri", bgImageUri).apply() }
    androidx.compose.runtime.LaunchedEffect(bgBlur) { sharedPreferences.edit().putFloat("bgBlur", bgBlur).apply() }
    androidx.compose.runtime.LaunchedEffect(bgDim) { sharedPreferences.edit().putFloat("bgDim", bgDim).apply() }
    androidx.compose.runtime.LaunchedEffect(bgEmoji) { sharedPreferences.edit().putString("bgEmoji", bgEmoji).apply() }

    var styleType by remember { mutableStateOf(
        when (sharedPreferences.getString("styleType", "Minimal")) {
            "Techno" -> StyleType.Techno
            else -> StyleType.Minimal
        }
    ) }
    androidx.compose.runtime.LaunchedEffect(styleType) {
        sharedPreferences.edit().putString("styleType", styleType.name).apply()
        ScheduleWidgetProvider.updateAllWidgets(context)
    }

    var navMode by remember { mutableStateOf(
        when (sharedPreferences.getString("navMode", "Buttons")) {
            "Hold" -> NavigationMode.Hold
            "Swipe" -> NavigationMode.Swipe
            else -> NavigationMode.Buttons
        }
    ) }
    androidx.compose.runtime.LaunchedEffect(navMode) { sharedPreferences.edit().putString("navMode", navMode.name).apply() }

    val isTechnoStyle = styleType == StyleType.Techno
    val systemIsDark = androidx.compose.foundation.isSystemInDarkTheme()
    val effectiveIsDarkTheme = if (systemDynamicThemeEnabled && !isTechnoStyle) systemIsDark else isDarkTheme
    val activeDynamicColorScheme = if (systemDynamicThemeEnabled && !isTechnoStyle) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            if (effectiveIsDarkTheme) androidx.compose.material3.dynamicDarkColorScheme(context)
            else androidx.compose.material3.dynamicLightColorScheme(context)
        } else {
            if (effectiveIsDarkTheme) {
                androidx.compose.material3.darkColorScheme(
                    primary = Color(0xFFD0BCFF),
                    secondary = Color(0xFFCCC2DC),
                    tertiary = Color(0xFFEFB8C8)
                )
            } else {
                androidx.compose.material3.lightColorScheme(
                    primary = Color(0xFF6650A4),
                    secondary = Color(0xFF625B71),
                    tertiary = Color(0xFF7D5260)
                )
            }
        }
    } else {
        null
    }

    val actualBg = if (isTechnoStyle) Color(0xFF000000)
        else if (activeDynamicColorScheme != null) activeDynamicColorScheme.background
        else customBackgroundColor ?: if (effectiveIsDarkTheme) AppleTokens.Tile1 else AppleTokens.Parchment

    val MinBg = if (isTechnoStyle) Color.Transparent
        else if (bgMode == "Solid") actualBg else Color.Transparent

    val MinCardBg = if (isTechnoStyle) Color.Transparent
        else if (activeDynamicColorScheme != null) {
            androidx.compose.ui.graphics.lerp(activeDynamicColorScheme.surface, activeDynamicColorScheme.surfaceVariant, 0.55f)
        }
        else if (customInputColorsEnabled && customInputBgColor != null) customInputBgColor ?: AppleTokens.Tile2
        else if (effectiveIsDarkTheme) AppleTokens.Tile2 else AppleTokens.CanvasWhite

    val MinBorder = if (isTechnoStyle) Color(0xFF00FF41).copy(alpha = 0.25f)
        else if (activeDynamicColorScheme != null) activeDynamicColorScheme.outlineVariant
        else if (effectiveIsDarkTheme) AppleTokens.HairlineDark else AppleTokens.HairlineLight

    val MinTextPrimary = if (styleType == StyleType.Techno) Color(0xFF00FF41)
        else if (activeDynamicColorScheme != null) activeDynamicColorScheme.onBackground
        else customPrimaryColor ?: if (effectiveIsDarkTheme) AppleTokens.BodyOnDark else AppleTokens.Ink

    val MinTextSecondary = if (styleType == StyleType.Techno) Color(0xFF00AA22)
        else if (activeDynamicColorScheme != null) activeDynamicColorScheme.onSurfaceVariant
        else if (effectiveIsDarkTheme) AppleTokens.BodyMutedDark else AppleTokens.InkSecondary

    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            var context = view.context
            while (context is android.content.ContextWrapper) {
                if (context is android.app.Activity) break
                context = context.baseContext
            }
            val window = (context as? android.app.Activity)?.window
            if (window != null) {
                applyEdgeToEdgeWindow(window)
                androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !effectiveIsDarkTheme
                androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !effectiveIsDarkTheme

                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
        }
    }
    // Apple signature single interactive blue accent: Action Blue (#0066cc) / Sky Link Blue on dark (#2997ff)
    val MinAccent = if (styleType == StyleType.Techno) Color(0xFF00FF41)
        else if (activeDynamicColorScheme != null) activeDynamicColorScheme.primary
        else customPrimaryColor ?: if (effectiveIsDarkTheme) AppleTokens.SkyLinkBlue else AppleTokens.ActionBlue

    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val orderedTabs = remember(navTabOrderRaw) { parseAppTabOrder(navTabOrderRaw) }
    val homeTab = remember(homeTabId) { findAppTabById(homeTabId) }
    val homePageIndex = orderedTabs.indexOf(homeTab).coerceAtLeast(0)
    val items = orderedTabs.map { it.title }
    val icons = orderedTabs.map { tab ->
        when (tab) {
            AppTab.Schedule -> Icons.Outlined.DateRange
            AppTab.Marks -> Icons.Outlined.CheckCircle
            AppTab.Notes -> Icons.Outlined.Edit
            AppTab.Profile -> Icons.Outlined.Person
        }
    }
    val filledIcons = orderedTabs.map { tab ->
        when (tab) {
            AppTab.Schedule -> Icons.Filled.DateRange
            AppTab.Marks -> Icons.Filled.CheckCircle
            AppTab.Notes -> Icons.Filled.Edit
            AppTab.Profile -> Icons.Filled.Person
        }
    }

    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = homePageIndex,
        pageCount = { orderedTabs.size }
    )
    val coroutineScope = rememberCoroutineScope()
    var showCampusFinder by remember { mutableStateOf(false) }
    var showCustomization by remember { mutableStateOf(false) }
    var activeProfileSubscreen by remember { mutableStateOf<(@Composable (onClose: () -> Unit) -> Unit)?>(null) }

    // Multi-level Back Navigation System:
    // Level 1: If not on home tab, return to home tab
    // Level 0: Double-tap back on home tab to exit cleanly
    var lastBackPressTime by remember { mutableStateOf(0L) }
    androidx.activity.compose.BackHandler(enabled = true) {
        if (pagerState.currentPage != homePageIndex) {
            coroutineScope.launch {
                if (transitionsEnabled) {
                    pagerState.animateScrollToPage(
                        page = homePageIndex,
                        animationSpec = tween((400 / transitionSpeedMultiplier).toInt())
                    )
                } else {
                    pagerState.scrollToPage(homePageIndex)
                }
            }
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackPressTime < 2000L) {
                (context as? android.app.Activity)?.finish()
            } else {
                lastBackPressTime = now
                android.widget.Toast.makeText(context, "Нажмите назад еще раз для выхода", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val appContent = @Composable {
        var showRadialMenu by remember { mutableStateOf(false) }
        var radialTouchPosition by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
        var touchChargeOffset by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
        val touchChargeAnim = remember { androidx.compose.animation.core.Animatable(0f) }

        val rootModifier = if (navMode == NavigationMode.Hold) {
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown(pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            touchChargeOffset = down.position
                            val job = coroutineScope.launch {
                                touchChargeAnim.snapTo(0f)
                                touchChargeAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 480, easing = LinearEasing)
                                )
                            }
                            val result = withTimeoutOrNull(480L) {
                                while (true) {
                                    val event = awaitPointerEvent(pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        return@withTimeoutOrNull false
                                    }
                                    val dist = kotlin.math.hypot((change.position.x - down.position.x).toDouble(), (change.position.y - down.position.y).toDouble())
                                    if (dist > 55.0) {
                                        return@withTimeoutOrNull false
                                    }
                                }
                                true
                            }
                            val isLongPress = (result == null)
                            job.cancel()
                            if (isLongPress) {
                                AppHapticManager.playClick()
                                radialTouchPosition = down.position
                                showRadialMenu = true
                                while (true) {
                                    val event = awaitPointerEvent(pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    event.changes.forEach { it.consume() }
                                    if (event.changes.none { it.pressed }) break
                                }
                            }
                            touchChargeOffset = null
                            coroutineScope.launch {
                                touchChargeAnim.snapTo(0f)
                            }
                        }
                    }
                }
        } else {
            Modifier.fillMaxSize()
        }

        Box(
            modifier = rootModifier.snowTouchPassthrough(enabled = snowfallEnabled && snowfallInteractive && snowfallDriftHeight >= 0.005f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
            val isCoveredByOverlay = showCustomization || showCampusFinder || activeProfileSubscreen != null

            val activeVideoUri = bgVideoUri
            if (bgMode == "Video" && activeVideoUri != null && styleType != StyleType.Techno) {
                VideoWallpaperBackground(
                    videoUriOrPath = activeVideoUri,
                    brightness = bgBrightness,
                    contrast = bgContrast,
                    saturation = bgSaturation,
                    warmth = bgWarmth,
                    blur = bgBlur,
                    dim = bgDim,
                    speed = bgVideoSpeed,
                    muted = bgVideoMuted,
                    zoom = bgVideoZoom,
                    offsetXNorm = bgVideoOffsetX,
                    offsetYNorm = bgVideoOffsetY,
                    rotationDeg = bgVideoRotation,
                    isPaused = isCoveredByOverlay,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (bgMode == "Gallery" && bgImageUri != null) {
                val imageModel = remember(bgImageUri) {
                    val cleanPath = bgImageUri?.substringBefore("?")
                    val targetFile = if (cleanPath != null) java.io.File(cleanPath) else null
                    if (targetFile != null && targetFile.exists()) targetFile else bgImageUri
                }
                val colorMatrixFilter = remember(bgBrightness, bgContrast, bgSaturation, bgWarmth) {
                    androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                        buildBgColorMatrix(bgBrightness, bgContrast, bgSaturation, bgWarmth)
                    )
                }
                val bgRequest = remember(bgImageUri, imageModel) {
                    ImageRequest.Builder(context)
                        .data(imageModel)
                        .memoryCacheKey(bgImageUri)
                        .diskCacheKey(bgImageUri)
                        .crossfade(false)
                        .build()
                }
                androidx.compose.runtime.key(bgImageUri) {
                    coil.compose.AsyncImage(
                        model = bgRequest,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().let { if (bgBlur > 0f) it.blur((bgBlur * 50).dp) else it },
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        colorFilter = colorMatrixFilter
                    )
                }
                if (bgDim > 0f) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = bgDim)))
                }
            } else if (bgMode == "Solid" || (bgMode == "Gallery" && bgImageUri == null) || (bgMode == "Video" && bgVideoUri == null)) {
                Box(modifier = Modifier.fillMaxSize().background(if (styleType == StyleType.Techno) Color.Transparent else actualBg))

            } else if (bgMode == "Gradient" && styleType != StyleType.Techno) {
                DynamicGradientBackground(accentColor = MinAccent, bgColor = if (effectiveIsDarkTheme) Color(0xFF101116) else Color(0xFFFAFAFA), isDarkTheme = effectiveIsDarkTheme)
                if (bgDim > 0f) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = bgDim)))
                }
            }

            // Techno: scanline overlay
            if (styleType == StyleType.Techno) {
                ScanlineOverlay()
            }
            }
            
            Scaffold(
                bottomBar = {
                    if (navMode == NavigationMode.Buttons) {
                        val selectedItem = pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 24.dp, end = 24.dp, bottom = 12.dp)
                                .navigationBarsPadding(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (styleType == StyleType.Techno) {
                                    // ASCII terminal nav bar
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .background(Color(0xFF0D0D0D).copy(alpha = 0.97f))
                                            .border(1.dp, MinTextPrimary.copy(alpha = 0.8f)),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        val labels = orderedTabs.map { it.technoLabel }
                                        items.forEachIndexed { index, _ ->
                                            val isSelected = selectedItem == index
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 56.dp)
                                                    .border(if (isSelected) 1.dp else 0.dp, if (isSelected) MinTextPrimary else Color.Transparent)
                                                    .clickable {
                                                        AppHapticManager.playClick()
                                                        coroutineScope.launch { pagerState.scrollToPage(index) }
                                                    }
                                                    .padding(horizontal = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                AutoResizedText(
                                                    text = if (isSelected) "> ${labels[index]}" else labels[index],
                                                    fontFamily = vt323FontFamily,
                                                    fontSize = 16.sp,
                                                    minFontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) MinTextPrimary else MinTextSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                } else if (materialKit3Enabled) {
                                    // Android 16 Material 3 Expressive Floating Navigation Bar
                                    val dockBg = if (effectiveIsDarkTheme) {
                                        Color(0xFF1D2027).copy(alpha = 0.90f)
                                    } else {
                                        Color(0xFFEEF1F8).copy(alpha = 0.94f)
                                    }
                                    val dockBorder = if (effectiveIsDarkTheme) {
                                        Color.White.copy(alpha = 0.08f)
                                    } else {
                                        Color.Black.copy(alpha = 0.07f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(66.dp)
                                            .shadow(
                                                elevation = if (effectiveIsDarkTheme) 14.dp else 8.dp,
                                                shape = CircleShape,
                                                spotColor = Color.Black.copy(alpha = 0.25f),
                                                ambientColor = Color.Black.copy(alpha = 0.12f)
                                            )
                                            .clip(CircleShape)
                                            .background(dockBg)
                                            .border(0.8.dp, dockBorder, CircleShape)
                                            .padding(horizontal = 6.dp)
                                    ) {
                                        // Animated Material 3 Expressive Active Pill Indicator (62dp x 38dp)
                                        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                            val tabWidth = maxWidth / items.size
                                            val indicatorOffset by androidx.compose.animation.core.animateDpAsState(
                                                targetValue = tabWidth * selectedItem,
                                                animationSpec = androidx.compose.animation.core.spring(
                                                    dampingRatio = 0.72f,
                                                    stiffness = 420f
                                                ),
                                                label = "m3NavIndicator"
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = indicatorOffset)
                                                    .width(tabWidth)
                                                    .fillMaxHeight(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 62.dp, height = 38.dp)
                                                        .clip(CircleShape)
                                                        .background(MinAccent.copy(alpha = if (effectiveIsDarkTheme) 0.26f else 0.18f))
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            items.forEachIndexed { index, item ->
                                                val isSelected = selectedItem == index
                                                val iconScale by animateFloatAsState(
                                                    targetValue = if (isSelected) 1.08f else 0.96f,
                                                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 520f),
                                                    label = "m3NavIconScale_$index"
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .clickable(
                                                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                            indication = null,
                                                            onClick = {
                                                                AppHapticManager.playClick()
                                                                coroutineScope.launch {
                                                                    if (transitionsEnabled) {
                                                                        pagerState.animateScrollToPage(
                                                                            page = index,
                                                                            animationSpec = tween((500 / transitionSpeedMultiplier).toInt())
                                                                        )
                                                                    } else {
                                                                        pagerState.scrollToPage(index)
                                                                    }
                                                                }
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSelected) filledIcons[index] else icons[index],
                                                        contentDescription = item,
                                                        modifier = Modifier.size(25.dp).scale(iconScale),
                                                        tint = if (isSelected) MinAccent else MinTextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Classic floating bubble nav bar ("как было")
                                    Box(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                                        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                            val tabWidth = maxWidth / items.size
                                            val indicatorOffset by androidx.compose.animation.core.animateDpAsState(
                                                targetValue = tabWidth * selectedItem,
                                                animationSpec = androidx.compose.animation.core.spring(
                                                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                                    stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                                                )
                                            )
                                            Box(
                                                modifier = Modifier.offset(x = indicatorOffset).width(tabWidth).fillMaxHeight(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 64.dp, height = 48.dp)
                                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                                                        .background(MinAccent.copy(alpha = 0.22f))
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            items.forEachIndexed { index, item ->
                                                val isSelected = selectedItem == index
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .clickable(
                                                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                            indication = null,
                                                            onClick = {
                                                                AppHapticManager.playClick()
                                                                coroutineScope.launch {
                                                                    if (transitionsEnabled) {
                                                                        pagerState.animateScrollToPage(
                                                                            page = index,
                                                                            animationSpec = tween((500 / transitionSpeedMultiplier).toInt())
                                                                        )
                                                                    } else {
                                                                        pagerState.scrollToPage(index)
                                                                    }
                                                                }
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        icons[index],
                                                        contentDescription = item,
                                                        modifier = Modifier.size(28.dp),
                                                        tint = if (isSelected) MinTextPrimary else MinTextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } // end else (Minimal nav bar)
                                if (styleType == StyleType.Minimal) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        items.indices.forEach { index ->
                                            val isSelected = selectedItem == index
                                            val color by androidx.compose.animation.animateColorAsState(if (isSelected) MinTextPrimary else MinTextSecondary.copy(alpha = 0.3f))
                                            val size by androidx.compose.animation.core.animateDpAsState(if (isSelected) 6.dp else 4.dp)
                                            Box(
                                                modifier = Modifier
                                                    .size(size)
                                                    .clip(CircleShape)
                                                    .background(color)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                containerColor = Color.Transparent
            ) { paddingValues ->
                Box(modifier = Modifier.padding(paddingValues).fillMaxSize().background(Color.Transparent)) {
                androidx.compose.foundation.pager.HorizontalPager(
                    state = pagerState,
                    beyondBoundsPageCount = 1,
                    userScrollEnabled = (navMode == NavigationMode.Swipe),
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    Box(modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (transitionsEnabled && transitionType != TransitionType.Slide) {
                                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                when (transitionType) {
                                    TransitionType.Slide -> Unit
                                    TransitionType.Fade -> {
                                        alpha = (1f - kotlin.math.abs(pageOffset)).coerceIn(0f, 1f)
                                    }
                                    TransitionType.Scale -> {
                                        val s = (1f - (kotlin.math.abs(pageOffset) * 0.25f)).coerceIn(0f, 1f)
                                        scaleX = s
                                        scaleY = s
                                        alpha = (1f - kotlin.math.abs(pageOffset)).coerceIn(0f, 1f)
                                    }
                                    TransitionType.Cube -> {
                                        cameraDistance = 12f * density
                                        val clampedOffset = pageOffset.coerceIn(-1f, 1f)
                                        rotationY = clampedOffset * 90f
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                                            pivotFractionX = if (clampedOffset > 0) 0f else 1f,
                                            pivotFractionY = 0.5f
                                        )
                                        alpha = (1f - kotlin.math.abs(clampedOffset) * 0.4f).coerceIn(0f, 1f)
                                    }
                                    TransitionType.Flip -> {
                                        cameraDistance = 12f * density
                                        val clampedOffset = pageOffset.coerceIn(-1f, 1f)
                                        rotationY = clampedOffset * 180f
                                        alpha = if (kotlin.math.abs(clampedOffset) > 0.5f) 0f else 1f
                                    }
                                }
                            }
                        }
                    ) {
                        when (orderedTabs.getOrElse(page) { AppTab.Schedule }) {
                            AppTab.Schedule -> MinScheduleScreen(MinBg, actualBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, MinAccent, effectiveIsDarkTheme, selectedGroup, { selectedGroup = it }, selectedSubgroup, { selectedSubgroup = it; groupPrefs.edit().putInt("subgroup", it).apply() }, onOpenCampusFinder = { showCampusFinder = true }, isActiveTab = pagerState.currentPage == page, navigationBackStack = scheduleBackStack)
                            AppTab.Marks -> MinMarksScreen(MinBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, MinAccent, effectiveIsDarkTheme, onBack = {})
                            AppTab.Notes -> MinNotesScreen(MinBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, MinAccent, selectedGroup = selectedGroup, isDarkTheme = effectiveIsDarkTheme)
                            AppTab.Profile -> MinProfileScreen(MinBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, effectiveIsDarkTheme, MinAccent, particlesEnabled, particleSizeMultiplier, transitionsEnabled, transitionType, transitionSpeedMultiplier, fontFamily, textSizeMultiplier, bgMode, bgImageUri, bgBlur, bgDim, bgEmoji, customParticleColor, {
                                if (systemDynamicThemeEnabled) {
                                    systemDynamicThemeEnabled = false
                                    sharedPreferences.edit().putBoolean("system_dynamic_theme_enabled", false).apply()
                                }
                                isDarkTheme = !isDarkTheme
                                customPrimaryColor = null
                                customBackgroundColor = null
                                customParticleColor = null
                                sharedPreferences.edit().remove("customPrimaryColor").remove("customBackgroundColor").remove("customParticleColor").apply()
                            }, { customPrimaryColor = it }, { particlesEnabled = it }, { particleSizeMultiplier = it }, { transitionsEnabled = it }, { transitionType = it }, { transitionSpeedMultiplier = it }, { fontFamily = it }, {
                                val clamped = it.coerceIn(0.8f, 1.4f)
                                textSizeMultiplier = clamped
                                sharedPreferences.edit().putFloat("textSizeMultiplier", clamped).commit()
                            }, {
                                if (it != null && systemDynamicThemeEnabled) {
                                    systemDynamicThemeEnabled = false
                                    sharedPreferences.edit().putBoolean("system_dynamic_theme_enabled", false).apply()
                                }
                                customPrimaryColor = it
                            }, {
                                if (it != null && systemDynamicThemeEnabled) {
                                    systemDynamicThemeEnabled = false
                                    sharedPreferences.edit().putBoolean("system_dynamic_theme_enabled", false).apply()
                                }
                                customBackgroundColor = it
                                if (it != null) {
                                    isDarkTheme = it.luminance() < 0.5f
                                }
                            }, { bgMode = it }, { bgImageUri = it }, { bgBlur = it }, { bgDim = it }, { bgEmoji = it }, { customParticleColor = it }, { styleType = it },
                            navMode = navMode,
                            onNavModeChange = { navMode = it },
                            systemDynamicThemeEnabled = systemDynamicThemeEnabled,
                            onSystemDynamicThemeChange = { enabled ->
                                systemDynamicThemeEnabled = enabled
                                sharedPreferences.edit().putBoolean("system_dynamic_theme_enabled", enabled).apply()
                                if (enabled && styleType == StyleType.Techno) {
                                    styleType = StyleType.Minimal
                                }
                            },
                            onOpenCustomization = { showCustomization = true },
                            onOpenProfileSubscreen = { content -> activeProfileSubscreen = content })
                        }
                    }
                }
            }
        }

        if (snowfallEnabled) {
            val isPhotoBg = (bgMode == "Gallery" && bgImageUri != null || bgMode == "Video" && bgVideoUri != null) && styleType != StyleType.Techno
            val snowBgIsLight = when {
                styleType == StyleType.Techno -> false
                isPhotoBg -> false
                bgMode == "Gradient" -> !effectiveIsDarkTheme
                else -> actualBg.luminance() > 0.50f
            }
            val bottomShelfOffset = when {
                navMode != NavigationMode.Buttons -> 0.dp
                styleType == StyleType.Techno -> 68.dp
                else -> 84.dp
            }
            InteractiveSnowOverlay(
                amount = snowfallAmount,
                sizeMultiplier = snowfallSize,
                speedMultiplier = snowfallSpeed,
                targetFps = snowfallFps.toInt(),
                isLightBackground = snowBgIsLight,
                isPhotoBackground = isPhotoBg,
                interactiveEnabled = snowfallInteractive,
                accelerometerEnabled = snowfallAccel,
                driftHeightRatio = snowfallDriftHeight,
                accumulationSpeed = snowfallAccumSpeed,
                bottomPanelOffsetDp = bottomShelfOffset,
                modifier = Modifier.fillMaxSize().zIndex(200f)
            )
        }

        if (beerEnabled) {
            BeerScreenOverlay(
                fillLevel = beerFillLevel,
                bubbleCount = beerBubbles.toInt(),
                accelerometerEnabled = beerAccel,
                drinkEnabled = beerDrinkEnabled,
                refillNonce = beerRefillNonce,
                modifier = Modifier.fillMaxSize().zIndex(198f)
            )
        }

        if (driedFishEnabled) {
            val isPhotoBgForFish = (bgMode == "Gallery" && bgImageUri != null || bgMode == "Video" && bgVideoUri != null) && styleType != StyleType.Techno
            val fishBgIsLight = when {
                styleType == StyleType.Techno -> false
                isPhotoBgForFish -> false
                bgMode == "Gradient" -> !effectiveIsDarkTheme
                else -> actualBg.luminance() > 0.50f
            }
            DriedFishGarlandOverlay(
                sizeMultiplier = driedFishSize,
                accelerometerEnabled = beerAccel,
                isLightBackground = fishBgIsLight,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .zIndex(212f)
            )
        } else if (garlandEnabled) {
            val isPhotoBgForGarland = bgMode == "Gallery" && bgImageUri != null && styleType != StyleType.Techno
            val garlandBgIsLight = when {
                styleType == StyleType.Techno -> false
                isPhotoBgForGarland -> false
                bgMode == "Gradient" -> !effectiveIsDarkTheme
                else -> actualBg.luminance() > 0.50f
            }
            GarlandOverlay(
                speedMultiplier = garlandSpeed,
                sizeMultiplier = garlandSize,
                targetFps = garlandFps.toInt(),
                isLightBackground = garlandBgIsLight,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .zIndex(210f)
            )
        }

        if (navMode == NavigationMode.Hold) {
            AppleTouchChargingAura(
                touchOffset = touchChargeOffset,
                progress = touchChargeAnim.value,
                isDarkTheme = effectiveIsDarkTheme,
                accentColor = MinAccent
            )

            AppleRadialMenu(
                isOpen = showRadialMenu,
                onDismiss = { showRadialMenu = false },
                items = orderedTabs.mapIndexed { idx, tab ->
                    RadialNavMenuItem(tab.title, icons[idx], idx)
                },
                selectedIndex = pagerState.currentPage,
                onSelectIndex = { index ->
                    if (index != pagerState.currentPage) {
                        coroutineScope.launch {
                            if (transitionsEnabled) {
                                val duration = ((420f / transitionSpeedMultiplier.coerceAtLeast(0.5f)).toInt()).coerceIn(150, 1000)
                                pagerState.animateScrollToPage(
                                    page = index,
                                    animationSpec = tween(
                                        durationMillis = duration,
                                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                                    )
                                )
                            } else {
                                pagerState.scrollToPage(index)
                            }
                        }
                    }
                },
                isDarkTheme = effectiveIsDarkTheme,
                accentColor = MinAccent,
                touchPosition = radialTouchPosition
            )
        }

        if (activeProfileSubscreen != null) {
            val subscreenSolidBg = if (MinBg == Color.Transparent) {
                if (effectiveIsDarkTheme) Color(0xFF0E0F14) else Color(0xFFF6F6F9)
            } else MinBg
            androidx.activity.compose.BackHandler(onBack = { activeProfileSubscreen = null })
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(185f)
                    .background(subscreenSolidBg)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                activeProfileSubscreen?.invoke { activeProfileSubscreen = null }
            }
        }

        if (showCustomization) {
            androidx.activity.compose.BackHandler(onBack = { showCustomization = false })
            Box(modifier = Modifier.fillMaxSize().zIndex(190f)) {
                MinCustomizationView(
                    MinBg = MinBg,
                    MinBorder = MinBorder,
                    MinTextPrimary = MinTextPrimary,
                    MinTextSecondary = MinTextSecondary,
                    isDarkTheme = effectiveIsDarkTheme,
                    currentAccent = MinAccent,
                    particlesEnabled = particlesEnabled,
                    particleSizeMultiplier = particleSizeMultiplier,
                    transitionsEnabled = transitionsEnabled,
                    transitionType = transitionType,
                    transitionSpeedMultiplier = transitionSpeedMultiplier,
                    fontFamily = fontFamily ?: CustomFontManager.activeFontFamily,
                    textSizeMultiplier = textSizeMultiplier,
                    bgMode = bgMode,
                    bgImageUri = bgImageUri,
                    bgBlur = bgBlur,
                    bgDim = bgDim,
                    bgEmoji = bgEmoji,
                    customParticleColor = customParticleColor,
                    onThemeToggle = {
                        if (systemDynamicThemeEnabled) {
                            systemDynamicThemeEnabled = false
                            sharedPreferences.edit().putBoolean("system_dynamic_theme_enabled", false).apply()
                        }
                        isDarkTheme = !isDarkTheme
                        customPrimaryColor = null
                        customBackgroundColor = null
                        customParticleColor = null
                        sharedPreferences.edit().remove("customPrimaryColor").remove("customBackgroundColor").remove("customParticleColor").apply()
                    },
                    onAccentChange = { customPrimaryColor = it },
                    onParticlesToggle = { particlesEnabled = it },
                    onParticleSizeChange = { particleSizeMultiplier = it },
                    onTransitionsToggle = { transitionsEnabled = it },
                    onTransitionTypeChange = { transitionType = it },
                    onTransitionSpeedChange = { transitionSpeedMultiplier = it },
                    onFontChange = { fontFamily = it },
                    onTextSizeChange = {
                        val clamped = it.coerceIn(0.8f, 1.4f)
                        textSizeMultiplier = clamped
                        sharedPreferences.edit().putFloat("textSizeMultiplier", clamped).commit()
                    },
                    onPrimaryColorChange = {
                        if (it != null && systemDynamicThemeEnabled) {
                            systemDynamicThemeEnabled = false
                            sharedPreferences.edit().putBoolean("system_dynamic_theme_enabled", false).apply()
                        }
                        customPrimaryColor = it
                    },
                    onBackgroundColorChange = {
                        if (it != null && systemDynamicThemeEnabled) {
                            systemDynamicThemeEnabled = false
                            sharedPreferences.edit().putBoolean("system_dynamic_theme_enabled", false).apply()
                        }
                        customBackgroundColor = it
                        if (it != null) {
                            isDarkTheme = it.luminance() < 0.5f
                        }
                    },
                    onBgModeChange = { bgMode = it },
                    onBgImageUriChange = { bgImageUri = it },
                    onBgBlurChange = { bgBlur = it },
                    onBgDimChange = { bgDim = it },
                    onBgEmojiChange = { bgEmoji = it },
                    onParticleColorChange = { customParticleColor = it },
                    onStyleChange = { styleType = it },
                    navMode = navMode,
                    onNavModeChange = { navMode = it },
                    systemDynamicThemeEnabled = systemDynamicThemeEnabled,
                    onSystemDynamicThemeChange = { enabled ->
                        systemDynamicThemeEnabled = enabled
                        sharedPreferences.edit().putBoolean("system_dynamic_theme_enabled", enabled).apply()
                        if (enabled && styleType == StyleType.Techno) {
                            styleType = StyleType.Minimal
                        }
                    },
                    onBack = { showCustomization = false }
                )
            }
        }

        if (showCampusFinder) {
            CampusFinderScreen(
                isDarkTheme = effectiveIsDarkTheme,
                MinBorder = MinBorder,
                MinTextPrimary = MinTextPrimary,
                MinTextSecondary = MinTextSecondary,
                MinAccent = MinAccent,
                onDismiss = { showCampusFinder = false },
                modifier = Modifier.fillMaxSize().zIndex(300f)
            )
        }
    }
    } // closes appContent lambda

    val currentDensity = androidx.compose.ui.platform.LocalDensity.current
    val currentTypography = androidx.compose.material3.MaterialTheme.typography
    val activeFontFamily = if (styleType == StyleType.Techno && CustomFontManager.activeFontId == CustomFontManager.FONT_GOOGLE_SANS) {
        vt323FontFamily
    } else {
        CustomFontManager.activeFontFamily
    }
    val appTypography = androidx.compose.material3.Typography(
        displayLarge = currentTypography.displayLarge.copy(fontFamily = activeFontFamily),
        displayMedium = currentTypography.displayMedium.copy(fontFamily = activeFontFamily),
        displaySmall = currentTypography.displaySmall.copy(fontFamily = activeFontFamily),
        headlineLarge = currentTypography.headlineLarge.copy(fontFamily = activeFontFamily),
        headlineMedium = currentTypography.headlineMedium.copy(fontFamily = activeFontFamily),
        headlineSmall = currentTypography.headlineSmall.copy(fontFamily = activeFontFamily),
        titleLarge = currentTypography.titleLarge.copy(fontFamily = activeFontFamily),
        titleMedium = currentTypography.titleMedium.copy(fontFamily = activeFontFamily),
        titleSmall = currentTypography.titleSmall.copy(fontFamily = activeFontFamily),
        bodyLarge = currentTypography.bodyLarge.copy(fontFamily = activeFontFamily),
        bodyMedium = currentTypography.bodyMedium.copy(fontFamily = activeFontFamily),
        bodySmall = currentTypography.bodySmall.copy(fontFamily = activeFontFamily),
        labelLarge = currentTypography.labelLarge.copy(fontFamily = activeFontFamily),
        labelMedium = currentTypography.labelMedium.copy(fontFamily = activeFontFamily),
        labelSmall = currentTypography.labelSmall.copy(fontFamily = activeFontFamily)
    )

    val effectiveButtonBg = if (customButtonColorsEnabled) (customButtonBgColor ?: MinAccent) else MinAccent
    val effectiveButtonText = if (customButtonColorsEnabled) {
        customButtonTextColor ?: if (effectiveButtonBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
    } else {
        if (effectiveButtonBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
    }
    val effectiveInputBg = if (customInputColorsEnabled) (customInputBgColor ?: Color.Unspecified) else Color.Unspecified
    val effectiveInputText = if (customInputColorsEnabled && customInputTextColor != null) {
        customInputTextColor ?: Color.Unspecified
    } else if (effectiveInputBg != Color.Unspecified) {
        if (effectiveInputBg.luminance() > 0.55f) Color(0xFF1D1D1F) else Color.White
    } else {
        Color.Unspecified
    }

    CompositionLocalProvider(
        LocalStyleType provides styleType,
        LocalMaterialKit3Enabled provides materialKit3Enabled,
        LocalAppButtonColors provides AppButtonColorConfig(effectiveButtonBg, effectiveButtonText),
        LocalAppInputColors provides AppInputColorConfig(effectiveInputBg, effectiveInputText),
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
            density = currentDensity.density,
            fontScale = (currentDensity.fontScale * textSizeMultiplier).coerceIn(0.75f, 1.75f)
        ),
        androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = activeFontFamily)
    ) {
        androidx.compose.material3.MaterialTheme(
            colorScheme = activeDynamicColorScheme ?: androidx.compose.material3.MaterialTheme.colorScheme,
            typography = appTypography
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (styleType == StyleType.Techno) {
                    MatrixRainLayer { appContent() }
                } else {
                    appContent()
                }
                if (showIntroVideo) {
                    BsuirIntroVideoSplash(onFinished = { showIntroVideo = false })
                }
            }
        }
    }
}

@Composable
fun rememberDeviceTilt(enabled: Boolean = true, onShake: (() -> Unit)? = null): Pair<Float, Float> {
    val context = androidx.compose.ui.platform.LocalContext.current
    var smoothTiltX by remember { mutableFloatStateOf(0f) }
    var smoothTiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(enabled) {
        if (!enabled) {
            smoothTiltX = 0f
            smoothTiltY = 0f
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(android.content.Context.SENSOR_SERVICE) as? android.hardware.SensorManager
        val sensor = sensorManager?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)

        var lastShakeTime = 0L
        var initialized = false
        var baseX = 0f
        var baseY = 4.5f
        var filteredX = 0f
        var filteredY = 0f

        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(event: android.hardware.SensorEvent?) {
                event?.let {
                    if (it.sensor.type == android.hardware.Sensor.TYPE_ACCELEROMETER) {
                        val ax = it.values[0]
                        val ay = it.values[1]
                        val az = it.values[2]

                        if (!initialized) {
                            baseX = ax
                            baseY = ay
                            initialized = true
                        } else {
                            // Slowly adapt neutral pose so parallax works sitting, standing, or lying down
                            baseX += (ax - baseX) * 0.008f
                            baseY += (ay - baseY) * 0.008f
                        }

                        // Responsive tilt around user's current neutral pose (±3.0 m/s² ≈ ±18° gives full travel)
                        val targetX = (-(ax - baseX) / 3.0f).coerceIn(-1f, 1f)
                        val targetY = ((ay - baseY) / 3.0f).coerceIn(-1f, 1f)

                        filteredX += (targetX - filteredX) * 0.22f
                        filteredY += (targetY - filteredY) * 0.22f
                        smoothTiltX = filteredX
                        smoothTiltY = filteredY

                        // Shake detection for quick return to today
                        val gForce = kotlin.math.sqrt(ax * ax + ay * ay + az * az) / 9.81f
                        if (gForce > 2.4f) {
                            val now = System.currentTimeMillis()
                            if (now - lastShakeTime > 1200L) {
                                lastShakeTime = now
                                onShake?.invoke()
                            }
                        }
                    }
                }
            }
            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
        }

        if (sensor != null) {
            sensorManager.registerListener(listener, sensor, android.hardware.SensorManager.SENSOR_DELAY_GAME)
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    return Pair(smoothTiltX, smoothTiltY)
}


@Composable
fun MoonIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val path1 = androidx.compose.ui.graphics.Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        }
        val path2 = androidx.compose.ui.graphics.Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(size.width * 0.3f, -size.height * 0.1f, size.width * 1.3f, size.height * 0.9f))
        }
        val moonPath = androidx.compose.ui.graphics.Path().apply {
            op(path1, path2, androidx.compose.ui.graphics.PathOperation.Difference)
        }
        drawPath(moonPath, color = tint)
    }
}

@Composable
fun ProfileSection(title: String, cardBg: Color, textSecondary: Color, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    if (!LocalMaterialKit3Enabled.current) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp)),
            content = content
        )
        return
    }
    val isDark = textSecondary.luminance() > 0.35f || cardBg.luminance() < 0.45f
    val m3GroupSurface = if (cardBg.alpha > 0.1f) {
        cardBg.copy(alpha = cardBg.alpha.coerceAtLeast(0.78f))
    } else if (isDark) {
        Color(0xFF1D2027).copy(alpha = 0.78f)
    } else {
        Color(0xFFECEFF7).copy(alpha = 0.88f)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(m3GroupSurface),
        content = content
    )
}

@Composable
fun ProfileRow(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, divider: Color, textPrimary: Color, textSecondary: Color, isLast: Boolean = false, value: String? = null, onClick: () -> Unit) {
    val isM3 = LocalMaterialKit3Enabled.current
    val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.35f
    val badgeBg = textPrimary.copy(alpha = 0.08f)
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isM3) 58.dp else 52.dp)
                .clickable { AppHapticManager.playClick(); onClick() }
                .padding(horizontal = 16.dp, vertical = if (isM3) 10.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = if (isM3) Modifier.size(38.dp).clip(CircleShape).background(badgeBg) else Modifier.size(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (isM3) textPrimary.copy(alpha = 0.86f) else textSecondary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(if (isM3) 14.dp else 12.dp))
            if (isLargeFont && value != null) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(value, fontSize = 14.sp, color = textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text(label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (value != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isM3) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(textPrimary.copy(alpha = 0.07f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(value, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 124.dp))
                        }
                    } else {
                        Text(value, fontSize = 15.sp, color = textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 130.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
            Icon(Icons.Outlined.KeyboardArrowRight, contentDescription = null, tint = textSecondary.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
        }
        if (!isLast) {
            androidx.compose.material3.HorizontalDivider(
                color = divider.copy(alpha = 0.28f),
                thickness = if (isM3) 0.75.dp else 0.5.dp,
                modifier = Modifier.padding(start = if (isM3) 68.dp else 64.dp, end = if (isM3) 16.dp else 0.dp)
            )
        }
    }
}

@Composable
fun MinStat(label: String, value: String, MinTextPrimary: Color, MinTextSecondary: Color, onClick: (() -> Unit)? = null) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = if (onClick != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable {
             AppHapticManager.playClick()
             onClick()
         }.padding(horizontal=16.dp, vertical=8.dp) else Modifier.padding(horizontal=16.dp, vertical=8.dp)) {
        AutoResizedText(label, fontSize = 17.sp, minFontSize = 11.sp, fontWeight = FontWeight.Bold, color = MinTextSecondary)
        Spacer(modifier = Modifier.height(8.dp))
        AutoResizedText(value, fontSize = 29.sp, minFontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary)
    }
}

@Composable
fun MinListAction(label: String, MinBorder: Color, MinTextPrimary: Color, MinTextSecondary: Color, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, isLast: Boolean = false, onClick: () -> Unit = {}) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val padding = Modifier.padding(vertical = 16.dp)
    Column(modifier = Modifier.fillMaxWidth().clickable { 
        AppHapticManager.playClick()
        onClick() 
    }.then(padding)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = MinTextPrimary, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                }
                AutoResizedText(label, fontSize = 24.sp, minFontSize = 14.sp, fontWeight = FontWeight.Bold, color = MinTextPrimary, style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple))
            }
            Icon(Icons.Outlined.KeyboardArrowRight, contentDescription = null, tint = MinTextSecondary)
        }
        if (!isLast) {
            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MinBorder, thickness = 1.dp)
        }
    }
}

@Composable
fun ColorPickerDialog(
    initialColor: Color,
    onColorSelected: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    val pickerContext = androidx.compose.ui.platform.LocalContext.current
    val currentBtnColors = LocalAppButtonColors.current
    val currentInputColors = LocalAppInputColors.current
    val existingAppColors = remember(initialColor, currentBtnColors, currentInputColors) {
        collectExistingAppColors(
            context = pickerContext,
            extraColors = listOf(
                initialColor,
                currentBtnColors.containerColor,
                currentBtnColors.contentColor,
                currentInputColors.containerColor,
                currentInputColors.textColor
            )
        )
    }
    val initHsv = remember(initialColor) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember { mutableStateOf(initHsv[0]) }
    var saturation by remember { mutableStateOf(initHsv[1]) }
    var value by remember { mutableStateOf(initHsv[2]) }

    val currentColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)))
    var hexInput by remember { mutableStateOf(String.format("%06X", currentColor.toArgb() and 0xFFFFFF)) }
    var isEditingHex by remember { mutableStateOf(false) }

    LaunchedEffect(hue, saturation, value) {
        if (!isEditingHex) {
            hexInput = String.format("%06X", currentColor.toArgb() and 0xFFFFFF)
        }
    }

    val quickSwatches = remember {
        listOf(
            Color(0xFF0E0F14),
            Color(0xFF1C1D24),
            Color(0xFF3A3D4A),
            Color(0xFFFFFFFF),
            Color(0xFF2997FF),
            Color(0xFF30D158),
            Color(0xFFFF9F0A),
            Color(0xFFFF453A)
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF1A1C24))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with live swatch & HEX preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(currentColor)
                        .border(1.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Выбор цвета", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(
                        "#${String.format("%06X", currentColor.toArgb() and 0xFFFFFF)}",
                        fontSize = 12.5.sp,
                        color = Color(0xFF9EA2B0),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                }
            }

            // 2D Saturation / Value Color Square
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            isEditingHex = false
                            saturation = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            value = (1f - offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            isEditingHex = false
                            saturation = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            value = (1f - change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        }
                    }
            ) {
                val pureHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                        colors = listOf(Color.White, pureHue)
                    )
                )
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black)
                    )
                )
                val cx = saturation.coerceIn(0f, 1f) * size.width
                val cy = (1f - value.coerceIn(0f, 1f)) * size.height
                drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = 11.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx())
                )
            }

            // Hue Spectrum Bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            isEditingHex = false
                            hue = ((offset.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            isEditingHex = false
                            hue = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                        }
                    }
            ) {
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFFF0000),
                            Color(0xFFFFFF00),
                            Color(0xFF00FF00),
                            Color(0xFF00FFFF),
                            Color(0xFF0000FF),
                            Color(0xFFFF00FF),
                            Color(0xFFFF0000)
                        )
                    )
                )
                val x = (hue / 360f).coerceIn(0f, 1f) * size.width
                val cy = size.height / 2f
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = 12.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(x, cy)
                )
                drawCircle(
                    color = Color.White,
                    radius = 10.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(x, cy)
                )
                drawCircle(
                    color = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f))),
                    radius = 6.5.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(x, cy)
                )
            }

            // HEX input field (#RRGGBB)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF252834))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("HEX", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8E93A4))
                Spacer(modifier = Modifier.width(8.dp))
                Text("#", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9EA2B0))
                Spacer(modifier = Modifier.width(4.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val cleaned = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                        isEditingHex = true
                        hexInput = cleaned
                        if (cleaned.length == 6) {
                            try {
                                val parsed = android.graphics.Color.parseColor("#$cleaned")
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(parsed, hsv)
                                hue = hsv[0]
                                saturation = hsv[1]
                                value = hsv[2]
                            } catch (_: Throwable) {}
                        }
                    },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                    modifier = Modifier.weight(1f)
                )
            }

            // Existing App Colors (1-tap reuse of colors already used/saved in app)
            if (existingAppColors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Уже есть в приложении",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF9EA2B0)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        existingAppColors.forEach { sw ->
                            val isSelected = (sw.toArgb() and 0xFFFFFF) == (currentColor.toArgb() and 0xFFFFFF)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(sw)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.28f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        AppHapticManager.playTick()
                                        isEditingHex = false
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(sw.toArgb(), hsv)
                                        hue = hsv[0]
                                        saturation = hsv[1]
                                        value = hsv[2]
                                    }
                            )
                        }
                    }
                }
            }

            // Quick preset swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                quickSwatches.forEach { sw ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(sw)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .clickable {
                                AppHapticManager.playTick()
                                isEditingHex = false
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(sw.toArgb(), hsv)
                                hue = hsv[0]
                                saturation = hsv[1]
                                value = hsv[2]
                            }
                    )
                }
            }

            // Action buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "Отмена",
                    color = Color(0xFFB5B8C4),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Выбрать",
                    color = Color(0xFF14151A),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .clickable {
                            AppHapticManager.playClick()
                            onColorSelected(currentColor)
                            onDismiss()
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
fun SplashScreen(MinBg: Color, MinTextPrimary: Color, onSplashFinished: () -> Unit) {
    val scale = remember { androidx.compose.animation.core.Animatable(0.5f) }
    val alpha = remember { androidx.compose.animation.core.Animatable(0f) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.coroutineScope {
            launch {
                scale.animateTo(
                    targetValue = 1.2f,
                    animationSpec = tween(durationMillis = 800, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                )
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 400, easing = androidx.compose.animation.core.FastOutLinearInEasing)
                )
            }
            launch {
                alpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 800)
                )
            }
        }
        kotlinx.coroutines.delay(400)
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MinBg),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.DateRange,
                contentDescription = null,
                tint = MinTextPrimary,
                modifier = Modifier
                    .size(100.dp)
                    .graphicsLayer(
                        scaleX = scale.value,
                        scaleY = scale.value,
                        alpha = alpha.value
                    )
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "SCHEDULE",
                fontSize = 29.sp,
                fontWeight = FontWeight.SemiBold,
                color = MinTextPrimary,
                letterSpacing = 8.sp,
                modifier = Modifier.graphicsLayer(
                    alpha = alpha.value,
                    translationY = (1f - alpha.value) * 50f
                )
            )
        }
    }


}

enum class TransitionType(val title: String) { Slide("Слайд"), Fade("Выцветание"), Scale("Масштаб"), Cube("Куб"), Flip("Вращение") }


enum class StyleType(val title: String) { Minimal("Минимализм"), Techno("Техно") }
val LocalStyleType = androidx.compose.runtime.compositionLocalOf { StyleType.Minimal }

enum class NavigationMode(val title: String) { Hold("Зажатие"), Swipe("Свайп"), Buttons("Кнопки") }

@Composable
fun ScanlineOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val lineStep = 4f
        var y = 0f
        while (y < size.height) {
            drawRect(
                color = Color.Black.copy(alpha = 0.13f),
                topLeft = androidx.compose.ui.geometry.Offset(0f, y),
                size = androidx.compose.ui.geometry.Size(size.width, lineStep / 2f)
            )
            y += lineStep
        }
    }
}

@Composable
fun DynamicGradientBackground(accentColor: Color, bgColor: Color, isDarkTheme: Boolean = true) {
    val infiniteTransition = rememberInfiniteTransition(label = "gradient")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(12000, easing = androidx.compose.animation.core.LinearEasing), RepeatMode.Restart),
        label = "angle"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val vibrantBg = if (isDarkTheme) Color(0xFF0A001A) else Color(0xFFFFEBEB)
        drawRect(color = vibrantBg)

        val t = angle * kotlin.math.PI.toFloat() / 180f

        val cx1 = size.width * (0.5f + 0.3f * kotlin.math.sin(t))
        val cy1 = size.height * (0.5f + 0.3f * kotlin.math.cos(t * 0.8f))
        val r1 = size.width * (0.8f + 0.2f * kotlin.math.sin(t * 1.5f))
        val color1 = if (isDarkTheme) Color(0xFFFF007F).copy(alpha = 0.5f) else Color(0xFFFF6B6B).copy(alpha = 0.5f)

        val cx2 = size.width * (0.5f + 0.4f * kotlin.math.cos(t * 1.2f))
        val cy2 = size.height * (0.5f + 0.4f * kotlin.math.sin(t * 0.9f))
        val r2 = size.width * (0.9f + 0.2f * kotlin.math.cos(t * 1.3f))
        val color2 = if (isDarkTheme) Color(0xFF7000FF).copy(alpha = 0.5f) else Color(0xFF4ECDC4).copy(alpha = 0.5f)

        val cx3 = size.width * (0.5f + 0.35f * kotlin.math.sin(t * 0.7f))
        val cy3 = size.height * (0.5f + 0.35f * kotlin.math.cos(t * 1.1f))
        val r3 = size.width * (0.85f + 0.15f * kotlin.math.sin(t * 1.4f))
        val color3 = if (isDarkTheme) Color(0xFF00E5FF).copy(alpha = 0.4f) else Color(0xFFFFD93D).copy(alpha = 0.5f)

        val cx4 = size.width * (0.5f + 0.2f * kotlin.math.cos(t * 1.5f))
        val cy4 = size.height * (0.5f + 0.2f * kotlin.math.sin(t * 1.2f))
        val r4 = size.width * 0.7f
        val color4 = accentColor.copy(alpha = 0.4f)

        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(color1, Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(cx1, cy1),
                radius = r1
            ),
            radius = r1,
            center = androidx.compose.ui.geometry.Offset(cx1, cy1)
        )

        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(color2, Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(cx2, cy2),
                radius = r2
            ),
            radius = r2,
            center = androidx.compose.ui.geometry.Offset(cx2, cy2)
        )

        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(color3, Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(cx3, cy3),
                radius = r3
            ),
            radius = r3,
            center = androidx.compose.ui.geometry.Offset(cx3, cy3)
        )
        
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(color4, Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(cx4, cy4),
                radius = r4
            ),
            radius = r4,
            center = androidx.compose.ui.geometry.Offset(cx4, cy4)
        )
    }
}






@Composable
fun AutoSizeText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    lineHeight: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    style: androidx.compose.ui.text.TextStyle = LocalTextStyle.current,
    minFontSize: androidx.compose.ui.unit.TextUnit = 8.sp
) {
    var textSize by remember(text) { mutableStateOf(fontSize) }
    var readyToDraw by remember(text) { mutableStateOf(false) }

    Text(
        text = text,
        modifier = modifier.drawWithContent {
            if (readyToDraw) drawContent()
        },
        color = color,
        fontSize = textSize,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = maxLines,
        lineHeight = lineHeight,
        overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
        style = style,
        onTextLayout = { textLayoutResult ->
            if (textLayoutResult.hasVisualOverflow && textSize.value > minFontSize.value) {
                textSize = (textSize.value - 1f).sp
            } else {
                readyToDraw = true
            }
        }
    )
}

















@Composable
fun ColorWheel(modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier, onColorSelected: (androidx.compose.ui.graphics.Color) -> Unit) {
    androidx.compose.foundation.Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    val offset = change.position
                    val width = size.width.toFloat()
                    val x = offset.x.coerceIn(0f, width)
                    val fraction = x / width
                    val hue = fraction * 360f
                    val hsv = floatArrayOf(hue, 1f, 1f)
                    onColorSelected(androidx.compose.ui.graphics.Color(android.graphics.Color.HSVToColor(hsv)))
                }
            }
            .clickable {
                // A single click could also pick color
            }
    ) {
        val linearGradient = androidx.compose.ui.graphics.Brush.horizontalGradient(
            colors = listOf(
                androidx.compose.ui.graphics.Color.Red,
                androidx.compose.ui.graphics.Color.Yellow,
                androidx.compose.ui.graphics.Color.Green,
                androidx.compose.ui.graphics.Color.Cyan,
                androidx.compose.ui.graphics.Color.Blue,
                androidx.compose.ui.graphics.Color.Magenta,
                androidx.compose.ui.graphics.Color.Red
            )
        )
        drawRect(brush = linearGradient)
    }
}


@Composable
fun MinLoginScreen(MinBg: Color, MinBorder: Color, MinTextPrimary: Color, MinTextSecondary: Color, isDarkTheme: Boolean, onLoginSuccess: (String, String) -> Unit) {
    var gradebookNumber by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }
    var loginFocused by remember { mutableStateOf(false) }
    var passwordFocused by remember { mutableStateOf(false) }
    val passwordFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            var contextActivity = view.context
            while (contextActivity is android.content.ContextWrapper) {
                if (contextActivity is android.app.Activity) break
                contextActivity = contextActivity.baseContext
            }
            val window = (contextActivity as? android.app.Activity)?.window
            if (window != null) {
                applyEdgeToEdgeWindow(window)
                androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDarkTheme
                androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDarkTheme
            }
        }
    }

    val submitLogin: () -> Unit = submit@{
        if (isLoading) return@submit
        focusManager.clearFocus()
        AppHapticManager.playClick()
        val prefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        if (gradebookNumber.isBlank() || password.isBlank()) {
            errorMessage = "Введите номер зачётки и пароль"
            return@submit
        }
        isLoading = true
        errorMessage = null
        scope.launch(Dispatchers.IO) {
            try {
                NetworkClient.init(context)
                val loginJson = org.json.JSONObject()
                loginJson.put("username", gradebookNumber.trim())
                loginJson.put("password", password)
                val body = loginJson.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
                val request = Request.Builder()
                    .url("https://iis.bsuir.by/api/v1/auth/login")
                    .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36")
                    .addHeader("Accept", "application/json, text/plain, */*")
                    .post(body)
                    .build()
                NetworkClient.client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string()
                    withContext(Dispatchers.Main) {
                        isLoading = false
                        if (response.isSuccessful) {
                            var extractedToken = ""
                            if (responseBody != null) {
                                try {
                                    val json = org.json.JSONObject(responseBody)
                                    val lgGroup = json.optString("group", "").ifBlank {
                                        json.optJSONObject("studentGroup")?.optString("name", "") ?: ""
                                    }
                                    prefs.edit().apply {
                                        putString("login_fio", json.optString("fio"))
                                        if (lgGroup.isNotBlank()) {
                                            putString("login_group", lgGroup)
                                            putString("selectedGroup", lgGroup)
                                        }
                                        putString("login_photo", json.optString("photoUrl"))
                                    }.apply()
                                } catch (_: Exception) {}
                            }
                            val cookies = response.headers("Set-Cookie")
                            for (cookie in cookies) {
                                if (cookie.contains("SESSION") || cookie.contains("JSESSIONID") || cookie.contains("jwt") || cookie.contains("token")) {
                                    extractedToken = cookie.substringBefore(";")
                                    break
                                }
                            }
                            if (extractedToken.isEmpty()) extractedToken = responseBody ?: ""
                            SecureAuthStorage.setSavedPassword(context, password)
                            SecureAuthStorage.setAuthToken(context, extractedToken)
                            prefs.edit()
                                .remove("saved_password")
                                .remove("auth_token")
                                .putString("gradebook_number", gradebookNumber.trim())
                                .apply()
                            fetchAndStoreStudentProfile(context)
                            onLoginSuccess(gradebookNumber.trim(), extractedToken)
                        } else {
                            when (response.code) {
                                400, 401, 403, 404 -> errorMessage = "Неверный логин или пароль"
                                500, 502, 503 -> errorMessage = "Ошибка сервера (${response.code})"
                                else -> errorMessage = "Ошибка: ${response.code}"
                            }
                        }
                    }
                }
            } catch (_: java.io.IOException) {
                withContext(Dispatchers.Main) {
                    isLoading = false
                    errorMessage = "Отсутствует подключение к сети"
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isLoading = false
                    errorMessage = "Ошибка: ${e.localizedMessage}"
                }
            }
        }
    }

    // Android Material Design 3 Expressive / Material Kit 3 Tonal Palette
    val m3Surface = if (isDarkTheme) Color(0xFF111318) else Color(0xFFF8F9FF)
    val m3SurfaceContainer = if (isDarkTheme) Color(0xFF1D2027) else Color(0xFFECEFF7)
    val m3SurfaceContainerHigh = if (isDarkTheme) Color(0xFF272B33) else Color(0xFFE1E5F0)
    val m3Primary = if (isDarkTheme) Color(0xFFA8C7FA) else Color(0xFF1B5FD9)
    val m3OnPrimary = if (isDarkTheme) Color(0xFF062E6F) else Color(0xFFFFFFFF)
    val m3PrimaryContainer = if (isDarkTheme) Color(0xFF0842A0) else Color(0xFFD8E2FF)
    val m3OnPrimaryContainer = if (isDarkTheme) Color(0xFFD3E3FD) else Color(0xFF001A41)
    val m3SecondaryContainer = if (isDarkTheme) Color(0xFF222A38) else Color(0xFFE1E8F8)
    val m3OnSecondaryContainer = if (isDarkTheme) Color(0xFFD6E2FA) else Color(0xFF132238)
    val m3OnSurface = if (isDarkTheme) Color(0xFFE3E2E9) else Color(0xFF191C22)
    val m3OnSurfaceVariant = if (isDarkTheme) Color(0xFFC4C6D0) else Color(0xFF44474F)
    val m3OutlineVariant = if (isDarkTheme) Color(0xFF44474F) else Color(0xFFC4C6D0)
    val m3ErrorContainer = if (isDarkTheme) Color(0xFF690005) else Color(0xFFFFDAD6)
    val m3OnErrorContainer = if (isDarkTheme) Color(0xFFFFDAD6) else Color(0xFF410002)

    val m3ExpressiveEase = remember { androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f) }
    val loginInputColors = LocalAppInputColors.current
    val fieldContainerBg = if (loginInputColors.containerColor != Color.Unspecified) loginInputColors.containerColor else m3SurfaceContainerHigh
    val fieldTextColor = if (loginInputColors.textColor != Color.Unspecified) loginInputColors.textColor else m3OnSurface

    val loginOutlineColor by animateColorAsState(
        targetValue = if (loginFocused) m3Primary else m3OutlineVariant,
        animationSpec = tween(200, easing = m3ExpressiveEase),
        label = "m3LoginOutline"
    )
    val passOutlineColor by animateColorAsState(
        targetValue = if (passwordFocused) m3Primary else m3OutlineVariant,
        animationSpec = tween(200, easing = m3ExpressiveEase),
        label = "m3PassOutline"
    )
    val loginLabelColor by animateColorAsState(
        targetValue = if (loginFocused) m3Primary else m3OnSurfaceVariant,
        animationSpec = tween(200, easing = m3ExpressiveEase),
        label = "m3LoginLabel"
    )
    val passLabelColor by animateColorAsState(
        targetValue = if (passwordFocused) m3Primary else m3OnSurfaceVariant,
        animationSpec = tween(200, easing = m3ExpressiveEase),
        label = "m3PassLabel"
    )
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(m3Surface)
    ) {
        // Subtle Material You tonal top ambient bloom (pure tonal, no harsh neon)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = androidx.compose.ui.graphics.Brush.radialGradient(
                            colors = if (isDarkTheme) listOf(
                                m3PrimaryContainer.copy(alpha = 0.28f),
                                Color.Transparent
                            ) else listOf(
                                m3PrimaryContainer.copy(alpha = 0.55f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.12f),
                            radius = size.width * 0.92f
                        )
                    )
                }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val viewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .heightIn(min = viewportHeight)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(64.dp))

                    // Material 3 Expressive Concentric Tonal Icon Badge
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(m3SecondaryContainer.copy(alpha = if (isDarkTheme) 0.72f else 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_launcher_foreground),
                                contentDescription = "ИИС БГУИР",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(1.36f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(34.dp))

                    // Material 3 Tonal Sign-In Card (32dp expressive shape, pure tonal elevation)
                    val cardShape = RoundedCornerShape(32.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(m3SurfaceContainer)
                            .padding(22.dp)
                    ) {
                        // Field 1: Gradebook Number — M3 tonal field with leading icon & floating label
                        val loginFloating = loginFocused || gradebookNumber.isNotEmpty()
                        val loginLabelSize by animateFloatAsState(
                            targetValue = if (loginFloating) 11.5f else 15.5f,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
                            label = "m3LoginLabelSize"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(fieldContainerBg)
                                .border(
                                    width = if (loginFocused) 2.dp else 1.dp,
                                    color = loginOutlineColor,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Badge,
                                    contentDescription = null,
                                    tint = loginLabelColor,
                                    modifier = Modifier.size(21.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (loginFloating) {
                                        Text(
                                            text = "Номер зачётки",
                                            fontSize = loginLabelSize.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = loginLabelColor,
                                            maxLines = 1
                                        )
                                    }
                                    androidx.compose.foundation.text.BasicTextField(
                                        value = gradebookNumber,
                                        onValueChange = {
                                            gradebookNumber = it
                                            if (errorMessage != null) errorMessage = null
                                        },
                                        singleLine = true,
                                        textStyle = LocalTextStyle.current.copy(
                                            fontSize = 16.sp,
                                            lineHeight = 22.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = fieldTextColor
                                        ),
                                        cursorBrush = androidx.compose.ui.graphics.SolidColor(m3Primary),
                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { passwordFocusRequester.requestFocus() }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { loginFocused = it.isFocused },
                                        decorationBox = { innerTextField ->
                                            Box(contentAlignment = Alignment.CenterStart) {
                                                if (!loginFloating) {
                                                    Text(
                                                        text = "Номер зачётки",
                                                        fontSize = 15.5.sp,
                                                        color = m3OnSurfaceVariant
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        }
                                    )
                                }
                                if (gradebookNumber.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            AppHapticManager.playClick()
                                            gradebookNumber = ""
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Cancel,
                                            contentDescription = "Очистить",
                                            tint = m3OnSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Field 2: Password — M3 tonal field with leading lock icon & floating label
                        val passFloating = passwordFocused || password.isNotEmpty()
                        val passLabelSize by animateFloatAsState(
                            targetValue = if (passFloating) 11.5f else 15.5f,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
                            label = "m3PassLabelSize"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(fieldContainerBg)
                                .border(
                                    width = if (passwordFocused) 2.dp else 1.dp,
                                    color = passOutlineColor,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = passLabelColor,
                                    modifier = Modifier.size(21.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (passFloating) {
                                        Text(
                                            text = "Пароль",
                                            fontSize = passLabelSize.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = passLabelColor,
                                            maxLines = 1
                                        )
                                    }
                                    androidx.compose.foundation.text.BasicTextField(
                                        value = password,
                                        onValueChange = {
                                            password = it
                                            if (errorMessage != null) errorMessage = null
                                        },
                                        singleLine = true,
                                        visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None
                                        else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                        textStyle = LocalTextStyle.current.copy(
                                            fontSize = 16.sp,
                                            lineHeight = 22.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = fieldTextColor
                                        ),
                                        cursorBrush = androidx.compose.ui.graphics.SolidColor(m3Primary),
                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { submitLogin() }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(passwordFocusRequester)
                                            .onFocusChanged { passwordFocused = it.isFocused },
                                        decorationBox = { innerTextField ->
                                            Box(contentAlignment = Alignment.CenterStart) {
                                                if (!passFloating) {
                                                    Text(
                                                        text = "Пароль",
                                                        fontSize = 15.5.sp,
                                                        color = m3OnSurfaceVariant
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        AppHapticManager.playClick()
                                        passwordVisible = !passwordVisible
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                        contentDescription = if (passwordVisible) "Скрыть пароль" else "Показать пароль",
                                        tint = m3OnSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Material 3 Tonal Error Container
                        AnimatedVisibility(
                            visible = errorMessage != null,
                            enter = expandVertically(animationSpec = tween(220, easing = m3ExpressiveEase)) + androidx.compose.animation.fadeIn(tween(180)),
                            exit = shrinkVertically(animationSpec = tween(180, easing = m3ExpressiveEase)) + androidx.compose.animation.fadeOut(tween(140))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(m3ErrorContainer)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = m3OnErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = errorMessage.orEmpty(),
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = m3OnErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Material 3 Expressive Full-Pill Primary Button with corner-radius morph on press (28dp -> 16dp)
                        val primaryInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        val primaryPressed by primaryInteraction.collectIsPressedAsState()
                        val primaryCorner by androidx.compose.animation.core.animateDpAsState(
                            targetValue = if (primaryPressed && !isLoading) 16.dp else 28.dp,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 580f),
                            label = "m3PrimaryCorner"
                        )
                        val primaryScale by animateFloatAsState(
                            targetValue = if (primaryPressed && !isLoading) 0.98f else 1f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
                            label = "m3PrimaryScale"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .scale(primaryScale)
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(primaryCorner))
                                .background(if (isLoading) m3Primary.copy(alpha = 0.72f) else m3Primary)
                                .clickable(
                                    interactionSource = primaryInteraction,
                                    indication = null,
                                    enabled = !isLoading
                                ) { submitLogin() }
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = m3OnPrimary,
                                        strokeWidth = 2.2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Login,
                                        contentDescription = null,
                                        tint = m3OnPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (isLoading) "Вход..." else "Войти",
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.1.sp,
                                    color = m3OnPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Material 3 Expressive Tonal Secondary Action Card — Guest Schedule Mode
                    val guestInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val guestPressed by guestInteraction.collectIsPressedAsState()
                    val guestCorner by androidx.compose.animation.core.animateDpAsState(
                        targetValue = if (guestPressed) 18.dp else 28.dp,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 580f),
                        label = "m3GuestCorner"
                    )
                    val guestScale by animateFloatAsState(
                        targetValue = if (guestPressed) 0.98f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
                        label = "m3GuestScale"
                    )
                    val guestShape = RoundedCornerShape(guestCorner)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(guestScale)
                            .clip(guestShape)
                            .background(m3SecondaryContainer)
                            .clickable(
                                interactionSource = guestInteraction,
                                indication = null
                            ) {
                                AppHapticManager.playClick()
                                onLoginSuccess("", "")
                            }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(m3PrimaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                tint = m3OnPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Без входа",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = m3OnSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Только расписание",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = m3OnSecondaryContainer.copy(alpha = 0.74f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(m3SurfaceContainer.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                tint = m3OnSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Material 3 Outlined Assist Chip (domain badge)
                Row(
                    modifier = Modifier
                        .padding(top = 28.dp, bottom = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(m3SurfaceContainer.copy(alpha = 0.85f))
                        .border(1.dp, m3OutlineVariant.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        tint = m3OnSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "iis.bsuir.by",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = m3OnSurfaceVariant
                    )
                }
            }
        }
    }
}


fun copyUriToInternalStorage(context: android.content.Context, uri: android.net.Uri, filename: String): String? {
    return try {
        val file = java.io.File(context.filesDir, filename)
        val tmpFile = java.io.File(context.filesDir, "$filename.tmp")
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            java.io.FileOutputStream(tmpFile).use { outputStream ->
                inputStream.copyTo(outputStream)
            }
        } ?: return null
        if (!tmpFile.renameTo(file)) {
            tmpFile.copyTo(file, overwrite = true)
            tmpFile.delete()
        }
        android.net.Uri.fromFile(file).toString()
    } catch (_: Exception) {
        null
    }
}

fun Modifier.liquidGlassEffect(
    cornerRadius: androidx.compose.ui.unit.Dp = 20.dp,
    tint: Color = Color.Unspecified,
    accentColor: Color = Color(0xFF6C63FF),
    isDarkTheme: Boolean = true,
    tiltX: Float = 0f,
    tiltY: Float = 0f,
    isActive: Boolean = true
): Modifier = this.then(
    Modifier
        .clip(RoundedCornerShape(cornerRadius))
        .drawWithContent {
            val w = size.width
            val h = size.height
            val r = cornerRadius.toPx().coerceAtMost(minOf(w, h) / 2f)

            if (!isActive) {
                drawContent()
                return@drawWithContent
            }

            // 1. Subsurface Bloom Glow
            val glowColor = (if (tint != Color.Unspecified) tint else accentColor)
                .copy(alpha = if (isDarkTheme) 0.30f else 0.40f)
            drawRoundRect(
                color = glowColor,
                topLeft = androidx.compose.ui.geometry.Offset(-1.5.dp.toPx() + tiltX * 4.dp.toPx(), -1.5.dp.toPx() + tiltY * 4.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(w + 3.dp.toPx(), h + 3.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r + 1.5.dp.toPx(), r + 1.5.dp.toPx())
            )

            // 2. Optical Liquid Glass Body
            val glassBodyBrush = androidx.compose.ui.graphics.Brush.linearGradient(
                colors = if (isDarkTheme) listOf(
                    Color.White.copy(alpha = 0.28f),
                    accentColor.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.08f),
                    accentColor.copy(alpha = 0.18f)
                ) else listOf(
                    Color.White.copy(alpha = 0.85f),
                    accentColor.copy(alpha = 0.25f),
                    Color.White.copy(alpha = 0.40f),
                    accentColor.copy(alpha = 0.20f)
                ),
                start = androidx.compose.ui.geometry.Offset(tiltX * 15f, tiltY * 15f),
                end = androidx.compose.ui.geometry.Offset(w - tiltX * 15f, h - tiltY * 15f)
            )
            drawRoundRect(
                brush = glassBodyBrush,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r)
            )

            // 3. Draw Inner Content
            drawContent()

            // 4. Specular Highlight & Caustic Lens Reflection
            val highlightAngle = kotlin.math.atan2(tiltY, tiltX)
            val normalX = kotlin.math.cos(highlightAngle)
            val normalY = kotlin.math.sin(highlightAngle)
            
            val causticBrush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDarkTheme) 0.65f else 0.85f),
                    Color.White.copy(alpha = if (isDarkTheme) 0.20f else 0.35f),
                    Color.Transparent
                ),
                center = androidx.compose.ui.geometry.Offset(w / 2f + normalX * (w * 0.25f), h / 2f + normalY * (h * 0.25f)),
                radius = maxOf(w, h) * 0.75f
            )
            drawRoundRect(
                brush = causticBrush,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                blendMode = androidx.compose.ui.graphics.BlendMode.Plus
            )

            // 5. Prismatic Diamond-Cut Bevel Rim
            val hueShift = ((highlightAngle * 180 / Math.PI + 360) % 360).toFloat()
            val prismColor = Color.hsl(hueShift, 0.70f, if (isDarkTheme) 0.75f else 0.55f)
            val rimBrush = androidx.compose.ui.graphics.Brush.sweepGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.90f),
                    prismColor.copy(alpha = 0.60f),
                    Color.White.copy(alpha = 0.35f),
                    prismColor.copy(alpha = 0.50f),
                    Color.White.copy(alpha = 0.90f)
                ),
                center = androidx.compose.ui.geometry.Offset(w / 2f + tiltX * 10f, h / 2f + tiltY * 10f)
            )
            drawRoundRect(
                brush = rimBrush,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
            )
        }
)

object MaxVibrationController {
    var isVibrating = false
        private set

    fun toggle(context: android.content.Context): Boolean {
        return if (isVibrating) {
            stop(context)
            false
        } else {
            start(context)
            true
        }
    }

    fun start(context: android.content.Context) {
        val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        }

        if (vibrator != null && vibrator.hasVibrator()) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val pattern = longArrayOf(0, 1000, 10)
                val amplitudes = intArrayOf(0, 255, 0)
                val effect = android.os.VibrationEffect.createWaveform(pattern, amplitudes, 1)
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val pattern = longArrayOf(0, 1000, 10)
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, 1)
            }
            isVibrating = true
        }
    }

    fun stop(context: android.content.Context) {
        val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        }
        vibrator?.cancel()
        isVibrating = false
    }
}


@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun IosWheelPicker(
    items: List<String>,
    initialIndex: Int,
    onItemSelected: (Int) -> Unit,
    MinTextPrimary: androidx.compose.ui.graphics.Color,
    MinTextSecondary: androidx.compose.ui.graphics.Color
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(lazyListState = listState)
    val view = androidx.compose.ui.platform.LocalView.current
    
    var lastVibratedIndex by remember { mutableStateOf(initialIndex) }
    
    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow { listState.firstVisibleItemScrollOffset }
            .collect { offset ->
                val layoutInfo = listState.layoutInfo
                val viewportHeight = layoutInfo.viewportSize.height
                val center = viewportHeight / 2
                
                var closestItem: androidx.compose.foundation.lazy.LazyListItemInfo? = null
                var minDistance = Int.MAX_VALUE
                
                for (item in layoutInfo.visibleItemsInfo) {
                    val itemCenter = item.offset + item.size / 2
                    val distance = kotlin.math.abs(itemCenter - center)
                    if (distance < minDistance) {
                        minDistance = distance
                        closestItem = item
                    }
                }
                
                closestItem?.let {
                    val realIndex = it.index - 2
                    if (realIndex >= 0 && realIndex < items.size && realIndex != lastVibratedIndex) {
                        AppHapticManager.playClick()
                        lastVibratedIndex = realIndex
                        onItemSelected(realIndex)
                    }
                }
            }
    }
    
    val wheelScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.45f)
    val wheelItemH = (32f * wheelScale).dp
    androidx.compose.foundation.lazy.LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        modifier = Modifier.height(wheelItemH * 5).widthIn(min = 66.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(items.size + 4) { index ->
            val itemIndex = index - 2
            val text = if (itemIndex in items.indices) items[itemIndex] else ""
            val isSelected = itemIndex == lastVibratedIndex
            Box(
                modifier = Modifier.height(wheelItemH),
                contentAlignment = Alignment.Center
            ) {
                AutoResizedText(
                    text = text,
                    fontSize = if (isSelected) 22.sp else 18.sp,
                    minFontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MinTextPrimary else MinTextSecondary.copy(alpha = 0.5f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun IosTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onTimeSelected: (Int, Int) -> Unit,
    MinTextPrimary: androidx.compose.ui.graphics.Color,
    MinTextSecondary: androidx.compose.ui.graphics.Color,
    MinCardBg: androidx.compose.ui.graphics.Color,
    MinAccent: androidx.compose.ui.graphics.Color
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val pickerText = MinTextPrimary

    var selectedHour by remember { mutableStateOf(initialHour) }
    var selectedMinute by remember { mutableStateOf(initialMinute) }
    
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        val dialogWindowProvider = androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider
        LaunchedEffect(dialogWindowProvider) {
            dialogWindowProvider?.window?.let { window ->
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = 64
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MinCardBg)
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Выберите время",
                    color = pickerText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IosWheelPicker(
                        items = (0..23).map { "%02d".format(it) },
                        initialIndex = initialHour,
                        onItemSelected = { selectedHour = it },
                        MinTextPrimary = MinTextPrimary,
                        MinTextSecondary = MinTextSecondary
                    )
                    Text(" : ", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = pickerText, modifier = Modifier.padding(horizontal = 8.dp))
                    IosWheelPicker(
                        items = (0..59).map { "%02d".format(it) },
                        initialIndex = initialMinute,
                        onItemSelected = { selectedMinute = it },
                        MinTextPrimary = MinTextPrimary,
                        MinTextSecondary = MinTextSecondary
                    )
                }
                
                Spacer(modifier = Modifier.height(20.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            AppHapticManager.playClick()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = pickerText.copy(alpha = 0.08f),
                            contentColor = pickerText
                        )
                    ) {
                        AutoResizedText("Отмена", fontWeight = FontWeight.Bold, minFontSize = 10.sp)
                    }
                    
                    Button(
                        onClick = { 
                            onTimeSelected(selectedHour, selectedMinute)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MinAccent,
                            contentColor = MinCardBg
                        )
                    ) {
                        AutoResizedText("Готово", fontWeight = FontWeight.Bold, minFontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun IosDatePickerDialog(
    initialDay: Int,
    initialMonth: Int,
    initialYear: Int,
    highlightedDates: Set<String> = emptySet(),
    minDateCalendar: java.util.Calendar? = null,
    maxDateCalendar: java.util.Calendar? = null,
    onDismiss: () -> Unit,
    onDateSelected: (Int, Int, Int) -> Unit,
    MinTextPrimary: androidx.compose.ui.graphics.Color,
    MinTextSecondary: androidx.compose.ui.graphics.Color,
    MinCardBg: androidx.compose.ui.graphics.Color,
    MinAccent: androidx.compose.ui.graphics.Color,
    MinBg: androidx.compose.ui.graphics.Color
) {
    val pickerText = MinTextPrimary
    var tempDay by remember { mutableStateOf(initialDay) }
    var tempMonth by remember { mutableStateOf(initialMonth - 1) }
    var tempYear by remember { mutableStateOf(initialYear) }
    var viewMonth by remember { mutableStateOf(initialMonth - 1) }
    var viewYear by remember { mutableStateOf(initialYear) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        val dialogWindowProvider = androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider
        LaunchedEffect(dialogWindowProvider) {
            dialogWindowProvider?.window?.let { window ->
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = 64
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MinCardBg)
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Выберите дату",
                    color = pickerText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                MinNotesCalendar(
                    viewMonth = viewMonth,
                    viewYear = viewYear,
                    selectedDay = tempDay,
                    selectedMonth = tempMonth,
                    selectedYear = tempYear,
                    highlightedDates = highlightedDates,
                    minDateCalendar = minDateCalendar,
                    maxDateCalendar = maxDateCalendar,
                    MinTextPrimary = MinTextPrimary,
                    MinTextSecondary = MinTextSecondary,
                    MinBorder = Color.Transparent,
                    MinAccent = MinAccent,
                    MinBg = MinBg,
                    onDaySelected = { d, m, y ->
                        AppHapticManager.playClick()
                        tempDay = d
                        tempMonth = m
                        tempYear = y
                    },
                    onPrevMonth = { if (viewMonth == 0) { viewMonth = 11; viewYear-- } else viewMonth-- },
                    onNextMonth = { if (viewMonth == 11) { viewMonth = 0; viewYear++ } else viewMonth++ }
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            AppHapticManager.playClick()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = pickerText.copy(alpha = 0.08f),
                            contentColor = pickerText
                        )
                    ) {
                        AutoResizedText("Отмена", fontWeight = FontWeight.Bold, minFontSize = 10.sp)
                    }

                    Button(
                        onClick = {
                            AppHapticManager.playClick()
                            onDateSelected(tempDay, tempMonth + 1, tempYear)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MinAccent,
                            contentColor = MinCardBg
                        )
                    ) {
                        AutoResizedText("Готово", fontWeight = FontWeight.Bold, minFontSize = 10.sp)
                    }
                }
            }
        }
    }
}

