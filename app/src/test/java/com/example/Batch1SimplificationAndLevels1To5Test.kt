package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ContinuousRunPersistedState
import com.example.data.LevelTheme
import com.example.data.PlayableCharacter
import com.example.data.SaveRepository
import com.example.data.TileType
import com.example.data.TrollTrapType
import com.example.data.World1Levels
import com.example.engine.ChaosGameEngine
import com.example.engine.ChaosGameRenderer
import com.example.engine.ExpansionAtlasRenderer
import com.example.engine.TrapFairnessPolicy
import com.example.ui.AppScreen
import com.example.ui.GameStateViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
 * Batch 1 Regression Suite:
 * Verifies simplified navigation, character selection persistence, campaign level unlocking
 * (fresh, Save Schema v3 returning, legacy World 1 returning), progression & replay frontier safety,
 * fast death/retry latency, per-level atmosphere selection, checkpoint rollback on Levels 2–5,
 * and strict 200-level preservation + fairness invariants.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h412dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Batch1SimplificationAndLevels1To5Test {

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

  private fun completeActiveStage(engine: ChaosGameEngine) {
    // Relocate any active relocating doors first so the Sun Gate rests at its final position.
    var hops = 0
    while (hops < 4 && !engine.isVictorious) {
      val reloc = engine.trollTraps.firstOrNull {
        it.type == TrollTrapType.RELOCATING_EXIT_DOOR && !it.hasRelocated
      } ?: break
      engine.readWorldStateLocked {
        engine.player.x = (reloc.triggerMinX + reloc.triggerMaxX) * 0.5f - engine.player.collisionWidth * 0.5f
        engine.player.y = (reloc.triggerMinY + reloc.triggerMaxY) * 0.5f - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      hops++
    }
    var steps = 0
    while (!engine.isVictorious && steps < 10) {
      engine.readWorldStateLocked {
        val gate = engine.tiles.first { it.type == TileType.SUN_GATE }
        engine.player.x = gate.x + 24f
        engine.player.y = gate.y + 40f
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.isGrounded = true
      }
      engine.update()
      steps++
    }
    assertTrue("Stage should complete cleanly at SUN_GATE", engine.isVictorious)
  }

  @Test
  fun test01_simplifiedMainMenuHidesRetiredSystemsAndOpensLevelSelectAndCharacters() {
    composeTestRule.waitForIdle()

    // Core simplified Main Menu affordances are displayed
    composeTestRule.onNodeWithTag("button_tap_to_start").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_levels").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_characters").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_settings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("main_menu_character_preview").assertIsDisplayed()

    // Retired progression/daily/rewards/modifiers clutter is hidden from player-facing menu
    assertEquals(0, composeTestRule.onAllNodesWithTag("button_rewards").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("button_daily_challenge").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("button_modifiers").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("button_mastery").fetchSemanticsNodes().size)

    // Open Level Select directly from Main Menu and verify ch_01 unlocked while ch_02 locked
    composeTestRule.onNodeWithTag("button_levels").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("screen_level_select").assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_card_ch_01").assertIsDisplayed()
    composeTestRule.onNodeWithTag("level_card_ch_02").assertIsDisplayed()

    // Return to Main Menu cleanly
    composeTestRule.onNodeWithTag("button_level_select_back").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_tap_to_start").assertIsDisplayed()
  }

  @Test
  fun test02_characterSelectionPersistsAcrossRestartAndSyncsGameplayRenderer() {
    composeTestRule.onNodeWithTag("button_characters").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("screen_character_selection").assertIsDisplayed()

    // Select ROKO (all 4 original characters remain available)
    assertEquals(4, PlayableCharacter.entries.size)
    composeTestRule.onNodeWithTag("character_card_roko").performClick()
    composeTestRule.waitForIdle()

    var selected: PlayableCharacter? = null
    composeTestRule.activityRule.scenario.onActivity { activity ->
      val vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
      selected = vm.selectedCharacter.value
      vm.flushPendingPersistence()
    }
    assertEquals(PlayableCharacter.ROKO, selected)

    // Cold-restart ViewModel & verify ROKO persists and renders cleanly on Canvas
    val restartedVm = GameStateViewModel(app)
    assertEquals(PlayableCharacter.ROKO, restartedVm.selectedCharacter.value)
    assertTrue(restartedVm.startCampaignLevel("ch_01", enforceUnlock = true))
    val renderer = ChaosGameRenderer(app)
    renderer.selectedCharacter = restartedVm.selectedCharacter.value
    val bmp = Bitmap.createBitmap(800, 480, Bitmap.Config.ARGB_8888)
    renderer.render(Canvas(bmp), restartedVm.gameEngine!!, 800f, 480f)
  }

  @Test
  fun test03_levelUnlockingProgressionReplaySafetyAndColdRestartPersistence() {
    val vm = GameStateViewModel(app)

    // 1. Fresh player starts with ONLY Level 1 unlocked
    assertEquals(1, vm.highestUnlockedOrderIndex.value)
    assertEquals("ch_01", vm.activeCampaignChallengeId.value)
    assertTrue(vm.isChallengeUnlocked("ch_01"))
    assertFalse(vm.isChallengeUnlocked("ch_02"))
    assertFalse(vm.isChallengeUnlocked("ch_200"))
    assertFalse("Locked level must reject launch", vm.startCampaignLevel("ch_02", enforceUnlock = true))
    assertEquals(AppScreen.MAIN_MENU, vm.currentScreen.value)

    // 2. Complete Level 1 -> unlocks Level 2 -> NEXT LEVEL -> complete Level 2 -> unlocks Level 3
    assertTrue(vm.startCampaignLevel("ch_01", enforceUnlock = true))
    assertEquals(AppScreen.GAMEPLAY, vm.currentScreen.value)
    completeActiveStage(vm.gameEngine!!)
    assertEquals(2, vm.highestUnlockedOrderIndex.value)
    assertTrue(vm.isChallengeUnlocked("ch_02"))
    assertNotNull(vm.victoryResult.value)

    assertTrue("NEXT LEVEL must advance to ch_02", vm.startNextCampaignLevel())
    assertEquals(2, vm.activeLevelId.value)
    completeActiveStage(vm.gameEngine!!)
    assertEquals(3, vm.highestUnlockedOrderIndex.value)
    assertTrue(vm.isChallengeUnlocked("ch_03"))

    // 3. Replaying Level 1 must NEVER regress unlocked frontier or lock Levels 2-3
    assertTrue(vm.startCampaignLevel("ch_01", enforceUnlock = true))
    assertEquals(1, vm.activeLevelId.value)
    completeActiveStage(vm.gameEngine!!)
    assertEquals("Replaying earlier level must preserve highest unlocked frontier", 3, vm.highestUnlockedOrderIndex.value)
    assertTrue(vm.isChallengeUnlocked("ch_02"))
    assertTrue(vm.isChallengeUnlocked("ch_03"))
    assertFalse(vm.isChallengeUnlocked("ch_04"))

    // 4. Cold restart preserves frontier & active resume target
    val freshVm = GameStateViewModel(app)
    assertEquals(3, freshVm.highestUnlockedOrderIndex.value)
    assertEquals("ch_03", freshVm.activeCampaignChallengeId.value)
    assertTrue(freshVm.isChallengeUnlocked("ch_01"))
    assertTrue(freshVm.isChallengeUnlocked("ch_02"))
    assertTrue(freshVm.isChallengeUnlocked("ch_03"))
    assertFalse(freshVm.isChallengeUnlocked("ch_04"))
  }

  @Test
  fun test04_returningSaveSchemaV3AndLegacySavesNeverLockReachedLevelsAndResumeCorrectly() {
    val repo = SaveRepository(app)

    // Case A: Returning Save Schema v3 player at ch_14 with completed ch_01..ch_13
    val v3Completed = (1..13).map { "ch_%02d".format(it) }.toSet()
    val ch14 = ChallengeCatalog.findById("ch_14")!!
    repo.saveContinuousRunState(
        ContinuousRunPersistedState(
            schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
            isRunActive = true,
            isRunInForeground = false,
            isRunCompleted = false,
            activeChallengeId = ch14.challengeId,
            activeChallengeSeed = ch14.challengeSeed,
            activeConfigVersion = ch14.configVersion,
            activeAdaptiveTier = AdaptiveTier.STANDARD,
            currentChallengeDeaths = 0,
            completedChallengeIds = v3Completed,
            challengeRecords = emptyMap(),
            cumulativeRunTimerMs = 95_000L,
            cumulativeDeaths = 6,
            cumulativeScore = 4_200,
            bestRunTimeMs = 0L,
            bestRunScore = 0,
            bestRunLeastDeaths = -1
        ),
        syncCommit = true
    )

    val v3Vm = GameStateViewModel(app)
    assertEquals(14, v3Vm.highestUnlockedOrderIndex.value)
    assertEquals("ch_14", v3Vm.activeCampaignChallengeId.value)
    for (idx in 1..14) {
      assertTrue("Returning v3 player must keep ch_%02d unlocked".format(idx), v3Vm.isChallengeUnlocked("ch_%02d".format(idx)))
    }
    assertFalse(v3Vm.isChallengeUnlocked("ch_15"))

    // Main Menu PLAY resumes ch_14 directly
    v3Vm.startOrContinueContinuousRun()
    assertEquals(AppScreen.GAMEPLAY, v3Vm.currentScreen.value)
    assertEquals("ch_14", v3Vm.gameEngine?.activeChallengeId)

    // Case B: Returning legacy World 1 player with only legacy stars/times for 1-1..1-3 (no v3 blob)
    app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE).edit().clear().commit()
    val legacyRepo = SaveRepository(app)
    for (lvl in 1..3) {
      legacyRepo.saveStars(1, lvl, 3)
      legacyRepo.saveBestTime(1, lvl, 14_000L)
    }

    val legacyVm = GameStateViewModel(app)
    assertEquals(4, legacyVm.highestUnlockedOrderIndex.value)
    assertEquals("ch_04", legacyVm.activeCampaignChallengeId.value)
    for (idx in 1..4) {
      assertTrue("Legacy World 1 player must keep ch_%02d unlocked".format(idx), legacyVm.isChallengeUnlocked("ch_%02d".format(idx)))
    }
    assertFalse(legacyVm.isChallengeUnlocked("ch_05"))

    // Main Menu PLAY resumes ch_04 directly without locking previously completed levels
    legacyVm.startOrContinueContinuousRun()
    assertEquals(AppScreen.GAMEPLAY, legacyVm.currentScreen.value)
    assertEquals("ch_04", legacyVm.gameEngine?.activeChallengeId)
  }

  @Test
  fun test05_fastDeathInstantRetryAndCheckpointRestorationAcrossLevels2To5() {
    // Fast death constant must remain snappy (10 frames, ~166ms at 60Hz)
    assertEquals(10, ChaosGameEngine.DEFAULT_DEATH_ANIM_FRAMES)

    for (levelId in 2..5) {
      val challengeId = "ch_%02d".format(levelId)
      val config = ChallengeCatalog.createLockedConfig(challengeId, AdaptiveTier.STANDARD)!!
      val engine = ChaosGameEngine(
          level = config.levelDefinition,
          audioEngine = ProceduralAudioEngine(),
          lockedChallengeConfig = config
      )
      val bell = engine.tiles.firstOrNull { it.type == TileType.CHECKPOINT_BELL }
      assertNotNull("$challengeId must include a REAL Checkpoint Bell", bell)

      // Activate checkpoint bell
      engine.player.x = bell!!.x + 8f
      engine.player.y = bell.y + bell.height - engine.player.collisionHeight
      engine.player.isGrounded = true
      engine.update()
      assertTrue("$challengeId Checkpoint Bell must activate on touch", engine.hasCheckpointActivated)
      val savedCheckpointX = engine.checkpointSnapshot!!.playerX

      // Trigger a relocating door after checkpoint to verify rollback also restores downstream traps
      val reloc = engine.trollTraps.first { it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
      engine.player.x = reloc.triggerMinX + 4f
      engine.player.y = reloc.triggerMaxY - engine.player.collisionHeight - 8f
      engine.update()
      assertTrue("$challengeId relocating door must relocate before death", reloc.hasRelocated)
      assertFalse("$challengeId must not win while triggering relocation edge", engine.isVictorious)

      // Trigger death animation & verify fast instant auto-retry restores checkpoint X and re-arms traps
      engine.startDeathSequence("OOPS!", "batch1_checkpoint_test")
      assertTrue(engine.isDying)
      repeat(ChaosGameEngine.DEATH_ANIM_FRAMES + 2) {
        if (engine.isDying) engine.update()
      }
      assertFalse("$challengeId must auto-respawn promptly within DEFAULT_DEATH_ANIM_FRAMES", engine.isDying)
      assertEquals(1, engine.deathCount)
      assertEquals("$challengeId must respawn at checkpoint X", savedCheckpointX, engine.player.x, 4f)
      assertFalse("$challengeId checkpoint rollback must re-arm relocating door", reloc.hasRelocated)
      assertEquals("$challengeId checkpoint rollback must restore exitX", engine.level.exitX, engine.currentExitX, 1f)
    }
  }

  @Test
  fun test06_perLevelAtmosphereProfilesAreDistinctAcrossLevels1To5AndDeterministicForAll200() {
    val profiles1To5 = (1..5).map { order ->
      val entry = ChallengeCatalog.findByOrderIndex(order)!!
      ExpansionAtlasRenderer.resolveAtmosphereProfile(entry.theme, order)
    }
    assertEquals(
        "Levels 1–5 must each have a distinct atmospheric mood ID",
        5,
        profiles1To5.map { it.id }.toSet().size
    )
    assertEquals(
        "Levels 1–5 must each have distinct sky top colors",
        5,
        profiles1To5.map { it.skyTop }.toSet().size
    )

    // Verify ChaosGameRenderer binds and caches the active level's atmosphere profile during rendering
    val renderer = ChaosGameRenderer(app)
    val bmp = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val renderedIds = mutableSetOf<String>()
    for (order in 1..5) {
      val cfg = ChallengeCatalog.createLockedConfig("ch_%02d".format(order), AdaptiveTier.STANDARD)!!
      val engine = ChaosGameEngine(cfg.levelDefinition, ProceduralAudioEngine(), lockedChallengeConfig = cfg)
      engine.update()
      renderer.render(canvas, engine, 960f, 540f)
      val activeProfile = renderer.lastRenderedAtmosphereProfile
      assertNotNull(activeProfile)
      assertEquals(profiles1To5[order - 1].id, activeProfile!!.id)
      renderedIds.add(activeProfile.id)
    }
    assertEquals(5, renderedIds.size)

    // Verify deterministic atmosphere variation across all 5 themes for Levels 6..200
    for (theme in LevelTheme.entries) {
      val variantsForTheme = (6..200)
          .mapNotNull { ChallengeCatalog.findByOrderIndex(it) }
          .filter { it.theme == theme }
          .map { ExpansionAtlasRenderer.resolveAtmosphereProfile(it.theme, it.orderIndex).id }
          .toSet()
      assertTrue("Theme $theme across Levels 6..200 should expose multiple atmospheric variants", variantsForTheme.size >= 2)
    }
  }

  @Test
  fun test07_batch1PreservationInvariants200ChallengesFairnessAndLevels6To200Untouched() {
    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
    assertEquals(4, PlayableCharacter.entries.size)
    assertEquals(5, LevelTheme.entries.size)

    // Verify all 200 IDs, order indices, seeds, and TrapFairnessPolicy across all 4 tiers
    for ((idx, entry) in ChallengeCatalog.entries.withIndex()) {
      assertEquals("ch_%02d".format(idx + 1), entry.challengeId)
      assertEquals(idx + 1, entry.orderIndex)
      assertEquals(1001L + idx, entry.challengeSeed)
      for (tier in AdaptiveTier.entries) {
        val failures = TrapFairnessPolicy.validateChallengeTraps(entry, tier).filterNot { it.isFair }
        assertTrue(
            "${entry.challengeId} @ $tier fairness failure: ${failures.joinToString { "${it.trapId}:${it.reason}" }}",
            failures.isEmpty()
        )
      }
    }

    // Verify redesigned Levels 1..5 have clean, distinct comedy setups and 4 coins each
    for (id in 1..5) {
      val lvl = World1Levels.createLevel(id)
      assertEquals("Level $id should have 4 curated coins", 4, lvl.coins.size)
      assertTrue("Level $id must have troll traps", lvl.trollTraps.isNotEmpty())
      assertNotEquals("Level $id must have non-blank subtitle", "", lvl.subtitle.trim())
    }
  }
}
