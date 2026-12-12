package com.example.data

/**
 * World 1 — Level 2 (ch_02): "The Fake Safe Path" — Emerald Twilight Hollow.
 *
 * Central Mechanic: The pristine flat lower road is a comedic trap, while the sketchy upper
 * timber planks safely carry you across. Includes a clean coin-bait rolling boulder gag, a
 * REAL mid-level checkpoint bell right before the fork, and a playful runaway Sun Gate.
 */
object Level12FakeSafePath {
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

    // 1. Safe cavern launch (0..6, Y = 13) -> Vanishing planks (7..8) -> perch stone (9) -> gap (10)
    addRow(0, 6, 13f, TileType.CARVED_STONE)
    addRow(9, 9, 13f, TileType.CARVED_STONE)

    // 2. Cavern deck (Tiles 11 - 22, Y = 13) — hosts boulder coin-bait + REAL Checkpoint Bell
    addRow(11, 22, 13f, TileType.CARVED_STONE)

    // 3. The Signature Fork (Tiles 24 - 33):
    //    Upper "sketchy" path: mossy step (24.5..25.8, Y=11) + 2 generous crumbling plank bridges
    tiles.add(
        GameTile(
            id = nextId++,
            x = 24.5f * T,
            y = 11f * T,
            width = T * 1.5f,
            height = T * 0.6f,
            type = TileType.MOSSY_TIMBER
        )
    )

    //    Lower "safe-looking" wide stone deck (27..29 solid + fake safe 24..26 + hungry floor 30..32)
    addRow(27, 29, 13f, TileType.CARVED_STONE)

    // 4. Rejoin clearing (Tiles 34 - 37, Y = 13)
    addRow(34, 37, 13f, TileType.CARVED_STONE)

    // (Tiles 38 - 39 = Disappearing Floor planks)

    // 5. Mid-chasm island (Tiles 40 - 42, Y = 13) -> 1-tile hop gap (43)
    addRow(40, 42, 13f, TileType.CARVED_STONE)

    // 6. Final terrace (44..47) -> Vanishing Pit (48..49) -> Relocated Sun Gate landing (50..54, Y = 13)
    addRow(44, 47, 13f, TileType.CARVED_STONE)
    addRow(50, 54, 13f, TileType.CARVED_STONE)

    val exitX = 46.2f * T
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

    // Real mid-level checkpoint right before the Signature Fork!
    tiles.add(
        GameTile(
            id = nextId++,
            x = 21.0f * T,
            y = 12.0f * T,
            width = T,
            height = T,
            type = TileType.CHECKPOINT_BELL,
            isSolid = false
        )
    )

    val coins = listOf(
        Coin(id = 1, x = 15.5f * T, y = 11.2f * T), // Bait coin that sends a comic rolling boulder
        Coin(id = 2, x = 29.8f * T, y = 8.9f * T),  // High reward along the true upper timber route
        Coin(id = 3, x = 48.5f * T, y = 10.3f * T), // Leap arc over the final vanishing gap
        Coin(id = 4, x = 4.5f * T, y = 11.2f * T)   // Friendly warm-up launch jump coin
    )

    val lag = when (difficulty) {
      DifficultyTier.NORMAL -> 0
      DifficultyTier.HARD -> -1
      DifficultyTier.NIGHTMARE -> -2
    }

    val trollTraps = listOf(
        // Beat 1: Early vanishing bridge right after safe launch (Tiles 7..8)
        TrollTrap(
            id = 1,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 7f * T,
            initialY = 13f * T,
            width = T * 2f,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "TOO TRUSTING!"
        ),
        // Beat 2: Single readable Rolling Boulder triggered by greedy Coin #1 on Cavern Deck
        TrollTrap(
            id = 2,
            type = TrollTrapType.ROLLING_BOULDER,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 1,
            chainDelayFrames = 4,
            initialX = 20.0f * T,
            initialY = 13f * T - 48f,
            width = 48f,
            height = 48f,
            targetX = 11.8f * T,
            targetY = 13f * T - 48f,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            moveSpeed = 7.6f,
            activeDurationFrames = 140,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "BOULDER TAX!"
        ),
        // Beat 3a: Lower "safe" platform #1 — telegraphed spikes sprout on footfall
        TrollTrap(
            id = 4,
            type = TrollTrapType.FAKE_SAFE_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 24f * T,
            initialY = 13f * T,
            width = T * 3f,
            height = T,
            telegraphDurationFrames = (12 + lag).coerceAtLeast(12),
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "NOT SAFE!"
        ),
        // Beat 3b: Patrolling visible Moving Spike on lower middle stone deck (27.0 -> 29.1)
        TrollTrap(
            id = 5,
            type = TrollTrapType.MOVING_SPIKE,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 27.0f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            targetX = 29.1f * T,
            targetY = 13f * T - 30f,
            cycleFrames = when (difficulty) {
              DifficultyTier.NORMAL -> 104
              DifficultyTier.HARD -> 96
              DifficultyTier.NIGHTMARE -> 90
            },
            killsPlayer = true,
            quipPopup = "WATCH STEP!"
        ),
        // Beat 3c: Lower "safe" exit deck is a telegraphed Hungry Floor chomper
        TrollTrap(
            id = 6,
            type = TrollTrapType.HUNGRY_FLOOR,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 30.0f * T,
            initialY = 13f * T,
            width = T * 3f,
            height = T,
            triggerMinX = 29.2f * T,
            triggerMaxX = 33.0f * T,
            triggerMinY = 11.4f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (14 + lag).coerceAtLeast(12),
            activeDurationFrames = 60,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "TOO COMFY!"
        ),
        // Real Path Upper 1: Generous crumbling plank (actually safe if you keep running!)
        TrollTrap(
            id = 7,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 27.2f * T,
            initialY = 10.4f * T,
            width = T * 1.9f,
            height = T * 0.7f,
            telegraphDurationFrames = (20 + lag).coerceAtLeast(14),
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "KEEP MOVING!"
        ),
        // Real Path Upper 2: Second crumbling plank leading cleanly back to rejoin clearing
        TrollTrap(
            id = 8,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 31.0f * T,
            initialY = 10.4f * T,
            width = T * 1.9f,
            height = T * 0.7f,
            telegraphDurationFrames = (18 + lag).coerceAtLeast(14),
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED
        ),
        // Beat 4: Vanishing chasm planks (38..39)
        TrollTrap(
            id = 9,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 38f * T,
            initialY = 13f * T,
            width = T * 2f,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "POOF!"
        ),
        // Beat 5a: Runaway Sun Gate leaps past one final vanishing gap (48..49) onto 51.2T!
        TrollTrap(
            id = 10,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = exitX,
            initialY = exitY,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 45.2f * T,
            triggerMaxX = 48.2f * T,
            triggerMinY = 8.0f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            linkedDoorTargetX = 51.2f * T,
            linkedDoorTargetY = exitY,
            killsPlayer = false,
            quipPopup = "EVEN THE DOOR?!"
        ),
        // Beat 5b: Vanishing planks behind the runaway Sun Gate (48..49)
        TrollTrap(
            id = 11,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 48f * T,
            initialY = 13f * T,
            width = T * 2f,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "ONE MORE PIT!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 2,
        title = "The Fake Safe Path",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 22,
        difficulty = difficulty,
        subtitle = "Trust Nothing You See",
        description = "Smooth flat stone bridges lie, a boulder taxes greedy coins, and the sketchy upper planks hold true.",
        theme = LevelTheme.HOLLOW_OF_ECHOES,
        hasDarknessLantern = false,
        trollTraps = trollTraps,
        isTrollLevel = true
    )
  }
}
