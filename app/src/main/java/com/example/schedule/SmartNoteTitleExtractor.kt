package com.example.schedule

private val KNOWN_BSUIR_ACRONYMS = mapOf(
    "твимс" to "ТВиМС",
    "аисд" to "АиСД",
    "сяп" to "СЯП",
    "оаип" to "ОАиП",
    "ооп" to "ООП",
    "ос" to "ОС",
    "бд" to "БД",
    "кс" to "КС",
    "кгиг" to "КГиГ",
    "пирв" to "ПиРВ",
    "мпс" to "МПС",
    "эвм" to "ЭВМ",
    "вмсис" to "ВМСиС",
    "поит" to "ПОИТ",
    "иитп" to "ИИТП",
    "кпо" to "КПО",
    "кпи" to "КПиЯП",
    "кпияп" to "КПиЯП",
    "вт" to "ВТ",
    "дм" to "ДМ",
    "ма" to "МА",
    "лааг" to "ЛААГ",
    "лр" to "ЛР",
    "пз" to "ПЗ",
    "лк" to "ЛК",
    "кр" to "КР",
    "дз" to "ДЗ"
)

private val LEADING_INTENT_FILLERS = setOf(
    "надо", "нужно", "необходимо", "срочно", "обязательно", "пожалуйста",
    "короче", "типа", "завтра", "сегодня", "вечером", "утром", "не", "забыть"
)

private val LEADING_ACTION_VERBS = setOf(
    "написать", "сделать", "подготовить", "сдать", "выучить", "повторить",
    "прочитать", "решить", "доделать", "переписать", "распечатать", "купить",
    "принести", "взять", "отправить", "скинуть", "посмотреть", "проверить",
    "оформить", "составить", "нарисовать", "посчитать", "найти", "заполнить",
    "скачать", "установить", "настроить", "защитить", "исправить", "дописать",
    "выполнить", "пройти", "открыть", "собрать", "закинуть", "сбросить"
)

private val CONTAINER_ARTIFACT_WORDS = setOf(
    "бумажку", "бумагу", "листок", "листик", "лист", "листочек",
    "шпору", "шпаргалку", "файлик", "файл", "документ", "заметку", "текст"
)

private val INSTRUMENTAL_TO_NOMINATIVE = mapOf(
    "определениями" to "определения",
    "определением" to "определение",
    "формулами" to "формулы",
    "формулой" to "формула",
    "примерами" to "примеры",
    "примером" to "пример",
    "графиками" to "графики",
    "графиком" to "график",
    "задачами" to "задачи",
    "задачей" to "задача",
    "билетами" to "билеты",
    "билетом" to "билет",
    "вопросами" to "вопросы",
    "вопросом" to "вопрос",
    "ответами" to "ответы",
    "ответом" to "ответ",
    "схемами" to "схемы",
    "схемой" to "схема",
    "таблицами" to "таблицы",
    "таблицей" to "таблица",
    "тестами" to "тесты",
    "тестом" to "тест",
    "темами" to "темы",
    "темой" to "тема",
    "кодом" to "код",
    "отчётом" to "отчёт",
    "отчетом" to "отчёт",
    "презентацией" to "презентация",
    "рефератом" to "реферат",
    "теорией" to "теория",
    "практикой" to "практика",
    "конспектом" to "конспект",
    "графами" to "графы",
    "деревьями" to "деревья",
    "матрицами" to "матрицы",
    "интегралами" to "интегралы",
    "производными" to "производные",
    "терминами" to "термины",
    "правилами" to "правила",
    "теоремами" to "теоремы",
    "доказательствами" to "доказательства",
    "чертежами" to "чертежи",
    "рисунками" to "рисунки"
)

private val ACCUSATIVE_TO_NOMINATIVE = mapOf(
    "лабу" to "лаба",
    "лабораторную" to "лабораторная",
    "лабораторку" to "лабораторка",
    "практику" to "практика",
    "практическую" to "практическая",
    "презентацию" to "презентация",
    "курсовую" to "курсовая",
    "контрольную" to "контрольная",
    "работу" to "работа",
    "задачу" to "задача",
    "тему" to "тема",
    "главу" to "глава",
    "статью" to "статья",
    "книгу" to "книга",
    "шпору" to "шпора",
    "шпаргалку" to "шпаргалка",
    "таблицу" to "таблица",
    "схему" to "схема",
    "программу" to "программа",
    "функцию" to "функция",
    "страницу" to "страница",
    "бумажку" to "бумажка",
    "запись" to "запись",
    "тетрадь" to "тетрадь"
)

private fun normalizeInstrumentalWord(word: String): String {
    val clean = word.trim(',', '.', ';', ':', '!', '?')
    val low = clean.lowercase()
    INSTRUMENTAL_TO_NOMINATIVE[low]?.let { return it }
    return when {
        low.length > 6 && low.endsWith("иями") -> low.dropLast(4) + "ия"
        low.length > 5 && low.endsWith("ами") -> low.dropLast(3) + "ы"
        low.length > 5 && low.endsWith("ями") -> low.dropLast(3) + "и"
        else -> clean
    }
}

private fun normalizeAccusativeWord(word: String): String {
    val clean = word.trim(',', '.', ';', ':', '!', '?')
    val low = clean.lowercase()
    return ACCUSATIVE_TO_NOMINATIVE[low] ?: clean
}

private fun formatTokensWithAcronyms(phrase: String): String {
    val tokens = phrase.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return ""
    val formatted = tokens.mapIndexed { idx, tok ->
        val punctTrail = tok.takeLastWhile { it in ",.;:!?" }
        val core = tok.dropLast(punctTrail.length)
        val low = core.lowercase()
        val mapped = KNOWN_BSUIR_ACRONYMS[low] ?: core
        val withCap = if (idx == 0 && mapped.isNotEmpty() && mapped == core) {
            mapped.replaceFirstChar { it.uppercaseChar() }
        } else {
            mapped
        }
        withCap + punctTrail
    }
    return formatted.joinToString(" ").trimEnd(',', ';', ':')
}

/**
 * Extracts a concise topic title from natural-language student notes while preserving the full text as body.
 * Example: "написать бумажку по твимс с определениями" -> ("Определения по ТВиМС", "написать бумажку по твимс с определениями")
 */
fun extractSmartNoteTitle(rawText: String, subject: String = ""): Pair<String, String> {
    val trimmedAll = rawText.trim()
    if (trimmedAll.isEmpty()) return "Без названия" to ""

    val lines = trimmedAll.lines()
    val firstLine = lines.first().trim()
    val restLines = lines.drop(1).joinToString("\n").trim()

    val firstTokens = firstLine.split(Regex("\\s+")).filter { it.isNotBlank() }
    val firstLow = firstTokens.firstOrNull()?.lowercase()?.trim(',', '.', ':', ';', '!', '?').orEmpty()
    val startsWithFillerOrVerb = firstLow in LEADING_INTENT_FILLERS || firstLow in LEADING_ACTION_VERBS

    // If the note already has a short explicit heading (multiline and not starting with an action/filler phrase), keep it as-is
    if (restLines.isNotEmpty() && firstLine.length <= 42 && !startsWithFillerOrVerb) {
        return formatTokensWithAcronyms(firstLine) to restLines
    }

    // Work on the first clause/sentence
    val sentence = firstLine.substringBefore("\n").trim()
    var tokens = sentence.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()

    // 1. Strip leading intent fillers & action verbs
    while (tokens.isNotEmpty()) {
        val w = tokens.first().lowercase().trim(',', '.', ':', ';', '!', '?')
        if (w in LEADING_INTENT_FILLERS || w in LEADING_ACTION_VERBS) {
            tokens.removeAt(0)
        } else {
            break
        }
    }

    if (tokens.isEmpty()) {
        return formatTokensWithAcronyms(firstLine.take(44)) to restLines
    }

    // 2. Look for "по <subject>" and "с/со <topic>" or "про/о/об <topic>" patterns
    val lowTokens = tokens.map { it.lowercase().trim(',', '.', ':', ';', '!', '?') }
    val poIdx = lowTokens.indexOf("по")
    val withIdx = lowTokens.indexOfFirst { it == "с" || it == "со" }
    val aboutIdx = lowTokens.indexOfFirst { it == "про" || it == "о" || it == "об" }

    val extractedTitle: String = when {
        // Case A: "[бумажку] по твимс с определениями" -> "Определения по ТВиМС"
        poIdx >= 0 && withIdx > poIdx && withIdx + 1 < tokens.size -> {
            val headBeforePo = tokens.subList(0, poIdx).filter {
                it.lowercase().trim(',', '.', ';') !in CONTAINER_ARTIFACT_WORDS
            }
            val subjPart = tokens.subList(poIdx + 1, withIdx).joinToString(" ")
            val topicTokens = tokens.subList(withIdx + 1, tokens.size).toMutableList()
            if (topicTokens.isNotEmpty()) {
                topicTokens[0] = normalizeInstrumentalWord(topicTokens[0])
            }
            val topicPart = topicTokens.joinToString(" ")
            val prefixPart = if (headBeforePo.isNotEmpty()) {
                val normHead = headBeforePo.toMutableList()
                normHead[0] = normalizeAccusativeWord(normHead[0])
                "${normHead.joinToString(" ")} ($topicPart)"
            } else {
                topicPart
            }
            if (subjPart.isNotBlank()) "$prefixPart по $subjPart" else prefixPart
        }

        // Case B: "презентацию по философии про канта" -> "Презентация про канта по философии"
        poIdx >= 0 && aboutIdx > poIdx && aboutIdx + 1 < tokens.size -> {
            val headBeforePo = tokens.subList(0, poIdx).filter {
                it.lowercase().trim(',', '.', ';') !in CONTAINER_ARTIFACT_WORDS
            }.toMutableList()
            val subjPart = tokens.subList(poIdx + 1, aboutIdx).joinToString(" ")
            val aboutPrep = tokens[aboutIdx].lowercase()
            val topicPart = tokens.subList(aboutIdx + 1, tokens.size).joinToString(" ")
            if (headBeforePo.isNotEmpty()) {
                headBeforePo[0] = normalizeAccusativeWord(headBeforePo[0])
                val headStr = headBeforePo.joinToString(" ")
                if (subjPart.isNotBlank()) "$headStr $aboutPrep $topicPart по $subjPart" else "$headStr $aboutPrep $topicPart"
            } else {
                if (subjPart.isNotBlank()) "$topicPart по $subjPart" else topicPart
            }
        }

        // Case C: "[бумажку] с определениями [по твимс]" -> "Определения по ТВиМС"
        withIdx >= 0 && withIdx + 1 < tokens.size && (poIdx < 0 || withIdx < poIdx) -> {
            val headBeforeWith = tokens.subList(0, withIdx).filter {
                it.lowercase().trim(',', '.', ';') !in CONTAINER_ARTIFACT_WORDS
            }.toMutableList()
            val topicEnd = if (poIdx > withIdx) poIdx else tokens.size
            val topicTokens = tokens.subList(withIdx + 1, topicEnd).toMutableList()
            if (topicTokens.isNotEmpty()) {
                topicTokens[0] = normalizeInstrumentalWord(topicTokens[0])
            }
            val topicPart = topicTokens.joinToString(" ")
            val subjTail = if (poIdx > withIdx && poIdx + 1 < tokens.size) {
                " по " + tokens.subList(poIdx + 1, tokens.size).joinToString(" ")
            } else ""
            if (headBeforeWith.isNotEmpty()) {
                headBeforeWith[0] = normalizeAccusativeWord(headBeforeWith[0])
                "${headBeforeWith.joinToString(" ")} ($topicPart)$subjTail"
            } else {
                "$topicPart$subjTail"
            }
        }

        // Case D: generic cleaned phrase ("лабу 3 по аисд" -> "Лаба 3 по АиСД")
        else -> {
            if (tokens.size > 1 && tokens[0].lowercase() in CONTAINER_ARTIFACT_WORDS) {
                tokens.removeAt(0)
            }
            if (tokens.isNotEmpty()) {
                tokens[0] = normalizeAccusativeWord(tokens[0])
            }
            tokens.joinToString(" ")
        }
    }

    val cleanTitle = formatTokensWithAcronyms(extractedTitle)
        .let { if (it.length > 52) it.take(49).trimEnd() + "…" else it }
        .ifBlank { formatTokensWithAcronyms(firstLine.take(44)) }

    // If we transformed/summarized the first line, keep the full original note text visible as body!
    val titleDiffersFromOriginal = !cleanTitle.equals(firstLine, ignoreCase = true)
    val displayBody = when {
        titleDiffersFromOriginal -> trimmedAll
        else -> restLines
    }
    return cleanTitle to displayBody
}
