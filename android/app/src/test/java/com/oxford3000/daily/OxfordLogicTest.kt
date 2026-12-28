package com.oxford3000.daily

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.oxford3000.daily.data.OxfordRepository
import com.oxford3000.daily.data.ProgressLogic
import com.oxford3000.daily.data.QuizSource
import com.oxford3000.daily.notifications.ReminderScheduler
import com.oxford3000.daily.ui.OxfordViewModel
import com.oxford3000.daily.update.AppUpdater
import com.oxford3000.daily.update.RemoteUpdateInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OxfordLogicTest {

    @Test
    fun loadsAll3308OxfordWordsFromAssetsInStrictCefrOrder() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dataset = OxfordRepository.loadFromAssets(app)

        assertEquals(3308, dataset.words.size)
        assertEquals(3308, dataset.dailyWords.size)
        assertEquals(662, dataset.totalDays)
        assertTrue(dataset.dict.size >= 5000)

        val order = mapOf("A1" to 0, "A2" to 1, "B1" to 2, "B2" to 3)
        var prev = -1
        for (w in dataset.words) {
            val rank = order[w.level]!!
            assertTrue("CEFR order broken at id=${w.id}", rank >= prev)
            prev = rank
            assertEquals("Word ${w.id} should have 2 sentences", 2, w.sentences.size)
            assertTrue(w.tr.isNotBlank())
        }
    }

    @Test
    fun dailyWordsAreDeterministicallyShuffledWithinEachLevel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dataset = OxfordRepository.loadFromAssets(app)
        val daily = dataset.dailyWords

        // All 3308 unique words preserved
        assertEquals(dataset.words.size, daily.map { it.id }.toSet().size)

        // Level blocks still follow strict A1 -> A2 -> B1 -> B2 order
        val order = mapOf("A1" to 0, "A2" to 1, "B1" to 2, "B2" to 3)
        var prev = -1
        for (w in daily) {
            val rank = order[w.level]!!
            assertTrue("Shuffled dailyWords violated CEFR level order at id=${w.id} (${w.level})", rank >= prev)
            prev = rank
        }

        // First 5 words are NOT alphabetical 1, 2, 3, 4, 5
        val firstFiveIds = daily.take(5).map { it.id }
        assertNotEquals(listOf(1, 2, 3, 4, 5), firstFiveIds)

        // Shuffling is deterministic across invocations
        val secondRun = OxfordRepository.buildShuffledByLevel(dataset.words)
        assertEquals(daily.map { it.id }, secondRun.map { it.id })

        // Verify each level block internally is shuffled (not in original id order)
        for (level in listOf("A1", "A2", "B1", "B2")) {
            val origIds = dataset.words.filter { it.level == level }.map { it.id }
            val shufIds = daily.filter { it.level == level }.map { it.id }
            assertEquals(origIds.toSet(), shufIds.toSet())
            assertNotEquals("Level $level was not shuffled", origIds, shufIds)
        }

        // Verify dayNumberForWord matches getDayWords(dailyWords, dayNum)
        for (wordId in listOf(1, 50, 900, 1500, 2500, 3308)) {
            val dayNum = dataset.dayNumberForWord(wordId)
            val daySlice = OxfordRepository.getDayWords(dataset.dailyWords, dayNum)
            assertTrue("Word $wordId not found in calculated day $dayNum", daySlice.any { it.id == wordId })
        }
    }

    @Test
    fun wordTapLookupResolvesAllTokensInSampleDays() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dataset = OxfordRepository.loadFromAssets(app)

        for (day in listOf(1, 50, 200, 450, 662)) {
            for (entry in OxfordRepository.getDayWords(dataset.dailyWords, day)) {
                for (sent in entry.sentences) {
                    val tokens = OxfordRepository.tokenizeSentence(sent.en)
                    for (tok in tokens.filter { it.isWord }) {
                        val gloss = OxfordRepository.lookupWordMeaning(tok.text, dataset.dict, entry)
                        assertNotEquals(
                            "Missing meaning for '${tok.text}' in '${sent.en}'",
                            "Sözlük karşılığı bulunamadı",
                            gloss.meaning
                        )
                    }
                }
            }
        }
    }

    @Test
    fun dailyProgressStreakAndWrongWordsQuizWorkCorrectly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dataset = OxfordRepository.loadFromAssets(app)
        val day1 = OxfordRepository.getDayWords(dataset.dailyWords, 1)
        assertEquals(5, day1.size)

        var state = ProgressLogic.initialState("2026-12-24")
        for (i in 0 until 4) {
            state = ProgressLogic.toggleLearnedWord(state, day1[i].id, dataset.dailyWords, "2026-12-24")
            assertEquals(0, state.streak)
        }
        state = ProgressLogic.toggleLearnedWord(state, day1[4].id, dataset.dailyWords, "2026-12-24")
        assertEquals(1, state.streak)
        assertTrue(1 in state.completedDays)

        // Next calendar day unlocks Day 2 and preserves streak
        val nextDayState = ProgressLogic.syncDailyProgress(state, "2026-12-25", dataset.totalDays)
        assertEquals(2, nextDayState.currentDay)
        assertEquals(2, nextDayState.unlockedDay)
        assertEquals(1, nextDayState.streak)

        // Verify ViewModel tracks wrong words and launches a targeted retry quiz
        val vm = OxfordViewModel(app).apply {
            initForTesting(dataset, ProgressLogic.initialState("2026-12-24"))
        }
        vm.startQuiz(QuizSource.DAY)
        val firstQuiz = vm.uiState.value.quizState!!
        assertEquals(5, firstQuiz.questions.size)

        val expectedWrongIds = mutableSetOf<Int>()
        for (i in firstQuiz.questions.indices) {
            val q = vm.uiState.value.quizState!!.questions[i]
            val pickIdx = if (i < 2) {
                expectedWrongIds.add(q.target.id)
                q.options.indexOfFirst { !it.isCorrect }
            } else {
                q.options.indexOfFirst { it.isCorrect }
            }
            val result = vm.answerQuiz(pickIdx)
            assertEquals(i >= 2, result)
            vm.nextQuizQuestion()
        }

        val finished = vm.uiState.value.quizState!!
        assertTrue(finished.isFinished)
        assertEquals(3, finished.score)
        assertEquals(expectedWrongIds, finished.wrongWords.map { it.id }.toSet())

        vm.startWrongWordsQuiz()
        val retryQuiz = vm.uiState.value.quizState!!
        assertEquals(QuizSource.WRONG_REVIEW, retryQuiz.source)
        assertEquals(expectedWrongIds.size, retryQuiz.questions.size)
        assertEquals(expectedWrongIds, retryQuiz.questions.map { it.target.id }.toSet())
    }

    @Test
    fun appUpdaterNormalizesUrlsParsesJsonAndComparesVersions() {
        // URL normalization
        assertEquals(
            "https://api.github.com/repos/ali/oxford-app/releases/latest",
            AppUpdater.normalizeUpdateUrl("ali/oxford-app")
        )
        assertEquals(
            "https://api.github.com/repos/ali/oxford-app/releases/latest",
            AppUpdater.normalizeUpdateUrl("https://github.com/ali/oxford-app")
        )
        assertEquals(
            "https://example.com/update.json",
            AppUpdater.normalizeUpdateUrl("https://example.com/update.json")
        )

        // Custom update.json parsing
        val customJson = """
            {
              "versionCode": 3,
              "versionName": "1.2.0",
              "apkUrl": "https://example.com/app-v1.2.apk",
              "releaseNotes": "Yeni özellikler"
            }
        """.trimIndent()
        val parsedCustom = AppUpdater.parseUpdateJson(customJson)
        assertEquals(3, parsedCustom.versionCode)
        assertEquals("1.2.0", parsedCustom.versionName)
        assertEquals("https://example.com/app-v1.2.apk", parsedCustom.apkUrl)
        assertEquals("Yeni özellikler", parsedCustom.releaseNotes)
        assertTrue(AppUpdater.isNewerVersion(parsedCustom, 2, "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion(parsedCustom, 3, "1.2.0"))

        // GitHub Releases API JSON parsing
        val ghJson = """
            {
              "tag_name": "v1.3.1",
              "body": "Hata düzeltmeleri",
              "assets": [
                { "browser_download_url": "https://github.com/ali/repo/releases/download/v1.3.1/notes.txt" },
                { "browser_download_url": "https://github.com/ali/repo/releases/download/v1.3.1/Oxford3000-v1.3.1.apk" }
              ]
            }
        """.trimIndent()
        val parsedGh = AppUpdater.parseUpdateJson(ghJson)
        assertEquals(10301, parsedGh.versionCode)
        assertEquals("1.3.1", parsedGh.versionName)
        assertTrue(parsedGh.apkUrl.endsWith(".apk"))
        assertTrue(AppUpdater.isNewerVersion(parsedGh, 2, "1.1.0"))
        assertFalse(
            AppUpdater.isNewerVersion(
                RemoteUpdateInfo(2, "1.1.0", "https://example.com/a.apk"),
                2,
                "1.1.0"
            )
        )
    }

    @Test
    fun reminderDelaySchedulesNextOccurrenceCorrectly() {
        val morning = LocalDateTime.of(2026, 12, 24, 9, 0)
        val sameDayDelay = ReminderScheduler.computeInitialDelayMillis(20, 0, morning)
        assertEquals(11L * 3600L * 1000L, sameDayDelay)

        val night = LocalDateTime.of(2026, 12, 24, 22, 0)
        val nextDayDelay = ReminderScheduler.computeInitialDelayMillis(20, 0, night)
        assertEquals(22L * 3600L * 1000L, nextDayDelay)
    }
}
