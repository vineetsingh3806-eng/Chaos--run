package com.example.data

/**
 * World 1 — Level 5 (ch_05): "Almost There" — Lantern-Lit Dusk Temple.
 *
 * Central Mechanic: Chapter 1 Troll Finale — brings together the best gags from Levels 1–4
 * (vanishing bridge, charging spike, crumbling plank, blink pad, crush wall, fake bell right
 * before the real bell, jump-above ceiling bait, spiked fake safe bridge) into a clean,
 * laugh-out-loud High Sanctum finale!
 */
object Level15AlmostThere {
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

    // 1. Safe temple launchpad (Tiles 0 - 6, Y = 13) -> Vanishing planks (7 - 8) -> Ambush terrace (9 - 14)
    addRow(0, 6, 13f, TileType.CARVED_STONE)
    addRow(9, 14, 13f, TileType.CARVED_STONE)

    // (Tile 15 = pit, Tiles 16 - 17 = DELAYED_CRUMBLE, Tiles 18 - 19 = pit, Tiles 20 - 22.5 = TIMED_BLINK_PLATFORM)

    // 2. Crusher & Fake Bell Terrace (Tiles 23 - 30, Y = 13)
    addRow(23, 30, 13f, TileType.CARVED_STONE)

    // 3. Real Checkpoint & Ceiling Bait Bridge (Tiles 32 - 36, Y = 13) after 1-tile pit (Tile 31)
    addRow(32, 36, 13f, TileType.CARVED_STONE)

    // (Tile 37 = pit, Tiles 38 - 39.8 = Spiked FAKE_SAFE_PLATFORM, Tiles 40.2 - 41.8 = DELAYED_CRUMBLE, Tile 42 = pit)

    // 4. Lower Finale Arena (Tiles 43 - 53, Y = 13) + raised step (43..44, Y = 11.5) to vault Fake Exit Door
    addRow(43, 53, 13f, TileType.CARVED_STONE)
    addRow(43, 44, 11.5f, TileType.CARVED_STONE)

    // Stepping stone (54.5..55.9, Y = 11.2) leading up to the elevated High Sanctum
    tiles.add(
        GameTile(
            id = nextId++,
            x = 54.5f * T,
            y = 11.2f * T,
            width = T * 1.4f,
            height = T * 0.7f,
            type = TileType.CARVED_STONE
        )
    )

    // 5. High Finale Sanctum (Tiles 57 - 58, chained vanishing 59, then 60 - 64, Y = 9.5)
    addRow(57, 58, 9.5f, TileType.CARVED_STONE)
    addRow(60, 64, 9.5f, TileType.CARVED_STONE)

    // Real SUN_GATE starts on Lower Finale Arena (Tile 51.5, Y = 10) before hopping up to 60.5!
    val initialExitX = 51.5f * T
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

    // Real mid-stage checkpoint right across the gap from the fake bell — sweet comedic payoff!
    tiles.add(
        GameTile(
            id = nextId++,
            x = 32.2f * T,
            y = 12.0f * T,
            width = T,
            height = T,
            type = TileType.CHECKPOINT_BELL,
            isSolid = false
        )
    )

    val coins = listOf(
        Coin(id = 1, x = 21.2f * T, y = 9.9f * T),   // Over Timed Blink Platform
        Coin(id = 2, x = 34.6f * T, y = 10.6f * T),  // Bait under ON_JUMP_ABOVE ceiling block
        Coin(id = 3, x = 38.8f * T, y = 10.3f * T),  // High arc over spiked fake safe bridge
        Coin(id = 4, x = 58.6f * T, y = 7.2f * T)    // Celebratory arc over the final temple spike
    )

    val lag = when (difficulty) {
      DifficultyTier.NORMAL -> 0
      DifficultyTier.HARD -> -1
      DifficultyTier.NIGHTMARE -> -2
    }

    val trollTraps = listOf(
        // Beat 1: Vanishing bridge planks at opening (Tiles 7 - 8)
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
            quipPopup = "HOLD ON!"
        ),
        // Beat 2: Telegraphed charging Moving Spike across Ambush Terrace (13.5 -> 9.6)
        TrollTrap(
            id = 2,
            type = TrollTrapType.MOVING_SPIKE,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 13.5f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            triggerMinX = 9.8f * T,
            triggerMaxX = 12.6f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            targetX = 9.6f * T,
            targetY = 13f * T - 30f,
            moveSpeed = if (difficulty == DifficultyTier.NIGHTMARE) 10.5f else 9.5f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "INCOMING!"
        ),
        // Beat 3: Delayed Crumble bridge (Tiles 16 - 17, Y = 12.2)
        TrollTrap(
            id = 3,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 16f * T,
            initialY = 12.2f * T,
            width = T * 2f,
            height = T * 0.8f,
            telegraphDurationFrames = (16 + lag).coerceAtLeast(14),
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "DON'T STOP!"
        ),
        // Beat 4: Timed Blink Platform over mid-gauntlet chasm (20.0..22.5, Y = 12.0)
        TrollTrap(
            id = 4,
            type = TrollTrapType.TIMED_BLINK_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 20.0f * T,
            initialY = 12.0f * T,
            width = T * 2.5f,
            height = 28f,
            cycleFrames = when (difficulty) {
              DifficultyTier.NORMAL -> 126
              DifficultyTier.HARD -> 122
              DifficultyTier.NIGHTMARE -> 120
            },
            phaseOffsetFrames = 0,
            killsPlayer = false
        ),
        // Beat 5a: Moving Crush Wall rushing left across Crusher Terrace (28.5 -> 24.5)
        TrollTrap(
            id = 5,
            type = TrollTrapType.MOVING_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 28.5f * T,
            initialY = 13f * T - 80f,
            width = T,
            height = 80f,
            triggerMinX = 24.8f * T,
            triggerMaxX = 27.6f * T,
            triggerMinY = 9.0f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            targetX = 24.5f * T,
            targetY = 13f * T - 80f,
            moveSpeed = if (difficulty == DifficultyTier.NIGHTMARE) 10.8f else 9.8f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "NO RUSH!"
        ),
        // Beat 5b: Telegraphed Fake Checkpoint Bell at edge of terrace — right before the real bell!
        TrollTrap(
            id = 6,
            type = TrollTrapType.FAKE_CHECKPOINT,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 29.6f * T,
            initialY = 12f * T,
            width = T,
            height = T,
            triggerMinX = 28.8f * T,
            triggerMaxX = 30.8f * T,
            triggerMinY = 11.4f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "NICE TRY!"
        ),
        // Beat 6: Single telegraphed ON_JUMP_ABOVE Ceiling Thwomp over Coin #2 (Tile 34.6)
        TrollTrap(
            id = 7,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_JUMP_ABOVE,
            initialX = 34.0f * T,
            initialY = 5.5f * T,
            width = 54f,
            height = 54f,
            triggerMinX = 33.4f * T,
            triggerMaxX = 35.6f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 13.4f * T,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            targetY = 13f * T - 54f,
            moveSpeed = 14.0f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "GREED CHECK!"
        ),
        // Beat 7a: Spiked Fake Safe Platform (38..39.8, Y = 13)
        TrollTrap(
            id = 8,
            type = TrollTrapType.FAKE_SAFE_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 38f * T,
            initialY = 13f * T,
            width = T * 1.8f,
            height = T,
            telegraphDurationFrames = (12 + lag).coerceAtLeast(12),
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "SPIKED!"
        ),
        // Beat 7b: Delayed Crumble recovery span (40.2..41.8, Y = 13)
        TrollTrap(
            id = 9,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 40.2f * T,
            initialY = 13f * T,
            width = T * 1.6f,
            height = T,
            telegraphDurationFrames = (16 + lag).coerceAtLeast(14),
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "KEEP GOING!"
        ),
        // Beat 8a: FINALE PART A — Readable Fake Exit Door at Tile 46 (vault from Y = 11.5 step!)
        TrollTrap(
            id = 10,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 46.0f * T,
            initialY = 10.0f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 45.0f * T,
            triggerMaxX = 48.5f * T,
            triggerMinY = 10.3f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "ALMOST... FAKE!"
        ),
        // Beat 8b: FINALE PART B — Relocating Sun Gate leaps 51.5T -> High Sanctum 60.5T!
        TrollTrap(
            id = 11,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = initialExitX,
            initialY = initialExitY,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 50.6f * T,
            triggerMaxX = 54.0f * T,
            triggerMinY = 8.0f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            linkedDoorTargetX = 60.5f * T,
            linkedDoorTargetY = 6.5f * T,
            linkedTrapId = 12,
            killsPlayer = false,
            quipPopup = "ONE LAST CLIMB!"
        ),
        // Beat 8c: Chained vanishing step at High Sanctum (Tile 59) drops out when Sun Gate flees up!
        TrollTrap(
            id = 12,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 11,
            chainDelayFrames = 0,
            initialX = 59.0f * T,
            initialY = 9.5f * T,
            width = T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "MIND THE STEP!"
        ),
        // Beat 8d: FINALE PART C — Readable pop-up spike right on the High Sanctum threshold!
        TrollTrap(
            id = 13,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 58.0f * T,
            initialY = 9.5f * T - 30f,
            width = 48f,
            height = 30f,
            triggerMinX = 57.2f * T,
            triggerMaxX = 59.4f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 10.0f * T,
            telegraphDurationFrames = (12 + lag).coerceAtLeast(12),
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "LAST TROLL!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 5,
        title = "Almost There",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = initialExitX,
        exitY = initialExitY,
        parTimeSeconds = 30,
        difficulty = difficulty,
        subtitle = "One Final Troll",
        description = "Every Chapter 1 gag returns in a sharp, fair temple finale — fake bells, fake doors, and one last hop!",
        theme = LevelTheme.TEMPLE_OF_LAST_LIGHT,
        trollTraps = trollTraps,
        isTrollLevel = true
    )
  }
}
