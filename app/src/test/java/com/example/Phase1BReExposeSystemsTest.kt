package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeRecord
import com.example.data.ChaosModifier
import com.example.data.CharacterSkill
import com.example.data.ContinuousRunPersistedState
import com.example.data.ControlButtonSize
import com.example.data.ControlLayoutMode
import com.example.data.LevelTheme
import com.example.data.MasteryCatalog
import com.example.data.OfflineCalendarDate
import com.example.data.OfflineDailyChallengeGenerator
import com.example.data.PlayableCharacter
import com.example.data.RunLaunchMode
import com.example.data.SaveRepository
import com.example.data.StoryClueId
import com.example.data.TileType
import com.example.engine.ChaosGameEngine
import com.example.engine.ChaosGameRenderer
import com.example.ui.AppScreen
import com.example.ui.GameStateViewModel
import com.example.ui.PlayHubTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Phase 1B end-to-end regression suite verifying the five re-exposed game systems:
 * A. Daily Challenge (deterministic OfflineDailyChallengeGenerator, launch, completion, return)
 * B. Mastery Objectives (real stored/evaluated progress, no fake completion, gameplay updates)
 * C. Gameplay Modifiers (4 verified ChaosModifiers, engine activation, isolated record storage)
 * D. Touch Controls Customization (layout, button size, opacity, reset, real gameplay bounds, Double Jump)
 * E. How to Play & Visual Tour (accessible from Settings & Play Hub, accurate rules, clean back return)
 * Plus Play Hub / Character Selection back-stack safety and Save Schema v3 + 200-challenge invariants.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h412dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase1BReExposeSystemsTest {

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

  private fun reachExitGate(engine: ChaosGameEngine, coinsCollectedCount: Int = 0) {
    engine.readWorldStateLocked {
      var leftToCollect = coinsCollectedCount
      for (coin in engine.coins) {
        if (leftToCollect > 0) {
          coin.isCollected = true
          leftToCollect--
        } else {
          coin.isCollected = false
        }
      }
    }
    repeat(12) {
      if (!engine.isVictorious) {
        engine.readWorldStateLocked {
          val gate = engine.tiles.first { it.type == TileType.SUN_GATE }
          engine.player.x = gate.x + 24f
          engine.player.y = gate.y + 4f
          engine.player.vx = 0f
          engine.player.vy = 0f
          engine.player.isGrounded = true
        }
        engine.update()
      }
    }
  }

  private fun assertMinTouchTarget48dp(tag: String) {
    val density = app.resources.displayMetrics.density
    val minTouchPx = 48f * density - 1f
    val bounds = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
    assertTrue("$tag width must be >= 48dp (was ${bounds.width / density}dp)", bounds.width >= minTouchPx)
    assertTrue("$tag height must be >= 48dp (was ${bounds.height / density}dp)", bounds.height >= minTouchPx)
  }

  @Test
  fun test01_dailyChallengeNavigationLaunchCompletionRecordingAndReturn() {
    val testDate = OfflineCalendarDate(2026, 11, 15)
    val expectedSpec = OfflineDailyChallengeGenerator.forDate(testDate)
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
      vm.dailyDateProvider = { testDate }
      vm.refreshDailyChallenge()
    }
    composeTestRule.waitForIdle()

    // Open preserved backend Progression Hub -> Play Hub (Daily tab default)
    composeTestRule.activityRule.scenario.onActivity { vm.openProgressionHub() }
    composeTestRule.waitForIdle()
    assertMinTouchTarget48dp("button_open_play_hub")
    composeTestRule.onNodeWithTag("button_open_play_hub").performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppScreen.PLAY_HUB, vm.currentScreen.value)
    assertEquals(PlayHubTab.DAILY, vm.playHubTab.value)
    composeTestRule.onNodeWithTag("screen_play_hub").assertIsDisplayed()
    composeTestRule.onNodeWithTag("section_daily_challenge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_daily_date_key")
        .assertTextContains(expectedSpec.dateKey, substring = true)
    composeTestRule.onNodeWithTag("text_daily_challenge_title")
        .assertTextContains(expectedSpec.challengeTitle, substring = true)
    composeTestRule.onNodeWithTag("text_daily_completion_status")
        .assertTextEquals("READY TO RUN")
    composeTestRule.onNodeWithTag("text_daily_total_clears")
        .assertTextEquals("Total Daily Clears: 0")
    for (mod in expectedSpec.modifiers) {
      composeTestRule.onNodeWithTag("daily_modifier_chip_${mod.id}").assertIsDisplayed()
    }
    assertMinTouchTarget48dp("button_play_daily")

    // Launch Daily Challenge via UI
    composeTestRule.onNodeWithTag("button_play_daily").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppScreen.GAMEPLAY, vm.currentScreen.value)
    assertEquals(RunLaunchMode.DAILY_CHALLENGE, vm.runLaunchMode.value)
    assertEquals(expectedSpec.challengeId, vm.gameEngine?.activeChallengeId)
    assertEquals(expectedSpec.dateKey, vm.gameEngine?.dailyDateKey)
    assertEquals(expectedSpec.modifiers, vm.gameEngine?.activeModifiers)

    // Complete Daily Challenge by reaching SUN_GATE
    composeTestRule.activityRule.scenario.onActivity {
      reachExitGate(vm.gameEngine!!, coinsCollectedCount = 0)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("dialog_victory").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_victory_daily_status").assertIsDisplayed()

    val savedRetention = SaveRepository(app).loadPhase4RetentionSnapshot()
    assertTrue(savedRetention.dailyCompletedDates.contains(expectedSpec.dateKey))
    assertEquals(1, savedRetention.dailyTotalClears)

    // Return to Play Hub via Victory dialog CTA
    composeTestRule.onNodeWithTag("button_victory_main_menu").performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.PLAY_HUB, vm.currentScreen.value)
    composeTestRule.onNodeWithTag("text_daily_completion_status")
        .assertTextEquals("CLEARED TODAY")
    composeTestRule.onNodeWithTag("text_daily_total_clears")
        .assertTextEquals("Total Daily Clears: 1")
  }

  @Test
  fun test02_masteryObjectivesDisplayRealProgressAndUpdateAfterGameplay() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
    }
    composeTestRule.waitForIdle()

    // Open preserved backend Play Hub -> Mastery tab
    composeTestRule.activityRule.scenario.onActivity { vm.openProgressionHub() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_open_play_hub").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tab_play_hub_mastery").performClick()
    composeTestRule.waitForIdle()

    assertEquals(PlayHubTab.MASTERY, vm.playHubTab.value)
    composeTestRule.onNodeWithTag("section_mastery_objectives").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_mastery_summary_count")
        .assertTextEquals("MASTERY GOALS: 0 / ${MasteryCatalog.totalPossibleStars}")
    composeTestRule.onNodeWithTag("mastery_challenge_card_ch_01").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_mastery_progress_ch_01")
        .assertTextContains("0/3 Completed", substring = true)

    // Confirm zero fake progress before playing
    val ch01Spec = MasteryCatalog.specFor("ch_01")!!
    for (obj in ch01Spec.objectives) {
      composeTestRule.onNodeWithTag("mastery_objective_status_${obj.id}")
          .assertTextEquals("OPEN")
    }

    // Launch ch_01 directly from Mastery card
    assertMinTouchTarget48dp("button_play_mastery_ch_01")
    composeTestRule.onNodeWithTag("button_play_mastery_ch_01").performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppScreen.GAMEPLAY, vm.currentScreen.value)
    assertEquals(RunLaunchMode.MASTERY_CHALLENGE, vm.runLaunchMode.value)
    assertEquals("ch_01", vm.gameEngine?.activeChallengeId)

    // Clear ch_01 cleanly (0 deaths, fast time, 0 coins -> satisfies all 3 ch_01 Mastery objectives)
    composeTestRule.activityRule.scenario.onActivity {
      reachExitGate(vm.gameEngine!!, coinsCollectedCount = 0)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()

    val savedMastery = SaveRepository(app).loadPhase4RetentionSnapshot().masteryByChallenge["ch_01"]
    assertNotNull("ch_01 mastery must be persisted after completion", savedMastery)
    assertEquals(3, savedMastery!!.masteryStars)

    // Return to Play Hub and confirm Mastery tab reflects actual stored completion
    composeTestRule.onNodeWithTag("button_victory_main_menu").performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.PLAY_HUB, vm.currentScreen.value)
    assertEquals(PlayHubTab.MASTERY, vm.playHubTab.value)
    composeTestRule.onNodeWithTag("text_mastery_summary_count")
        .assertTextEquals("MASTERY GOALS: 3 / ${MasteryCatalog.totalPossibleStars}")
    composeTestRule.onNodeWithTag("text_mastery_progress_ch_01")
        .assertTextContains("3/3 Completed", substring = true)
    for (obj in ch01Spec.objectives) {
      composeTestRule.onNodeWithTag("mastery_objective_status_${obj.id}")
          .assertTextEquals("DONE")
    }
  }

  @Test
  fun test03_gameplayModifiersToggleApplyToEngineAndSaveIsolatedRecords() {
    // Seed a normal ch_01 record to prove modifier runs stay isolated
    val repo = SaveRepository(app)
    repo.saveReplayChallengeRecordIfImproved(
        "ch_01",
        ChallengeRecord("ch_01", completed = true, bestTimeMs = 19_000L, bestScore = 650, stars = 2, leastDeaths = 1),
        syncCommit = true
    )

    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
      vm.refreshSavedProgress()
    }
    composeTestRule.waitForIdle()

    // Open preserved backend Play Hub -> Modifiers tab
    composeTestRule.activityRule.scenario.onActivity { vm.openProgressionHub() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_open_play_hub").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tab_play_hub_modifiers").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("section_modifiers").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_modifiers_active_summary")
        .assertTextContains("NONE (STANDARD)", substring = true)

    // Toggle all 4 verified modifiers ON and verify UI state + Clear button
    for (mod in ChaosModifier.entries) {
      composeTestRule.onNodeWithTag("modifier_card_${mod.id}").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("modifier_card_${mod.id}").assertIsSelected()
      composeTestRule.onNodeWithTag("modifier_status_${mod.id}", useUnmergedTree = true)
          .onChild()
          .assertTextEquals("ACTIVE")
    }
    composeTestRule.onNodeWithTag("text_modifiers_active_summary")
        .assertTextContains("ACTIVE (4/4)", substring = true)
        .assertTextContains("+100% SCORE", substring = true)

    composeTestRule.onNodeWithTag("button_clear_modifiers").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    for (mod in ChaosModifier.entries) {
      composeTestRule.onNodeWithTag("modifier_card_${mod.id}").assertIsNotSelected()
    }

    // Re-enable all 4 modifiers and select ch_03 (which has a CHECKPOINT_BELL to verify NO_CHECKPOINT)
    for (mod in ChaosModifier.entries) {
      composeTestRule.onNodeWithTag("modifier_card_${mod.id}").performScrollTo().performClick()
      composeTestRule.waitForIdle()
    }
    // Step target challenge from ch_01 -> ch_02 -> ch_03
    composeTestRule.onNodeWithTag("button_modifier_next_challenge").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("button_modifier_next_challenge").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("text_modifier_target_challenge")
        .assertTextContains("CH 3", substring = true)

    // Launch modified run via UI
    composeTestRule.onNodeWithTag("button_launch_modifier_run").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    val engine = vm.gameEngine!!
    assertEquals(AppScreen.GAMEPLAY, vm.currentScreen.value)
    assertEquals(RunLaunchMode.MASTERY_CHALLENGE, vm.runLaunchMode.value)
    assertEquals("ch_03", engine.activeChallengeId)
    assertEquals(ChaosModifier.entries.toSet(), engine.activeModifiers)

    // Verify all 4 modifiers genuinely affect gameplay:
    // 1. SPEED_RUN activates countdown timer + HUD indicator
    assertTrue("SPEED_RUN must set a positive time limit", engine.speedRunLimitMs > 0L)
    composeTestRule.onNodeWithTag("hud_speed_run_limit").assertIsDisplayed()

    // 2. TRAP_RUSH elevates adaptive trap tier to RELENTLESS
    assertEquals(AdaptiveTier.RELENTLESS, engine.hudSnapshot.activeAdaptiveTier)

    // 3. NO_CHECKPOINT suppresses CHECKPOINT_BELL activation
    val cpTile = engine.tiles.first { it.type == TileType.CHECKPOINT_BELL }
    composeTestRule.activityRule.scenario.onActivity {
      engine.readWorldStateLocked {
        engine.player.x = cpTile.x
        engine.player.y = cpTile.y
      }
      engine.update()
    }
    assertFalse("NO_CHECKPOINT must keep checkpoint inactive", engine.hasCheckpointActivated)

    // 4. LANTERN_MIST renders through ChaosGameRenderer without crashing
    val renderer = ChaosGameRenderer(app)
    val bmp = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888)
    renderer.render(Canvas(bmp), engine, 480f, 270f)
    bmp.recycle()

    // Complete the modified run and verify isolated modifier record is saved and displayed in Play Hub
    composeTestRule.activityRule.scenario.onActivity {
      reachExitGate(engine, coinsCollectedCount = 0)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()

    val savedModKey = "ch_03::${ChaosModifier.canonicalKey(ChaosModifier.entries.toSet())}"
    val savedRetention = SaveRepository(app).loadPhase4RetentionSnapshot()
    val savedRec = savedRetention.modifierRecords[savedModKey]
    assertNotNull("Modifier combo record must be persisted", savedRec)
    assertEquals(1, savedRec!!.clearsCount)

    // Existing normal ch_01 record remains completely untouched
    val normalCh01 = SaveRepository(app).loadContinuousRunState().challengeRecords["ch_01"]!!
    assertEquals(19_000L, normalCh01.bestTimeMs)
    assertEquals(650, normalCh01.bestScore)

    // Return to Play Hub -> Modifiers tab shows recorded combo clear on CH 3
    composeTestRule.onNodeWithTag("button_victory_main_menu").performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.PLAY_HUB, vm.currentScreen.value)
    assertEquals(PlayHubTab.MODIFIERS, vm.playHubTab.value)
    composeTestRule.onNodeWithTag("button_modifier_next_challenge").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("button_modifier_next_challenge").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("text_modifier_record_status")
        .assertTextContains("1 Clear(s)", substring = true)
  }

  @Test
  fun test04_touchControlsCustomizationUpdatesRealGameplayLayoutAndPreservesDoubleJump() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
    }
    composeTestRule.waitForIdle()

    // Open Settings -> Touch Controls
    composeTestRule.onNodeWithTag("button_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_open_touch_controls").performScrollTo().assertIsDisplayed()
    assertMinTouchTarget48dp("button_open_touch_controls")
    composeTestRule.onNodeWithTag("button_open_touch_controls").performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppScreen.TOUCH_CONTROLS, vm.currentScreen.value)
    composeTestRule.onNodeWithTag("screen_touch_controls").assertIsDisplayed()
    composeTestRule.onNodeWithTag("touch_controls_preview").performScrollTo().assertIsDisplayed()

    // Customize: SWAPPED layout + LARGE size + 70% opacity
    composeTestRule.onNodeWithTag("button_control_layout_swapped").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("button_control_size_large").performScrollTo().performClick()
    composeTestRule.activityRule.scenario.onActivity {
      vm.setControlOpacity(0.70f, syncCommit = true)
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("button_control_layout_swapped").assertIsSelected()
    composeTestRule.onNodeWithTag("button_control_size_large").assertIsSelected()
    composeTestRule.onNodeWithTag("text_control_opacity_value").assertTextEquals("70%")

    // Confirm persistence in SaveRepository
    val repo = SaveRepository(app)
    assertEquals(ControlLayoutMode.SWAPPED, repo.getControlLayoutMode())
    assertEquals(ControlButtonSize.LARGE, repo.getControlButtonSize())
    assertEquals(0.70f, repo.getControlOpacity(), 0.01f)

    // Save & Return -> returns to Settings -> back to Main Menu -> launch Gameplay
    composeTestRule.onNodeWithTag("button_touch_controls_done").performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.SETTINGS, vm.currentScreen.value)
    composeTestRule.onNodeWithTag("button_settings_back").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_tap_to_start").performClick()
    composeTestRule.waitForIdle()

    // Verify real GameplayView layout reflects SWAPPED (Jump left of D-pad) & >= 48dp touch targets
    val jumpBounds = composeTestRule.onNodeWithTag("control_jump").fetchSemanticsNode().boundsInRoot
    val leftBounds = composeTestRule.onNodeWithTag("control_left").fetchSemanticsNode().boundsInRoot
    val rightBounds = composeTestRule.onNodeWithTag("control_right").fetchSemanticsNode().boundsInRoot
    assertTrue("In SWAPPED mode, Jump must be placed left of Move Left", jumpBounds.right <= leftBounds.left)
    assertTrue("Move Left must remain left of Move Right", leftBounds.right <= rightBounds.left)
    assertMinTouchTarget48dp("control_jump")
    assertMinTouchTarget48dp("control_left")
    assertMinTouchTarget48dp("control_right")

    // Verify simultaneous Move + Jump + mid-air Double Jump still work accurately
    val engine = vm.gameEngine!!
    composeTestRule.activityRule.scenario.onActivity {
      var settleTicks = 0
      while (!engine.player.isGrounded && settleTicks < 40) {
        engine.update()
        settleTicks++
      }
      assertTrue("Player must settle onto ground before jump test", engine.player.isGrounded)
      assertEquals(1, engine.player.airJumpsRemaining)

      engine.inputRight = true
      engine.inputJump = true
      engine.update() // ground jump
      assertFalse("Player should lift off on ground jump", engine.player.isGrounded)
      assertEquals(1, engine.player.airJumpsRemaining)

      // Advance briefly with jump released, then trigger mid-air Double Jump while still running right
      engine.inputJump = false
      repeat(5) { engine.update() }
      val xBeforeDoubleJump = engine.player.x
      engine.inputJump = true
      engine.update()
      assertEquals("Mid-air Double Jump must consume 1 air jump", 0, engine.player.airJumpsRemaining)
      assertTrue("Double Jump must impart upward velocity", engine.player.vy < 0f)
      assertTrue("Simultaneous right movement must continue during Double Jump", engine.player.x > xBeforeDoubleJump)
      engine.inputRight = false
      engine.inputJump = false
    }

    // Re-open Touch Controls via Play Hub and verify Reset restores defaults
    composeTestRule.activityRule.scenario.onActivity {
      vm.returnToMainMenu()
      vm.openPlayHub()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_play_hub_controls").performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.TOUCH_CONTROLS, vm.currentScreen.value)

    composeTestRule.onNodeWithTag("button_reset_touch_controls").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ControlLayoutMode.STANDARD, repo.getControlLayoutMode())
    assertEquals(ControlButtonSize.MEDIUM, repo.getControlButtonSize())
    assertEquals(1.0f, repo.getControlOpacity(), 0.01f)
    composeTestRule.onNodeWithTag("button_control_layout_standard").assertIsSelected()
    composeTestRule.onNodeWithTag("button_control_size_medium").assertIsSelected()
    composeTestRule.onNodeWithTag("text_control_opacity_value").assertTextEquals("100%")
  }

  @Test
  fun test05_howToPlayAccessibleFromSettingsAndPlayHubWithAccurateRulesAndVisualTour() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
    }
    composeTestRule.waitForIdle()

    // 1. Open How to Play from Settings
    composeTestRule.onNodeWithTag("button_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_open_how_to_play").performScrollTo().assertIsDisplayed()
    assertMinTouchTarget48dp("button_open_how_to_play")
    composeTestRule.onNodeWithTag("button_open_how_to_play").performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppScreen.HOW_TO_PLAY, vm.currentScreen.value)
    composeTestRule.onNodeWithText("HOW TO PLAY & HAZARD RULES").assertIsDisplayed()
    composeTestRule.onNodeWithText("MOVEMENT, RUNNING & MULTI-TOUCH").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("JUMPING & MID-AIR DOUBLE JUMP").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("CHECKPOINTS (SHRINE BELLS)").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("TRAPS, TELEGRAPHS & 200 TRIALS").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("FAST DEATH & INSTANT AUTO-RETRY").performScrollTo().assertIsDisplayed()

    // Open Visual Tour (OnboardingModal) and dismiss it cleanly
    composeTestRule.onNodeWithTag("button_how_to_play_onboarding").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("modal_onboarding").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_onboarding_skip").performClick()
    composeTestRule.waitForIdle()

    // Close How to Play -> returns cleanly to Settings
    composeTestRule.onNodeWithTag("button_how_to_play_done").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.SETTINGS, vm.currentScreen.value)

    // 2. Open How to Play from Play Hub and verify system Back returns cleanly to Play Hub
    composeTestRule.onNodeWithTag("button_settings_back").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.activityRule.scenario.onActivity { vm.openProgressionHub() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_open_play_hub").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_play_hub_help").performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.HOW_TO_PLAY, vm.currentScreen.value)

    composeTestRule.activityRule.scenario.onActivity { activity ->
      activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.PLAY_HUB, vm.currentScreen.value)
  }

  @Test
  fun test06_playHubBackNavigationAndPhase1ACharacterSelectionRemainIntact() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
    }
    composeTestRule.waitForIdle()

    // Preserved backend Play Hub -> Runners (Character Selection)
    composeTestRule.activityRule.scenario.onActivity { vm.openProgressionHub() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_open_play_hub").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_play_hub_runners").performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.CHARACTER_SELECTION, vm.currentScreen.value)

    // Select ROKO and return via system back -> returns to Play Hub (not Main Menu)
    composeTestRule.onNodeWithTag("character_card_roko").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.activityRule.scenario.onActivity { activity ->
      activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.PLAY_HUB, vm.currentScreen.value)
    assertEquals(PlayableCharacter.ROKO, vm.selectedCharacter.value)

    // Play Hub -> Touch Controls -> system back -> Play Hub
    composeTestRule.onNodeWithTag("button_play_hub_controls").performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.TOUCH_CONTROLS, vm.currentScreen.value)
    composeTestRule.activityRule.scenario.onActivity { activity ->
      activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.PLAY_HUB, vm.currentScreen.value)

    // Play Hub -> system back -> Rewards -> system back -> Main Menu
    composeTestRule.activityRule.scenario.onActivity { activity ->
      activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.PROGRESSION_HUB, vm.currentScreen.value)

    composeTestRule.activityRule.scenario.onActivity { activity ->
      activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    assertEquals(AppScreen.MAIN_MENU, vm.currentScreen.value)
    assertEquals(PlayableCharacter.ROKO, SaveRepository(app).getSelectedCharacter())
  }

  @Test
  fun test07_saveSchemaV3AndAll200CampaignChallengesRemainIntactAcrossPhase1B() {
    val repo = SaveRepository(app)
    repo.saveBestTime(1, 1, 13_400L)
    repo.saveStars(1, 1, 3)
    repo.saveBestScore(1, 1, 2400)
    repo.saveClueDiscovered(StoryClueId.ASH_PRINTS)
    repo.saveUnlockedCharacterSkills(setOf(CharacterSkill.COYOTE_LEAP), syncCommit = true)

    val ch12 = ChallengeCatalog.findById("ch_12")!!
    repo.saveContinuousRunState(
        ContinuousRunPersistedState(
            schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
            isRunActive = true,
            isRunInForeground = false,
            isRunCompleted = false,
            activeChallengeId = ch12.challengeId,
            activeChallengeSeed = ch12.challengeSeed,
            activeConfigVersion = ch12.configVersion,
            activeAdaptiveTier = AdaptiveTier.STANDARD,
            currentChallengeDeaths = 2,
            completedChallengeIds = (1..11).map { "ch_%02d".format(it) }.toSet(),
            challengeRecords = mapOf(
                "ch_01" to ChallengeRecord("ch_01", completed = true, bestTimeMs = 13_400L, bestScore = 2400, stars = 3, leastDeaths = 0)
            ),
            cumulativeRunTimerMs = 115_000L,
            cumulativeDeaths = 7,
            cumulativeScore = 9200,
            bestRunTimeMs = 0L,
            bestRunScore = 0,
            bestRunLeastDeaths = -1
        ),
        syncCommit = true
    )

    // Exercise Phase 1B settings & Play Hub persistence across cold restart
    composeTestRule.activityRule.scenario.onActivity { activity ->
      val vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
      vm.refreshSavedProgress()
      vm.setControlLayoutMode(ControlLayoutMode.SWAPPED, syncCommit = true)
      vm.setControlButtonSize(ControlButtonSize.SMALL, syncCommit = true)
      vm.setControlOpacity(0.8f, syncCommit = true)
    }
    composeTestRule.activityRule.scenario.close()

    val scenario = ActivityScenario.launch(MainActivity::class.java)
    try {
      composeTestRule.waitForIdle()
      val reloaded = SaveRepository(app)
      assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
      assertEquals(3, reloaded.getSchemaVersion())
      assertEquals(ControlLayoutMode.SWAPPED, reloaded.getControlLayoutMode())
      assertEquals(ControlButtonSize.SMALL, reloaded.getControlButtonSize())
      assertEquals(0.8f, reloaded.getControlOpacity(), 0.01f)
      assertEquals(13_400L, reloaded.getBestTime(1, 1))
      assertEquals(3, reloaded.getStars(1, 1))
      assertEquals(2400, reloaded.getBestScore(1, 1))
      assertTrue(reloaded.isClueDiscovered(StoryClueId.ASH_PRINTS))
      assertEquals(setOf(CharacterSkill.COYOTE_LEAP), reloaded.getUnlockedCharacterSkills())

      val run = reloaded.loadContinuousRunState()
      assertEquals("ch_12", run.activeChallengeId)
      assertEquals(11, run.completedChallengeIds.size)
      assertEquals(115_000L, run.cumulativeRunTimerMs)
      assertEquals(9200, run.cumulativeScore)

      // All 200 campaign IDs, order, seeds, 5 themes, and 4 characters unchanged
      assertEquals(200, ChallengeCatalog.entries.size)
      assertEquals((1..200).map { "ch_%02d".format(it) }, ChallengeCatalog.entries.map { it.challengeId })
      assertEquals((1..200).toList(), ChallengeCatalog.entries.map { it.orderIndex })
      assertEquals((1001L..1200L).toList(), ChallengeCatalog.entries.map { it.challengeSeed })
      assertEquals(5, LevelTheme.entries.size)
      assertEquals(4, PlayableCharacter.entries.size)
    } finally {
      scenario.close()
    }
  }
}
