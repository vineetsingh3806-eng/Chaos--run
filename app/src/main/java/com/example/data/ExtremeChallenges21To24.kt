package com.example.data

/**
 * Phase 6 — Extreme Challenge Tier (ch_21 to ch_24).
 *
 * - ch_21: The Pursuer's Vault (Stalker Crush Wall + Split Bridge + Phantom Ledge + Slam Cage)
 * - ch_22: Monsoon Cyclone (Gust Reversal + Blink Platforms + Launch Pads + Rune Beams)
 * - ch_23: Vault of Deception (Fake Checkpoints + Decoy Switches + Locked Rune Gate + Fake Exits)
 * - ch_24: Trial of the Eternal Sun (Grand Finale combining belts, embers, pincers, mirror curse & fleeing Sun Gate)
 */
object ExtremeChallenges21To24 {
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
   * ch_21: "The Pursuer's Vault"
   * Identity: Observation Under Pressure — telegraphed hazards you read while pursued.
   */
  fun buildChallenge21(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    // Act 1: Reversing Conveyor + Overhead Sightline + Split Bridge escape from telegraphed Stalker (0..22)
    addRow(tiles, nextId, 0, 5, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 16, 22, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 19.0f)
    // Act 2: Ember Basin with high observation perch + Phantom Ledge Vault (23..39)
    addRow(tiles, nextId, 23, 30, 14.4f, TileType.SOLID_EARTH)
    tiles.add(GameTile(id = nextId(), x = 25.0f * T, y = 10.6f * T, width = 2.2f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    addRow(tiles, nextId, 34, 39, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 36.5f)
    // Act 3: Trailing Spike pressure + Disappearing Seam + Rune Beam & Exit Slam Cage vault (40..57)
    addRow(tiles, nextId, 40, 46, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 49, 57, 13f, TileType.CARVED_STONE)

    val exitX = 54.0f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 8.5f * T, y = 11.4f * T),
        Coin(id = 2, x = 13.5f * T, y = 11.2f * T),
        Coin(id = 3, x = 26.1f * T, y = 9.2f * T),
        Coin(id = 4, x = 44.5f * T, y = 11.4f * T),
        Coin(id = 5, x = 51.5f * T, y = 8.6f * T)
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.REVERSE_CONVEYOR_BELT,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 6f * T,
            initialY = 13f * T,
            width = 5f * T,
            height = T,
            cycleFrames = 104,
            gustFlipIntervalFrames = 104,
            gustForceX = -2.6f,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.SPLIT_BRIDGE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 11.5f * T,
            initialY = 13f * T,
            width = 3.8f * T,
            height = T,
            telegraphDurationFrames = 14,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "STEP & LEAP!"
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.STALKER_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 0.2f * T,
            initialY = 13f * T - 86f,
            width = T,
            height = 86f,
            triggerMinX = 7.4f * T,
            triggerMaxX = 9.8f * T,
            targetX = 16.5f * T,
            targetY = 13f * T - 86f,
            moveSpeed = 4.3f,
            telegraphDurationFrames = 14,
            activeDurationFrames = 230,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "WATCH & MOVE!"
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.RISING_EMBER_SURGE,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 23.2f * T,
            initialY = 13.6f * T,
            width = 6.6f * T,
            height = 0.8f * T,
            triggerMinX = 22.2f * T,
            triggerMaxX = 29.5f * T,
            triggerMinY = 7.0f * T,
            triggerMaxY = 14.8f * T,
            targetY = 11.2f * T,
            telegraphDurationFrames = 18,
            moveSpeed = 4.4f,
            effectDurationFrames = 40,
            cycleFrames = 108,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "READ THE GLOW!"
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.PHANTOM_LEDGE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 30.8f * T,
            initialY = 12.6f * T,
            width = 2.6f * T,
            height = T,
            telegraphDurationFrames = 14,
            cycleFrames = 110,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "SHIMMER LEDGE!"
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.TRAILING_SPIKE,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 39.2f * T,
            initialY = 13f * T - 30f,
            width = 46f,
            height = 30f,
            triggerMinX = 41.2f * T,
            triggerMaxX = 43.8f * T,
            targetX = 46.2f * T,
            targetY = 13f * T - 30f,
            moveSpeed = 4.2f,
            telegraphDurationFrames = 16,
            activeDurationFrames = 140,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "PACE YOUR STEP!"
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.EXIT_SLAM_CAGE,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 51.0f * T,
            initialY = 10f * T,
            width = 2.2f * T,
            height = 3.0f * T,
            triggerMinX = 49.4f * T,
            triggerMaxX = 52.8f * T,
            telegraphDurationFrames = 0,
            effectDurationFrames = 60,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "WAIT OR VAULT!"
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 47.2f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "QUICK STEP!"
        ),
        TrollTrap(
            id = 9,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 11.2f * T,
            initialY = 11.4f * T,
            width = 4.4f * T,
            height = 24f,
            telegraphDurationFrames = 18,
            activeDurationFrames = 24,
            cycleFrames = 110,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "READ THE PULSE!"
        ),
        TrollTrap(
            id = 10,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 49.6f * T,
            initialY = 11.1f * T,
            width = 3.6f * T,
            height = 24f,
            telegraphDurationFrames = 16,
            activeDurationFrames = 24,
            cycleFrames = 104,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 21,
        title = "The Pursuer's Vault",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 38,
        difficulty = difficulty,
        subtitle = "Observation Under Pressure",
        description = "Read conveyor reversals, sightline pulses, and surging embers before committing while stalkers close the distance.",
        theme = LevelTheme.TEMPLE_OF_LAST_LIGHT,
        trollTraps = traps,
        isTrollLevel = true
    )
  }

  /**
   * ch_22: "Monsoon Cyclone"
   * Identity: The False Shortcut — deceptive express routes contrasted with fair, discoverable alternatives.
   */
  fun buildChallenge22(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    // Act 1: Low False Bridge vs Elevated Monsoon Blink Canopy (0..21)
    addRow(tiles, nextId, 0, 5, 13f, TileType.MOSSY_TIMBER)
    addRow(tiles, nextId, 16, 21, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 18.5f)
    // Act 2: Gleaming Launch Shortcut Ambush (y=9.6) vs Safe Lower Storm-Drain Crossing (27..31, y=13.4)
    addRow(tiles, nextId, 22, 26, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 27, 31, 13.4f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 28, 32, 9.6f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 34, 39, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 36.5f)
    // Act 3: Mirage Harbor Dock (41..44) vs Tilting & Evasive Sea Bridge (44.8..57)
    addRow(tiles, nextId, 41, 44, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 49, 57, 13f, TileType.CARVED_STONE)

    val exitX = 54.0f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 8.1f * T, y = 10.0f * T),
        Coin(id = 2, x = 12.8f * T, y = 9.6f * T),
        Coin(id = 3, x = 30.0f * T, y = 8.2f * T),
        Coin(id = 4, x = 42.8f * T, y = 9.0f * T),
        Coin(id = 5, x = 51.5f * T, y = 10.6f * T)
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.TIMED_BLINK_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 6.8f * T,
            initialY = 11.4f * T,
            width = 2.6f * T,
            height = T,
            cycleFrames = 124,
            phaseOffsetFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.TIMED_BLINK_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 11.5f * T,
            initialY = 11.0f * T,
            width = 2.6f * T,
            height = T,
            cycleFrames = 124,
            phaseOffsetFrames = 42,
            killsPlayer = false
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.GUST_REVERSAL_ZONE,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 6.2f * T,
            initialY = 8.0f * T,
            width = 9.2f * T,
            height = 5.0f * T,
            cycleFrames = 102,
            gustFlipIntervalFrames = 102,
            gustForceX = -0.34f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.LAUNCH_BETRAYAL_PAD,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 24.8f * T,
            initialY = 13f * T - 22f,
            width = 48f,
            height = 22f,
            launchImpulseVy = -16.6f,
            telegraphDurationFrames = 14,
            activeDurationFrames = 65,
            cycleFrames = 100,
            maxActivations = 3,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 27.6f * T,
            initialY = 8.3f * T,
            width = 5.2f * T,
            height = 24f,
            telegraphDurationFrames = 14,
            activeDurationFrames = 30,
            cycleFrames = 106,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "HIGH SHORTCUT!"
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.TILTING_PLANK,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 44.8f * T,
            initialY = 12.8f * T,
            width = 2.6f * T,
            height = 22f,
            maxTiltDegrees = 20f,
            moveSpeed = 8.8f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.EVASIVE_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 47.4f * T,
            initialY = 12.4f * T,
            width = 2.2f * T,
            height = 24f,
            targetX = 48.8f * T,
            targetY = 12.2f * T,
            moveSpeed = 6.2f,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.MOVING_SPIKE,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 50.0f * T,
            initialY = 13f * T - 28f,
            width = 42f,
            height = 28f,
            targetX = 52.6f * T,
            targetY = 13f * T - 28f,
            cycleFrames = 94,
            telegraphDurationFrames = 0,
            killsPlayer = true
        ),
        TrollTrap(
            id = 9,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 5,
            chainDelayFrames = 4,
            initialX = 51.5f * T,
            initialY = 6.0f * T,
            width = 50f,
            height = 52f,
            targetX = 51.5f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 13.0f,
            telegraphDurationFrames = 14,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "CYCLONE DROP!"
        ),
        TrollTrap(
            id = 10,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 3,
            chainDelayFrames = 6,
            initialX = 31.2f * T,
            initialY = 4.2f * T,
            width = 48f,
            height = 48f,
            targetX = 31.2f * T,
            targetY = 9.6f * T - 48f,
            moveSpeed = 12.5f,
            telegraphDurationFrames = 14,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "SKY TAX!"
        ),
        TrollTrap(
            id = 11,
            type = TrollTrapType.BETRAYAL_SWITCH,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 22.8f * T,
            initialY = 13f * T - 22f,
            width = 44f,
            height = 22f,
            telegraphDurationFrames = 0,
            linkedTrapId = 12,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "PAD ARMED!"
        ),
        TrollTrap(
            id = 12,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 11,
            chainDelayFrames = 32,
            initialX = 34.8f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 14,
            activeDurationFrames = 55,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "DELAYED BITE!"
        ),
        TrollTrap(
            id = 13,
            type = TrollTrapType.FAKE_SAFE_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 7.0f * T,
            initialY = 13.0f * T,
            width = 2.4f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "FALSE BRIDGE!"
        ),
        TrollTrap(
            id = 14,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 41.8f * T,
            initialY = 10.0f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 40.8f * T,
            triggerMaxX = 44.2f * T,
            telegraphDurationFrames = 12,
            activeDurationFrames = 50,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "MIRAGE HARBOR!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 22,
        title = "Monsoon Cyclone",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 38,
        difficulty = difficulty,
        subtitle = "The False Shortcut",
        description = "Decline tempting floor bridges, high ambush springs, and mirage docks to uncover the steady monsoon routes.",
        theme = LevelTheme.MONSOON_RUN,
        trollTraps = traps,
        isTrollLevel = true
    )
  }

  /**
   * ch_23: "Vault of Deception"
   * Identity: Double-Jump Dilemma — meaningful Double Jump timing alongside safe standard routes.
   */
  fun buildChallenge23(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    // Act 1: Standard Vanish-Reform Hops + Cursed Bell vs Delayed Double Jump onto upper CP1 terrace (0..22)
    addRow(tiles, nextId, 0, 6, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 11, 13, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 14, 22, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 16, 20, 10.2f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 18.0f, floorTileY = 10.2f)
    // Act 2: Sanctum Courtyard (23..38) with Key Coin alcove (28..31, y=10.6) + CP2 (36.5)
    addRow(tiles, nextId, 23, 38, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId(), x = 28.0f * T, y = 10.6f * T, width = 4.0f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    addCheckpoint(tiles, nextId, 36.5f)
    // Act 3: Mirage Exit + Dual Crossing (High Double-Jump Phantom Ledge vs Lower Reversing Platform) + Relocating Exit (39..59)
    addRow(tiles, nextId, 39, 45, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 49, 50, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 53, 59, 13f, TileType.CARVED_STONE)

    val exitX = 49.5f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 8.6f * T, y = 11.4f * T),
        Coin(id = 2, x = 18.0f * T, y = 8.4f * T),
        Coin(id = 3, x = 29.5f * T, y = 9.2f * T),
        Coin(id = 4, x = 47.0f * T, y = 9.2f * T),
        Coin(id = 5, x = 51.8f * T, y = 10.4f * T)
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.FAKE_CHECKPOINT,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 12.6f * T,
            initialY = 12f * T,
            width = T,
            height = T,
            triggerMinX = 11.8f * T,
            triggerMaxX = 14.0f * T,
            triggerMinY = 11.4f * T,
            telegraphDurationFrames = 12,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "CURSED BELL!"
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.LAUNCH_BETRAYAL_PAD,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 14.5f * T,
            initialY = 13f * T - 22f,
            width = 48f,
            height = 22f,
            launchImpulseVy = -15.8f,
            telegraphDurationFrames = 14,
            activeDurationFrames = 65,
            cycleFrames = 100,
            maxActivations = 3,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.BETRAYAL_SWITCH,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 29.0f * T,
            initialY = 13f * T - 26f,
            width = 44f,
            height = 26f,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            linkedTrapId = 4,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "TRAP SWITCH!"
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.PINCER_WALLS,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 3,
            chainDelayFrames = 4,
            initialX = 27.6f * T,
            initialY = 13f * T - 86f,
            width = 3.4f * T,
            height = 86f,
            minSafeGapWidth = 56f,
            telegraphDurationFrames = 12,
            moveSpeed = 5.6f,
            cycleFrames = 96,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "SQUEEZE!"
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.LOCKED_RUNE_GATE,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 3,
            initialX = 33.2f * T,
            initialY = 13f * T - 96f,
            width = 34f,
            height = 96f,
            targetX = 33.2f * T,
            targetY = 13f * T - 200f,
            moveSpeed = 7.2f,
            telegraphDurationFrames = 8,
            killsPlayer = false,
            quipPopup = "KEY ACCEPTED!"
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 42.8f * T,
            initialY = 10f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 41.8f * T,
            triggerMaxX = 45.2f * T,
            telegraphDurationFrames = 12,
            activeDurationFrames = 50,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "MIRAGE GATE!"
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = exitX,
            initialY = exitY,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 48.2f * T,
            triggerMaxX = 51.0f * T,
            targetX = 54.0f * T,
            targetY = exitY,
            linkedDoorTargetX = 54.0f * T,
            linkedDoorTargetY = exitY,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "ONE MORE LEAP!"
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 51.0f * T,
            initialY = 13f * T,
            width = 1.8f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CHASM OF LIES!"
        ),
        TrollTrap(
            id = 9,
            type = TrollTrapType.TEMP_VANISH_REFORM_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 7.6f * T,
            initialY = 13f * T,
            width = 2.4f * T,
            height = T,
            telegraphDurationFrames = 14,
            cycleFrames = 90,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "STEADY HOP!"
        ),
        TrollTrap(
            id = 10,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_JUMP_ABOVE,
            initialX = 8.2f * T,
            initialY = 8.2f * T,
            width = 3.2f * T,
            height = 22f,
            triggerMinX = 8.0f * T,
            triggerMaxX = 11.4f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 11.2f * T,
            telegraphDurationFrames = 12,
            activeDurationFrames = 24,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "EARLY JUMP!"
        ),
        TrollTrap(
            id = 11,
            type = TrollTrapType.PHANTOM_LEDGE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 46.0f * T,
            initialY = 10.8f * T,
            width = 2.2f * T,
            height = 26f,
            telegraphDurationFrames = 12,
            cycleFrames = 100,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "ECHO STEP!"
        ),
        TrollTrap(
            id = 12,
            type = TrollTrapType.REVERSING_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 45.4f * T,
            initialY = 13f * T,
            width = 2.0f * T,
            height = 24f,
            targetX = 47.2f * T,
            targetY = 13f * T,
            moveSpeed = 4.6f,
            maxActivations = 4,
            telegraphDurationFrames = 0,
            killsPlayer = false
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 23,
        title = "Vault of Deception",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 40,
        difficulty = difficulty,
        subtitle = "Double-Jump Dilemma",
        description = "Decide when to commit your mid-air jump, avoid skyward trip-beams, and choose between high echo ledges or lower platforms.",
        theme = LevelTheme.RUINS_OF_LOST_KING,
        trollTraps = traps,
        isTrollLevel = true
    )
  }

  /**
   * ch_24: "Trial of the Eternal Sun"
   * Identity: The Trap Chain — readable multi-step cause-and-effect chains across all 3 acts.
   */
  fun buildChallenge24(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    // Act 1: Reversing Conveyor + Switch -> Beam -> Ceiling Chain (0..21)
    addRow(tiles, nextId, 0, 5, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 12, 21, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId(), x = 14.0f * T, y = 10.6f * T, width = 2.0f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    addCheckpoint(tiles, nextId, 19.5f)
    // Act 2: Launch Pad -> Ember Surge Chain + Pincer -> Mirror Totem -> Spike Chain (22..41)
    addRow(tiles, nextId, 22, 29, 14.4f, TileType.SOLID_EARTH)
    tiles.add(GameTile(id = nextId(), x = 24.5f * T, y = 10.2f * T, width = 2.4f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    addRow(tiles, nextId, 30, 41, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 39.5f)
    // Act 3: Key-Coin Sanctum + Stalker Dash + Slam Cage -> Fleeing Gate -> Reforming Chasm Chain (42..62)
    addRow(tiles, nextId, 42, 55, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 58, 62, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId(), x = 44.5f * T, y = 10.5f * T, width = 2.6f * T, height = 0.6f * T, type = TileType.CARVED_STONE))

    val exitX = 53.5f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 9.0f * T, y = 11.4f * T),
        Coin(id = 2, x = 15.0f * T, y = 9.2f * T),
        Coin(id = 3, x = 25.7f * T, y = 8.8f * T),
        Coin(id = 4, x = 45.8f * T, y = 9.1f * T),
        Coin(id = 5, x = 51.8f * T, y = 10.2f * T)
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.REVERSE_CONVEYOR_BELT,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 6f * T,
            initialY = 13f * T,
            width = 6f * T,
            height = T,
            cycleFrames = 94,
            gustFlipIntervalFrames = 94,
            gustForceX = -2.6f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 11,
            chainDelayFrames = 8,
            initialX = 13.4f * T,
            initialY = 13f * T - 26f,
            width = 4.8f * T,
            height = 24f,
            telegraphDurationFrames = 14,
            activeDurationFrames = 32,
            cycleFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "CHAIN BEAM!"
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.LAUNCH_BETRAYAL_PAD,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 21.0f * T,
            initialY = 13f * T - 22f,
            width = 48f,
            height = 22f,
            launchImpulseVy = -16.2f,
            telegraphDurationFrames = 14,
            activeDurationFrames = 70,
            cycleFrames = 100,
            maxActivations = 3,
            linkedTrapId = 4,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.RISING_EMBER_SURGE,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 3,
            chainDelayFrames = 14,
            initialX = 22.2f * T,
            initialY = 13.6f * T,
            width = 6.6f * T,
            height = 0.8f * T,
            targetY = 11.2f * T,
            telegraphDurationFrames = 14,
            moveSpeed = 4.6f,
            effectDurationFrames = 42,
            cycleFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "EMBER CHAIN!"
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.PINCER_WALLS,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 31.0f * T,
            initialY = 13f * T - 86f,
            width = 3.4f * T,
            height = 86f,
            triggerMinX = 30.2f * T,
            triggerMaxX = 34.4f * T,
            minSafeGapWidth = 54f,
            telegraphDurationFrames = 12,
            moveSpeed = 5.4f,
            cycleFrames = 96,
            linkedTrapId = 6,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.MIRROR_CURSE_TOTEM,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 5,
            chainDelayFrames = 20,
            initialX = 35.8f * T,
            initialY = 13f * T - 64f,
            width = 40f,
            height = 64f,
            telegraphDurationFrames = 14,
            effectDurationFrames = 110,
            linkedTrapId = 13,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "CURSE CHAIN!"
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.LOCKED_RUNE_GATE,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 4,
            initialX = 48.0f * T,
            initialY = 13f * T - 96f,
            width = 34f,
            height = 96f,
            targetX = 48.0f * T,
            targetY = 13f * T - 200f,
            moveSpeed = 7.2f,
            telegraphDurationFrames = 8,
            killsPlayer = false,
            quipPopup = "FINAL SEAL OPEN!"
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.STALKER_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 45.6f * T,
            initialY = 13f * T - 86f,
            width = T,
            height = 86f,
            triggerMinX = 50.6f * T,
            triggerMaxX = 52.8f * T,
            targetX = 55.0f * T,
            targetY = 13f * T - 86f,
            moveSpeed = 5.0f,
            telegraphDurationFrames = 12,
            activeDurationFrames = 200,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "FINAL DASH!"
        ),
        TrollTrap(
            id = 9,
            type = TrollTrapType.FLEEING_SUN_GATE,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 10,
            chainDelayFrames = 6,
            initialX = exitX,
            initialY = exitY,
            width = T * 2f,
            height = T * 3f,
            targetX = 58.6f * T,
            targetY = exitY,
            secondaryX = 59.5f * T,
            secondaryY = exitY,
            maxActivations = 1,
            telegraphDurationFrames = 6,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "CHAIN ESCAPE!"
        ),
        TrollTrap(
            id = 10,
            type = TrollTrapType.EXIT_SLAM_CAGE,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 52.8f * T,
            initialY = 10.0f * T,
            width = 2.6f * T,
            height = 3f * T,
            triggerMinX = 52.2f * T,
            triggerMaxX = 55.2f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            linkedTrapId = 9,
            telegraphDurationFrames = 0,
            effectDurationFrames = 55,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "SEALED SUN!"
        ),
        TrollTrap(
            id = 11,
            type = TrollTrapType.BETRAYAL_SWITCH,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 12.6f * T,
            initialY = 13f * T - 24f,
            width = 44f,
            height = 24f,
            telegraphDurationFrames = 0,
            linkedTrapId = 2,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "CHAIN ARMED!"
        ),
        TrollTrap(
            id = 12,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 11,
            chainDelayFrames = 18,
            initialX = 16.8f * T,
            initialY = 5.8f * T,
            width = 48f,
            height = 48f,
            targetX = 16.8f * T,
            targetY = 13f * T - 48f,
            moveSpeed = 12.0f,
            telegraphDurationFrames = 14,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "SKY FOLLOW-UP!"
        ),
        TrollTrap(
            id = 13,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 6,
            chainDelayFrames = 14,
            initialX = 37.4f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 14,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "REVERSED BITE!"
        ),
        TrollTrap(
            id = 14,
            type = TrollTrapType.TEMP_VANISH_REFORM_FLOOR,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 10,
            chainDelayFrames = 16,
            initialX = 56.0f * T,
            initialY = 13f * T,
            width = 2.0f * T,
            height = T,
            telegraphDurationFrames = 12,
            cycleFrames = 90,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "CHASM REFORMS!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 24,
        title = "Trial of the Eternal Sun",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 44,
        difficulty = difficulty,
        subtitle = "The Trap Chain",
        description = "Every step sets off domino sequences — ride launch-to-ember chains, pincer curses, and a slam-cage exit chain.",
        theme = LevelTheme.TEMPLE_OF_LAST_LIGHT,
        trollTraps = traps,
        isTrollLevel = true
    )
  }
}
