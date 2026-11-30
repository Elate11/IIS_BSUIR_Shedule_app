package com.example.schedule

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class ChecklistItem(
    val id: String,
    val title: String,
    val iconName: String = "general", // "pass", "lab", "sport", "notebook", "money", "general"
    val isAuto: Boolean = false,
    val isChecked: Boolean = false
)

object BackpackChecklistManager {
    private const val PREFS_NAME = "backpack_checklist_prefs"
    private const val KEY_CHECKED_PREFIX = "checked_"
    private const val KEY_CUSTOM_PREFIX = "custom_"
    private val gson = Gson()

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Генерирует авто-список вещей на день на основе пар:
     * - Пропуск / Студак (всегда)
     * - Форма и сменка (если физкультура)
     * - Халат / калькулятор / методичка (если физика/химия/электроника лаба)
     * - Флешка / ноут / отчёт по лабе (если ЛР по программированию/ИТ)
     * - Тетрадь и ручка (если есть ЛК / ПЗ)
     * - Студенческий / зачётка (если экзамен / зачёт)
     */
    fun generateAutoItems(lessons: List<Lesson>): List<ChecklistItem> {
        val items = mutableListOf<ChecklistItem>()

        // 1. Всегда актуально
        items.add(
            ChecklistItem(
                id = "auto_pass",
                title = "Пропуск и студенческий",
                iconName = "pass",
                isAuto = true
            )
        )

        val hasSport = lessons.any {
            it.title.contains("физ", ignoreCase = true) ||
            it.lessonType.contains("физ", ignoreCase = true) ||
            it.subjectFullName.contains("физ", ignoreCase = true)
        }
        if (hasSport) {
            items.add(
                ChecklistItem(
                    id = "auto_sport",
                    title = "Спортивная форма и сменка",
                    iconName = "sport",
                    isAuto = true
                )
            )
        }

        val hasLab = lessons.any { it.lessonType.equals("ЛР", ignoreCase = true) || it.lessonType.contains("лаб", ignoreCase = true) }
        val hasPhysicsOrChemistry = lessons.any {
            val t = "${it.title} ${it.subjectFullName}".lowercase()
            t.contains("физик") || t.contains("хим") || t.contains("электрон") || t.contains("схемотех") || t.contains("электротех")
        }

        if (hasLab && hasPhysicsOrChemistry) {
            items.add(
                ChecklistItem(
                    id = "auto_coat",
                    title = "Лабораторный халат / калькулятор",
                    iconName = "lab",
                    isAuto = true
                )
            )
        }

        if (hasLab) {
            items.add(
                ChecklistItem(
                    id = "auto_lab_report",
                    title = "Отчёт по лабе / флешка / ноут",
                    iconName = "lab",
                    isAuto = true
                )
            )
        }

        val hasLecturesOrPractices = lessons.any {
            it.lessonType.equals("ЛК", ignoreCase = true) || it.lessonType.equals("ПЗ", ignoreCase = true)
        }
        if (hasLecturesOrPractices) {
            items.add(
                ChecklistItem(
                    id = "auto_notebook",
                    title = "Тетрадь и пишущая ручка",
                    iconName = "notebook",
                    isAuto = true
                )
            )
        }

        val hasExam = lessons.any {
            it.lessonType.contains("экз", ignoreCase = true) || it.lessonType.contains("зач", ignoreCase = true)
        }
        if (hasExam) {
            items.add(
                ChecklistItem(
                    id = "auto_exam_pass",
                    title = "Зачётка / допуск к экзамену",
                    iconName = "pass",
                    isAuto = true
                )
            )
        }

        return items
    }

    /**
     * Получить полный список (авто + кастомные) со статусом выполнения для конкретной даты (dd.MM.yyyy)
     */
    fun getItemsForDate(context: Context, dateStr: String, lessons: List<Lesson>): List<ChecklistItem> {
        val sp = prefs(context)
        val checkedSet = sp.getStringSet("${KEY_CHECKED_PREFIX}$dateStr", emptySet()) ?: emptySet()

        // Пользовательские вещи на этот день
        val customJson = sp.getString("${KEY_CUSTOM_PREFIX}$dateStr", null)
        val customItems: List<ChecklistItem> = if (!customJson.isNullOrBlank()) {
            try {
                val type = object : TypeToken<List<ChecklistItem>>() {}.type
                gson.fromJson(customJson, type) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        val autoItems = generateAutoItems(lessons)
        val combined = autoItems + customItems

        return combined.map { item ->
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

        // также убираем из чекнутых
        val checkKey = "${KEY_CHECKED_PREFIX}$dateStr"
        val checkedSet = sp.getStringSet(checkKey, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (checkedSet.contains(itemId)) {
            checkedSet.remove(itemId)
            sp.edit().putStringSet(checkKey, checkedSet).apply()
        }
    }
}
