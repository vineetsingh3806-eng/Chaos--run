package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeRecord
import com.example.data.ContinuousRunPersistedState
import com.example.data.DeathChoreographyType
import com.example.data.LevelDefinition
import com.example.data.LevelTheme
import com.example.data.SaveRepository
import com.example.data.TileType
import com.example.data.TrapTriggerType
import com.example.data.TrollTrap
import com.example.data.TrollTrapState
import com.example.data.TrollTrapType
import com.example.data.World1Levels
import com.example.engine.ChaosGameEngine
import com.example.ui.AppScreen
import com.example.ui.GameStateViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Focused regression tests for the four Batch 1 acceptance-audit defects:
 * 1. Level 3 & Level 5 RELOCATING_EXIT_DOOR high-jump / boundary early-win bypass.
 * 2. Level 3 two-hop exit deterministic ordering (vaulting Hop 1, activating Hop 2, backtracking, retry).
 * 3. SINGLE_STAGE frontier completion resetting currentChallengeDeaths without erasing historical stats.
 * 4. Death animation durations (standard 10f ~167ms, consistent 24f PANCAKE_PRESS, 26f signature gags, 0f off-screen pit).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Batch1DefectCorrectionRegressionTest {

  private lateinit var app: Application
  private val t = World1Levels.TILE_SIZE

  @Before
  fun setUp() {
    app = ApplicationProvider.getApplicationContext()
    app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)
        .edit()
        .clear()
        .commit()
  }

  private fun newEngineFor(challengeId: String): ChaosGameEngine {
    val config = ChallengeCatalog.createLockedConfig(challengeId, AdaptiveTier.STANDARD)!!
    return ChaosGameEngine(
        level = config.levelDefinition,
        audioEngine = ProceduralAudioEngine(),
        lockedChallengeConfig = config
    )
  }

  @Test
  fun test01_level3AndLevel5ExitBypassBlockedAcrossHighJumpsNormalApproachesAndTriggerBoundaries() {
    // --- A. Boundary position right at the old 3px bypass window (playerBottom = gate.y + 1.5f) ---
    for (challengeId in listOf("ch_03", "ch_05")) {
      val engine = newEngineFor(challengeId)
      val initialGate = engine.tiles.first { it.type == TileType.SUN_GATE }
      val firstReloc = engine.trollTraps.first {
        it.type == TrollTrapType.RELOCATING_EXIT_DOOR &&
            kotlin.math.abs(it.initialX - initialGate.x) < 12f
      }
      val expectedDestX = firstReloc.linkedDoorTargetX!!
      val expectedDestY = firstReloc.linkedDoorTargetY!!

      // Place player touching top 1.5px of SUN_GATE (the exact previously exploitable band)
      engine.readWorldStateLocked {
        engine.player.x = initialGate.x + 24f
        engine.player.y = initialGate.y + 1.5f - engine.player.collisionHeight
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.isGrounded = false
      }
      engine.update()

      assertFalse("$challengeId must NOT win early at top boundary of un-relocated SUN_GATE", engine.isVictorious)
      assertTrue("$challengeId first RELOCATING_EXIT_DOOR must relocate on boundary contact", firstReloc.hasRelocated)
      assertEquals("$challengeId exitX must move to finale destination", expectedDestX, engine.currentExitX, 1f)
      assertEquals("$challengeId exitY must move to finale destination", expectedDestY, engine.currentExitY, 1f)
      if (challengeId == "ch_05") {
        val chainedVanish = engine.trollTraps.first { it.id == 12 }
        assertFalse("ch_05 chained Trap #12 must also drop out when Trap #11 relocates", chainedVanish.isSolid)
      }
    }

    // --- B. Legitimate Double Jump arc approaching Level 3 & Level 5 initial exits ---
    for ((challengeId, launchTileX) in listOf("ch_03" to 35.4f, "ch_05" to 48.2f)) {
      val engine = newEngineFor(challengeId)
      val firstReloc = engine.trollTraps.first {
        it.type == TrollTrapType.RELOCATING_EXIT_DOOR &&
            kotlin.math.abs(it.initialX - engine.level.exitX) < 12f
      }
      engine.readWorldStateLocked {
        engine.player.x = launchTileX * t
        engine.player.y = 13f * t - engine.player.collisionHeight
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.isGrounded = true
      }

      var sawDoubleJump = false
      engine.inputRight = true
      for (frame in 0 until 65) {
        engine.inputJump = (frame in 2..10) || (frame in 15..28)
        engine.update()
        if (engine.player.hasDoubleJumpedThisAirborne) {
          sawDoubleJump = true
        }
        assertFalse(
            "$challengeId must never award early victory during high Double Jump over original exit (frame=$frame)",
            engine.isVictorious
        )
        if (sawDoubleJump && firstReloc.hasRelocated) break
      }
      assertTrue("$challengeId Double Jump behavior must remain preserved", sawDoubleJump)
      assertTrue("$challengeId high Double Jump approach must relocate exit or clear cleanly", firstReloc.hasRelocated || engine.currentExitX == engine.level.exitX)
    }

    // --- C. Normal ground approach relocates first, then final gate wins cleanly on Level 5 ---
    val engine5 = newEngineFor("ch_05")
    val reloc5 = engine5.trollTraps.first { it.id == 11 && it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
    engine5.readWorldStateLocked {
      engine5.player.x = reloc5.triggerMinX + 6f
      engine5.player.y = 13f * t - engine5.player.collisionHeight
      engine5.player.isGrounded = true
    }
    engine5.update()
    assertFalse("ch_05 must not win before climbing to High Sanctum", engine5.isVictorious)
    assertTrue(reloc5.hasRelocated)
    assertEquals(60.5f * t, engine5.currentExitX, 1f)
    assertEquals(6.5f * t, engine5.currentExitY, 1f)

    // Reaching High Sanctum Sun Gate completes the level cleanly
    engine5.readWorldStateLocked {
      val gate = engine5.tiles.first { it.type == TileType.SUN_GATE }
      engine5.player.x = gate.x + 24f
      engine5.player.y = gate.y + 40f
      engine5.player.isGrounded = true
    }
    engine5.update()
    assertTrue("ch_05 must complete cleanly at relocated High Sanctum SUN_GATE", engine5.isVictorious)

    // --- D. Engine-level updateExitGate safety guard even with a tight custom triggerMinY ---
    val tightReloc = TrollTrap(
        id = 99,
        type = TrollTrapType.RELOCATING_EXIT_DOOR,
        triggerType = TrapTriggerType.ON_APPROACH_EXIT,
        initialX = 10f * t,
        initialY = 10f * t,
        width = 2f * t,
        height = 3f * t,
        triggerMinX = 9.5f * t,
        triggerMaxX = 12f * t,
        triggerMinY = 11.5f * t, // Deliberately below gate top to exercise engine fallback guard
        triggerMaxY = 13.5f * t,
        telegraphDurationFrames = 0,
        linkedDoorTargetX = 18f * t,
        linkedDoorTargetY = 10f * t,
        killsPlayer = false
    )
    val baseLevel = World1Levels.createLevel(1)
    val customLevel = baseLevel.copy(
        tiles = baseLevel.tiles.map {
          if (it.type == TileType.SUN_GATE) it.copy(x = 10f * t, y = 10f * t) else it
        },
        exitX = 10f * t,
        exitY = 10f * t,
        trollTraps = listOf(tightReloc)
    )
    val guardEngine = ChaosGameEngine(customLevel, ProceduralAudioEngine())
    val liveTightReloc = guardEngine.trollTraps.first()
    guardEngine.readWorldStateLocked {
      guardEngine.player.x = 10f * t + 24f
      guardEngine.player.y = 10f * t + 1f - guardEngine.player.collisionHeight
      guardEngine.player.isGrounded = false
    }
    guardEngine.update()
    assertFalse("Engine guard must block victory whenever an un-relocated RELOCATING_EXIT_DOOR sits at SUN_GATE", guardEngine.isVictorious)
    assertTrue("Engine guard must force-relocate the exit door", liveTightReloc.hasRelocated)
    assertEquals(18f * t, guardEngine.currentExitX, 1f)
  }

  @Test
  fun test02_level3TwoHopExitOrderingJumpOverHop1BacktrackAndRetry() {
    // --- Scenario A: Jump completely over Hop 1 -> activate Hop 2 -> backtrack to Hop 1 -> win at Final Terrace ---
    val engine = newEngineFor("ch_03")
    val hop1 = engine.trollTraps.first { it.id == 6 && it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
    val hop2 = engine.trollTraps.first { it.id == 7 && it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
    val bell = engine.tiles.first { it.type == TileType.CHECKPOINT_BELL }

    // Activate Level 3 checkpoint bell at Tile 35 first
    engine.readWorldStateLocked {
      engine.player.x = bell.x + 8f
      engine.player.y = bell.y + bell.height - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    engine.update()
    assertTrue("Level 3 checkpoint must activate", engine.hasCheckpointActivated)

    // Vault completely above Hop 1's trigger ceiling (pCy < 8.0T, feet well above gate top)
    engine.readWorldStateLocked {
      engine.player.x = 39.8f * t
      engine.player.y = 6.2f * t
      engine.player.vx = 0f
      engine.player.vy = 0f
      engine.player.isGrounded = false
    }
    engine.update()
    assertFalse("High vault above Hop 1 must not win early", engine.isVictorious)
    assertFalse("Hop 1 was vaulted cleanly above its trigger box", hop1.hasRelocated)

    // Land on Upper Sky Terrace and activate Hop 2
    engine.readWorldStateLocked {
      engine.player.x = 45.6f * t
      engine.player.y = 10.0f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    engine.update()
    assertTrue("Hop 2 must activate on Upper Sky Terrace", hop2.hasRelocated)
    assertEquals(TrollTrapState.RETIRED, hop2.state)
    assertEquals("Sun Gate must relocate to Final Terrace", 52.5f * t, engine.currentExitX, 1f)
    assertEquals(10.0f * t, engine.currentExitY, 1f)
    assertTrue("Activating Hop 2 must supersede and retire Hop 1", hop1.hasRelocated)
    assertEquals(TrollTrapState.RETIRED, hop1.state)

    // Backtrack directly into Hop 1's trigger zone -> Sun Gate MUST NOT move backwards
    engine.readWorldStateLocked {
      engine.player.x = 39.5f * t
      engine.player.y = 13.0f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(4) { engine.update() }
    assertEquals("Backtracking to Hop 1 after Hop 2 must NEVER move Sun Gate backwards", 52.5f * t, engine.currentExitX, 1f)
    assertEquals(10.0f * t, engine.currentExitY, 1f)
    assertFalse(engine.isVictorious)

    // Die after Hop 2 -> Checkpoint rollback must cleanly re-arm BOTH Hop 1 and Hop 2 and restore initial exit
    engine.startDeathSequence("TEST RETRY", "level3_hop_retry")
    repeat(ChaosGameEngine.DEFAULT_DEATH_ANIM_FRAMES + 2) {
      if (engine.isDying) engine.update()
    }
    assertFalse(engine.isDying)
    assertFalse("Checkpoint rollback must re-arm Hop 1", hop1.hasRelocated)
    assertEquals(TrollTrapState.ARMED, hop1.state)
    assertFalse("Checkpoint rollback must re-arm Hop 2", hop2.hasRelocated)
    assertEquals(TrollTrapState.ARMED, hop2.state)
    assertEquals("Checkpoint rollback must restore initial exit X", 39.5f * t, engine.currentExitX, 1f)
    assertEquals(10.0f * t, engine.currentExitY, 1f)

    // --- Scenario B: Normal ordered Hop 1 -> Hop 2 -> Backtrack -> Final Terrace victory ---
    engine.readWorldStateLocked {
      engine.player.x = 39.0f * t
      engine.player.y = 13.0f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    engine.update()
    assertTrue("Hop 1 must fire on normal approach", hop1.hasRelocated)
    assertFalse("Hop 2 must stay ARMED after Hop 1", hop2.hasRelocated)
    assertEquals(45.5f * t, engine.currentExitX, 1f)
    assertEquals(7.0f * t, engine.currentExitY, 1f)

    engine.readWorldStateLocked {
      engine.player.x = 45.6f * t
      engine.player.y = 10.0f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    engine.update()
    assertTrue("Hop 2 must fire on Sky Terrace", hop2.hasRelocated)
    assertEquals(52.5f * t, engine.currentExitX, 1f)
    assertEquals(10.0f * t, engine.currentExitY, 1f)

    // Backtrack again to Hop 1 -> stays at 52.5T
    engine.readWorldStateLocked {
      engine.player.x = 39.2f * t
      engine.player.y = 13.0f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    engine.update()
    assertEquals(52.5f * t, engine.currentExitX, 1f)

    // Enter final Sun Gate -> clean victory
    engine.readWorldStateLocked {
      val gate = engine.tiles.first { it.type == TileType.SUN_GATE }
      engine.player.x = gate.x + 24f
      engine.player.y = gate.y + 40f
      engine.player.isGrounded = true
    }
    engine.update()
    assertTrue("Level 3 must win cleanly at Final Terrace after both hops", engine.isVictorious)

    // Full challenge retry resets both hops cleanly
    engine.resetCurrentChallenge()
    assertFalse(hop1.hasRelocated)
    assertFalse(hop2.hasRelocated)
    assertEquals(39.5f * t, engine.currentExitX, 1f)
  }

  @Test
  fun test03_singleStageCompletionResetsFrontierCurrentChallengeDeathsWhilePreservingHistory() {
    val repo = SaveRepository(app)
    val ch02 = ChallengeCatalog.findById("ch_02")!!
    val ch01Record = ChallengeRecord(
        challengeId = "ch_01",
        completed = true,
        bestTimeMs = 11_200L,
        bestScore = 950,
        stars = 3,
        leastDeaths = 1
    )

    // Seed an active continuous run stuck at ch_02 with 5 deaths on ch_02 and rich historical stats
    repo.saveContinuousRunState(
        ContinuousRunPersistedState(
            schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
            isRunActive = true,
            isRunInForeground = false,
            isRunCompleted = false,
            activeChallengeId = ch02.challengeId,
            activeChallengeSeed = ch02.challengeSeed,
            activeConfigVersion = ch02.configVersion,
            activeAdaptiveTier = AdaptiveTier.STANDARD,
            currentChallengeDeaths = 5,
            completedChallengeIds = setOf("ch_01"),
            challengeRecords = mapOf("ch_01" to ch01Record),
            cumulativeRunTimerMs = 45_000L,
            cumulativeDeaths = 9,
            cumulativeScore = 1_800,
            bestRunTimeMs = 120_000L,
            bestRunScore = 5_000,
            bestRunLeastDeaths = 4
        ),
        syncCommit = true
    )

    // Launch ch_02 via Level Select (SINGLE_STAGE), die twice during the attempt, then beat ch_02
    val vm = GameStateViewModel(app)
    assertTrue(vm.startCampaignLevel("ch_02", enforceUnlock = true))
    val engine = vm.gameEngine!!
    repeat(2) {
      engine.handlePlayerDeath("test_single_stage_death_$it")
    }
    assertEquals(2, engine.deathCount)

    // Relocate ch_02 Sun Gate and complete ch_02
    val reloc2 = engine.trollTraps.first { it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
    engine.readWorldStateLocked {
      engine.player.x = reloc2.triggerMinX + 6f
      engine.player.y = 13f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    engine.update()
    assertTrue(reloc2.hasRelocated)
    engine.readWorldStateLocked {
      val gate = engine.tiles.first { it.type == TileType.SUN_GATE }
      engine.player.x = gate.x + 24f
      engine.player.y = gate.y + 40f
      engine.player.isGrounded = true
    }
    engine.update()
    assertTrue(engine.isVictorious)

    // Verify persisted state: frontier advanced to ch_03 AND currentChallengeDeaths reset to 0
    val afterCh02 = repo.loadContinuousRunState()
    assertEquals(SaveRepository.SAVE_SCHEMA_VERSION, afterCh02.schemaVersion)
    assertEquals("ch_03", afterCh02.activeChallengeId)
    assertEquals(
        "Advancing campaign frontier via SINGLE_STAGE must reset currentChallengeDeaths to 0",
        0,
        afterCh02.currentChallengeDeaths
    )
    assertTrue(afterCh02.completedChallengeIds.containsAll(setOf("ch_01", "ch_02")))

    // Completed level's death record & all historical/cumulative stats remain intact
    val ch02Record = afterCh02.challengeRecords["ch_02"]
    assertNotNull("ch_02 completion record must be persisted", ch02Record)
    assertTrue(ch02Record!!.completed)
    assertEquals("ch_02 death record must reflect the 2 deaths in the completed attempt", 2, ch02Record.leastDeaths)
    assertEquals(ch01Record, afterCh02.challengeRecords["ch_01"])
    assertEquals(45_000L, afterCh02.cumulativeRunTimerMs)
    assertEquals(9, afterCh02.cumulativeDeaths)
    assertEquals(1_800, afterCh02.cumulativeScore)
    assertEquals(120_000L, afterCh02.bestRunTimeMs)
    assertEquals(5_000, afterCh02.bestRunScore)
    assertEquals(4, afterCh02.bestRunLeastDeaths)

    // Main Menu resume launches ch_03 with 0 carried-over deaths
    vm.returnToMainMenu()
    vm.startOrContinueContinuousRun()
    assertEquals(AppScreen.GAMEPLAY, vm.currentScreen.value)
    assertEquals("ch_03", vm.gameEngine?.activeChallengeId)
    assertEquals("Main Menu resume on ch_03 must start with 0 deaths", 0, vm.gameEngine?.deathCount)

    // Cold restart preserves ch_03 with 0 deaths and historical records
    val restartedVm = GameStateViewModel(app)
    assertEquals("ch_03", restartedVm.activeCampaignChallengeId.value)
    restartedVm.startOrContinueContinuousRun()
    assertEquals("ch_03", restartedVm.gameEngine?.activeChallengeId)
    assertEquals("Cold restart resume on ch_03 must start with 0 deaths", 0, restartedVm.gameEngine?.deathCount)

    // Replaying an earlier level (ch_01) while ch_03 has 3 active deaths must NOT clear ch_03's deaths
    repo.saveContinuousRunState(
        repo.loadContinuousRunState().copy(currentChallengeDeaths = 3, isRunInForeground = false),
        syncCommit = true
    )
    assertTrue(restartedVm.startCampaignLevel("ch_01", enforceUnlock = true))
    val replayEngine = restartedVm.gameEngine!!
    val reloc1 = replayEngine.trollTraps.first { it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
    replayEngine.readWorldStateLocked {
      replayEngine.player.x = reloc1.triggerMinX + 6f
      replayEngine.player.y = 13f * t - replayEngine.player.collisionHeight
      replayEngine.player.isGrounded = true
    }
    replayEngine.update()
    replayEngine.readWorldStateLocked {
      val gate = replayEngine.tiles.first { it.type == TileType.SUN_GATE }
      replayEngine.player.x = gate.x + 24f
      replayEngine.player.y = gate.y + 40f
      replayEngine.player.isGrounded = true
    }
    replayEngine.update()
    assertTrue(replayEngine.isVictorious)
    val afterReplay = repo.loadContinuousRunState()
    assertEquals("ch_03", afterReplay.activeChallengeId)
    assertEquals("Replaying earlier ch_01 must not reset active ch_03 deaths", 3, afterReplay.currentChallengeDeaths)
  }

  @Test
  fun test04_deathAnimationDurationsPreserveStandard167msSignatureChoreographiesAndInstantPit() {
    // 1. Established standard ~167ms retry behavior (10 frames at 60 Hz)
    assertEquals(10, ChaosGameEngine.DEFAULT_DEATH_ANIM_FRAMES)
    val standardEngine = newEngineFor("ch_01")
    standardEngine.startDeathSequence("WATCH YOUR TOES!", "standard_spike")
    assertTrue(standardEngine.isDying)
    assertEquals(10, standardEngine.deathAnimFrames)
    var frames = 0
    while (standardEngine.isDying && frames < 20) {
      standardEngine.update()
      frames++
    }
    assertEquals("Standard death retry must complete in exactly 10 frames (~167ms)", 10, frames)
    assertEquals(1, standardEngine.deathCount)

    // 2. Off-screen pit death performs synchronous 0-extra-frame respawn (player already fell off-screen)
    val pitEngine = newEngineFor("ch_01")
    pitEngine.readWorldStateLocked {
      pitEngine.player.x = 13.0f * t
      pitEngine.player.y = pitEngine.level.pitKillY + 12f
      pitEngine.player.vy = 10f
      pitEngine.player.isGrounded = false
    }
    pitEngine.update()
    assertFalse("Off-screen pit fall must respawn immediately without dead off-screen delay", pitEngine.isDying)
    assertEquals(1, pitEngine.deathCount)
    assertEquals(pitEngine.level.spawnX, pitEngine.player.x, 1f)

    // 3. Signature slapstick choreographies preserve visual identity & stay responsive (<= 26 frames / ~433ms)
    // 3a. Level 4 PANCAKE_PRESS direct crush -> 24 frames (400ms)
    val pancakeEngine = newEngineFor("ch_04")
    val coin3 = pancakeEngine.coins.first { it.id == 3 }
    pancakeEngine.readWorldStateLocked {
      pancakeEngine.player.x = coin3.x - pancakeEngine.player.collisionWidth * 0.5f
      pancakeEngine.player.y = coin3.y - pancakeEngine.player.collisionHeight * 0.5f
    }
    pancakeEngine.update()
    pancakeEngine.readWorldStateLocked {
      pancakeEngine.player.x = 40.1f * t
      pancakeEngine.player.y = 12.5f * t - pancakeEngine.player.collisionHeight
      pancakeEngine.player.isGrounded = true
    }
    var ticks = 0
    while (!pancakeEngine.isDying && ticks < 50) {
      pancakeEngine.update()
      ticks++
    }
    assertTrue(pancakeEngine.isDying)
    assertEquals(DeathChoreographyType.PANCAKE_SQUASH, pancakeEngine.activeDeathChoreography)
    assertEquals(24, pancakeEngine.deathAnimFrames)
    var pancakeFrames = 0
    while (pancakeEngine.isDying && pancakeFrames < 40) {
      pancakeEngine.update()
      pancakeFrames++
    }
    assertEquals("PANCAKE_PRESS squash must finish cleanly in 24 frames (~400ms)", 24, pancakeFrames)

    // 3b. PANCAKE_PRESS upward head-bump collision -> aligned to 24 frames (consistent with direct crush)
    val headBumpPress = TrollTrap(
        id = 77,
        type = TrollTrapType.PANCAKE_PRESS,
        triggerType = TrapTriggerType.ON_PROXIMITY_X,
        initialX = 8f * t,
        initialY = 7f * t,
        width = 54f,
        height = 54f,
        triggerMinX = 6f * t,
        triggerMaxX = 11f * t,
        triggerMinY = 6f * t,
        triggerMaxY = 13.5f * t,
        targetX = 8f * t,
        targetY = 13f * t - 54f,
        telegraphDurationFrames = 0,
        moveSpeed = 12f,
        killsPlayer = true
    )
    val base = World1Levels.createLevel(1)
    val headBumpEngine = ChaosGameEngine(base.copy(trollTraps = listOf(headBumpPress)), ProceduralAudioEngine())
    val livePress = headBumpEngine.trollTraps.first()
    // Activate press so it is actively moving downward, then jump upward into its bottom face
    livePress.state = TrollTrapState.ACTIVE
    livePress.y = 10f * t
    livePress.vy = 6f
    livePress.gustSign = 1f
    headBumpEngine.readWorldStateLocked {
      headBumpEngine.player.x = 8f * t + 8f
      headBumpEngine.player.y = livePress.y + livePress.height + 2f
      headBumpEngine.player.prevY = livePress.y + livePress.height + 6f
      headBumpEngine.player.vy = -12f
      headBumpEngine.player.isGrounded = false
    }
    headBumpEngine.update()
    assertTrue("Jumping into falling PANCAKE_PRESS underside must trigger PANCAKE_SQUASH", headBumpEngine.isDying)
    assertEquals(DeathChoreographyType.PANCAKE_SQUASH, headBumpEngine.activeDeathChoreography)
    assertEquals("Upward head-bump PANCAKE_PRESS duration must match direct crush (24 frames)", 24, headBumpEngine.deathAnimFrames)

    // 3c. Level 2 HUNGRY_FLOOR_SWALLOW -> 26 frames (~433ms)
    val hungryEngine = newEngineFor("ch_02")
    hungryEngine.readWorldStateLocked {
      hungryEngine.player.x = 30.8f * t
      hungryEngine.player.y = 13f * t - hungryEngine.player.collisionHeight
      hungryEngine.player.isGrounded = true
    }
    ticks = 0
    while (!hungryEngine.isDying && ticks < 45) {
      hungryEngine.update()
      ticks++
    }
    assertTrue(hungryEngine.isDying)
    assertEquals(DeathChoreographyType.HUNGRY_FLOOR_SWALLOW, hungryEngine.activeDeathChoreography)
    assertEquals(26, hungryEngine.deathAnimFrames)
    var hungryFrames = 0
    while (hungryEngine.isDying && hungryFrames < 40) {
      hungryEngine.update()
      hungryFrames++
    }
    assertEquals(26, hungryFrames)
  }

  @Test
  fun test05_qaAuditCoordinatorSyncAfterSingleStageAndTelegraphedExitGuard() {
    // 1. In-memory ContinuousRunCoordinator must stay in sync after SINGLE_STAGE frontier advance
    // so an immediate in-session REPLAY never reverts activeCampaignChallengeId or currentChallengeDeaths.
    val repo = SaveRepository(app)
    val ch02 = ChallengeCatalog.findById("ch_02")!!
    repo.saveContinuousRunState(
        ContinuousRunPersistedState(
            schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
            isRunActive = true,
            isRunInForeground = false,
            isRunCompleted = false,
            activeChallengeId = ch02.challengeId,
            activeChallengeSeed = ch02.challengeSeed,
            activeConfigVersion = ch02.configVersion,
            activeAdaptiveTier = AdaptiveTier.STANDARD,
            currentChallengeDeaths = 4,
            completedChallengeIds = setOf("ch_01"),
            challengeRecords = mapOf(
                "ch_01" to ChallengeRecord("ch_01", true, 12_000L, 900, 3, 0)
            ),
            cumulativeRunTimerMs = 20_000L,
            cumulativeDeaths = 4,
            cumulativeScore = 900,
            bestRunTimeMs = 0L,
            bestRunScore = 0,
            bestRunLeastDeaths = -1
        ),
        syncCommit = true
    )
    val vm = GameStateViewModel(app)
    assertTrue(vm.startCampaignLevel("ch_02", enforceUnlock = true))
    val ch02Engine = vm.gameEngine!!
    val reloc2 = ch02Engine.trollTraps.first { it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
    ch02Engine.readWorldStateLocked {
      ch02Engine.player.x = reloc2.triggerMinX + 6f
      ch02Engine.player.y = 13f * t - ch02Engine.player.collisionHeight
      ch02Engine.player.isGrounded = true
    }
    ch02Engine.update()
    ch02Engine.readWorldStateLocked {
      val gate = ch02Engine.tiles.first { it.type == TileType.SUN_GATE }
      ch02Engine.player.x = gate.x + 24f
      ch02Engine.player.y = gate.y + 40f
      ch02Engine.player.isGrounded = true
    }
    ch02Engine.update()
    assertTrue(ch02Engine.isVictorious)

    // Verify in-memory coordinator synced immediately (not stale ch_02 / 4 deaths)
    assertEquals("ch_03", vm.continuousCoordinator.activeChallengeId)
    assertEquals(0, vm.continuousCoordinator.currentChallengeDeaths)
    assertTrue(vm.continuousCoordinator.completedChallengeIds.contains("ch_02"))

    // Immediate in-session REPLAY of ch_01 must not revert UI/coordinator frontier back to ch_02
    vm.replayCompletedChallenge("ch_01")
    val replayEngine = vm.gameEngine!!
    val reloc1 = replayEngine.trollTraps.first { it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
    replayEngine.readWorldStateLocked {
      replayEngine.player.x = reloc1.triggerMinX + 6f
      replayEngine.player.y = 13f * t - replayEngine.player.collisionHeight
      replayEngine.player.isGrounded = true
    }
    replayEngine.update()
    replayEngine.readWorldStateLocked {
      val gate = replayEngine.tiles.first { it.type == TileType.SUN_GATE }
      replayEngine.player.x = gate.x + 24f
      replayEngine.player.y = gate.y + 40f
      replayEngine.player.isGrounded = true
    }
    replayEngine.update()
    assertTrue(replayEngine.isVictorious)
    assertEquals("ch_03", vm.activeCampaignChallengeId.value)
    assertEquals(0, vm.continuousCoordinator.currentChallengeDeaths)

    // 2. A telegraphed RELOCATING_EXIT_DOOR must count down and relocate even if player stays on SUN_GATE
    val telegraphedReloc = TrollTrap(
        id = 88,
        type = TrollTrapType.RELOCATING_EXIT_DOOR,
        triggerType = TrapTriggerType.ON_APPROACH_EXIT,
        initialX = 10f * t,
        initialY = 10f * t,
        width = 2f * t,
        height = 3f * t,
        triggerMinX = 9.5f * t,
        triggerMaxX = 12f * t,
        triggerMinY = 11.5f * t,
        triggerMaxY = 13.5f * t,
        telegraphDurationFrames = 4,
        linkedDoorTargetX = 18f * t,
        linkedDoorTargetY = 10f * t,
        killsPlayer = false
    )
    val baseLevel = World1Levels.createLevel(1)
    val customLevel = baseLevel.copy(
        tiles = baseLevel.tiles.map {
          if (it.type == TileType.SUN_GATE) it.copy(x = 10f * t, y = 10f * t) else it
        },
        exitX = 10f * t,
        exitY = 10f * t,
        trollTraps = listOf(telegraphedReloc)
    )
    val engine = ChaosGameEngine(customLevel, ProceduralAudioEngine())
    val liveTrap = engine.trollTraps.first()
    liveTrap.lockedTelegraphDurationFrames = 4
    for (frame in 0 until 8) {
      engine.readWorldStateLocked {
        engine.player.x = 10f * t + 24f
        engine.player.y = 10f * t + 1f - engine.player.collisionHeight
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.isGrounded = false
      }
      engine.update()
      assertFalse("Must never award victory before telegraphed exit relocation finishes (frame=$frame)", engine.isVictorious)
      if (liveTrap.hasRelocated) break
    }
    assertTrue("Telegraphed RELOCATING_EXIT_DOOR must finish counting down and relocate without timer reset loop", liveTrap.hasRelocated)
    assertEquals(18f * t, engine.currentExitX, 1f)
  }
}
