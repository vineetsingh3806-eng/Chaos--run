package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeRecord
import com.example.data.ContinuousRunPersistedState
import com.example.data.MasteryCatalog
import com.example.data.MasteryObjectiveKind
import com.example.data.NightmareBrutalChallenges29To32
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
 * Batch 6 Regression Suite — Levels 26–30 (ch_26..ch_30) + Strict Preservation Guard for ch_01..ch_25 & ch_31..ch_200.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Batch6Levels26To30RegressionTest {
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
      maxFrames: Int = 280,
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
  fun test01_levels26To30BoundariesAndRealControllerZeroDeathPlaythroughs() {
    val t = World1Levels.TILE_SIZE

    // 0. Idle spawn-safety & dual-checkpoint boundaries across ch_26..ch_30
    for (levelId in 26..30) {
      val cid = "ch_%02d".format(levelId)
      val e = newEngineFor(cid)
      assertEquals("$cid must have 2 checkpoints", 2, e.tiles.count { it.type == TileType.CHECKPOINT_BELL })
      repeat(20) { e.update() }
      assertTrue("$cid spawn must land cleanly", e.player.isGrounded)
      assertEquals("$cid idle at spawn must not trigger spawn kill", 0, e.deathCount)
    }

    // 1. ch_26 ("The Ceiling Wants You" — Pattern Breaker)
    val e26 = newEngineFor("ch_26")
    runUntilX(e26, 4.05f * t) // Edge-bait instant Ceiling #1 (triggerMinX=4.2T) then tap back to observe drop & vault over
    stepInputs(e26, frames = 10, left = true)
    val ceil26_1 = e26.trollTraps.first { it.id == 1 }
    waitUntil(e26, description = { "ch_26 Ceiling #1 slams down" }) { ceil26_1.state == TrollTrapState.RETIRED }
    if (e26.player.x < 4.55f * t) runUntilX(e26, 4.55f * t)
    stepInputs(e26, frames = 16, right = true, jump = true) // Vault rested Ceiling #1 (5.4..6.48T)
    stepInputs(e26, frames = 10, right = true, jump = false)
    waitUntilGrounded(e26, right = false)
    if (e26.player.x < 7.05f * t) {
      runUntilX(e26, 7.05f * t) // Edge-bait Ceiling #2 (triggerMinX=7.2T)
    }
    stepInputs(e26, frames = 10, left = true)
    val ceil26_2 = e26.trollTraps.first { it.id == 2 }
    waitUntil(e26, description = { "ch_26 Ceiling #2 slams down" }) { ceil26_2.state == TrollTrapState.RETIRED }
    if (e26.player.x < 7.55f * t) runUntilX(e26, 7.55f * t)
    stepInputs(e26, frames = 16, right = true, jump = true) // Vault rested Ceiling #2 (8.4..9.48T) onto 10..11T
    stepInputs(e26, frames = 10, right = true, jump = false)
    waitUntilGrounded(e26, right = false)
    if (e26.player.x < 10.6f * t) runUntilX(e26, 10.6f * t)
    val yoyo26 = e26.trollTraps.first { it.id == 3 }
    waitUntil(e26, description = { "ch_26 Yo-Yo #3 rises into reachable arc" }) { yoyo26.y <= 12.2f * t }
    stepInputs(e26, frames = 12, right = true, jump = true) // Land onto Yo-Yo #3 (12.0..14.0T)
    waitUntilGrounded(e26, right = false)
    runUntilX(e26, 13.8f * t)
    stepInputs(e26, frames = 10, right = true, jump = true) // Step off Yo-Yo #3 onto 15.0..15.4T safely ahead of Spike #4
    waitUntilGrounded(e26, right = false)
    if (e26.player.x < 15.3f * t) runUntilX(e26, 15.3f * t)
    stepInputs(e26, frames = 15, right = true, jump = true) // Vault pattern-breaker floor spike #4 (16.5T)
    waitUntilGrounded(e26, right = true)
    runUntilX(e26, 19.6f * t)
    assertTrue("ch_26 Checkpoint Bell 1 must activate", e26.hasCheckpointActivated)

    // Act 2: Phase-shifted Timed Blink steps #5 (120f) & #6 (144f) -> Crush Wall #7 -> CP2
    runUntilX(e26, 24.0f * t)
    val blink26_5 = e26.trollTraps.first { it.id == 5 }
    val blink26_6 = e26.trollTraps.first { it.id == 6 }
    waitUntil(e26, description = { "ch_26 Blink #5 solid to board" }) { blink26_5.isSolid && blink26_5.stateTimerFrames < 42 }
    stepInputs(e26, frames = 12, right = true, jump = true)
    waitUntilGrounded(e26, right = false)
    if (e26.player.x < 26.2f * t) runUntilX(e26, 26.2f * t)
    waitUntil(e26, description = { "ch_26 Blink #6 solid to board" }) { blink26_6.isSolid && blink26_6.stateTimerFrames < 42 }
    stepInputs(e26, frames = 14, right = true, jump = true)
    waitUntilGrounded(e26, right = true)
    if (e26.player.x < 31.8f * t) runUntilX(e26, 31.8f * t)
    // Jump cleanly before crossing Moving Crush Wall #7 triggerMinX=32.2T so we soar well above its 72f wall
    doubleJumpRight(e26, firstHold = 13, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e26, right = true)
    runUntilX(e26, 40.8f * t)

    // Act 3: Double Jump over Splitting Twin #8 (41.6T) -> hop over Evasive #9 (46.6T) -> vault Ceiling #10 (50.8T) -> Sun Gate (54.0T)
    stepInputs(e26, frames = 16, right = true, jump = true)
    waitUntilGrounded(e26, right = true)
    if (e26.player.x < 45.7f * t) runUntilX(e26, 45.7f * t)
    stepInputs(e26, frames = 16, right = true, jump = true)
    stepInputs(e26, frames = 8, right = true, jump = false)
    waitUntilGrounded(e26, right = false)
    if (e26.player.x < 50.0f * t) runUntilX(e26, 50.0f * t)
    stepInputs(e26, frames = 10, left = true)
    val ceil26_10 = e26.trollTraps.first { it.id == 10 }
    waitUntil(e26, description = { "ch_26 Ceiling #10 slams down" }) { ceil26_10.state == TrollTrapState.RETIRED }
    if (e26.player.x < 50.5f * t) runUntilX(e26, 50.5f * t)
    stepInputs(e26, frames = 16, right = true, jump = true) // Vault rested Ceiling #10 into Sun Gate 54.0T
    waitUntilGrounded(e26, right = true)
    if (!e26.isVictorious) runUntilX(e26, 54.6f * t, maxFrames = 140)
    assertEquals(0, e26.deathCount)
    assertTrue("ch_26 real-controller run must reach Sun Gate", e26.isVictorious)

    // 2. ch_27 ("Coin of Betrayal" — The Unstable Route)
    // Route A: Discoverable Upper Masonry Bypass (skips Coin #1 ambush, Act 2 Tilting/Swing/Beam & Act 3 Fake Exit)
    val e27Upper = newEngineFor("ch_27")
    runUntilX(e27Upper, 3.8f * t)
    stepInputs(e27Upper, frames = 19, right = true, jump = true) // Climb onto Act 1 High Arch (5..9T, y=10.3T)
    waitUntilGrounded(e27Upper, right = true)
    assertTrue("ch_27 Act 1 High Arch clears Coin #1 corridor", e27Upper.player.y < 10.6f * t)
    runUntilX(e27Upper, 8.8f * t)
    // Hop off Arch over Collapsing Bridge #3 cleanly onto 17..21T (CP1)
    doubleJumpRight(e27Upper, firstHold = 10, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e27Upper, right = true)
    if (e27Upper.player.x < 19.0f * t) runUntilX(e27Upper, 19.0f * t)
    assertTrue("ch_27 Checkpoint Bell 1 activates", e27Upper.hasCheckpointActivated)

    runUntilX(e27Upper, 22.8f * t)
    stepInputs(e27Upper, frames = 19, right = true, jump = true) // Climb onto Act 2 High Bypass (24..29T, y=10.2T)
    waitUntilGrounded(e27Upper, right = true)
    assertTrue("ch_27 Act 2 High Bypass clears Tilting Plank #4 & Beam #6", e27Upper.player.y < 10.5f * t)
    runUntilX(e27Upper, 28.4f * t)
    val swing27 = e27Upper.trollTraps.first { it.id == 5 }
    waitUntil(e27Upper, description = { "ch_27 Swing #5 clears right/high away from jump arc" }) {
      swing27.x > 31.3f * t
    }
    doubleJumpRight(e27Upper, firstHold = 11, pauseFrames = 2, secondHold = 10) // Vault cleanly onto 33..39T
    waitUntilGrounded(e27Upper, right = true)
    if (e27Upper.player.x < 39.4f * t) runUntilX(e27Upper, 39.4f * t)

    // Act 3: Climb High Arch (41..47T, y=10.3/10.6T) directly over Fake Exit #7 -> jump gap to Sun Gate (55.0T)
    stepInputs(e27Upper, frames = 19, right = true, jump = true)
    waitUntilGrounded(e27Upper, right = true)
    assertTrue("ch_27 Act 3 High Arch climbs cleanly", e27Upper.player.y < 10.6f * t)
    runUntilX(e27Upper, 47.4f * t)
    doubleJumpRight(e27Upper, firstHold = 11, pauseFrames = 2, secondHold = 8) // Vault cleanly high over Fake Exit #7 onto 50.6..51.8T
    waitUntilGrounded(e27Upper, right = true)
    assertTrue("ch_27 Fake Exit #7 must not fire overhead", e27Upper.trollTraps.first { it.id == 7 }.state == TrollTrapState.ARMED)
    if (e27Upper.player.x < 50.8f * t) runUntilX(e27Upper, 50.8f * t)
    stepInputs(e27Upper, frames = 16, right = true, jump = true) // Clear gap to 54..58T Sun Gate
    waitUntilGrounded(e27Upper, right = true)
    if (!e27Upper.isVictorious) runUntilX(e27Upper, 55.6f * t, maxFrames = 120)
    assertEquals(0, e27Upper.deathCount)
    assertTrue("ch_27 Upper Bypass route must reach Sun Gate", e27Upper.isVictorious)

    // Route B: ch_27 Lower Unstable Bridge + Sunken Recovery Stone (12..15T, y=14.2T) -> step 1.2T back up to CP1
    val e27Lower = newEngineFor("ch_27")
    e27Lower.readWorldStateLocked {
      e27Lower.player.x = 11.2f * t
      e27Lower.player.y = 13f * t - e27Lower.player.collisionHeight
      e27Lower.player.isGrounded = true
    }
    runUntilX(e27Lower, 12.6f * t)
    val bridge27 = e27Lower.trollTraps.first { it.id == 3 }
    waitUntil(e27Lower, maxFrames = 80, description = { "ch_27 Collapsing Bridge #3 drops player onto recovery stone (14.2T)" }) {
      bridge27.bridgeSectionMask != 0 && e27Lower.player.y > 13.0f * t && e27Lower.player.isGrounded
    }
    assertTrue("Recovery ledge at y=14.5T catches player safely", e27Lower.player.y < 14.0f * t)
    runUntilX(e27Lower, 16.1f * t)
    stepInputs(e27Lower, frames = 16, right = true, jump = true) // Step 1.5T up from open 16..17T pocket onto 17..21T
    waitUntilGrounded(e27Lower, right = true)
    runUntilX(e27Lower, 19.0f * t)
    assertTrue("Recovery route reaches CP1 cleanly", e27Lower.hasCheckpointActivated)

    // 3. ch_28 ("The Moving Nightmare" — Precision Under Pressure)
    val e28 = newEngineFor("ch_28")
    runUntilX(e28, 5.1f * t)
    // Jump cleanly over Conveyor #1 & Coin #1 onto Temp Vanish #3 (11.2T) -> wait Stalker #2 OR outrun onto #4 -> CP1 (19.8T)
    doubleJumpRight(e28, firstHold = 12, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e28, right = false)
    if (e28.player.x < 12.2f * t) runUntilX(e28, 12.2f * t)
    doubleJumpRight(e28, firstHold = 12, pauseFrames = 2, secondHold = 10) // Clear Temp Vanish #4 & Stalker #2 onto 17..22T!
    waitUntilGrounded(e28, right = true)
    runUntilX(e28, 19.8f * t)
    assertTrue("ch_28 Checkpoint Bell 1 must activate", e28.hasCheckpointActivated)

    // Act 2: Walk calmly under ON_JUMP_ABOVE Ceiling #5 (24.3T) -> Double Jump over Reversing #6 & Swing #7 or ride #6 cleanly
    runUntilX(e28, 26.2f * t)
    assertEquals("Calm grounded run keeps ON_JUMP_ABOVE Ceiling #5 ARMED", TrollTrapState.ARMED, e28.trollTraps.first { it.id == 5 }.state)
    stepInputs(e28, frames = 14, right = true, jump = true) // Board Reversing Platform #6 (27.2T)
    waitUntilGrounded(e28, right = false)
    val swing28 = e28.trollTraps.first { it.id == 7 }
    val rev28 = e28.trollTraps.first { it.id == 6 }
    waitUntil(e28, description = { "ch_28 Reversing #6 moves right while Swing #7 clears" }) {
      rev28.x >= 28.4f * t && swing28.x < 29.0f * t
    }
    stepInputs(e28, frames = 14, right = true, jump = true) // Leap onto 32..39T
    waitUntilGrounded(e28, right = true)
    runUntilX(e28, 42.8f * t)

    // Act 3: Cross Yo-Yo #8 (44.8T) inside Monsoon Gust #9 -> wait Rune Beam #10 -> vault Spike #11 -> Sun Gate (54.2T)
    val yoyo28 = e28.trollTraps.first { it.id == 8 }
    waitUntil(e28, description = { "ch_28 Yo-Yo #8 rises into clean jump arc" }) { yoyo28.y <= 11.8f * t }
    doubleJumpRight(e28, firstHold = 12, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e28, right = false)
    if (e28.player.x < 46.8f * t) runUntilX(e28, 46.8f * t)
    val beam28 = e28.trollTraps.first { it.id == 10 }
    waitUntil(e28, description = { "ch_28 Rune Beam #10 enters ARMED pause" }) {
      beam28.state == TrollTrapState.ARMED && beam28.stateTimerFrames < 28
    }
    stepInputs(e28, frames = 14, right = true, jump = true)
    waitUntilGrounded(e28, right = true)
    if (e28.player.x < 51.0f * t) runUntilX(e28, 51.0f * t)
    stepInputs(e28, frames = 15, right = true, jump = true) // Vault Spike #11 into Sun Gate 54.2T
    waitUntilGrounded(e28, right = true)
    if (!e28.isVictorious) runUntilX(e28, 54.8f * t, maxFrames = 120)
    assertEquals(0, e28.deathCount)
    assertTrue("ch_28 real-controller run must reach Sun Gate", e28.isVictorious)

    // 4. ch_29 ("Nothing Is Safe" — The Unexpected Combination)
    val e29 = newEngineFor("ch_29")
    runUntilX(e29, 5.1f * t)
    stepInputs(e29, frames = 16, right = true, jump = true) // Vault Splitting Twin #1 (6.0T) onto 9..15T
    waitUntilGrounded(e29, right = true)
    // Trigger Wall Punch #2 (triggerMinX=10.0T, telegraph=14f) -> jump smoothly over extended punch onto 14.8T
    runUntilX(e29, 10.6f * t)
    val punch29 = e29.trollTraps.first { it.id == 2 }
    assertEquals(TrollTrapState.TELEGRAPH, punch29.state)
    stepInputs(e29, frames = 15, right = true, jump = true)
    waitUntilGrounded(e29, right = true)
    if (e29.player.x < 14.8f * t) runUntilX(e29, 14.8f * t)
    stepInputs(e29, frames = 16, right = true, jump = true) // Clear Fake Safe #3 (15.8..17.6T) onto 18..22T
    waitUntilGrounded(e29, right = true)
    runUntilX(e29, 19.9f * t)
    assertTrue("ch_29 Checkpoint Bell 1 activates", e29.hasCheckpointActivated)

    // Act 2: Climb overhead Arch (24..25T, y=10.6T) over Fake Bell #4 -> sprint cleanly through Pincer #5 + Ceiling #6 combo
    runUntilX(e29, 22.8f * t)
    stepInputs(e29, frames = 18, right = true, jump = true)
    waitUntilGrounded(e29, right = true)
    assertTrue("ch_29 Arch skips Fake Checkpoint #4 cleanly", e29.player.y < 10.6f * t)
    runUntilX(e29, 25.0f * t)
    // Drop onto floor ahead of Pincer #5 (27.2T), trigger telegraph & sprint through before Ceiling #6 slams at frame 16!
    waitUntilGrounded(e29, right = true)
    runUntilX(e29, 34.5f * t)

    // Act 3: Vault Spike #7 + chained Beam #8 -> cross Hungry Floor #9 -> hop Bear Trap #11 -> Sun Gate (54.6T)
    runUntilX(e29, 40.9f * t)
    doubleJumpRight(e29, firstHold = 13, pauseFrames = 2, secondHold = 11) // Clears Spike #7 (41.8T) & chained Beam #8 (44.2T)
    waitUntilGrounded(e29, right = true)
    if (e29.player.x < 47.6f * t) runUntilX(e29, 47.6f * t)
    doubleJumpRight(e29, firstHold = 12, pauseFrames = 2, secondHold = 10) // Clears Hungry Floor #9 (48.6..50.8T) onto 51..57T
    waitUntilGrounded(e29, right = false)
    if (e29.player.x < 51.6f * t) runUntilX(e29, 51.6f * t)
    stepInputs(e29, frames = 14, right = true, jump = true) // Clear Bear Trap #11 (52.4T) into Sun Gate 54.6T
    waitUntilGrounded(e29, right = true)
    if (!e29.isVictorious) runUntilX(e29, 55.2f * t, maxFrames = 120)
    assertEquals(0, e29.deathCount)
    assertTrue("ch_29 real-controller run must reach Sun Gate", e29.isVictorious)

    // 5. ch_30 ("The Fake Exit Returns" — Nightmare Finale, 3 Stages)
    val e30 = newEngineFor("ch_30")
    // Stage 1: Vault Delayed Crumble #8 onto Upper Arch (8..10T, y=10.6T) -> hop over Mirage I (#1) -> pass telegraphed Beam #2 -> CP1 (19.6T)
    runUntilX(e30, 4.9f * t)
    doubleJumpRight(e30, firstHold = 12, pauseFrames = 2, secondHold = 10) // Land onto 8..10T arch (y=10.6T)
    waitUntilGrounded(e30, right = false)
    assertTrue("ch_30 Stage 1 Arch elevates above Mirage I", e30.player.y < 10.6f * t)
    runUntilX(e30, 9.8f * t)
    doubleJumpRight(e30, firstHold = 12, pauseFrames = 2, secondHold = 10) // Vault cleanly overhead Mirage I (11.2T)
    waitUntilGrounded(e30, right = false)
    assertEquals("ch_30 Mirage I (#1) must remain ARMED when vaulted overhead", TrollTrapState.ARMED, e30.trollTraps.first { it.id == 1 }.state)
    runUntilX(e30, 14.3f * t)
    val beam30 = e30.trollTraps.first { it.id == 2 }
    assertEquals(TrollTrapState.TELEGRAPH, beam30.state)
    stepInputs(e30, frames = 15, right = true, jump = true) // Clear Beam #2 onto CP1 (19.6T)
    waitUntilGrounded(e30, right = true)
    runUntilX(e30, 19.6f * t)
    assertTrue("ch_30 Checkpoint Bell 1 activates", e30.hasCheckpointActivated)

    // Stage 2: Climb Stone Bridge (28..31T, y=10.6T) above Ember Surge #9 -> vault Mirage II (#3) -> clear Ceiling #4 -> CP2 (38.6T)
    runUntilX(e30, 26.8f * t)
    stepInputs(e30, frames = 18, right = true, jump = true) // Onto Stone Bridge (28..31T, y=10.6T)
    waitUntilGrounded(e30, right = true)
    assertTrue("ch_30 Stage 2 Stone Bridge clears Ember Basin", e30.player.y < 10.6f * t)
    runUntilX(e30, 30.8f * t)
    doubleJumpRight(e30, firstHold = 12, pauseFrames = 2, secondHold = 10) // Vault overhead Mirage II (34.0T) onto 35.8T
    waitUntilGrounded(e30, right = true)
    runUntilX(e30, 36.0f * t)
    val ceil30 = e30.trollTraps.first { it.id == 4 }
    assertEquals("ch_30 Stage 2 Ceiling #4 must telegraph clearly", TrollTrapState.TELEGRAPH, ceil30.state)
    stepInputs(e30, frames = 14, right = true, jump = true) // Clear Ceiling #4 onto CP2 (38.6T)
    waitUntilGrounded(e30, right = true)
    runUntilX(e30, 42.6f * t)

    // Stage 3: Trigger Relocating Exit #5 (44.0T -> 51.0T) -> trigger Slam Cage #6 & Fleeing Gate #7 (51.0T -> 57.5T) -> leap over Spike #10 -> Sun Gate (57.5T)
    assertEquals(51.0f * t, e30.currentExitX, 2f)
    runUntilX(e30, 49.7f * t)
    val cage30 = e30.trollTraps.first { it.id == 6 }
    val flee30 = e30.trollTraps.first { it.id == 7 }
    waitUntil(e30, maxFrames = 140, description = { "ch_30 Slam Cage #6 lifts after trapping & Fleeing Gate #7 relocates to 57.5T" }) {
      !cage30.isSolid && flee30.state == TrollTrapState.RETIRED
    }
    assertEquals(57.5f * t, e30.currentExitX, 2f)
    runUntilX(e30, 53.7f * t)
    stepInputs(e30, frames = 14, right = true, jump = true) // Clear Spike #10 (55.0T) into final Sun Gate 57.5T
    waitUntilGrounded(e30, right = true)
    if (!e30.isVictorious) runUntilX(e30, 58.0f * t, maxFrames = 120)
    assertEquals(0, e30.deathCount)
    assertTrue("ch_30 Nightmare Finale real-controller run must reach Sun Gate", e30.isVictorious)
  }

  @Test
  fun test02_levels26To30TrapTriggersChainingFairnessAndCollisionRules() {
    val t = World1Levels.TILE_SIZE

    // 1. ch_26: instant Ceiling #1 & syncopated Blink #5/#6 vs different cycle lengths
    val e26 = newEngineFor("ch_26")
    val c1 = e26.trollTraps.first { it.id == 1 }
    e26.readWorldStateLocked {
      e26.player.x = c1.triggerMinX + 8f
      e26.player.y = 11f * t
      e26.player.isGrounded = true
    }
    e26.update()
    assertEquals("ch_26 Ceiling #1 must trigger instantaneously", TrollTrapState.ACTIVE, c1.state)
    val b5 = e26.trollTraps.first { it.id == 5 }
    val b6 = e26.trollTraps.first { it.id == 6 }
    assertTrue("ch_26 Blink #5 & #6 use syncopated phase periods", b5.lockedCycleFrames != b6.lockedCycleFrames)

    // 2. ch_27: Coin #1 triggers Ceiling #1 + chained Spike #2 instantaneously; Coin #5 collapses slab #8
    val e27 = newEngineFor("ch_27")
    val coin1 = e27.coins.first { it.id == 1 }
    e27.readWorldStateLocked {
      e27.player.x = coin1.x - e27.player.collisionWidth * 0.5f
      e27.player.y = coin1.y - e27.player.collisionHeight * 0.5f
    }
    e27.update()
    assertEquals(TrollTrapState.ACTIVE, e27.trollTraps.first { it.id == 1 }.state)
    assertEquals(TrollTrapState.ACTIVE, e27.trollTraps.first { it.id == 2 }.state)

    val coin5 = e27.coins.first { it.id == 5 }
    e27.readWorldStateLocked {
      e27.player.x = coin5.x - e27.player.collisionWidth * 0.5f
      e27.player.y = coin5.y - e27.player.collisionHeight * 0.5f
    }
    e27.update()
    assertFalse("ch_27 Coin #5 silently collapses greedy slab #8", e27.trollTraps.first { it.id == 8 }.isSolid)

    // 3. ch_28: ON_JUMP_ABOVE Ceiling #5 distinguishes grounded run from airborne jump; Stalker #2 fires 0f
    val e28 = newEngineFor("ch_28")
    val jumpCeil = e28.trollTraps.first { it.id == 5 && it.triggerType == TrapTriggerType.ON_JUMP_ABOVE }
    e28.readWorldStateLocked {
      e28.player.x = jumpCeil.triggerMinX + 8f
      e28.player.y = 13f * t - e28.player.collisionHeight
      e28.player.vy = 0f
      e28.player.isGrounded = true
    }
    e28.update()
    assertEquals(TrollTrapState.ARMED, jumpCeil.state)
    e28.readWorldStateLocked {
      e28.player.x = jumpCeil.triggerMinX + 8f
      e28.player.y = 9.0f * t
      e28.player.vy = -8f
      e28.player.isGrounded = false
    }
    e28.update()
    assertEquals("ch_28 high jump triggers ON_JUMP_ABOVE Ceiling #5 instantaneously", TrollTrapState.ACTIVE, jumpCeil.state)

    // 4. ch_29: Pincer #5 telegraphs >=12f and chains Ceiling #6 after 16f; Spike #7 chains Beam #8 (0f, null quip)
    val e29 = newEngineFor("ch_29")
    val pincer = e29.trollTraps.first { it.id == 5 }
    val chainedCeil = e29.trollTraps.first { it.id == 6 }
    e29.readWorldStateLocked {
      e29.player.x = pincer.triggerMinX + 8f
      e29.player.y = 11f * t
      e29.player.isGrounded = true
    }
    e29.update()
    assertEquals(TrollTrapState.TELEGRAPH, pincer.state)
    repeat(34) {
      e29.readWorldStateLocked { e29.player.x = 2f * t; e29.player.y = 11f * t }
      e29.update()
    }
    assertEquals("ch_29 Pincer #5 chains center Ceiling #6", TrollTrapState.ACTIVE, chainedCeil.state)

    val beam8 = e29.trollTraps.first { it.id == 8 }
    assertEquals(TrollTrapType.TELEGRAPHED_RUNE_BEAM, beam8.type)
    assertEquals(7, beam8.triggerSourceTrapId)
    assertEquals(0, beam8.telegraphDurationFrames)
    assertNull(beam8.quipPopup)

    // 5. ch_30: Relocating #5 -> Slam Cage #6 -> Fleeing Gate #7 & telegraphed Forge/Corridor rules
    val e30 = newEngineFor("ch_30")
    val reloc5 = e30.trollTraps.first { it.id == 5 && it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
    assertEquals(0, reloc5.lockedTelegraphDurationFrames)
    val cage6 = e30.trollTraps.first { it.id == 6 && it.type == TrollTrapType.EXIT_SLAM_CAGE }
    assertTrue("ch_30 Cage #6 telegraphs before slamming", cage6.lockedTelegraphDurationFrames >= 12)
    val flee7 = e30.trollTraps.first { it.id == 7 && it.type == TrollTrapType.FLEEING_SUN_GATE }
    assertTrue("ch_30 Fleeing Gate #7 telegraphs before escaping", flee7.lockedTelegraphDurationFrames >= 6)
  }

  @Test
  fun test03_doubleJumpOptionalRoutesDeathRetryAndCheckpointRollback26To30() {
    val t = World1Levels.TILE_SIZE

    // 1. Checkpoints are cleanly skippable on ch_26 & ch_29 for NO_CHECKPOINT mastery
    for (cid in listOf("ch_26", "ch_29")) {
      val e = newEngineFor(cid)
      val bell = e.tiles.first { it.type == TileType.CHECKPOINT_BELL }
      e.readWorldStateLocked {
        e.player.x = bell.x - 1.5f * t
        e.player.y = bell.y + bell.height - e.player.collisionHeight
        e.player.isGrounded = true
      }
      e.update()
      stepInputs(e, frames = 16, right = true, jump = true)
      waitUntilGrounded(e, right = true)
      assertFalse("$cid Checkpoint Bell must be skippable for NO_CHECKPOINT mastery", e.hasCheckpointActivated)
    }

    // 2. ch_28 Double Jump precision & zero-coin completion feasibility check (NO_COINS mastery)
    assertEquals(MasteryObjectiveKind.NO_COINS, MasteryCatalog.specFor("ch_28")!!.objectives[2].kind)
    val e28NoCoins = newEngineFor("ch_28")
    // Verify Double Jump clears Stalker + Temp Vanish #3 & #4 gap cleanly without touching Coin #2 (13.8T, 10.8T) or Coin #5
    e28NoCoins.readWorldStateLocked {
      e28NoCoins.player.x = 12.2f * t
      e28NoCoins.player.y = 13f * t - e28NoCoins.player.collisionHeight
      e28NoCoins.player.isGrounded = true
    }
    stepInputs(e28NoCoins, frames = 14, right = true, jump = true)
    doubleJumpRight(e28NoCoins, firstHold = 1, pauseFrames = 2, secondHold = 10)
    waitUntilGrounded(e28NoCoins, right = true)
    assertTrue("ch_28 Double Jump clears #4 gap to 17..22T", e28NoCoins.player.x >= 17.0f * t)

    // 3. Full checkpoint snapshot, rollback, idle checkpoint safety & instant retry across ALL ch_26..ch_30
    for (levelId in 26..30) {
      val cid = "ch_%02d".format(levelId)
      val engine = newEngineFor(cid)
      val bell = engine.tiles.first { it.type == TileType.CHECKPOINT_BELL }

      // Collect safe pre-checkpoint coin (use Coin #2 on ch_27 so Coin #1 trap test stays clean, else Coin #1)
      val safePreCoin = if (levelId == 27) engine.coins.first { it.id == 2 } else engine.coins.first { it.id == 1 }
      engine.readWorldStateLocked {
        engine.player.x = safePreCoin.x - engine.player.collisionWidth * 0.5f
        engine.player.y = safePreCoin.y - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      assertTrue("$cid pre-checkpoint coin must collect", safePreCoin.isCollected)

      // Bind Checkpoint Bell 1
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

      // Collect post-checkpoint Coin #5 & activate a post-checkpoint non-timer trap
      val coin5 = engine.coins.first { it.id == 5 }
      engine.readWorldStateLocked {
        engine.player.x = coin5.x - engine.player.collisionWidth * 0.5f
        engine.player.y = coin5.y - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      assertTrue("$cid post-checkpoint Coin #5 must collect", coin5.isCollected)

      val postTrap = engine.trollTraps.last { it.x >= bell.x && it.triggerType != TrapTriggerType.ON_TIMER_CYCLE }
      postTrap.state = TrollTrapState.RETIRED

      val relocGate = engine.trollTraps.firstOrNull { it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
      if (relocGate != null) {
        engine.readWorldStateLocked {
          engine.player.x = (relocGate.triggerMinX + relocGate.triggerMaxX) * 0.5f
          engine.player.y = 11f * t
        }
        engine.update()
        assertTrue("$cid Relocating gate fires before death", relocGate.hasRelocated)
      }

      // Trigger death & verify clean checkpoint rollback
      engine.startDeathSequence("OUCH!", "batch6_rollback_$cid")
      repeat(ChaosGameEngine.DEFAULT_DEATH_ANIM_FRAMES + 2) {
        if (engine.isDying) engine.update()
      }
      assertFalse("$cid death respawn must complete", engine.isDying)
      assertEquals(1, engine.deathCount)
      assertEquals(cpX, engine.player.x, 4f)
      assertTrue("$cid pre-checkpoint coin persists", safePreCoin.isCollected)
      assertFalse("$cid post-checkpoint Coin #5 rolls back", coin5.isCollected)
      assertEquals("$cid post-checkpoint trap resets ARMED", TrollTrapState.ARMED, postTrap.state)
      if (relocGate != null) assertFalse("$cid Relocating gate restores on rollback", relocGate.hasRelocated)
      assertEquals("$cid exit X restores on rollback", engine.level.exitX, engine.currentExitX, 1f)

      // Idle safety at checkpoint
      repeat(20) { engine.update() }
      assertEquals("$cid idle at checkpoint must never spawn-kill", 1, engine.deathCount)

      // Instant full retry resets cleanly
      engine.resetCurrentChallenge()
      assertFalse("$cid instant retry clears checkpoint", engine.hasCheckpointActivated)
      assertEquals(engine.level.spawnX, engine.player.x, 1f)
      assertTrue("$cid instant retry resets coins", engine.coins.none { it.isCollected })
      assertTrue("$cid instant retry resets traps ARMED", engine.trollTraps.all {
        it.state == TrollTrapState.ARMED && !it.hasRelocated && it.activationCount == 0
      })
      assertEquals(engine.level.exitX, engine.currentExitX, 1f)
    }
  }

  @Test
  fun test04_campaignProgressionCh26ToCh31MasteryAndSaveSchemaV3RoundTrip() {
    val repo = SaveRepository(app)
    val ch26 = ChallengeCatalog.findById("ch_26")!!
    val completed1To25 = (1..25).map { "ch_%02d".format(it) }.toSet()
    val seedRecords = (1..25).associate { idx ->
      val id = "ch_%02d".format(idx)
      id to ChallengeRecord(
          challengeId = id,
          completed = true,
          bestTimeMs = 12_000L + idx * 350L,
          bestScore = 950,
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
            activeChallengeId = ch26.challengeId,
            activeChallengeSeed = ch26.challengeSeed,
            activeConfigVersion = ch26.configVersion,
            activeAdaptiveTier = AdaptiveTier.STANDARD,
            currentChallengeDeaths = 0,
            completedChallengeIds = completed1To25,
            challengeRecords = seedRecords,
            cumulativeRunTimerMs = 310_000L,
            cumulativeDeaths = 18,
            cumulativeScore = 23_750,
            bestRunTimeMs = 0L,
            bestRunScore = 0,
            bestRunLeastDeaths = -1
        ),
        syncCommit = true
    )

    val vm = GameStateViewModel(app)
    assertEquals(26, vm.highestUnlockedOrderIndex.value)
    assertEquals("ch_26", vm.activeCampaignChallengeId.value)
    assertTrue(vm.isChallengeUnlocked("ch_26"))
    assertFalse("ch_27 must remain locked before ch_26 clear", vm.isChallengeUnlocked("ch_27"))
    assertFalse("ch_31 must remain locked before ch_30 clear", vm.isChallengeUnlocked("ch_31"))

    // 1. Continuous campaign resume on ch_26 -> auto-advances to ch_27 & unlocks ch_27
    vm.startOrContinueContinuousRun()
    assertEquals("ch_26", vm.gameEngine?.activeChallengeId)
    completeActiveStage(vm.gameEngine!!)
    assertEquals(27, vm.highestUnlockedOrderIndex.value)
    assertTrue(vm.isChallengeUnlocked("ch_27"))
    assertFalse(vm.isChallengeUnlocked("ch_28"))
    assertEquals("ch_27", vm.gameEngine?.activeChallengeId)

    // 2. Single-stage & NEXT LEVEL progression ch_27 -> ch_28 -> ch_29 -> ch_30 -> ch_31
    for (levelId in 27..30) {
      val cid = "ch_%02d".format(levelId)
      assertTrue(vm.startCampaignLevel(cid, enforceUnlock = true))
      completeActiveStage(vm.gameEngine!!)
      val nextIdx = levelId + 1
      assertEquals(nextIdx, vm.highestUnlockedOrderIndex.value)
      assertTrue(vm.isChallengeUnlocked("ch_%02d".format(nextIdx)))
      assertTrue("NEXT LEVEL flow advances to ch_%02d".format(nextIdx), vm.startNextCampaignLevel())
    }
    assertEquals("ch_31", vm.gameEngine?.activeChallengeId)
    assertEquals(31, vm.highestUnlockedOrderIndex.value)

    // Cold restart & Save Schema v3 round-trip check
    val restarted = GameStateViewModel(app)
    val loaded = repo.loadContinuousRunState()
    assertEquals(SaveRepository.SAVE_SCHEMA_VERSION, loaded.schemaVersion)
    assertEquals(31, restarted.highestUnlockedOrderIndex.value)
    assertEquals("ch_31", restarted.activeCampaignChallengeId.value)
    for (idx in 1..30) {
      val id = "ch_%02d".format(idx)
      assertTrue(restarted.isChallengeUnlocked(id))
      assertTrue(loaded.completedChallengeIds.contains(id))
      assertNotNull(loaded.challengeRecords[id])
    }
    assertEquals(MasteryObjectiveKind.NO_CHECKPOINT, MasteryCatalog.specFor("ch_26")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.MIN_SCORE, MasteryCatalog.specFor("ch_27")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_COINS, MasteryCatalog.specFor("ch_28")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_CHECKPOINT, MasteryCatalog.specFor("ch_29")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.MIN_SCORE, MasteryCatalog.specFor("ch_30")!!.objectives[2].kind)
    assertEquals(seedRecords["ch_25"]!!.bestTimeMs, loaded.challengeRecords["ch_25"]!!.bestTimeMs)
  }

  @Test
  fun test05_strictPreservationCh01ToCh25AndCh31ToCh200CharactersAndFairness() {
    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
    assertEquals(4, PlayableCharacter.entries.size)
    assertEquals(6.5f, ChaosGameEngine.MAX_RUN_SPEED, 0.0001f)
    assertEquals(-13.2f, ChaosGameEngine.JUMP_IMPULSE, 0.0001f)
    assertEquals(-11.4f, ChaosGameEngine.DOUBLE_JUMP_IMPULSE, 0.0001f)
    assertEquals(0.58f, ChaosGameEngine.GRAVITY, 0.0001f)
    assertEquals(48f, World1Levels.TILE_SIZE, 0.0001f)

    // Verify Batch 6 preserved titles
    assertEquals("No Time to React", NightmareChallenges25To28.buildChallenge25().title)
    assertEquals("The Ceiling Wants You", NightmareChallenges25To28.buildChallenge26().title)
    assertEquals("Coin of Betrayal", NightmareChallenges25To28.buildChallenge27().title)
    assertEquals("The Moving Nightmare", NightmareChallenges25To28.buildChallenge28().title)
    assertEquals("Nothing Is Safe", NightmareBrutalChallenges29To32.buildChallenge29().title)
    assertEquals("The Fake Exit Returns", NightmareBrutalChallenges29To32.buildChallenge30().title)
    assertEquals("Chain Reaction", NightmareBrutalChallenges29To32.buildChallenge31().title)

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
