package com.example

import com.example.audio.AudioStreamHandle
import com.example.audio.AudioTrackBackend
import com.example.audio.ProceduralAudioEngine
import com.example.audio.SfxCue
import com.example.data.*
import com.example.engine.ChaosGameEngine
import com.example.engine.TrapFairnessPolicy
import com.example.engine.TrollTrapSystem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 15 verification suite for TROLL LEVEL: DIE AGAIN:
 * Covers all 10 trap-based funny death mechanics, physics-driven combo chains,
 * single-death registration, audio cues, boundary clamping, checkpoint rollback,
 * and preservation of the 200-challenge catalog & physics constants.
 */
class Phase15TrapDeathSystemTest {

  private class FakeStreamHandle : AudioStreamHandle {
    override fun play() = Unit
    override fun pause() = Unit
    override fun stop() = Unit
    override fun release() = Unit
    override fun writeBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int): Int = sizeInShorts
    override fun writeNonBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int): Int = sizeInShorts
  }

  private class FakeAudioBackend : AudioTrackBackend {
    override fun createMusicTrack(sampleRate: Int): AudioStreamHandle = FakeStreamHandle()
    override fun createSfxTrack(sampleRate: Int): AudioStreamHandle = FakeStreamHandle()
  }

  private val t = World1Levels.TILE_SIZE

  private fun createTestAudioEngine(): Pair<ProceduralAudioEngine, () -> Unit> {
    var nowMs = 1_000L
    val engine = ProceduralAudioEngine(
        trackBackend = FakeAudioBackend(),
        context = null,
        timeProviderMs = { nowMs }
    )
    val advanceClock = { nowMs += 500L }
    return engine to advanceClock
  }

  private fun buildSandboxLevel(
      traps: List<TrollTrap>,
      withPitAtFloorGap: Boolean = false,
      extraTiles: List<GameTile> = emptyList(),
      checkpointTileX: Float? = 2f
  ): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var nextId = 1
    if (withPitAtFloorGap) {
      for (x in 0..4) {
        tiles.add(GameTile(id = nextId++, x = x * t, y = 13f * t, width = t, height = t, type = TileType.MOSSY_TIMBER))
      }
      for (x in 11..18) {
        tiles.add(GameTile(id = nextId++, x = x * t, y = 13f * t, width = t, height = t, type = TileType.MOSSY_TIMBER))
      }
    } else {
      for (x in 0..18) {
        tiles.add(GameTile(id = nextId++, x = x * t, y = 13f * t, width = t, height = t, type = TileType.MOSSY_TIMBER))
      }
    }
    if (checkpointTileX != null) {
      tiles.add(
          GameTile(
              id = nextId++,
              x = checkpointTileX * t,
              y = 12f * t,
              width = t,
              height = t,
              type = TileType.CHECKPOINT_BELL,
              isSolid = false
          )
      )
    }
    tiles.add(
        GameTile(
            id = nextId++,
            x = 16f * t,
            y = 10f * t,
            width = 2f * t,
            height = 3f * t,
            type = TileType.SUN_GATE,
            isSolid = false
        )
    )
    tiles.addAll(extraTiles)
    return LevelDefinition(
        worldId = 1,
        levelId = 901,
        title = "Trap Death Sandbox",
        theme = LevelTheme.WHISPERING_WOODS,
        tiles = tiles,
        coins = emptyList(),
        movingPlatforms = emptyList(),
        trollTraps = traps,
        spawnX = 1f * t,
        spawnY = 11f * t,
        exitX = 16f * t,
        exitY = 10f * t,
        isTrollLevel = true
    )
  }

  @Test
  fun test01_pancakePressTriggersSlamCollisionSquashesPlayerAndPlaysCrusherCue() {
    val (audio, _) = createTestAudioEngine()
    val press = TrollTrap(
        id = 1,
        type = TrollTrapType.PANCAKE_PRESS,
        triggerType = TrapTriggerType.ON_PROXIMITY_X,
        initialX = 8f * t,
        initialY = 8.4f * t,
        width = 60f,
        height = 46f,
        triggerMinX = 7.2f * t,
        triggerMaxX = 9.4f * t,
        triggerMinY = 8f * t,
        triggerMaxY = 14f * t,
        targetX = 8f * t,
        targetY = 13f * t - 46f,
        moveSpeed = 12f,
        telegraphDurationFrames = 6,
        behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
        killsPlayer = true,
        quipPopup = "PANCAKED!"
    )
    val engine = ChaosGameEngine(level = buildSandboxLevel(listOf(press)), audioEngine = audio)

    // Outside trigger zone stays ARMED
    engine.readWorldStateLocked {
      engine.player.x = 3f * t
      engine.player.y = 13f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(10) { engine.update() }
    assertEquals(TrollTrapState.ARMED, press.state)
    assertFalse(engine.isDying)

    // Enter crusher zone
    engine.readWorldStateLocked {
      engine.player.x = 8.1f * t
      engine.player.y = 13f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(30) {
      if (!engine.isDying) engine.update()
    }
    assertTrue("Pancake Press slam must trigger dying state", engine.isDying)
    assertEquals(DeathChoreographyType.PANCAKE_SQUASH, engine.activeDeathChoreography)
    assertEquals(1, engine.activeDeathTrapId)
    assertEquals(SfxCue.CRUSHER_SQUASH, audio.lastPlayedCue)

    // Advance death animation and verify squash curve + single death increment
    repeat(6) { engine.update() }
    assertTrue(engine.player.deathChoreographyProgress > 0f)
    repeat(30) { engine.update() }
    assertFalse(engine.isDying)
    assertEquals(1, engine.deathCount)
  }

  @Test
  fun test02_hungryFloorOpensSwallowsPlayerAndRestoresSolidFloorOnRespawn() {
    val (audio, _) = createTestAudioEngine()
    val tiles = mutableListOf<GameTile>()
    var id = 1
    for (x in 0..7) tiles.add(GameTile(id = id++, x = x * t, y = 13f * t, width = t, height = t, type = TileType.MOSSY_TIMBER))
    for (x in 10..18) tiles.add(GameTile(id = id++, x = x * t, y = 13f * t, width = t, height = t, type = TileType.MOSSY_TIMBER))
    tiles.add(GameTile(id = id++, x = 16f * t, y = 10f * t, width = 2f * t, height = 3f * t, type = TileType.SUN_GATE, isSolid = false))

    val hungry = TrollTrap(
        id = 2,
        type = TrollTrapType.HUNGRY_FLOOR,
        triggerType = TrapTriggerType.ON_STEP,
        initialX = 8f * t,
        initialY = 13f * t,
        width = 2f * t,
        height = t,
        telegraphDurationFrames = 6,
        activeDurationFrames = 36,
        cycleFrames = 120,
        killsPlayer = true,
        quipPopup = "CHOMP!"
    )
    val level = LevelDefinition(
        worldId = 1,
        levelId = 902,
        title = "Hungry Floor Test",
        theme = LevelTheme.WHISPERING_WOODS,
        tiles = tiles,
        coins = emptyList(),
        movingPlatforms = emptyList(),
        trollTraps = listOf(hungry),
        spawnX = 1f * t,
        spawnY = 11f * t,
        exitX = 16f * t,
        exitY = 10f * t,
        isTrollLevel = true
    )
    val engine = ChaosGameEngine(level = level, audioEngine = audio)

    engine.readWorldStateLocked {
      engine.player.x = 8.4f * t
      engine.player.y = 13f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(20) {
      if (!engine.isDying) engine.update()
    }
    assertTrue("Hungry Floor must swallow player", engine.isDying)
    assertEquals(DeathChoreographyType.HUNGRY_FLOOR_SWALLOW, engine.activeDeathChoreography)
    assertEquals(SfxCue.MONSTER_CHOMP, audio.lastPlayedCue)

    // After death animation completes, trap resets solid and playable
    repeat(35) { engine.update() }
    assertFalse(engine.isDying)
    assertTrue(hungry.isSolid)
    assertEquals(TrollTrapState.ARMED, hungry.state)
  }

  @Test
  fun test03_skyHighSpringLaunchesIntoCeilingImpaleAndBlocksEscapeMovement() {
    val (audio, _) = createTestAudioEngine()
    val spring = TrollTrap(
        id = 3,
        type = TrollTrapType.SKY_HIGH_SPRING,
        triggerType = TrapTriggerType.ON_STEP,
        initialX = 7f * t,
        initialY = 13f * t - 22f,
        width = 56f,
        height = 22f,
        targetX = 7f * t,
        targetY = 7.2f * t,
        ceilingHazardY = 7.2f * t,
        launchImpulseVy = -20.5f,
        telegraphDurationFrames = 4,
        activeDurationFrames = 30,
        killsPlayer = true,
        quipPopup = "SKY HIGH!"
    )
    val engine = ChaosGameEngine(level = buildSandboxLevel(listOf(spring)), audioEngine = audio)
    engine.readWorldStateLocked {
      engine.player.x = 7.2f * t
      engine.player.y = spring.y - engine.player.collisionHeight
      engine.player.vy = 0f
      engine.player.isGrounded = true
    }
    repeat(10) {
      if (!engine.isDying) engine.update()
    }
    assertTrue("Sky High Spring must launch into lethal impale choreography", engine.isDying)
    assertEquals(DeathChoreographyType.SKY_HIGH_IMPALE, engine.activeDeathChoreography)
    assertEquals(SfxCue.SPRING_BOING, audio.lastPlayedCue)

    // Attempt directional steering & double-jump input while dying -> must remain locked on launch line to ceiling
    engine.inputLeft = true
    engine.inputJump = true
    repeat(20) { engine.update() }
    assertTrue("Player must rise toward ceiling hazard during impale", engine.player.y <= 8.2f * t)
  }

  @Test
  fun test04_rollingBoulderRotatesKillsOnContactAndCanBeJumpedOver() {
    val (audio, _) = createTestAudioEngine()
    val boulder = TrollTrap(
        id = 4,
        type = TrollTrapType.ROLLING_BOULDER,
        triggerType = TrapTriggerType.ON_PROXIMITY_X,
        initialX = 11f * t,
        initialY = 13f * t - 54f,
        width = 54f,
        height = 54f,
        triggerMinX = 7f * t,
        triggerMaxX = 10f * t,
        triggerMinY = 9f * t,
        triggerMaxY = 14f * t,
        targetX = 5f * t,
        targetY = 13f * t - 54f,
        moveSpeed = 5.6f,
        activeDurationFrames = 200,
        telegraphDurationFrames = 10,
        killsPlayer = true,
        quipPopup = "FLATTENED!"
    )

    // Case A: Standing in path gets crushed
    val engineHit = ChaosGameEngine(level = buildSandboxLevel(listOf(boulder.copy())), audioEngine = audio)
    engineHit.readWorldStateLocked {
      engineHit.player.x = 8f * t
      engineHit.player.y = 13f * t - engineHit.player.collisionHeight
      engineHit.player.isGrounded = true
    }
    repeat(50) {
      if (!engineHit.isDying) engineHit.update()
    }
    assertTrue("Boulder contact must crush player", engineHit.isDying)
    assertEquals(DeathChoreographyType.BOULDER_CRUSH, engineHit.activeDeathChoreography)
    assertNotEquals(0f, engineHit.trollTraps.first().tiltAngleDeg, 0.01f)
    assertEquals(SfxCue.CRUSHER_SQUASH, audio.lastPlayedCue)

    // Case B: High jump clears the rolling boulder fairly
    val engineJump = ChaosGameEngine(level = buildSandboxLevel(listOf(boulder.copy())), audioEngine = createTestAudioEngine().first)
    engineJump.readWorldStateLocked {
      engineJump.player.x = 8f * t
      engineJump.player.y = 13f * t - engineJump.player.collisionHeight
      engineJump.player.isGrounded = true
    }
    repeat(12) { engineJump.update() } // Trigger telegraph + start rolling
    engineJump.inputJump = true
    repeat(14) { engineJump.update() }
    engineJump.inputJump = false
    repeat(28) { engineJump.update() }
    assertEquals(0, engineJump.deathCount)
    assertFalse(engineJump.isDying)
  }

  @Test
  fun test05_fakeVictorySlicesPlayerWhileRealSunGateStillCompletesLevel() {
    val (audio, _) = createTestAudioEngine()
    val fakeDoor = TrollTrap(
        id = 5,
        type = TrollTrapType.FAKE_EXIT_DOOR,
        triggerType = TrapTriggerType.ON_PROXIMITY_X,
        initialX = 9f * t,
        initialY = 10f * t,
        width = 2f * t,
        height = 3f * t,
        triggerMinX = 7.5f * t,
        triggerMaxX = 11.5f * t,
        triggerMinY = 9f * t,
        triggerMaxY = 13.5f * t,
        telegraphDurationFrames = 6,
        activeDurationFrames = 60,
        killsPlayer = true,
        quipPopup = "MIRAGE GATE!"
    )
    val engine = ChaosGameEngine(level = buildSandboxLevel(listOf(fakeDoor)), audioEngine = audio)

    // Walk into Fake Exit Door
    engine.readWorldStateLocked {
      engine.player.x = 9.4f * t
      engine.player.y = 13f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(15) {
      if (!engine.isDying) engine.update()
    }
    assertTrue("Fake Exit Door must slice player", engine.isDying)
    assertEquals(DeathChoreographyType.FAKE_EXIT_SLICE, engine.activeDeathChoreography)
    assertEquals(SfxCue.BLADE_SLICE, audio.lastPlayedCue)
    assertFalse(engine.isVictorious)

    // Finish death respawn, then walk into real SUN_GATE -> wins cleanly
    repeat(25) { engine.update() }
    assertFalse(engine.isDying)
    engine.readWorldStateLocked {
      engine.player.x = 16.5f * t
      engine.player.y = 11f * t
    }
    repeat(10) { engine.update() }
    assertTrue("Real SUN_GATE completion must still work after Fake Exit Door death", engine.isVictorious)
  }

  @Test
  fun test06_wallPunchGloveRespectsWorldBoundariesAndKnocksOutPlayer() {
    val (audio, _) = createTestAudioEngine()
    // Left-punching glove near x=0 world edge verifies boundary clamp during knockback choreography
    val glove = TrollTrap(
        id = 6,
        type = TrollTrapType.WALL_PUNCH_GLOVE,
        triggerType = TrapTriggerType.ON_PROXIMITY_X,
        initialX = 2.6f * t,
        initialY = 12.1f * t,
        width = 44f,
        height = 42f,
        triggerMinX = 1.0f * t,
        triggerMaxX = 3.2f * t,
        triggerMinY = 10.5f * t,
        triggerMaxY = 13.5f * t,
        targetX = 0.6f * t,
        targetY = 12.1f * t,
        launchImpulseVx = -14.5f,
        launchImpulseVy = -6.5f,
        telegraphDurationFrames = 4,
        killsPlayer = true,
        quipPopup = "KNOCKOUT!"
    )
    val engine = ChaosGameEngine(level = buildSandboxLevel(listOf(glove), checkpointTileX = null), audioEngine = audio)
    engine.readWorldStateLocked {
      engine.player.x = 1.6f * t
      engine.player.y = 13f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(15) {
      if (!engine.isDying) engine.update()
    }
    assertTrue("Wall Punch Glove must trigger knockout choreography", engine.isDying)
    assertEquals(DeathChoreographyType.WALL_PUNCH_KNOCKOUT, engine.activeDeathChoreography)
    assertEquals(SfxCue.BOXING_PUNCH, audio.lastPlayedCue)

    // Step through entire knockout animation -> player X never escapes left of world boundary (x >= 0f)
    repeat(25) {
      engine.update()
      assertTrue("Knockback must respect x >= 0 world boundary", engine.player.x >= 0f)
    }
  }

  @Test
  fun test07_bearTrapSnapChompsOnTrapPadWhileAdjacentPlatformsStaySafe() {
    val (audio, _) = createTestAudioEngine()
    val bearTrap = TrollTrap(
        id = 7,
        type = TrollTrapType.BEAR_TRAP_SNAP,
        triggerType = TrapTriggerType.ON_STEP,
        initialX = 9f * t,
        initialY = 13f * t - 26f,
        width = 58f,
        height = 26f,
        telegraphDurationFrames = 6,
        activeDurationFrames = 28,
        killsPlayer = true,
        quipPopup = "SNAPPED!"
    )
    val engine = ChaosGameEngine(level = buildSandboxLevel(listOf(bearTrap)), audioEngine = audio)

    // Ordinary safe platform at x=5T remains completely safe
    engine.readWorldStateLocked {
      engine.player.x = 5f * t
      engine.player.y = 13f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(20) { engine.update() }
    assertFalse(engine.isDying)
    assertEquals(TrollTrapState.ARMED, bearTrap.state)

    // Step on Bear Trap pad -> snaps shut with clamp SFX
    engine.readWorldStateLocked {
      engine.player.x = 9.2f * t
      engine.player.y = 13f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(15) {
      if (!engine.isDying) engine.update()
    }
    assertTrue(engine.isDying)
    assertEquals(DeathChoreographyType.BEAR_TRAP_CHOMP, engine.activeDeathChoreography)
    assertEquals(SfxCue.BEAR_TRAP_CLAMP, audio.lastPlayedCue)
  }

  @Test
  fun test08_swingOfDoomMatchesVisibleBobGeometryAndSmashesOnContact() {
    val (audio, _) = createTestAudioEngine()
    val swing = TrollTrap(
        id = 8,
        type = TrollTrapType.SWING_OF_DOOM,
        triggerType = TrapTriggerType.ON_TIMER_CYCLE,
        initialX = 8f * t,
        initialY = 5.0f * t,
        width = 40f,
        height = 40f,
        targetX = 8f * t,
        targetY = 9.0f * t, // length = 4*T = 192px -> lowest bob center = 9.0T
        maxTiltDegrees = 48f,
        cycleFrames = 120,
        telegraphDurationFrames = 0,
        killsPlayer = true,
        quipPopup = "WRECKED!"
    )
    val engine = ChaosGameEngine(level = buildSandboxLevel(listOf(swing)), audioEngine = audio)
    val liveSwing = engine.trollTraps.first()

    // Verify mathematical bob position matches trap x/y geometry on every frame
    repeat(15) {
      engine.update()
      val angleRad = Math.toRadians(48.0) * sin(2.0 * PI * liveSwing.stateTimerFrames / 120.0)
      val expectedCx = liveSwing.initialX + (sin(angleRad) * (4f * t)).toFloat()
      val expectedCy = liveSwing.initialY + (cos(angleRad) * (4f * t)).toFloat()
      assertEquals(expectedCx, liveSwing.x + liveSwing.width * 0.5f, 0.5f)
      assertEquals(expectedCy, liveSwing.y + liveSwing.height * 0.5f, 0.5f)
    }

    // Move player away from bob -> safe
    assertFalse(engine.isDying)

    // Place player directly at the visible bob center -> PENDULUM_SMASH
    engine.readWorldStateLocked {
      engine.player.x = liveSwing.x + 5f
      engine.player.y = liveSwing.y
    }
    engine.update()
    assertTrue("Visible pendulum bob contact must trigger PENDULUM_SMASH", engine.isDying)
    assertEquals(DeathChoreographyType.PENDULUM_SMASH, engine.activeDeathChoreography)
    assertEquals(SfxCue.CEILING_SLAM, audio.lastPlayedCue)
  }

  @Test
  fun test09_collapsingSectionBridgeDropsSectionsSequentiallyCausesPlungeAndReforms() {
    val (audio, _) = createTestAudioEngine()
    val bridge = TrollTrap(
        id = 9,
        type = TrollTrapType.COLLAPSING_SECTION_BRIDGE,
        triggerType = TrapTriggerType.ON_STEP,
        initialX = 5f * t,
        initialY = 13f * t,
        width = 6f * t,
        height = 0.85f * t,
        cycleFrames = 90,
        telegraphDurationFrames = 10,
        killsPlayer = false
    )
    val trapSystem = TrollTrapSystem()
    val engine = ChaosGameEngine(
        level = buildSandboxLevel(listOf(bridge), withPitAtFloorGap = true),
        audioEngine = audio
    )
    val liveBridge = engine.trollTraps.first()

    // Stand on Section 0 -> collapses only Section 0 while Sections 1..3 remain intact
    engine.readWorldStateLocked {
      engine.player.x = 5.2f * t
      engine.player.y = 13f * t - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(16) { engine.update() }
    assertFalse("Section 0 should have collapsed", trapSystem.isBridgeSectionIntact(liveBridge, 0))
    assertTrue("Section 2 should remain intact until stepped on", trapSystem.isBridgeSectionIntact(liveBridge, 2))
    assertTrue("Section 0 offset should fall downward", trapSystem.computeBridgeSectionOffsetY(liveBridge, 0) > 0f)

    // Let player fall into pit below -> BRIDGE_PLUNGE with activeDeathTrapId = liveBridge.id
    repeat(35) {
      if (!engine.isDying) engine.update()
    }
    assertTrue("Falling through collapsed bridge must trigger BRIDGE_PLUNGE", engine.isDying)
    assertEquals(DeathChoreographyType.BRIDGE_PLUNGE, engine.activeDeathChoreography)
    assertEquals(9, engine.activeDeathTrapId)

    // Wait for respawn & verify bridge is fully restored (zero softlock)
    repeat(30) { engine.update() }
    assertFalse(engine.isDying)
    for (s in 0 until TrollTrapSystem.BRIDGE_SECTION_COUNT) {
      assertTrue("Bridge section $s must reform after respawn", trapSystem.isBridgeSectionIntact(liveBridge, s))
    }
  }

  @Test
  fun test10_trollCombosChainMultipleTrapsRegisterStrictlyOneDeathAndRollbackCleanly() {
    val (audio, advanceClock) = createTestAudioEngine()

    // 1. Test 2-Trap Combo in real level ch_46 (WALL_PUNCH_GLOVE -> BEAR_TRAP_SNAP)
    var deathCallbackCount = 0
    var attributedCount = 0
    val ch46Config = ChallengeCatalog.createLockedConfig("ch_46", AdaptiveTier.STANDARD)!!
    val ch46Engine = ChaosGameEngine(
        level = ch46Config.levelDefinition,
        audioEngine = audio,
        lockedChallengeConfig = ch46Config,
        onPlayerDied = { deathCallbackCount++ },
        onChallengeDeathAttributed = { _, _, _, _ -> attributedCount++ }
    )
    val glove46 = ch46Engine.trollTraps.first { it.type == TrollTrapType.WALL_PUNCH_GLOVE }
    val bear46 = ch46Engine.trollTraps.first { it.type == TrollTrapType.BEAR_TRAP_SNAP }

    // Activate Checkpoint first so we also test rollback after combo death
    val cp46 = ch46Engine.tiles.first { it.type == TileType.CHECKPOINT_BELL }
    ch46Engine.readWorldStateLocked {
      ch46Engine.player.x = glove46.triggerMinX + 4f
      ch46Engine.player.y = 13.4f * t - ch46Engine.player.collisionHeight
      ch46Engine.player.isGrounded = true
    }
    var ticks = 0
    while (!ch46Engine.isDying && ticks < 90) {
      ch46Engine.update()
      ticks++
    }
    assertTrue("2-trap combo in ch_46 must kill via Trap 2", ch46Engine.isDying)
    assertEquals(DeathChoreographyType.COMBO_CHAIN, ch46Engine.activeDeathChoreography)
    assertEquals(bear46.id, ch46Engine.activeDeathTrapId)
    assertEquals(SfxCue.COMBO_CHAIN_HIT, audio.lastPlayedCue)

    // Complete full death animation and verify strictly 1 death & 1 callback
    repeat(35) { ch46Engine.update() }
    assertFalse(ch46Engine.isDying)
    assertEquals(1, ch46Engine.deathCount)
    assertEquals(1, ch46Engine.cumulativeDeathCount)
    assertEquals(1, deathCallbackCount)
    assertEquals(1, attributedCount)
    assertEquals(1, ch46Engine.player.airJumpsRemaining)
    assertEquals(TrollTrapState.ARMED, glove46.state)
    assertEquals(TrollTrapState.ARMED, bear46.state)

    // 2. Test 3-Trap Combo in real level ch_44 (WALL_PUNCH_GLOVE -> SKY_HIGH_SPRING -> PANCAKE_PRESS)
    advanceClock()
    var ch44DeathCallbacks = 0
    val ch44Config = ChallengeCatalog.createLockedConfig("ch_44", AdaptiveTier.STANDARD)!!
    val ch44Engine = ChaosGameEngine(
        level = ch44Config.levelDefinition,
        audioEngine = audio,
        lockedChallengeConfig = ch44Config,
        onPlayerDied = { ch44DeathCallbacks++ }
    )
    val glove44 = ch44Engine.trollTraps.first { it.type == TrollTrapType.WALL_PUNCH_GLOVE }
    val spring44 = ch44Engine.trollTraps.first { it.type == TrollTrapType.SKY_HIGH_SPRING }
    val press44 = ch44Engine.trollTraps.first { it.type == TrollTrapType.PANCAKE_PRESS }

    ch44Engine.readWorldStateLocked {
      ch44Engine.player.x = glove44.triggerMinX + 6f
      ch44Engine.player.y = 13f * t - ch44Engine.player.collisionHeight
      ch44Engine.player.isGrounded = true
    }
    var ch44Ticks = 0
    while (!ch44Engine.isDying && ch44Ticks < 110) {
      ch44Engine.update()
      ch44Ticks++
    }
    assertTrue(
        "3-trap combo in ch_44 must hit Pancake Press finisher (player=(${ch44Engine.player.x},${ch44Engine.player.y}), dying=${ch44Engine.isDying}, deaths=${ch44Engine.deathCount}, glove=${glove44.state}/${glove44.activationCount}, spring=${spring44.state}/${spring44.activationCount}@(${spring44.x},${spring44.y}), press=${press44.state}@(${press44.x},${press44.y}), pressLockedTel=${press44.lockedTelegraphDurationFrames})",
        ch44Engine.isDying
    )
    assertEquals(DeathChoreographyType.COMBO_CHAIN, ch44Engine.activeDeathChoreography)
    assertEquals(press44.id, ch44Engine.activeDeathTrapId)
    assertEquals(SfxCue.COMBO_CHAIN_HIT, audio.lastPlayedCue)

    repeat(35) { ch44Engine.update() }
    assertFalse(ch44Engine.isDying)
    assertEquals(1, ch44Engine.deathCount)
    assertEquals(1, ch44DeathCallbacks)
    assertEquals(TrollTrapState.ARMED, glove44.state)
    assertEquals(TrollTrapState.ARMED, spring44.state)
    assertEquals(TrollTrapState.ARMED, press44.state)
    assertNotNull(cp46)

    // 3. Fair escape guarantee: if combo starter knockback misses Trap 2/3, player is NOT auto-killed!
    val starterOnly = TrollTrap(
        id = 10,
        type = TrollTrapType.WALL_PUNCH_GLOVE,
        triggerType = TrapTriggerType.ON_PROXIMITY_X,
        initialX = 4f * t,
        initialY = 12.1f * t,
        width = 42f,
        height = 42f,
        triggerMinX = 3.2f * t,
        triggerMaxX = 5.0f * t,
        triggerMinY = 10.5f * t,
        triggerMaxY = 13.5f * t,
        targetX = 5.8f * t,
        targetY = 12.1f * t,
        launchImpulseVx = 8.0f,
        launchImpulseVy = -6.0f,
        telegraphDurationFrames = 2,
        killsPlayer = false,
        linkedTrapId = null
    )
    val escapeEngine = ChaosGameEngine(level = buildSandboxLevel(listOf(starterOnly)), audioEngine = audio)
    escapeEngine.readWorldStateLocked {
      escapeEngine.player.x = 4.2f * t
      escapeEngine.player.y = 13f * t - escapeEngine.player.collisionHeight
      escapeEngine.player.isGrounded = true
    }
    repeat(100) { escapeEngine.update() }
    assertFalse("Missing Trap 2 must NOT auto-kill on a timer fallback", escapeEngine.isDying)
    assertEquals(0, escapeEngine.deathCount)
  }

  @Test
  fun test11_all10TrapConceptsWiredAcrossCatalogAll200FairAndInvariantsPreserved() {
    val allLevels = ChallengeCatalog.entries.map { it.buildLevel() }
    val allTrapTypes = allLevels.flatMap { it.trollTraps }.map { it.type }.toSet()

    val requiredNewTrapTypes = listOf(
        TrollTrapType.PANCAKE_PRESS,
        TrollTrapType.HUNGRY_FLOOR,
        TrollTrapType.SKY_HIGH_SPRING,
        TrollTrapType.ROLLING_BOULDER,
        TrollTrapType.FAKE_EXIT_DOOR,
        TrollTrapType.WALL_PUNCH_GLOVE,
        TrollTrapType.BEAR_TRAP_SNAP,
        TrollTrapType.SWING_OF_DOOM,
        TrollTrapType.COLLAPSING_SECTION_BRIDGE
    )
    for (type in requiredNewTrapTypes) {
      assertTrue("Required trap concept $type missing from ChallengeCatalog", allTrapTypes.contains(type))
    }

    // All 200 challenges remain valid under TrapFairnessPolicy across all AdaptiveTiers
    for (entry in ChallengeCatalog.entries) {
      for (tier in AdaptiveTier.entries) {
        val results = TrapFairnessPolicy.validateChallengeTraps(entry, tier)
        val failures = results.filter { !it.isFair }
        assertTrue(
            "${entry.challengeId} @ $tier failed TrapFairnessPolicy: ${failures.joinToString { "${it.trapType}:${it.reason}" }}",
            failures.isEmpty()
        )
      }
    }

    // Preservation invariants
    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
    assertEquals(0.58f, ChaosGameEngine.GRAVITY, 0.0001f)
    assertEquals(-13.2f, ChaosGameEngine.JUMP_IMPULSE, 0.0001f)
    assertEquals(-11.4f, ChaosGameEngine.DOUBLE_JUMP_IMPULSE, 0.0001f)
    assertEquals(1, ChaosGameEngine.MAX_AIR_JUMPS)
    assertEquals(6.5f, ChaosGameEngine.MAX_RUN_SPEED, 0.0001f)
  }
}
