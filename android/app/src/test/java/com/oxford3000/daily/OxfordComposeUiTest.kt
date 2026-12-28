package com.oxford3000.daily

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.oxford3000.daily.data.OxfordRepository
import com.oxford3000.daily.data.ProgressLogic
import com.oxford3000.daily.ui.OxfordViewModel
import com.oxford3000.daily.ui.theme.Oxford3000Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class OxfordComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun endToEndMobileUserFlowWorksInCompose() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dataset = OxfordRepository.loadFromAssets(app)
        val day1Words = OxfordRepository.getDayWords(dataset.dailyWords, 1)
        val firstWord = day1Words.first()
        val firstSentence = firstWord.sentences.first()
        val tokens = OxfordRepository.tokenizeSentence(firstSentence.en)
        val targetTokIdx = tokens.indexOfFirst { it.isWord }
        val targetTokText = tokens[targetTokIdx].text
        val expectedGloss = OxfordRepository.lookupWordMeaning(targetTokText, dataset.dict, firstWord).meaning

        val vm = OxfordViewModel(app).apply {
            initForTesting(dataset, ProgressLogic.initialState("2026-12-24"))
        }
        val spokenTexts = mutableListOf<String>()
        val feedbackEvents = mutableListOf<Boolean>()

        composeRule.setContent {
            Oxford3000Theme {
                OxfordAppRoot(
                    viewModel = vm,
                    onSpeak = { text, _ -> spokenTexts.add(text) },
                    onQuizFeedback = { isCorrect -> feedbackEvents.add(isCorrect) }
                )
            }
        }

        // 1. Day 1 loads first shuffled A1 word in Swipe pager mode
        composeRule.onNodeWithTag("word_card_${firstWord.id}").assertIsDisplayed()
        composeRule.onNodeWithText("Gün 1 / 662").assertIsDisplayed()

        // 2. Tap TTS pronunciation button on word card
        composeRule.onNodeWithTag("speak_word_${firstWord.id}").performClick()
        assertTrue(spokenTexts.contains(firstWord.spokenWord))

        // 3. Tap individual word token in first example sentence by tag -> verify Turkish gloss bar opens
        composeRule.onNodeWithTag("sent_word_${firstWord.id}_0_$targetTokIdx")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("word_gloss_bar_${firstWord.id}_0")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onAllNodesWithText(expectedGloss, substring = true).onFirst().assertIsDisplayed()

        // 4. Tap "Cümlenin Tamamını Çevir" button -> verify full Turkish sentence translation appears
        composeRule.onNodeWithTag("translate_btn_${firstWord.id}_0").performScrollTo().performClick()
        composeRule.onNodeWithTag("sentence_tr_${firstWord.id}_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(firstSentence.tr).assertIsDisplayed()

        // 5. Mark word as learned and verify progress updates
        composeRule.onNodeWithTag("learned_btn_${firstWord.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("day_progress_text").performScrollTo().assertIsDisplayed()
        assertTrue(firstWord.id in vm.uiState.value.progress.learnedIds)

        // 6. Star word as favorite and verify it appears in Favorites tab with shuffled day number
        composeRule.onNodeWithTag("fav_btn_${firstWord.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("nav_favorites").performClick()
        composeRule.onNodeWithText("Favoriler (1)").assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_${firstWord.id}").assertIsDisplayed()

        // 7. Quiz tab: test WRONG feedback (sound false + red banner + Doğru cevap), CORRECT feedback (sound true + green banner), and wrong-words retry
        composeRule.onNodeWithTag("nav_quiz").performClick()
        composeRule.onNodeWithTag("quiz_launch_day").performClick()

        // Q1 -> answer WRONG
        val q1 = vm.uiState.value.quizState!!.questions[0]
        val wrongIdx = q1.options.indexOfFirst { !it.isCorrect }
        composeRule.onNodeWithTag("quiz_opt_$wrongIdx").performScrollTo().performClick()
        composeRule.onNodeWithTag("quiz_wrong_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Yanlış Cevap!").assertIsDisplayed()
        composeRule.onNodeWithText("Doğru cevap:", substring = true).assertIsDisplayed()
        assertEquals(listOf(false), feedbackEvents)
        composeRule.onNodeWithTag("quiz_next_btn").performScrollTo().performClick()

        // Q2 -> answer CORRECT
        val q2 = vm.uiState.value.quizState!!.questions[1]
        val correctIdx = q2.options.indexOfFirst { it.isCorrect }
        composeRule.onNodeWithTag("quiz_opt_$correctIdx").performScrollTo().performClick()
        composeRule.onNodeWithTag("quiz_correct_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Harika, Doğru Cevap!").assertIsDisplayed()
        assertEquals(listOf(false, true), feedbackEvents)
        composeRule.onNodeWithTag("quiz_next_btn").performScrollTo().performClick()

        // Q3..Q5 -> answer CORRECT to finish quiz
        for (idx in 2 until 5) {
            val q = vm.uiState.value.quizState!!.questions[idx]
            val cIdx = q.options.indexOfFirst { it.isCorrect }
            composeRule.onNodeWithTag("quiz_opt_$cIdx").performScrollTo().performClick()
            composeRule.onNodeWithTag("quiz_next_btn").performScrollTo().performClick()
        }

        // Result screen shows "Yanlışları Tekrar Çöz (1)" button and clicking launches retry quiz
        composeRule.onNodeWithTag("quiz_retry_wrong_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("quiz_retry_wrong_btn").performClick()
        assertEquals(1, vm.uiState.value.quizState!!.questions.size)
        assertEquals(q1.target.id, vm.uiState.value.quizState!!.questions[0].target.id)

        // 8. Library tab: search "zone" -> verify shuffled day button appears and jumps to "zone" card
        val zoneEntry = dataset.words.first { it.word == "zone" }
        val zoneShuffledDay = dataset.dayNumberForWord(zoneEntry.id)
        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.onNodeWithTag("library_search_input").performTextInput("zone")
        composeRule.onNodeWithText("1 kelime bulundu").assertIsDisplayed()
        composeRule.onNodeWithText("Gün $zoneShuffledDay").assertIsDisplayed()
        composeRule.onNodeWithText("Gün $zoneShuffledDay").performClick()
        composeRule.onNodeWithText("Gün $zoneShuffledDay / 662").assertIsDisplayed()
        assertTrue(vm.uiState.value.currentDayWords.any { it.id == zoneEntry.id })

        // 9. Open In-App Update dialog -> verify v1.1.0 is displayed and URL input accepts text
        composeRule.onNodeWithTag("update_btn").performClick()
        composeRule.onNodeWithTag("update_current_version").assertIsDisplayed()
        composeRule.onNodeWithText("v1.1.0", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("update_url_input").performTextInput("kullanici/oxford3000")
        composeRule.onNodeWithText("Kapat").performClick()

        // 10. Open Daily Reminder dialog -> enable reminder -> save
        composeRule.onNodeWithTag("reminder_bell_btn").performClick()
        composeRule.onNodeWithText("Günlük Kelime Hatırlatıcısı").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_switch").performClick()
        composeRule.onNodeWithTag("reminder_save_btn").performClick()
        assertTrue(vm.uiState.value.progress.reminderEnabled)
    }
}
