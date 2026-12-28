package com.oxford3000.daily.data

import android.content.Context
import org.json.JSONObject
import kotlin.random.Random

object OxfordRepository {

    const val DEFAULT_SHUFFLE_SEED = 20263000L
    private val WORD_REGEX = Regex("[A-Za-z]+(?:['’][A-Za-z]+)*")
    private val CEFR_LEVELS = listOf("A1", "A2", "B1", "B2")

    fun buildShuffledByLevel(
        words: List<WordEntry>,
        seed: Long = DEFAULT_SHUFFLE_SEED
    ): List<WordEntry> {
        val shuffledAll = ArrayList<WordEntry>(words.size)
        CEFR_LEVELS.forEachIndexed { idx, level ->
            val levelWords = words.filter { it.level == level }.toMutableList()
            levelWords.shuffle(Random(seed + idx * 997L))
            shuffledAll.addAll(levelWords)
        }
        // Append any unexpected level values defensively so no word is ever dropped
        val extras = words.filter { it.level !in CEFR_LEVELS }
        if (extras.isNotEmpty()) {
            shuffledAll.addAll(extras)
        }
        return shuffledAll
    }

    fun loadFromAssets(context: Context): OxfordDataset {
        val rawJson = context.assets.open("oxford3000.json").bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        return parseDataset(rawJson)
    }

    fun parseDataset(rawJson: String): OxfordDataset {
        val root = JSONObject(rawJson)
        val meta = root.getJSONObject("meta")
        val levelsObj = meta.getJSONObject("levels")
        val levelCounts = buildMap {
            for (lv in CEFR_LEVELS) {
                put(lv, levelsObj.optInt(lv, 0))
            }
        }

        val wordsArr = root.getJSONArray("words")
        val words = ArrayList<WordEntry>(wordsArr.length())
        for (i in 0 until wordsArr.length()) {
            val obj = wordsArr.getJSONObject(i)
            val sArr = obj.getJSONArray("s")
            val sentences = ArrayList<SentencePair>(sArr.length())
            for (j in 0 until sArr.length()) {
                val pair = sArr.getJSONArray(j)
                sentences.add(SentencePair(en = pair.getString(0), tr = pair.getString(1)))
            }
            words.add(
                WordEntry(
                    id = obj.getInt("id"),
                    level = obj.getString("l"),
                    word = obj.getString("w"),
                    posTr = obj.getString("p"),
                    tr = obj.getString("t"),
                    hint = obj.optString("h", ""),
                    sentences = sentences
                )
            )
        }

        val dictObj = root.getJSONObject("dict")
        val dict = HashMap<String, String>(dictObj.length())
        val keys = dictObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            dict[k] = dictObj.getString(k)
        }

        val dailyWords = buildShuffledByLevel(words)
        val dayIndexByWordId = HashMap<Int, Int>(dailyWords.size)
        dailyWords.forEachIndexed { idx, entry ->
            dayIndexByWordId[entry.id] = (idx / OxfordDataset.WORDS_PER_DAY) + 1
        }

        return OxfordDataset(
            total = meta.optInt("total", words.size),
            levelCounts = levelCounts,
            words = words,
            dict = dict,
            dailyWords = dailyWords,
            dayIndexByWordId = dayIndexByWordId
        )
    }

    fun getDayWords(words: List<WordEntry>, dayNumber: Int): List<WordEntry> {
        val start = ((dayNumber - 1) * OxfordDataset.WORDS_PER_DAY).coerceAtLeast(0)
        if (start >= words.size) return emptyList()
        val end = (start + OxfordDataset.WORDS_PER_DAY).coerceAtMost(words.size)
        return words.subList(start, end)
    }

    fun tokenizeSentence(sentence: String): List<SentenceToken> {
        val result = mutableListOf<SentenceToken>()
        var lastIndex = 0
        for (match in WORD_REGEX.findAll(sentence)) {
            if (match.range.first > lastIndex) {
                result.add(SentenceToken(sentence.substring(lastIndex, match.range.first), isWord = false))
            }
            result.add(SentenceToken(match.value, isWord = true))
            lastIndex = match.range.last + 1
        }
        if (lastIndex < sentence.length) {
            result.add(SentenceToken(sentence.substring(lastIndex), isWord = false))
        }
        return result
    }

    fun isTargetToken(tokenText: String, targetWord: String): Boolean {
        val normTok = tokenText.replace('’', '\'').lowercase()
        val variants = targetWord.replace('’', '\'').lowercase()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        for (v in variants) {
            for (part in v.split(Regex("\\s+"))) {
                if (normTok == part) return true
                if (part.length >= 3 && (
                        normTok == "${part}s" ||
                            normTok == "${part}es" ||
                            normTok == "${part}ed" ||
                            normTok == "${part}d" ||
                            normTok == "${part}ing"
                        )
                ) return true
                if (part.endsWith("e") && part.length >= 4 && normTok == "${part.dropLast(1)}ing") {
                    return true
                }
                if (part.endsWith("y") && part.length >= 3 && (
                        normTok == "${part.dropLast(1)}ies" ||
                            normTok == "${part.dropLast(1)}ied"
                        )
                ) return true
            }
        }
        return false
    }

    fun lookupWordMeaning(
        tokenText: String,
        dict: Map<String, String>,
        targetEntry: WordEntry?,
        key: String = "",
        sentenceKey: String = ""
    ): WordGloss {
        val clean = tokenText.replace('’', '\'').lowercase()
        if (targetEntry != null && isTargetToken(tokenText, targetEntry.word)) {
            return WordGloss(
                key = key,
                sentenceKey = sentenceKey,
                wordText = tokenText,
                meaning = targetEntry.tr,
                posTr = targetEntry.posTr,
                isTarget = true
            )
        }
        dict[clean]?.let { found ->
            return WordGloss(key, sentenceKey, tokenText, found, isTarget = false)
        }
        if (clean.endsWith("'s")) {
            val base = clean.dropLast(2)
            dict[base]?.let { found ->
                return WordGloss(key, sentenceKey, tokenText, "$found (-ın/-in)", isTarget = false)
            }
        }
        val candidates = buildList {
            if (clean.endsWith("ies") && clean.length > 4) add("${clean.dropLast(3)}y")
            if (clean.endsWith("ied") && clean.length > 4) add("${clean.dropLast(3)}y")
            if (clean.endsWith("es") && clean.length > 3) add(clean.dropLast(2))
            if (clean.endsWith("s") && clean.length > 2) add(clean.dropLast(1))
            if (clean.endsWith("ed") && clean.length > 3) {
                add(clean.dropLast(2))
                add(clean.dropLast(1))
            }
            if (clean.endsWith("ing") && clean.length > 4) {
                add(clean.dropLast(3))
                add("${clean.dropLast(3)}e")
            }
        }
        for (c in candidates) {
            dict[c]?.let { found ->
                return WordGloss(key, sentenceKey, tokenText, found, isTarget = false)
            }
        }
        return WordGloss(key, sentenceKey, tokenText, "Sözlük karşılığı bulunamadı", isTarget = false)
    }

    fun generateQuiz(
        sourceWords: List<WordEntry>,
        allWords: List<WordEntry>,
        count: Int = 5,
        random: Random = Random.Default
    ): List<QuizQuestion> {
        if (sourceWords.isEmpty()) return emptyList()
        val chosen = sourceWords.take(count)
        return chosen.mapIndexed { idx, target ->
            val mode = if (idx % 2 == 0) QuizMode.EN_TO_TR else QuizMode.TR_TO_EN
            val sameLevel = allWords.filter {
                it.id != target.id && it.level == target.level && !it.tr.equals(target.tr, ignoreCase = true)
            }
            val pool = if (sameLevel.size >= 3) sameLevel else allWords.filter { it.id != target.id }

            val distractors = mutableListOf<WordEntry>()
            val usedLabels = mutableSetOf(target.tr.lowercase(), target.word.lowercase())
            var guard = 0
            while (distractors.size < 3 && guard < 250 && pool.isNotEmpty()) {
                guard++
                val candidate = pool[random.nextInt(pool.size)]
                val key = if (mode == QuizMode.EN_TO_TR) candidate.tr.lowercase() else candidate.word.lowercase()
                if (usedLabels.add(key)) {
                    distractors.add(candidate)
                }
            }

            val options = (listOf(target) + distractors)
                .map { item ->
                    QuizOption(
                        wordId = item.id,
                        label = if (mode == QuizMode.EN_TO_TR) item.tr else item.word,
                        isCorrect = item.id == target.id
                    )
                }
                .shuffled(random)

            val firstSentence = target.sentences.firstOrNull()
            QuizQuestion(
                target = target,
                mode = mode,
                prompt = if (mode == QuizMode.EN_TO_TR) target.word else target.tr,
                contextSentence = if (mode == QuizMode.EN_TO_TR) firstSentence?.en.orEmpty() else firstSentence?.tr.orEmpty(),
                options = options
            )
        }
    }
}
