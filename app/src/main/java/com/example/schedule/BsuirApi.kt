package com.example.schedule

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class BsuirScheduleResponse(
    val schedules: Map<String, List<BsuirLesson>>?,
    val nextSchedules: Map<String, List<BsuirLesson>>?,
    val exams: List<BsuirLesson>?,
    val currentWeekNumber: Int?,
    val studentGroupDto: BsuirStudentGroup?,
    val employeeDto: BsuirEmployee?,
    val startDate: String?,
    val endDate: String?,
    val startExamsDate: String?,
    val endExamsDate: String?,
    val currentTerm: String?,
    val nextTerm: String?
)

data class ScheduleFetchResult(
    val data: BsuirScheduleResponse?,
    val fromNetwork: Boolean
)

data class BsuirLesson(
    val subject: String?,
    val subjectFullName: String?,
    val lessonTypeAbbrev: String?,
    val startLessonTime: String?,
    val endLessonTime: String?,
    val numSubgroup: Int?,
    val weekNumber: List<Int>?,
    val auditories: List<String>?,
    val employees: List<BsuirEmployee>?,
    val studentGroups: List<BsuirStudentGroup>?,
    val dateLesson: String? = null,
    val startLessonDate: String? = null,
    val endLessonDate: String? = null,
    val note: String? = null,
    val announcement: Boolean? = null
)

data class BsuirEmployee(
    val firstName: String?,
    val lastName: String?,
    val middleName: String?,
    val photoLink: String?,
    val degree: String?,
    val rank: String?,
    val id: Int?,
    val urlId: String?,
    val fio: String?,
    val academicDepartment: List<String>?
) {
    val fullName: String get() = listOfNotNull(lastName, firstName, middleName)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(" ")
}

data class BsuirAuditoryType(
    val id: Int?,
    val name: String?,
    val abbrev: String?
)

data class BsuirBuildingNumber(
    val id: Int?,
    val name: String?
)

data class BsuirDepartment(
    val idDepartment: Int?,
    val abbrev: String?,
    val name: String?
)

data class BsuirAuditoryDto(
    val id: Int?,
    val name: String?,
    val note: String?,
    val capacity: Int?,
    val auditoryType: BsuirAuditoryType?,
    val buildingNumber: BsuirBuildingNumber?,
    val department: BsuirDepartment?
) {
    val buildingDigit: String
        get() = buildingNumber?.name?.firstOrNull { it.isDigit() }?.toString()
            ?: buildingNumber?.id?.toString().orEmpty()

    val displayName: String
        get() {
            val n = name?.trim().orEmpty()
            val b = buildingDigit
            return when {
                n.isBlank() -> ""
                n.contains("-") || b.isBlank() -> n
                else -> "$n-$b"
            }
        }
}

data class BsuirStudentGroup(
    val name: String?,
    val facultyAbbrev: String?,
    val specialityAbbrev: String?,
    val course: Int?,
    val id: Int?,
    val specialityName: String? = null
)

data class BsuirRatingResponse(
    val subjects: List<BsuirRatingSubject>?,
    val deadlines: List<BsuirRatingDeadlineGroup>?,
    val percentageMarks: List<BsuirRatingPercentageMark>?
)

data class BsuirRatingSubject(
    val id: Int?,
    val name: String?,
    val abbrev: String?,
    val lessonTypes: List<BsuirRatingLessonType>?
)

data class BsuirRatingLessonType(
    val id: Int?,
    val abbrev: String?,
    val termHoursId: Int?,
    val lessons: List<BsuirRatingLesson>?
)

data class BsuirRatingLesson(
    val id: Int?,
    val controlPoint: String?,
    val dateString: String?,
    val gradebookOmissions: Int?,
    val marks: List<BsuirRatingMark>?,
    val subGroup: Int?
)

data class BsuirRatingMark(
    val mark: Int?,
    val taskNumber: Int?
)

data class BsuirRatingDeadlineGroup(
    val termHoursId: Int?,
    val labCount: Int?,
    val taskCount: Int?,
    val deadlines: List<BsuirRatingDeadline>?
)

data class BsuirRatingDeadline(
    val lessonId: Int?,
    val taskNumber: Int?
)

data class BsuirRatingPercentageMark(
    val discipline: String?,
    val date: String?,
    val number: Double?
)

object BsuirApi {
    private val gson = Gson()
    private const val BASE_URL = "https://iis.bsuir.by/api/v1"
    private const val WEEK_CACHE_PREFS = "bsuir_week_cache"
    private const val ONE_WEEK_MS = 7L * 24L * 60L * 60L * 1000L

    @Volatile
    private var storageDir: File? = null

    @Volatile
    private var appContext: Context? = null

    private val employeeScheduleCache = ConcurrentHashMap<String, BsuirScheduleResponse>()

    fun initCache(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        if (storageDir == null) {
            storageDir = File(appCtx.filesDir, "bsuir_schedule_cache").apply {
                if (!exists()) mkdirs()
            }
        }
    }

    internal fun sanitizeCacheKey(key: String): String {
        return key.replace(Regex("[^a-zA-Z0-9_\\-.]"), "_")
    }

    private fun encodeUrlPart(value: String): String {
        return try {
            URLEncoder.encode(value.trim(), "UTF-8").replace("+", "%20")
        } catch (_: Exception) {
            value.trim()
        }
    }

    private fun readDiskCache(key: String): String? {
        val dir = storageDir ?: return null
        return try {
            val file = File(dir, "${sanitizeCacheKey(key)}.json")
            if (file.exists() && file.length() > 2L) file.readText() else null
        } catch (_: Exception) {
            null
        }
    }

    /** Atomic write via temp file + rename so crashes mid-write never corrupt cached JSON. */
    private fun writeDiskCache(key: String, json: String) {
        if (json.isBlank() || json == "{}" || json == "[]") return
        val dir = storageDir ?: return
        try {
            if (!dir.exists()) dir.mkdirs()
            val safeKey = sanitizeCacheKey(key)
            val target = File(dir, "$safeKey.json")
            val tmp = File(dir, "$safeKey.json.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun getDiskCacheSizeBytes(): Long {
        val dir = storageDir ?: return 0L
        return try {
            dir.listFiles()?.sumOf { it.length() } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun clearDiskCache() {
        employeeScheduleCache.clear()
        val dir = storageDir ?: return
        try {
            dir.listFiles()?.forEach { it.delete() }
        } catch (_: Exception) {
        }
    }

    private fun fetchJson(urlString: String): String {
        return try {
            val request = NetworkClient.buildGetRequest(urlString)
            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    ""
                } else {
                    response.body?.string().orEmpty()
                }
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun getCachedAllGroups(): List<BsuirStudentGroup> {
        val cached = readDiskCache("all_student_groups") ?: return emptyList()
        return try {
            val type = object : TypeToken<List<BsuirStudentGroup>>() {}.type
            gson.fromJson<List<BsuirStudentGroup>>(cached, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getAllGroups(): List<BsuirStudentGroup> = withContext(Dispatchers.IO) {
        try {
            val json = fetchJson("$BASE_URL/student-groups")
            if (json.isNotBlank() && json != "[]") {
                val type = object : TypeToken<List<BsuirStudentGroup>>() {}.type
                val parsed = gson.fromJson<List<BsuirStudentGroup>>(json, type)
                if (!parsed.isNullOrEmpty()) {
                    writeDiskCache("all_student_groups", json)
                    return@withContext parsed
                }
            }
            getCachedAllGroups()
        } catch (_: Exception) {
            getCachedAllGroups()
        }
    }

    fun saveGroupInfo(group: BsuirStudentGroup) {
        val cleanName = group.name?.trim().orEmpty()
        if (cleanName.isBlank()) return
        try {
            writeDiskCache("info_group_$cleanName", gson.toJson(group))
        } catch (_: Exception) {}
    }

    fun getCachedGroupInfo(groupName: String): BsuirStudentGroup? {
        val cleanName = groupName.trim()
        if (cleanName.isBlank()) return null
        val cached = readDiskCache("info_group_$cleanName") ?: return null
        return try {
            gson.fromJson(cached, BsuirStudentGroup::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun saveEmployeeInfo(employee: BsuirEmployee) {
        val cleanId = employee.urlId?.trim().orEmpty()
        if (cleanId.isBlank()) return
        try {
            writeDiskCache("info_emp_$cleanId", gson.toJson(employee))
        } catch (_: Exception) {}
    }

    fun getCachedEmployeeInfo(urlId: String): BsuirEmployee? {
        val cleanId = urlId.trim()
        if (cleanId.isBlank()) return null
        val cached = readDiskCache("info_emp_$cleanId") ?: return null
        return try {
            gson.fromJson(cached, BsuirEmployee::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun getCachedAllEmployees(): List<BsuirEmployee> {
        val cached = readDiskCache("all_employees") ?: return emptyList()
        return try {
            val type = object : TypeToken<List<BsuirEmployee>>() {}.type
            gson.fromJson<List<BsuirEmployee>>(cached, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getAllEmployees(): List<BsuirEmployee> = withContext(Dispatchers.IO) {
        try {
            val json = fetchJson("$BASE_URL/employees/all")
            if (json.isNotBlank() && json != "[]") {
                val type = object : TypeToken<List<BsuirEmployee>>() {}.type
                val parsed = gson.fromJson<List<BsuirEmployee>>(json, type)
                if (!parsed.isNullOrEmpty()) {
                    writeDiskCache("all_employees", json)
                    return@withContext parsed
                }
            }
            getCachedAllEmployees()
        } catch (_: Exception) {
            getCachedAllEmployees()
        }
    }

    fun getCachedAllAuditories(): List<BsuirAuditoryDto> {
        val cached = readDiskCache("all_auditories") ?: return emptyList()
        return try {
            val type = object : TypeToken<List<BsuirAuditoryDto>>() {}.type
            gson.fromJson<List<BsuirAuditoryDto>>(cached, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getAllAuditories(): List<BsuirAuditoryDto> = withContext(Dispatchers.IO) {
        try {
            val json = fetchJson("$BASE_URL/auditories")
            if (json.isNotBlank() && json != "[]") {
                val type = object : TypeToken<List<BsuirAuditoryDto>>() {}.type
                val parsed = gson.fromJson<List<BsuirAuditoryDto>>(json, type)
                if (!parsed.isNullOrEmpty()) {
                    writeDiskCache("all_auditories", json)
                    return@withContext parsed
                }
            }
            getCachedAllAuditories()
        } catch (_: Exception) {
            getCachedAllAuditories()
        }
    }

    fun getCachedGroupSchedule(groupNumber: String): BsuirScheduleResponse? {
        var trimmed = groupNumber.trim()
        if (trimmed == "114001" || trimmed.isEmpty()) trimmed = "310101"
        val cached = readDiskCache("sched_group_$trimmed") ?: return null
        return try {
            gson.fromJson(cached, BsuirScheduleResponse::class.java)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getGroupScheduleWithSource(groupNumber: String): ScheduleFetchResult = withContext(Dispatchers.IO) {
        var trimmed = groupNumber.trim()
        if (trimmed == "114001" || trimmed.isEmpty()) trimmed = "310101"
        val cacheKey = "sched_group_$trimmed"
        val encoded = encodeUrlPart(trimmed)
        try {
            val json = fetchJson("$BASE_URL/schedule?studentGroup=$encoded")
            if (json.isNotBlank() && json != "{}") {
                val parsed = gson.fromJson(json, BsuirScheduleResponse::class.java)
                if (parsed != null) {
                    writeDiskCache(cacheKey, json)
                    return@withContext ScheduleFetchResult(parsed, fromNetwork = true)
                }
            }
            val fallbackJson = fetchJson("$BASE_URL/schedules?studentGroup=$encoded")
            if (fallbackJson.isNotBlank() && fallbackJson != "{}") {
                val parsed = gson.fromJson(fallbackJson, BsuirScheduleResponse::class.java)
                if (parsed != null) {
                    writeDiskCache(cacheKey, fallbackJson)
                    return@withContext ScheduleFetchResult(parsed, fromNetwork = true)
                }
            }
            ScheduleFetchResult(getCachedGroupSchedule(trimmed), fromNetwork = false)
        } catch (_: Exception) {
            ScheduleFetchResult(getCachedGroupSchedule(trimmed), fromNetwork = false)
        }
    }

    suspend fun getGroupSchedule(groupNumber: String): BsuirScheduleResponse? =
        getGroupScheduleWithSource(groupNumber).data

    fun getCachedEmployeeSchedule(urlId: String): BsuirScheduleResponse? {
        val cleanId = urlId.trim()
        if (cleanId.isBlank()) return null
        employeeScheduleCache[cleanId]?.let { return it }
        val cached = readDiskCache("sched_emp_$cleanId") ?: return null
        return try {
            gson.fromJson(cached, BsuirScheduleResponse::class.java)?.also {
                employeeScheduleCache[cleanId] = it
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getEmployeeScheduleWithSource(urlId: String): ScheduleFetchResult = withContext(Dispatchers.IO) {
        val cleanId = urlId.trim()
        if (cleanId.isBlank()) return@withContext ScheduleFetchResult(null, fromNetwork = false)
        val cacheKey = "sched_emp_$cleanId"
        val encoded = encodeUrlPart(cleanId)
        try {
            val json = fetchJson("$BASE_URL/employees/schedule/$encoded")
            if (json.isNotBlank() && json != "{}") {
                val parsed = gson.fromJson(json, BsuirScheduleResponse::class.java)
                if (parsed != null) {
                    writeDiskCache(cacheKey, json)
                    employeeScheduleCache[cleanId] = parsed
                    return@withContext ScheduleFetchResult(parsed, fromNetwork = true)
                }
            }
            ScheduleFetchResult(getCachedEmployeeSchedule(cleanId), fromNetwork = false)
        } catch (_: Exception) {
            ScheduleFetchResult(getCachedEmployeeSchedule(cleanId), fromNetwork = false)
        }
    }

    suspend fun getEmployeeSchedule(urlId: String): BsuirScheduleResponse? =
        getEmployeeScheduleWithSource(urlId).data

    suspend fun getOrFetchEmployeeSchedule(urlId: String): BsuirScheduleResponse? = withContext(Dispatchers.IO) {
        val cleanId = urlId.trim()
        if (cleanId.isBlank()) return@withContext null
        employeeScheduleCache[cleanId]?.let { return@withContext it }
        getCachedEmployeeSchedule(cleanId)?.let { return@withContext it }
        val sched = getEmployeeSchedule(cleanId)
        if (sched != null) {
            employeeScheduleCache[cleanId] = sched
        }
        sched
    }

    suspend fun resolveAllGroupsForLesson(
        teacherUrlId: String,
        dayOfWeekInt: Int,
        startTime: String,
        subjectTitle: String,
        lessonType: String,
        fallbackGroups: List<String> = emptyList(),
        currentGroup: String = "",
        dateLesson: String? = null
    ): List<String> = withContext(Dispatchers.IO) {
        if (teacherUrlId.isBlank()) return@withContext fallbackGroups
        val teacherSched = getOrFetchEmployeeSchedule(teacherUrlId) ?: return@withContext fallbackGroups

        if (dateLesson != null) {
            val exams = teacherSched.exams ?: emptyList()
            for (el in exams) {
                if (el.dateLesson == dateLesson && (startTime.isBlank() || el.startLessonTime == startTime)) {
                    val grps = el.studentGroups?.mapNotNull { it.name?.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                    if (grps.isNotEmpty()) {
                        if (currentGroup.isBlank() || grps.contains(currentGroup)) return@withContext grps
                    }
                }
            }
        }

        val dayName = when (dayOfWeekInt) {
            1 -> "Понедельник"
            2 -> "Вторник"
            3 -> "Среда"
            4 -> "Четверг"
            5 -> "Пятница"
            6 -> "Суббота"
            7 -> "Воскресенье"
            else -> ""
        }

        val schedMap = (if (!teacherSched.schedules.isNullOrEmpty()) teacherSched.schedules else teacherSched.nextSchedules) ?: emptyMap()
        val candidateLessons = mutableListOf<BsuirLesson>()

        if (dayName.isNotBlank() && schedMap.containsKey(dayName)) {
            candidateLessons.addAll(schedMap[dayName] ?: emptyList())
        } else {
            schedMap.values.forEach { candidateLessons.addAll(it) }
        }

        var bestMatch: List<String>? = null
        val cleanSubj = subjectTitle.trim()

        for (tl in candidateLessons) {
            val tTime = tl.startLessonTime ?: ""
            val tSubj = (tl.subject ?: tl.subjectFullName ?: "").trim()
            val tType = tl.lessonTypeAbbrev ?: ""

            val timeMatches = tTime == startTime
            if (!timeMatches) continue

            val subjMatches = cleanSubj.isBlank() ||
                tSubj.contains(cleanSubj, ignoreCase = true) ||
                cleanSubj.contains(tSubj, ignoreCase = true)
            val typeMatches = lessonType.isBlank() || tType.equals(lessonType, ignoreCase = true)

            if (subjMatches || typeMatches) {
                val grps = tl.studentGroups?.mapNotNull { it.name?.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                if (grps.isNotEmpty()) {
                    if (currentGroup.isNotBlank() && grps.contains(currentGroup)) {
                        return@withContext grps
                    }
                    if (bestMatch == null || grps.size > bestMatch.size) {
                        bestMatch = grps
                    }
                }
            }
        }

        return@withContext bestMatch?.takeIf { it.isNotEmpty() } ?: fallbackGroups
    }

    internal fun computeProjectedWeek(savedWeek: Int, savedMondayMs: Long, currentMondayMs: Long): Int {
        val weeksElapsed = ((currentMondayMs - savedMondayMs) / ONE_WEEK_MS).toInt()
        val zeroBased = ((savedWeek - 1) + weeksElapsed) % 4
        return (if (zeroBased < 0) zeroBased + 4 else zeroBased) + 1
    }

    private fun currentMondayEpochMs(): Long {
        val cal = java.util.Calendar.getInstance()
        cal.firstDayOfWeek = java.util.Calendar.MONDAY
        cal.set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY)
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    suspend fun getCurrentWeek(): Int = withContext(Dispatchers.IO) {
        val nowMonday = currentMondayEpochMs()
        try {
            val json = fetchJson("$BASE_URL/schedule/current-week")
            val num = json.trim().toIntOrNull()
            if (num != null && num in 1..4) {
                appContext?.getSharedPreferences(WEEK_CACHE_PREFS, Context.MODE_PRIVATE)
                    ?.edit()
                    ?.putInt("saved_week", num)
                    ?.putLong("saved_monday_ms", nowMonday)
                    ?.apply()
                return@withContext num
            }
        } catch (_: Exception) {
        }
        // Offline fallback: project from last synced server week or calendar calculation
        val sp = appContext?.getSharedPreferences(WEEK_CACHE_PREFS, Context.MODE_PRIVATE)
        val savedWeek = sp?.getInt("saved_week", -1) ?: -1
        val savedMonday = sp?.getLong("saved_monday_ms", 0L) ?: 0L
        if (savedWeek in 1..4 && savedMonday > 0L) {
            return@withContext computeProjectedWeek(savedWeek, savedMonday, nowMonday)
        }
        getBsuirWeekForCalendarDay(7).second
    }

    suspend fun getPersonalRating(token: String, context: Context? = null): BsuirRatingResponse? = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext null
        try {
            val req = NetworkClient.buildGetRequest("$BASE_URL/personal-rating", token)
            val callResp = if (context != null) {
                NetworkClient.executeWithAuth(req, context)
            } else {
                NetworkClient.client.newCall(req).execute()
            }
            callResp.use { resp ->
                if (resp.isSuccessful) {
                    val json = resp.body?.string()
                    if (!json.isNullOrBlank() && json != "{}") {
                        gson.fromJson(json, BsuirRatingResponse::class.java)
                    } else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getMarkBook(token: String, context: Context? = null): String? = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext null
        try {
            val req = NetworkClient.buildGetRequest("$BASE_URL/markbook", token)
            val callResp = if (context != null) {
                NetworkClient.executeWithAuth(req, context)
            } else {
                NetworkClient.client.newCall(req).execute()
            }
            callResp.use { resp ->
                if (resp.isSuccessful) {
                    resp.body?.string()
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
