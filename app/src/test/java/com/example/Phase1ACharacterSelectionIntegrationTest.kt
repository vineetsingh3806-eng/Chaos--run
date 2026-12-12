package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.AaravState
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeRecord
import com.example.data.CharacterSkill
import com.example.data.ContinuousRunPersistedState
import com.example.data.PlayableCharacter
import com.example.data.RunLaunchMode
import com.example.data.SaveRepository
import com.example.data.StoryClueId
import com.example.engine.ChaosGameEngine
import com.example.engine.PlayerCharacterRenderer
import com.example.ui.AppScreen
import com.example.ui.GameStateViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Phase 1A end-to-end Character Selection integration suite:
 * Verifies accessible UI navigation, selecting all four runners (Aarav, Golu, Vega, Roko),
 * Main Menu preview sync, gameplay engine/renderer sync, cold-restart persistence,
 * invalid/missing saved ID fallback, and Save Schema v3 + 200-challenge integrity.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h412dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase1ACharacterSelectionIntegrationTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  private lateinit var app: Application

  @Before
  fun setUp() {
    app = ApplicationProvider.getApplicationContext()
    app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)
        .edit()
        .clear()
        .commit()
  }

  @Test
  fun test01_characterSelectionIsAccessibleFromHubAndSupportsSafeBackNavigation() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
    }
    composeTestRule.waitForIdle()

    // Main Menu -> RUNNERS (Character Selection)
    composeTestRule.onNodeWithTag("screen_main_menu").assertIsDisplayed()
    val entryButton = composeTestRule.onNodeWithTag("button_characters")
    entryButton.assertIsDisplayed()

    val density = app.resources.displayMetrics.density
    val minTouchPx = 48f * density
    val entryBounds = entryButton.fetchSemanticsNode().boundsInRoot
    assertTrue("Runners entry width must be >= 48dp", entryBounds.width >= minTouchPx - 1f)
    assertTrue("Runners entry height must be >= 48dp", entryBounds.height >= minTouchPx - 1f)

    entryButton.performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.CHARACTER_SELECTION, vm.currentScreen.value)
    composeTestRule.onNodeWithTag("screen_character_selection").assertIsDisplayed()
    composeTestRule.onNodeWithTag("section_character_selection").assertIsDisplayed()

    // System back returns cleanly to Main Menu
    composeTestRule.activityRule.scenario.onActivity { activity ->
      activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.MAIN_MENU, vm.currentScreen.value)
    composeTestRule.onNodeWithTag("screen_main_menu").assertIsDisplayed()

    // Re-open and return via top Back button -> Main Menu
    composeTestRule.onNodeWithTag("button_characters").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_character_selection_back").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.MAIN_MENU, vm.currentScreen.value)
  }

  @Test
  fun test02_allFourCharactersSelectableAndUpdatePersistenceAndMainMenuPreview() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
    }
    composeTestRule.waitForIdle()

    // Default Main Menu preview reflects Aarav
    composeTestRule.onNodeWithTag("main_menu_character_preview")
        .assertContentDescriptionEquals("Main menu runner preview: Aarav")

    // Navigate directly from Main Menu to Character Selection
    composeTestRule.onNodeWithTag("button_characters").performClick()
    composeTestRule.waitForIdle()

    // Verify all four characters render and can be selected cleanly in turn
    val selectionOrder = listOf(
        PlayableCharacter.GOLU,
        PlayableCharacter.VEGA,
        PlayableCharacter.ROKO,
        PlayableCharacter.AARAV,
        PlayableCharacter.GOLU
    )
    for (target in selectionOrder) {
      val cardTag = "character_card_${target.id}"
      composeTestRule.onNodeWithTag(cardTag).performScrollTo().assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag(cardTag).assertIsSelected()
      composeTestRule.onNodeWithTag("character_preview_${target.id}", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("character_status_${target.id}", useUnmergedTree = true)
          .onChild()
          .assertTextEquals("SELECTED")
      composeTestRule.onNodeWithTag("badge_active_character", useUnmergedTree = true)
          .onChild()
          .assertTextEquals(target.displayName.uppercase())

      for (other in PlayableCharacter.entries) {
        if (other != target) {
          composeTestRule.onNodeWithTag("character_card_${other.id}").assertIsNotSelected()
        }
      }

      assertEquals(target, vm.selectedCharacter.value)
      assertEquals(target, SaveRepository(app).getSelectedCharacter())
    }

    // Return to Main Menu -> preview now displays Golu
    composeTestRule.onNodeWithTag("button_character_selection_done").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("screen_main_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("main_menu_character_preview")
        .assertContentDescriptionEquals("Main menu runner preview: Golu")

    // Also confirm PlayerCharacterRenderer.drawPreview produces 4 distinct idle preview renders
    val previewRenderer = PlayerCharacterRenderer()
    val signatures = PlayableCharacter.entries.map { character ->
      val bmp = Bitmap.createBitmap(96, 128, Bitmap.Config.ARGB_8888)
      previewRenderer.drawPreview(Canvas(bmp), character, 96f, 128f, animTick = 4, state = AaravState.IDLE)
      var hash = 31
      for (y in 0 until bmp.height step 4) {
        for (x in 0 until bmp.width step 4) {
          hash = 31 * hash + bmp.getPixel(x, y)
        }
      }
      hash
    }.toSet()
    assertEquals("All 4 characters must render distinct Main Menu idle previews", 4, signatures.size)
  }

  @Test
  fun test03_selectedCharacterPersistsAcrossColdRestartAndLaunchesIntoGameplay() {
    // Select VEGA via UI
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_characters").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("character_card_vega").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(PlayableCharacter.VEGA, SaveRepository(app).getSelectedCharacter())

    // Simulate full Activity teardown + fresh launch (app restart)
    composeTestRule.activityRule.scenario.close()

    val restartedScenario = ActivityScenario.launch(MainActivity::class.java)
    try {
      composeTestRule.waitForIdle()
      lateinit var restartedVm: GameStateViewModel
      restartedScenario.onActivity { activity ->
        restartedVm = ViewModelProvider(activity)[GameStateViewModel::class.java]
      }
      assertEquals(AppScreen.MAIN_MENU, restartedVm.currentScreen.value)
      assertEquals(PlayableCharacter.VEGA, restartedVm.selectedCharacter.value)
      composeTestRule.onNodeWithTag("main_menu_character_preview")
          .assertContentDescriptionEquals("Main menu runner preview: Vega")

      // Start new run from Main Menu -> gameplay engine and renderer both use VEGA with unchanged physics
      composeTestRule.onNodeWithTag("button_tap_to_start").performClick()
      composeTestRule.waitForIdle()
      assertEquals(AppScreen.GAMEPLAY, restartedVm.currentScreen.value)
      assertEquals(RunLaunchMode.CONTINUOUS_PROGRESSION, restartedVm.runLaunchMode.value)
      assertEquals(PlayableCharacter.VEGA, restartedVm.gameEngine?.selectedCharacter)
      assertEquals(PlayableCharacter.VEGA, restartedVm.gameRenderer?.selectedCharacter)
      assertEquals(32f, restartedVm.gameEngine!!.player.collisionWidth, 0.001f)
      assertEquals(54f, restartedVm.gameEngine!!.player.collisionHeight, 0.001f)
      assertEquals(0.58f, ChaosGameEngine.GRAVITY, 0.0001f)
      assertEquals(-13.2f, ChaosGameEngine.JUMP_IMPULSE, 0.0001f)
      assertEquals(-11.4f, ChaosGameEngine.DOUBLE_JUMP_IMPULSE, 0.0001f)
    } finally {
      restartedScenario.close()
    }
  }

  @Test
  fun test04_playButtonInsideCharacterSelectionLaunchesSelectedCharacterDirectly() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("button_characters").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("character_card_roko").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_character_selection_play").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppScreen.GAMEPLAY, vm.currentScreen.value)
    assertEquals(PlayableCharacter.ROKO, vm.gameEngine?.selectedCharacter)
    assertEquals(PlayableCharacter.ROKO, vm.gameRenderer?.selectedCharacter)
  }

  @Test
  fun test05_invalidOrMissingSavedCharacterIdFallsBackSafelyToDefaultAarav() {
    val prefs = app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)

    // 1. Missing key -> Aarav
    prefs.edit().remove("pref_selected_character_id").commit()
    assertEquals(PlayableCharacter.AARAV, SaveRepository(app).getSelectedCharacter())

    // 2. Empty & unknown IDs -> Aarav
    prefs.edit().putString("pref_selected_character_id", "").commit()
    assertEquals(PlayableCharacter.AARAV, SaveRepository(app).getSelectedCharacter())

    prefs.edit().putString("pref_selected_character_id", "invalid_runner_xyz").commit()
    assertEquals(PlayableCharacter.AARAV, SaveRepository(app).getSelectedCharacter())

    // 3. Corrupt wrong type (Int instead of String) -> Aarav without throwing ClassCastException
    prefs.edit().putInt("pref_selected_character_id", 98765).commit()
    assertEquals(PlayableCharacter.AARAV, SaveRepository(app).getSelectedCharacter())

    // Launch fresh Activity with corrupt value on disk and verify UI + ViewModel default to Aarav
    composeTestRule.activityRule.scenario.close()
    val scenario = ActivityScenario.launch(MainActivity::class.java)
    try {
      composeTestRule.waitForIdle()
      lateinit var freshVm: GameStateViewModel
      scenario.onActivity { freshVm = ViewModelProvider(it)[GameStateViewModel::class.java] }
      assertEquals(PlayableCharacter.AARAV, freshVm.selectedCharacter.value)
      composeTestRule.onNodeWithTag("main_menu_character_preview")
          .assertContentDescriptionEquals("Main menu runner preview: Aarav")

      composeTestRule.onNodeWithTag("button_characters").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("character_card_aarav").performScrollTo().assertIsSelected()
    } finally {
      scenario.close()
    }
  }

  @Test
  fun test06_characterSelectionPreservesSaveSchemaV3ProgressionAndAll200Challenges() {
    val repo = SaveRepository(app)
    repo.saveBestTime(1, 1, 14_250L)
    repo.saveStars(1, 1, 3)
    repo.saveBestScore(1, 1, 2100)
    repo.saveClueDiscovered(StoryClueId.ASH_PRINTS)
    repo.saveUnlockedCharacterSkills(
        setOf(CharacterSkill.COYOTE_LEAP, CharacterSkill.JUMP_BUFFERING),
        syncCommit = true
    )

    val ch06 = ChallengeCatalog.findById("ch_06")!!
    repo.saveContinuousRunState(
        ContinuousRunPersistedState(
            schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
            isRunActive = true,
            isRunInForeground = false,
            isRunCompleted = false,
            activeChallengeId = ch06.challengeId,
            activeChallengeSeed = ch06.challengeSeed,
            activeConfigVersion = ch06.configVersion,
            activeAdaptiveTier = AdaptiveTier.STANDARD,
            currentChallengeDeaths = 1,
            completedChallengeIds = setOf("ch_01", "ch_02", "ch_03", "ch_04", "ch_05"),
            challengeRecords = mapOf(
                "ch_01" to ChallengeRecord("ch_01", completed = true, bestTimeMs = 14_250L, bestScore = 2100, stars = 3, leastDeaths = 0)
            ),
            cumulativeRunTimerMs = 88_000L,
            cumulativeDeaths = 4,
            cumulativeScore = 5400,
            bestRunTimeMs = 0L,
            bestRunScore = 0,
            bestRunLeastDeaths = -1
        ),
        syncCommit = true
    )

    // Switch runner via UI
    composeTestRule.activityRule.scenario.onActivity { activity ->
      ViewModelProvider(activity)[GameStateViewModel::class.java].refreshSavedProgress()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_characters").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("character_card_golu").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Save Schema v3, progression, skills, legacy keys, and all 200 challenge IDs/seeds stay intact
    val reloadedRepo = SaveRepository(app)
    assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
    assertEquals(3, reloadedRepo.getSchemaVersion())
    assertEquals(PlayableCharacter.GOLU, reloadedRepo.getSelectedCharacter())
    assertEquals(14_250L, reloadedRepo.getBestTime(1, 1))
    assertEquals(3, reloadedRepo.getStars(1, 1))
    assertEquals(2100, reloadedRepo.getBestScore(1, 1))
    assertTrue(reloadedRepo.isClueDiscovered(StoryClueId.ASH_PRINTS))
    assertEquals(
        setOf(CharacterSkill.COYOTE_LEAP, CharacterSkill.JUMP_BUFFERING),
        reloadedRepo.getUnlockedCharacterSkills()
    )

    val persistedRun = reloadedRepo.loadContinuousRunState()
    assertEquals("ch_06", persistedRun.activeChallengeId)
    assertEquals(setOf("ch_01", "ch_02", "ch_03", "ch_04", "ch_05"), persistedRun.completedChallengeIds)
    assertEquals(88_000L, persistedRun.cumulativeRunTimerMs)
    assertEquals(5400, persistedRun.cumulativeScore)

    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals((1..200).map { "ch_%02d".format(it) }, ChallengeCatalog.entries.map { it.challengeId })
    assertEquals((1..200).toList(), ChallengeCatalog.entries.map { it.orderIndex })
    assertEquals((1001L..1200L).toList(), ChallengeCatalog.entries.map { it.challengeSeed })
  }
}
