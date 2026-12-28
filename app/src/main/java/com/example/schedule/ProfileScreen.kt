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


@Composable
fun MinProfileScreen(MinBg: Color, MinCardBg: Color, MinBorder: Color, MinTextPrimary: Color, MinTextSecondary: Color, isDarkTheme: Boolean, currentAccent: Color, particlesEnabled: Boolean, particleSizeMultiplier: Float, transitionsEnabled: Boolean, transitionType: TransitionType, transitionSpeedMultiplier: Float, fontFamily: androidx.compose.ui.text.font.FontFamily, textSizeMultiplier: Float, bgMode: String, bgImageUri: String?, bgBlur: Float, bgDim: Float, bgEmoji: String, customParticleColor: Color?, onThemeToggle: () -> Unit, onAccentChange: (Color) -> Unit, onParticlesToggle: (Boolean) -> Unit, onParticleSizeChange: (Float) -> Unit, onTransitionsToggle: (Boolean) -> Unit, onTransitionTypeChange: (TransitionType) -> Unit, onTransitionSpeedChange: (Float) -> Unit, onFontChange: (androidx.compose.ui.text.font.FontFamily) -> Unit, onTextSizeChange: (Float) -> Unit, onPrimaryColorChange: (Color?) -> Unit, onBackgroundColorChange: (Color?) -> Unit, onBgModeChange: (String) -> Unit, onBgImageUriChange: (String?) -> Unit, onBgBlurChange: (Float) -> Unit, onBgDimChange: (Float) -> Unit, onBgEmojiChange: (String) -> Unit, onParticleColorChange: (Color?) -> Unit, onStyleChange: (StyleType) -> Unit, navMode: NavigationMode = NavigationMode.Hold, onNavModeChange: (NavigationMode) -> Unit = {}, systemDynamicThemeEnabled: Boolean = false, onSystemDynamicThemeChange: (Boolean) -> Unit = {}, onOpenCustomization: () -> Unit = {}, onOpenProfileSubscreen: ((@Composable (onClose: () -> Unit) -> Unit)?) -> Unit = {}) {
    var showReminderSettings by remember { mutableStateOf(false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    val context = androidx.compose.ui.platform.LocalContext.current
    var userFio by remember { mutableStateOf("Загрузка...") }
    var userDesc by remember { mutableStateOf("Загрузка...") }
    var userPhoto by remember { mutableStateOf("") }
    var userGroup by remember { mutableStateOf("Загрузка...") }
    var userBirthDate by remember { mutableStateOf("Не указана") }
    var showGroupDescToggle by remember { mutableStateOf(false) }

    val profilePrefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    var unreadNotifCount by remember { mutableIntStateOf(profilePrefs.getInt("cached_unread_notif_count", 0)) }
    var unexcusedHoursBadge by remember {
        val raw = profilePrefs.getInt("cached_unexcused_hours", 0)
        // Reset stale 6-hour default from previous build
        if (raw == 6 && !profilePrefs.getBoolean("absences_month_fixed_v2", false)) {
            profilePrefs.edit().putInt("cached_unexcused_hours", 0).putBoolean("absences_month_fixed_v2", true).apply()
            mutableIntStateOf(0)
        } else {
            mutableIntStateOf(raw)
        }
    }
    var isUserHeadman by remember { mutableStateOf(profilePrefs.getBoolean("cached_is_headman", false)) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var memoryAvatarBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    // Load saved avatar immediately
    LaunchedEffect(Unit) {
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val avatarFile = java.io.File(context.filesDir, "custom_avatar.png")
                if (avatarFile.exists()) {
                    val bmp = android.graphics.BitmapFactory.decodeFile(avatarFile.absolutePath)
                    if (bmp != null) {
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            memoryAvatarBitmap = bmp.asImageBitmap()
                        }
                    }
                }
            } catch (e: Exception) {}
        }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        val originalBmp = android.graphics.BitmapFactory.decodeStream(inputStream)
                        if (originalBmp != null) {
                            val maxDim = 800
                            val width = originalBmp.width
                            val height = originalBmp.height
                            val scaledBmp = if (width > maxDim || height > maxDim) {
                                val ratio = width.toFloat() / height.toFloat()
                                val newW = if (ratio > 1) maxDim else (maxDim * ratio).toInt()
                                val newH = if (ratio > 1) (maxDim / ratio).toInt() else maxDim
                                android.graphics.Bitmap.createScaledBitmap(originalBmp, newW, newH, true)
                            } else {
                                originalBmp
                            }
                            val avatarFile = java.io.File(context.filesDir, "custom_avatar.png")
                            avatarFile.outputStream().use { out ->
                                scaledBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, out)
                            }
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                memoryAvatarBitmap = scaledBmp.asImageBitmap()
                                profilePrefs.edit().putLong("custom_avatar_timestamp", System.currentTimeMillis()).apply()
                                AppHapticManager.playClick()
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        while(true) {
            kotlinx.coroutines.delay(4000)
            showGroupDescToggle = !showGroupDescToggle
        }
    }

    var isRefreshing by remember { mutableStateOf(false) }
    var pullDistance by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            kotlinx.coroutines.delay(2500L)
            isRefreshing = false
            pullDistance = 0f
        }
    }

    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) {
            pullDistance = 0f
        }
    }

    val animatedPullOffset by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isRefreshing) 56f else pullDistance.coerceIn(0f, 110f),
        animationSpec = androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)
    )

    suspend fun fetchProfileData(forceRefresh: Boolean = false) {
        val prefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        val token = SecureAuthStorage.getAuthToken(context)
        val cachedFio = prefs.getString("login_fio", null)
        val cachedGroup = prefs.getString("login_group", null)
        val cachedPhoto = prefs.getString("login_photo", null)
        val cachedDesc = prefs.getString("login_desc", null)

        if (token.isNotEmpty()) {
            if (!forceRefresh && cachedFio != null) {
                userFio = cachedFio
                userDesc = cachedDesc ?: cachedGroup ?: "БГУИР"
                userPhoto = cachedPhoto ?: ""
                userGroup = cachedGroup ?: "Неизвестно"
            }
        } else {
            userFio = "Гость"
            userDesc = "Вход не выполнен"
            userPhoto = ""
            userGroup = prefs.getString("selectedGroup", "БГУИР") ?: "БГУИР"
        }

        if (token.isNotEmpty()) {
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                fetchAndStoreStudentProfile(context)
                try {
                    val client = com.example.schedule.NetworkClient.client
                    val request = okhttp3.Request.Builder()
                        .url("https://iis.bsuir.by/api/v1/markbook")
                        .addHeader("Cookie", token)
                        .build()
                    client.newCall(request).execute().use { response ->
                        val body = response.body?.string()
                        if (response.isSuccessful && body != null) {
                            prefs.edit().putString("cached_profile", body).apply()
                            val json = org.json.JSONObject(body)
                            val student = json.optJSONObject("student")
                            if (student != null) {
                                val lastName = student.optString("lastName", "")
                                val firstName = student.optString("firstName", "")
                                val middleName = student.optString("middleName", "")
                                val fioStr = student.optString("fio", "")
                                val calculatedFio = if (fioStr.isNotEmpty()) fioStr else listOf(lastName, firstName, middleName).filter { it.isNotEmpty() }.joinToString(" ")
                                val fio = if (calculatedFio.isNotBlank()) calculatedFio else cachedFio ?: "Студент"
                                val faculty = student.optString("facultyAbbrev", "")
                                val course = student.optInt("course", 1)
                                val currentGroup = student.optString("group", cachedGroup ?: "")
                                
                                val newDesc = if (faculty.isNotEmpty()) "$faculty, $course курс" else if (currentGroup.isNotEmpty()) "Группа $currentGroup" else "Студент БГУИР"
                                prefs.edit().putString("login_fio", fio).putString("login_desc", newDesc).apply()
                                
                                withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    userFio = fio
                                    userDesc = newDesc
                                    if (currentGroup.isNotEmpty()) userGroup = currentGroup
                                }
                            }
                        }
                    }
                } catch (e: Exception) {}

                // Also refresh group data from student-groups
                try {
                    val targetGrp = userGroup.ifBlank { cachedGroup ?: "" }
                    if (targetGrp.isNotBlank()) {
                        val client = com.example.schedule.NetworkClient.client
                        val request = NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/student-groups")
                        client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string() ?: ""
                            val jsonArray = org.json.JSONArray(body)
                            for (i in 0 until jsonArray.length()) {
                                val groupObj = jsonArray.optJSONObject(i)
                                if (groupObj?.optString("name") == targetGrp) {
                                    val fac = groupObj.optString("facultyAbbrev", "")
                                    val spec = groupObj.optString("specialityAbbrev", "")
                                    val crs = groupObj.optInt("course", 0)
                                    val desc = buildString {
                                        if (fac.isNotEmpty()) append("$fac ")
                                        if (spec.isNotEmpty()) append("$spec ")
                                        if (crs > 0) append("$crs курс")
                                    }.trim()
                                    if (desc.isNotEmpty()) {
                                        prefs.edit().putString("login_desc", desc).apply()
                                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            userDesc = desc
                                        }
                                    }
                                    break
                                }
                            }
                        }
                        }
                    }
                } catch (e: Exception) {}
            }
        } else {
            userFio = "Гость"
            userDesc = "Войдите в аккаунт"
        }
    }

    val nestedScrollConnection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (available.y < 0 && pullDistance > 0f) {
                    val consumed = available.y
                    pullDistance = (pullDistance + available.y * 0.5f).coerceAtLeast(0f)
                    return androidx.compose.ui.geometry.Offset(0f, consumed)
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }

            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.Drag && available.y > 0 && kotlin.math.abs(available.y) > (kotlin.math.abs(available.x) * 1.5f) && listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
                    val newDistance = pullDistance + available.y * 0.45f
                    if (pullDistance < 70f && newDistance >= 70f) {
                        AppHapticManager.playClick()
                    }
                    pullDistance = newDistance
                    return available
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (pullDistance >= 70f && !isRefreshing) {
                    isRefreshing = true
                    AppHapticManager.playClick()
                    scope.launch {
                        try {
                            fetchProfileData(forceRefresh = true)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        } finally {
                            kotlinx.coroutines.delay(400)
                            isRefreshing = false
                            pullDistance = 0f
                        }
                    }
                } else {
                    pullDistance = 0f
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    LaunchedEffect(Unit) {
        fetchProfileData(forceRefresh = false)
        unreadNotifCount = fetchUnreadNotificationsCount(context)
        unexcusedHoursBadge = profilePrefs.getInt("cached_unexcused_hours", 0)
        ScheduleWidgetProvider.updateAllWidgets(context)
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val token = SecureAuthStorage.getAuthToken(context)
                val myFio = profilePrefs.getString("login_fio", "") ?: ""
                var detectedHeadman = false

                fun checkHeadmanInGroupJson(jsonStr: String): Boolean {
                    try {
                        val root = org.json.JSONObject(jsonStr.trim())
                        val arr = root.optJSONArray("groupInfoStudentDto") ?: return false
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val fio = item.optString("fio", "").trim()
                            val pos = item.optString("position", "").trim()
                            val isMe = myFio.isNotBlank() && (
                                fio.equals(myFio, ignoreCase = true) ||
                                fio.contains(myFio, ignoreCase = true) ||
                                myFio.contains(fio, ignoreCase = true)
                            )
                            if (isMe) {
                                return pos.contains("Староста", ignoreCase = true) && !pos.contains("Зам", ignoreCase = true)
                            }
                        }
                    } catch (_: Exception) {}
                    return false
                }

                val cachedGrp = profilePrefs.getString("cached_user_group_info", null)
                if (!cachedGrp.isNullOrBlank()) {
                    detectedHeadman = checkHeadmanInGroupJson(cachedGrp)
                }

                if (token.isNotBlank()) {
                    try {
                        NetworkClient.executeWithAuth(
                            NetworkClient.buildGetRequest("https://iis.bsuir.by/api/v1/student-groups/user-group-info", token),
                            context
                        ).use { resp ->
                            val b = resp.body?.string()
                            if (resp.isSuccessful && !b.isNullOrBlank()) {
                                profilePrefs.edit().putString("cached_user_group_info", b).apply()
                                detectedHeadman = checkHeadmanInGroupJson(b)
                            }
                        }
                    } catch (_: Exception) {}
                }

                profilePrefs.edit().putBoolean("cached_is_headman", detectedHeadman).apply()
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isUserHeadman = detectedHeadman
                }
            } catch (_: Exception) {}
        }
    }

    val isDialogOpen = false
    Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection)
                    .let { if (isDialogOpen) it.blur(16.dp) else it }
            ) {
                // Pull to refresh indicator at the top
                if (animatedPullOffset > 0f || isRefreshing) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(animatedPullOffset.dp)
                            .padding(top = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = MinTextPrimary,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            val rotation = (animatedPullOffset / 70f * 180f).coerceIn(0f, 180f)
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = "Потяните для обновления",
                                tint = if (animatedPullOffset >= 70f) MinTextPrimary else MinTextSecondary,
                                modifier = Modifier
                                    .size(26.dp)
                                    .rotate(rotation)
                            )
                        }
                    }
                }

    val styleType = LocalStyleType.current
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(y = animatedPullOffset.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 40.dp)
                ) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    var isVibratingActive by remember { mutableStateOf(MaxVibrationController.isVibrating) }
                    var holdProgress by remember { mutableFloatStateOf(0f) }

                    val finalAvatar = memoryAvatarBitmap ?: remember(userPhoto) {
                        if (userPhoto.isNotEmpty()) {
                            try {
                                val base64String = if (userPhoto.contains(",")) userPhoto.substringAfter(",") else userPhoto
                                val bytes = android.util.Base64.decode(base64String, android.util.Base64.DEFAULT)
                                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            } catch (e: Exception) { null }
                        } else null
                    }

                    Box(contentAlignment = Alignment.BottomEnd) {
                        Box(
                            modifier = Modifier
                                .size(108.dp)
                                .border(2.dp, MinTextPrimary.copy(alpha = 0.35f), CircleShape)
                                .padding(5.dp)
                                .clip(CircleShape)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            val startTime = System.currentTimeMillis()
                                            var completed = false
                                            val holdJob = scope.launch {
                                                while (true) {
                                                    val elapsed = System.currentTimeMillis() - startTime
                                                    holdProgress = (elapsed / 5000f).coerceIn(0f, 1f)
                                                    if (elapsed >= 5000L) {
                                                        completed = true
                                                        val active = MaxVibrationController.toggle(context)
                                                        isVibratingActive = active
                                                        AppHapticManager.playClick()
                                                        break
                                                    }
                                                    kotlinx.coroutines.delay(30)
                                                }
                                                holdProgress = 0f
                                            }
                                            tryAwaitRelease()
                                            holdJob.cancel()
                                            holdProgress = 0f
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (finalAvatar != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = finalAvatar,
                                    contentDescription = "Аватар",
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            } else {
                                androidx.compose.foundation.Image(
                                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.avatar),
                                    contentDescription = "Аватар",
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            }

                            // Circular progress or glowing ring while holding or active
                            if (holdProgress > 0f) {
                                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                    drawArc(
                                        color = Color(0xFFFF3366),
                                        startAngle = -90f,
                                        sweepAngle = 360f * holdProgress,
                                        useCenter = false,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEEEEEE))
                                .clickable {
                                AppHapticManager.playClick()
                                launcher.launch("image/*")
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = "Изменить фото",
                                tint = Color(0xFF111111),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(userFio, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = MinTextPrimary, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 1.2.em)
                        Spacer(modifier = Modifier.height(4.dp))
                        androidx.compose.animation.Crossfade(
                            targetState = showGroupDescToggle,
                            modifier = Modifier.fillMaxWidth(),
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 800)
                        ) { showGroup ->
                            Text(
                                text = if (showGroup) "Группа $userGroup" else userDesc,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal,
                                color = MinTextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

        item {
            val acc = MinTextPrimary
            val lc = MinTextPrimary
            val subBg = if (MinBg == Color.Transparent) {
                if (isDarkTheme) Color(0xFF0E0F14) else Color(0xFFF6F6F9)
            } else MinBg
            ProfileSection("", MinCardBg, MinTextSecondary) {
                ProfileRow(
                    "Уведомления",
                    Icons.Outlined.Notifications,
                    acc,
                    MinBorder,
                    lc,
                    MinTextSecondary,
                    value = if (unreadNotifCount > 0) "$unreadNotifCount новых" else null
                ) {
                    onOpenProfileSubscreen { onClose ->
                        MinNotificationsScreen(subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent, isDarkTheme) {
                            unreadNotifCount = 0
                            onClose()
                        }
                    }
                }
                ProfileRow(
                    "Учёба и справки",
                    Icons.Outlined.Description,
                    acc,
                    MinBorder,
                    lc,
                    MinTextSecondary
                ) {
                    onOpenProfileSubscreen { onClose ->
                        MinStudyScreen(subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent, isDarkTheme) { onClose() }
                    }
                }
                ProfileRow("Зачётка", Icons.Outlined.List, acc, MinBorder, lc, MinTextSecondary) {
                    onOpenProfileSubscreen { onClose ->
                        MinGradebookScreen(subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, isDarkTheme, currentAccent) { onClose() }
                    }
                }
                ProfileRow("Группа", Icons.Outlined.Person, acc, MinBorder, lc, MinTextSecondary, value = userGroup) {
                    onOpenProfileSubscreen { onClose ->
                        MinGroupScreen(subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent, isDarkTheme) { onClose() }
                    }
                }
                if (isUserHeadman) {
                    ProfileRow("Журнал старосты", Icons.Outlined.FactCheck, acc, MinBorder, lc, MinTextSecondary) {
                        onOpenProfileSubscreen { onClose ->
                            MinHeadmanJournalScreen(subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent, isDarkTheme) { onClose() }
                        }
                    }
                }
                ProfileRow("Пропуски", Icons.Outlined.DateRange, acc, MinBorder, lc, MinTextSecondary, value = if (unexcusedHoursBadge > 0) "$unexcusedHoursBadge ч" else null, isLast = true) {
                    onOpenProfileSubscreen { onClose ->
                        MinAbsencesScreen(subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent, isDarkTheme) {
                            unexcusedHoursBadge = profilePrefs.getInt("cached_unexcused_hours", 0)
                            onClose()
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            ProfileSection("", MinCardBg, MinTextSecondary) {
                ProfileRow("Резюме и виджет ИИС", Icons.Outlined.Badge, acc, MinBorder, lc, MinTextSecondary) {
                    onOpenProfileSubscreen { onClose ->
                        MinIisResumeScreen(subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent, isDarkTheme) { onClose() }
                    }
                }
                ProfileRow("Общежитие", Icons.Outlined.Home, acc, MinBorder, lc, MinTextSecondary) {
                    onOpenProfileSubscreen { onClose ->
                        MinDormitoryAndPrivilegesScreen(0, subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent, isDarkTheme) { onClose() }
                    }
                }
                ProfileRow("Льготы", Icons.Outlined.StarOutline, acc, MinBorder, lc, MinTextSecondary) {
                    onOpenProfileSubscreen { onClose ->
                        MinDormitoryAndPrivilegesScreen(1, subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent, isDarkTheme) { onClose() }
                    }
                }
                ProfileRow("Взыскания и поощрения", Icons.Outlined.WarningAmber, acc, MinBorder, lc, MinTextSecondary) {
                    onOpenProfileSubscreen { onClose ->
                        MinPenaltiesAndIncentivesScreen(subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent, isDarkTheme) { onClose() }
                    }
                }
                ProfileRow("Объявления", Icons.Outlined.Info, acc, MinBorder, lc, MinTextSecondary, isLast = true) {
                    onOpenProfileSubscreen { onClose ->
                        MinGenericApiScreen("Объявления", "https://iis.bsuir.by/api/v1/announcements?page=0&size=20", subBg, MinCardBg, MinBorder, MinTextPrimary, MinTextSecondary, currentAccent) { onClose() }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            ProfileSection("", MinCardBg, MinTextSecondary) {
                ProfileRow("Кастомизация", Icons.Outlined.Settings, acc, MinBorder, lc, MinTextSecondary) { onOpenCustomization() }
                ProfileRow(
                    label = "О приложении и диагностика",
                    icon = Icons.Outlined.HealthAndSafety,
                    tint = acc,
                    divider = MinBorder,
                    textPrimary = lc,
                    textSecondary = MinTextSecondary,
                    isLast = true,
                    value = "v${BuildConfig.VERSION_NAME}"
                ) {
                    showDiagnosticsDialog = true
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        item {
            val localContext = androidx.compose.ui.platform.LocalContext.current
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Выйти",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFFF3B30),
                    modifier = Modifier
                        .clickable {
                            AppHapticManager.playClick()
                            NetworkClient.clearCookies(localContext)
                            val prefs = localContext.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
                            prefs.edit().clear().apply()
                            val activity = localContext as? android.app.Activity
                            activity?.finish()
                            localContext.startActivity(android.content.Intent(localContext, MainActivity::class.java))
                        }
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                )
                Text(
                    "GitHub",
                    fontSize = 13.sp,
                    color = MinTextSecondary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable {
                        AppHapticManager.playClick()
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/Elate11/IIS_BSUIR_Shedule_app"))
                        localContext.startActivity(intent)
                    }.padding(8.dp)
                )
            }
        }
        }
            }

            if (showDiagnosticsDialog) {
                var cacheSizeKb by remember {
                    mutableLongStateOf(
                        (BsuirApi.getDiskCacheSizeBytes() + TeacherAvatarCache.getCacheSizeBytes(context)) / 1024L
                    )
                }
                var crashLog by remember { mutableStateOf(CrashGuard.readLastCrashReport(context)) }
                var safeModeWasActive by remember { mutableStateOf(CrashGuard.wasSafeModeTriggered(context)) }
                var statusBanner by remember { mutableStateOf<String?>(null) }

                Dialog(onDismissRequest = { showDiagnosticsDialog = false }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(elevation = if (isDarkTheme) 24.dp else 12.dp, shape = RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(MinCardBg)
                            .border(1.dp, MinBorder, RoundedCornerShape(24.dp))
                            .padding(20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Диагностика",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MinTextPrimary
                                )
                                IconButton(
                                    onClick = { showDiagnosticsDialog = false },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = MinTextSecondary)
                                }
                            }

                            val cacheLabel = if (cacheSizeKb >= 1024L) {
                                String.format(java.util.Locale.US, "%.1f МБ", cacheSizeKb / 1024f)
                            } else {
                                "$cacheSizeKb КБ"
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MinTextPrimary.copy(alpha = 0.05f))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "IIS BSUIR Schedule v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MinTextPrimary
                                )
                                Text(
                                    "Локальный кэш (расписание + аватары): $cacheLabel",
                                    fontSize = 13.sp,
                                    color = MinTextSecondary
                                )
                                Text(
                                    "Шифрование сессии: AndroidKeyStore AES-256-GCM",
                                    fontSize = 13.sp,
                                    color = MinTextSecondary
                                )
                            }

                            if (safeModeWasActive) {
                                Text(
                                    "Был активирован безопасный режим после повторного сбоя — тяжёлые визуальные эффекты отключены.",
                                    fontSize = 12.sp,
                                    color = Color(0xFFFF9F0A),
                                    lineHeight = 1.3.em
                                )
                            }

                            statusBanner?.let { banner ->
                                Text(
                                    banner,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = currentAccent
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        AppHapticManager.playClick()
                                        BsuirApi.clearDiskCache()
                                        TeacherAvatarCache.clearCache(context)
                                        cacheSizeKb = 0L
                                        statusBanner = "Кэш очищен"
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = currentAccent.copy(alpha = 0.16f),
                                        contentColor = currentAccent
                                    )
                                ) {
                                    AutoResizedText("Очистить кэш", fontWeight = FontWeight.SemiBold, minFontSize = 11.sp)
                                }
                            }

                            val report = crashLog
                            if (report != null) {
                                Text(
                                    "Последний отчёт о сбое:",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFF453A)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black.copy(alpha = if (isDarkTheme) 0.4f else 0.06f))
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        report,
                                        fontSize = 11.sp,
                                        color = MinTextSecondary,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            AppHapticManager.playClick()
                                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("IIS Crash Report", report))
                                            statusBanner = "Лог скопирован в буфер"
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = currentAccent,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        AutoResizedText("Копировать", fontWeight = FontWeight.SemiBold, minFontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            AppHapticManager.playClick()
                                            CrashGuard.clearLastCrashReport(context)
                                            CrashGuard.consumeSafeModeFlag(context)
                                            crashLog = null
                                            safeModeWasActive = false
                                            statusBanner = "Отчёт удалён"
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFFF3B30).copy(alpha = 0.14f),
                                            contentColor = Color(0xFFFF3B30)
                                        )
                                    ) {
                                        AutoResizedText("Сбросить", fontWeight = FontWeight.SemiBold, minFontSize = 11.sp)
                                    }
                                }
                            } else {
                                Text(
                                    "Сбоев приложения не зафиксировано ✓",
                                    fontSize = 13.sp,
                                    color = Color(0xFF30D158),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            if (showReminderSettings) {
                var selectedTiming by remember {
                    mutableStateOf(profilePrefs.getString("event_reminder_timing", "1_day_before_18") ?: "1_day_before_18")
                }
                val timingOptions = listOf(
                    "1_day_before_18" to "За 1 день до события (в 18:00)",
                    "1_day_before_21" to "За 1 день до события (в 21:00)",
                    "same_day_08" to "В день события (в 08:00)",
                    "same_day_09" to "В день события (в 09:00)",
                    "2_hours_before" to "За 2 часа до события",
                    "1_hour_before" to "За 1 час до события",
                    "15_min_before" to "За 15 минут до события"
                )

                val dialogBg = MinCardBg
                val dialogBorder = MinBorder

                Dialog(onDismissRequest = { showReminderSettings = false }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(elevation = if (isDarkTheme) 24.dp else 12.dp, shape = RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(dialogBg)
                            .border(1.dp, dialogBorder, RoundedCornerShape(24.dp))
                            .padding(22.dp)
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
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(currentAccent.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.NotificationsActive,
                                            contentDescription = null,
                                            tint = currentAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Text(
                                        "Напоминания",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MinTextPrimary
                                    )
                                }
                                IconButton(onClick = { showReminderSettings = false }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = MinTextSecondary)
                                }
                            }

                            Text(
                                "Выберите, за какое время до события отправлять push-уведомление:",
                                fontSize = 14.sp,
                                color = MinTextSecondary,
                                lineHeight = 1.32.em
                            )

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                timingOptions.forEach { (key, label) ->
                                    val isSelected = key == selectedTiming
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.Transparent)
                                            .border(
                                                if (isSelected) 2.dp else 1.dp,
                                                if (isSelected) MinTextPrimary else dialogBorder,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable {
                                                AppHapticManager.playClick()
                                                selectedTiming = key
                                                profilePrefs.edit().putString("event_reminder_timing", key).apply()
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            label,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MinTextPrimary else MinTextSecondary
                                        )
                                        if (isSelected) {
                                            Icon(
                                                Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = MinTextPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(currentAccent.copy(alpha = if (isDarkTheme) 0.20f else 0.15f))
                                    .border(1.dp, currentAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .clickable {
                                        AppHapticManager.playClick()
                                        showReminderSettings = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Готово", color = currentAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
            }
        }
    }
}


data class DeanNotificationItem(
    val id: Long,
    val message: String,
    val date: String,
    val type: String, // INFO, SUCCESS, FAILURE, etc.
    val isViewed: Boolean = true
)

@Composable
fun MinNotificationsScreen(
    MinBg: androidx.compose.ui.graphics.Color,
    MinCardBg: androidx.compose.ui.graphics.Color,
    MinBorder: androidx.compose.ui.graphics.Color,
    MinTextPrimary: androidx.compose.ui.graphics.Color,
    MinTextSecondary: androidx.compose.ui.graphics.Color,
    currentAccent: androidx.compose.ui.graphics.Color,
    isDarkTheme: Boolean = true,
    onBack: () -> Unit
) {
    var notifications by remember { mutableStateOf<List<DeanNotificationItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            kotlinx.coroutines.delay(2500L)
            isRefreshing = false
        }
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Все") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    fun parseNotifications(jsonStr: String): List<DeanNotificationItem> {
        val list = mutableListOf<DeanNotificationItem>()
        try {
            val root = org.json.JSONObject(jsonStr.trim())
            val arr = root.optJSONArray("notifications") ?: root.optJSONArray("items") ?: root.optJSONArray("content")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", i.toLong())
                    val msg = obj.optString("message", "").trim()
                    val date = obj.optString("date", "").trim()
                    val type = obj.optString("type", "INFO").trim()
                    val isViewed = obj.optBoolean("isViewed", true)
                    if (msg.isNotBlank()) {
                        list.add(DeanNotificationItem(id, msg, date, type, isViewed))
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    suspend fun fetchNotifications() {
        val token = SecureAuthStorage.getAuthToken(context)
        val url = "https://iis.bsuir.by/api/v1/notifications?pageNumber=0&pageSize=50"

        // 1. Cached
        val cached = prefs.getString("cached_dean_notifications", null)
        if (!cached.isNullOrBlank() && notifications.isEmpty()) {
            val parsed = parseNotifications(cached)
            if (parsed.isNotEmpty()) {
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    notifications = parsed
                    isLoading = false
                }
            }
        }

        // 2. Network
        if (token.isNotBlank()) {
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val client = com.example.schedule.NetworkClient.client
                    val request = okhttp3.Request.Builder()
                        .url(url)
                        .addHeader("Cookie", token)
                        .addHeader("User-Agent", "Mozilla/5.0")
                        .get()
                        .build()
                    client.newCall(request).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string() ?: ""
                            if (body.isNotBlank()) {
                                prefs.edit().putString("cached_dean_notifications", body).apply()
                                val parsed = parseNotifications(body)
                                val unreadIds = parsed.filter { !it.isViewed }.map { it.id }
                                if (unreadIds.isNotEmpty()) {
                                    markDeanNotificationsAsRead(context, unreadIds)
                                } else {
                                    prefs.edit().putInt("cached_unread_notif_count", 0).apply()
                                }
                                withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    notifications = parsed
                                    isLoading = false
                                    isRefreshing = false
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                        isLoading = false
                        isRefreshing = false
                    }
                }
            }
        } else {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        fetchNotifications()
    }

    val filters = listOf("Все", "Инфо", "Успешно", "Важное")

    val filteredList = remember(notifications, selectedFilter, searchQuery) {
        var list = when (selectedFilter) {
            "Инфо" -> notifications.filter { it.type.equals("INFO", ignoreCase = true) }
            "Успешно" -> notifications.filter { it.type.equals("SUCCESS", ignoreCase = true) }
            "Важное" -> notifications.filter { it.type.equals("FAILURE", ignoreCase = true) || it.type.equals("WARNING", ignoreCase = true) }
            else -> notifications
        }
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            list = list.filter { it.message.lowercase().contains(q) || it.date.contains(q) }
        }
        list
    }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = androidx.compose.ui.Modifier.fillMaxSize().background(MinBg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 36.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)
    ) {
        item {
            // Header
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
                androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                    androidx.compose.material3.Text(
                        "Уведомления",
                        fontSize = 24.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = MinTextPrimary
                    )
                    androidx.compose.material3.Text(
                        "Деканат и ректорат • ${notifications.size}",
                        fontSize = 13.sp,
                        color = MinTextSecondary,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                    )
                }
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.Refresh,
                    contentDescription = "Обновить",
                    tint = if (isRefreshing) currentAccent else MinTextSecondary,
                    modifier = androidx.compose.ui.Modifier.size(24.dp).clickable {
                        if (!isRefreshing) {
                            isRefreshing = true
                            isLoading = true
                            scope.launch { fetchNotifications() }
                        }
                    }
                )
            }
            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(14.dp))

            // Search Bar
            if (notifications.isNotEmpty()) {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(MinCardBg)
                        .border(1.dp, MinBorder, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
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
                                fontSize = 15.sp
                            ),
                            singleLine = true,
                            modifier = androidx.compose.ui.Modifier.weight(1f).padding(vertical = 8.dp),
                            decorationBox = { innerTextField ->
                                if (searchQuery.isEmpty()) {
                                    androidx.compose.material3.Text(
                                        "Поиск",
                                        color = MinTextSecondary.copy(alpha = 0.6f),
                                        fontSize = 15.sp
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
                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(10.dp))

                // Filter chips
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                ) {
                    items(filters.size) { idx ->
                        val f = filters[idx]
                        AppleOptionChip(
                            label = f,
                            isSelected = selectedFilter == f,
                            onClick = {
                                AppHapticManager.playClick()
                                selectedFilter = f
                            },
                            isDarkTheme = isDarkTheme,
                            accentColor = currentAccent,
                            unselectedBg = MinCardBg,
                            unselectedTextColor = MinTextPrimary,
                            selectedTextColor = MinCardBg,
                            borderColorOverride = MinBorder
                        )
                    }
                }
            }
        }

        if (isLoading && notifications.isEmpty()) {
            item {
                AppleSkeletonList(count = 4, isDarkTheme = isDarkTheme)
            }
        } else if (filteredList.isEmpty()) {
            item {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(200.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    androidx.compose.material3.Text(
                        if (searchQuery.isNotEmpty()) "Ничего не найдено" else "Уведомлений нет",
                        color = MinTextSecondary,
                        fontSize = 16.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                    )
                }
            }
        } else {
            items(filteredList.size) { index ->
                val notif = filteredList[index]
                val (typeLabel, typeColor) = when {
                    notif.type.equals("SUCCESS", ignoreCase = true) -> Pair("Успешно", if (isDarkTheme) Color(0xFF4CC38A) else Color(0xFF16A34A))
                    notif.type.equals("FAILURE", ignoreCase = true) -> Pair("Важное", if (isDarkTheme) Color(0xFFE5484D) else Color(0xFFDC2626))
                    notif.type.equals("WARNING", ignoreCase = true) -> Pair("Внимание", Color(0xFFFF9500))
                    else -> Pair("Инфо", currentAccent)
                }

                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                ) {
                    // Top Row: Type Pill & Date
                    androidx.compose.foundation.layout.Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Text(
                            typeLabel,
                            fontSize = 12.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = typeColor
                        )

                        if (notif.date.isNotBlank()) {
                            androidx.compose.material3.Text(
                                notif.date,
                                fontSize = 12.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                color = MinTextSecondary
                            )
                        }
                    }

                    // Notification Message Body
                    androidx.compose.material3.Text(
                        notif.message,
                        fontSize = 14.5.sp,
                        color = MinTextPrimary,
                        lineHeight = 1.32.em,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Normal
                    )

                    if (index < filteredList.size - 1) {
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(4.dp))
                        androidx.compose.material3.HorizontalDivider(color = MinBorder.copy(alpha = 0.4f), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun MinGenericApiScreen(
    title: String,
    url: String,
    MinBg: androidx.compose.ui.graphics.Color, MinCardBg: androidx.compose.ui.graphics.Color, MinBorder: androidx.compose.ui.graphics.Color, MinTextPrimary: androidx.compose.ui.graphics.Color, MinTextSecondary: androidx.compose.ui.graphics.Color, currentAccent: androidx.compose.ui.graphics.Color,
    onBack: () -> Unit
) {
    var itemsList by remember { mutableStateOf<List<Map<String, String>>>(emptyList()) }
    var rawText by remember { mutableStateOf("Загрузка...") }
    var isRefreshing by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    val cacheKey = "cache_${url.hashCode()}"

    val parser: (String) -> List<Map<String, String>> = { bodyStr ->
        val list = mutableListOf<Map<String, String>>()
        val jsonStr = bodyStr.trim()

        fun flattenJson(obj: org.json.JSONObject): Map<String, String> {
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.opt(k)
                if (v is org.json.JSONObject) {
                    val subKeys = v.keys()
                    while (subKeys.hasNext()) {
                        val sk = subKeys.next()
                        map["$k.$sk"] = v.optString(sk)
                    }
                } else if (v !is org.json.JSONArray && v != null && v.toString() != "null") {
                    map[k] = v.toString()
                }
            }
            return map
        }

        if (jsonStr.startsWith("[")) {
            val array = org.json.JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i)
                if (obj != null) list.add(flattenJson(obj))
            }
        } else if (jsonStr.startsWith("{")) {
            val obj = org.json.JSONObject(jsonStr)
            val contentArray = obj.optJSONArray("content") ?: obj.optJSONArray("items")
            if (contentArray != null) {
                for (i in 0 until contentArray.length()) {
                    val item = contentArray.optJSONObject(i)
                    if (item != null) list.add(flattenJson(item))
                }
            } else {
                list.add(flattenJson(obj))
            }
        }
        list
    }

    suspend fun loadData(isUserRefresh: Boolean) {
        val cachedBody = prefs.getString(cacheKey, null)
        var hasCachedData = itemsList.isNotEmpty()
        if (!cachedBody.isNullOrBlank()) {
            try {
                itemsList = parser(cachedBody)
                rawText = ""
                hasCachedData = true
            } catch (_: Exception) {}
        }

        if (isUserRefresh) {
            isRefreshing = true
        } else if (!hasCachedData) {
            rawText = "Загрузка..."
        } else {
            isRefreshing = true
        }

        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val token = SecureAuthStorage.getAuthToken(context)
                val request = NetworkClient.buildGetRequest(url, token)
                com.example.schedule.NetworkClient.executeWithAuth(request, context).use { response ->
                    val body = response.body?.string()
                    if (response.isSuccessful && body != null) {
                        prefs.edit().putString(cacheKey, body).apply()
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            try {
                                itemsList = parser(body)
                                rawText = ""
                            } catch (e: Exception) {
                                if (!hasCachedData) {
                                    rawText = "Ошибка парсинга:\n$body"
                                } else if (isUserRefresh) {
                                    android.widget.Toast.makeText(context, "Ошибка обновления данных", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            isRefreshing = false
                        }
                    } else {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            if (!hasCachedData) {
                                if (response.code == 404 || response.code == 403 || response.code == 405) {
                                    rawText = ""
                                } else {
                                    rawText = "Ошибка: ${response.code}\n${body ?: ""}"
                                }
                            } else if (isUserRefresh) {
                                android.widget.Toast.makeText(context, "Ошибка обновления (${response.code})", android.widget.Toast.LENGTH_SHORT).show()
                            }
                            isRefreshing = false
                        }
                    }
                }
            } catch (e: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    if (!hasCachedData) {
                        rawText = "Нет подключения к интернету"
                    } else if (isUserRefresh) {
                        android.widget.Toast.makeText(context, "Нет подключения к интернету", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    isRefreshing = false
                }
            }
        }
    }

    LaunchedEffect(url) {
        loadData(isUserRefresh = false)
    }

    val refreshRotation = if (isRefreshing) {
        val infiniteTransition = rememberInfiniteTransition(label = "genericApiRefresh")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "genericApiRefreshAngle"
        )
        angle
    } else {
        0f
    }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = androidx.compose.ui.Modifier.fillMaxSize().background(MinBg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 40.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
    ) {
        item {
            androidx.compose.foundation.layout.Row(
                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.KeyboardArrowLeft,
                    contentDescription = "Назад",
                    tint = MinTextPrimary,
                    modifier = androidx.compose.ui.Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onBack() }
                )
                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(8.dp))
                androidx.compose.material3.Text(
                    title,
                    fontSize = 33.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = MinTextPrimary,
                    modifier = androidx.compose.ui.Modifier.weight(1f)
                )
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.Refresh,
                    contentDescription = "Обновить",
                    tint = if (isRefreshing) currentAccent else MinTextSecondary,
                    modifier = androidx.compose.ui.Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .rotate(refreshRotation)
                        .clickable {
                            if (!isRefreshing) {
                                AppHapticManager.playClick()
                                scope.launch { loadData(isUserRefresh = true) }
                            }
                        }
                )
            }
            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))
        }
        if (rawText.isNotEmpty() && itemsList.isEmpty()) {
            item {
                if (rawText == "Загрузка...") {
                    AppleSkeletonList(count = 4, isDarkTheme = MinTextPrimary.luminance() > 0.5f)
                } else {
                    androidx.compose.material3.Text(rawText, color = MinTextPrimary)
                }
            }
        } else if (itemsList.isEmpty() && rawText.isEmpty()) {
            item {
                if (title == "Объявления") {
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(top = 64.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        androidx.compose.material3.Text(":(", fontSize = 80.sp, color = MinTextSecondary.copy(alpha = 0.5f), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))
                        androidx.compose.material3.Text("пока нет объявлений", fontSize = 20.sp, color = MinTextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                    }
                } else if (title == "Взыскания") {
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(top = 64.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        androidx.compose.material3.Text(":(", fontSize = 80.sp, color = MinTextSecondary.copy(alpha = 0.5f), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))
                        androidx.compose.material3.Text("вы не очень активны", fontSize = 20.sp, color = MinTextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                    }
                } else if (title == "Льготы") {
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(top = 64.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        androidx.compose.material3.Text(":(", fontSize = 80.sp, color = MinTextSecondary.copy(alpha = 0.5f), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))
                        androidx.compose.material3.Text("льгот нет", fontSize = 20.sp, color = MinTextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                    }
                } else if (title == "Заказ ведомостей") {
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(top = 64.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        androidx.compose.material3.Text(":(", fontSize = 80.sp, color = MinTextSecondary.copy(alpha = 0.5f), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))
                        androidx.compose.material3.Text("ведомостей нет", fontSize = 20.sp, color = MinTextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                    }
                } else {
                    androidx.compose.material3.Text("Нет данных", color = MinTextSecondary)
                }
            }
        } else {
            items(itemsList.size) { index ->
                val item = itemsList[index]
                val translateStatus: (String) -> String = {
                    when (it.uppercase()) {
                        "PENDING" -> "В ожидании"
                        "APPROVED" -> "Одобрено"
                        "REJECTED" -> "Отклонено"
                        "IN_REVIEW" -> "На рассмотрении"
                        "VERIFIED" -> "Проверено"
                        "ACCEPTED" -> "Принято"
                        "ACTIVE" -> "Активно"
                        "CONFIRMED" -> "Подтверждено"
                        "ATTACHED" -> "Прикреплено"
                        "ADD" -> "Добавлено"
                        "VERIFY" -> "На проверке"
                        "WAITING" -> "В очереди"
                        else -> it
                    }
                }
                
                if (title == "Общежитие") {
                    androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(MinCardBg).padding(16.dp)) {
                        val dateRaw = item["dateOfApplication"] ?: item["date"] ?: item["createdAt"] ?: item.entries.firstOrNull { it.value.matches(Regex("\\d{4}-\\d{2}-\\d{2}.*")) }?.value ?: ""
                        val date = if (dateRaw.length >= 10) dateRaw.take(10) else dateRaw
                        
                        val actionRaw = item["status"] ?: item["action"] ?: item["status.name"] ?: item["state"] ?: item["statusName"] ?: item.entries.firstOrNull { it.key.contains("status", true) || it.key.contains("state", true) }?.value ?: "Заявление зарегистрировано"
                        val action = translateStatus(actionRaw)
                        
                        val dorm = item["dormitory"] ?: item["dormitoryName"] ?: ""
                        val room = item["room"] ?: item["roomNumber"] ?: ""
                        val note = item["note"] ?: item["comment"] ?: ""
                        
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                        ) {
                            if (date.isNotBlank()) {
                                androidx.compose.material3.Text(date, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = MinTextPrimary)
                            } else {
                                androidx.compose.material3.Text("Дата не указана", fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = MinTextSecondary)
                            }
                            androidx.compose.material3.Text(action, fontSize = 16.sp, color = currentAccent, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                        
                        if (dorm.isNotBlank() && dorm != "null") {
                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                            androidx.compose.material3.Text("Общежитие: $dorm", fontSize = 15.sp, color = MinTextPrimary)
                        }
                        if (room.isNotBlank() && room != "null") {
                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(4.dp))
                            androidx.compose.material3.Text("Комната: $room", fontSize = 15.sp, color = MinTextPrimary)
                        }
                        if (note.isNotBlank() && note != "null") {
                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                            androidx.compose.material3.Text("Примечание: $note", fontSize = 14.sp, color = MinTextSecondary)
                        }
                    }
                } else if (title == "Льготы") {
                    androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(MinCardBg).padding(16.dp)) {
                        val yearRaw = item["issueYear"] ?: item["year"] ?: item["date"]?.take(4) ?: item["createdAt"]?.take(4) ?: item.entries.firstOrNull { it.key.contains("year", true) }?.value ?: ""
                        val yearStr = if (yearRaw.isNotBlank()) yearRaw else "Год не указан"
                        
                        val isOutOfTurn = item["outOfTurn"] == "true" || item["isOutOfTurn"] == "true" || item["privilege.isOutOfTurn"] == "true" || item["privilege.outOfTurn"] == "true" || item.entries.any { it.value.contains("внеочередное", true) || it.key.contains("outOfTurn", true) && it.value == "true" }
                        val priorityText = item.values.firstOrNull { it.contains("очередное", true) }?.lowercase() ?: if (isOutOfTurn) "внеочередное" else ""
                        
                        val suffix = if (priorityText.isNotBlank()) "$priorityText получение общежития" else "получение общежития"
                        
                        androidx.compose.material3.Text("$yearStr - $suffix", fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MinTextPrimary)
                    }
                } else {
                    val displayTitle = item["name"] ?: item["title"] ?: item["type"] ?: "Запись"
                    val displayDate = item["date"] ?: item["issued"] ?: item["createdAt"]
                    
                    androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(MinCardBg).padding(16.dp)) {
                        androidx.compose.material3.Text(displayTitle, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MinTextPrimary)
                        if (displayDate != null && displayDate.isNotBlank()) {
                            androidx.compose.material3.Text(displayDate.take(10), fontSize = 12.sp, color = currentAccent)
                        }
                        androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                        
                        val content = item["content"] ?: item["reason"]
                        if (content != null && content.isNotBlank()) {
                            androidx.compose.material3.Text(content, fontSize = 14.sp, color = MinTextPrimary)
                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))
                        }
                        
                        for ((k, v) in item) {
                            val skipKeys = listOf("name", "title", "type", "date", "issued", "createdAt", "content", "reason", "id", "url")
                            if (k !in skipKeys && v.isNotBlank()) {
                                val translatedKey = when (k) {
                                    "employee.fio" -> "Преподаватель"
                                    "status" -> "Статус"
                                    "number" -> "Номер"
                                    "amount" -> "Сумма"
                                    "department.name" -> "Отдел"
                                    else -> k.replace(Regex("([A-Z])"), " $1").replace(".", " ").replaceFirstChar { it.uppercase() }
                                }
                                androidx.compose.material3.Text("$translatedKey: $v", fontSize = 14.sp, color = MinTextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfoDialog(
    title: String,
    content: String,
    MinBg: androidx.compose.ui.graphics.Color,
    MinTextPrimary: androidx.compose.ui.graphics.Color,
    MinTextSecondary: androidx.compose.ui.graphics.Color,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MinBg,
        title = {
            androidx.compose.material3.Text(
                text = title,
                fontSize = 24.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = MinTextPrimary
            )
        },
        text = {
            androidx.compose.material3.Text(
                text = content,
                fontSize = 16.sp,
                color = MinTextSecondary,
                lineHeight = 1.35.em
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                androidx.compose.material3.Text("Закрыть", color = MinTextPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            }
        }
    )
}

