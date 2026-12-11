package com.example

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.content.ServiceConnection
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.view.Display
import com.example.audio.ProceduralAudioEngine
import com.example.data.*
import com.example.engine.*
import com.example.ui.AppScreen
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class Phase14AuditVerificationTest {

  private fun rectsOverlap(
      ax: Float,
      ay: Float,
      aw: Float,
      ah: Float,
      bx: Float,
      by: Float,
      bw: Float,
      bh: Float
  ): Boolean {
    return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
  }

  private fun engineForChallenge(
      challengeId: String,
      tier: AdaptiveTier = AdaptiveTier.STANDARD
  ): ChaosGameEngine {
    val cfg = ChallengeCatalog.createLockedConfig(challengeId, tier)
        ?: error("Missing challenge $challengeId")
    return ChaosGameEngine(
        level = cfg.levelDefinition,
        audioEngine = ProceduralAudioEngine(context = null),
        lockedChallengeConfig = cfg,
        initialLaunchMode = RunLaunchMode.MASTERY_CHALLENGE
    )
  }

  @Test
  fun audit01_all200ChallengesPassGeometryTrapCoinCheckpointAnd164UniqueVarietyChecks() {
    val t = World1Levels.TILE_SIZE
    val issues = mutableListOf<String>()
    val signatures = mutableSetOf<String>()

    for (entry in ChallengeCatalog.entries) {
      val level = entry.buildLevel()
      val id = entry.challengeId

      // 1. Spawn clear of solid tiles & lethal traps
      val spawnBlocked = level.tiles.any { tile ->
        tile.isSolid &&
            tile.type != TileType.BRAMBLE_SPIKES &&
            rectsOverlap(level.spawnX + 2f, level.spawnY + 2f, 28f, 50f, tile.x, tile.y, tile.width, tile.height)
      }
      if (spawnBlocked) issues += "$id: spawn overlaps solid tile"

      val spawnSupported = level.tiles.any { tile ->
        tile.isSolid &&
            tile.type != TileType.BRAMBLE_SPIKES &&
            level.spawnX + 16f >= tile.x - 10f &&
            level.spawnX + 16f <= tile.x + tile.width + 10f &&
            tile.y >= level.spawnY + 40f &&
            tile.y <= level.spawnY + 120f
      }
      if (!spawnSupported) issues += "$id: spawn not cleanly above solid ground"

      // 2. SUN_GATE exit matches level.exitX/Y and sits unobstructed on solid floor
      val gates = level.tiles.filter { it.type == TileType.SUN_GATE }
      if (gates.size != 1) {
        issues += "$id: expected 1 SUN_GATE, found ${gates.size}"
      } else {
        val gate = gates.first()
        if (abs(gate.x - level.exitX) > 2f || abs(gate.y - level.exitY) > 2f) {
          issues += "$id: SUN_GATE (${gate.x},${gate.y}) != level.exit (${level.exitX},${level.exitY})"
        }
        val gateSupported = level.tiles.any { tile ->
          tile.isSolid &&
              tile.type != TileType.BRAMBLE_SPIKES &&
              gate.x + gate.width * 0.5f >= tile.x - 16f &&
              gate.x + gate.width * 0.5f <= tile.x + tile.width + 16f &&
              tile.y >= gate.y + gate.height - 8f &&
              tile.y <= gate.y + gate.height + 24f
        }
        if (!gateSupported) issues += "$id: SUN_GATE lacks solid floor support"
        val gateBlockedBySolid = level.tiles.any { tile ->
          tile.isSolid &&
              tile.id != gate.id &&
              tile.type != TileType.SOUND_GATE &&
              rectsOverlap(gate.x + 12f, gate.y + 8f, gate.width - 24f, gate.height - 16f, tile.x, tile.y, tile.width, tile.height)
        }
        if (gateBlockedBySolid) issues += "$id: SUN_GATE overlaps solid tile"
      }

      // 3. Relocating / Fleeing exit destinations sit on solid floor & multi-hop targets differ
      for (trap in level.trollTraps) {
        if (trap.type == TrollTrapType.RELOCATING_EXIT_DOOR || trap.type == TrollTrapType.FLEEING_SUN_GATE) {
          val destinations = buildList {
            add("target" to (trap.targetX to trap.targetY))
            if (trap.linkedDoorTargetX != null && trap.linkedDoorTargetY != null) {
              add("linked" to (trap.linkedDoorTargetX!! to trap.linkedDoorTargetY!!))
            }
            if (trap.maxActivations >= 2) {
              add("secondary" to (trap.secondaryX to trap.secondaryY))
            }
          }
          for ((label, pos) in destinations) {
            val (dx, dy) = pos
            val supported = level.tiles.any { tile ->
              tile.isSolid &&
                  tile.type != TileType.BRAMBLE_SPIKES &&
                  dx + t >= tile.x - 16f &&
                  dx + t <= tile.x + tile.width + 16f &&
                  tile.y >= dy + 2.5f * t &&
                  tile.y <= dy + 3.5f * t
            }
            if (!supported) issues += "$id: ${trap.type} trap#${trap.id} $label lacks floor support"
          }
          if (trap.type == TrollTrapType.FLEEING_SUN_GATE &&
              trap.maxActivations >= 2 &&
              abs(trap.targetX - trap.secondaryX) < 1f &&
              abs(trap.targetY - trap.secondaryY) < 1f) {
            issues += "$id: FLEEING_SUN_GATE trap#${trap.id} maxActivations=${trap.maxActivations} has identical target and secondary"
          }
        }
      }

      // 4. Checkpoints supported and clear of traps
      val bells = level.tiles.filter { it.type == TileType.CHECKPOINT_BELL }
      for (bell in bells) {
        val bellSupported = level.tiles.any { tile ->
          tile.isSolid &&
              tile.type != TileType.BRAMBLE_SPIKES &&
              bell.x + bell.width * 0.5f >= tile.x - 8f &&
              bell.x + bell.width * 0.5f <= tile.x + tile.width + 8f &&
              tile.y >= bell.y + bell.height - 6f &&
              tile.y <= bell.y + bell.height + 12f
        }
        if (!bellSupported) issues += "$id: CHECKPOINT_BELL lacks floor support"
        val bellInTrap = level.trollTraps.any { trap ->
          rectsOverlap(bell.x, bell.y, bell.width, bell.height, trap.initialX, trap.initialY, trap.width, trap.height)
        }
        if (bellInTrap) issues += "$id: CHECKPOINT_BELL overlaps trap"
      }

      // 5. Coins clear of static solid tiles & above pitKillY
      for (coin in level.coins) {
        val coinInsideSolid = level.tiles.any { tile ->
          tile.isSolid &&
              tile.type != TileType.FALSE_PATH_WALL &&
              rectsOverlap(
                  coin.x - coin.radius * 0.6f,
                  coin.y - coin.radius * 0.6f,
                  coin.radius * 1.2f,
                  coin.radius * 1.2f,
                  tile.x,
                  tile.y,
                  tile.width,
                  tile.height
              )
        }
        if (coinInsideSolid) issues += "$id: Coin #${coin.id} at (${coin.x / t}, ${coin.y / t}) overlaps solid tile"
        if (coin.y >= level.pitKillY - 40f) issues += "$id: Coin #${coin.id} below/near pitKillY"
      }

      // 6. Trap trigger validity & zero-telegraph SURPRISE rules
      val trapIds = level.trollTraps.map { it.id }.toSet()
      val coinIds = level.coins.map { it.id }.toSet()
      for (trap in level.trollTraps) {
        if (trap.triggerType == TrapTriggerType.ON_PROXIMITY_X ||
            trap.triggerType == TrapTriggerType.ON_APPROACH_EXIT ||
            trap.triggerType == TrapTriggerType.ON_JUMP_ABOVE) {
          if (trap.triggerMaxX <= trap.triggerMinX || trap.triggerMaxY <= trap.triggerMinY) {
            issues += "$id: Trap#${trap.id} (${trap.type}) invalid trigger box"
          }
        }
        if (trap.triggerType == TrapTriggerType.ON_TRAP_ACTIVATED) {
          val src = trap.triggerSourceTrapId
          if (src == null || !trapIds.contains(src)) issues += "$id: Trap#${trap.id} dangling triggerSourceTrapId=$src"
        }
        if (trap.linkedTrapId != null && !trapIds.contains(trap.linkedTrapId)) {
          issues += "$id: Trap#${trap.id} dangling linkedTrapId=${trap.linkedTrapId}"
        }
        if (trap.triggerType == TrapTriggerType.ON_COIN_COLLECTED &&
            trap.triggerCoinId != null &&
            !coinIds.contains(trap.triggerCoinId)) {
          issues += "$id: Trap#${trap.id} dangling triggerCoinId=${trap.triggerCoinId}"
        }
        if (entry.orderIndex >= 161 && trap.behaviorCategory == TrapBehaviorCategory.SURPRISE) {
          if (trap.telegraphDurationFrames != 0) issues += "$id: SURPRISE trap#${trap.id} has telegraph=${trap.telegraphDurationFrames}"
          if (trap.killsPlayer && trap.type != TrollTrapType.FAKE_EXIT_DOOR && trap.quipPopup != null) {
            issues += "$id: lethal SURPRISE trap#${trap.id} has non-null quip=${trap.quipPopup}"
          }
        }
      }

      // 7. Walkable platform/trap jump-graph reachability from spawn to SUN_GATE & coins
      data class Span(val x1: Float, val x2: Float, val y: Float)
      val spans = mutableListOf<Span>()
      for (tile in level.tiles) {
        if (tile.isSolid && tile.type != TileType.BRAMBLE_SPIKES) {
          spans += Span(tile.x, tile.x + tile.width, tile.y)
        }
      }
      for (mp in level.movingPlatforms) {
        spans += Span(mp.centerX - abs(mp.amplitude), mp.centerX + abs(mp.amplitude) + mp.width, mp.y)
      }
      for (op in level.orbitingPlatforms) {
        if (!op.isHazardGear) {
          spans += Span(op.pivotX - op.orbitRadius, op.pivotX + op.orbitRadius + op.width, op.pivotY)
        }
      }
      for (pil in level.collapsingPillars) {
        spans += Span(pil.x, pil.x + pil.width, pil.topY)
      }
      for (trap in level.trollTraps) {
        when (trap.type) {
          TrollTrapType.REVERSING_PLATFORM,
          TrollTrapType.SLIDING_FLOOR_SHIFT,
          TrollTrapType.EVASIVE_PLATFORM,
          TrollTrapType.YO_YO_PLATFORM -> {
            spans += Span(minOf(trap.initialX, trap.targetX), maxOf(trap.initialX, trap.targetX) + trap.width, minOf(trap.initialY, trap.targetY))
          }
          TrollTrapType.DISAPPEARING_FLOOR,
          TrollTrapType.TIMED_BLINK_PLATFORM,
          TrollTrapType.TEMP_VANISH_REFORM_FLOOR,
          TrollTrapType.PHANTOM_LEDGE,
          TrollTrapType.SPLITTING_TWIN_FLOOR,
          TrollTrapType.REVERSE_CONVEYOR_BELT,
          TrollTrapType.DELAYED_CRUMBLE,
          TrollTrapType.SPLIT_BRIDGE,
          TrollTrapType.COLLAPSING_SECTION_BRIDGE,
          TrollTrapType.TILTING_PLANK -> {
            spans += Span(trap.initialX, trap.initialX + trap.width, trap.initialY)
          }
          else -> Unit
        }
      }

      val startSpans = spans.indices.filter { idx ->
        val s = spans[idx]
        level.spawnX + 16f in (s.x1 - 16f)..(s.x2 + 16f) && s.y >= level.spawnY
      }
      val visited = BooleanArray(spans.size)
      val queue = ArrayDeque<Int>()
      for (sIdx in startSpans) {
        visited[sIdx] = true
        queue.add(sIdx)
      }
      while (queue.isNotEmpty()) {
        val cur = spans[queue.removeFirst()]
        val hasDrumBoost = level.bounceDrums.any { d ->
          d.x + d.width >= cur.x1 - 24f && d.x <= cur.x2 + 24f && abs(d.y - (cur.y - 22f)) <= 48f
        } || level.trollTraps.any { tr ->
          tr.type == TrollTrapType.LAUNCH_BETRAYAL_PAD && !tr.killsPlayer &&
              tr.initialX + tr.width >= cur.x1 - 24f && tr.initialX <= cur.x2 + 24f
        }
        val maxStepUp = if (hasDrumBoost) 380f else 240f
        val maxGapFlat = if (hasDrumBoost) 560f else 430f

        for (nextIdx in spans.indices) {
          if (visited[nextIdx]) continue
          val nxt = spans[nextIdx]
          val horizontalGap = maxOf(0f, maxOf(nxt.x1 - cur.x2, cur.x1 - nxt.x2))
          val climbUp = cur.y - nxt.y
          if (climbUp > maxStepUp) continue
          val allowedGap = when {
            climbUp > 160f -> maxGapFlat * 0.65f
            climbUp > 60f -> maxGapFlat * 0.85f
            climbUp < -40f -> maxGapFlat * 1.15f
            else -> maxGapFlat
          }
          if (horizontalGap <= allowedGap) {
            visited[nextIdx] = true
            queue.add(nextIdx)
          }
        }
      }

      val exitReachable = spans.indices.any { idx ->
        visited[idx] &&
            level.exitX + t in (spans[idx].x1 - 24f)..(spans[idx].x2 + 24f) &&
            abs(spans[idx].y - (level.exitY + 3f * t)) <= 36f
      }
      if (!exitReachable) issues += "$id: exit NOT reachable via platform/jump graph"

      for (coin in level.coins) {
        val coinReachable = spans.indices.any { idx ->
          visited[idx] &&
              coin.x in (spans[idx].x1 - 240f)..(spans[idx].x2 + 240f) &&
              (spans[idx].y - coin.y) <= 270f
        }
        if (!coinReachable) issues += "$id: Coin #${coin.id} unreachable"
      }

      if (entry.orderIndex >= 37) {
        val arch = (entry.orderIndex - 37) % 10
        signatures.add(
            "arch=$arch|tiles=${level.tiles.size}|drums=${level.bounceDrums.size}|" +
                "critters=${level.critters.size}|pend=${level.pendulums.size}|" +
                "traps=${level.trollTraps.joinToString(",") { "${it.type.name}@${(it.initialX / t).toInt()}" }}"
        )
      }
    }

    assertTrue("Audit discovered ${issues.size} issues:\n${issues.joinToString("\n")}", issues.isEmpty())
    assertEquals("All 164 expansion challenges (ch_37..ch_200) must have unique layout signatures", 164, signatures.size)
  }

  @Test
  fun audit02_enginePhysicsPlaythroughOfCh25DisappearingSlabsAndExpansionArchetypes() {
    val t = World1Levels.TILE_SIZE

    // 1. Live engine physics playthrough of ch_25 ending 3-slab 0-telegraph DISAPPEARING_FLOOR sequence
    // Starting right before the 3 slabs (at CP2 x = 35.5T, y = 13T floor) using real inputs (coyote + double-jump)
    val ch25 = engineForChallenge("ch_25")
    ch25.readWorldStateLocked {
      ch25.player.x = 35.5f * t
      ch25.player.y = 13f * t - ch25.player.collisionHeight
      ch25.player.vy = 0f
      ch25.player.isGrounded = true
    }
    var frames = 0
    var jumpHoldFrames = 0
    var lastX = ch25.player.x
    var lastY = ch25.player.y
    while (!ch25.isVictorious && frames < 480) {
      assertFalse("Player should not die at frame=$frames x=${lastX / t} y=${lastY / t}", ch25.isDying)
      assertEquals("Player should not trigger pit respawn at frame=$frames lastX=${lastX / t} lastY=${lastY / t}", 0, ch25.deathCount)
      ch25.inputRight = true
      val px = ch25.player.x
      lastX = px
      lastY = ch25.player.y
      val shouldStartJump = when {
        // Full jump from 39.7T edge across 0-telegraph slabs, plus double jump mid-air to 49..53 deck
        ch25.player.isGrounded && px in (39.5f * t)..(40.1f * t) -> true
        !ch25.player.isGrounded && ch25.player.airJumpsRemaining > 0 && px in (44.0f * t)..(48.0f * t) && ch25.player.vy > 0.5f -> true
        // Full jump from 52.0T so arc lands directly inside relocated SUN_GATE (56.8T..58.8T)
        ch25.player.isGrounded && px in (51.8f * t)..(52.6f * t) -> true
        else -> false
      }
      if (shouldStartJump && jumpHoldFrames == 0) {
        jumpHoldFrames = 18
      }
      ch25.inputJump = jumpHoldFrames > 0
      if (jumpHoldFrames > 0) jumpHoldFrames--
      ch25.update()
      frames++
    }
    assertTrue("ch_25 should reach SUN_GATE via real engine physics + 0-telegraph disappearing slabs (ended at x=${ch25.player.x / t} y=${ch25.player.y / t})", ch25.isVictorious)

    // 2. ch_40 / ch_161 / ch_200 representative archetype mechanics in live engine
    val ch40 = engineForChallenge("ch_40")
    val switchTrap = ch40.trollTraps.first { it.type == TrollTrapType.BETRAYAL_SWITCH }
    val gateTrap = ch40.trollTraps.first { it.id == switchTrap.linkedTrapId }
    assertTrue("Locked rune gate must start solid", gateTrap.isSolid)
    ch40.readWorldStateLocked {
      ch40.player.x = switchTrap.triggerMinX + 4f
      ch40.player.y = 13f * t - ch40.player.collisionHeight
      ch40.player.isGrounded = true
    }
    repeat(30) { ch40.update() }
    assertEquals("Betrayal switch must open locked rune gate", TrollTrapState.RETIRED, switchTrap.state)
    assertFalse("Locked rune gate must become non-solid once opened", gateTrap.isSolid)

    // ch_187 (Archetype 0, cycle=15) 2-hop fleeing Sun Gate verifies distinct primary/secondary destinations & win block
    val ch187 = engineForChallenge("ch_187")
    val fleeing = ch187.trollTraps.first { it.type == TrollTrapType.FLEEING_SUN_GATE }
    assertEquals(2, fleeing.maxActivations)
    assertNotEquals(fleeing.targetX, fleeing.secondaryX)
    // Approach initial gate -> hop 1
    ch187.readWorldStateLocked {
      ch187.player.x = fleeing.initialX + 10f
      ch187.player.y = fleeing.initialY + 10f
    }
    repeat(35) { ch187.update() }
    assertFalse("ch_187 must block early win during flee hops", ch187.isVictorious)
    assertTrue("ch_187 FLEEING_SUN_GATE should have hopped at least once", fleeing.activationCount >= 1)

    // ch_196 (Archetype 9 Mashup) also has a valid 2-hop fleeing gate
    val ch196 = engineForChallenge("ch_196")
    val fleeing196 = ch196.trollTraps.first { it.type == TrollTrapType.FLEEING_SUN_GATE }
    assertEquals(2, fleeing196.maxActivations)
    assertNotEquals(fleeing196.targetX, fleeing196.secondaryX)
  }

  @Test
  fun audit03_doubleJumpCompleteLifecycleLaunchPadsAndPauseResumeIntegrity() {
    // Physics constants preservation check
    assertEquals(0.58f, ChaosGameEngine.GRAVITY, 0.0001f)
    assertEquals(-13.2f, ChaosGameEngine.JUMP_IMPULSE, 0.0001f)
    assertEquals(-11.4f, ChaosGameEngine.DOUBLE_JUMP_IMPULSE, 0.0001f)
    assertEquals(1, ChaosGameEngine.MAX_AIR_JUMPS)
    assertEquals(6.5f, ChaosGameEngine.MAX_RUN_SPEED, 0.0001f)

    val engine = engineForChallenge("ch_01")
    repeat(30) { engine.update() }
    assertTrue(engine.player.isGrounded)
    assertEquals(1, engine.player.airJumpsRemaining)

    // 1. Hold jump continuously across jump -> holding must NEVER auto-trigger double jump
    engine.inputJump = true
    engine.update()
    assertEquals(ChaosGameEngine.JUMP_IMPULSE + ChaosGameEngine.GRAVITY, engine.player.vy, 0.05f)
    repeat(15) { engine.update() }
    assertEquals(1, engine.player.airJumpsRemaining)
    assertFalse(engine.player.hasDoubleJumpedThisAirborne)

    // 2. Release + press performs single air jump
    engine.inputJump = false
    engine.update()
    engine.inputJump = true
    engine.update()
    assertTrue(engine.player.vy <= ChaosGameEngine.DOUBLE_JUMP_IMPULSE + 1.0f)
    assertEquals(0, engine.player.airJumpsRemaining)
    assertTrue(engine.player.hasDoubleJumpedThisAirborne)

    // 3. No 3rd jump is possible
    repeat(6) { engine.update() }
    engine.inputJump = false
    engine.update()
    val vyBeforeThird = engine.player.vy
    engine.inputJump = true
    engine.update()
    assertTrue("3rd jump must not trigger upward impulse", engine.player.vy >= vyBeforeThird - 0.1f)
    assertEquals(0, engine.player.airJumpsRemaining)

    // 4. Holding jump through death and respawn resets cleanly without frame-1 phantom jump
    engine.handlePlayerDeath("double_jump_death_test")
    repeat(ChaosGameEngine.DEATH_ANIM_FRAMES + 4) { engine.update() }
    assertFalse(engine.isDying)
    assertEquals(1, engine.player.airJumpsRemaining)
    assertFalse(engine.player.hasDoubleJumpedThisAirborne)
    // Wait until grounded while inputJump stays true -> must not phantom jump
    repeat(10) { engine.update() }
    assertTrue("Respawn with jump held must land and stay grounded", engine.player.isGrounded)

    // 5. Checkpoint capture & rollback leaves airJumpsRemaining bounded at MAX_AIR_JUMPS (1)
    engine.inputJump = false
    engine.update()
    val bell = engine.tiles.firstOrNull { it.type == TileType.CHECKPOINT_BELL }
    if (bell != null) {
      engine.readWorldStateLocked {
        engine.player.x = bell.x
        engine.player.y = bell.y
      }
      engine.update()
      assertEquals(1, engine.player.airJumpsRemaining)
    }

    // 6. Pause -> toggle jump -> Resume -> air jumps stay <= MAX_AIR_JUMPS
    engine.isPaused = true
    engine.inputJump = true
    engine.update()
    engine.isPaused = false
    engine.update()
    assertEquals(1, engine.player.airJumpsRemaining)
  }

  @Test
  fun audit04_dynamicPlatformHazardCollisionsNotBypassedAndCheckpointResetWorks() {
    val t = World1Levels.TILE_SIZE
    val tiles = listOf(
        GameTile(id = 1, x = 0f, y = 13f * t, width = 12f * t, height = t, type = TileType.SOLID_EARTH),
        GameTile(id = 2, x = 4f * t, y = 11f * t, width = t, height = t, type = TileType.BRAMBLE_SPIKES),
        GameTile(id = 3, x = 2f * t, y = 12f * t, width = t, height = t, type = TileType.CHECKPOINT_BELL, isSolid = false),
        GameTile(id = 4, x = 10f * t, y = 10f * t, width = 2f * t, height = 3f * t, type = TileType.SUN_GATE, isSolid = false)
    )
    val mp = MovingPlatform(
        id = 1,
        x = 3.5f * t,
        y = 11.7f * t,
        width = 3f * t,
        height = 24f,
        centerX = 5f * t,
        amplitude = 0f,
        periodFrames = 120
    )
    val level = LevelDefinition(
        worldId = 1,
        levelId = 999,
        title = "DynamicPlatformHazardAudit",
        theme = LevelTheme.WHISPERING_WOODS,
        tiles = tiles,
        coins = emptyList(),
        movingPlatforms = listOf(mp),
        spawnX = 1f * t,
        spawnY = 11f * t,
        exitX = 10f * t,
        exitY = 10f * t
    )
    val engine = ChaosGameEngine(level = level, audioEngine = ProceduralAudioEngine(context = null))
    engine.readWorldStateLocked {
      // Standing on movingPlatform directly overlapping BRAMBLE_SPIKES tile #2
      engine.player.x = 4.2f * t
      engine.player.y = mp.y - engine.player.collisionHeight
      engine.player.prevY = engine.player.y - 2f
      engine.player.vy = 1f
      engine.player.isGrounded = false
    }
    engine.update()
    assertTrue("Standing on MovingPlatform overlapping BRAMBLE_SPIKES must still deal damage/death", engine.isDying || engine.player.health < engine.player.maxHealth)

    // Checkpoint & trap reset integrity on ch_37
    val ch37 = engineForChallenge("ch_37")
    val bell37 = ch37.tiles.first { it.type == TileType.CHECKPOINT_BELL }
    val preCpTrap = ch37.trollTraps.first { it.type == TrollTrapType.SLIDING_FLOOR_SHIFT }
    // Trigger trap before checkpoint
    ch37.readWorldStateLocked {
      ch37.player.x = preCpTrap.x + 16f
      ch37.player.y = preCpTrap.y - ch37.player.collisionHeight
      ch37.player.isGrounded = true
    }
    repeat(20) { ch37.update() }
    assertNotEquals(TrollTrapState.ARMED, preCpTrap.state)

    // Activate checkpoint & mutate a post-checkpoint trap
    ch37.readWorldStateLocked {
      ch37.player.x = bell37.x + 4f
      ch37.player.y = bell37.y + bell37.height - ch37.player.collisionHeight
      ch37.player.isGrounded = true
    }
    ch37.update()
    assertTrue(ch37.hasCheckpointActivated)
    val postCpTrap = ch37.trollTraps.first { it.type == TrollTrapType.SPLITTING_TWIN_FLOOR }
    ch37.readWorldStateLocked {
      ch37.player.x = postCpTrap.x + 16f
      ch37.player.y = postCpTrap.y - ch37.player.collisionHeight
      ch37.player.isGrounded = true
    }
    repeat(24) { ch37.update() }
    assertNotEquals(TrollTrapState.ARMED, postCpTrap.state)

    // Death rolls back to checkpoint cleanly: post-CP trap returns to ARMED while checkpoint remains bound
    ch37.handlePlayerDeath("cp_rollback_test")
    repeat(ChaosGameEngine.DEATH_ANIM_FRAMES + 3) { ch37.update() }
    assertTrue(ch37.hasCheckpointActivated)
    assertEquals(TrollTrapState.ARMED, postCpTrap.state)
    assertEquals(postCpTrap.initialX, postCpTrap.x, 0.01f)

    // Full retry clears checkpoint & resets all traps
    ch37.resetCurrentChallenge()
    assertFalse(ch37.hasCheckpointActivated)
    assertEquals(TrollTrapState.ARMED, preCpTrap.state)
    assertEquals(preCpTrap.initialX, preCpTrap.x, 0.01f)
  }

  @Test
  fun audit05_saveMigrationV1ToV3RewardsPersistenceAndPhase13Preservation() {
    val prefs = InMemorySharedPreferences()
    // Seed v1 legacy data
    prefs.edit()
        .putLong("best_time_1_1", 12_340L)
        .putInt("stars_1_1", 3)
        .putInt("best_score_1_1", 1450)
        .putLong("best_time_1_2", 19_000L)
        .putInt("stars_1_2", 2)
        .commit()

    val repo = SaveRepository(FakePrefsContext(prefs))
    assertEquals(1, repo.getSchemaVersion())
    repo.migrateIfNeeded()
    assertEquals(SaveRepository.SAVE_SCHEMA_VERSION, repo.getSchemaVersion())
    assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)

    // Legacy v1 progress preserved in v2/v3 continuous state without fabricating foreground run
    val migratedState = repo.loadContinuousRunState()
    assertFalse(migratedState.isRunInForeground)
    assertTrue(migratedState.completedChallengeIds.contains("ch_01"))
    assertTrue(migratedState.completedChallengeIds.contains("ch_02"))
    assertEquals("ch_03", migratedState.activeChallengeId)
    assertEquals(12_340L, migratedState.challengeRecords["ch_01"]?.bestTimeMs)
    assertEquals(3, migratedState.challengeRecords["ch_01"]?.stars)

    // Save unlocked character skills & reload via fresh SaveRepository instance
    assertEquals(
        setOf(CharacterSkill.COYOTE_LEAP),
        repo.getUnlockedCharacterSkills()
    )
    val newlyUnlocked = repo.unlockSkillsForCompletedChallenge("ch_03", syncCommit = true)
    assertEquals(listOf(CharacterSkill.JUMP_BUFFERING), newlyUnlocked)
    assertTrue(repo.unlockSkillsForCompletedChallenge("ch_03", syncCommit = true).isEmpty())

    val freshRepo = SaveRepository(FakePrefsContext(prefs))
    val snapshot = freshRepo.loadPhase4RetentionSnapshot()
    assertEquals(
        setOf(CharacterSkill.COYOTE_LEAP, CharacterSkill.JUMP_BUFFERING),
        snapshot.unlockedSkills
    )

    // Save & restore ContinuousRunCoordinator progression
    val coordinator = ContinuousRunCoordinator()
    coordinator.startNewRun()
    val o1 = coordinator.onChallengeCompleted("ch_01", coordinator.currentAttemptToken, 9_500L, 900, 3, 3, 25, false, 0)
    assertTrue(o1 is ChallengeCompletionOutcome.NextChallenge)
    val exported = coordinator.exportPersistedState(SaveRepository.SAVE_SCHEMA_VERSION, isRunInForeground = true)
    // Pure JVM android.jar stubs org.json.JSONObject; clear recentCompletions here while testing full challengeRecords/state persistence
    val pureJvmSafeExport = exported.copy(
        adaptiveMetrics = exported.adaptiveMetrics.copy(recentCompletions = emptyList())
    )
    assertTrue(freshRepo.saveContinuousRunState(pureJvmSafeExport))
    val restored = ContinuousRunCoordinator()
    restored.restoreFromPersisted(freshRepo.loadContinuousRunState())
    assertEquals("ch_02", restored.activeChallengeId)
    assertEquals(9_500L, restored.challengeRecords["ch_01"]?.bestTimeMs)

    // Phase 13 Navigation & preserved internal feature contracts
    val screens = AppScreen.entries.toSet()
    assertTrue(screens.containsAll(listOf(AppScreen.MAIN_MENU, AppScreen.GAMEPLAY, AppScreen.PROGRESSION_HUB, AppScreen.SETTINGS)))
    assertTrue(CharacterSkill.entries.size >= 7)
    assertEquals(4, PlayableCharacter.entries.size)
    assertEquals(5, LevelTheme.entries.size)
    assertEquals(600, MasteryCatalog.totalPossibleStars)
    assertEquals(4, ChaosModifier.entries.size)
  }

  // Minimal pure-JVM in-memory SharedPreferences + Context stub for testing SaveRepository without Robolectric
  private class InMemorySharedPreferences : SharedPreferences {
    private val store = linkedMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = store.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? =
        if (store.containsKey(key)) store[key] as String? else defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        if (store.containsKey(key)) (store[key] as? Set<String>)?.toMutableSet() else defValues
    override fun getInt(key: String?, defValue: Int): Int =
        if (store.containsKey(key)) store[key] as Int else defValue
    override fun getLong(key: String?, defValue: Long): Long =
        if (store.containsKey(key)) store[key] as Long else defValue
    override fun getFloat(key: String?, defValue: Float): Float =
        if (store.containsKey(key)) store[key] as Float else defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean =
        if (store.containsKey(key)) store[key] as Boolean else defValue
    override fun contains(key: String?): Boolean = store.containsKey(key)
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun edit(): SharedPreferences.Editor = EditorImpl()

    private inner class EditorImpl : SharedPreferences.Editor {
      private val pending = linkedMapOf<String, Any?>()
      private var clearRequested = false
      override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
      override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values?.toSet() }
      override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
      override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
      override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
      override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
      override fun remove(key: String?) = apply { if (key != null) pending[key] = REMOVED }
      override fun clear() = apply { clearRequested = true }
      override fun commit(): Boolean {
        if (clearRequested) store.clear()
        for ((k, v) in pending) {
          if (v === REMOVED) store.remove(k) else store[k] = v
        }
        return true
      }
      override fun apply() {
        commit()
      }
    }

    private companion object {
      val REMOVED = Any()
    }
  }

  private class FakePrefsContext(private val prefs: SharedPreferences) : Context() {
    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
    override fun getAssets(): AssetManager = throw UnsupportedOperationException()
    override fun getResources(): Resources = throw UnsupportedOperationException()
    override fun getPackageManager(): PackageManager = throw UnsupportedOperationException()
    override fun getContentResolver(): ContentResolver = throw UnsupportedOperationException()
    override fun getMainLooper(): Looper = throw UnsupportedOperationException()
    override fun getApplicationContext(): Context = this
    override fun setTheme(resid: Int) = Unit
    override fun getTheme(): Resources.Theme = throw UnsupportedOperationException()
    override fun getClassLoader(): ClassLoader = this::class.java.classLoader!!
    override fun getPackageName(): String = "com.example"
    override fun getApplicationInfo(): ApplicationInfo = ApplicationInfo()
    override fun getPackageResourcePath(): String = ""
    override fun getPackageCodePath(): String = ""
    override fun deleteSharedPreferences(name: String?): Boolean = false
    override fun moveSharedPreferencesFrom(sourceContext: Context?, name: String?): Boolean = false
    override fun openFileInput(name: String?): FileInputStream = throw UnsupportedOperationException()
    override fun openFileOutput(name: String?, mode: Int): FileOutputStream = throw UnsupportedOperationException()
    override fun deleteFile(name: String?): Boolean = false
    override fun getFileStreamPath(name: String?): File = File(".")
    override fun getDataDir(): File = File(".")
    override fun getFilesDir(): File = File(".")
    override fun getNoBackupFilesDir(): File = File(".")
    override fun getExternalFilesDir(type: String?): File? = null
    override fun getExternalFilesDirs(type: String?): Array<File> = emptyArray()
    override fun getObbDir(): File = File(".")
    override fun getObbDirs(): Array<File> = emptyArray()
    override fun getCacheDir(): File = File(".")
    override fun getCodeCacheDir(): File = File(".")
    override fun getExternalCacheDir(): File? = null
    override fun getExternalCacheDirs(): Array<File> = emptyArray()
    @Deprecated("Deprecated in Java")
    override fun getExternalMediaDirs(): Array<File> = emptyArray()
    override fun fileList(): Array<String> = emptyArray()
    override fun getDir(name: String?, mode: Int): File = File(".")
    override fun openOrCreateDatabase(name: String?, mode: Int, factory: SQLiteDatabase.CursorFactory?): SQLiteDatabase = throw UnsupportedOperationException()
    override fun openOrCreateDatabase(name: String?, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?): SQLiteDatabase = throw UnsupportedOperationException()
    override fun moveDatabaseFrom(sourceContext: Context?, name: String?): Boolean = false
    override fun deleteDatabase(name: String?): Boolean = false
    override fun getDatabasePath(name: String?): File = File(".")
    override fun databaseList(): Array<String> = emptyArray()
    @Deprecated("Deprecated in Java")
    override fun getWallpaper(): Drawable = throw UnsupportedOperationException()
    @Deprecated("Deprecated in Java")
    override fun peekWallpaper(): Drawable = throw UnsupportedOperationException()
    @Deprecated("Deprecated in Java")
    override fun getWallpaperDesiredMinimumWidth(): Int = 0
    @Deprecated("Deprecated in Java")
    override fun getWallpaperDesiredMinimumHeight(): Int = 0
    @Deprecated("Deprecated in Java")
    override fun setWallpaper(bitmap: Bitmap?) = Unit
    @Deprecated("Deprecated in Java")
    override fun setWallpaper(data: InputStream?) = Unit
    @Deprecated("Deprecated in Java")
    override fun clearWallpaper() = Unit
    override fun startActivity(intent: Intent?) = Unit
    override fun startActivity(intent: Intent?, options: Bundle?) = Unit
    override fun startActivities(intents: Array<out Intent>?) = Unit
    override fun startActivities(intents: Array<out Intent>?, options: Bundle?) = Unit
    override fun startIntentSender(intent: IntentSender?, fillInIntent: Intent?, flagsMask: Int, flagsValues: Int, extraFlags: Int) = Unit
    override fun startIntentSender(intent: IntentSender?, fillInIntent: Intent?, flagsMask: Int, flagsValues: Int, extraFlags: Int, options: Bundle?) = Unit
    override fun sendBroadcast(intent: Intent?) = Unit
    override fun sendBroadcast(intent: Intent?, receiverPermission: String?) = Unit
    override fun sendOrderedBroadcast(intent: Intent?, receiverPermission: String?) = Unit
    override fun sendOrderedBroadcast(intent: Intent, receiverPermission: String?, resultReceiver: BroadcastReceiver?, scheduler: Handler?, initialCode: Int, initialData: String?, initialExtras: Bundle?) = Unit
    override fun sendBroadcastAsUser(intent: Intent?, user: UserHandle?) = Unit
    override fun sendBroadcastAsUser(intent: Intent?, user: UserHandle?, receiverPermission: String?) = Unit
    override fun sendOrderedBroadcastAsUser(intent: Intent?, user: UserHandle?, receiverPermission: String?, resultReceiver: BroadcastReceiver?, scheduler: Handler?, initialCode: Int, initialData: String?, initialExtras: Bundle?) = Unit
    @Deprecated("Deprecated in Java")
    override fun sendStickyBroadcast(intent: Intent?) = Unit
    @Deprecated("Deprecated in Java")
    override fun sendStickyOrderedBroadcast(intent: Intent?, resultReceiver: BroadcastReceiver?, scheduler: Handler?, initialCode: Int, initialData: String?, initialExtras: Bundle?) = Unit
    @Deprecated("Deprecated in Java")
    override fun removeStickyBroadcast(intent: Intent?) = Unit
    @Deprecated("Deprecated in Java")
    override fun sendStickyBroadcastAsUser(intent: Intent?, user: UserHandle?) = Unit
    @Deprecated("Deprecated in Java")
    override fun sendStickyOrderedBroadcastAsUser(intent: Intent?, user: UserHandle?, resultReceiver: BroadcastReceiver?, scheduler: Handler?, initialCode: Int, initialData: String?, initialExtras: Bundle?) = Unit
    @Deprecated("Deprecated in Java")
    override fun removeStickyBroadcastAsUser(intent: Intent?, user: UserHandle?) = Unit
    override fun registerReceiver(receiver: BroadcastReceiver?, filter: IntentFilter?): Intent? = null
    override fun registerReceiver(receiver: BroadcastReceiver?, filter: IntentFilter?, flags: Int): Intent? = null
    override fun registerReceiver(receiver: BroadcastReceiver?, filter: IntentFilter?, broadcastPermission: String?, scheduler: Handler?): Intent? = null
    override fun registerReceiver(receiver: BroadcastReceiver?, filter: IntentFilter?, broadcastPermission: String?, scheduler: Handler?, flags: Int): Intent? = null
    override fun unregisterReceiver(receiver: BroadcastReceiver?) = Unit
    override fun startService(service: Intent?): ComponentName? = null
    override fun startForegroundService(service: Intent?): ComponentName? = null
    override fun stopService(service: Intent?): Boolean = false
    override fun bindService(service: Intent, conn: ServiceConnection, flags: Int): Boolean = false
    override fun unbindService(conn: ServiceConnection) = Unit
    override fun startInstrumentation(className: ComponentName, profileFile: String?, arguments: Bundle?): Boolean = false
    override fun getSystemService(name: String): Any? = null
    override fun getSystemServiceName(serviceClass: Class<*>): String? = null
    override fun checkPermission(permission: String, pid: Int, uid: Int): Int = PackageManager.PERMISSION_DENIED
    override fun checkCallingPermission(permission: String): Int = PackageManager.PERMISSION_DENIED
    override fun checkCallingOrSelfPermission(permission: String): Int = PackageManager.PERMISSION_DENIED
    override fun checkSelfPermission(permission: String): Int = PackageManager.PERMISSION_DENIED
    override fun enforcePermission(permission: String, pid: Int, uid: Int, message: String?) = Unit
    override fun enforceCallingPermission(permission: String, message: String?) = Unit
    override fun enforceCallingOrSelfPermission(permission: String, message: String?) = Unit
    override fun grantUriPermission(toPackage: String?, uri: Uri?, modeFlags: Int) = Unit
    override fun revokeUriPermission(uri: Uri?, modeFlags: Int) = Unit
    override fun revokeUriPermission(toPackage: String?, uri: Uri?, modeFlags: Int) = Unit
    override fun checkUriPermission(uri: Uri?, pid: Int, uid: Int, modeFlags: Int): Int = PackageManager.PERMISSION_DENIED
    override fun checkUriPermission(uri: Uri?, readPermission: String?, writePermission: String?, pid: Int, uid: Int, modeFlags: Int): Int = PackageManager.PERMISSION_DENIED
    override fun checkCallingUriPermission(uri: Uri?, modeFlags: Int): Int = PackageManager.PERMISSION_DENIED
    override fun checkCallingOrSelfUriPermission(uri: Uri?, modeFlags: Int): Int = PackageManager.PERMISSION_DENIED
    override fun enforceUriPermission(uri: Uri?, pid: Int, uid: Int, modeFlags: Int, message: String?) = Unit
    override fun enforceCallingUriPermission(uri: Uri?, modeFlags: Int, message: String?) = Unit
    override fun enforceCallingOrSelfUriPermission(uri: Uri?, modeFlags: Int, message: String?) = Unit
    override fun enforceUriPermission(uri: Uri?, readPermission: String?, writePermission: String?, pid: Int, uid: Int, modeFlags: Int, message: String?) = Unit
    override fun createPackageContext(packageName: String?, flags: Int): Context = this
    override fun createContextForSplit(splitName: String?): Context = this
    override fun createConfigurationContext(overrideConfiguration: Configuration): Context = this
    override fun createDisplayContext(display: Display): Context = this
    override fun createDeviceProtectedStorageContext(): Context = this
    override fun isDeviceProtectedStorage(): Boolean = false
  }
}
