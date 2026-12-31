package com.example.schedule

private val KNOWN_BSUIR_ACRONYMS = mapOf(
    "твимс" to "ТВиМС",
    "аисд" to "АиСД",
    "сяп" to "СЯП",
    "оаип" to "ОАиП",
    "ооп" to "ООП",
    "ос" to "ОС",
    "осисп" to "ОСиСП",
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
    "спп" to "СПП",
    "иги" to "ИГИ",
    "мча" to "МЧА",
    "пвс" to "ПВС",
    "рпис" to "РПиС",
    "трпо" to "ТРПО",
    "миапр" to "МиАПР",
    "сиаод" to "СиАОД",
    "тпо" to "ТПО",
    "вт" to "ВТ",
    "вм" to "ВМ",
    "дм" to "ДМ",
    "ма" to "МА",
    "ти" to "ТИ",
    "лааг" to "ЛААГ",
    "лр" to "ЛР",
    "пз" to "ПЗ",
    "лк" to "ЛК",
    "кр" to "КР",
    "дз" to "ДЗ"
)

private val LEADING_INTENT_FILLERS = setOf(
    "надо", "нужно", "необходимо", "срочно", "обязательно", "пожалуйста",
    "короче", "типа", "кстати", "напомни", "напомнить",
    "завтра", "сегодня", "послезавтра", "вечером", "утром", "днём", "днем"
)

private val STUDY_ACTION_VERBS = setOf(
    "написать", "сделать", "подготовить", "сдать", "выучить", "повторить",
    "прочитать", "решить", "доделать", "переписать", "распечатать", "оформить",
    "составить", "нарисовать", "посчитать", "заполнить", "защитить",
    "исправить", "дописать", "выполнить", "пройти", "собрать", "принести"
)

private val CONTAINER_ARTIFACT_WORDS = setOf(
    "бумажку", "бумагу", "бумажка", "листок", "листик", "лист", "листочек",
    "шпору", "шпаргалку", "шпора", "шпаргалка", "файлик", "файл",
    "документ", "заметку", "текст"
)

private val NON_TOPIC_INSTRUMENTAL_WORDS = setOf(
    "другом", "друзьями", "подругой", "преподом", "преподавателем", "деканом",
    "группой", "одногруппниками", "командой", "ребятами", "мамой", "папой",
    "родителями", "врачом", "куратором", "старостой", "собой", "нами", "ним", "ней",
    "утра", "вечера", "ночи", "понедельника", "вторника", "среды", "четверга",
    "пятницы", "субботы", "воскресенья", "защитой", "проверкой", "подписью",
    "отметкой", "оценкой", "зачетом", "зачётом"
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
    "заданиями" to "задания",
    "заданием" to "задание",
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
    "лекциями" to "лекции",
    "лекцией" to "лекция",
    "графами" to "графы",
    "деревьями" to "деревья",
    "матрицами" to "матрицы",
    "интегралами" to "интегралы",
    "производными" to "производные",
    "уравнениями" to "уравнения",
    "уравнением" to "уравнение",
    "терминами" to "термины",
    "правилами" to "правила",
    "теоремами" to "теоремы",
    "доказательствами" to "доказательства",
    "чертежами" to "чертежи",
    "рисунками" to "рисунки",
    "словами" to "слова",
    "датами" to "даты",
    "понятиями" to "понятия",
    "свойствами" to "свойства",
    "признаками" to "признаки",
    "алгоритмами" to "алгоритмы",
    "командами" to "команды",
    "запросами" to "запросы",
    "решениями" to "решения",
    "расчетами" to "расчёты",
    "расчётами" to "расчёты",
    "выводами" to "выводы",
    "списком" to "список",
    "планом" to "план"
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
    "самостоятельную" to "самостоятельная",
    "расчётку" to "расчётка",
    "расчетку" to "расчётка",
    "работу" to "работа",
    "задачу" to "задача",
    "тему" to "тема",
    "лекцию" to "лекция",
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

private val STUDY_OBJECT_WORDS = ACCUSATIVE_TO_NOMINATIVE.keys + ACCUSATIVE_TO_NOMINATIVE.values +
    CONTAINER_ARTIFACT_WORDS + setOf(
        "дз", "кр", "лр", "пз", "лк", "отчет", "отчёт", "реферат", "конспект",
        "билеты", "вопросы", "задачи", "задания", "формулы", "определения",
        "теоремы", "тест", "тесты", "экзамен", "зачет", "зачёт", "коллоквиум",
        "код", "проект", "слайды", "доклад", "эссе", "график", "чертеж", "чертёж"
    )

private val VELAR_OR_SIBILANT = setOf('г', 'к', 'х', 'ж', 'ш', 'ч', 'щ')

private fun isInstrumentalAdjective(low: String): Boolean =
    (low.length > 5 && (low.endsWith("ыми") || low.endsWith("ими"))) ||
        low == "всеми"

private fun normalizeInstrumentalAdjective(word: String): String {
    val clean = word.trim(',', '.', ';', ':', '!', '?')
    val low = clean.lowercase()
    return when {
        low == "всеми" -> "все"
        low.length > 5 && low.endsWith("ыми") -> low.dropLast(3) + "ые"
        low.length > 5 && low.endsWith("ими") -> low.dropLast(3) + "ие"
        else -> clean
    }
}

private fun isTopicInstrumentalCandidate(tokens: List<String>): Boolean {
    if (tokens.isEmpty()) return false
    val first = tokens[0].lowercase().trim(',', '.', ';', ':', '!', '?')
    if (first.isBlank() || first[0].isDigit()) return false
    if (first in NON_TOPIC_INSTRUMENTAL_WORDS) return false
    // Skip ranges like "с 1 по 5" or time ranges "с 10:00 до 11:30"
    if (tokens.any { it.contains(":") }) return false
    if (tokens.size >= 2 && (tokens[1].equals("по", ignoreCase = true) || tokens[1].equals("до", ignoreCase = true))) {
        return false
    }

    val headNoun = if (isInstrumentalAdjective(first) && tokens.size >= 2) {
        tokens[1].lowercase().trim(',', '.', ';', ':', '!', '?')
    } else {
        first
    }
    if (headNoun in NON_TOPIC_INSTRUMENTAL_WORDS) return false
    if (headNoun in INSTRUMENTAL_TO_NOMINATIVE) return true
    return headNoun.length > 5 && (
        headNoun.endsWith("ниями") ||
            headNoun.endsWith("иями") ||
            headNoun.endsWith("ами") ||
            headNoun.endsWith("ями")
        )
}

private fun normalizeInstrumentalNoun(word: String): String {
    val clean = word.trim(',', '.', ';', ':', '!', '?')
    val low = clean.lowercase()
    INSTRUMENTAL_TO_NOMINATIVE[low]?.let { return it }
    return when {
        low.length > 6 && low.endsWith("ниями") -> low.dropLast(5) + "ния"
        low.length > 6 && low.endsWith("иями") -> low.dropLast(4) + "ии"
        low.length > 5 && low.endsWith("ами") -> {
            val stem = low.dropLast(3)
            val ending = if (stem.lastOrNull() in VELAR_OR_SIBILANT) "и" else "ы"
            stem + ending
        }
        low.length > 5 && low.endsWith("ями") -> low.dropLast(3) + "и"
        else -> clean
    }
}

private fun normalizeInstrumentalPhrase(tokens: List<String>): String {
    if (tokens.isEmpty()) return ""
    val out = ArrayList<String>(tokens.size)
    var i = 0
    while (i < tokens.size) {
        val raw = tokens[i]
        val low = raw.lowercase().trim(',', '.', ';', ':', '!', '?')
        when {
            low == "и" || low == "или" -> {
                out.add(low)
                i++
            }
            isInstrumentalAdjective(low) && i + 1 < tokens.size -> {
                out.add(normalizeInstrumentalAdjective(raw))
                out.add(normalizeInstrumentalNoun(tokens[i + 1]))
                i += 2
            }
            low in INSTRUMENTAL_TO_NOMINATIVE ||
                (low.length > 5 && (low.endsWith("ниями") || low.endsWith("иями") || low.endsWith("ами") || low.endsWith("ями"))) -> {
                out.add(normalizeInstrumentalNoun(raw))
                i++
            }
            else -> {
                out.add(raw.trim(',', ';', ':'))
                i++
            }
        }
    }
    return out.joinToString(" ").trim()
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

private fun trimTrailingDeadlineOrTime(clause: String): String {
    val cleaned = clause
        // Strip trailing time range like "с 10:00 до 11:30" or "в 14:30"
        .replace(Regex("\\s+с\\s+\\d{1,2}:\\d{2}(\\s+до\\s+\\d{1,2}:\\d{2})?$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+(до|к|на)\\s+(завтра|послезавтра|вечера|утра|конца\\s+недели|понедельника|вторника|среды|четверга|пятницы|субботы|воскресенья|\\d{1,2}:\\d{2}|\\d{1,2}\\.\\d{2})$", RegexOption.IGNORE_CASE), "")
        .trim()
    val origWords = clause.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val newWords = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
    // Keep trimmed version only if a meaningful >= 2-word topic remains
    return if (newWords.size >= 2 && newWords.size < origWords.size) cleaned else clause.trim()
}

private fun extractPrimaryClause(line: String): String {
    // Cut subordinate explanations (", а то...", ", чтобы...", ", потому что...", ", иначе...", ". ...")
    val cutPatterns = listOf(
        Regex(",\\s+(а\\s+то|чтобы|потому\\s+что|т\\.?\\s*к\\.?|иначе|потом|а\\s+потом)\\b.*$", RegexOption.IGNORE_CASE),
        Regex("[.!?]\\s+.*$")
    )
    var cur = line.trim()
    for (p in cutPatterns) {
        val candidate = cur.replace(p, "").trim()
        if (candidate.split(Regex("\\s+")).size >= 2) {
            cur = candidate
        }
    }
    return cur
}

/**
 * Extracts a concise, natural Russian topic title from student notes while preserving the full text as body.
 * - Leaves short standalone notes untouched (no awkward duplication or broken grammar).
 * - Extracts crisp topics from conversational study notes:
 *   "написать бумажку по твимс с определениями" -> ("Определения по ТВиМС", original)
 *   "нужно сдать 4 лабу по оаип до пятницы, а то не допустят" -> ("Лаба 4 по ОАиП", original)
 *   "встретиться с другом в 18:00" -> ("Встретиться с другом в 18:00", "")
 */
fun extractSmartNoteTitle(rawText: String, subject: String = ""): Pair<String, String> {
    val trimmedAll = rawText.trim()
    if (trimmedAll.isEmpty()) return "Без названия" to ""

    val lines = trimmedAll.lines()
    val firstLine = lines.first().trim()
    val restLines = lines.drop(1).joinToString("\n").trim()

    val firstTokens = firstLine.split(Regex("\\s+")).filter { it.isNotBlank() }
    val firstLow = firstTokens.firstOrNull()?.lowercase()?.trim(',', '.', ':', ';', '!', '?').orEmpty()
    val startsWithFiller = firstLow in LEADING_INTENT_FILLERS ||
        (firstLow == "не" && firstTokens.getOrNull(1)?.lowercase()?.startsWith("заб") == true)
    val startsWithStudyVerb = firstLow in STUDY_ACTION_VERBS

    // 1. Multiline note with an explicit short heading -> keep heading intact
    if (restLines.isNotEmpty() && firstLine.length <= 42 && !startsWithFiller && !startsWithStudyVerb) {
        return formatTokensWithAcronyms(firstLine) to restLines
    }

    // 2. Short standalone non-academic note (e.g., "Купить молоко", "Позвонить маме в 18:00") -> keep as-is!
    val lowLineTokens = firstTokens.map { it.lowercase().trim(',', '.', ':', ';', '!', '?') }
    val hasStudySignal = lowLineTokens.any { it in STUDY_OBJECT_WORDS || it in KNOWN_BSUIR_ACRONYMS || it == "по" }
    if (restLines.isEmpty() && !startsWithFiller && !startsWithStudyVerb && firstTokens.size <= 5 && firstLine.length <= 36 && !hasStudySignal) {
        return formatTokensWithAcronyms(firstLine) to ""
    }

    val clause = trimTrailingDeadlineOrTime(extractPrimaryClause(firstLine))
    val tokens = clause.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()

    // 3. Strip leading intent fillers ("надо", "нужно", "не забыть", "срочно", "завтра")
    var strippedAny = false
    while (tokens.isNotEmpty()) {
        val w = tokens[0].lowercase().trim(',', '.', ':', ';', '!', '?')
        val nextW = tokens.getOrNull(1)?.lowercase()?.trim(',', '.', ':', ';', '!', '?').orEmpty()
        when {
            w == "не" && (nextW == "забыть" || nextW == "забудь") -> {
                tokens.removeAt(0)
                tokens.removeAt(0)
                strippedAny = true
            }
            w in LEADING_INTENT_FILLERS -> {
                tokens.removeAt(0)
                strippedAny = true
            }
            else -> break
        }
    }

    // 4. Strip leading study action verb ONLY when followed by a study object / "по <subj>" / container word
    if (tokens.size >= 2) {
        val w0 = tokens[0].lowercase().trim(',', '.', ':', ';', '!', '?')
        val restLow = tokens.drop(1).map { it.lowercase().trim(',', '.', ':', ';', '!', '?') }
        val restHasStudyObject = restLow.any { it in STUDY_OBJECT_WORDS || it in KNOWN_BSUIR_ACRONYMS || it == "по" }
        if (w0 in STUDY_ACTION_VERBS && restHasStudyObject) {
            tokens.removeAt(0)
            strippedAny = true
        }
    }

    if (tokens.isEmpty()) {
        return formatTokensWithAcronyms(firstLine.take(44)) to restLines
    }

    // 5. Normalize "<number> <accusative study noun>" -> "<Nominative noun> <number>" (e.g. "4 лабу" -> "лаба 4")
    if (tokens.size >= 2 && tokens[0].matches(Regex("№?\\d+"))) {
        val n1Low = tokens[1].lowercase().trim(',', '.', ';', ':')
        val normNoun = ACCUSATIVE_TO_NOMINATIVE[n1Low]
        if (normNoun != null) {
            val num = tokens[0].removePrefix("№")
            tokens[0] = normNoun
            tokens[1] = num
            strippedAny = true
        }
    }

    val lowTokens = tokens.map { it.lowercase().trim(',', '.', ':', ';', '!', '?') }
    val poIdx = lowTokens.indexOf("по")
    val withIdx = lowTokens.indexOfFirst { it == "с" || it == "со" }
    val naTemuIdx = (0 until lowTokens.size - 1).firstOrNull { lowTokens[it] == "на" && lowTokens[it + 1] == "тему" } ?: -1
    val aboutIdx = lowTokens.indexOfFirst { it == "про" || it == "о" || it == "об" }

    val hasContainerBeforeWith = withIdx > 0 && lowTokens.subList(0, withIdx).any { it in CONTAINER_ARTIFACT_WORDS }
    val withCandidateTokens = if (withIdx >= 0 && withIdx + 1 < tokens.size) {
        val endIdx = if (poIdx > withIdx) poIdx else tokens.size
        tokens.subList(withIdx + 1, endIdx)
    } else emptyList()
    val validTopicAfterWith = (hasContainerBeforeWith || strippedAny) && isTopicInstrumentalCandidate(withCandidateTokens)

    val extractedTitle: String = when {
        // Case A: "[бумажку] по твимс с [основными] определениями" -> "[Основные] определения по ТВиМС"
        poIdx >= 0 && withIdx > poIdx && validTopicAfterWith -> {
            val headBeforePo = tokens.subList(0, poIdx).filter {
                it.lowercase().trim(',', '.', ';') !in CONTAINER_ARTIFACT_WORDS
            }
            val subjPart = tokens.subList(poIdx + 1, withIdx).joinToString(" ")
            val topicPart = normalizeInstrumentalPhrase(withCandidateTokens)
            val base = if (headBeforePo.isNotEmpty()) {
                val normHead = headBeforePo.toMutableList()
                normHead[0] = normalizeAccusativeWord(normHead[0])
                if (subjPart.isNotBlank()) "${normHead.joinToString(" ")} по $subjPart: $topicPart"
                else "${normHead.joinToString(" ")}: $topicPart"
            } else {
                if (subjPart.isNotBlank()) "$topicPart по $subjPart" else topicPart
            }
            base
        }

        // Case B: "[бумажку] с [основными] определениями [по твимс]" -> "[Основные] определения [по ТВиМС]"
        withIdx >= 0 && (poIdx < 0 || withIdx < poIdx) && validTopicAfterWith -> {
            val headBeforeWith = tokens.subList(0, withIdx).filter {
                it.lowercase().trim(',', '.', ';') !in CONTAINER_ARTIFACT_WORDS
            }
            val topicPart = normalizeInstrumentalPhrase(withCandidateTokens)
            val subjTail = if (poIdx > withIdx && poIdx + 1 < tokens.size) {
                " по " + tokens.subList(poIdx + 1, tokens.size).joinToString(" ")
            } else ""
            if (headBeforeWith.isNotEmpty()) {
                val normHead = headBeforeWith.toMutableList()
                normHead[0] = normalizeAccusativeWord(normHead[0])
                "${normHead.joinToString(" ")}$subjTail: $topicPart"
            } else {
                "$topicPart$subjTail"
            }
        }

        // Case C: "реферат [по кс] на тему криптография" -> "Реферат по КС: криптография"
        naTemuIdx > 0 && naTemuIdx + 2 < tokens.size -> {
            val head = tokens.subList(0, naTemuIdx).filter {
                it.lowercase().trim(',', '.', ';') !in CONTAINER_ARTIFACT_WORDS
            }.toMutableList()
            val topic = tokens.subList(naTemuIdx + 2, tokens.size).joinToString(" ")
            if (head.isNotEmpty()) {
                head[0] = normalizeAccusativeWord(head[0])
                "${head.joinToString(" ")}: $topic"
            } else {
                topic
            }
        }

        // Case D: "презентацию по философии про канта" -> "Презентация по философии: про канта"
        poIdx >= 0 && aboutIdx > poIdx && aboutIdx + 1 < tokens.size -> {
            val headBeforeAbout = tokens.subList(0, aboutIdx).filter {
                it.lowercase().trim(',', '.', ';') !in CONTAINER_ARTIFACT_WORDS
            }.toMutableList()
            val aboutPart = tokens.subList(aboutIdx, tokens.size).joinToString(" ")
            if (headBeforeAbout.isNotEmpty()) {
                headBeforeAbout[0] = normalizeAccusativeWord(headBeforeAbout[0])
                "${headBeforeAbout.joinToString(" ")}: $aboutPart"
            } else {
                tokens.subList(aboutIdx + 1, tokens.size).joinToString(" ")
            }
        }

        // Case E: generic cleaned phrase ("лабу 3 по аисд" -> "Лаба 3 по АиСД")
        else -> {
            if (tokens.size > 1 && tokens[0].lowercase().trim(',', '.', ';') in CONTAINER_ARTIFACT_WORDS && poIdx == 1) {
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

    // Only duplicate original first line into body if we genuinely condensed/rewrote it (not just case/acronym formatting)
    val normOrig = firstLine.lowercase().replace(Regex("\\s+"), " ").trim()
    val normTitle = cleanTitle.lowercase().replace(Regex("\\s+"), " ").trim()
    val meaningfullyCondensed = normTitle != normOrig && (
        restLines.isNotEmpty() ||
            normTitle.length + 3 < normOrig.length ||
            normTitle.split(" ").size < normOrig.split(" ").size
        )

    val displayBody = when {
        meaningfullyCondensed -> trimmedAll
        else -> restLines
    }
    return cleanTitle to displayBody
}
