package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeRecord
import com.example.data.CharacterSkill
import com.example.data.ContinuousRunPersistedState
import com.example.data.ExpertChallenges13To16
import com.example.data.MasteryCatalog
import com.example.data.PlayableCharacter
import com.example.data.SaveRepository
import com.example.data.TileType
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Batch 3 Regression Suite — Levels 11–15 (ch_11..ch_15) + Preservation Guard for ch_01..ch_10 & ch_16..ch_200.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Batch3Levels11To15RegressionTest {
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

  private fun runLeftUntilX(
      engine: ChaosGameEngine,
      targetX: Float,
      maxFrames: Int = 220
  ) {
    val t = World1Levels.TILE_SIZE
    var frames = 0
    while (engine.player.x > targetX && !engine.isVictorious && frames < maxFrames) {
      stepInputs(engine, frames = 1, left = true, jump = false)
      frames++
    }
    assertTrue(
        "${engine.activeChallengeId} timed out running left toward ${targetX / t}T (at x=${engine.player.x / t}T)",
        engine.player.x <= targetX || engine.isVictorious
    )
  }

  private fun waitUntilGrounded(engine: ChaosGameEngine, right: Boolean = false, maxFrames: Int = 140) {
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
      maxFrames: Int = 220,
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
  fun test01_levels11To15ReachabilityAndRealControllerZeroDeathPlaythroughs() {
    val t = World1Levels.TILE_SIZE

    // Spawn safety sanity check across ch_11..ch_15
    for (levelId in 11..15) {
      val cid = "ch_%02d".format(levelId)
      val e = newEngineFor(cid)
      repeat(18) { e.update() }
      assertTrue("$cid spawn must land cleanly", e.player.isGrounded)
      assertEquals("$cid idle at spawn must not trigger spawn kill", 0, e.deathCount)
    }

    // 1. End-to-end real controller zero-death run: ch_11 ("Trust Nothing")
    val e11 = newEngineFor("ch_11")
    runUntilX(e11, 3.0f * t)
    stepInputs(e11, frames = 14, right = true, jump = true) // cross Disappearing Seam #9 (4..5T)
    waitUntilGrounded(e11, right = false)
    runUntilX(e11, 7.8f * t)
    stepInputs(e11, frames = 16, right = true, jump = true) // vault Betrayal Switch #1 (9.0T) without triggering chain
    waitUntilGrounded(e11, right = true)
    runUntilX(e11, 14.5f * t) // triggers harmless Fake Door #14 ("NICE TRY?") safely
    assertFalse("ch_11 harmless mirage #14 must never kill", e11.isDying)
    // Walk calmly across Arena 2 without jumping in #13 zone (15.8..18.0T), skipping optional high Coin #2 (9.2T)
    runUntilX(e11, 20.0f * t, jump = false)
    stepInputs(e11, frames = 16, right = true, jump = true) // perch atop step-over stone (21.6..22.9T, Y=11.0T) above Fake Bell #11
    waitUntilGrounded(e11, right = false)
    assertTrue("ch_11 should perch cleanly above Fake Bell #11", e11.player.y < 10.6f * t)
    runUntilX(e11, 27.0f * t, jump = true) // drop off stone cleanly -> ring Checkpoint Bell (26.5T)
    stepInputs(e11, frames = 1, jump = false)
    waitUntilGrounded(e11, right = false)
    assertTrue("ch_11 Checkpoint Bell must activate", e11.hasCheckpointActivated)
    runUntilX(e11, 33.4f * t, jump = false) // skip optional Coin #3 (31.8T, 9.6T) so Phantom Ledge #5 (34.4..37.0T) stays solid!
    stepInputs(e11, frames = 16, right = true, jump = true) // hop onto Phantom Ledge #5 -> stay grounded/hop cleanly onto 38T
    waitUntilGrounded(e11, right = false)
    stepInputs(e11, frames = 16, right = true, jump = true) // land safely on 38T past 37T gap
    waitUntilGrounded(e11, right = true)
    runUntilX(e11, 38.4f * t)
    stepInputs(e11, frames = 16, right = true, jump = true) // jump cleanly over Betrayal Switch #6 (39.2T)
    waitUntilGrounded(e11, right = true)
    runUntilX(e11, 47.0f * t, jump = false) // triggers Relocating Sun Gate #8 -> relocates to 51.0T!
    assertEquals(51.0f * t, e11.currentExitX, 2f)
    stepInputs(e11, frames = 22, right = true, jump = true) // clear finale gap 48..49T onto 50..53T
    waitUntilGrounded(e11, right = true)
    if (!e11.isVictorious) runUntilX(e11, 52.0f * t, jump = false, maxFrames = 80)
    assertEquals(0, e11.deathCount)
    assertTrue("ch_11 end-to-end playthrough must win cleanly", e11.isVictorious)

    // 2. End-to-end real controller zero-death run: ch_12 ("Mirror Mayhem")
    val e12 = newEngineFor("ch_12")
    runUntilX(e12, 4.1f * t)
    stepInputs(e12, frames = 18, right = true, jump = true) // clear #11 Fake Safe (5.0T) onto Gust Arena #1 (6..10T)
    waitUntilGrounded(e12, right = false)
    runUntilX(e12, 9.9f * t, jump = false, maxFrames = 240)
    stepInputs(e12, frames = 16, right = true, jump = true) // hop gap 11T onto 12..15T
    waitUntilGrounded(e12, right = true)
    runUntilX(e12, 17.0f * t) // enter Mirror Totem #2 zone -> wait safely until Mirror Curse wears off (telegraph 12f + 140f)
    waitUntil(e12, maxFrames = 190, description = { "ch_12 Mirror Totem #2 curse expires & Ceiling #7 settles" }) {
      e12.mirrorCurseFrames == 0 && e12.trollTraps.first { it.id == 7 }.state == TrollTrapState.RETIRED
    }
    runUntilX(e12, 19.3f * t)
    stepInputs(e12, frames = 18, right = true, jump = true) // cross Disappearing Floor #8 (20T) onto 21..23 step (Y=12T)
    waitUntilGrounded(e12, right = false)
    runUntilX(e12, 23.0f * t)
    stepInputs(e12, frames = 16, right = true, jump = true) // jump cleanly over fallen Ceiling #7 (24.6T)
    waitUntilGrounded(e12, right = true)
    runUntilX(e12, 28.5f * t) // passes harmless mirage #15 ("MIRROR ILLUSION!") and rings Checkpoint Bell (28.0T)
    assertTrue("ch_12 Checkpoint Bell must activate", e12.hasCheckpointActivated)
    runUntilX(e12, 35.8f * t, jump = false) // walks cleanly under Coin #4 without jumping in #13 ON_JUMP_ABOVE zone!
    runUntilX(e12, 40.0f * t) // wakes Mirror Totem #4 -> wait safely on solid stone (31..41T) until mirror fades
    waitUntil(e12, maxFrames = 160, description = { "ch_12 Mirror Totem #4 wears off" }) {
      e12.mirrorCurseFrames == 0
    }
    runUntilX(e12, 41.2f * t)
    stepInputs(e12, frames = 14, right = true, jump = true) // clear Disappearing Floor #9 (42..43.6T) onto 44..45T
    waitUntilGrounded(e12, right = false)
    runUntilX(e12, 46.2f * t) // pops Mirage Gate #5, wakes #6 Surprise Spike (telegraph 12f)
    stepInputs(e12, frames = 6, right = true, jump = true) // short-hop #6 cleanly, staying under high optional Double-Jump Coin #5 (7.6T)
    waitUntilGrounded(e12, right = true)
    if (!e12.isVictorious) runUntilX(e12, 51.0f * t, jump = false, maxFrames = 80)
    assertEquals(0, e12.deathCount)
    assertTrue("ch_12 end-to-end playthrough must win cleanly", e12.isVictorious)

    // 3. End-to-end real controller zero-death run: ch_13 ("Belt & Betrayal")
    val e13 = newEngineFor("ch_13")
    runUntilX(e13, 14.3f * t, jump = false, maxFrames = 320) // sprint through Conveyor #1 (6..11T) skipping high bait Coin #1
    stepInputs(e13, frames = 20, right = true, jump = true) // leap onto outer wing / across Split Bridge #3 (15.2..18.8T)
    waitUntilGrounded(e13, right = true)
    runUntilX(e13, 19.0f * t)
    stepInputs(e13, frames = 14, right = true, jump = true) // clear telegraphed Belt Guard #8 (19.9T) & gap 22T -> land on 23T before Bell
    waitUntilGrounded(e13, right = false)
    runUntilX(e13, 26.8f * t) // rings Checkpoint Bell (24.5T) & pops harmless mirage #9 ("BELT MIRAGE!")
    assertTrue("ch_13 Checkpoint Bell must activate", e13.hasCheckpointActivated)
    runUntilX(e13, 32.2f * t, jump = false, maxFrames = 260)
    stepInputs(e13, frames = 16, right = true, jump = true) // jump cleanly over Rest-Trap Ceiling #7 (34.0T) onto Conveyor #5 (35..40T)
    waitUntilGrounded(e13, right = true)
    runUntilX(e13, 39.8f * t, jump = false, maxFrames = 260)
    stepInputs(e13, frames = 16, right = true, jump = true) // climb onto elevated stone 41..42T (Y=11.4T)
    waitUntilGrounded(e13, right = false)
    assertTrue("ch_13 must climb onto 41..42T step stone", e13.player.y < 11.0f * t)
    stepInputs(e13, frames = 24, right = true, jump = true) // Double Jump/high vault OVER lethal Fake Door #6 (44..46T) -> lands 46.5T+
    stepInputs(e13, frames = 5, right = true, jump = false)
    stepInputs(e13, frames = 8, right = true, jump = true)
    waitUntilGrounded(e13, right = true)
    runUntilX(e13, 50.0f * t, jump = false, maxFrames = 180)
    assertEquals(0, e13.deathCount)
    assertTrue("ch_13 end-to-end playthrough must win cleanly", e13.isVictorious)

    // 4. End-to-end real controller zero-death run: ch_14 ("Ember Basin Ascent")
    val e14 = newEngineFor("ch_14")
    runUntilX(e14, 5.7f * t) // steps onto Launch Betrayal Pad #1 (5.6T) -> auto-launches high toward Balcony (8..12T, Y=9.6T)
    var airFrames = 0
    while (e14.player.x < 8.4f * t && airFrames < 60) {
      stepInputs(e14, frames = 1, right = true, jump = false)
      airFrames++
    }
    waitUntilGrounded(e14, right = false)
    assertTrue("ch_14 Launch Pad #1 should carry player onto Balcony (8..12T)", e14.player.x >= 8.0f * t && e14.player.y < 9.2f * t)
    runUntilX(e14, 9.6f * t)
    stepInputs(e14, frames = 20, right = true, jump = true) // hop cleanly over shifted Balcony Spike #6 (10.9T) onto Island 1 (15..17T)
    waitUntilGrounded(e14, right = false)
    runUntilX(e14, 16.2f * t)
    stepInputs(e14, frames = 14, right = true, jump = true) // onto Island 2 (19..21T, Y=10.2T)
    waitUntilGrounded(e14, right = false)
    val ember2Run = e14.trollTraps.first { it.id == 2 }
    waitUntil(e14, maxFrames = 160, description = { "ch_14 Ember Surge #2 recedes past 12.6T" }) {
      ember2Run.y >= 12.6f * t || ember2Run.state == TrollTrapState.ARMED
    }
    runUntilX(e14, 20.5f * t)
    stepInputs(e14, frames = 16, right = true, jump = true) // onto Checkpoint Sanctuary (23..27T)
    waitUntilGrounded(e14, right = false)
    runUntilX(e14, 25.4f * t)
    assertTrue("ch_14 Checkpoint Bell must activate", e14.hasCheckpointActivated)
    // Vault cleanly OVER Launch Pad #3 (30.8T) onto 32T, then wait for Yo-Yo #4 (33..35.4T)
    runUntilX(e14, 29.6f * t)
    stepInputs(e14, frames = 14, right = true, jump = true)
    var pad3Air = 0
    while (e14.player.x < 32.0f * t && !e14.player.isGrounded && pad3Air < 30) {
      stepInputs(e14, frames = 1, right = true, jump = false)
      pad3Air++
    }
    waitUntilGrounded(e14, right = false)
    if (e14.player.x < 32.0f * t) runUntilX(e14, 32.0f * t)
    val yoyo4 = e14.trollTraps.first { it.id == 4 }
    waitUntil(e14, maxFrames = 160, description = { "ch_14 Yo-Yo #4 near lower boarding height (>= 11.4T)" }) {
      yoyo4.y >= 11.4f * t
    }
    stepInputs(e14, frames = 6, right = false, jump = true) // lift feet above Yo-Yo #4 surface first
    stepInputs(e14, frames = 12, right = true, jump = true) // glide horizontally onto top of Yo-Yo #4 (33.0..35.4T)
    var boardAir = 0
    while (e14.player.x < 33.7f * t && !e14.player.isGrounded && boardAir < 30) {
      stepInputs(e14, frames = 1, right = true, jump = false)
      boardAir++
    }
    waitUntilGrounded(e14, right = false)
    assertTrue("ch_14 player must land on Yo-Yo #4 (33.0..35.4T), was x=${e14.player.x / t}T", e14.player.x in 33.0f * t..35.4f * t)
    waitUntil(e14, maxFrames = 150, description = { "ch_14 Yo-Yo #4 near apex (9.8T) while riding" }) {
      yoyo4.y <= 9.8f * t && e14.player.isGrounded && e14.player.y < 9.2f * t
    }
    assertFalse("Normal Yo-Yo #4 ride must NOT force Coin #4 collection", e14.coins.first { it.id == 4 }.isCollected)
    stepInputs(e14, frames = 16, right = true, jump = true) // cross onto High Basin Island (38.0..40.2T, Y=10.0T)
    var islandAir = 0
    while (e14.player.x < 38.4f * t && !e14.player.isGrounded && islandAir < 45) {
      stepInputs(e14, frames = 1, right = true, jump = false)
      islandAir++
    }
    waitUntilGrounded(e14, right = false)
    runUntilX(e14, 39.8f * t)
    stepInputs(e14, frames = 16, right = true, jump = true) // jump cleanly over Betrayal Switch #9 (43.5..44.4T) onto 44.5T edge
    var edgeAir = 0
    while (e14.player.x < 44.5f * t && !e14.player.isGrounded && edgeAir < 45) {
      stepInputs(e14, frames = 1, right = true, jump = false)
      edgeAir++
    }
    waitUntilGrounded(e14, right = false)
    // Use elevated rescue stone (45.4..46.6T, Y=10.8T) above Disappearing Floor #7 -> hop into Sun Gate (48.2T)
    stepInputs(e14, frames = 14, right = true, jump = true)
    var rescueAir = 0
    while (e14.player.x < 45.6f * t && !e14.player.isGrounded && rescueAir < 35) {
      stepInputs(e14, frames = 1, right = true, jump = false)
      rescueAir++
    }
    waitUntilGrounded(e14, right = false)
    stepInputs(e14, frames = 14, right = true, jump = true)
    waitUntilGrounded(e14, right = true)
    if (!e14.isVictorious) runUntilX(e14, 49.0f * t, jump = false, maxFrames = 80)
    assertEquals(0, e14.deathCount)
    assertTrue("ch_14 end-to-end playthrough must win cleanly", e14.isVictorious)

    // 5. End-to-end real controller zero-death run: ch_15 ("The Locked Sanctum")
    val e15 = newEngineFor("ch_15")
    runUntilX(e15, 5.8f * t)
    stepInputs(e15, frames = 18, right = true, jump = true) // climb Upper Balcony (8.0..11.5T, Y=10.6T) skipping ground Decoy Switch #1
    waitUntilGrounded(e15, right = false)
    assertTrue("ch_15 player must land on Upper Balcony (Y=10.6T), x=${e15.player.x / t}T, y=${e15.player.y / t}T", e15.player.y < 10.2f * t)
    runUntilX(e15, 9.0f * t)
    stepInputs(e15, frames = 8, right = true, jump = true) // hop cleanly through elevated Key Coin #2 (9.7T, 9.1T)
    waitUntilGrounded(e15, right = false)
    assertTrue("ch_15 Key Coin #2 must be collected", e15.coins.first { it.id == 2 }.isCollected)
    val gate1 = e15.trollTraps.first { it.id == 3 }
    waitUntil(e15, maxFrames = 60, description = { "ch_15 Gate #1 unlocks smoothly (state=${gate1.state}, solid=${gate1.isSolid})" }) {
      gate1.state == TrollTrapState.RETIRED && !gate1.isSolid
    }
    stepInputs(e15, frames = 16, right = true, jump = true) // drop cleanly off Upper Balcony through open Gate #1 (14.5T)
    waitUntilGrounded(e15, right = true)
    if (e15.player.x < 16.2f * t) runUntilX(e15, 16.2f * t)
    stepInputs(e15, frames = 16, right = true, jump = true) // leap cleanly over Trailing Spike #4 resting at 17.5T
    waitUntilGrounded(e15, right = true)
    runUntilX(e15, 21.1f * t)
    stepInputs(e15, frames = 22, right = true, jump = true) // jump cleanly over Phantom Ledge #5 (22..24.4T) onto Checkpoint Sanctuary (25..29T)
    waitUntilGrounded(e15, right = true)
    runUntilX(e15, 27.6f * t)
    assertTrue("ch_15 Checkpoint Bell must activate", e15.hasCheckpointActivated)
    runUntilX(e15, 31.8f * t) // passes harmless mirage #10 ("SANCTUM MIRAGE!") with clean runway for pedestal
    stepInputs(e15, frames = 18, right = true, jump = true) // climb raised Key-Coin Pedestal (34.0..37.0T, Y=10.5T)
    waitUntilGrounded(e15, right = false)
    assertTrue("ch_15 player must land on Key Pedestal (Y=10.5T), x=${e15.player.x / t}T, y=${e15.player.y / t}T", e15.player.y < 10.2f * t)
    runUntilX(e15, 34.8f * t)
    stepInputs(e15, frames = 8, right = true, jump = true) // hop cleanly through elevated Key Coin #4 (35.5T, 9.0T) -> opens Gate #2 (#6 at 43.0T)!
    waitUntilGrounded(e15, right = false)
    assertTrue("ch_15 Key Coin #4 must be collected", e15.coins.first { it.id == 4 }.isCollected)
    runUntilX(e15, 36.6f * t)
    val gate2 = e15.trollTraps.first { it.id == 6 }
    // Hop onto Observation Perch (39.2..40.4T, Y=10.6T) cleanly ABOVE Moving Crush Wall #7 while Gate #2 unlocks
    stepInputs(e15, frames = 14, right = true, jump = true)
    var perchAir = 0
    while (e15.player.x < 39.4f * t && !e15.player.isGrounded && perchAir < 35) {
      stepInputs(e15, frames = 1, right = true, jump = false)
      perchAir++
    }
    waitUntilGrounded(e15, right = false)
    assertTrue("ch_15 player must land on Observation Perch (Y=10.6T), x=${e15.player.x / t}T, y=${e15.player.y / t}T", e15.player.y < 10.2f * t)
    waitUntil(e15, maxFrames = 90, description = { "ch_15 Gate #2 unlocks while perched safely (state=${gate2.state}, solid=${gate2.isSolid})" }) {
      gate2.state == TrollTrapState.RETIRED && !gate2.isSolid
    }
    runUntilX(e15, 47.0f * t) // walks off Observation Perch through open Gate #2 (43.0T), skipping optional high Coin #5 (9.0T), triggers Relocating Sun Gate #8 -> 50.6T!
    assertFalse("Normal ch_15 run should be able to skip optional Coin #5", e15.coins.first { it.id == 5 }.isCollected)
    assertEquals(50.6f * t, e15.currentExitX, 2f)
    if (!e15.isVictorious) runUntilX(e15, 51.4f * t, jump = false, maxFrames = 80)
    assertEquals(0, e15.deathCount)
    assertTrue("ch_15 end-to-end playthrough must win cleanly", e15.isVictorious)
  }

  @Test
  fun test02_triggerActivationChainingRetirementAndCollisionBoundariesAcross11To15() {
    val t = World1Levels.TILE_SIZE

    // ch_11: 3-step Betrayal Switch chain #1 -> #2 -> #3 + harmless mirage #14
    val e11 = newEngineFor("ch_11")
    val mirage11 = e11.trollTraps.first { it.id == 14 && it.type == TrollTrapType.FAKE_EXIT_DOOR }
    assertFalse(mirage11.killsPlayer)
    e11.readWorldStateLocked {
      e11.player.x = mirage11.triggerMinX + 8f
      e11.player.y = 13f * t - e11.player.collisionHeight
      e11.player.isGrounded = true
    }
    e11.update()
    assertEquals(TrollTrapState.ACTIVE, mirage11.state)
    assertFalse("ch_11 mirage #14 must never kill", e11.isDying)

    val sw1 = e11.trollTraps.first { it.id == 1 }
    val spike2 = e11.trollTraps.first { it.id == 2 }
    val ceil3 = e11.trollTraps.first { it.id == 3 }
    e11.readWorldStateLocked {
      e11.player.x = sw1.x + 8f
      e11.player.y = sw1.y + sw1.height - e11.player.collisionHeight
      e11.player.isGrounded = true
    }
    e11.update()
    assertEquals(TrollTrapState.RETIRED, sw1.state)
    repeat(10) {
      e11.readWorldStateLocked { e11.player.x = 2f * t; e11.player.y = 11f * t }
      e11.update()
    }
    assertEquals("Switch #1 chain must activate Spike #2", TrollTrapState.ACTIVE, spike2.state)
    repeat(12) {
      e11.readWorldStateLocked { e11.player.x = 2f * t; e11.player.y = 11f * t }
      e11.update()
    }
    assertEquals("Spike #2 chain must activate Ceiling #3", TrollTrapState.ACTIVE, ceil3.state)

    // ch_11: Coin #2 ON_COIN_COLLECTED fires Ceiling #4 exactly once without duplicate trigger + Fake Bell #11 lethality vs step stone
    val e11Coin = newEngineFor("ch_11")
    val coin2 = e11Coin.coins.first { it.id == 2 }
    val ceil4 = e11Coin.trollTraps.first { it.id == 4 }
    e11Coin.readWorldStateLocked {
      e11Coin.player.x = coin2.x - e11Coin.player.collisionWidth * 0.5f
      e11Coin.player.y = coin2.y - e11Coin.player.collisionHeight * 0.5f
    }
    e11Coin.update()
    assertTrue("ch_11 Coin #2 must collect", coin2.isCollected)
    assertEquals("ch_11 Coin #2 triggers Ceiling #4", TrollTrapState.ACTIVE, ceil4.state)
    repeat(30) {
      e11Coin.readWorldStateLocked { e11Coin.player.x = 2f * t; e11Coin.player.y = 11f * t }
      e11Coin.update()
    }
    assertEquals("Ceiling #4 retires cleanly after dropping", TrollTrapState.RETIRED, ceil4.state)

    val e11Bell = newEngineFor("ch_11")
    val fakeBell11 = e11Bell.trollTraps.first { it.id == 11 && it.type == TrollTrapType.FAKE_CHECKPOINT }
    e11Bell.readWorldStateLocked {
      e11Bell.player.x = fakeBell11.x + 8f
      e11Bell.player.y = 13f * t - e11Bell.player.collisionHeight
      e11Bell.player.isGrounded = true
    }
    repeat(3) { e11Bell.update() }
    assertTrue("ch_11 Fake Bell #11 at ground must kill", e11Bell.isDying)

    // ch_12: Gust telegraph/flip, physical wind push, Mirror Curse input inversion & expiry, + mirage #15
    val e12 = newEngineFor("ch_12")
    val mirage12 = e12.trollTraps.first { it.id == 15 && it.type == TrollTrapType.FAKE_EXIT_DOOR }
    assertFalse(mirage12.killsPlayer)
    val gust1 = e12.trollTraps.first { it.id == 1 && it.type == TrollTrapType.GUST_REVERSAL_ZONE }
    val startSign = gust1.gustSign
    var sawGustTelegraph = false
    repeat(gust1.lockedCycleFrames + 4) {
      e12.update()
      if (gust1.state == TrollTrapState.TELEGRAPH) sawGustTelegraph = true
    }
    assertTrue("ch_12 Gust #1 must show pre-flip telegraph", sawGustTelegraph)
    assertEquals(-startSign, gust1.gustSign, 0.001f)

    // Verify Mirror Curse Totem #2 inverts right input -> moves left, then restores cleanly on expiry
    val totem2 = e12.trollTraps.first { it.id == 2 && it.type == TrollTrapType.MIRROR_CURSE_TOTEM }
    e12.readWorldStateLocked {
      e12.player.x = totem2.x
      e12.player.y = 13f * t - e12.player.collisionHeight
      e12.player.isGrounded = true
    }
    repeat(totem2.telegraphDurationFrames + 3) { e12.update() }
    assertTrue("ch_12 Mirror Totem #2 must apply mirrorCurseFrames", e12.mirrorCurseFrames > 0)
    val beforeMirrorMoveX = e12.player.x
    stepInputs(e12, frames = 5, right = true)
    assertTrue("While mirrored, pressing Right must steer player Left", e12.player.x < beforeMirrorMoveX)
    repeat(totem2.effectDurationFrames + 10) {
      if (e12.mirrorCurseFrames > 0) e12.update()
    }
    assertEquals("ch_12 Mirror Curse must expire cleanly", 0, e12.mirrorCurseFrames)
    assertEquals(TrollTrapState.RETIRED, totem2.state)

    // ch_13: Conveyor #1 horizontal push + Split Bridge wings vs center drop + Belt Guard #8 telegraph (14f) + Mirage #9
    val e13 = newEngineFor("ch_13")
    val conv1 = e13.trollTraps.first { it.id == 1 && it.type == TrollTrapType.REVERSE_CONVEYOR_BELT }
    val convStartSign = conv1.gustSign
    e13.readWorldStateLocked {
      e13.player.x = 8.0f * t
      e13.player.y = 13f * t - e13.player.collisionHeight
      e13.player.isGrounded = true
      e13.player.vx = 0f
    }
    val beforeBeltX = e13.player.x
    repeat(4) { e13.update() }
    assertTrue("ch_13 Conveyor #1 must push grounded player horizontally", e13.player.x != beforeBeltX)
    repeat(conv1.lockedCycleFrames + 4) { e13.update() }
    assertEquals("ch_13 Conveyor #1 must flip direction after cycle", -convStartSign, conv1.gustSign, 0.001f)

    val bridge3 = e13.trollTraps.first { it.id == 3 && it.type == TrollTrapType.SPLIT_BRIDGE }
    bridge3.state = TrollTrapState.ACTIVE
    bridge3.auxProgress = 0.7f
    e13.readWorldStateLocked {
      e13.player.x = bridge3.x + 8f
      e13.player.y = bridge3.y - e13.player.collisionHeight + 1f
      e13.player.prevY = e13.player.y - 3f
      e13.player.vy = 2f
    }
    e13.update()
    assertTrue("Split Bridge #3 outer wing must support standing", e13.player.isGrounded)

    val guard8 = e13.trollTraps.first { it.id == 8 && it.type == TrollTrapType.SURPRISE_SPIKE_POP }
    assertEquals(14, guard8.telegraphDurationFrames)
    e13.readWorldStateLocked {
      e13.player.x = guard8.triggerMinX + 8f
      e13.player.y = 13f * t - e13.player.collisionHeight
      e13.player.isGrounded = true
    }
    e13.update()
    assertEquals("Belt Guard #8 must warn first (TELEGRAPH)", TrollTrapState.TELEGRAPH, guard8.state)
    assertFalse("Belt Guard #8 telegraph must not kill", e13.isDying)

    // ch_14: Launch Betrayal Pad #1 upward impulse & spike morph cycle + Rising Ember Surge #2 cycle
    val e14 = newEngineFor("ch_14")
    val pad1 = e14.trollTraps.first { it.id == 1 && it.type == TrollTrapType.LAUNCH_BETRAYAL_PAD }
    e14.readWorldStateLocked {
      e14.player.x = pad1.x + 8f
      e14.player.y = pad1.y - e14.player.collisionHeight + 2f
      e14.player.vy = 1f
    }
    e14.update()
    assertTrue("Launch Pad #1 must launch player upward", e14.player.vy < -14f)
    assertEquals(TrollTrapState.TELEGRAPH, pad1.state)
    repeat(pad1.telegraphDurationFrames + 2) {
      e14.readWorldStateLocked { e14.player.x = 2f * t; e14.player.y = 11f * t }
      e14.update()
    }
    assertEquals("Launch Pad #1 morphs into active spiked hazard", TrollTrapState.ACTIVE, pad1.state)
    repeat(pad1.cycleFrames + 10) {
      e14.readWorldStateLocked { e14.player.x = 2f * t; e14.player.y = 11f * t }
      e14.update()
    }
    assertEquals("Launch Pad #1 must cycle back to ARMED before maxActivations", TrollTrapState.ARMED, pad1.state)

    val ember2 = e14.trollTraps.first { it.id == 2 && it.type == TrollTrapType.RISING_EMBER_SURGE }
    val emberInitialY = ember2.initialY
    e14.readWorldStateLocked {
      e14.player.x = ember2.triggerMinX + 16f
      e14.player.y = 8f * t
      e14.player.isGrounded = true
    }
    e14.update()
    assertEquals(TrollTrapState.TELEGRAPH, ember2.state)
    repeat(160) {
      e14.readWorldStateLocked { e14.player.x = 2f * t; e14.player.y = 11f * t }
      e14.update()
    }
    assertEquals("Ember Surge #2 must recede back to initialY & re-arm", emberInitialY, ember2.y, 1f)
    assertEquals(TrollTrapState.ARMED, ember2.state)

    // ch_15: Decoy Switch #1 -> Ceiling #2, Locked Rune Gate #3 solid -> Coin #2 unlock, Observation Perch safety above Crush Wall #7, Mirage #10
    val e15 = newEngineFor("ch_15")
    val decoySw = e15.trollTraps.first { it.id == 1 && it.type == TrollTrapType.BETRAYAL_SWITCH }
    val decoyCeil = e15.trollTraps.first { it.id == 2 && it.type == TrollTrapType.FALLING_CEILING_BLOCK }
    val gate3 = e15.trollTraps.first { it.id == 3 && it.type == TrollTrapType.LOCKED_RUNE_GATE }
    assertTrue("Gate #3 starts solid", gate3.isSolid)
    e15.readWorldStateLocked {
      e15.player.x = decoySw.x + 8f
      e15.player.y = 13f * t - e15.player.collisionHeight
      e15.player.isGrounded = true
    }
    e15.update()
    repeat(5) {
      e15.readWorldStateLocked { e15.player.x = 2f * t; e15.player.y = 11f * t }
      e15.update()
    }
    assertEquals("Decoy Switch #1 triggers Falling Ceiling #2 instead of unlocking Gate #3", TrollTrapState.ACTIVE, decoyCeil.state)
    assertTrue("Gate #3 remains locked after decoy switch", gate3.isSolid)

    val c2 = e15.coins.first { it.id == 2 }
    e15.readWorldStateLocked {
      e15.player.x = c2.x - e15.player.collisionWidth * 0.5f
      e15.player.y = c2.y - e15.player.collisionHeight * 0.5f
    }
    repeat(30) { e15.update() }
    assertFalse("Gate #3 must unlock after Key Coin #2", gate3.isSolid)
    assertEquals(TrollTrapState.RETIRED, gate3.state)

    val crush7 = e15.trollTraps.first { it.id == 7 && it.type == TrollTrapType.MOVING_CRUSH_WALL }
    assertTrue("Observation Perch Y=10.6T must sit cleanly above Moving Crush Wall #7 top", 10.6f * t <= crush7.initialY)
    val mirage15 = e15.trollTraps.first { it.id == 10 && it.type == TrollTrapType.FAKE_EXIT_DOOR }
    assertFalse(mirage15.killsPlayer)
  }

  @Test
  fun test03_doubleJumpCheckpointRollbackFullRetryAndTrapCoinExitRestoration11To15() {
    val t = World1Levels.TILE_SIZE

    // 1. Verify Double Jump charge, mid-air boundary (no 3rd jump), & landing reset in ch_14 high basin
    val dj = newEngineFor("ch_14")
    dj.readWorldStateLocked {
      dj.player.x = 34.0f * t
      dj.player.y = 10.6f * t - dj.player.collisionHeight
      dj.player.isGrounded = true
    }
    dj.update()
    assertEquals(ChaosGameEngine.MAX_AIR_JUMPS, dj.player.airJumpsRemaining)
    stepInputs(dj, frames = 8, jump = true)
    assertFalse(dj.player.hasDoubleJumpedThisAirborne)
    stepInputs(dj, frames = 5, jump = false)
    stepInputs(dj, frames = 2, jump = true)
    assertTrue("Mid-air second press must trigger Double Jump", dj.player.hasDoubleJumpedThisAirborne)
    assertEquals(0, dj.player.airJumpsRemaining)
    stepInputs(dj, frames = 3, jump = false)
    val vyBeforeThird = dj.player.vy
    stepInputs(dj, frames = 1, jump = true)
    assertTrue("3rd air jump must remain blocked", dj.player.vy >= vyBeforeThird)

    // Verify landing resets airJumpsRemaining and optional Double-Jump Coin #5 in ch_15 is reachable via Double Jump
    val dj15 = newEngineFor("ch_15")
    dj15.readWorldStateLocked {
      dj15.player.x = 44.3f * t
      dj15.player.y = 13.0f * t - dj15.player.collisionHeight
      dj15.player.isGrounded = true
    }
    dj15.update()
    stepInputs(dj15, frames = 10, right = false, jump = true)
    stepInputs(dj15, frames = 2, right = false, jump = false)
    stepInputs(dj15, frames = 8, right = true, jump = true)
    assertTrue("Double Jump must reach optional Coin #5 (9.0T) in ch_15", dj15.coins.first { it.id == 5 }.isCollected)
    assertEquals("Collecting ch_15 Coin #5 arms Sanctum Drop #9", TrollTrapState.ACTIVE, dj15.trollTraps.first { it.id == 9 }.state)

    // 2. Verify Checkpoint Bell rollback, idle spawn-safety, & full retry across ALL ch_11..ch_15
    for (levelId in 11..15) {
      val cid = "ch_%02d".format(levelId)
      val engine = newEngineFor(cid)
      val bell = engine.tiles.first { it.type == TileType.CHECKPOINT_BELL }

      // Collect Coin #1 before checkpoint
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

      // Collect post-checkpoint Coin #5 & mutate post-checkpoint traps/exit
      val coin5 = engine.coins.first { it.id == 5 }
      engine.readWorldStateLocked {
        engine.player.x = coin5.x - engine.player.collisionWidth * 0.5f
        engine.player.y = coin5.y - engine.player.collisionHeight * 0.5f
      }
      engine.update()
      assertTrue("$cid post-checkpoint Coin #5 must collect", coin5.isCollected)

      val postTrap = engine.trollTraps.last { it.x >= bell.x && it.triggerType != TrapTriggerType.ON_TIMER_CYCLE }
      postTrap.state = TrollTrapState.RETIRED
      val relocExit = engine.trollTraps.firstOrNull { it.type == TrollTrapType.RELOCATING_EXIT_DOOR }
      if (relocExit != null) {
        engine.readWorldStateLocked {
          engine.player.x = (relocExit.triggerMinX + relocExit.triggerMaxX) * 0.5f
          engine.player.y = 11f * t
        }
        engine.update()
        assertTrue("$cid relocating exit should fire before death", relocExit.hasRelocated)
      }

      // Trigger trap-death sequence & advance through fast respawn
      engine.startDeathSequence("OOF!", "batch3_rollback_$cid")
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
      if (relocExit != null) {
        assertFalse("$cid relocating exit flag rolls back", relocExit.hasRelocated)
      }
      assertEquals("$cid exit X restores on rollback", engine.level.exitX, engine.currentExitX, 1f)

      // Idle safety at checkpoint
      repeat(20) { engine.update() }
      assertEquals("$cid idle at checkpoint must never spawn-kill", 1, engine.deathCount)

      // Full retry restores everything cleanly
      engine.resetCurrentChallenge()
      assertFalse("$cid full retry clears checkpoint", engine.hasCheckpointActivated)
      assertEquals(engine.level.spawnX, engine.player.x, 1f)
      assertTrue("$cid full retry resets all coins", engine.coins.none { it.isCollected })
      assertTrue("$cid full retry resets all traps", engine.trollTraps.all {
        it.state == TrollTrapState.ARMED && !it.hasRelocated && it.activationCount == 0
      })
      assertEquals(engine.level.exitX, engine.currentExitX, 1f)
    }
  }

  @Test
  fun test04_sequentialCampaignProgressionCh11ThroughCh16AndSaveSchemaV3RoundTrip() {
    val repo = SaveRepository(app)
    val ch11 = ChallengeCatalog.findById("ch_11")!!
    val completedBatch1And2 = (1..10).map { "ch_%02d".format(it) }.toSet()
    val seedRecords = (1..10).associate { idx ->
      val id = "ch_%02d".format(idx)
      id to ChallengeRecord(
          challengeId = id,
          completed = true,
          bestTimeMs = 12_000L + idx * 400L,
          bestScore = 920,
          stars = 3,
          leastDeaths = 1
      )
    }

    repo.saveContinuousRunState(
        ContinuousRunPersistedState(
            schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
            isRunActive = true,
            isRunInForeground = false,
            isRunCompleted = false,
            activeChallengeId = ch11.challengeId,
            activeChallengeSeed = ch11.challengeSeed,
            activeConfigVersion = ch11.configVersion,
            activeAdaptiveTier = AdaptiveTier.STANDARD,
            currentChallengeDeaths = 0,
            completedChallengeIds = completedBatch1And2,
            challengeRecords = seedRecords,
            cumulativeRunTimerMs = 120_000L,
            cumulativeDeaths = 10,
            cumulativeScore = 9_200,
            bestRunTimeMs = 0L,
            bestRunScore = 0,
            bestRunLeastDeaths = -1
        ),
        syncCommit = true
    )

    val vm = GameStateViewModel(app)
    assertEquals(11, vm.highestUnlockedOrderIndex.value)
    assertEquals("ch_11", vm.activeCampaignChallengeId.value)
    assertTrue(vm.isChallengeUnlocked("ch_11"))
    assertFalse("ch_12 must be locked before ch_11 clear", vm.isChallengeUnlocked("ch_12"))
    assertFalse("ch_16 must be locked before ch_15 clear", vm.isChallengeUnlocked("ch_16"))

    // 1. Continuous campaign resume on ch_11 -> completing auto-advances to ch_12 & unlocks 12
    vm.startOrContinueContinuousRun()
    assertEquals("ch_11", vm.gameEngine?.activeChallengeId)
    completeActiveStage(vm.gameEngine!!)
    assertEquals(12, vm.highestUnlockedOrderIndex.value)
    assertTrue(vm.isChallengeUnlocked("ch_12"))
    assertFalse(vm.isChallengeUnlocked("ch_13"))
    assertEquals("ch_12", vm.gameEngine?.activeChallengeId)

    // 2. Single-stage & NEXT LEVEL progression ch_12 -> ch_13 -> ch_14 -> ch_15 -> ch_16
    for (levelId in 12..15) {
      val cid = "ch_%02d".format(levelId)
      assertTrue(vm.startCampaignLevel(cid, enforceUnlock = true))
      completeActiveStage(vm.gameEngine!!)
      val nextIdx = levelId + 1
      assertEquals(nextIdx, vm.highestUnlockedOrderIndex.value)
      assertTrue(vm.isChallengeUnlocked("ch_%02d".format(nextIdx)))
      assertTrue("NEXT LEVEL flow advances to ch_%02d".format(nextIdx), vm.startNextCampaignLevel())
    }
    assertEquals("ch_16", vm.gameEngine?.activeChallengeId)
    assertEquals(16, vm.highestUnlockedOrderIndex.value)

    // Verify CharacterSkill.CRITTER_STOMP unlocks on ch_15 completion and persists across cold restart
    val unlockedBeforeRestart = repo.getUnlockedCharacterSkills()
    assertTrue("Completing ch_15 must unlock CharacterSkill.CRITTER_STOMP", unlockedBeforeRestart.contains(CharacterSkill.CRITTER_STOMP))

    // Cold restart & Save Schema v3 round-trip check
    val restarted = GameStateViewModel(app)
    val loaded = repo.loadContinuousRunState()
    assertEquals(SaveRepository.SAVE_SCHEMA_VERSION, loaded.schemaVersion)
    assertEquals(16, restarted.highestUnlockedOrderIndex.value)
    assertEquals("ch_16", restarted.activeCampaignChallengeId.value)
    assertTrue(repo.getUnlockedCharacterSkills().contains(CharacterSkill.CRITTER_STOMP))
    for (idx in 1..15) {
      val id = "ch_%02d".format(idx)
      assertTrue(restarted.isChallengeUnlocked(id))
      assertTrue(loaded.completedChallengeIds.contains(id))
      assertNotNull(loaded.challengeRecords[id])
    }
    for (idx in 11..15) {
      val id = "ch_%02d".format(idx)
      val spec = MasteryCatalog.specFor(id)
      assertNotNull("Mastery spec must exist for $id", spec)
      assertEquals(3, spec!!.objectives.size)
    }
    assertEquals(seedRecords["ch_06"]!!.bestTimeMs, loaded.challengeRecords["ch_06"]!!.bestTimeMs)
  }

  @Test
  fun test05_strictPreservationLevels1To10And16To200CharactersFairnessAndUnchangedContracts() {
    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
    assertEquals(4, PlayableCharacter.entries.size)

    // Verify Levels 1–5 untouched
    val expectedBatch1Titles = listOf(
        "The Easy Start",
        "The Fake Safe Path",
        "The Exit Is Lying",
        "The Floor Has Plans",
        "Almost There"
    )
    for (i in 1..5) {
      val lvl = World1Levels.createLevel(i)
      assertEquals(expectedBatch1Titles[i - 1], lvl.title)
      assertEquals(4, lvl.coins.size)
    }

    // Verify Levels 6–10 untouched
    val expectedBatch2Titles = listOf(
        "The Cracking Road",
        "Tilted Trouble",
        "The Runaway Floor",
        "The Fake Finish",
        "Walls Are Watching"
    )
    for (i in 6..10) {
      val cid = "ch_%02d".format(i)
      val lvl = ChallengeCatalog.createLockedConfig(cid, AdaptiveTier.STANDARD)!!.levelDefinition
      assertEquals(expectedBatch2Titles[i - 6], lvl.title)
      assertEquals(5, lvl.coins.size)
    }

    // Verify buildChallenge16 (ch_16 inside ExpertChallenges13To16.kt) remained structurally untouched
    val ch16 = ExpertChallenges13To16.buildChallenge16()
    assertEquals(16, ch16.levelId)
    assertEquals("Beam & Gale", ch16.title)
    assertEquals(42, ch16.tiles.size)
    assertEquals(5, ch16.coins.size)
    assertEquals(8, ch16.trollTraps.size)
    assertEquals(46.8f * World1Levels.TILE_SIZE, ch16.exitX, 0.01f)

    // Verify all 200 catalog IDs/orders/seeds + TrapFairnessPolicy across all 4 AdaptiveTiers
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
