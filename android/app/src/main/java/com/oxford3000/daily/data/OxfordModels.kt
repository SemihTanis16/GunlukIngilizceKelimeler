package com.oxford3000.daily.data

enum class AppTab(val label: String) {
    TODAY("Bugün"),
    QUIZ("Test"),
    FAVORITES("Favoriler"),
    LIBRARY("Sözlük")
}

enum class StudyViewMode {
    SWIPE,
    LIST
}

enum class QuizSource(val label: String) {
    DAY("Günün Kelimeleri"),
    FAVORITES("Favori Kelimeler"),
    LEARNED("Öğrendiklerim"),
    WRONG_REVIEW("Yanlış Yapılanlar")
}

enum class QuizMode {
    EN_TO_TR,
    TR_TO_EN
}

data class SentencePair(
    val en: String,
    val tr: String
)

data class WordEntry(
    val id: Int,
    val level: String,
    val word: String,
    val posTr: String,
    val tr: String,
    val hint: String = "",
    val sentences: List<SentencePair>
) {
    val spokenWord: String
        get() = word.substringBefore(",").trim()
}

data class OxfordDataset(
    val total: Int,
    val levelCounts: Map<String, Int>,
    val words: List<WordEntry>,
    val dict: Map<String, String>,
    val dailyWords: List<WordEntry> = words,
    val dayIndexByWordId: Map<Int, Int> = emptyMap()
) {
    val totalDays: Int
        get() = ((dailyWords.size + WORDS_PER_DAY - 1) / WORDS_PER_DAY).coerceAtLeast(1)

    fun dayNumberForWord(wordId: Int): Int =
        dayIndexByWordId[wordId] ?: ((wordId - 1) / WORDS_PER_DAY + 1)

    companion object {
        const val WORDS_PER_DAY = 5
    }
}

data class SentenceToken(
    val text: String,
    val isWord: Boolean
)

data class WordGloss(
    val key: String,
    val sentenceKey: String,
    val wordText: String,
    val meaning: String,
    val posTr: String = "",
    val isTarget: Boolean = false
)

data class QuizOption(
    val wordId: Int,
    val label: String,
    val isCorrect: Boolean
)

data class QuizQuestion(
    val target: WordEntry,
    val mode: QuizMode,
    val prompt: String,
    val contextSentence: String,
    val options: List<QuizOption>
)

data class QuizState(
    val source: QuizSource,
    val sourceLabel: String,
    val questions: List<QuizQuestion>,
    val currentIndex: Int = 0,
    val score: Int = 0,
    val answered: Boolean = false,
    val selectedOptionIndex: Int? = null,
    val wrongWords: List<WordEntry> = emptyList()
) {
    val isFinished: Boolean
        get() = currentIndex >= questions.size
}

data class AppProgressState(
    val startDate: String,
    val lastVisitDate: String,
    val currentDay: Int = 1,
    val unlockedDay: Int = 1,
    val learnedIds: Set<Int> = emptySet(),
    val favoriteIds: Set<Int> = emptySet(),
    val streak: Int = 0,
    val lastCompletedDate: String? = null,
    val completedDays: Set<Int> = emptySet(),
    val hideMeanings: Boolean = false,
    val slowSpeech: Boolean = false,
    val viewMode: StudyViewMode = StudyViewMode.SWIPE,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val updateUrl: String = ""
)
