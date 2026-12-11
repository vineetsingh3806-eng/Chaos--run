package com.example.data

/**
 * Challenge 08: "The Runaway Floor"
 *
 * Central Mechanics: EVASIVE_PLATFORM (winged platforms gliding sideways when approached,
 * paired with fair lower landing ledges & surprise bounce) & YO_YO_PLATFORM (smooth vertical lifts).
 */
object Challenge08RunawayFloor {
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

    // 1. Launchpad (0..3, Y=13) + disappearing edge (4..5)
    addRow(0, 3, 13f, TileType.CARVED_STONE)

    // Chasm 6..14: Yo-Yo Lift #1 -> Evasive Platform #1 + wider fair lower backup stone (10.8..14.0, Y=13.2)
    tiles.add(GameTile(id = nextId++, x = 10.8f * T, y = 13.2f * T, width = 3.2f * T, height = 0.8f * T, type = TileType.CARVED_STONE))

    // 2. Mid island (15..19, Y=13) with raised hop stone (16.0..17.3, Y=11.3) for telegraphed boulder #16
    addRow(15, 19, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId++, x = 16.0f * T, y = 11.3f * T, width = 1.3f * T, height = 0.6f * T, type = TileType.CARVED_STONE))

    // Chasm 20..23: Yo-Yo Lift #2 + lower decoy slab beneath for Hungry Floor #17
    tiles.add(GameTile(id = nextId++, x = 19.9f * T, y = 13.8f * T, width = 1.6f * T, height = 0.8f * T, type = TileType.CARVED_STONE))

    // 3. Checkpoint sanctuary (24..27, Y=12.5)
    addRow(24, 27, 12.5f, TileType.CARVED_STONE)
    tiles.add(
        GameTile(
            id = nextId++,
            x = 25.0f * T,
            y = 11.5f * T,
            width = T,
            height = T,
            type = TileType.CHECKPOINT_BELL,
            isSolid = false
        )
    )

    // Chasm 28..37: Evasive Platform #2 + fair lower backup stone (29.0..31.8, Y=13.2) -> Yo-Yo Lift #3
    tiles.add(GameTile(id = nextId++, x = 29.0f * T, y = 13.2f * T, width = 2.8f * T, height = 0.8f * T, type = TileType.CARVED_STONE))

    // 4. Exit sanctum (38..44, Y=12.5)
    addRow(38, 44, 12.5f, TileType.CARVED_STONE)
    val exitX = 41.5f * T
    val exitY = 9.5f * T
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
        Coin(id = 1, x = 3.0f * T, y = 9.6f * T), // Optional high jump at start
        Coin(id = 2, x = 7.7f * T, y = 8.8f * T), // Optional high coin above Yo-Yo Lift #1
        Coin(id = 3, x = 21.0f * T, y = 8.6f * T),
        Coin(id = 4, x = 30.8f * T, y = 9.8f * T),
        Coin(id = 5, x = 39.3f * T, y = 9.5f * T) // Optional elevated bait coin above exit approach
    )

    val trollTraps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.YO_YO_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 6.5f * T,
            initialY = 13.0f * T,
            width = 2.5f * T,
            height = 24f,
            targetX = 6.5f * T,
            targetY = 10.6f * T,
            cycleFrames = 112,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.EVASIVE_PLATFORM,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 10.6f * T,
            initialY = 11.5f * T,
            width = 2.5f * T,
            height = 24f,
            triggerMinX = 9.3f * T,
            triggerMaxX = 11.5f * T,
            triggerMinY = 7.5f * T,
            triggerMaxY = 13.8f * T,
            telegraphDurationFrames = 0,
            targetX = 12.4f * T,
            targetY = 9.2f * T,
            moveSpeed = 6.5f,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "SEE YA!"
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.YO_YO_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 19.6f * T,
            initialY = 13.1f * T,
            width = 2.5f * T,
            height = 24f,
            targetX = 19.6f * T,
            targetY = 10.0f * T,
            cycleFrames = 116,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.EVASIVE_PLATFORM,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 28.8f * T,
            initialY = 11.4f * T,
            width = 2.5f * T,
            height = 24f,
            triggerMinX = 27.6f * T,
            triggerMaxX = 29.6f * T,
            triggerMinY = 7.5f * T,
            triggerMaxY = 13.8f * T,
            telegraphDurationFrames = 0,
            targetX = 31.2f * T,
            targetY = 8.5f * T,
            moveSpeed = 6.8f,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "NOPE!"
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.YO_YO_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 34.4f * T,
            initialY = 12.8f * T,
            width = 2.5f * T,
            height = 24f,
            targetX = 34.4f * T,
            targetY = 9.9f * T,
            cycleFrames = 108,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        // Coin Betrayal: collecting optional Coin #5 triggers a quick telegraphed ceiling drop
        TrollTrap(
            id = 6,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 5,
            initialX = 39.1f * T,
            initialY = 4.8f * T,
            width = 54f,
            height = 54f,
            telegraphDurationFrames = 6,
            targetY = 12.5f * T - 54f,
            moveSpeed = 14.5f,
            killsPlayer = true,
            quipPopup = "GREEDY COIN!"
        ),
        // Combo: After Evasive Platform #4 dodges away, the backup stone pops a delayed floor spike (left/right edges safe)
        TrollTrap(
            id = 7,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 4,
            chainDelayFrames = 22,
            initialX = 29.9f * T,
            initialY = 13.2f * T - 28f,
            width = 42f,
            height = 28f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "BACKUP TRAP!"
        ),
        // Opening surprise: launch edge before Yo-Yo Lift #1 collapses on step
        TrollTrap(
            id = 8,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 4.0f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "GONE!"
        ),
        // High Coin #2 above Yo-Yo Lift #1 arms a ceiling drop onto the mid island entry
        TrollTrap(
            id = 9,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 2,
            chainDelayFrames = 16,
            initialX = 15.6f * T,
            initialY = 5.8f * T,
            width = 50f,
            height = 50f,
            telegraphDurationFrames = 0,
            targetX = 15.6f * T,
            targetY = 13f * T - 50f,
            moveSpeed = 14.0f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "LIFT TAX!"
        ),
        // Mid-island Betrayal Switch wakes a delayed floor spike at the forward lip
        TrollTrap(
            id = 10,
            type = TrollTrapType.BETRAYAL_SWITCH,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 16.5f * T,
            initialY = 13f * T - 22f,
            width = 44f,
            height = 22f,
            telegraphDurationFrames = 0,
            linkedTrapId = 11,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CLICK!"
        ),
        TrollTrap(
            id = 11,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 10,
            chainDelayFrames = 10,
            initialX = 18.0f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 55,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "ISLAND BITE!"
        ),
        // Optional high Coin #1 drops a keystone ahead at 4.8T rather than crushing the takeoff ledge
        TrollTrap(
            id = 12,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 1,
            chainDelayFrames = 12,
            initialX = 4.8f * T,
            initialY = 5.8f * T,
            width = 48f,
            height = 48f,
            targetX = 4.8f * T,
            targetY = 13f * T - 48f,
            moveSpeed = 13.8f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "EARLY DROP!"
        ),
        // Evasive Platform #1 gliding aside drops a late keystone at the far lip (13.3T) after bounce pad window
        TrollTrap(
            id = 13,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 2,
            chainDelayFrames = 42,
            initialX = 13.3f * T,
            initialY = 5.8f * T,
            width = 48f,
            height = 48f,
            targetX = 13.3f * T,
            targetY = 13.2f * T - 48f,
            moveSpeed = 13.5f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "BACKUP SLAM!"
        ),
        // High Coin #3 above Yo-Yo Lift #2 arms a spike just ahead of the Checkpoint Bell (bell at 25.0T stays clear)
        TrollTrap(
            id = 14,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 3,
            chainDelayFrames = 10,
            initialX = 24.0f * T,
            initialY = 12.5f * T - 28f,
            width = 42f,
            height = 28f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 55,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CHECKPOINT TAX!"
        ),
        // Non-lethal surprise rescue bounce pad on the lower backup stone flings players back up to Evasive Platform #2!
        TrollTrap(
            id = 15,
            type = TrollTrapType.SKY_HIGH_SPRING,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 11.4f * T,
            initialY = 13.2f * T - 22f,
            width = 46f,
            height = 22f,
            triggerMinX = 11.0f * T,
            triggerMaxX = 12.6f * T,
            triggerMinY = 11.4f * T,
            triggerMaxY = 13.6f * T,
            telegraphDurationFrames = 0,
            launchImpulseVy = -14.0f,
            cycleFrames = 100,
            activeDurationFrames = 45,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "BOING! UP AGAIN!"
        ),
        // Telegraphed Rolling Boulder sweeps across the mid island (dodgeable cleanly onto raised stone 16.0..17.3T!)
        TrollTrap(
            id = 16,
            type = TrollTrapType.ROLLING_BOULDER,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 18.6f * T,
            initialY = 13f * T - 46f,
            width = 46f,
            height = 46f,
            triggerMinX = 15.2f * T,
            triggerMaxX = 17.4f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            targetX = 15.0f * T,
            targetY = 13f * T - 46f,
            telegraphDurationFrames = 12,
            moveSpeed = 6.2f,
            activeDurationFrames = 120,
            killsPlayer = true,
            quipPopup = "WATCH THE ROCK!"
        ),
        // Hungry Floor chomps on the tempting lower decoy stone beneath Yo-Yo #2 (Checkpoint Bell stays 100% spawn-safe!)
        TrollTrap(
            id = 17,
            type = TrollTrapType.HUNGRY_FLOOR,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 19.9f * T,
            initialY = 13.8f * T,
            width = 1.6f * T,
            height = T,
            triggerMinX = 19.4f * T,
            triggerMaxX = 21.8f * T,
            triggerMinY = 12.8f * T,
            triggerMaxY = 14.6f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 52,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "GULP!"
        ),
        // Harmless rain-mirage Sun Gate gag right after Checkpoint Bell poofs into sparkles
        TrollTrap(
            id = 18,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 26.2f * T,
            initialY = 9.5f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 25.8f * T,
            triggerMaxX = 27.6f * T,
            triggerMinY = 9.0f * T,
            triggerMaxY = 13.0f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 24,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "RAIN MIRAGE!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 8,
        title = "The Runaway Floor",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 30,
        difficulty = difficulty,
        subtitle = "Evasive Platforms & Yo-Yo Lifts",
        description = "Time vertical yo-yo stone lifts and read when evasive ledges dodge aside with backup landings below.",
        theme = LevelTheme.MONSOON_RUN,
        trollTraps = trollTraps,
        isTrollLevel = true
    )
  }
}
