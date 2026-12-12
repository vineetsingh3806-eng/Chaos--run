package com.example.data

/**
 * Challenge 10: "Walls Are Watching"
 *
 * Central Mechanics: PINCER_WALLS (synchronized left/right crushing jaws preserving a
 * readable central safe pocket) & STALKER_CRUSH_WALL (telegraphed horizontal pursuit monolith),
 * paired with Reverse Conveyor Belt and Launch Betrayal Pad set-pieces.
 */
object Challenge10WallsAreWatching {
  private const val T = World1Levels.TILE_SIZE

  fun build(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var nextId = 1

    fun addRow(startTileX: Int, endTileX: Int, tileY: Float, type: TileType) {
      for (tx in startTileX..endTileX) {
        tiles.add(
            GameTile(
                id = nextId++,
                x = tx * T,
                y = tileY * T,
                width = T,
                height = T,
                type = type
            )
        )
      }
    }

    // 1. Launchpad (0..2) -> Reverse Conveyor Belt (3..5) -> Pincer Chamber #1 (6..14, Y=13) + Disappearing Exit (15..16)
    addRow(0, 2, 13f, TileType.CARVED_STONE)
    addRow(6, 14, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId++, x = 13.0f * T, y = 11.2f * T, width = 1.1f * T, height = 0.5f * T, type = TileType.CARVED_STONE))

    // 2. Stalker Hallway #1 (17..26, Y=13) with wide safe raised alcove (20.0..23.0, Y=10.6)
    addRow(17, 26, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId++, x = 20.0f * T, y = 10.6f * T, width = 3.0f * T, height = 0.6f * T, type = TileType.CARVED_STONE))

    // 3. Checkpoint Sanctuary (27..32, Y=13) with safe clearance around bell (27.8T) and raised jump step over playful punch (30.8..32.0T)
    addRow(27, 32, 13f, TileType.CARVED_STONE)
    tiles.add(
        GameTile(
            id = nextId++,
            x = 27.8f * T,
            y = 12f * T,
            width = T,
            height = T,
            type = TileType.CHECKPOINT_BELL,
            isSolid = false
        )
    )

    // 4. Pincer Chamber #2 + Stalker Dash Exit (33..50, Y=13)
    addRow(33, 50, 13f, TileType.CARVED_STONE)
    val exitX = 48.2f * T
    val exitY = 10f * T
    tiles.add(
        GameTile(
            id = nextId++,
            x = exitX,
            y = exitY,
            width = T * 2f,
            height = T * 3f,
            type = TileType.SUN_GATE,
            isSolid = false
        )
    )

    val coins = listOf(
        Coin(id = 1, x = 4.5f * T, y = 11.5f * T),
        Coin(id = 2, x = 8.5f * T, y = 11.4f * T),
        Coin(id = 3, x = 21.5f * T, y = 9.2f * T),
        Coin(id = 4, x = 35.1f * T, y = 11.4f * T),
        Coin(id = 5, x = 44.8f * T, y = 9.2f * T) // Optional elevated Double-Jump coin before finale
    )

    val trollTraps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.PINCER_WALLS,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 6.8f * T,
            initialY = 13f * T - 84f,
            width = 3.4f * T,
            height = 84f,
            triggerMinX = 6.0f * T,
            triggerMaxX = 10.2f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            minSafeGapWidth = 60f,
            telegraphDurationFrames = 7,
            moveSpeed = 5.6f,
            cycleFrames = 96,
            killsPlayer = true,
            quipPopup = "HOLD CENTER!"
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.STALKER_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 25.4f * T,
            initialY = 13f * T - 84f,
            width = T,
            height = 84f,
            triggerMinX = 19.4f * T,
            triggerMaxX = 22.4f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 7,
            targetX = 18.2f * T,
            targetY = 13f * T - 84f,
            moveSpeed = 5.2f,
            activeDurationFrames = 220,
            killsPlayer = true,
            quipPopup = "WALL ON THE MOVE!"
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.PINCER_WALLS,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 33.5f * T,
            initialY = 13f * T - 84f,
            width = 3.2f * T,
            height = 84f,
            triggerMinX = 32.8f * T,
            triggerMaxX = 37.0f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            minSafeGapWidth = 56f,
            telegraphDurationFrames = 7,
            moveSpeed = 5.8f,
            cycleFrames = 92,
            killsPlayer = true,
            quipPopup = "THREAD THE GAP!"
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.STALKER_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 38.0f * T,
            initialY = 13f * T - 84f,
            width = T,
            height = 84f,
            triggerMinX = 40.4f * T,
            triggerMaxX = 42.6f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 7,
            targetX = 46.4f * T,
            targetY = 13f * T - 84f,
            moveSpeed = 5.4f,
            activeDurationFrames = 240,
            killsPlayer = true,
            quipPopup = "DASH!"
        ),
        // Combo: Pincer Chamber #1 triggers a delayed floor spike ahead on the corridor (safe pocket inside jaws!)
        TrollTrap(
            id = 5,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 1,
            chainDelayFrames = 38,
            initialX = 11.4f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "NO REST!"
        ),
        // Corridor betrayal: floor between Pincer #1 and Stalker Hallway #1 vanishes on step
        TrollTrap(
            id = 6,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 15.0f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "MIND THE SEAM!"
        ),
        // Optional high Coin #5 greed drop near Stalker Dash finale
        TrollTrap(
            id = 7,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 5,
            chainDelayFrames = 4,
            initialX = 44.8f * T,
            initialY = 6.0f * T,
            width = 50f,
            height = 52f,
            telegraphDurationFrames = 0,
            targetX = 44.8f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 14.0f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "STONE SENTINEL!"
        ),
        // Intro Reverse Conveyor Belt pulls players unexpectedly toward Pincer Chamber #1
        TrollTrap(
            id = 8,
            type = TrollTrapType.REVERSE_CONVEYOR_BELT,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 3.0f * T,
            initialY = 13f * T,
            width = 3.0f * T,
            height = T,
            cycleFrames = 110,
            gustFlipIntervalFrames = 110,
            gustForceX = -2.0f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        // Act 2 surprise Launch Pad springs players unexpectedly during the Stalker Dash finale!
        TrollTrap(
            id = 9,
            type = TrollTrapType.LAUNCH_BETRAYAL_PAD,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 39.6f * T,
            initialY = 13f * T - 18f,
            width = 48f,
            height = 18f,
            telegraphDurationFrames = 14,
            launchImpulseVy = -14.8f,
            cycleFrames = 120,
            killsPlayer = false,
            quipPopup = "SPRING DASH!"
        ),
        // Coin #1 on the intro belt silently arms a ceiling slam near the left jaw, nudging players center
        TrollTrap(
            id = 10,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 1,
            chainDelayFrames = 28,
            initialX = 7.4f * T,
            initialY = 5.8f * T,
            width = 48f,
            height = 48f,
            targetX = 7.4f * T,
            targetY = 13f * T - 48f,
            moveSpeed = 13.8f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "BELT PAYBACK!"
        ),
        // Jumping off the right side of the Stalker #1 safe alcove wakes an overhead ceiling ambush at 24.1T (alcove stays safe!)
        TrollTrap(
            id = 11,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_JUMP_ABOVE,
            initialX = 24.1f * T,
            initialY = 4.8f * T,
            width = 48f,
            height = 48f,
            triggerMinX = 23.3f * T,
            triggerMaxX = 25.4f * T,
            triggerMinY = 5.5f * T,
            triggerMaxY = 11.0f * T,
            targetX = 24.1f * T,
            targetY = 13f * T - 48f,
            moveSpeed = 13.5f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "ALCOVE CRUSH!"
        ),
        // Launch Pad #9 chains into a falling keystone ahead down the dash corridor (42.5T leaves landing zone clear)
        TrollTrap(
            id = 12,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 9,
            chainDelayFrames = 18,
            initialX = 42.5f * T,
            initialY = 5.6f * T,
            width = 50f,
            height = 50f,
            targetX = 42.5f * T,
            targetY = 13f * T - 50f,
            moveSpeed = 14.0f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "MID-AIR SLAM!"
        ),
        // Sudden floor spike pops in front of the Sun Gate threshold (jump cleanly into 48.2T gate)
        TrollTrap(
            id = 13,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 47.2f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            triggerMinX = 46.0f * T,
            triggerMaxX = 48.0f * T,
            triggerMinY = 9.0f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DOOR GUARD!"
        ),
        // Non-lethal comic Wall Punch Glove well past Checkpoint Bell bumps careless runners back safely
        TrollTrap(
            id = 14,
            type = TrollTrapType.WALL_PUNCH_GLOVE,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 32.2f * T,
            initialY = 13f * T - 52f,
            width = 44f,
            height = 52f,
            triggerMinX = 30.8f * T,
            triggerMaxX = 32.6f * T,
            triggerMinY = 10.0f * T,
            triggerMaxY = 13.5f * T,
            targetX = 30.6f * T,
            targetY = 13f * T - 52f,
            telegraphDurationFrames = 0,
            launchImpulseVx = -9.0f,
            launchImpulseVy = -6.2f,
            cycleFrames = 100,
            activeDurationFrames = 45,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "NO PEEKING!"
        ),
        // Bear Trap Snap guards the forward lip after Pincer Chamber #1 (with step-over stone at 13.0..14.1T)
        TrollTrap(
            id = 15,
            type = TrollTrapType.BEAR_TRAP_SNAP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 13.2f * T,
            initialY = 13f * T - 24f,
            width = 44f,
            height = 24f,
            triggerMinX = 12.6f * T,
            triggerMaxX = 14.2f * T,
            triggerMinY = 11.4f * T,
            triggerMaxY = 13.4f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "TRAP SNAP!"
        ),
        // Harmless temple illusion gate just right of Checkpoint Bell teases an early exit
        TrollTrap(
            id = 16,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 29.0f * T,
            initialY = 10.0f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 28.6f * T,
            triggerMaxX = 30.4f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 24,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "TEMPLE MIRAGE!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 10,
        title = "Walls Are Watching",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 30,
        difficulty = difficulty,
        subtitle = "Pincer Jaws & Stalker Walls",
        description = "Stand center-pocket inside closing pincer jaws and dash or hop above encroaching stalker monoliths.",
        theme = LevelTheme.TEMPLE_OF_LAST_LIGHT,
        trollTraps = trollTraps,
        isTrollLevel = true
    )
  }
}
