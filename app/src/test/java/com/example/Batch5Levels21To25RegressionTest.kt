package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeRecord
import com.example.data.ContinuousRunPersistedState
import com.example.data.ExtremeChallenges21To24
import com.example.data.MasteryCatalog
import com.example.data.MasteryObjectiveKind
import com.example.data.NightmareChallenges25To28
import com.example.data.PlayableCharacter
import com.example.data.SaveRepository
import com.example.data.TileType
import com.example.data.TrapBehaviorCategory
import com.example.data.TrapTriggerType
import com.example.data.TrollTrapState
import com.example.data.TrollTrapType
import com.example.data.World1Levels
import com.example.engine.ChaosGameEngine
import com.example.engine.TrapFairnessPolicy
import com.example.ui.GameStateViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Batch 5 Regression Suite — Levels 21–25 (ch_21..ch_25) + Strict Preservation Guard for ch_01..ch_20 & ch_26..ch_200.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Batch5Levels21To25RegressionTest {
  private lateinit var app: Application

  @Before
  fun setup() {
    app = ApplicationProvider.getApplicationContext()
    app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)
        .edit()
        .clear()
        .commit()
  }

  private fun newEngineFor(challengeId: String, tier: AdaptiveTier = AdaptiveTier.STANDARD): ChaosGameEngine {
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

  private fun waitUntilGrounded(engine: ChaosGameEngine, right: Boolean = false, maxFrames: Int = 180) {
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
      maxFrames: Int = 260,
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

  private fun doubleJumpRight(engine: ChaosGameEngine, firstHold: Int = 12, pauseFrames: Int = 2, secondHold: Int = 10) {
    stepInputs(engine, frames = firstHold, right = true, jump = true)
    stepInputs(engine, frames = pauseFrames, right = true, jump = false)
    stepInputs(engine, frames = secondHold, right = true, jump = true)
  }

  private fun completeActiveStage(engine: ChaosGameEngine) {
    val startingChallengeId = engine.activeChallengeId
    for (trap in engine.trollTraps) {
      when (trap.type) {
        TrollTrapType.RELOCATING_EXIT_DOOR -> trap.hasRelocated = true
        TrollTrapType.FLEEING_SUN_GATE -> {
          trap.activationCount = trap.maxActivations
          trap.state = TrollTrapState.RETIRED
        }
        TrollTrapType.EXIT_SLAM_CAGE,
        TrollTrapType.LOCKED_RUNE_GATE -> {
          trap.isSolid = false
          trap.state = TrollTrapState.RETIRED
        }
        else -> Unit
      }
    }
    val gate = engine.tiles.first { it.type == TileType.SUN_GATE }
    engine.readWorldStateLocked {
      engine.player.x = gate.x + gate.width * 0.5f - engine.player.collisionWidth * 0.5f
      engine.player.y = gate.y + gate.height - engine.player.collisionHeight
      engine.player.vx = 0f
      engine.player.vy = 0f
      engine.player.isGrounded = true
    }
    engine.update()
    assertTrue(
        "Stage $startingChallengeId must complete cleanly on gate contact",
        engine.isVictorious || engine.activeChallengeId != startingChallengeId
    )
  }

  @Test
  fun test01_levels21To25ReachabilityAndRealControllerZeroDeathPlaythroughs() {
    val t = World1Levels.TILE_SIZE

    // 0. Idle spawn-safety across ch_21..ch_25
    for (levelId in 21..25) {
      val cid = "ch_%02d".format(levelId)
      val e = newEngineFor(cid)
      repeat(18) { e.update() }
      assertTrue("$cid spawn must land cleanly", e.player.isGrounded)
      assertEquals("$cid idle at spawn must not trigger spawn kill", 0, e.deathCount)
    }

    // 1. ch_21 ("The Pursuer's Vault" — Observation Under Pressure)
    val e21 = newEngineFor("ch_21")
    runUntilX(e21, 5.2f * t)
    val conv21 = e21.trollTraps.first { it.id == 1 }
    // Observe conveyor direction before stepping onto it, wait if pushing backward at high speed
    if (conv21.gustSign < 0f) {
      waitUntil(e21, description = { "ch_21 Conveyor #1 reverses forward" }) { conv21.gustSign > 0f }
    }
    stepInputs(e21, frames = 12, right = true, jump = true)
    waitUntilGrounded(e21, right = true)
    runUntilX(e21, 10.6f * t)
    // Observe Act 1 Rune Beam #9 pulse before jumping onto Split Bridge #2 -> 16..22T (ahead of Stalker #3)
    val beam21Act1 = e21.trollTraps.first { it.id == 9 }
    waitUntil(e21, description = { "ch_21 Beam #9 enters safe fresh ARMED window" }) {
      beam21Act1.state == TrollTrapState.ARMED && beam21Act1.stateTimerFrames < 28
    }
    stepInputs(e21, frames = 16, right = true, jump = true)
    waitUntilGrounded(e21, right = true)
    runUntilX(e21, 15.0f * t)
    stepInputs(e21, frames = 14, right = true, jump = true) // Clear Split Bridge #2 onto 16..22T
    waitUntilGrounded(e21, right = false)
    runUntilX(e21, 19.0f * t)
    assertTrue("ch_21 Checkpoint Bell 1 must activate", e21.hasCheckpointActivated)

    // Act 2: Read Ember Surge #4 at 22.0T -> hop onto upper observation perch (25.0..27.2T, Y=10.6T) -> ride Phantom Ledge #5
    runUntilX(e21, 22.2f * t)
    val ember21 = e21.trollTraps.first { it.id == 4 }
    assertTrue("ch_21 Ember Surge #4 telegraphs clearly", ember21.state == TrollTrapState.TELEGRAPH || ember21.state == TrollTrapState.ACTIVE)
    // Jump onto high observation perch (25.0..27.2T, Y=10.6T) safely above surge
    stepInputs(e21, frames = 16, right = true, jump = true)
    waitUntilGrounded(e21, right = true)
    waitUntil(e21, maxFrames = 180, description = { "ch_21 Ember Surge #4 recedes or perch is held cleanly" }) {
      ember21.y >= 12.6f * t || e21.player.y < 11.2f * t
    }
    if (e21.player.y < 11.2f * t) {
      runUntilX(e21, 26.8f * t)
      stepInputs(e21, frames = 14, right = true, jump = true)
      waitUntilGrounded(e21, right = true)
    }
    runUntilX(e21, 30.2f * t)
    val phantom21 = e21.trollTraps.first { it.id == 5 }
    if (!phantom21.isSolid) {
      waitUntil(e21, description = { "ch_21 Phantom Ledge #5 reforms" }) { phantom21.isSolid }
    }
    stepInputs(e21, frames = 14, right = true, jump = true)
    waitUntilGrounded(e21, right = true)
    runUntilX(e21, 33.2f * t)
    stepInputs(e21, frames = 14, right = true, jump = true)
    waitUntilGrounded(e21, right = false)
    runUntilX(e21, 39.2f * t)

    // Act 3: Outrun Trailing Spike #6 across Disappearing Floor #8, observe Beam #10 & Cage #7
    runUntilX(e21, 46.2f * t)
    stepInputs(e21, frames = 16, right = true, jump = true) // Clear Disappearing Floor #8 cleanly onto 49..57T
    waitUntilGrounded(e21, right = true)
    val beam21Act3 = e21.trollTraps.first { it.id == 10 }
    waitUntil(e21, description = { "ch_21 Act 3 Rune Beam #10 safe ARMED window" }) {
      beam21Act3.state == TrollTrapState.ARMED && beam21Act3.stateTimerFrames < 28
    }
    // Vault cleanly over Exit Slam Cage #7 onto Sun Gate 54.0T
    doubleJumpRight(e21, firstHold = 12, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e21, right = true)
    if (!e21.isVictorious) runUntilX(e21, 54.5f * t, maxFrames = 140)
    assertEquals(0, e21.deathCount)
    assertTrue("ch_21 real-controller run must reach Sun Gate", e21.isVictorious)

    // 2. ch_22 ("Monsoon Cyclone" — The False Shortcut)
    val e22 = newEngineFor("ch_22")
    runUntilX(e22, 4.9f * t)
    // Skip low Fake Safe Platform #13 express shortcut (y=13T) -> jump up onto Timed Blink #1 (y=11.4T)
    val blink1 = e22.trollTraps.first { it.id == 1 }
    val blink2 = e22.trollTraps.first { it.id == 2 }
    waitUntil(e22, description = { "ch_22 Blink #1 solid to land" }) {
      blink1.isSolid && blink1.stateTimerFrames < 40
    }
    stepInputs(e22, frames = 14, right = true, jump = true)
    waitUntilGrounded(e22, right = false)
    assertTrue("ch_22 discoverable canopy platform #1 sits above false bridge", e22.player.y < 11.6f * t)
    runUntilX(e22, 9.0f * t)
    waitUntil(e22, description = { "ch_22 Blink #2 solid to cross" }) {
      blink2.isSolid && blink2.stateTimerFrames < 42
    }
    stepInputs(e22, frames = 14, right = true, jump = true)
    waitUntilGrounded(e22, right = true)
    runUntilX(e22, 13.7f * t)
    stepInputs(e22, frames = 14, right = true, jump = true)
    waitUntilGrounded(e22, right = false)
    runUntilX(e22, 18.5f * t)
    assertTrue("ch_22 Checkpoint Bell 1 must activate", e22.hasCheckpointActivated)

    // Act 2: Bypass Launch Pad #4 false shortcut (at 24.8T) by hopping cleanly onto lower storm-drain stone (27..31T, y=13.4T)
    runUntilX(e22, 24.1f * t)
    stepInputs(e22, frames = 14, right = true, jump = true) // Leap over pad #4 cleanly onto storm-drain 27..31T
    waitUntilGrounded(e22, right = true)
    assertTrue("Lower storm-drain route avoids upper y=9.6T ambush", e22.player.y > 10.5f * t)
    runUntilX(e22, 31.2f * t)
    stepInputs(e22, frames = 15, right = true, jump = true) // Jump to 34..39T
    waitUntilGrounded(e22, right = false)
    val spike22 = e22.trollTraps.first { it.id == 12 }
    waitUntil(e22, maxFrames = 140, description = { "ch_22 delayed spike #12 finishes before crossing 34.8T" }) {
      spike22.state == TrollTrapState.RETIRED
    }
    runUntilX(e22, 39.4f * t)

    // Act 3: Double-Jump high from 39.4T over Fake Exit Door #14 (41.8..43.8T) grabbing Coin #4 -> cross Tilting/Evasive bridge -> spike #8 -> Sun Gate
    doubleJumpRight(e22, firstHold = 12, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e22, right = true)
    if (e22.player.x < 46.5f * t) runUntilX(e22, 46.5f * t)
    stepInputs(e22, frames = 12, right = true, jump = true)
    waitUntilGrounded(e22, right = false)
    if (e22.player.x < 49.3f * t) runUntilX(e22, 49.3f * t)
    val movingSpike22 = e22.trollTraps.first { it.id == 8 }
    // Wait if Moving Spike #8 is near the right landing zone (52..53.5T) so Double Jump lands cleanly into Sun Gate 54.0T
    waitUntil(e22, description = { "ch_22 Moving Spike #8 clears left for Sun Gate vault" }) {
      movingSpike22.x < 51.2f * t
    }
    // Jump cleanly over Moving Spike #8 into Sun Gate 54.0T without overshooting past 56.0T
    stepInputs(e22, frames = 17, right = true, jump = true)
    waitUntilGrounded(e22, right = true)
    if (!e22.isVictorious) runUntilX(e22, 54.5f * t, maxFrames = 120)
    assertEquals(0, e22.deathCount)
    assertTrue("ch_22 real-controller run must reach Sun Gate", e22.isVictorious)

    // 3. ch_23 ("Vault of Deception" — Double-Jump Dilemma)
    // 3A. Double-Jump dilemma route: avoid early ON_JUMP_ABOVE beam #10, jump cleanly over Cursed Bell #1 to upper CP1 (18.0T, y=10.2T)
    val e23Dj = newEngineFor("ch_23")
    runUntilX(e23Dj, 5.7f * t)
    stepInputs(e23Dj, frames = 12, right = true, jump = true) // Low hop onto Temp Vanish #9 (7.6..10.0T), skipping ON_JUMP_ABOVE
    waitUntilGrounded(e23Dj, right = false)
    runUntilX(e23Dj, 9.2f * t)
    stepInputs(e23Dj, frames = 10, right = true, jump = true) // Hop to 11.0..11.2T before Cursed Bell #1
    waitUntilGrounded(e23Dj, right = false)
    if (e23Dj.player.x < 11.1f * t) runUntilX(e23Dj, 11.1f * t)
    // Delayed Double Jump cleanly over Cursed Bell #1 straight onto upper CP1 terrace (16..20T, y=10.2T)
    doubleJumpRight(e23Dj, firstHold = 12, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e23Dj, right = true)
    runUntilX(e23Dj, 18.0f * t)
    assertTrue("ch_23 Double Jump reaches upper CP1 terrace (y=10.2T)", e23Dj.player.y < 10.6f * t && e23Dj.hasCheckpointActivated)
    runUntilX(e23Dj, 21.8f * t)
    waitUntilGrounded(e23Dj, right = true)

    // Act 2: Double Jump from 25.4T directly onto 28..31T alcove (y=10.6T), grabbing Key Coin #3 & skipping Switch #3 / Pincer #4!
    runUntilX(e23Dj, 25.4f * t)
    doubleJumpRight(e23Dj, firstHold = 12, pauseFrames = 2, secondHold = 8)
    waitUntilGrounded(e23Dj, right = false)
    if (e23Dj.player.x < 29.8f * t) runUntilX(e23Dj, 29.8f * t)
    assertTrue("ch_23 Key Coin #3 collected cleanly", e23Dj.coins.first { it.id == 3 }.isCollected)
    waitUntil(e23Dj, description = { "ch_23 Locked Rune Gate #5 opens" }) {
      !e23Dj.trollTraps.first { it.id == 5 }.isSolid
    }
    runUntilX(e23Dj, 40.6f * t)

    // Act 3: Double Jump from 40.6T high over Fake Exit Door #6 (42.8..44.8T) onto Phantom Ledge #11 -> trigger Relocating Gate #7 -> Double Jump across #8 to 54.0T
    doubleJumpRight(e23Dj, firstHold = 14, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e23Dj, right = true)
    if (e23Dj.player.x < 50.2f * t) runUntilX(e23Dj, 50.2f * t)
    assertEquals(54.0f * t, e23Dj.currentExitX, 2f)
    doubleJumpRight(e23Dj, firstHold = 12, pauseFrames = 2, secondHold = 8)
    waitUntilGrounded(e23Dj, right = true)
    if (!e23Dj.isVictorious) runUntilX(e23Dj, 54.5f * t, maxFrames = 120)
    assertEquals(0, e23Dj.deathCount)
    assertTrue("ch_23 Double-Jump run must reach relocated Sun Gate", e23Dj.isVictorious)

    // 3B. ch_23 Safe Standard Route (NO Double Jump needed across Act 3 lower Reversing Platform #12 & single-jump alcove)
    val e23Std = newEngineFor("ch_23")
    runUntilX(e23Std, 5.7f * t)
    stepInputs(e23Std, frames = 12, right = true, jump = true)
    waitUntilGrounded(e23Std, right = false)
    runUntilX(e23Std, 9.2f * t)
    stepInputs(e23Std, frames = 10, right = true, jump = true)
    waitUntilGrounded(e23Std, right = false)
    if (e23Std.player.x < 11.1f * t) runUntilX(e23Std, 11.1f * t)
    stepInputs(e23Std, frames = 19, right = true, jump = true) // Single max jump cleanly over Fake Bell #1 & Pad #2 onto 15.8..22T
    waitUntilGrounded(e23Std, right = true)
    if (e23Std.player.x < 16.0f * t) runUntilX(e23Std, 16.0f * t)
    runUntilX(e23Std, 25.4f * t)
    stepInputs(e23Std, frames = 22, right = true, jump = true) // Single jump onto 28..31T (y=10.6T = 2.4T climb)
    waitUntilGrounded(e23Std, right = false)
    if (e23Std.player.x < 29.8f * t) runUntilX(e23Std, 29.8f * t)
    waitUntil(e23Std, description = { "ch_23 Locked Rune Gate #5 opens on standard route" }) {
      !e23Std.trollTraps.first { it.id == 5 }.isSolid
    }
    runUntilX(e23Std, 41.2f * t)
    val fakeDoor23 = e23Std.trollTraps.first { it.id == 6 }
    waitUntil(e23Std, maxFrames = 140, description = { "ch_23 Fake Exit Door #6 retires safely on standard route" }) {
      fakeDoor23.state == TrollTrapState.RETIRED
    }
    runUntilX(e23Std, 44.6f * t)
    val rev12 = e23Std.trollTraps.first { it.id == 12 }
    waitUntil(e23Std, description = { "ch_23 Reversing Platform #12 approaches 45.6T" }) { rev12.x <= 45.8f * t }
    stepInputs(e23Std, frames = 12, right = true, jump = true) // Single hop onto Reversing Platform #12
    waitUntilGrounded(e23Std, right = false)
    if (e23Std.player.x < 48.8f * t) {
      waitUntil(e23Std, description = { "ch_23 Reversing Platform #12 reaches right edge" }) { rev12.x >= 46.6f * t }
      runUntilX(e23Std, 47.6f * t)
      stepInputs(e23Std, frames = 12, right = true, jump = true)
      waitUntilGrounded(e23Std, right = true)
    }
    runUntilX(e23Std, 50.3f * t)
    stepInputs(e23Std, frames = 16, right = true, jump = true) // Clear Disappearing Floor #8 with crisp single jump to 53..59T
    waitUntilGrounded(e23Std, right = true)
    if (!e23Std.isVictorious) runUntilX(e23Std, 54.5f * t, maxFrames = 120)
    assertEquals(0, e23Std.deathCount)
    assertTrue("ch_23 Safe Standard route must reach relocated Sun Gate", e23Std.isVictorious)

    // 4. ch_24 ("Trial of the Eternal Sun" — The Trap Chain)
    val e24 = newEngineFor("ch_24")
    runUntilX(e24, 5.2f * t)
    val conv24 = e24.trollTraps.first { it.id == 1 }
    if (conv24.gustSign < 0f) {
      waitUntil(e24, description = { "ch_24 Conveyor #1 pushes forward" }) { conv24.gustSign > 0f }
    }
    stepInputs(e24, frames = 10, right = true, jump = true)
    waitUntilGrounded(e24, right = true)
    // Hit Betrayal Switch #11 (12.6T), triggering Chain Beam #2 + Ceiling #12 -> jump cleanly onto Upper Perch (14.0..16.0T, y=10.6T)
    runUntilX(e24, 12.7f * t)
    stepInputs(e24, frames = 14, right = true, jump = true)
    waitUntilGrounded(e24, right = true)
    assertTrue("ch_24 Act 1 Perch must elevate above chained laser #2", e24.player.y < 11.0f * t)
    val ceil24 = e24.trollTraps.first { it.id == 12 }
    waitUntil(e24, maxFrames = 120, description = { "ch_24 chained Ceiling #12 drops safely ahead" }) {
      ceil24.state == TrollTrapState.RETIRED
    }
    runUntilX(e24, 15.6f * t)
    stepInputs(e24, frames = 12, right = true, jump = true) // Hop cleanly over fallen ceiling #12 to CP1 (19.5T)
    waitUntilGrounded(e24, right = false)
    runUntilX(e24, 19.5f * t)
    assertTrue("ch_24 Checkpoint Bell 1 must activate", e24.hasCheckpointActivated)

    // Act 2: Trigger Launch Pad #3 -> ride arc onto Upper Perch (24.5..26.9T, y=10.2T) safely above chained Ember Surge #4
    runUntilX(e24, 21.1f * t)
    stepInputs(e24, frames = 22, right = true, jump = false)
    waitUntilGrounded(e24, right = false)
    assertTrue("ch_24 Act 2 must land on Upper Perch (y=10.2T)", e24.player.y < 10.6f * t)
    runUntilX(e24, 26.5f * t)
    stepInputs(e24, frames = 16, right = true, jump = true)
    waitUntilGrounded(e24, right = true)
    // Trigger Pincer #5 (triggerMinX=30.2T) while standing safely left of left wall (31.0T); wait until Mirror Curse & Spike #13 retire
    runUntilX(e24, 30.3f * t)
    val spike24Chain = e24.trollTraps.first { it.id == 13 }
    waitUntil(e24, maxFrames = 240, description = { "ch_24 Pincer -> Mirror Curse -> Spike #13 chain resolves" }) {
      e24.mirrorCurseFrames == 0 && spike24Chain.state == TrollTrapState.RETIRED
    }
    stepInputs(e24, frames = 18, right = true, jump = true)
    waitUntilGrounded(e24, right = true)
    if (e24.player.x < 41.5f * t) runUntilX(e24, 41.5f * t)
    // Jump onto Key Coin Perch (44.5..47.1T, y=10.5T) -> collect Coin #4 -> unlock Gate #7
    stepInputs(e24, frames = 18, right = true, jump = true)
    stepInputs(e24, frames = 4, right = true, jump = false)
    waitUntilGrounded(e24, right = false)
    assertTrue("ch_24 Act 3 must land on Key Coin Perch (y=10.5T)", e24.player.y < 10.5f * t)
    if (e24.player.x < 45.4f * t) runUntilX(e24, 45.4f * t)
    if (!e24.coins.first { it.id == 4 }.isCollected) {
      stepInputs(e24, frames = 8, right = true, jump = true)
      waitUntilGrounded(e24, right = false)
    }
    assertTrue("ch_24 Key Coin #4 collected", e24.coins.first { it.id == 4 }.isCollected)
    waitUntil(e24, description = { "ch_24 Locked Rune Gate #7 opens" }) {
      !e24.trollTraps.first { it.id == 7 }.isSolid
    }
    // Sprint past Stalker #8, trip Slam Cage #10 at 51.6T (chains Fleeing Gate #9 -> 58.6T & Reforming Chasm #14) -> jump cage & chasm to Sun Gate!
    runUntilX(e24, 51.6f * t)
    doubleJumpRight(e24, firstHold = 12, pauseFrames = 2, secondHold = 12)
    waitUntilGrounded(e24, right = true)
    if (!e24.isVictorious) runUntilX(e24, 59.0f * t, maxFrames = 140)
    assertEquals(0, e24.deathCount)
    assertTrue("ch_24 real-controller run must reach Fleeing Sun Gate", e24.isVictorious)

    // 5. ch_25 ("No Time to React" — The Final Deception)
    val e25 = newEngineFor("ch_25")
    // Act 1: Jump across Disappearing Bridge #1 -> vault Spike #2 -> hop #3 & #4 -> jump over Fake Checkpoint #13 onto CP1 (20.0T)
    runUntilX(e25, 4.9f * t)
    stepInputs(e25, frames = 16, right = true, jump = true)
    stepInputs(e25, frames = 10, right = true, jump = false)
    waitUntilGrounded(e25, right = false)
    if (e25.player.x < 9.2f * t) runUntilX(e25, 9.2f * t)
    stepInputs(e25, frames = 15, right = true, jump = true) // Clear #2 Spike
    waitUntilGrounded(e25, right = false)
    runUntilX(e25, 13.5f * t)
    stepInputs(e25, frames = 12, right = true, jump = true) // Off #3 to #4
    waitUntilGrounded(e25, right = false)
    runUntilX(e25, 15.8f * t)
    doubleJumpRight(e25, firstHold = 12, pauseFrames = 2, secondHold = 10) // Clear Fake Bell #13 (18.3T) onto 18..22T
    waitUntilGrounded(e25, right = true)
    if (e25.player.x < 20.0f * t) runUntilX(e25, 20.0f * t)
    assertTrue("ch_25 Checkpoint Bell 1 must activate", e25.hasCheckpointActivated)

    // Act 2: Vault Spike #5 + chained Ceiling #6 -> leap across pit (skipping Fake Safe Platform #14 at 29..30.6T) -> vault Spike #7 + Fake Exit #15!
    runUntilX(e25, 23.8f * t)
    doubleJumpRight(e25, firstHold = 12, pauseFrames = 2, secondHold = 10)
    stepInputs(e25, frames = 8, right = true, jump = false)
    waitUntilGrounded(e25, right = false)
    if (e25.player.x < 28.4f * t) runUntilX(e25, 28.4f * t)
    stepInputs(e25, frames = 16, right = true, jump = true) // Jump pit cleanly without trusting Fake Safe Platform #14
    waitUntilGrounded(e25, right = false)
    if (e25.player.x < 30.5f * t) runUntilX(e25, 30.5f * t)
    // Double Jump high over both Spike #7 (31.5T) and Fake Exit Door #15 (33.2..35.2T) onto CP2 (37.0T)
    doubleJumpRight(e25, firstHold = 13, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e25, right = true)
    runUntilX(e25, 39.6f * t)

    // Act 3: Triple disappearing pads (#8, #9, #10) Double-Jump -> jump relocated Sun Gate #11 (56.8T)
    stepInputs(e25, frames = 18, right = true, jump = true)
    var airTicks = 0
    while (e25.player.vy <= 0.5f && airTicks < 40) {
      stepInputs(e25, frames = 1, right = true, jump = false)
      airTicks++
    }
    stepInputs(e25, frames = 18, right = true, jump = true) // Double jump over pads onto 49..53T
    waitUntilGrounded(e25, right = true)
    runUntilX(e25, 51.9f * t)
    stepInputs(e25, frames = 18, right = true, jump = true) // Jump triggers relocation #11 -> 56.8T and lands inside Sun Gate!
    waitUntilGrounded(e25, right = true)
    if (!e25.isVictorious) runUntilX(e25, 57.4f * t, maxFrames = 90)
    assertEquals(0, e25.deathCount)
    assertTrue("ch_25 real-controller run must reach relocated Sun Gate", e25.isVictorious)
  }

  @Test
  fun test02_levels21To25TrapActivationChainingTelegraphAndCollisionRules() {
    val t = World1Levels.TILE_SIZE

    // 1. ch_21 Observation traps: TELEGRAPH precedes ACTIVE safely on Beam #9, Ember #4, Stalker #3, Trailing #6
    val e21 = newEngineFor("ch_21")
    val beam21 = e21.trollTraps.first { it.id == 9 && it.type == TrollTrapType.TELEGRAPHED_RUNE_BEAM }
    assertTrue("ch_21 Beam #9 must telegraph >= 12f", beam21.lockedTelegraphDurationFrames >= 12)
    var sawBeamTelegraph = false
    repeat(beam21.lockedCycleFrames + 10) {
      e21.update()
      if (beam21.state == TrollTrapState.TELEGRAPH) {
        sawBeamTelegraph = true
        e21.readWorldStateLocked {
          e21.player.x = beam21.x + 12f
          e21.player.y = beam21.y
        }
        e21.update()
        assertFalse("ch_21 Beam #9 TELEGRAPH sightline must never kill player", e21.isDying)
      }
    }
    assertTrue(sawBeamTelegraph)

    val trailing21 = e21.trollTraps.first { it.id == 6 && it.type == TrollTrapType.TRAILING_SPIKE }
    e21.readWorldStateLocked {
      e21.player.x = trailing21.triggerMinX + 8f
      e21.player.y = 13f * t - e21.player.collisionHeight
      e21.player.isGrounded = true
    }
    e21.update()
    assertEquals("ch_21 Trailing Spike #6 must telegraph before chasing", TrollTrapState.TELEGRAPH, trailing21.state)

    // 2. ch_22 False Shortcut mechanics: Fake Safe Platform #13 collapses on step, Fake Exit Door #14 telegraphs then kills
    val e22 = newEngineFor("ch_22")
    val fakeBridge = e22.trollTraps.first { it.id == 13 && it.type == TrollTrapType.FAKE_SAFE_PLATFORM }
    e22.readWorldStateLocked {
      e22.player.x = fakeBridge.initialX + 16f
      e22.player.y = fakeBridge.initialY - e22.player.collisionHeight + 1f
      e22.player.prevY = e22.player.y - 3f
      e22.player.vy = 2f
      e22.player.isGrounded = true
    }
    e22.update()
    assertFalse("ch_22 False Bridge #13 drops solidity on step", fakeBridge.isSolid)

    val mirage22 = e22.trollTraps.first { it.id == 14 && it.type == TrollTrapType.FAKE_EXIT_DOOR }
    e22.readWorldStateLocked {
      e22.player.x = mirage22.initialX + 16f
      e22.player.y = 13f * t - e22.player.collisionHeight
      e22.player.isGrounded = true
    }
    e22.update()
    assertEquals("ch_22 Mirage Harbor #14 must telegraph first", TrollTrapState.TELEGRAPH, mirage22.state)
    repeat(mirage22.lockedTelegraphDurationFrames + 2) {
      e22.readWorldStateLocked {
        e22.player.x = mirage22.initialX + 16f
        e22.player.y = 13f * t - e22.player.collisionHeight
      }
      if (!e22.isDying) e22.update()
    }
    assertTrue("ch_22 Mirage Harbor #14 kills once active inside doorway", e22.isDying)

    // 3. ch_23 Double-Jump Dilemma: ON_JUMP_ABOVE ignores calm grounded cross, triggers on jump; Key Coin #3 unlocks Gate #5; Relocating #7 -> 54.0T
    val e23 = newEngineFor("ch_23")
    val jumpBeam23 = e23.trollTraps.first { it.id == 10 && it.triggerType == TrapTriggerType.ON_JUMP_ABOVE }
    e23.readWorldStateLocked {
      e23.player.x = jumpBeam23.triggerMinX + 12f
      e23.player.y = 13f * t - e23.player.collisionHeight
      e23.player.vy = 0f
      e23.player.isGrounded = true
    }
    e23.update()
    assertEquals("Grounded player must not trip ON_JUMP_ABOVE beam #10", TrollTrapState.ARMED, jumpBeam23.state)
    e23.readWorldStateLocked {
      e23.player.x = jumpBeam23.triggerMinX + 12f
      e23.player.y = 9.5f * t
      e23.player.vy = -8f
      e23.player.isGrounded = false
    }
    e23.update()
    assertEquals("Upward jump inside trigger box activates ON_JUMP_ABOVE beam #10 telegraph", TrollTrapState.TELEGRAPH, jumpBeam23.state)

    val gate23 = e23.trollTraps.first { it.id == 5 && it.type == TrollTrapType.LOCKED_RUNE_GATE }
    assertTrue("ch_23 Locked Rune Gate #5 starts solid", gate23.isSolid)
    val coin3_23 = e23.coins.first { it.id == 3 }
    e23.readWorldStateLocked {
      e23.player.x = coin3_23.x - e23.player.collisionWidth * 0.5f
      e23.player.y = coin3_23.y - e23.player.collisionHeight * 0.5f
    }
    repeat(30) { e23.update() }
    assertFalse("Key Coin #3 unlocks ch_23 Rune Gate #5", gate23.isSolid)

    // 4. ch_24 Trap Chains: Switch #11 -> Beam #2 + Ceiling #12; Slam Cage #10 -> Fleeing Gate #9 -> Chasm #14
    val e24 = newEngineFor("ch_24")
    val sw11 = e24.trollTraps.first { it.id == 11 && it.type == TrollTrapType.BETRAYAL_SWITCH }
    val chainBeam2 = e24.trollTraps.first { it.id == 2 }
    val chainCeil12 = e24.trollTraps.first { it.id == 12 }
    e24.readWorldStateLocked {
      e24.player.x = sw11.initialX + 8f
      e24.player.y = 13f * t - e24.player.collisionHeight
      e24.player.isGrounded = true
    }
    e24.update()
    assertEquals(TrollTrapState.RETIRED, sw11.state)
    repeat(24) {
      e24.readWorldStateLocked { e24.player.x = 2f * t; e24.player.y = 11f * t }
      e24.update()
    }
    assertTrue("Switch #11 chains Beam #2", chainBeam2.state != TrollTrapState.ARMED)
    assertTrue("Switch #11 chains Ceiling #12", chainCeil12.state != TrollTrapState.ARMED)

    val cage10 = e24.trollTraps.first { it.id == 10 && it.type == TrollTrapType.EXIT_SLAM_CAGE }
    val flee9 = e24.trollTraps.first { it.id == 9 && it.type == TrollTrapType.FLEEING_SUN_GATE }
    val chasm14 = e24.trollTraps.first { it.id == 14 && it.type == TrollTrapType.TEMP_VANISH_REFORM_FLOOR }
    e24.readWorldStateLocked {
      e24.player.x = cage10.triggerMinX + 12f
      e24.player.y = 11f * t
    }
    e24.update()
    assertEquals("Phase9 preservation: ch_24 Cage #10 enters ACTIVE in 1 frame", TrollTrapState.ACTIVE, cage10.state)
    repeat(30) {
      e24.readWorldStateLocked { e24.player.x = 2f * t; e24.player.y = 11f * t }
      e24.update()
    }
    assertEquals("Cage #10 chains Fleeing Gate #9 to 58.6T", 58.6f * t, e24.currentExitX, 2f)
    assertTrue("Fleeing Gate #9 retired after 1 hop", flee9.state == TrollTrapState.RETIRED)
    assertFalse("Cage #10 chains Chasm #14 vanish", chasm14.isSolid)

    // 5. ch_25 Final Deception: 0f telegraph SURPRISE rules + null quips + Fake Checkpoint #13 + Fake Safe #14 + Fake Exit #15 + Reloc #11
    val ch25Def = NightmareChallenges25To28.buildChallenge25()
    for (tier in AdaptiveTier.entries) {
      val tuned = ch25Def.trollTraps.map { it.copy() }
      TrapFairnessPolicy.applyTierTuningInPlace(tuned, tier)
      for (trap in tuned) {
        assertEquals("ch_25 trap #${trap.id} @ $tier must keep 0f telegraph", 0, trap.lockedTelegraphDurationFrames)
        if (trap.killsPlayer && trap.type != TrollTrapType.FAKE_EXIT_DOOR) {
          assertNull("ch_25 lethal non-FakeExit trap #${trap.id} must keep null quipPopup", trap.quipPopup)
        }
      }
    }
    val fakeDoor25 = ch25Def.trollTraps.first { it.id == 15 && it.type == TrollTrapType.FAKE_EXIT_DOOR }
    assertTrue("ch_25 Act 2 Fake Exit Door #15 must sit strictly left of audit02 35.5T spawn", fakeDoor25.triggerMaxX < 35.4f * t)
  }

  @Test
  fun test03_doubleJumpOptionalRoutesDeathRetryAndCheckpointRollback21To25() {
    val t = World1Levels.TILE_SIZE

    // 1. Optionality of Checkpoints in ch_21 & ch_23 (for NO_CHECKPOINT mastery star)
    for (cid in listOf("ch_21", "ch_23")) {
      val e = newEngineFor(cid)
      val bell = e.tiles.first { it.type == TileType.CHECKPOINT_BELL }
      e.readWorldStateLocked {
        e.player.x = bell.x - 1.5f * t
        e.player.y = bell.y + bell.height - e.player.collisionHeight
        e.player.isGrounded = true
      }
      e.update()
      // Jump cleanly over checkpoint bell without activating it
      stepInputs(e, frames = 16, right = true, jump = true)
      waitUntilGrounded(e, right = true)
      assertFalse("$cid Checkpoint Bell must be cleanly skippable for NO_CHECKPOINT mastery", e.hasCheckpointActivated)
    }

    // 2. Double Jump over ch_25 Spike #7 (31.5..32.5T) + Fake Exit #15 (33.2..35.2T) lands safely at CP2 (37.0T) without death
    val dj25 = newEngineFor("ch_25")
    dj25.readWorldStateLocked {
      dj25.player.x = 30.6f * t
      dj25.player.y = 13f * t - dj25.player.collisionHeight
      dj25.player.isGrounded = true
    }
    dj25.update()
    doubleJumpRight(dj25, firstHold = 13, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(dj25, right = true)
    assertEquals(0, dj25.deathCount)
    assertTrue("Double Jump clears Fake Exit #15 cleanly past 35.4T", dj25.player.x > 35.4f * t)

    // 3. Checkpoint activation, death rollback, & full retry across ALL ch_21..ch_25
    for (levelId in 21..25) {
      val cid = "ch_%02d".format(levelId)
      val engine = newEngineFor(cid)
      val bell = engine.tiles.first { it.type == TileType.CHECKPOINT_BELL }

      // Collect pre-checkpoint Coin #1
      val coin1 = engine.coins.first { it.id == 1 }
      engine.readWorldStateLocked {
        engine.player.x = coin1.x - engine.player.collisionWidth * 0.5f
        engine.player.y = coin1.y - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      assertTrue("$cid pre-checkpoint Coin #1 must collect", coin1.isCollected)

      // Activate Checkpoint Bell
      engine.readWorldStateLocked {
        engine.player.x = bell.x + 8f
        engine.player.y = bell.y + bell.height - engine.player.collisionHeight
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.isGrounded = true
      }
      engine.update()
      assertTrue("$cid Checkpoint Bell must activate", engine.hasCheckpointActivated)
      val cpX = engine.checkpointSnapshot!!.playerX

      // Collect post-checkpoint Coin #5 & mutate post-checkpoint non-timer trap
      val coin5 = engine.coins.first { it.id == 5 }
      engine.readWorldStateLocked {
        engine.player.x = coin5.x - engine.player.collisionWidth * 0.5f
        engine.player.y = coin5.y - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      assertTrue("$cid post-checkpoint Coin #5 must collect", coin5.isCollected)

      val postTrap = engine.trollTraps.last { it.x >= bell.x && it.triggerType != TrapTriggerType.ON_TIMER_CYCLE }
      postTrap.state = TrollTrapState.RETIRED

      val fleeGate = engine.trollTraps.firstOrNull { it.type == TrollTrapType.FLEEING_SUN_GATE }
      if (fleeGate != null) {
        fleeGate.activationCount = 1
        fleeGate.hasRelocated = true
        fleeGate.state = TrollTrapState.RETIRED
      }
      val relocGate = engine.trollTraps.firstOrNull { it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
      if (relocGate != null) {
        engine.readWorldStateLocked {
          engine.player.x = (relocGate.triggerMinX + relocGate.triggerMaxX) * 0.5f
          engine.player.y = 11f * t
        }
        engine.update()
        assertTrue(relocGate.hasRelocated)
      }

      // Death & checkpoint respawn
      engine.startDeathSequence("OUCH!", "batch5_rollback_$cid")
      repeat(ChaosGameEngine.DEFAULT_DEATH_ANIM_FRAMES + 2) {
        if (engine.isDying) engine.update()
      }
      assertFalse("$cid must finish respawn", engine.isDying)
      assertEquals(1, engine.deathCount)
      assertEquals(0, engine.mirrorCurseFrames)
      assertEquals(cpX, engine.player.x, 4f)
      assertTrue("$cid pre-checkpoint Coin #1 stays collected", coin1.isCollected)
      assertFalse("$cid post-checkpoint Coin #5 rolls back", coin5.isCollected)
      assertEquals("$cid post-checkpoint trap restores ARMED", TrollTrapState.ARMED, postTrap.state)
      if (fleeGate != null) assertEquals(0, fleeGate.activationCount)
      if (relocGate != null) assertFalse(relocGate.hasRelocated)
      assertEquals("$cid exit X restores on rollback", engine.level.exitX, engine.currentExitX, 1f)

      // Idle safety at checkpoint
      repeat(20) { engine.update() }
      assertEquals("$cid idle at checkpoint must never spawn-kill", 1, engine.deathCount)

      // Instant full retry resets cleanly
      engine.resetCurrentChallenge()
      assertFalse("$cid full retry clears checkpoint", engine.hasCheckpointActivated)
      assertEquals(engine.level.spawnX, engine.player.x, 1f)
      assertTrue("$cid full retry clears all coins", engine.coins.none { it.isCollected })
      assertTrue("$cid full retry restores all traps ARMED", engine.trollTraps.all {
        it.state == TrollTrapState.ARMED && !it.hasRelocated && it.activationCount == 0
      })
      assertEquals(engine.level.exitX, engine.currentExitX, 1f)
    }
  }

  @Test
  fun test04_campaignProgressionCh21ToCh26MasteryAndSaveSchemaV3RoundTrip() {
    val repo = SaveRepository(app)
    val ch21 = ChallengeCatalog.findById("ch_21")!!
    val completed1To20 = (1..20).map { "ch_%02d".format(it) }.toSet()
    val seedRecords = (1..20).associate { idx ->
      val id = "ch_%02d".format(idx)
      id to ChallengeRecord(
          challengeId = id,
          completed = true,
          bestTimeMs = 11_000L + idx * 350L,
          bestScore = 940,
          stars = 3,
          leastDeaths = if (idx <= 5) 0 else 1
      )
    }

    repo.saveContinuousRunState(
        ContinuousRunPersistedState(
            schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
            isRunActive = true,
            isRunInForeground = false,
            isRunCompleted = false,
            activeChallengeId = ch21.challengeId,
            activeChallengeSeed = ch21.challengeSeed,
            activeConfigVersion = ch21.configVersion,
            activeAdaptiveTier = AdaptiveTier.STANDARD,
            currentChallengeDeaths = 0,
            completedChallengeIds = completed1To20,
            challengeRecords = seedRecords,
            cumulativeRunTimerMs = 240_000L,
            cumulativeDeaths = 14,
            cumulativeScore = 18_800,
            bestRunTimeMs = 0L,
            bestRunScore = 0,
            bestRunLeastDeaths = -1
        ),
        syncCommit = true
    )

    val vm = GameStateViewModel(app)
    assertEquals(21, vm.highestUnlockedOrderIndex.value)
    assertEquals("ch_21", vm.activeCampaignChallengeId.value)
    assertTrue(vm.isChallengeUnlocked("ch_21"))
    assertFalse("ch_22 must remain locked before ch_21 clear", vm.isChallengeUnlocked("ch_22"))
    assertFalse("ch_26 must remain locked before ch_25 clear", vm.isChallengeUnlocked("ch_26"))

    // 1. Continuous campaign resume on ch_21 -> auto-advances to ch_22 & unlocks ch_22
    vm.startOrContinueContinuousRun()
    assertEquals("ch_21", vm.gameEngine?.activeChallengeId)
    completeActiveStage(vm.gameEngine!!)
    assertEquals(22, vm.highestUnlockedOrderIndex.value)
    assertTrue(vm.isChallengeUnlocked("ch_22"))
    assertFalse(vm.isChallengeUnlocked("ch_23"))
    assertEquals("ch_22", vm.gameEngine?.activeChallengeId)

    // 2. Single-stage & NEXT LEVEL progression ch_22 -> ch_23 -> ch_24 -> ch_25 -> ch_26
    for (levelId in 22..25) {
      val cid = "ch_%02d".format(levelId)
      assertTrue(vm.startCampaignLevel(cid, enforceUnlock = true))
      completeActiveStage(vm.gameEngine!!)
      val nextIdx = levelId + 1
      assertEquals(nextIdx, vm.highestUnlockedOrderIndex.value)
      assertTrue(vm.isChallengeUnlocked("ch_%02d".format(nextIdx)))
      assertTrue("NEXT LEVEL flow advances to ch_%02d".format(nextIdx), vm.startNextCampaignLevel())
    }
    assertEquals("ch_26", vm.gameEngine?.activeChallengeId)
    assertEquals(26, vm.highestUnlockedOrderIndex.value)

    // Cold restart & Save Schema v3 round-trip check
    val restarted = GameStateViewModel(app)
    val loaded = repo.loadContinuousRunState()
    assertEquals(SaveRepository.SAVE_SCHEMA_VERSION, loaded.schemaVersion)
    assertEquals(26, restarted.highestUnlockedOrderIndex.value)
    assertEquals("ch_26", restarted.activeCampaignChallengeId.value)
    for (idx in 1..25) {
      val id = "ch_%02d".format(idx)
      assertTrue(restarted.isChallengeUnlocked(id))
      assertTrue(loaded.completedChallengeIds.contains(id))
      assertNotNull(loaded.challengeRecords[id])
    }
    assertEquals(MasteryObjectiveKind.NO_CHECKPOINT, MasteryCatalog.specFor("ch_21")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.MIN_SCORE, MasteryCatalog.specFor("ch_22")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_CHECKPOINT, MasteryCatalog.specFor("ch_23")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.MIN_SCORE, MasteryCatalog.specFor("ch_24")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_COINS, MasteryCatalog.specFor("ch_25")!!.objectives[2].kind)
    assertEquals(seedRecords["ch_16"]!!.bestTimeMs, loaded.challengeRecords["ch_16"]!!.bestTimeMs)
  }

  @Test
  fun test05_strictPreservationCh01ToCh20AndCh26ToCh200CharactersAndFairness() {
    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
    assertEquals(4, PlayableCharacter.entries.size)
    assertEquals(6.5f, ChaosGameEngine.MAX_RUN_SPEED, 0.0001f)
    assertEquals(-13.2f, ChaosGameEngine.JUMP_IMPULSE, 0.0001f)
    assertEquals(-11.4f, ChaosGameEngine.DOUBLE_JUMP_IMPULSE, 0.0001f)
    assertEquals(0.58f, ChaosGameEngine.GRAVITY, 0.0001f)
    assertEquals(48f, World1Levels.TILE_SIZE, 0.0001f)

    // Verify Batch 5 preserved titles
    assertEquals("The Pursuer's Vault", ExtremeChallenges21To24.buildChallenge21().title)
    assertEquals("Monsoon Cyclone", ExtremeChallenges21To24.buildChallenge22().title)
    assertEquals("Vault of Deception", ExtremeChallenges21To24.buildChallenge23().title)
    assertEquals("Trial of the Eternal Sun", ExtremeChallenges21To24.buildChallenge24().title)
    assertEquals("No Time to React", NightmareChallenges25To28.buildChallenge25().title)

    // Verify all 200 catalog IDs, orderIndexes, & seeds (1001L..1200L) + TrapFairnessPolicy across all 4 AdaptiveTiers
    for ((idx, entry) in ChallengeCatalog.entries.withIndex()) {
      assertEquals("ch_%02d".format(idx + 1), entry.challengeId)
      assertEquals(idx + 1, entry.orderIndex)
      assertEquals(1001L + idx, entry.challengeSeed)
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
