package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeRecord
import com.example.data.ContinuousRunPersistedState
import com.example.data.ExpertChallenges13To16
import com.example.data.MasteryCatalog
import com.example.data.MasteryObjectiveKind
import com.example.data.PlayableCharacter
import com.example.data.SaveRepository
import com.example.data.TileType
import com.example.data.TrapTriggerType
import com.example.data.TrollTrapState
import com.example.data.TrollTrapType
import com.example.data.VeryDifficultChallenges17To20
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
 * Batch 4 Regression Suite — Levels 16–20 (ch_16..ch_20) + Strict Preservation Guard for ch_01..ch_15 & ch_21..ch_200.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Batch4Levels16To20RegressionTest {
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
  fun test01_levels16To20ReachabilityAndRealControllerZeroDeathPlaythroughs() {
    val t = World1Levels.TILE_SIZE

    // 0. Idle spawn-safety across ch_16..ch_20
    for (levelId in 16..20) {
      val cid = "ch_%02d".format(levelId)
      val e = newEngineFor(cid)
      repeat(18) { e.update() }
      assertTrue("$cid spawn must land cleanly", e.player.isGrounded)
      assertEquals("$cid idle at spawn must not trigger spawn kill", 0, e.deathCount)
    }

    // 1. End-to-end real controller zero-death + 0-coin (NO_COINS Ascetic Path) clear: ch_16 ("Beam & Gale")
    val e16 = newEngineFor("ch_16")
    runUntilX(e16, 4.1f * t)
    val beam16 = e16.trollTraps.first { it.id == 1 }
    // Wait for beam #1 active window to cycle back to ARMED so ground sprint skips optional Coin #1 overhead
    if (beam16.state != TrollTrapState.ARMED) {
      waitUntil(e16, description = { "ch_16 Beam #1 returns to ARMED" }) { beam16.state == TrollTrapState.ARMED }
    } else {
      waitUntil(e16, description = { "ch_16 Beam #1 fresh ARMED window" }) {
        beam16.state == TrollTrapState.ARMED && beam16.stateTimerFrames < 20
      }
    }
    runUntilX(e16, 14.3f * t) // Cross beam corridor safely before next active pulse
    // Cross Tilting Plank #2 (15..19T) & jump cleanly over Landing Slam #7 (21.0T)
    runUntilX(e16, 19.1f * t)
    stepInputs(e16, frames = 16, right = true, jump = true)
    waitUntilGrounded(e16, right = true)
    runUntilX(e16, 22.4f * t)
    stepInputs(e16, frames = 14, right = true, jump = true) // Hop gap 23..24T onto Checkpoint 25..29T
    waitUntilGrounded(e16, right = false)
    runUntilX(e16, 27.0f * t)
    assertTrue("ch_16 Checkpoint Bell must activate", e16.hasCheckpointActivated)

    // Crossfire chamber: trigger Reversing Saw #4 at 30.8T, wait for fakeout reverse to finish, then Double-Jump cleanly onto Wind-Bypass Perch (35.0..36.8T, Y=9.6T)
    runUntilX(e16, 30.8f * t)
    val saw16 = e16.trollTraps.first { it.id == 4 }
    assertEquals(TrollTrapState.ACTIVE, saw16.state)
    waitUntil(e16, maxFrames = 140, description = { "ch_16 Saw #4 finishes fakeout reverse and clears right" }) {
      saw16.activationCount >= 2 && saw16.x >= 35.5f * t && saw16.gustSign > 0f
    }
    runUntilX(e16, 33.0f * t) // Pass cleanly under Coin #3 (32.2T, 11.4T) without collecting it
    // Gain altitude cleanly before Perch overhang (35.0T), then Double-Jump across onto Perch (35.0..36.8T, Y=9.6T)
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
    // Hop onto Evasive Platform #6 (40.3..42.7T) then Double-Jump high over Final Laser #8 (44.2..46.6T) into Sun Gate 46.8T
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
    assertEquals("ch_16 Ascetic Path (NO_COINS) should allow 0-coin real clear", 0, e16.coins.count { it.isCollected })
    assertTrue("ch_16 real-controller run must reach Sun Gate", e16.isVictorious)

    // 2. End-to-end real controller zero-death run: ch_17 ("Clockwork Ambush")
    val e17 = newEngineFor("ch_17")
    runUntilX(e17, 5.1f * t)
    stepInputs(e17, frames = 14, right = true, jump = true) // Hop onto belt -> Pincer chamber
    waitUntilGrounded(e17, right = true)
    runUntilX(e17, 11.4f * t)
    // Take upper Pincer Overpass (13.4..15.0T, Y=10.2T) or rush cleanly across center safe zone
    stepInputs(e17, frames = 14, right = true, jump = true)
    stepInputs(e17, frames = 2, right = true, jump = false)
    stepInputs(e17, frames = 8, right = true, jump = true)
    waitUntilGrounded(e17, right = false)
    assertTrue("ch_17 Pincer Overpass should sit above Pincer jaws", e17.player.y < 10.6f * t)
    runUntilX(e17, 16.3f * t) // Drop onto 16..18T safely -> wait if Aftershock #3 chained before passing 17.5T
    waitUntilGrounded(e17, right = false)
    val aftershock17 = e17.trollTraps.first { it.id == 3 }
    if (aftershock17.state != TrollTrapState.ARMED) {
      waitUntil(e17, description = { "ch_17 Aftershock #3 clears" }) { aftershock17.state == TrollTrapState.RETIRED }
    }
    runUntilX(e17, 20.6f * t)
    // Jump cleanly across Disappearing Seam #7 (21.1..22.9T) & 24T gap onto Checkpoint Sanctuary (25..29T)
    stepInputs(e17, frames = 16, right = true, jump = true)
    waitUntilGrounded(e17, right = false)
    runUntilX(e17, 22.8f * t)
    stepInputs(e17, frames = 15, right = true, jump = true)
    waitUntilGrounded(e17, right = false)
    runUntilX(e17, 27.0f * t)
    assertTrue("ch_17 Checkpoint Bell must activate", e17.hasCheckpointActivated)

    // Cross Conveyor #4 (30..34T) -> stop cleanly at 34.4T before Vertical Clockwork Beam #9 (35.2T)
    runUntilX(e17, 34.0f * t)
    val vBeam17 = e17.trollTraps.first { it.id == 9 }
    waitUntil(e17, description = { "ch_17 Vertical Beam #9 is safely ARMED" }) {
      vBeam17.state == TrollTrapState.ARMED && vBeam17.stateTimerFrames < 28
    }
    runUntilX(e17, 36.0f * t) // Trigger Rebound Saw #5 & vault cleanly over it onto 39.8T
    stepInputs(e17, frames = 16, right = true, jump = true)
    waitUntilGrounded(e17, right = true)
    // Sprint straight outrunning Stalker Crush Wall #6 (5.4f < 6.5f) skipping optional Catwalk Coin #5 -> clean Sun Gate 48.5T
    runUntilX(e17, 49.0f * t, maxFrames = 300)
    assertEquals(0, e17.deathCount)
    assertTrue("ch_17 real-controller run must reach Sun Gate", e17.isVictorious)

    // 3. End-to-end real controller zero-death run: ch_18 ("Skyward Mirage")
    val e18 = newEngineFor("ch_18")
    runUntilX(e18, 4.2f * t)
    // Trigger Launch Pad #1 -> ride sky launch onto Sky Island (7.8..10.8T, Y=9.8T)
    waitUntil(e18, maxFrames = 90, description = { "ch_18 Launch Pad #1 launches player upward" }) {
      stepInputs(e18, frames = 1, right = true, jump = false)
      e18.player.vy < -14f
    }
    stepInputs(e18, frames = 22, right = true, jump = false)
    waitUntilGrounded(e18, right = false)
    assertTrue("ch_18 Launch Pad #1 must deliver onto Sky Island", e18.player.y < 10.2f * t && e18.player.x >= 7.5f * t)
    runUntilX(e18, 10.3f * t)
    // Jump onto Evasive Platform #3 (12.0..14.4T) -> wait as it glides sideways to 14.8..17.2T
    stepInputs(e18, frames = 16, right = true, jump = true)
    waitUntilGrounded(e18, right = false)
    val evasive18 = e18.trollTraps.first { it.id == 3 }
    waitUntil(e18, description = { "ch_18 Evasive Platform #3 reaches targetX" }) {
      evasive18.x >= 14.6f * t
    }
    runUntilX(e18, 16.8f * t)
    stepInputs(e18, frames = 18, right = true, jump = true) // Clear #7 Disappearing Floor cleanly onto 20..22T
    waitUntilGrounded(e18, right = true)
    runUntilX(e18, 25.0f * t)
    assertTrue("ch_18 Checkpoint Bell must activate", e18.hasCheckpointActivated)

    // Ride Yo-Yo Platform #4 without Double-Jumping into Coin #3 -> hop onto 32.5..34.7T sky ledge -> 36..52T deck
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
    // Approach Fleeing Gate #6 at 41.0T -> trigger hop 1 (to 45.5T) while Double-Jumping onto Sky Terrace Overpass (42.8..44.6T) above Chase Spike #8!
    runUntilX(e18, 40.5f * t)
    assertFalse("ch_18 Mirage #9 must not kill", e18.isDying)
    stepInputs(e18, frames = 12, right = true, jump = true)
    stepInputs(e18, frames = 2, right = true, jump = false)
    stepInputs(e18, frames = 6, right = true, jump = true)
    waitUntilGrounded(e18, right = false)
    // Continue right across 45.5T (hop 2 -> 49.0T) into final Sun Gate 49.0T!
    runUntilX(e18, 50.0f * t, maxFrames = 260)
    assertEquals(0, e18.deathCount)
    assertTrue("ch_18 real-controller run must catch Fleeing Gate #6 cleanly", e18.isVictorious)

    // 4. End-to-end real controller zero-death run: ch_19 ("Curse of the Totem")
    val e19 = newEngineFor("ch_19")
    // Trigger Mirror Totem #1 safely and wait out mirror inversion cleanly while skipping Coin #1 (#8 Totem Tax)
    runUntilX(e19, 4.4f * t)
    waitUntil(e19, maxFrames = 170, description = { "ch_19 Mirror Totem #1 curse expires" }) {
      e19.mirrorCurseFrames == 0 && e19.trollTraps.first { it.id == 1 }.state == TrollTrapState.RETIRED
    }
    runUntilX(e19, 16.5f * t) // Cross Belt #2 cleanly onto stone staging 16..19T
    // Vault cleanly over Sky Drop #3 (18.2T) & Disappearing Floor #7 (20.1..21.9T)
    stepInputs(e19, frames = 16, right = true, jump = true)
    waitUntilGrounded(e19, right = true)
    runUntilX(e19, 19.7f * t)
    stepInputs(e19, frames = 16, right = true, jump = true)
    waitUntilGrounded(e19, right = false)
    runUntilX(e19, 22.3f * t)
    stepInputs(e19, frames = 14, right = true, jump = true) // Hop gap 23T onto Checkpoint 24..28T
    waitUntilGrounded(e19, right = false)
    runUntilX(e19, 26.0f * t)
    assertTrue("ch_19 Checkpoint Bell must activate", e19.hasCheckpointActivated)

    // Trigger Mirror Totem #4 at ~28.9T & wait for curse expiry
    var approachTotemFrames = 0
    while (e19.mirrorCurseFrames == 0 && approachTotemFrames < 120) {
      stepInputs(e19, frames = 1, right = true, jump = false)
      approachTotemFrames++
    }
    assertTrue("ch_19 Mirror Totem #4 must activate cleanly", e19.mirrorCurseFrames > 0)
    waitUntil(e19, maxFrames = 170, description = { "ch_19 Mirror Totem #4 curse expires" }) {
      e19.mirrorCurseFrames == 0 && e19.trollTraps.first { it.id == 4 }.state == TrollTrapState.RETIRED
    }
    // Stage before Low Beam #5 on fresh ARMED window and sprint low lane cleanly to 41.3T
    runUntilX(e19, 32.6f * t)
    val lowBeam19 = e19.trollTraps.first { it.id == 5 }
    waitUntil(e19, description = { "ch_19 Low Beam #5 fresh ARMED window" }) {
      lowBeam19.state == TrollTrapState.ARMED && lowBeam19.stateTimerFrames < 10
    }
    runUntilX(e19, 41.3f * t)
    // Double-jump cleanly over deadly Fake Safe #6 (42.5..44.5T) onto Finale Deck (46..52T), skipping high Coin #5 (8.6T)
    stepInputs(e19, frames = 14, right = true, jump = true)
    stepInputs(e19, frames = 2, right = true, jump = false)
    stepInputs(e19, frames = 8, right = true, jump = true)
    waitUntilGrounded(e19, right = true)
    runUntilX(e19, 49.5f * t)
    assertEquals(0, e19.deathCount)
    assertTrue("ch_19 real-controller run must reach Sun Gate", e19.isVictorious)

    // 5. End-to-end real controller zero-death + 0-coin (NO_COINS Ascetic Path) clear: ch_20 ("Domino Cavern")
    val e20 = newEngineFor("ch_20")
    runUntilX(e20, 5.4f * t)
    // Jump onto Upper Arch (8..10T, Y=10.2T) skipping Coin #1 (11.6T) below solid stone!
    stepInputs(e20, frames = 16, right = true, jump = true)
    waitUntilGrounded(e20, right = true)
    assertTrue("ch_20 Upper Arch must lift Aarav cleanly over Coin #1", e20.player.y < 10.6f * t)
    assertFalse("ch_20 Coin #1 must remain uncollected via Upper Arch", e20.coins.first { it.id == 1 }.isCollected)
    runUntilX(e20, 10.4f * t)
    // Jump cleanly across Upper Trap #7 (11.5..13.5T) onto Landing Arch 14..16T skipping high Coin #2 (6.2T)
    stepInputs(e20, frames = 14, right = true, jump = true)
    waitUntilGrounded(e20, right = true)
    runUntilX(e20, 16.6f * t)
    waitUntilGrounded(e20, right = false) // Drop cleanly onto 17..23T
    runUntilX(e20, 19.0f * t)
    // Small hop cleanly over Coin #3 (20.5T, 11.4T) or verify Ascetic Path stays at 0 coins
    stepInputs(e20, frames = 14, right = true, jump = true)
    waitUntilGrounded(e20, right = false)
    // Trigger harmless mirage #8 at 21.8T, hop gap 24T onto Checkpoint 25..29T
    runUntilX(e20, 23.0f * t)
    stepInputs(e20, frames = 14, right = true, jump = true)
    waitUntilGrounded(e20, right = false)
    runUntilX(e20, 27.0f * t)
    assertTrue("ch_20 Checkpoint Bell must activate", e20.hasCheckpointActivated)

    // Cross Split Bridge #4 -> hop onto Floating Island 38.0..40.4T -> Finale Deck 43..53T
    runUntilX(e20, 35.0f * t)
    stepInputs(e20, frames = 13, right = true, jump = true) // Clear Split Bridge #4 before it drops & keep Chain B ember below
    waitUntilGrounded(e20, right = true)
    runUntilX(e20, 39.8f * t)
    stepInputs(e20, frames = 16, right = true, jump = true) // Clear ember chasm onto Finale Deck 43..53T
    waitUntilGrounded(e20, right = true)
    // Approach 47.0T triggering Relocating Sun Gate #9 (48.0T -> 50.8T) while jumping cleanly over Domino Spike #10 (49.6T)!
    runUntilX(e20, 47.0f * t)
    assertEquals(50.8f * t, e20.currentExitX, 2f)
    stepInputs(e20, frames = 18, right = true, jump = true)
    waitUntilGrounded(e20, right = true)
    if (!e20.isVictorious) runUntilX(e20, 51.5f * t, maxFrames = 90)
    assertEquals(0, e20.deathCount)
    assertEquals("ch_20 Ascetic Path (NO_COINS) should allow 0-coin real clear", 0, e20.coins.count { it.isCollected })
    assertTrue("ch_20 real-controller run must reach relocated Sun Gate", e20.isVictorious)
  }

  @Test
  fun test02_triggerActivationChainingRetirementAndCollisionBoundariesAcross16To20() {
    val t = World1Levels.TILE_SIZE

    // ch_16: Beam #1 telegraph safe vs active lethal, Opening Ambush Wall #5 lift, ground-bounded Landing Slam #7 mid-air skip
    val e16 = newEngineFor("ch_16")
    val beam16 = e16.trollTraps.first { it.id == 1 && it.type == TrollTrapType.TELEGRAPHED_RUNE_BEAM }
    assertEquals(14, beam16.telegraphDurationFrames)
    var sawTelegraph = false
    repeat(beam16.cycleFrames + 4) {
      e16.update()
      if (beam16.state == TrollTrapState.TELEGRAPH) {
        sawTelegraph = true
        e16.readWorldStateLocked {
          e16.player.x = beam16.x + 12f
          e16.player.y = 13f * t - e16.player.collisionHeight
          e16.player.isGrounded = true
        }
        e16.update()
        assertFalse("ch_16 Beam #1 TELEGRAPH must not kill player", e16.isDying)
      }
    }
    assertTrue("ch_16 Beam #1 must enter TELEGRAPH before ACTIVE", sawTelegraph)

    val e16Air = newEngineFor("ch_16")
    val slam7 = e16Air.trollTraps.first { it.id == 7 && it.type == TrollTrapType.FALLING_CEILING_BLOCK }
    e16Air.readWorldStateLocked {
      e16Air.player.x = 21.0f * t
      e16Air.player.y = 9.5f * t // Mid-air clean arc above triggerMinY=11.4T
      e16Air.player.vy = 0f
      e16Air.player.isGrounded = false
    }
    e16Air.update()
    assertEquals("Mid-air vault above 11.4T must not trip Landing Slam #7", TrollTrapState.ARMED, slam7.state)
    e16Air.readWorldStateLocked {
      e16Air.player.x = 21.0f * t
      e16Air.player.y = 13f * t - e16Air.player.collisionHeight
      e16Air.player.isGrounded = true
    }
    e16Air.update()
    assertEquals("Landing inside 20.6..22.0T ground zone trips Landing Slam #7", TrollTrapState.ACTIVE, slam7.state)

    // ch_17: Pincer #2 -> Aftershock #3 chain, Vertical Beam #9 TELEGRAPH->ACTIVE, Mirage #10 harmless, Coin #5 -> Drop #8
    val e17 = newEngineFor("ch_17")
    val pincer2 = e17.trollTraps.first { it.id == 2 && it.type == TrollTrapType.PINCER_WALLS }
    val aftershock3 = e17.trollTraps.first { it.id == 3 && it.type == TrollTrapType.SURPRISE_SPIKE_POP }
    val vBeam9 = e17.trollTraps.first { it.id == 9 && it.type == TrollTrapType.TELEGRAPHED_RUNE_BEAM }
    val mirage17 = e17.trollTraps.first { it.id == 10 && it.type == TrollTrapType.FAKE_EXIT_DOOR }
    assertFalse("ch_17 Mirage #10 must be harmless", mirage17.killsPlayer)

    e17.readWorldStateLocked {
      e17.player.x = pincer2.triggerMinX + 12f
      e17.player.y = 13f * t - e17.player.collisionHeight
      e17.player.isGrounded = true
    }
    e17.update()
    assertEquals(TrollTrapState.TELEGRAPH, pincer2.state)
    repeat(pincer2.telegraphDurationFrames + aftershock3.chainDelayFrames + 4) {
      e17.readWorldStateLocked { e17.player.x = 2f * t; e17.player.y = 11f * t }
      e17.update()
    }
    assertEquals("Pincer #2 chains Aftershock #3", TrollTrapState.ACTIVE, aftershock3.state)

    var vBeamStates = mutableSetOf<TrollTrapState>()
    repeat(vBeam9.cycleFrames + 5) {
      e17.update()
      vBeamStates.add(vBeam9.state)
    }
    assertTrue(vBeamStates.contains(TrollTrapState.TELEGRAPH) && vBeamStates.contains(TrollTrapState.ACTIVE))

    val c5_17 = e17.coins.first { it.id == 5 }
    val drop8_17 = e17.trollTraps.first { it.id == 8 && it.type == TrollTrapType.FALLING_CEILING_BLOCK }
    e17.readWorldStateLocked {
      e17.player.x = c5_17.x - e17.player.collisionWidth * 0.5f
      e17.player.y = c5_17.y - e17.player.collisionHeight * 0.5f
    }
    e17.update()
    assertTrue("ch_17 Catwalk Coin #5 must collect", c5_17.isCollected)
    repeat(drop8_17.chainDelayFrames + 3) {
      e17.readWorldStateLocked { e17.player.x = 2f * t; e17.player.y = 11f * t }
      e17.update()
    }
    assertEquals("ch_17 Catwalk Coin #5 chains Clockwork Drop #8", TrollTrapState.ACTIVE, drop8_17.state)

    // ch_18: Launch Pad #1 + Evasive #3 + Fleeing Gate #6 2-hop -> Chase Trap #8 chain + Coin #3 Ignition #5
    val e18 = newEngineFor("ch_18")
    val flee6 = e18.trollTraps.first { it.id == 6 && it.type == TrollTrapType.FLEEING_SUN_GATE }
    val chase8 = e18.trollTraps.first { it.id == 8 && it.type == TrollTrapType.SURPRISE_SPIKE_POP }
    e18.readWorldStateLocked {
      e18.player.x = 40.5f * t
      e18.player.y = 13f * t - e18.player.collisionHeight
      e18.player.isGrounded = true
    }
    e18.update()
    assertTrue("Fleeing Gate #6 enters ACTIVE hop", flee6.state == TrollTrapState.ACTIVE && flee6.hasRelocated)
    repeat(16) {
      e18.readWorldStateLocked { e18.player.x = 2f * t; e18.player.y = 11f * t }
      e18.update()
    }
    assertEquals(45.5f * t, e18.currentExitX, 2f)
    assertEquals(1, flee6.activationCount)
    assertEquals("Fleeing Gate #6 hop chains Chase Trap #8", TrollTrapState.ACTIVE, chase8.state)

    val ember5_18 = e18.trollTraps.first { it.id == 5 && it.type == TrollTrapType.RISING_EMBER_SURGE }
    val c3_18 = e18.coins.first { it.id == 3 }
    e18.readWorldStateLocked {
      e18.player.x = c3_18.x - e18.player.collisionWidth * 0.5f
      e18.player.y = c3_18.y - e18.player.collisionHeight * 0.5f
    }
    e18.update()
    assertEquals("ch_18 greedy Coin #3 ignites Ember Surge #5", TrollTrapState.ACTIVE, ember5_18.state)

    // ch_19: Mirror Totem #1 steering inversion & clean expiry + Dual-Lane Beam stagger (#5 vs #9) + lethal Fake Safe #6 + Coin #5 -> Spike #10
    val e19 = newEngineFor("ch_19")
    val totem1 = e19.trollTraps.first { it.id == 1 && it.type == TrollTrapType.MIRROR_CURSE_TOTEM }
    e19.readWorldStateLocked {
      e19.player.x = totem1.triggerMinX + 8f
      e19.player.y = 13f * t - e19.player.collisionHeight
      e19.player.isGrounded = true
    }
    e19.update()
    assertTrue("Mirror Totem #1 applies mirrorCurseFrames", e19.mirrorCurseFrames > 0)
    val xBeforeInvert = e19.player.x
    stepInputs(e19, frames = 5, right = true)
    assertTrue("Mirrored Right input moves player Left", e19.player.x < xBeforeInvert)

    val lowBeam = e19.trollTraps.first { it.id == 5 }
    val highBeam = e19.trollTraps.first { it.id == 9 }
    assertTrue(
        "Dual-Lane Beams #5 and #9 must use distinct staggered phases/cycles",
        lowBeam.phaseOffsetFrames != highBeam.phaseOffsetFrames && lowBeam.initialY != highBeam.initialY
    )

    val fakeSafe6 = e19.trollTraps.first { it.id == 6 && it.type == TrollTrapType.FAKE_SAFE_PLATFORM }
    e19.readWorldStateLocked {
      e19.player.x = fakeSafe6.x + 12f
      e19.player.y = fakeSafe6.y - e19.player.collisionHeight + 1f
      e19.player.prevY = e19.player.y - 3f
      e19.player.vy = 2f
    }
    repeat(3) { e19.update() }
    assertTrue("Stepping on ch_19 spiked Fake Safe #6 must kill", e19.isDying)

    // ch_20: Domino Chains A (Coin #1 -> #1 -> #2 -> #3), B (#4 -> #5 -> #6), and C (#9 -> #10)
    val e20 = newEngineFor("ch_20")
    val coin1_20 = e20.coins.first { it.id == 1 }
    e20.readWorldStateLocked {
      e20.player.x = coin1_20.x - e20.player.collisionWidth * 0.5f
      e20.player.y = coin1_20.y - e20.player.collisionHeight * 0.5f
    }
    e20.update()
    repeat(40) {
      e20.readWorldStateLocked { e20.player.x = 2f * t; e20.player.y = 11f * t }
      e20.update()
    }
    assertTrue("Domino Chain A must fire Trap #1, #2, and #3", listOf(1, 2, 3).all { id ->
      e20.trollTraps.first { it.id == id }.state != TrollTrapState.ARMED
    })

    val split4 = e20.trollTraps.first { it.id == 4 && it.type == TrollTrapType.SPLIT_BRIDGE }
    e20.readWorldStateLocked {
      e20.player.x = split4.x + 16f
      e20.player.y = split4.y - e20.player.collisionHeight + 1f
      e20.player.prevY = e20.player.y - 3f
      e20.player.vy = 2f
    }
    e20.update()
    repeat(36) {
      e20.readWorldStateLocked { e20.player.x = 2f * t; e20.player.y = 11f * t }
      e20.update()
    }
    assertTrue("Domino Chain B must fire Trap #4, #5, and #6", listOf(4, 5, 6).all { id ->
      e20.trollTraps.first { it.id == id }.state != TrollTrapState.ARMED
    })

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
    assertEquals("Domino Chain C Relocating Gate #9 activates Finale Spike #10", TrollTrapState.ACTIVE, spike10.state)
  }

  @Test
  fun test03_doubleJumpCheckpointRollbackFullRetryAndCoinExitRestoration16To20() {
    val t = World1Levels.TILE_SIZE

    // 1. Verify Double Jump boundaries & optional Double-Jump coin reachability in ch_18 (Coin #3 @ 7.2T) & ch_19 (Coin #5 @ 8.6T)
    val dj18 = newEngineFor("ch_18")
    dj18.readWorldStateLocked {
      dj18.player.x = 30.0f * t
      dj18.player.y = 11.2f * t - dj18.player.collisionHeight
      dj18.player.isGrounded = true
    }
    dj18.update()
    assertEquals(ChaosGameEngine.MAX_AIR_JUMPS, dj18.player.airJumpsRemaining)
    stepInputs(dj18, frames = 8, jump = true)
    assertFalse("First jump does not consume Double Jump", dj18.player.hasDoubleJumpedThisAirborne)
    stepInputs(dj18, frames = 3, jump = false)
    stepInputs(dj18, frames = 8, jump = true)
    assertTrue("Second air jump sets hasDoubleJumpedThisAirborne", dj18.player.hasDoubleJumpedThisAirborne)
    assertEquals(0, dj18.player.airJumpsRemaining)
    assertTrue("Double Jump from Yo-Yo reaches optional Coin #3 (7.2T)", dj18.coins.first { it.id == 3 }.isCollected)

    val dj19 = newEngineFor("ch_19")
    dj19.readWorldStateLocked {
      dj19.player.x = 47.2f * t
      dj19.player.y = 13.0f * t - dj19.player.collisionHeight
      dj19.player.isGrounded = true
    }
    dj19.update()
    stepInputs(dj19, frames = 9, jump = true)
    stepInputs(dj19, frames = 2, jump = false)
    stepInputs(dj19, frames = 8, jump = true)
    assertTrue("Double Jump reaches high optional Coin #5 (8.6T) in ch_19", dj19.coins.first { it.id == 5 }.isCollected)
    assertEquals("Coin #5 springs Threshold Curse #10", TrollTrapState.ACTIVE, dj19.trollTraps.first { it.id == 10 }.state)

    // 2. Checkpoint activation, death rollback, & full retry across ALL ch_16..ch_20
    for (levelId in 16..20) {
      val cid = "ch_%02d".format(levelId)
      val engine = newEngineFor(cid)
      val bell = engine.tiles.first { it.type == TileType.CHECKPOINT_BELL }

      // Collect pre-checkpoint Coin #1 (avoid starting lethal proximity waits)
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

      // Collect post-checkpoint Coin #5 & mutate non-timer post-checkpoint trap + exit state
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
        engine.readWorldStateLocked {
          engine.player.x = (fleeGate.triggerMinX + fleeGate.triggerMaxX) * 0.5f
          engine.player.y = 11f * t
        }
        engine.update()
        repeat(16) {
          engine.readWorldStateLocked { engine.player.x = 2f * t; engine.player.y = 11f * t }
          engine.update()
        }
        assertEquals(45.5f * t, engine.currentExitX, 1f)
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

      // Trigger death & respawn at checkpoint
      engine.startDeathSequence("OUCH!", "batch4_rollback_$cid")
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

      // Checkpoint idle spawn-safety
      repeat(20) { engine.update() }
      assertEquals("$cid idle at checkpoint must never spawn-kill", 1, engine.deathCount)

      // Full retry resets everything cleanly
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
  fun test04_sequentialCampaignProgressionCh16ThroughCh21AndSaveSchemaV3RoundTrip() {
    val repo = SaveRepository(app)
    val ch16 = ChallengeCatalog.findById("ch_16")!!
    val completed1To15 = (1..15).map { "ch_%02d".format(it) }.toSet()
    val seedRecords = (1..15).associate { idx ->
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
            activeChallengeId = ch16.challengeId,
            activeChallengeSeed = ch16.challengeSeed,
            activeConfigVersion = ch16.configVersion,
            activeAdaptiveTier = AdaptiveTier.STANDARD,
            currentChallengeDeaths = 0,
            completedChallengeIds = completed1To15,
            challengeRecords = seedRecords,
            cumulativeRunTimerMs = 175_000L,
            cumulativeDeaths = 10,
            cumulativeScore = 14_100,
            bestRunTimeMs = 0L,
            bestRunScore = 0,
            bestRunLeastDeaths = -1
        ),
        syncCommit = true
    )

    val vm = GameStateViewModel(app)
    assertEquals(16, vm.highestUnlockedOrderIndex.value)
    assertEquals("ch_16", vm.activeCampaignChallengeId.value)
    assertTrue(vm.isChallengeUnlocked("ch_16"))
    assertFalse("ch_17 must remain locked before ch_16 clear", vm.isChallengeUnlocked("ch_17"))
    assertFalse("ch_21 must remain locked before ch_20 clear", vm.isChallengeUnlocked("ch_21"))

    // 1. Continuous campaign resume on ch_16 -> auto-advances to ch_17 & unlocks ch_17
    vm.startOrContinueContinuousRun()
    assertEquals("ch_16", vm.gameEngine?.activeChallengeId)
    completeActiveStage(vm.gameEngine!!)
    assertEquals(17, vm.highestUnlockedOrderIndex.value)
    assertTrue(vm.isChallengeUnlocked("ch_17"))
    assertFalse(vm.isChallengeUnlocked("ch_18"))
    assertEquals("ch_17", vm.gameEngine?.activeChallengeId)

    // 2. Single-stage & NEXT LEVEL progression ch_17 -> ch_18 -> ch_19 -> ch_20 -> ch_21
    for (levelId in 17..20) {
      val cid = "ch_%02d".format(levelId)
      assertTrue(vm.startCampaignLevel(cid, enforceUnlock = true))
      completeActiveStage(vm.gameEngine!!)
      val nextIdx = levelId + 1
      assertEquals(nextIdx, vm.highestUnlockedOrderIndex.value)
      assertTrue(vm.isChallengeUnlocked("ch_%02d".format(nextIdx)))
      assertTrue("NEXT LEVEL flow advances to ch_%02d".format(nextIdx), vm.startNextCampaignLevel())
    }
    assertEquals("ch_21", vm.gameEngine?.activeChallengeId)
    assertEquals(21, vm.highestUnlockedOrderIndex.value)

    // Cold restart & Save Schema v3 round-trip check
    val restarted = GameStateViewModel(app)
    val loaded = repo.loadContinuousRunState()
    assertEquals(SaveRepository.SAVE_SCHEMA_VERSION, loaded.schemaVersion)
    assertEquals(21, restarted.highestUnlockedOrderIndex.value)
    assertEquals("ch_21", restarted.activeCampaignChallengeId.value)
    for (idx in 1..20) {
      val id = "ch_%02d".format(idx)
      assertTrue(restarted.isChallengeUnlocked(id))
      assertTrue(loaded.completedChallengeIds.contains(id))
      assertNotNull(loaded.challengeRecords[id])
    }
    assertEquals(MasteryObjectiveKind.NO_COINS, MasteryCatalog.specFor("ch_16")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_CHECKPOINT, MasteryCatalog.specFor("ch_17")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.MIN_SCORE, MasteryCatalog.specFor("ch_18")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_CHECKPOINT, MasteryCatalog.specFor("ch_19")!!.objectives[2].kind)
    assertEquals(MasteryObjectiveKind.NO_COINS, MasteryCatalog.specFor("ch_20")!!.objectives[2].kind)
    assertEquals(seedRecords["ch_12"]!!.bestTimeMs, loaded.challengeRecords["ch_12"]!!.bestTimeMs)
  }

  @Test
  fun test05_strictPreservationLevels1To15And21To200CharactersFairnessAndUnchangedContracts() {
    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
    assertEquals(4, PlayableCharacter.entries.size)

    // Verify Batch 1 (1..5), Batch 2 (6..10), and Batch 3 (11..15) titles intact
    val expected1To15Titles = listOf(
        "The Easy Start",
        "The Fake Safe Path",
        "The Exit Is Lying",
        "The Floor Has Plans",
        "Almost There",
        "The Cracking Road",
        "Tilted Trouble",
        "The Runaway Floor",
        "The Fake Finish",
        "Walls Are Watching",
        "Trust Nothing",
        "Mirror Mayhem",
        "Belt & Betrayal",
        "Ember Basin Ascent",
        "The Locked Sanctum"
    )
    for (i in 1..15) {
      val cid = "ch_%02d".format(i)
      val lvl = ChallengeCatalog.createLockedConfig(cid, AdaptiveTier.STANDARD)!!.levelDefinition
      assertEquals(expected1To15Titles[i - 1], lvl.title)
    }

    // Verify Batch 4 distinct titles & mechanics summary
    assertEquals("Beam & Gale", ExpertChallenges13To16.buildChallenge16().title)
    assertEquals("Clockwork Ambush", VeryDifficultChallenges17To20.buildChallenge17().title)
    assertEquals("Skyward Mirage", VeryDifficultChallenges17To20.buildChallenge18().title)
    assertEquals("Curse of the Totem", VeryDifficultChallenges17To20.buildChallenge19().title)
    assertEquals("Domino Cavern", VeryDifficultChallenges17To20.buildChallenge20().title)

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
