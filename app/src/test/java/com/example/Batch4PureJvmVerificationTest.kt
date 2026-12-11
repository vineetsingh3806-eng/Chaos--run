package com.example

import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ExpertChallenges13To16
import com.example.data.MasteryCatalog
import com.example.data.MasteryObjectiveKind
import com.example.data.PlayableCharacter
import com.example.data.TileType
import com.example.data.TrapTriggerType
import com.example.data.TrollTrapState
import com.example.data.TrollTrapType
import com.example.data.VeryDifficultChallenges17To20
import com.example.data.World1Levels
import com.example.engine.ChallengeCompletionOutcome
import com.example.engine.ChaosGameEngine
import com.example.engine.ContinuousRunCoordinator
import com.example.engine.TrapFairnessPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM verification suite for Batch 4 (ch_16..ch_20) real-controller playthroughs,
 * trap trigger chains, ch_17 Clockwork Rune Beam #9 fairness, double-jump & checkpoint
 * rollback semantics, and ContinuousRunCoordinator sequential advancement.
 */
class Batch4PureJvmVerificationTest {

  private fun newEngineFor(
      challengeId: String,
      tier: AdaptiveTier = AdaptiveTier.STANDARD
  ): ChaosGameEngine {
    val locked = ChallengeCatalog.createLockedConfig(challengeId, tier)!!
    return ChaosGameEngine(
        level = locked.levelDefinition,
        audioEngine = ProceduralAudioEngine(),
        lockedChallengeConfig = locked
    )
  }

  private fun stepInputs(
      engine: ChaosGameEngine,
      frames: Int,
      left: Boolean = false,
      right: Boolean = false,
      jump: Boolean = false,
      allowDeath: Boolean = false
  ) {
    val t = World1Levels.TILE_SIZE
    val startX = engine.player.x / t
    val startY = engine.player.y / t
    val startGrounded = engine.player.isGrounded
    val startDeaths = engine.deathCount
    engine.inputLeft = left
    engine.inputRight = right
    engine.inputJump = jump
    repeat(frames) { idx ->
      engine.update()
      if (!allowDeath && (engine.isDying || engine.deathCount > startDeaths)) {
        assertFalse(
            "${engine.activeChallengeId} died during stepInputs frame $idx " +
                "(started x=${startX}T, y=${startY}T, grounded=$startGrounded) " +
                "at x=${engine.player.x / t}T, y=${engine.player.y / t}T, trapId=${engine.activeDeathTrapId}, cause=${engine.lastDeathCauseKey}",
            true
        )
      }
      if (engine.isVictorious) {
        engine.inputLeft = false
        engine.inputRight = false
        engine.inputJump = false
        return
      }
    }
    engine.inputLeft = false
    engine.inputRight = false
    engine.inputJump = false
  }

  private fun runUntilX(
      engine: ChaosGameEngine,
      targetX: Float,
      jump: Boolean = false,
      maxFrames: Int = 260
  ) {
    val t = World1Levels.TILE_SIZE
    var frames = 0
    while (engine.player.x < targetX && !engine.isVictorious && frames < maxFrames) {
      stepInputs(engine, frames = 1, right = true, jump = jump)
      frames++
    }
    assertTrue(
        "${engine.activeChallengeId} timed out running toward ${targetX / t}T (at x=${engine.player.x / t}T, y=${engine.player.y / t}T)",
        engine.player.x >= targetX || engine.isVictorious
    )
  }

  private fun waitUntilGrounded(engine: ChaosGameEngine, right: Boolean = false, maxFrames: Int = 160) {
    val t = World1Levels.TILE_SIZE
    var frames = 0
    while (!engine.player.isGrounded && !engine.isVictorious && frames < maxFrames) {
      stepInputs(engine, frames = 1, right = right, jump = false)
      frames++
    }
    assertTrue(
        "${engine.activeChallengeId} never landed cleanly (x=${engine.player.x / t}T, y=${engine.player.y / t}T)",
        engine.player.isGrounded || engine.isVictorious
    )
  }

  private fun waitUntil(
      engine: ChaosGameEngine,
      maxFrames: Int = 240,
      description: () -> String,
      predicate: () -> Boolean
  ) {
    var frames = 0
    while (!predicate() && frames < maxFrames) {
      stepInputs(engine, frames = 1)
      frames++
    }
    assertTrue("${engine.activeChallengeId} timed out waiting for: ${description()}", predicate())
  }

  @Test
  fun batch4_01_levels16To20RealControllerZeroDeathPlaythroughs() {
    val t = World1Levels.TILE_SIZE

    // 0. Idle spawn-safety across ch_16..ch_20
    for (levelId in 16..20) {
      val cid = "ch_%02d".format(levelId)
      val e = newEngineFor(cid)
      repeat(18) { e.update() }
      assertTrue("$cid spawn must land cleanly", e.player.isGrounded)
      assertEquals("$cid idle at spawn must not trigger spawn kill", 0, e.deathCount)
    }

    // 1. ch_16 ("Beam & Gale") zero-death + 0-coin real-controller clear
    val e16 = newEngineFor("ch_16")
    runUntilX(e16, 4.1f * t)
    val beam16 = e16.trollTraps.first { it.id == 1 }
    if (beam16.state != TrollTrapState.ARMED) {
      waitUntil(e16, description = { "ch_16 Beam #1 returns to ARMED" }) { beam16.state == TrollTrapState.ARMED }
    } else {
      waitUntil(e16, description = { "ch_16 Beam #1 fresh ARMED window" }) {
        beam16.state == TrollTrapState.ARMED && beam16.stateTimerFrames < 20
      }
    }
    runUntilX(e16, 14.3f * t)
    runUntilX(e16, 19.1f * t)
    stepInputs(e16, frames = 16, right = true, jump = true)
    waitUntilGrounded(e16, right = true)
    runUntilX(e16, 22.4f * t)
    stepInputs(e16, frames = 14, right = true, jump = true)
    waitUntilGrounded(e16, right = false)
    runUntilX(e16, 27.0f * t)
    assertTrue("ch_16 Checkpoint Bell must activate", e16.hasCheckpointActivated)

    runUntilX(e16, 30.8f * t)
    val saw16 = e16.trollTraps.first { it.id == 4 }
    assertEquals(TrollTrapState.ACTIVE, saw16.state)
    waitUntil(e16, maxFrames = 140, description = { "ch_16 Saw #4 finishes fakeout reverse and clears right" }) {
      saw16.activationCount >= 2 && saw16.x >= 35.5f * t && saw16.gustSign > 0f
    }
    runUntilX(e16, 33.0f * t)
    stepInputs(e16, frames = 10, right = false, jump = true)
    stepInputs(e16, frames = 2, right = false, jump = false)
    stepInputs(e16, frames = 12, right = true, jump = true)
    waitUntilGrounded(e16, right = true)
    assertTrue("ch_16 Wind-Bypass Perch must support standing above Saw #4 & Hatch #5", e16.player.y < 9.5f * t)
    waitUntil(e16, description = { "ch_16 Saw #4 clears landing zone" }) {
      saw16.x < 35.0f * t || saw16.x > 37.5f * t || saw16.state == TrollTrapState.RETIRED
    }
    runUntilX(e16, 39.2f * t)
    waitUntilGrounded(e16, right = true)
    stepInputs(e16, frames = 14, right = true, jump = true)
    waitUntilGrounded(e16, right = true)
    val laser16 = e16.trollTraps.first { it.id == 8 }
    stepInputs(e16, frames = 10, right = true, jump = true)
    stepInputs(e16, frames = 2, right = true, jump = false)
    stepInputs(e16, frames = 8, right = true, jump = true)
    waitUntilGrounded(e16, right = false)
    if (laser16.state == TrollTrapState.ACTIVE && e16.player.x < 46.6f * t) {
      waitUntil(e16, description = { "ch_16 Final Laser #8 retires" }) { laser16.state == TrollTrapState.RETIRED }
    }
    if (!e16.isVictorious) runUntilX(e16, 47.4f * t)
    assertEquals(0, e16.deathCount)
    assertEquals(0, e16.coins.count { it.isCollected })
    assertTrue("ch_16 real-controller run must reach Sun Gate", e16.isVictorious)

    // 2. ch_17 ("Clockwork Ambush") zero-death real-controller clear
    val e17 = newEngineFor("ch_17")
    runUntilX(e17, 5.1f * t)
    stepInputs(e17, frames = 14, right = true, jump = true)
    waitUntilGrounded(e17, right = true)
    runUntilX(e17, 11.4f * t)
    stepInputs(e17, frames = 14, right = true, jump = true)
    stepInputs(e17, frames = 2, right = true, jump = false)
    stepInputs(e17, frames = 8, right = true, jump = true)
    waitUntilGrounded(e17, right = false)
    assertTrue("ch_17 Pincer Overpass should sit above Pincer jaws", e17.player.y < 10.6f * t)
    runUntilX(e17, 16.3f * t)
    waitUntilGrounded(e17, right = false)
    val aftershock17 = e17.trollTraps.first { it.id == 3 }
    if (aftershock17.state != TrollTrapState.ARMED) {
      waitUntil(e17, description = { "ch_17 Aftershock #3 clears" }) { aftershock17.state == TrollTrapState.RETIRED }
    }
    runUntilX(e17, 20.6f * t)
    stepInputs(e17, frames = 16, right = true, jump = true)
    waitUntilGrounded(e17, right = false)
    runUntilX(e17, 22.8f * t)
    stepInputs(e17, frames = 15, right = true, jump = true)
    waitUntilGrounded(e17, right = false)
    runUntilX(e17, 27.0f * t)
    assertTrue("ch_17 Checkpoint Bell must activate", e17.hasCheckpointActivated)

    runUntilX(e17, 34.0f * t)
    val vBeam17 = e17.trollTraps.first { it.id == 9 }
    waitUntil(e17, description = { "ch_17 Vertical Beam #9 is safely ARMED" }) {
      vBeam17.state == TrollTrapState.ARMED && vBeam17.stateTimerFrames < 28
    }
    runUntilX(e17, 36.0f * t)
    stepInputs(e17, frames = 16, right = true, jump = true)
    waitUntilGrounded(e17, right = true)
    runUntilX(e17, 49.0f * t, maxFrames = 300)
    assertEquals(0, e17.deathCount)
    assertTrue("ch_17 real-controller run must reach Sun Gate", e17.isVictorious)

    // 3. ch_18 ("Skyward Mirage") zero-death real-controller clear
    val e18 = newEngineFor("ch_18")
    runUntilX(e18, 4.2f * t)
    waitUntil(e18, maxFrames = 90, description = { "ch_18 Launch Pad #1 launches player upward" }) {
      stepInputs(e18, frames = 1, right = true, jump = false)
      e18.player.vy < -14f
    }
    stepInputs(e18, frames = 22, right = true, jump = false)
    waitUntilGrounded(e18, right = false)
    assertTrue("ch_18 Launch Pad #1 must deliver onto Sky Island", e18.player.y < 10.2f * t && e18.player.x >= 7.5f * t)
    runUntilX(e18, 10.3f * t)
    stepInputs(e18, frames = 16, right = true, jump = true)
    waitUntilGrounded(e18, right = false)
    val evasive18 = e18.trollTraps.first { it.id == 3 }
    waitUntil(e18, description = { "ch_18 Evasive Platform #3 reaches targetX" }) {
      evasive18.x >= 14.6f * t
    }
    runUntilX(e18, 16.8f * t)
    stepInputs(e18, frames = 18, right = true, jump = true)
    waitUntilGrounded(e18, right = true)
    runUntilX(e18, 25.0f * t)
    assertTrue("ch_18 Checkpoint Bell must activate", e18.hasCheckpointActivated)

    runUntilX(e18, 26.8f * t)
    val yoyo18 = e18.trollTraps.first { it.id == 4 }
    waitUntil(e18, description = { "ch_18 Yo-Yo #4 within low hop height" }) { yoyo18.y >= 11.4f * t }
    stepInputs(e18, frames = 14, right = true, jump = true)
    waitUntilGrounded(e18, right = false)
    waitUntil(e18, description = { "ch_18 Yo-Yo #4 rises toward upper sky ledge" }) { yoyo18.y <= 9.8f * t }
    stepInputs(e18, frames = 14, right = true, jump = true)
    waitUntilGrounded(e18, right = true)
    runUntilX(e18, 34.4f * t)
    stepInputs(e18, frames = 10, right = true, jump = true)
    waitUntilGrounded(e18, right = true)
    runUntilX(e18, 40.5f * t)
    assertFalse("ch_18 Mirage #9 must not kill", e18.isDying)
    stepInputs(e18, frames = 12, right = true, jump = true)
    stepInputs(e18, frames = 2, right = true, jump = false)
    stepInputs(e18, frames = 6, right = true, jump = true)
    waitUntilGrounded(e18, right = false)
    runUntilX(e18, 50.0f * t, maxFrames = 260)
    assertEquals(0, e18.deathCount)
    assertTrue("ch_18 real-controller run must catch Fleeing Gate #6 cleanly", e18.isVictorious)

    // 4. ch_19 ("Curse of the Totem") zero-death real-controller clear
    val e19 = newEngineFor("ch_19")
    runUntilX(e19, 4.4f * t)
    waitUntil(e19, maxFrames = 170, description = { "ch_19 Mirror Totem #1 curse expires" }) {
      e19.mirrorCurseFrames == 0 && e19.trollTraps.first { it.id == 1 }.state == TrollTrapState.RETIRED
    }
    runUntilX(e19, 16.5f * t)
    stepInputs(e19, frames = 16, right = true, jump = true)
    waitUntilGrounded(e19, right = true)
    runUntilX(e19, 19.7f * t)
    stepInputs(e19, frames = 16, right = true, jump = true)
    waitUntilGrounded(e19, right = false)
    runUntilX(e19, 22.3f * t)
    stepInputs(e19, frames = 14, right = true, jump = true)
    waitUntilGrounded(e19, right = false)
    runUntilX(e19, 26.0f * t)
    assertTrue("ch_19 Checkpoint Bell must activate", e19.hasCheckpointActivated)

    var approachTotemFrames = 0
    while (e19.mirrorCurseFrames == 0 && approachTotemFrames < 120) {
      stepInputs(e19, frames = 1, right = true, jump = false)
      approachTotemFrames++
    }
    assertTrue("ch_19 Mirror Totem #4 must activate cleanly", e19.mirrorCurseFrames > 0)
    waitUntil(e19, maxFrames = 170, description = { "ch_19 Mirror Totem #4 curse expires" }) {
      e19.mirrorCurseFrames == 0 && e19.trollTraps.first { it.id == 4 }.state == TrollTrapState.RETIRED
    }
    runUntilX(e19, 32.6f * t)
    val lowBeam19 = e19.trollTraps.first { it.id == 5 }
    waitUntil(e19, description = { "ch_19 Low Beam #5 fresh ARMED window" }) {
      lowBeam19.state == TrollTrapState.ARMED && lowBeam19.stateTimerFrames < 10
    }
    runUntilX(e19, 41.3f * t)
    stepInputs(e19, frames = 14, right = true, jump = true)
    stepInputs(e19, frames = 2, right = true, jump = false)
    stepInputs(e19, frames = 8, right = true, jump = true)
    waitUntilGrounded(e19, right = true)
    runUntilX(e19, 49.5f * t)
    assertEquals(0, e19.deathCount)
    assertTrue("ch_19 real-controller run must reach Sun Gate", e19.isVictorious)

    // 5. ch_20 ("Domino Cavern") zero-death + 0-coin real-controller clear
    val e20 = newEngineFor("ch_20")
    runUntilX(e20, 5.4f * t)
    stepInputs(e20, frames = 16, right = true, jump = true)
    waitUntilGrounded(e20, right = true)
    assertTrue("ch_20 Upper Arch must lift Aarav cleanly over Coin #1", e20.player.y < 10.6f * t)
    assertFalse("ch_20 Coin #1 must remain uncollected via Upper Arch", e20.coins.first { it.id == 1 }.isCollected)
    runUntilX(e20, 10.4f * t)
    stepInputs(e20, frames = 14, right = true, jump = true)
    waitUntilGrounded(e20, right = true)
    runUntilX(e20, 16.6f * t)
    waitUntilGrounded(e20, right = false)
    runUntilX(e20, 19.0f * t)
    stepInputs(e20, frames = 14, right = true, jump = true)
    waitUntilGrounded(e20, right = false)
    runUntilX(e20, 23.0f * t)
    stepInputs(e20, frames = 14, right = true, jump = true)
    waitUntilGrounded(e20, right = false)
    runUntilX(e20, 27.0f * t)
    assertTrue("ch_20 Checkpoint Bell must activate", e20.hasCheckpointActivated)

    // Cross Split Bridge #4 -> hop onto Floating Island 38.0..40.4T -> Finale Deck 43..53T
    runUntilX(e20, 35.0f * t)
    stepInputs(e20, frames = 13, right = true, jump = true)
    waitUntilGrounded(e20, right = true)
    runUntilX(e20, 39.8f * t)
    stepInputs(e20, frames = 16, right = true, jump = true)
    waitUntilGrounded(e20, right = true)
    runUntilX(e20, 47.0f * t)
    assertEquals(50.8f * t, e20.currentExitX, 2f)
    stepInputs(e20, frames = 18, right = true, jump = true)
    waitUntilGrounded(e20, right = true)
    if (!e20.isVictorious) runUntilX(e20, 51.5f * t, maxFrames = 90)
    assertEquals(0, e20.deathCount)
    assertEquals(
        "ch_20 Ascetic Path (NO_COINS) should allow 0-coin real clear; collected=${e20.coins.filter { it.isCollected }.map { it.id }}",
        0,
        e20.coins.count { it.isCollected }
    )
    assertTrue("ch_20 real-controller run must reach relocated Sun Gate", e20.isVictorious)
  }

  @Test
  fun batch4_02_ch17BeamGeometryFairnessAndTriggerChains16To20() {
    val t = World1Levels.TILE_SIZE

    // Verify ch_17 Clockwork Rune Beam #9 geometry, floor flush alignment, telegraph safety, and active lethality
    val e17 = newEngineFor("ch_17")
    val vBeam9 = e17.trollTraps.first { it.id == 9 && it.type == TrollTrapType.TELEGRAPHED_RUNE_BEAM }
    assertTrue("ch_17 Beam #9 height must remain < 2.8T fairness ceiling", vBeam9.height < 2.8f * t)
    assertEquals("ch_17 Beam #9 bottom must sit flush on floor 13T", 13f * t, vBeam9.initialY + vBeam9.height, 0.5f)
    assertEquals(14, vBeam9.telegraphDurationFrames)

    var sawTelegraph = false
    var sawActive = false
    repeat(vBeam9.cycleFrames + 8) {
      e17.readWorldStateLocked { e17.player.x = 2f * t; e17.player.y = 11f * t }
      e17.update()
      if (vBeam9.state == TrollTrapState.TELEGRAPH) sawTelegraph = true
      if (vBeam9.state == TrollTrapState.ACTIVE) sawActive = true
    }
    assertTrue(sawTelegraph && sawActive)

    // Verify grounded player standing inside ACTIVE ch_17 Beam #9 is killed cleanly
    while (vBeam9.state != TrollTrapState.ACTIVE) {
      e17.readWorldStateLocked { e17.player.x = 2f * t; e17.player.y = 11f * t }
      e17.update()
    }
    e17.readWorldStateLocked {
      e17.player.x = vBeam9.x
      e17.player.y = 13f * t - e17.player.collisionHeight
      e17.player.isGrounded = true
    }
    e17.update()
    assertTrue("Active ch_17 Beam #9 must kill grounded runner", e17.isDying)

    // Verify ch_20 Domino Chains A, B, and C
    val e20 = newEngineFor("ch_20")
    val coin1 = e20.coins.first { it.id == 1 }
    e20.readWorldStateLocked {
      e20.player.x = coin1.x - e20.player.collisionWidth * 0.5f
      e20.player.y = coin1.y - e20.player.collisionHeight * 0.5f
    }
    e20.update()
    repeat(40) {
      e20.readWorldStateLocked { e20.player.x = 2f * t; e20.player.y = 11f * t }
      e20.update()
    }
    assertTrue(listOf(1, 2, 3).all { id -> e20.trollTraps.first { it.id == id }.state != TrollTrapState.ARMED })

    val reloc9 = e20.trollTraps.first { it.id == 9 && it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
    val spike10 = e20.trollTraps.first { it.id == 10 && it.type == TrollTrapType.SURPRISE_SPIKE_POP }
    e20.readWorldStateLocked {
      e20.player.x = 47.4f * t
      e20.player.y = 13f * t - e20.player.collisionHeight
      e20.player.isGrounded = true
    }
    e20.update()
    assertTrue(reloc9.hasRelocated)
    assertEquals(50.8f * t, e20.currentExitX, 1f)
    repeat(spike10.chainDelayFrames + 3) {
      e20.readWorldStateLocked { e20.player.x = 2f * t; e20.player.y = 11f * t }
      e20.update()
    }
    assertEquals(TrollTrapState.ACTIVE, spike10.state)
  }

  @Test
  fun batch4_03_checkpointRollbackFullRetryCoordinatorAndCatalogFairness() {
    val t = World1Levels.TILE_SIZE

    for (levelId in 16..20) {
      val cid = "ch_%02d".format(levelId)
      val engine = newEngineFor(cid)
      val bell = engine.tiles.first { it.type == TileType.CHECKPOINT_BELL }

      val coin1 = engine.coins.first { it.id == 1 }
      engine.readWorldStateLocked {
        engine.player.x = coin1.x - engine.player.collisionWidth * 0.5f
        engine.player.y = coin1.y - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      assertTrue(coin1.isCollected)

      engine.readWorldStateLocked {
        engine.player.x = bell.x + 8f
        engine.player.y = bell.y + bell.height - engine.player.collisionHeight
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.isGrounded = true
      }
      engine.update()
      assertTrue(engine.hasCheckpointActivated)
      val cpX = engine.checkpointSnapshot!!.playerX

      val coin5 = engine.coins.first { it.id == 5 }
      engine.readWorldStateLocked {
        engine.player.x = coin5.x - engine.player.collisionWidth * 0.5f
        engine.player.y = coin5.y - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      assertTrue(coin5.isCollected)

      val postTrap = engine.trollTraps.last { it.x >= bell.x && it.triggerType != TrapTriggerType.ON_TIMER_CYCLE }
      postTrap.state = TrollTrapState.RETIRED

      engine.startDeathSequence("OUCH!", "batch4_pure_jvm_rollback_$cid")
      repeat(ChaosGameEngine.DEFAULT_DEATH_ANIM_FRAMES + 2) {
        if (engine.isDying) engine.update()
      }
      assertFalse(engine.isDying)
      assertEquals(1, engine.deathCount)
      assertEquals(cpX, engine.player.x, 4f)
      assertTrue(coin1.isCollected)
      assertFalse(coin5.isCollected)
      assertEquals(TrollTrapState.ARMED, postTrap.state)

      engine.resetCurrentChallenge()
      assertFalse(engine.hasCheckpointActivated)
      assertEquals(engine.level.spawnX, engine.player.x, 1f)
      assertTrue(engine.coins.none { it.isCollected })
      assertTrue(engine.trollTraps.all {
        it.state == TrollTrapState.ARMED && !it.hasRelocated && it.activationCount == 0
      })
    }

    // Sequential coordinator advancement ch_16 -> ch_21
    val coordinator = ContinuousRunCoordinator()
    coordinator.startNewRun()
    for (idx in 1..20) {
      val cid = "ch_%02d".format(idx)
      assertEquals(cid, coordinator.activeChallengeId)
      val outcome = coordinator.onChallengeCompleted(
          challengeId = cid,
          attemptToken = coordinator.currentAttemptToken,
          timeMs = 11_000L,
          score = 920,
          coinsCollected = 3,
          totalCoins = 5,
          parTimeSeconds = 25,
          isTrollLevel = true,
          challengeDeaths = 0
      )
      assertTrue(outcome is ChallengeCompletionOutcome.NextChallenge)
    }
    assertEquals("ch_21", coordinator.activeChallengeId)

    // Catalog, titles, mastery objectives, and 800 fairness checks
    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals(4, PlayableCharacter.entries.size)
    assertEquals("Beam & Gale", ExpertChallenges13To16.buildChallenge16().title)
    assertEquals("Clockwork Ambush", VeryDifficultChallenges17To20.buildChallenge17().title)
    assertEquals("Skyward Mirage", VeryDifficultChallenges17To20.buildChallenge18().title)
    assertEquals("Curse of the Totem", VeryDifficultChallenges17To20.buildChallenge19().title)
    assertEquals("Domino Cavern", VeryDifficultChallenges17To20.buildChallenge20().title)
    assertEquals(MasteryObjectiveKind.NO_COINS, MasteryCatalog.specFor("ch_16")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_CHECKPOINT, MasteryCatalog.specFor("ch_17")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.MIN_SCORE, MasteryCatalog.specFor("ch_18")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_CHECKPOINT, MasteryCatalog.specFor("ch_19")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_COINS, MasteryCatalog.specFor("ch_20")!!.objectives[2].kind)

    for (entry in ChallengeCatalog.entries) {
      for (tier in AdaptiveTier.entries) {
        val failures = TrapFairnessPolicy.validateChallengeTraps(entry, tier).filterNot { it.isFair }
        assertTrue(
            "${entry.challengeId} @ $tier failed TrapFairnessPolicy: ${failures.joinToString { "#${it.trapId}:${it.reason}" }}",
            failures.isEmpty()
        )
      }
    }
  }
}
