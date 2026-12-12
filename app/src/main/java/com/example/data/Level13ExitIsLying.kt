package com.example.data

/**
 * World 1 — Level 3 (ch_03): "The Exit Is Lying" — Golden Hour Sandstone Ruins.
 *
 * Central Mechanic: Door-comedy showcase! A readable decoy Fake Exit Door near the beginning
 * (clued by a high coin arc), a sliding sandstone crush wall, a fair mid-level checkpoint,
 * and a hilarious two-hop Relocating Sun Gate that flees upward and then down to the finale.
 */
object Level13ExitIsLying {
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

    // 1. Safe sandstone warm-up & decoy exit arena (Tiles 0..17, Y = 13)
    addRow(0, 17, 13f, TileType.CARVED_STONE)
    // Raised stone step (10..11, Y = 11.5) giving clean jump clearance OVER the decoy Fake Exit Door at Tile 13
    addRow(10, 11, 11.5f, TileType.CARVED_STONE)

    // 2. Crusher corridor (Tiles 19 - 29, Y = 13) after a crisp 1-tile pit gap (Tile 18)
    addRow(19, 29, 13f, TileType.CARVED_STONE)

    // (Tile 30 = pit, Tiles 31 - 32 = DELAYED_CRUMBLE bridge, Tile 33 = pit)

    // 3. First Exit Door Threshold (Tiles 34 - 42, Y = 13)
    addRow(34, 42, 13f, TileType.CARVED_STONE)

    // Stepping slab (42.3..43.7, Y = 11.5) up toward Upper Sky Terrace
    tiles.add(
        GameTile(
            id = nextId++,
            x = 42.3f * T,
            y = 11.5f * T,
            width = T * 1.4f,
            height = T * 0.7f,
            type = TileType.CARVED_STONE
        )
    )

    // 4. Upper Sky Terrace (Tiles 44 - 48, Y = 10.0) — hosts Hop #2 of the runaway Sun Gate
    addRow(44, 48, 10.0f, TileType.CARVED_STONE)

    // (Tile 49 = DISAPPEARING_FLOOR drop pad at Y = 11.5 guarding final descent)

    // 5. Final Real Exit Terrace (Tiles 50 - 56, Y = 13)
    addRow(50, 56, 13f, TileType.CARVED_STONE)

    // Real SUN_GATE starts at Tile 39.5 (Y = 10) -> hops to (45.5, 7.0) -> rests at (52.5, 10.0)
    val initialExitX = 39.5f * T
    val initialExitY = 10.0f * T
    tiles.add(
        GameTile(
            id = nextId++,
            x = initialExitX,
            y = initialExitY,
            width = T * 2f,
            height = T * 3f,
            type = TileType.SUN_GATE,
            isSolid = false
        )
    )

    // Fair mid-stage checkpoint after surviving the crusher corridor & crumbling bridge
    tiles.add(
        GameTile(
            id = nextId++,
            x = 35.0f * T,
            y = 12.0f * T,
            width = T,
            height = T,
            type = TileType.CHECKPOINT_BELL,
            isSolid = false
        )
    )

    val coins = listOf(
        Coin(id = 1, x = 5.0f * T, y = 11.0f * T),   // Honest warm-up sandstone jump coin
        Coin(id = 2, x = 14.0f * T, y = 8.8f * T),   // Visual clue arcing over the decoy Fake Exit Door
        Coin(id = 3, x = 42.9f * T, y = 9.8f * T),   // Step reward climbing to Sky Terrace
        Coin(id = 4, x = 49.5f * T, y = 8.8f * T)    // Leap reward dropping toward Final Terrace
    )

    val lag = when (difficulty) {
      DifficultyTier.NORMAL -> 0
      DifficultyTier.HARD -> -1
      DifficultyTier.NIGHTMARE -> -2
    }

    val trollTraps = listOf(
        // Beat 1: Readable Decoy FAKE_EXIT_DOOR at Tile 13 (vault cleanly from step 10..11!)
        TrollTrap(
            id = 1,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 13.0f * T,
            initialY = 10.0f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 12.0f * T,
            triggerMaxX = 15.5f * T,
            triggerMinY = 10.3f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (12 + lag).coerceAtLeast(6),
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "TOO EARLY!"
        ),
        // Beat 2a: Sliding sandstone Moving Crush Wall across Tiles 28 -> 22
        TrollTrap(
            id = 2,
            type = TrollTrapType.MOVING_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 28.0f * T,
            initialY = 13f * T - 80f,
            width = T,
            height = 80f,
            triggerMinX = 22.4f * T,
            triggerMaxX = 25.2f * T,
            triggerMinY = 9.0f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            targetX = 22.0f * T,
            targetY = 13f * T - 80f,
            moveSpeed = if (difficulty == DifficultyTier.NIGHTMARE) 10.4f else 9.2f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "PERSONAL SPACE!"
        ),
        // Beat 2b: Playful telegraphed seam spike halfway down the corridor (Tile 25.8)
        TrollTrap(
            id = 3,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 25.8f * T,
            initialY = 13f * T - 30f,
            width = 48f,
            height = 30f,
            triggerMinX = 24.5f * T,
            triggerMaxX = 27.1f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (12 + lag).coerceAtLeast(12),
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "SURPRISE!"
        ),
        // Beat 3: Delayed Crumble bridge over Gap (Tiles 31 - 32)
        TrollTrap(
            id = 4,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 31f * T,
            initialY = 13f * T,
            width = T * 2f,
            height = T,
            telegraphDurationFrames = (18 + lag).coerceAtLeast(14),
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "KEEP RUNNING!"
        ),
        // Beat 4: Telegraphed Door Guard ceiling drop before the first Sun Gate (Tile 37.4)
        TrollTrap(
            id = 5,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 37.4f * T,
            initialY = 6.0f * T,
            width = 50f,
            height = 50f,
            triggerMinX = 36.4f * T,
            triggerMaxX = 38.6f * T,
            triggerMinY = 6.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            targetY = 13f * T - 50f,
            moveSpeed = 13.5f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "DOOR GUARD!"
        ),
        // Beat 5a: Runaway Exit Hop #1 — leaps upward onto Upper Sky Terrace!
        TrollTrap(
            id = 6,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = initialExitX,
            initialY = initialExitY,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 38.4f * T,
            triggerMaxX = 41.8f * T,
            triggerMinY = 8.0f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            linkedDoorTargetX = 45.5f * T,
            linkedDoorTargetY = 7.0f * T,
            killsPlayer = false,
            quipPopup = "UP HERE!"
        ),
        // Beat 5b: Runaway Exit Hop #2 — leaps again from Upper Terrace down to Final Terrace!
        TrollTrap(
            id = 7,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 45.5f * T,
            initialY = 7.0f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 44.6f * T,
            triggerMaxX = 48.0f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 10.5f * T,
            telegraphDurationFrames = 0,
            linkedDoorTargetX = 52.5f * T,
            linkedDoorTargetY = 10.0f * T,
            killsPlayer = false,
            quipPopup = "PSYCH! LAST TIME!"
        ),
        // Beat 5c: Vanishing stepping block between Sky Terrace and Final Terrace
        TrollTrap(
            id = 8,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 49f * T,
            initialY = 11.5f * T,
            width = T,
            height = T * 0.7f,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "MIND THE DROP!"
        ),
        // Beat 5d: Fair, readable final tease spike right before the resting Sun Gate (Tile 51.2)
        TrollTrap(
            id = 9,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 51.2f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            triggerMinX = 50.0f * T,
            triggerMaxX = 52.2f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (14 + lag).coerceAtLeast(12),
            activeDurationFrames = 70,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "ONE LAST HOP!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 3,
        title = "The Exit Is Lying",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = initialExitX,
        exitY = initialExitY,
        parTimeSeconds = 24,
        difficulty = difficulty,
        subtitle = "So Close Yet So Far",
        description = "Watch out for a decoy Sun Gate, a sliding sandstone wall, and an exit that hops twice before surrendering.",
        theme = LevelTheme.RUINS_OF_LOST_KING,
        trollTraps = trollTraps,
        isTrollLevel = true
    )
  }
}
