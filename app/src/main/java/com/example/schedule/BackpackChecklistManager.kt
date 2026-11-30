package com.example.schedule

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class ChecklistItem(
    val id: String,
    val title: String,
    val iconName: String = "general",
    val isAuto: Boolean = false,
    val isChecked: Boolean = false,
    val lessonKey: String? = null // привязка к паре (subject + type)
)

object BackpackChecklistManager {
    private const val PREFS_NAME = "backpack_checklist_prefs"
    private const val KEY_CHECKED_PREFIX = "checked_"
    private const val KEY_CUSTOM_PREFIX = "custom_"
    private const val KEY_LESSON_CUSTOM_PREFIX = "lesson_custom_"
    private val gson = Gson()

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getLessonKey(lesson: Lesson): String {
        return "${lesson.title.trim().lowercase()}_${lesson.lessonType.trim().lowercase()}"
    }

    /**
     * Авто-список вещей для конкретной пары
     */
    fun generateAutoItemsForSingleLesson(lesson: Lesson): List<ChecklistItem> {
        val items = mutableListOf<ChecklistItem>()
        val lKey = getLessonKey(lesson)

        val isSport = lesson.title.contains("физ", ignoreCase = true) ||
                      lesson.lessonType.contains("физ", ignoreCase = true) ||
                      lesson.subjectFullName.contains("физ", ignoreCase = true)
        if (isSport) {
            items.add(
                ChecklistItem(
                    id = "auto_sport_$lKey",
                    title = "Спортивная форма и сменка",
                    iconName = "sport",
                    isAuto = true,
                    lessonKey = lKey
                )
            )
        }

        val isLab = lesson.lessonType.equals("ЛР", ignoreCase = true) || lesson.lessonType.contains("лаб", ignoreCase = true)
        if (isLab) {
            items.add(
                ChecklistItem(
                    id = "auto_lab_$lKey",
                    title = "Отчёт по лабе / флешка / ноут",
                    iconName = "lab",
                    isAuto = true,
                    lessonKey = lKey
                )
            )
        }

        val isLectureOrPractice = lesson.lessonType.equals("ЛК", ignoreCase = true) || lesson.lessonType.equals("ПЗ", ignoreCase = true)
        if (isLectureOrPractice) {
            items.add(
                ChecklistItem(
                    id = "auto_notebook_$lKey",
                    title = "Тетрадь и пишущая ручка",
                    iconName = "notebook",
                    isAuto = true,
                    lessonKey = lKey
                )
            )
        }

        val isExam = lesson.lessonType.contains("экз", ignoreCase = true) || lesson.lessonType.contains("зач", ignoreCase = true)
        if (isExam) {
            items.add(
                ChecklistItem(
                    id = "auto_exam_$lKey",
                    title = "Зачётка / допуск",
                    iconName = "pass",
                    isAuto = true,
                    lessonKey = lKey
                )
            )
        }

        return items
    }

    /**
     * Получить список кастомных вещей, закрепленных за конкретной парой (сохраняются на весь семестр)
     */
    fun getCustomItemsForLesson(context: Context, lesson: Lesson): List<ChecklistItem> {
        val sp = prefs(context)
        val lKey = getLessonKey(lesson)
        val key = "${KEY_LESSON_CUSTOM_PREFIX}$lKey"
        val json = sp.getString(key, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<ChecklistItem>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addCustomItemForLesson(context: Context, lesson: Lesson, title: String): ChecklistItem {
        val sp = prefs(context)
        val lKey = getLessonKey(lesson)
        val key = "${KEY_LESSON_CUSTOM_PREFIX}$lKey"
        val list = getCustomItemsForLesson(context, lesson).toMutableList()
        val newItem = ChecklistItem(
            id = "lesson_${lKey}_${System.currentTimeMillis()}",
            title = title.trim(),
            iconName = "general",
            isAuto = false,
            isChecked = false,
            lessonKey = lKey
        )
        list.add(newItem)
        sp.edit().putString(key, gson.toJson(list)).apply()
        return newItem
    }

    fun removeCustomItemForLesson(context: Context, lesson: Lesson, itemId: String) {
        val sp = prefs(context)
        val lKey = getLessonKey(lesson)
        val key = "${KEY_LESSON_CUSTOM_PREFIX}$lKey"
        val list = getCustomItemsForLesson(context, lesson).toMutableList()
        list.removeAll { it.id == itemId }
        sp.edit().putString(key, gson.toJson(list)).apply()
    }

    /**
     * Все вещи для конкретной пары (авто + закрепленные), со статусом чека на указанную дату
     */
    fun getAllItemsForLessonOnDate(context: Context, dateStr: String, lesson: Lesson): List<ChecklistItem> {
        val sp = prefs(context)
        val checkedSet = sp.getStringSet("${KEY_CHECKED_PREFIX}$dateStr", emptySet()) ?: emptySet()
        val auto = generateAutoItemsForSingleLesson(lesson)
        val custom = getCustomItemsForLesson(context, lesson)
        return (auto + custom).map { item ->
            item.copy(isChecked = checkedSet.contains(item.id))
        }
    }

    /**
     * Собрать общий список рюкзака на день со всех пар + общие вещи
     */
    fun getItemsForDate(context: Context, dateStr: String, lessons: List<Lesson>): List<ChecklistItem> {
        val sp = prefs(context)
        val checkedSet = sp.getStringSet("${KEY_CHECKED_PREFIX}$dateStr", emptySet()) ?: emptySet()

        val allItems = mutableListOf<ChecklistItem>()

        // 1. Всегда актуально
        allItems.add(
            ChecklistItem(
                id = "auto_pass",
                title = "Пропуск и студенческий",
                iconName = "pass",
                isAuto = true
            )
        )

        // 2. Вещи от каждой пары дня (авто + привязанные пользователем к предмету)
        lessons.forEach { l ->
            val autoForL = generateAutoItemsForSingleLesson(l)
            val customForL = getCustomItemsForLesson(context, l)
            allItems.addAll(autoForL)
            allItems.addAll(customForL.map { it.copy(title = "${it.title} (${l.title})") })
        }

        // 3. Кастомные вещи на конкретную дату
        val dayCustomJson = sp.getString("${KEY_CUSTOM_PREFIX}$dateStr", null)
        if (!dayCustomJson.isNullOrBlank()) {
            try {
                val type = object : TypeToken<List<ChecklistItem>>() {}.type
                val dayCustom: List<ChecklistItem> = gson.fromJson(dayCustomJson, type) ?: emptyList()
                allItems.addAll(dayCustom)
            } catch (_: Exception) {}
        }

        // Дедупликация одинаковых авто-пунктов (например, несколько ЛК не плодят 3 тетради)
        val distinct = allItems.distinctBy { it.title.trim().lowercase() }

        return distinct.map { item ->
            item.copy(isChecked = checkedSet.contains(item.id))
        }
    }

    fun toggleItemChecked(context: Context, dateStr: String, itemId: String) {
        val sp = prefs(context)
        val key = "${KEY_CHECKED_PREFIX}$dateStr"
        val currentSet = sp.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (currentSet.contains(itemId)) {
            currentSet.remove(itemId)
        } else {
            currentSet.add(itemId)
        }
        sp.edit().putStringSet(key, currentSet).apply()
    }

    fun addCustomItem(context: Context, dateStr: String, title: String): ChecklistItem {
        val sp = prefs(context)
        val key = "${KEY_CUSTOM_PREFIX}$dateStr"
        val customJson = sp.getString(key, null)
        val currentList: MutableList<ChecklistItem> = if (!customJson.isNullOrBlank()) {
            try {
                val type = object : TypeToken<List<ChecklistItem>>() {}.type
                (gson.fromJson<List<ChecklistItem>>(customJson, type) ?: emptyList()).toMutableList()
            } catch (_: Exception) {
                mutableListOf()
            }
        } else {
            mutableListOf()
        }

        val newItem = ChecklistItem(
            id = "custom_${System.currentTimeMillis()}",
            title = title.trim(),
            iconName = "general",
            isAuto = false,
            isChecked = false
        )
        currentList.add(newItem)
        sp.edit().putString(key, gson.toJson(currentList)).apply()
        return newItem
    }

    fun removeCustomItem(context: Context, dateStr: String, itemId: String) {
        val sp = prefs(context)
        val key = "${KEY_CUSTOM_PREFIX}$dateStr"
        val customJson = sp.getString(key, null) ?: return
        try {
            val type = object : TypeToken<List<ChecklistItem>>() {}.type
            val currentList = (gson.fromJson<List<ChecklistItem>>(customJson, type) ?: emptyList()).toMutableList()
            currentList.removeAll { it.id == itemId }
            sp.edit().putString(key, gson.toJson(currentList)).apply()
        } catch (_: Exception) {}

        val checkKey = "${KEY_CHECKED_PREFIX}$dateStr"
        val checkedSet = sp.getStringSet(checkKey, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (checkedSet.contains(itemId)) {
            checkedSet.remove(itemId)
            sp.edit().putStringSet(checkKey, checkedSet).apply()
        }
    }
}
