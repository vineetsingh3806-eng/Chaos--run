package com.example.data

/**
 * Phase 7 — Nightmare Tier Challenges (ch_25 to ch_28).
 *
 * Uses zero-telegraph instant SURPRISE traps alongside dense trap interactions:
 * - ch_25: No Time to React (Instant floor collapses & instant spike pops)
 * - ch_26: The Ceiling Wants You (Hidden instant ceiling drops, moving platforms & narrow escapes)
 * - ch_27: Coin of Betrayal (Coin-triggered instant traps, fake rewards & chained hazards)
 * - ch_28: The Moving Nightmare (Instant moving crush/stalker walls, reverse conveyors & collapsing platforms)
 */
object NightmareChallenges25To28 {
  private const val T = World1Levels.TILE_SIZE

  private fun addRow(
      tiles: MutableList<GameTile>,
      nextId: () -> Int,
      startTileX: Int,
      endTileX: Int,
      tileY: Float,
      type: TileType
  ) {
    for (tx in startTileX..endTileX) {
      tiles.add(
          GameTile(
              id = nextId(),
              x = tx * T,
              y = tileY * T,
              width = T,
              height = T,
              type = type
          )
      )
    }
  }

  private fun addCheckpoint(tiles: MutableList<GameTile>, nextId: () -> Int, tileX: Float, floorTileY: Float = 13f) {
    tiles.add(
        GameTile(
            id = nextId(),
            x = tileX * T,
            y = (floorTileY - 1f) * T,
            width = T,
            height = T,
            type = TileType.CHECKPOINT_BELL,
            isSolid = false
        )
    )
  }

  private fun addSunGate(tiles: MutableList<GameTile>, nextId: () -> Int, exitX: Float, exitY: Float) {
    tiles.add(
        GameTile(
            id = nextId(),
            x = exitX,
            y = exitY,
            width = T * 2f,
            height = T * 3f,
            type = TileType.SUN_GATE,
            isSolid = false
        )
    )
  }

  /**
   * ch_25: "No Time to React"
   * Identity: The Final Deception — cursed false shrine, deceptive safe bridge, mirage pre-checkpoint door,
   * and the signature triple disappearing pad + relocating exit finale (0f telegraph).
   */
  fun buildChallenge25(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    // Act 1: Solid start (0..4) -> instant floor bridge -> spike deck (9..12) -> double collapsing gap -> Fake Shrine + CP1 (18..22)
    addRow(tiles, nextId, 0, 4, 13f, TileType.MOSSY_TIMBER)
    addRow(tiles, nextId, 9, 12, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 18, 22, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 20.0f)

    // Act 2: Airborne spike + ceiling combo (23..28) -> Fake Safe Bridge (29..30.6) -> spike + Mirage Gate (31..39) -> CP2
    addRow(tiles, nextId, 23, 28, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 31, 39, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 37.0f)

    // Act 3: Triple staggered instant disappearing pads -> split finale deck (49..53 + 56..59)
    addRow(tiles, nextId, 49, 53, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 56, 59, 13f, TileType.CARVED_STONE)

    val exitX = 52.5f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 6.8f * T, y = 11.4f * T),
        Coin(id = 2, x = 15.2f * T, y = 11.0f * T),
        Coin(id = 3, x = 26.0f * T, y = 10.6f * T),
        Coin(id = 4, x = 44.5f * T, y = 11.0f * T),
        Coin(id = 5, x = 50.6f * T, y = 10.4f * T)
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 5.2f * T,
            initialY = 13f * T,
            width = 3.2f * T,
            height = T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 10.4f * T,
            initialY = 13f * T - 32f,
            width = 48f,
            height = 32f,
            triggerMinX = 9.6f * T,
            triggerMaxX = 11.8f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 80,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 13.5f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 15.8f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 25.0f * T,
            initialY = 13f * T - 32f,
            width = 48f,
            height = 32f,
            triggerMinX = 24.1f * T,
            triggerMaxX = 26.3f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 85,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true,
            linkedTrapId = 6
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 5,
            chainDelayFrames = 0,
            initialX = 27.2f * T,
            initialY = 6.2f * T,
            width = 50f,
            height = 50f,
            targetX = 27.2f * T,
            targetY = 13f * T - 50f,
            moveSpeed = 11.5f,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 31.5f * T,
            initialY = 13f * T - 32f,
            width = 48f,
            height = 32f,
            triggerMinX = 31.0f * T,
            triggerMaxX = 32.6f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 80,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 40.5f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        TrollTrap(
            id = 9,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 43.3f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        TrollTrap(
            id = 10,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 46.1f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        TrollTrap(
            id = 11,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = exitX,
            initialY = exitY,
            width = 2f * T,
            height = 3f * T,
            triggerMinX = 51.5f * T,
            triggerMaxX = 54.0f * T,
            triggerMinY = 9.0f * T,
            triggerMaxY = 13.5f * T,
            targetX = 56.8f * T,
            targetY = exitY,
            linkedDoorTargetX = 56.8f * T,
            linkedDoorTargetY = exitY,
            linkedTrapId = 12,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false,
            quipPopup = null
        ),
        TrollTrap(
            id = 12,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 11,
            chainDelayFrames = 0,
            initialX = 54.0f * T,
            initialY = 13f * T,
            width = 2f * T,
            height = T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false,
            quipPopup = null
        ),
        TrollTrap(
            id = 13,
            type = TrollTrapType.FAKE_CHECKPOINT,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 18.3f * T,
            initialY = 12f * T,
            width = T,
            height = T,
            triggerMinX = 17.6f * T,
            triggerMaxX = 19.3f * T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true,
            quipPopup = null
        ),
        TrollTrap(
            id = 14,
            type = TrollTrapType.FAKE_SAFE_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 29.0f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false,
            quipPopup = null
        ),
        TrollTrap(
            id = 15,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 33.2f * T,
            initialY = 10f * T,
            width = 2f * T,
            height = 3f * T,
            triggerMinX = 32.5f * T,
            triggerMaxX = 35.1f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 55,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true,
            quipPopup = "NOT YET!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 25,
        title = "No Time to React",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 36,
        difficulty = difficulty,
        subtitle = "The Final Deception",
        description = "Instant vanishes, cursed threshold bells, a false stone bridge, and a mirage exit lead up to the relocating gate finale.",
        theme = LevelTheme.WHISPERING_WOODS,
        trollTraps = traps,
        isTrollLevel = true
    )
  }

  /**
   * ch_26: "The Ceiling Wants You" — Pattern Breaker
   * Establishes a rhythmic ceiling-drop pattern, then breaks it with a surprise floor spike,
   * phase-shifted timed blink platforms, a sliding wall, splitting twin slabs & an evasive lift.
   */
  fun buildChallenge26(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    // Act 1: Rhythmic ceiling corridor (0..11) -> Yo-Yo crossing -> spike pattern-breaker -> CP1 (15..21)
    addRow(tiles, nextId, 0, 11, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 15, 21, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 19.5f)

    // Act 2: Phase-shifted blink steps (120f vs 144f) -> sliding wall ambush -> CP2 (31..39)
    addRow(tiles, nextId, 22, 24, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 31, 39, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 37.5f)

    // Act 3: Splitting twin runway (40..46) -> Evasive lift -> final canopy slam (49..57)
    addRow(tiles, nextId, 40, 41, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 44, 46, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 49, 57, 13f, TileType.CARVED_STONE)

    val exitX = 54.0f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 7.0f * T, y = 11.4f * T),
        Coin(id = 2, x = 13.2f * T, y = 9.6f * T),
        Coin(id = 3, x = 28.8f * T, y = 9.8f * T),
        Coin(id = 4, x = 42.7f * T, y = 11.0f * T),
        Coin(id = 5, x = 48.6f * T, y = 9.2f * T)
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 5.4f * T,
            initialY = 6.0f * T,
            width = 52f,
            height = 52f,
            triggerMinX = 4.2f * T,
            triggerMaxX = 6.8f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 13.5f * T,
            targetX = 5.4f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 11.5f,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 8.4f * T,
            initialY = 6.0f * T,
            width = 52f,
            height = 52f,
            triggerMinX = 7.2f * T,
            triggerMaxX = 9.8f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 13.5f * T,
            targetX = 8.4f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 12.0f,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.YO_YO_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 12.0f * T,
            initialY = 12.6f * T,
            width = 2.0f * T,
            height = T,
            targetX = 12.6f * T,
            targetY = 10.6f * T,
            cycleFrames = 110,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        // Pattern Breaker: strikes from the floor right after overhead beats & vertical lift
        TrollTrap(
            id = 4,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 16.5f * T,
            initialY = 13f * T - 32f,
            width = 48f,
            height = 32f,
            triggerMinX = 15.6f * T,
            triggerMaxX = 17.6f * T,
            triggerMinY = 10.2f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 75,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        // Syncopated Timed Blink pair (120f vs 144f) breaks blind rhythmic hopping
        TrollTrap(
            id = 5,
            type = TrollTrapType.TIMED_BLINK_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 25.0f * T,
            initialY = 12.4f * T,
            width = 2.0f * T,
            height = T,
            cycleFrames = 120,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.TIMED_BLINK_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 28.0f * T,
            initialY = 11.6f * T,
            width = 2.0f * T,
            height = T,
            cycleFrames = 144,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.MOVING_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 35.2f * T,
            initialY = 13f * T - 72f,
            width = T,
            height = 72f,
            triggerMinX = 32.2f * T,
            triggerMaxX = 34.4f * T,
            triggerMinY = 9.0f * T,
            triggerMaxY = 13.5f * T,
            targetX = 31.4f * T,
            targetY = 13f * T - 72f,
            moveSpeed = 6.2f,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.SPLITTING_TWIN_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 41.6f * T,
            initialY = 13f * T,
            width = 2.2f * T,
            height = T,
            cycleFrames = 90,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        TrollTrap(
            id = 9,
            type = TrollTrapType.EVASIVE_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 47.0f * T,
            initialY = 13.0f * T,
            width = 2.0f * T,
            height = T,
            targetX = 48.2f * T,
            targetY = 11.4f * T,
            moveSpeed = 5.0f,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        TrollTrap(
            id = 10,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 51.5f * T,
            initialY = 6.0f * T,
            width = 52f,
            height = 52f,
            triggerMinX = 50.2f * T,
            triggerMaxX = 52.6f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 13.5f * T,
            targetX = 51.5f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 12.2f,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 26,
        title = "The Ceiling Wants You",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 38,
        difficulty = difficulty,
        subtitle = "Pattern Breakers & Syncopated Lifts",
        description = "Read the cadence before it flips — overhead keystones, shifting blink cycles, and floor surprises punish autopilot.",
        theme = LevelTheme.HOLLOW_OF_ECHOES,
        trollTraps = traps,
        isTrollLevel = true
    )
  }

  /**
   * ch_27: "Coin of Betrayal" — The Unstable Route
   * Contrasts treacherous coin-baited/unstable shortcuts (collapsing bridge, tilting plank + pendulum)
   * with fair, discoverable high-masonry and lower recovery alternatives.
   */
  fun buildChallenge27(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    // Act 1: Bait Coin 1 + High Arch (5..9, y=10.3T) -> collapsing bridge (12..16) with sunken recovery stone (12..16, y=14.5T) -> CP1 (17..21)
    addRow(tiles, nextId, 0, 11, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 5, 9, 10.3f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 12, 16, 14.5f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 17, 21, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 19.0f)

    // Act 2: Unstable lower Tilting Plank + Swing route (22..32) vs discoverable High Bypass (24..29, y=10.2T) -> CP2 (33..39)
    addRow(tiles, nextId, 22, 25, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 29, 32, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 24, 29, 10.2f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 33, 39, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 36.5f)

    // Act 3: High Arch bypass over Fake Exit Door (41..47) + Bait Coin 5 -> Sun Gate (54..58)
    addRow(tiles, nextId, 40, 51, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 54, 58, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 41, 45, 10.3f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 46, 47, 10.6f, TileType.CARVED_STONE)

    val exitX = 55.0f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 6.5f * T, y = 11.85f * T),
        Coin(id = 2, x = 13.8f * T, y = 10.8f * T),
        Coin(id = 3, x = 27.5f * T, y = 11.4f * T),
        Coin(id = 4, x = 28.5f * T, y = 8.8f * T),
        Coin(id = 5, x = 49.4f * T, y = 8.6f * T)
    )

    val traps = listOf(
        // Coin 1 -> instant Ceiling Block (1) + instant Spike Pop (2)
        TrollTrap(
            id = 1,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 1,
            initialX = 6.2f * T,
            initialY = 6.0f * T,
            width = 52f,
            height = 52f,
            targetX = 6.2f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 12.0f,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true,
            linkedTrapId = 2
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 1,
            chainDelayFrames = 0,
            initialX = 8.4f * T,
            initialY = 13f * T - 32f,
            width = 52f,
            height = 32f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 80,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        // Unstable 4-slab shortcut bridge with fair 14f telegraph, 90f reform & lower recovery stone
        TrollTrap(
            id = 3,
            type = TrollTrapType.COLLAPSING_SECTION_BRIDGE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 12.0f * T,
            initialY = 13f * T,
            width = 4.0f * T,
            height = 14f,
            telegraphDurationFrames = 14,
            cycleFrames = 90,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            killsPlayer = false
        ),
        // Act 2 Unstable Route: Tilting Plank + Swinging Pendulum vs Upper Bypass
        TrollTrap(
            id = 4,
            type = TrollTrapType.TILTING_PLANK,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 25.4f * T,
            initialY = 13f * T,
            width = 3.2f * T,
            height = T,
            moveSpeed = 8.0f,
            maxTiltDegrees = 22f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.SWING_OF_DOOM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 30.8f * T,
            initialY = 8.0f * T,
            width = 34f,
            height = 34f,
            targetX = 30.8f * T,
            targetY = 11.8f * T,
            cycleFrames = 112,
            maxTiltDegrees = 40f,
            telegraphDurationFrames = 0,
            killsPlayer = true
        ),
        // Coin 4 -> instant Rune Beam across lower lane (safe if player stays on upper bypass)
        TrollTrap(
            id = 6,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 4,
            initialX = 27.0f * T,
            initialY = 13f * T - 26f,
            width = 4.0f * T,
            height = 24f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 45,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        // Fake Exit Door on lower lane; upper arch (46..47T, y=10.6T) vaults cleanly overhead
        TrollTrap(
            id = 7,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 48.4f * T,
            initialY = 10f * T,
            width = 2f * T,
            height = 3f * T,
            triggerMinX = 47.5f * T,
            triggerMaxX = 50.8f * T,
            triggerMinY = 10.2f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true,
            quipPopup = "GREEDY EXIT!"
        ),
        // Coin 5 silently vanishes greedy shortcut slab #8 (3T jump still clears to 54T)
        TrollTrap(
            id = 8,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 5,
            initialX = 52.0f * T,
            initialY = 13f * T,
            width = 2f * T,
            height = T,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false,
            quipPopup = null
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 27,
        title = "Coin of Betrayal",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 36,
        difficulty = difficulty,
        subtitle = "Unstable Shortcuts & Masonry Bypasses",
        description = "Crumbling bridges, tilting planks, and cursed gold tempt haste — seek high arches and steady recovery ledges.",
        theme = LevelTheme.RUINS_OF_LOST_KING,
        trollTraps = traps,
        isTrollLevel = true
    )
  }

  /**
   * ch_28: "The Moving Nightmare" — Precision Under Pressure
   * Demands controlled air height, crisp Double Jump spacing over reforming slabs & reversing
   * platforms, monsoon gust timing, and surviving an instant Stalker Crush Wall pursuit.
   */
  fun buildChallenge28(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    // Act 1: Reversing Conveyor -> Stalker Wall across Temp-Vanish-Reform steps -> CP1 (17..22)
    addRow(tiles, nextId, 0, 5, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 17, 22, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 19.8f)

    // Act 2: ON_JUMP_ABOVE restraint zone (23..26) -> Reversing Platform + Swing -> CP2 (32..39)
    addRow(tiles, nextId, 23, 26, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 32, 39, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 37.0f)

    // Act 3: Monsoon Gust chasm with Yo-Yo Lift & cycling Rune Beam -> final Spike (50..57)
    addRow(tiles, nextId, 40, 43, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 50, 57, 13f, TileType.CARVED_STONE)

    val exitX = 54.2f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 8.2f * T, y = 11.4f * T),
        Coin(id = 2, x = 13.8f * T, y = 10.8f * T),
        Coin(id = 3, x = 24.8f * T, y = 9.2f * T),
        Coin(id = 4, x = 45.5f * T, y = 9.8f * T),
        Coin(id = 5, x = 52.4f * T, y = 9.4f * T)
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.REVERSE_CONVEYOR_BELT,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 6.0f * T,
            initialY = 13f * T,
            width = 4.4f * T,
            height = T,
            cycleFrames = 100,
            gustFlipIntervalFrames = 100,
            gustForceX = -2.2f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.STALKER_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 3.2f * T,
            initialY = 13f * T - 86f,
            width = T,
            height = 86f,
            triggerMinX = 7.0f * T,
            triggerMaxX = 9.5f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 13.5f * T,
            targetX = 16.5f * T,
            targetY = 13f * T - 86f,
            moveSpeed = 4.9f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 220,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.TEMP_VANISH_REFORM_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 11.2f * T,
            initialY = 13f * T,
            width = 1.8f * T,
            height = T,
            cycleFrames = 60,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.TEMP_VANISH_REFORM_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 14.2f * T,
            initialY = 13f * T,
            width = 1.8f * T,
            height = T,
            cycleFrames = 60,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = false
        ),
        // Rewards controlled jump height: calm movement/low hop stays safe; greedy high jump wakes canopy slam
        TrollTrap(
            id = 5,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_JUMP_ABOVE,
            initialX = 24.3f * T,
            initialY = 5.6f * T,
            width = 52f,
            height = 52f,
            triggerMinX = 23.6f * T,
            triggerMaxX = 25.8f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 10.2f * T,
            targetX = 24.3f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 12.2f,
            telegraphDurationFrames = 0,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.REVERSING_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 27.2f * T,
            initialY = 12.6f * T,
            width = 2.0f * T,
            height = T,
            targetX = 30.2f * T,
            targetY = 11.6f * T,
            moveSpeed = 4.6f,
            maxActivations = 3,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.SWING_OF_DOOM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 29.2f * T,
            initialY = 6.4f * T,
            width = 34f,
            height = 34f,
            targetX = 29.2f * T,
            targetY = 9.8f * T,
            cycleFrames = 116,
            maxTiltDegrees = 45f,
            telegraphDurationFrames = 0,
            killsPlayer = true
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.YO_YO_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 44.8f * T,
            initialY = 12.6f * T,
            width = 1.8f * T,
            height = T,
            targetX = 46.8f * T,
            targetY = 10.6f * T,
            cycleFrames = 108,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 9,
            type = TrollTrapType.GUST_REVERSAL_ZONE,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 43.2f * T,
            initialY = 6.0f * T,
            width = 6.8f * T,
            height = 7.4f * T,
            cycleFrames = 96,
            gustFlipIntervalFrames = 96,
            gustForceX = 0.28f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 10,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 48.2f * T,
            initialY = 8.4f * T,
            width = 1.1f * T,
            height = 4.6f * T,
            telegraphDurationFrames = 16,
            activeDurationFrames = 32,
            cycleFrames = 110,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            killsPlayer = true
        ),
        TrollTrap(
            id = 11,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 52.0f * T,
            initialY = 13f * T - 32f,
            width = 48f,
            height = 32f,
            triggerMinX = 51.2f * T,
            triggerMaxX = 53.2f * T,
            triggerMinY = 10.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 75,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            killsPlayer = true
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 28,
        title = "The Moving Nightmare",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 40,
        difficulty = difficulty,
        subtitle = "Precision Double Jumps & Moving Chaos",
        description = "Control your jump arc under canopy triggers, thread monsoon gusts, and time your Double Jumps cleanly.",
        theme = LevelTheme.MONSOON_RUN,
        trollTraps = traps,
        isTrollLevel = true
    )
  }
}
