package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeRecord
import com.example.data.ContinuousRunPersistedState
import com.example.data.DifficultyTier
import com.example.data.LevelTheme
import com.example.data.PlayableCharacter
import com.example.data.SaveRepository
import com.example.data.TileType
import com.example.data.TrapBehaviorCategory
import com.example.data.TrollTrapState
import com.example.data.TrollTrapType
import com.example.data.World1Levels
import com.example.engine.ChaosGameEngine
import com.example.engine.TrapFairnessPolicy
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
 * Batch 2 Regression Suite (Levels 6–10: Progressive Difficulty & Player Retention):
 * 1. Full controller-driven zero-death playthroughs & jump envelope reachability for ch_06..ch_10.
 * 2. Distinct mechanic triggers & fair collision/safe-zone boundaries for ch_06..ch_10.
 * 3. Double Jump physics behavior, Checkpoint rollback, and full Retry trap/exit/coin restoration across ch_06..ch_10.
 * 4. Sequential campaign progression ch_06 -> ch_10 -> ch_11 and Save Schema v3 compatibility.
 * 5. Strict preservation of Levels 1–5, Levels 11–200, 4 playable characters, and TrapFairnessPolicy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Batch2Levels6To10RegressionTest {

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

  private fun newEngineFor(
      challengeId: String,
      tier: AdaptiveTier = AdaptiveTier.STANDARD,
      character: PlayableCharacter = PlayableCharacter.AARAV
  ): ChaosGameEngine {
    val config = ChallengeCatalog.createLockedConfig(challengeId, tier)!!
    return ChaosGameEngine(
        level = config.levelDefinition,
        audioEngine = ProceduralAudioEngine(context = null),
        lockedChallengeConfig = config,
        initialSelectedCharacter = character
    )
  }

  private fun stepInputs(
      engine: ChaosGameEngine,
      frames: Int,
      right: Boolean = false,
      left: Boolean = false,
      jump: Boolean = false,
      stopOnWin: Boolean = true,
      allowDeath: Boolean = false
  ) {
    val startDeaths = engine.deathCount
    val startX = engine.player.x
    val startY = engine.player.y
    val startGrounded = engine.player.isGrounded
    engine.inputRight = right
    engine.inputLeft = left
    engine.inputJump = jump
    for (i in 0 until frames) {
      if (stopOnWin && engine.isVictorious) break
      if (engine.isDying || engine.deathCount > startDeaths) {
        if (!allowDeath) {
          assertFalse(
              "${engine.activeChallengeId} died during stepInputs (started x=${startX / t}T, y=${startY / t}T, grounded=$startGrounded) at x=${engine.player.x / t}T, y=${engine.player.y / t}T, cause=${engine.lastDeathCauseKey}",
              true
          )
        }
        break
      }
      engine.update()
      if (!allowDeath && (engine.isDying || engine.deathCount > startDeaths)) {
        assertFalse(
            "${engine.activeChallengeId} died during stepInputs frame $i (started x=${startX / t}T, y=${startY / t}T, grounded=$startGrounded) at x=${engine.player.x / t}T, y=${engine.player.y / t}T, cause=${engine.lastDeathCauseKey}",
            true
        )
      }
    }
  }

  private fun runUntilX(
      engine: ChaosGameEngine,
      targetX: Float,
      jump: Boolean = false,
      maxFrames: Int = 260
  ) {
    val startDeaths = engine.deathCount
    engine.inputLeft = false
    engine.inputRight = true
    engine.inputJump = jump
    var frames = 0
    while (engine.player.x < targetX &&
        frames < maxFrames &&
        !engine.isDying &&
        engine.deathCount == startDeaths &&
        !engine.isVictorious) {
      engine.update()
      frames++
    }
    assertFalse(
        "${engine.activeChallengeId} died running toward ${targetX / t}T (at x=${engine.player.x / t}T, cause=${engine.lastDeathCauseKey})",
        engine.isDying || engine.deathCount > startDeaths
    )
    assertTrue(
        "${engine.activeChallengeId} timed out running toward ${targetX / t}T (at x=${engine.player.x / t}T)",
        engine.player.x >= targetX || engine.isVictorious
    )
  }

  private fun waitUntilGrounded(
      engine: ChaosGameEngine,
      right: Boolean = true,
      left: Boolean = false,
      maxFrames: Int = 180
  ) {
    val startDeaths = engine.deathCount
    var frames = 0
    while (!engine.player.isGrounded &&
        !engine.isDying &&
        engine.deathCount == startDeaths &&
        !engine.isVictorious &&
        frames < maxFrames) {
      stepInputs(engine, frames = 1, right = right, left = left, jump = false)
      frames++
    }
    assertFalse(
        "${engine.activeChallengeId} died waiting to land (x=${engine.player.x / t}T, y=${engine.player.y / t}T, cause=${engine.lastDeathCauseKey})",
        engine.isDying || engine.deathCount > startDeaths
    )
    assertTrue(
        "${engine.activeChallengeId} timed out waiting to land (x=${engine.player.x / t}T, y=${engine.player.y / t}T)",
        engine.player.isGrounded || engine.isVictorious
    )
  }

  private fun waitUntil(
      engine: ChaosGameEngine,
      maxFrames: Int = 260,
      description: () -> String,
      condition: () -> Boolean
  ) {
    val startDeaths = engine.deathCount
    var frames = 0
    while (!condition() &&
        !engine.isDying &&
        engine.deathCount == startDeaths &&
        !engine.isVictorious &&
        frames < maxFrames) {
      stepInputs(engine, frames = 1)
      frames++
    }
    assertFalse(
        "${engine.activeChallengeId} died waiting for ${description()} at x=${engine.player.x / t}T",
        engine.isDying || engine.deathCount > startDeaths
    )
    assertTrue(
        "${engine.activeChallengeId} timed out waiting for ${description()} at x=${engine.player.x / t}T",
        condition()
    )
  }

  private fun completeActiveStage(engine: ChaosGameEngine) {
    val startingChallengeId = engine.activeChallengeId
    var safety = 0
    while (!engine.isVictorious && engine.activeChallengeId == startingChallengeId && safety < 8) {
      for (trap in engine.trollTraps) {
        if (trap.type == TrollTrapType.RELOCATING_EXIT_DOOR && !trap.hasRelocated) {
          engine.readWorldStateLocked {
            engine.player.x = (trap.triggerMinX + trap.triggerMaxX) * 0.5f - engine.player.collisionWidth * 0.5f
            engine.player.y = (trap.triggerMinY + trap.triggerMaxY) * 0.5f - engine.player.collisionHeight * 0.5f
          }
          engine.update()
        } else if (trap.type == TrollTrapType.FLEEING_SUN_GATE && trap.activationCount < trap.maxActivations) {
          engine.readWorldStateLocked {
            engine.player.x = trap.x + trap.width * 0.5f - engine.player.collisionWidth * 0.5f
            engine.player.y = trap.y + trap.height - engine.player.collisionHeight
            engine.player.isGrounded = true
          }
          repeat(16) { engine.update() }
        }
      }
      engine.readWorldStateLocked {
        val gate = engine.tiles.first { it.type == TileType.SUN_GATE }
        engine.player.x = gate.x + gate.width * 0.5f - engine.player.collisionWidth * 0.5f
        engine.player.y = gate.y + gate.height - engine.player.collisionHeight
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.isGrounded = true
      }
      engine.update()
      safety++
    }
    assertTrue(
        "$startingChallengeId must complete cleanly at SUN_GATE",
        engine.isVictorious || engine.activeChallengeId != startingChallengeId
    )
  }

  @Test
  fun test01_levels6To10JumpEnvelopeAndFullControllerZeroDeathPlaythroughs() {
    // 1. Verify physics jump envelope supports Levels 6–10 spans cleanly
    // Single jump peak height (~150px = 3.1T); double jump peak (~262px = 5.45T)
    val singleApexHeight = (ChaosGameEngine.JUMP_IMPULSE * ChaosGameEngine.JUMP_IMPULSE) / (2f * ChaosGameEngine.GRAVITY)
    val doubleApexBoost = (ChaosGameEngine.DOUBLE_JUMP_IMPULSE * ChaosGameEngine.DOUBLE_JUMP_IMPULSE) / (2f * ChaosGameEngine.GRAVITY)
    assertTrue("Single jump height ($singleApexHeight) must clear >= 2.8T steps", singleApexHeight >= 2.8f * t)
    assertTrue("Double jump combined climb ($singleApexHeight + $doubleApexBoost) must exceed 5.0T", singleApexHeight + doubleApexBoost >= 5.0f * t)

    // Verify all 5 levels have distinct themes and 5 coins + 1 Checkpoint Bell each
    val expectedThemes = mapOf(
        "ch_06" to LevelTheme.WHISPERING_WOODS,
        "ch_07" to LevelTheme.HOLLOW_OF_ECHOES,
        "ch_08" to LevelTheme.MONSOON_RUN,
        "ch_09" to LevelTheme.RUINS_OF_LOST_KING,
        "ch_10" to LevelTheme.TEMPLE_OF_LAST_LIGHT
    )
    for ((cid, expectedTheme) in expectedThemes) {
      val lvl = ChallengeCatalog.findById(cid)!!.buildLevel(DifficultyTier.NORMAL)
      assertEquals("$cid theme must match curated progression", expectedTheme, lvl.theme)
      assertEquals("$cid must have 5 coins", 5, lvl.coins.size)
      assertEquals("$cid must have 1 Checkpoint Bell", 1, lvl.tiles.count { it.type == TileType.CHECKPOINT_BELL })
      assertTrue("$cid parTimeSeconds must be generous enough for steady play", lvl.parTimeSeconds in 26..35)
    }

    // 2. End-to-end real controller zero-death run: ch_06 ("The Cracking Road")
    val e6 = newEngineFor("ch_06")
    runUntilX(e6, 3.0f * t)
    stepInputs(e6, frames = 22, right = true, jump = true) // Clear opening Disappearing Floor (4..5T) onto tile 6T
    waitUntilGrounded(e6, right = false)
    runUntilX(e6, 7.3f * t) // Step onto Split Bridge #1 left wing (7..11T)
    stepInputs(e6, frames = 14, right = true, jump = true) // Hop Split Bridge center gap onto right wing / Mid Terrace lip (<11.4T)
    waitUntilGrounded(e6, right = false)
    // Wait briefly so Split-Bridge-chained #6 (12.2T) fires and retires, then hop past False Wall (15.0T) onto Phantom Ledge #1
    val ch06Spike6 = e6.trollTraps.first { it.id == 6 }
    waitUntil(e6, maxFrames = 140, description = { "ch_06 #6 retired" }) { ch06Spike6.state == TrollTrapState.RETIRED }
    runUntilX(e6, 15.0f * t) // walks smoothly right through harmless FALSE_PATH_WALL!
    stepInputs(e6, frames = 16, right = true, jump = true) // onto Phantom Ledge #1 (16.4..19.0T)
    waitUntilGrounded(e6, right = true)
    stepInputs(e6, frames = 18, right = true, jump = true) // jump immediately onto Phantom Ledge #2 (20.2..22.8T)
    waitUntilGrounded(e6, right = true)
    stepInputs(e6, frames = 22, right = true, jump = true) // reach Checkpoint Sanctuary (24..28T)
    waitUntilGrounded(e6, right = false)
    val ch06Ceiling12 = e6.trollTraps.first { it.id == 12 }
    runUntilX(e6, 25.5f * t) // ring Checkpoint Bell while staying behind #12 or after #12 lands? Wait: #12 is at 24.4T!
    // Verify checkpoint is activated and step-over ledge (27.1T) clears Bear Trap #17 cleanly
    assertTrue("ch_06 Checkpoint Bell must activate along route", e6.hasCheckpointActivated)
    runUntilX(e6, 26.2f * t)
    stepInputs(e6, frames = 22, right = true, jump = true) // onto step-over stone (27.1T, Y=11.0T) above Bear Trap #17
    waitUntilGrounded(e6, right = false)
    runUntilX(e6, 28.0f * t)
    stepInputs(e6, frames = 18, right = true, jump = true) // onto Split Bridge #2
    waitUntilGrounded(e6, right = true)
    stepInputs(e6, frames = 22, right = true, jump = true) // onto Stone Pier (34..36T)
    waitUntilGrounded(e6, right = false)
    // Jump cleanly over Pier Trap #9 at 35.2T onto Phantom Ledge #3 -> Exit Sanctum
    val ch06Spike9 = e6.trollTraps.first { it.id == 9 }
    waitUntil(e6, maxFrames = 120, description = { "ch_06 #9 retired" }) { ch06Spike9.state == TrollTrapState.RETIRED }
    runUntilX(e6, 35.8f * t)
    stepInputs(e6, frames = 16, right = true, jump = true) // onto Phantom Ledge #3 (36.8..39.4T)
    waitUntilGrounded(e6, right = true)
    stepInputs(e6, frames = 22, right = true, jump = true) // vault disappearing threshold (40..41.6T) onto 42T
    waitUntilGrounded(e6, right = false)
    runUntilX(e6, 44.2f * t) // trigger Relocating Exit #13 -> 47.6T
    assertEquals(47.6f * t, e6.currentExitX, 1f)
    runUntilX(e6, 45.0f * t)
    stepInputs(e6, frames = 22, right = true, jump = true) // hop chained #14 spike cleanly into relocated Sun Gate
    waitUntilGrounded(e6, right = true)
    if (!e6.isVictorious) runUntilX(e6, 48.2f * t, jump = false, maxFrames = 60)
    assertEquals(0, e6.deathCount)
    assertTrue("ch_06 end-to-end playthrough must win cleanly", e6.isVictorious)

    // 3. End-to-end real controller zero-death run: ch_07 ("Tilted Trouble")
    val e7 = newEngineFor("ch_07")
    runUntilX(e7, 4.1f * t)
    stepInputs(e7, frames = 22, right = true, jump = true) // jump early over disappearing edge (5T) onto Plank #1 (6..9.6T)
    waitUntilGrounded(e7, right = true)
    stepInputs(e7, frames = 20, right = true, jump = true) // onto Chase Terrace #1 (10..18T)
    waitUntilGrounded(e7, right = false)
    runUntilX(e7, 12.2f * t) // triggers Trailing Spike #2
    stepInputs(e7, frames = 14, right = true, jump = true) // climb onto Safe Perch (13.5..15.5T, Y=11.3T)
    waitUntilGrounded(e7, right = false)
    val ch07Spike2 = e7.trollTraps.first { it.id == 2 }
    waitUntil(e7, maxFrames = 220, description = { "ch_07 #2 passes below perch" }) {
      ch07Spike2.x >= 16.8f * t || ch07Spike2.state == TrollTrapState.RETIRED
    }
    stepInputs(e7, frames = 16, right = true, jump = true) // hop from perch across False Wall (17.8T) toward Plank #2
    waitUntilGrounded(e7, right = false)
    runUntilX(e7, 18.0f * t)
    stepInputs(e7, frames = 8, right = true, jump = true) // step-up hop onto Plank #2 left tip (avoiding #12 zone)
    waitUntilGrounded(e7, right = true)
    stepInputs(e7, frames = 18, right = true, jump = false) // run cleanly across Tilting Plank #2 onto Checkpoint Sanctuary
    if (!e7.player.isGrounded) waitUntilGrounded(e7, right = true)
    runUntilX(e7, 24.8f * t) // ring Checkpoint Bell (24.5T)
    assertTrue("ch_07 Checkpoint Bell must activate", e7.hasCheckpointActivated)
    runUntilX(e7, 29.0f * t)
    stepInputs(e7, frames = 12, right = true, jump = true) // hop cleanly over Betrayal Spike #14 at 30.0T onto ~31.3T
    waitUntilGrounded(e7, right = true)
    runUntilX(e7, 31.6f * t) // wake Trailing Spike #4 & Rolling Boulder #15
    stepInputs(e7, frames = 14, right = true, jump = true) // climb onto Safe Overhead Alcove (33.0..35.2T, Y=11.2T)
    waitUntilGrounded(e7, right = false)
    val ch07Spike4 = e7.trollTraps.first { it.id == 4 }
    val ch07Boulder = e7.trollTraps.first { it.id == 15 }
    val ch07Ceiling6 = e7.trollTraps.first { it.id == 6 }
    waitUntil(e7, maxFrames = 320, description = { "ch_07 spike #4, boulder & ceiling #6 cleared" }) {
      ch07Spike4.state == TrollTrapState.RETIRED &&
          ch07Boulder.state == TrollTrapState.RETIRED &&
          ch07Ceiling6.state == TrollTrapState.RETIRED
    }
    runUntilX(e7, 35.4f * t, jump = false) // step off overhead alcove onto ground ahead of fallen Ceiling #6 (36.4T)
    waitUntilGrounded(e7, right = false)
    stepInputs(e7, frames = 16, right = true, jump = true) // vault fallen Ceiling #6 block (36.4T) onto ~38.4T
    waitUntilGrounded(e7, right = true)
    runUntilX(e7, 39.8f * t)
    stepInputs(e7, frames = 14, right = true, jump = true) // hop onto Tilting Plank #3 (41..44.5T)
    waitUntilGrounded(e7, right = true)
    runUntilX(e7, 52.2f * t, jump = false, maxFrames = 240)
    assertEquals(0, e7.deathCount)
    assertTrue("ch_07 end-to-end playthrough must win cleanly", e7.isVictorious)

    // 4. End-to-end real controller zero-death run: ch_08 ("The Runaway Floor")
    val e8 = newEngineFor("ch_08")
    runUntilX(e8, 3.1f * t)
    stepInputs(e8, frames = 22, right = true, jump = true) // jump over Disappearing Edge (4..5.6T) onto Yo-Yo Lift #1 (6.5T)
    waitUntilGrounded(e8, right = false)
    runUntilX(e8, 8.4f * t)
    stepInputs(e8, frames = 22, right = true, jump = true) // leap onto Evasive Platform #1 -> lands either on Evasive or lower safe stone + Bounce #15
    waitUntilGrounded(e8, right = true)
    if (e8.player.x < 14.8f * t) {
      runUntilX(e8, 12.6f * t)
      stepInputs(e8, frames = 20, right = true, jump = true) // clear onto Mid Island (15..19T)
      waitUntilGrounded(e8, right = true)
    }
    // Wait for #16 Rolling Boulder to telegraph & sweep while perched on Mid Island hop stone (16.0..17.3T, Y=11.3T)
    runUntilX(e8, 15.2f * t)
    stepInputs(e8, frames = 20, right = true, jump = true)
    waitUntilGrounded(e8, right = false)
    val ch08Boulder16 = e8.trollTraps.first { it.id == 16 }
    waitUntil(e8, maxFrames = 160, description = { "ch_08 boulder #16 retired" }) {
      ch08Boulder16.state == TrollTrapState.RETIRED
    }
    val ch08Spike11 = e8.trollTraps.first { it.id == 11 }
    runUntilX(e8, 19.0f * t)
    // Board Yo-Yo Lift #2 cleanly at mid-height (above decoy Hungry Floor #17), ride near top, then jump to Checkpoint Sanctuary
    val yoyo2 = e8.trollTraps.first { it.id == 3 }
    waitUntil(e8, maxFrames = 180, description = { "ch_08 Yo-Yo #2 at boarding height" }) {
      yoyo2.y in 11.2f * t..12.3f * t && ch08Spike11.state != TrollTrapState.ACTIVE
    }
    stepInputs(e8, frames = 12, right = true, jump = true)
    waitUntilGrounded(e8, right = false)
    waitUntil(e8, maxFrames = 150, description = { "ch_08 Yo-Yo #2 near top for dismount" }) {
      yoyo2.y <= 11.5f * t
    }
    stepInputs(e8, frames = 22, right = true, jump = true) // jump cleanly onto Checkpoint Sanctuary (24..27T)
    waitUntilGrounded(e8, right = true)
    runUntilX(e8, 26.8f * t) // rings Checkpoint Bell (25.0T) & pops harmless mirage #18!
    assertTrue("ch_08 Checkpoint Bell must activate", e8.hasCheckpointActivated)
    stepInputs(e8, frames = 14, right = true, jump = true) // land safely on backup stone left edge (~29.2T) ahead of Spike #7 (29.9T)
    waitUntilGrounded(e8, right = false)
    val ch08Spike7 = e8.trollTraps.first { it.id == 7 }
    waitUntil(e8, maxFrames = 120, description = { "ch_08 backup spike #7 cleared" }) {
      ch08Spike7.state == TrollTrapState.RETIRED
    }
    runUntilX(e8, 30.6f * t)
    val yoyo3 = e8.trollTraps.first { it.id == 5 }
    waitUntil(e8, maxFrames = 180, description = { "ch_08 Yo-Yo #3 ready" }) {
      yoyo3.y in 11.4f * t..12.6f * t
    }
    assertTrue(
        "ch_08 before yoyo3 jump: x=${e8.player.x / t}T y=${e8.player.y / t}T grounded=${e8.player.isGrounded} coyote=${e8.player.coyoteTimer}",
        e8.player.isGrounded
    )
    stepInputs(e8, frames = 22, right = true, jump = true) // cross pit onto Yo-Yo #3 (34.4..36.9T)
    stepInputs(e8, frames = 10, right = true, jump = false)
    waitUntilGrounded(e8, right = false)
    waitUntil(e8, maxFrames = 150, description = { "ch_08 Yo-Yo #3 near top" }) {
      yoyo3.y <= 11.5f * t
    }
    stepInputs(e8, frames = 16, right = true, jump = true) // onto Exit Sanctum (38..44T) -> skip high optional Coin #5
    waitUntilGrounded(e8, right = true)
    assertTrue("ch_08 should land on Exit Sanctum (>=38T) after Yo-Yo #3, got x=${e8.player.x / t}T, y=${e8.player.y / t}T", e8.player.x >= 38.0f * t)
    runUntilX(e8, 42.5f * t, jump = false, maxFrames = 140)
    assertEquals(0, e8.deathCount)
    assertTrue("ch_08 end-to-end playthrough must win cleanly", e8.isVictorious)

    // 5. End-to-end real controller zero-death run: ch_09 ("The Fake Finish")
    val e9 = newEngineFor("ch_09")
    runUntilX(e9, 3.0f * t)
    stepInputs(e9, frames = 22, right = true, jump = true) // clear Split Bridge (4..5T)
    waitUntilGrounded(e9, right = false)
    runUntilX(e9, 6.1f * t) // passes harmless Decoy #16 ("JUST PAINT!") safely!
    stepInputs(e9, frames = 14, right = true, jump = true) // onto step stone (7..8.5T, Y=11.4T)
    waitUntilGrounded(e9, right = false)
    stepInputs(e9, frames = 18, right = true, jump = true) // vault cleanly OVER lethal Fake Exit #1 (9.0..12.2T) onto ~13.2T
    waitUntilGrounded(e9, right = true)
    runUntilX(e9, 13.0f * t)
    stepInputs(e9, frames = 18, right = true, jump = true) // cross Pit 14T onto Checkpoint Sanctuary (15..23T)
    waitUntilGrounded(e9, right = false)
    runUntilX(e9, 15.1f * t)
    stepInputs(e9, frames = 12, right = true, jump = true) // step-over ledge (16.1..17.4T, Y=11.1T) above Fake Bell #2
    waitUntilGrounded(e9, right = false)
    runUntilX(e9, 21.0f * t) // touches non-lethal spring #14 (or runs cleanly) to ring Real Checkpoint Bell (20.5T)
    waitUntilGrounded(e9, right = true)
    assertTrue("ch_09 Checkpoint Bell must activate", e9.hasCheckpointActivated)
    runUntilX(e9, 25.0f * t) // Slam Cage #3 closes (25.4..28.2T) & Reversing Saw #12 triggers at 31.4T
    val slamCage = e9.trollTraps.first { it.id == 3 }
    waitUntil(e9, maxFrames = 140, description = { "ch_09 Slam Cage #3 opened & Ceiling #5 settled" }) {
      slamCage.state == TrollTrapState.RETIRED && e9.trollTraps.first { it.id == 5 }.state == TrollTrapState.RETIRED
    }
    // Hop onto elevated perch outside cage (29.0..30.3T, Y=10.8T) so Reversing Saw #12 sweeps harmlessly underneath
    runUntilX(e9, 27.0f * t)
    stepInputs(e9, frames = 16, right = true, jump = true)
    waitUntilGrounded(e9, right = false)
    assertTrue("ch_09 should land atop elevated perch (29.0..30.3T, Y=10.8T)", e9.player.y < 10.5f * t)
    waitUntil(e9, maxFrames = 180, description = { "ch_09 Reversing Saw #12 retired" }) {
      e9.trollTraps.first { it.id == 12 }.state == TrollTrapState.RETIRED
    }
    stepInputs(e9, frames = 16, right = true, jump = true) // hop cleanly past settled Ceiling #5 (30.8..31.8T)
    waitUntilGrounded(e9, right = true)
    runUntilX(e9, 34.0f * t) // Trigger Fleeing Sun Gate Hop #1 (34.0T -> 39.2T)
    waitUntil(e9, maxFrames = 60, description = { "Fleeing Gate Hop #1 landed" }) {
      e9.trollTraps.first { it.id == 4 }.activationCount >= 1
    }
    runUntilX(e9, 35.1f * t)
    stepInputs(e9, frames = 22, right = true, jump = true) // jump cleanly over Disappearing Plaza (36..37.6T) onto 38T
    waitUntilGrounded(e9, right = false)
    runUntilX(e9, 39.2f * t) // Trigger Fleeing Sun Gate Hop #2 (39.2T -> 44.0T) & wait out #7 spike + #15 Pancake Press
    val ch09Press15 = e9.trollTraps.first { it.id == 15 }
    val ch09Spike7 = e9.trollTraps.first { it.id == 7 }
    waitUntil(e9, maxFrames = 140, description = { "ch_09 Fleeing Gate finished + #7/#15 settled" }) {
      e9.trollTraps.first { it.id == 4 }.state == TrollTrapState.RETIRED &&
          ch09Press15.state == TrollTrapState.RETIRED &&
          ch09Spike7.state == TrollTrapState.RETIRED
    }
    runUntilX(e9, 41.6f * t)
    stepInputs(e9, frames = 20, right = true, jump = true) // hop cleanly over Pancake Press #15 resting block into Sun Gate (44.0T)
    waitUntilGrounded(e9, right = true)
    if (!e9.isVictorious) runUntilX(e9, 45.2f * t, jump = false, maxFrames = 80)
    assertEquals(0, e9.deathCount)
    assertTrue("ch_09 end-to-end playthrough must win cleanly", e9.isVictorious)

    // 6. End-to-end real controller zero-death run: ch_10 ("Walls Are Watching")
    val e10 = newEngineFor("ch_10")
    runUntilX(e10, 5.9f * t, jump = false, maxFrames = 240) // cross Reverse Conveyor Belt #8 (3..6T)
    stepInputs(e10, frames = 16, right = true, jump = true) // hop cleanly over Pincer #1 left jaw (6.8T) into center pocket
    waitUntilGrounded(e10, right = false)
    runUntilX(e10, 8.3f * t) // stand in center safe pocket of Pincer Chamber #1 (6.8..10.2T)
    val pincer1 = e10.trollTraps.first { it.id == 1 }
    waitUntil(e10, maxFrames = 180, description = { "Pincer #1 opens safely" }) {
      pincer1.state == TrollTrapState.ARMED && pincer1.auxProgress <= 0.10f &&
          e10.trollTraps.first { it.id == 5 }.state == TrollTrapState.RETIRED
    }
    stepInputs(e10, frames = 16, right = true, jump = true) // hop cleanly over Pincer #1 right jaw (10.2T)
    waitUntilGrounded(e10, right = true)
    runUntilX(e10, 11.0f * t)
    stepInputs(e10, frames = 16, right = true, jump = true) // step-over ledge (13.0..14.1T, Y=11.2T) over Bear Trap #15
    waitUntilGrounded(e10, right = false)
    stepInputs(e10, frames = 12, right = true, jump = true) // jump across Disappearing Floor #6 (15..16.6T) onto ~17.3T
    stepInputs(e10, frames = 16, right = true, jump = false)
    waitUntilGrounded(e10, right = false)
    runUntilX(e10, 17.8f * t)
    stepInputs(e10, frames = 22, right = true, jump = true) // climb onto wide Safe Raised Alcove (20.0..23.0T, Y=10.6T)
    waitUntilGrounded(e10, right = false)
    assertTrue("ch_10 should land atop Safe Raised Alcove (20.0..23.0T, Y=10.6T), got x=${e10.player.x / t}T y=${e10.player.y / t}T", e10.player.y < 10.2f * t)
    val stalker2 = e10.trollTraps.first { it.id == 2 }
    // Wait until Stalker Wall #2 sweeps past left underneath alcove and retires at 18.2T
    runUntilX(e10, 21.8f * t)
    waitUntil(e10, maxFrames = 180, description = { "Stalker #2 retired safely" }) {
      stalker2.state == TrollTrapState.RETIRED
    }
    // Walk off right edge of alcove (NO jump inside 23.3..25.4T ON_JUMP_ABOVE #11 zone!) -> ring Checkpoint Bell (27.8T)
    runUntilX(e10, 28.4f * t, jump = false)
    assertTrue("ch_10 Checkpoint Bell must activate", e10.hasCheckpointActivated)
    // Pass harmless Temple Mirage #16 -> jump over non-lethal comic punch #14 -> enter Pincer #2 center pocket
    runUntilX(e10, 29.8f * t)
    stepInputs(e10, frames = 24, right = true, jump = true) // clear Wall Punch #14 & Pincer #2 left jaw (33.5T) into center pocket (~35.0T)
    waitUntilGrounded(e10, right = false)
    runUntilX(e10, 34.8f * t) // Pincer Chamber #2 center pocket (35.1T)
    val pincer3 = e10.trollTraps.first { it.id == 3 }
    waitUntil(e10, maxFrames = 180, description = { "Pincer #2 opens safely" }) {
      pincer3.state == TrollTrapState.ARMED && pincer3.auxProgress <= 0.10f
    }
    stepInputs(e10, frames = 16, right = true, jump = true) // hop cleanly over Pincer #2 right jaw (36.7T)
    waitUntilGrounded(e10, right = true)
    // Run across Launch Pad #9 (39.6T), ride automatic upward launch & steer right cleanly past Stalker #4 & Ceiling #12
    runUntilX(e10, 39.8f * t)
    waitUntilGrounded(e10, right = true, maxFrames = 180)
    runUntilX(e10, 45.9f * t, jump = false, maxFrames = 140)
    stepInputs(e10, frames = 20, right = true, jump = true) // clear #13 Door Guard spike at 47.2T into Sun Gate (48.2T)
    waitUntilGrounded(e10, right = true)
    if (!e10.isVictorious) runUntilX(e10, 49.0f * t, jump = false, maxFrames = 60)
    assertEquals(0, e10.deathCount)
    assertTrue("ch_10 end-to-end playthrough must win cleanly", e10.isVictorious)
  }

  @Test
  fun test02_triggerActivationAndCollisionBoundariesAcrossLevels6To10() {
    // ch_06: Harmless False Wall + Split Bridge wings + Lower Decoy Hungry Floor + Back-Wall Glove
    val e6 = newEngineFor("ch_06")
    val falseWall6 = e6.tiles.first { it.type == TileType.FALSE_PATH_WALL }
    e6.readWorldStateLocked {
      e6.player.x = falseWall6.x + 8f
      e6.player.y = falseWall6.y + 24f
      e6.player.isGrounded = true
    }
    e6.update()
    assertTrue("ch_06 FALSE_PATH_WALL must reveal harmlessly", falseWall6.isTriggered)
    assertFalse("ch_06 FALSE_PATH_WALL must never kill", e6.isDying)

    // Stepping on center of cracked Split Bridge drops, while outer wings remain solid
    val bridge1 = e6.trollTraps.first { it.id == 1 && it.type == TrollTrapType.SPLIT_BRIDGE }
    bridge1.state = TrollTrapState.ACTIVE
    bridge1.auxProgress = 0.6f
    e6.readWorldStateLocked {
      e6.player.x = bridge1.x + bridge1.width * 0.5f - e6.player.collisionWidth * 0.5f
      e6.player.y = bridge1.y - e6.player.collisionHeight + 1f
      e6.player.prevY = e6.player.y - 4f
      e6.player.vy = 2f
    }
    e6.update()
    assertFalse("Center gap of open SPLIT_BRIDGE must not support standing", e6.player.isGrounded)

    e6.readWorldStateLocked {
      e6.player.x = bridge1.x + 6f
      e6.player.y = bridge1.y - e6.player.collisionHeight + 1f
      e6.player.prevY = e6.player.y - 4f
      e6.player.vy = 2f
    }
    e6.update()
    assertTrue("Outer wing of open SPLIT_BRIDGE must stay solid", e6.player.isGrounded)

    // ch_07: Tilting Plank pivots on weight + overhead perch stays safe from Trailing Spike
    val e7 = newEngineFor("ch_07")
    val plank1 = e7.trollTraps.first { it.id == 1 && it.type == TrollTrapType.TILTING_PLANK }
    e7.readWorldStateLocked {
      e7.player.x = plank1.x + plank1.width * 0.8f
      e7.player.y = plank1.y - e7.player.collisionHeight + 1f
      e7.player.prevY = e7.player.y - 4f
      e7.player.vy = 2f
    }
    repeat(6) { e7.update() }
    assertTrue("Standing right of pivot must tilt Tilting Plank positive degrees", plank1.tiltAngleDeg > 0.2f)

    // ch_08: Non-lethal bounce pad #15 launches player + harmless mirage #18 poofs safely
    val e8 = newEngineFor("ch_08")
    val spring15 = e8.trollTraps.first { it.id == 15 && it.type == TrollTrapType.SKY_HIGH_SPRING }
    assertFalse("ch_08 bounce pad #15 must be non-lethal", spring15.killsPlayer)
    e8.readWorldStateLocked {
      e8.player.x = spring15.x + 8f
      e8.player.y = spring15.y - e8.player.collisionHeight + 1f
      e8.player.isGrounded = true
    }
    repeat(2) { e8.update() }
    assertTrue("ch_08 spring #15 must launch player upward", e8.player.vy < -10f)
    assertFalse("ch_08 spring #15 must never trigger death", e8.isDying)

    val mirage8 = e8.trollTraps.first { it.id == 18 && it.type == TrollTrapType.FAKE_EXIT_DOOR }
    assertFalse(mirage8.killsPlayer)
    e8.readWorldStateLocked {
      e8.player.x = mirage8.triggerMinX + 8f
      e8.player.y = 12.5f * t - e8.player.collisionHeight
      e8.player.isGrounded = true
    }
    e8.update()
    assertEquals(TrollTrapState.ACTIVE, mirage8.state)
    assertFalse("Harmless mirage #18 must never kill", e8.isDying)

    // ch_09: Lethal Fake Exit #1 vs Harmless Mirage #16 + Bounding Fleeing Sun Gate (#4) 2-hop cap
    val e9 = newEngineFor("ch_09")
    val mirage9 = e9.trollTraps.first { it.id == 16 && it.type == TrollTrapType.FAKE_EXIT_DOOR }
    assertFalse(mirage9.killsPlayer)
    e9.readWorldStateLocked {
      e9.player.x = mirage9.triggerMinX + 8f
      e9.player.y = 13f * t - e9.player.collisionHeight
      e9.player.isGrounded = true
    }
    e9.update()
    assertEquals(TrollTrapState.ACTIVE, mirage9.state)
    assertFalse("ch_09 painted mirage #16 must be harmless", e9.isDying)

    val flee4 = e9.trollTraps.first { it.id == 4 && it.type == TrollTrapType.FLEEING_SUN_GATE }
    assertEquals(2, flee4.maxActivations)
    e9.readWorldStateLocked {
      e9.player.x = flee4.initialX + 8f
      e9.player.y = 13f * t - e9.player.collisionHeight
      e9.player.isGrounded = true
    }
    repeat(24) { e9.update() } // Telegraph (6f) + Hop 1 (14f)
    assertEquals(1, flee4.activationCount)
    assertEquals(39.2f * t, e9.currentExitX, 2f)
    e9.readWorldStateLocked {
      e9.player.x = 39.4f * t
      e9.player.y = 13f * t - e9.player.collisionHeight
      e9.player.isGrounded = true
    }
    repeat(24) { e9.update() } // Telegraph (6f) + Hop 2 (14f) -> retires permanently at 44.0T
    assertEquals(2, flee4.activationCount)
    assertEquals(TrollTrapState.RETIRED, flee4.state)
    assertEquals(44.0f * t, e9.currentExitX, 2f)

    // ch_10: Pincer center safe gap + non-lethal comic punch #14 + harmless mirage #16
    val e10 = newEngineFor("ch_10")
    val pincer1 = e10.trollTraps.first { it.id == 1 && it.type == TrollTrapType.PINCER_WALLS }
    e10.readWorldStateLocked {
      // Stand squarely inside center pocket of Pincer Chamber #1 (6.8..10.2T)
      e10.player.x = pincer1.x + pincer1.width * 0.5f - e10.player.collisionWidth * 0.5f
      e10.player.y = 13f * t - e10.player.collisionHeight
      e10.player.isGrounded = true
    }
    repeat(60) { e10.update() } // closes fully and holds
    assertFalse("Standing center-pocket in Pincer Chamber #1 must stay alive", e10.isDying)
    assertEquals(0, e10.deathCount)

    val glove14 = e10.trollTraps.first { it.id == 14 && it.type == TrollTrapType.WALL_PUNCH_GLOVE }
    assertFalse("ch_10 Wall Punch #14 must be non-lethal comic knockback", glove14.killsPlayer)
    e10.readWorldStateLocked {
      e10.player.x = 31.3f * t
      e10.player.y = 13f * t - e10.player.collisionHeight
      e10.player.isGrounded = true
    }
    repeat(8) { e10.update() }
    assertTrue("Non-lethal punch #14 must knock player back without killing", e10.comboKnockbackFrames > 0 || e10.player.vx < 0f)
    assertFalse("Non-lethal punch #14 must not enter death state", e10.isDying)
    assertEquals(0, e10.deathCount)
  }

  @Test
  fun test03_doubleJumpBehaviorCheckpointRollbackFullRetryAndTrapRestorationAcrossLevels6To10() {
    // 1. Verify Double Jump mechanics directly in ch_07 (climbing toward Double-Jump optional Coin #2)
    val djEngine = newEngineFor("ch_07")
    djEngine.readWorldStateLocked {
      djEngine.player.x = 13.8f * t
      djEngine.player.y = 11.3f * t - djEngine.player.collisionHeight
      djEngine.player.isGrounded = true
    }
    djEngine.update()
    assertEquals(ChaosGameEngine.MAX_AIR_JUMPS, djEngine.player.airJumpsRemaining)
    // Primary jump
    stepInputs(djEngine, frames = 8, right = false, jump = true)
    assertFalse(djEngine.player.isGrounded)
    assertFalse(djEngine.player.hasDoubleJumpedThisAirborne)
    // Release jump for rising-edge guard, then wait past coyote frames and press Jump #2
    stepInputs(djEngine, frames = 5, right = false, jump = false)
    stepInputs(djEngine, frames = 2, right = false, jump = true)
    assertTrue("Second rising-edge press mid-air must execute Double Jump", djEngine.player.hasDoubleJumpedThisAirborne)
    assertEquals(0, djEngine.player.airJumpsRemaining)
    // Attempting a 3rd jump in the same airtime must NOT fire
    stepInputs(djEngine, frames = 3, right = false, jump = false)
    val vyBeforeThirdPress = djEngine.player.vy
    stepInputs(djEngine, frames = 1, right = false, jump = true)
    assertTrue("Triple jump must remain blocked", djEngine.player.vy >= vyBeforeThirdPress)
    waitUntilGrounded(djEngine, right = false)
    assertEquals("Landing must replenish Double Jump charge", ChaosGameEngine.MAX_AIR_JUMPS, djEngine.player.airJumpsRemaining)

    // 2. Verify Checkpoint Bell rollback & full retry trap/coin/exit restoration for ALL levels ch_06..ch_10
    for (levelId in 6..10) {
      val cid = "ch_%02d".format(levelId)
      val engine = newEngineFor(cid)
      val bell = engine.tiles.first { it.type == TileType.CHECKPOINT_BELL }

      // Collect Coin #1 before Checkpoint Bell
      val coin1 = engine.coins.first { it.id == 1 }
      engine.readWorldStateLocked {
        engine.player.x = coin1.x - engine.player.collisionWidth * 0.5f
        engine.player.y = coin1.y - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      assertTrue("$cid pre-checkpoint Coin #1 should collect", coin1.isCollected)

      // Activate Checkpoint Bell (ensure bell area itself is spawn-safe)
      engine.readWorldStateLocked {
        engine.player.x = bell.x + 8f
        engine.player.y = bell.y + bell.height - engine.player.collisionHeight
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.isGrounded = true
      }
      engine.update()
      assertTrue("$cid Checkpoint Bell must activate", engine.hasCheckpointActivated)
      val savedX = engine.checkpointSnapshot!!.playerX

      // Collect Coin #5 post-checkpoint & trigger post-checkpoint traps/exits
      val coin5 = engine.coins.first { it.id == 5 }
      engine.readWorldStateLocked {
        engine.player.x = coin5.x - engine.player.collisionWidth * 0.5f
        engine.player.y = coin5.y - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      assertTrue("$cid post-checkpoint Coin #5 should collect", coin5.isCollected)

      // Mutate signature post-checkpoint trap(s)
      val postTrap = engine.trollTraps.firstOrNull {
        it.type == TrollTrapType.RELOCATING_EXIT_DOOR ||
            it.type == TrollTrapType.FLEEING_SUN_GATE ||
            it.type == TrollTrapType.SURPRISE_SPIKE_POP ||
            it.type == TrollTrapType.FALLING_CEILING_BLOCK
      }!!
      postTrap.state = TrollTrapState.RETIRED
      if (postTrap.type == TrollTrapType.RELOCATING_EXIT_DOOR || postTrap.type == TrollTrapType.FLEEING_SUN_GATE) {
        postTrap.hasRelocated = true
        postTrap.activationCount = postTrap.maxActivations
      }

      // Trigger death & verify fast checkpoint rollback
      engine.startDeathSequence("RETRY!", "batch2_rollback_$cid")
      repeat(ChaosGameEngine.DEFAULT_DEATH_ANIM_FRAMES + 2) {
        if (engine.isDying) engine.update()
      }
      assertFalse("$cid must respawn cleanly after death animation", engine.isDying)
      assertEquals(1, engine.deathCount)
      assertTrue("$cid checkpoint remains active after death", engine.hasCheckpointActivated)
      assertEquals("$cid respawns at Checkpoint Bell X", savedX, engine.player.x, 4f)
      assertTrue("$cid pre-checkpoint Coin #1 stays collected", coin1.isCollected)
      assertFalse("$cid post-checkpoint Coin #5 rolls back", coin5.isCollected)
      assertEquals("$cid post-checkpoint trap state restores to ARMED", TrollTrapState.ARMED, postTrap.state)
      assertFalse("$cid relocating flag rolls back", postTrap.hasRelocated)
      assertEquals("$cid currentExitX restores to level exitX", engine.level.exitX, engine.currentExitX, 1f)

      // Stand idle at Checkpoint for 20 frames -> verify ZERO checkpoint spawn-kill!
      repeat(20) { engine.update() }
      assertEquals("$cid idle at Checkpoint after respawn must never spawn-kill", 1, engine.deathCount)
      assertFalse("$cid idle at Checkpoint must not enter dying state", engine.isDying)

      // Full Retry resets everything cleanly to initial spawn
      engine.resetCurrentChallenge()
      assertFalse("$cid full reset clears checkpoint flag", engine.hasCheckpointActivated)
      assertEquals("$cid full reset restores player spawnX", engine.level.spawnX, engine.player.x, 1f)
      assertTrue("$cid full reset restores all coins uncollected", engine.coins.none { it.isCollected })
      assertTrue("$cid full reset restores all non-continuous traps ARMED", engine.trollTraps.all {
        it.state == TrollTrapState.ARMED && !it.hasRelocated && it.activationCount == 0
      })
      assertEquals(engine.level.exitX, engine.currentExitX, 1f)
    }
  }

  @Test
  fun test04_sequentialCampaignProgressionCh06ThroughCh11AndSaveSchemaV3Compatibility() {
    val repo = SaveRepository(app)
    val ch06 = ChallengeCatalog.findById("ch_06")!!
    val completedBatch1 = (1..5).map { "ch_%02d".format(it) }.toSet()
    val batch1Records = (1..5).associate { idx ->
      val id = "ch_%02d".format(idx)
      id to ChallengeRecord(
          challengeId = id,
          completed = true,
          bestTimeMs = 11_000L + idx * 500L,
          bestScore = 900,
          stars = 3,
          leastDeaths = 1
      )
    }

    // Seed Save Schema v3 state right after completing Batch 1 (ready to begin Level 6)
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
            currentChallengeDeaths = 0,
            completedChallengeIds = completedBatch1,
            challengeRecords = batch1Records,
            cumulativeRunTimerMs = 60_000L,
            cumulativeDeaths = 5,
            cumulativeScore = 4_500,
            bestRunTimeMs = 0L,
            bestRunScore = 0,
            bestRunLeastDeaths = -1
        ),
        syncCommit = true
    )

    val vm = GameStateViewModel(app)
    assertEquals(6, vm.highestUnlockedOrderIndex.value)
    assertEquals("ch_06", vm.activeCampaignChallengeId.value)
    assertTrue(vm.isChallengeUnlocked("ch_06"))
    assertFalse("ch_07 must remain locked before clearing ch_06", vm.isChallengeUnlocked("ch_07"))
    assertFalse("ch_11 must remain locked before clearing ch_10", vm.isChallengeUnlocked("ch_11"))

    // 1. Resume continuous run from Main Menu PLAY at ch_06 -> completing ch_06 auto-advances to ch_07 and unlocks 7
    vm.startOrContinueContinuousRun()
    assertEquals("ch_06", vm.gameEngine?.activeChallengeId)
    completeActiveStage(vm.gameEngine!!)
    assertEquals(7, vm.highestUnlockedOrderIndex.value)
    assertTrue(vm.isChallengeUnlocked("ch_07"))
    assertFalse("ch_08 must remain locked before clearing ch_07", vm.isChallengeUnlocked("ch_08"))
    assertEquals("Continuous mode auto-loads ch_07 seamlessly", "ch_07", vm.gameEngine?.activeChallengeId)

    // 2. Also verify Level Select SINGLE_STAGE + NEXT LEVEL progression through ch_07 -> ch_08 -> ch_09 -> ch_10 -> ch_11
    for (levelId in 7..10) {
      val expectedId = "ch_%02d".format(levelId)
      assertTrue("Launching $expectedId in SINGLE_STAGE must succeed", vm.startCampaignLevel(expectedId, enforceUnlock = true))
      val engine = vm.gameEngine!!
      assertEquals(expectedId, engine.activeChallengeId)
      completeActiveStage(engine)

      val expectedNextUnlocked = levelId + 1
      assertEquals(
          "Completing $expectedId must unlock order index $expectedNextUnlocked",
          expectedNextUnlocked,
          vm.highestUnlockedOrderIndex.value
      )
      assertTrue(vm.isChallengeUnlocked("ch_%02d".format(expectedNextUnlocked)))
      if (expectedNextUnlocked < 11) {
        assertFalse(vm.isChallengeUnlocked("ch_%02d".format(expectedNextUnlocked + 1)))
      }
      assertTrue("NEXT LEVEL button flow must launch ch_%02d".format(expectedNextUnlocked), vm.startNextCampaignLevel())
    }
    assertEquals("ch_11", vm.gameEngine?.activeChallengeId)
    assertEquals(11, vm.highestUnlockedOrderIndex.value)

    // Replaying ch_06 must never regress unlocked ch_11 frontier or overwrite Batch 1 records
    assertTrue(vm.startCampaignLevel("ch_06", enforceUnlock = true))
    completeActiveStage(vm.gameEngine!!)
    assertEquals(11, vm.highestUnlockedOrderIndex.value)
    assertTrue(vm.isChallengeUnlocked("ch_11"))

    // Cold-restart ViewModel & verify Save Schema v3 state preserved cleanly
    val restartedVm = GameStateViewModel(app)
    assertEquals(SaveRepository.SAVE_SCHEMA_VERSION, repo.loadContinuousRunState().schemaVersion)
    assertEquals(11, restartedVm.highestUnlockedOrderIndex.value)
    assertEquals("ch_11", restartedVm.activeCampaignChallengeId.value)
    for (idx in 1..11) {
      assertTrue("Cold restart must keep ch_%02d unlocked".format(idx), restartedVm.isChallengeUnlocked("ch_%02d".format(idx)))
    }
    val persisted = repo.loadContinuousRunState()
    for (idx in 1..10) {
      val id = "ch_%02d".format(idx)
      assertTrue("Completed set must contain $id", persisted.completedChallengeIds.contains(id))
      assertNotNull("Challenge record must be saved for $id", persisted.challengeRecords[id])
    }
    assertEquals(batch1Records["ch_01"]!!.bestTimeMs, persisted.challengeRecords["ch_01"]!!.bestTimeMs)
  }

  @Test
  fun test05_strictPreservationLevels1To5And11To200CharactersAndFairness() {
    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
    assertEquals(4, PlayableCharacter.entries.size)

    // Verify Levels 1–5 untouched contract (4 coins each, World1Levels titles preserved)
    for (id in 1..5) {
      val lvl = World1Levels.createLevel(id)
      assertEquals("World1 Level $id coin count preserved", 4, lvl.coins.size)
    }
    assertEquals("The Easy Start", World1Levels.createLevel(1).title)
    assertEquals("The Fake Safe Path", World1Levels.createLevel(2).title)
    assertEquals("The Exit Is Lying", World1Levels.createLevel(3).title)
    assertEquals("The Floor Has Plans", World1Levels.createLevel(4).title)
    assertEquals("Almost There", World1Levels.createLevel(5).title)

    // Verify Levels 6–10 & Levels 11–200 pass TrapFairnessPolicy across all 4 AdaptiveTiers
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
      if (entry.orderIndex >= 25) {
        val lvl = entry.buildLevel()
        for (trap in lvl.trollTraps.filter { it.behaviorCategory == TrapBehaviorCategory.SURPRISE }) {
          assertEquals("${entry.challengeId} SURPRISE trap #${trap.id} must have 0 telegraph", 0, trap.telegraphDurationFrames)
        }
      }
    }
  }
}
