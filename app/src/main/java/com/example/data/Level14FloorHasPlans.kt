package com.example.data

/**
 * World 1 — Level 4 (ch_04): "The Floor Has Plans" — Stormy Monsoon Downpour.
 *
 * Central Mechanic: Kinetic floor timing & comedic schedules — ascending crumbling monsoon
 * stairs, alternating phase-shifted blink pads, a patrolling floor blade with pancake coin bait,
 * a comic wall punch glove on the island, and a runaway exit that drops the bridge behind itself.
 */
object Level14FloorHasPlans {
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

    // 1. Safe monsoon stone launch pad (Tiles 0 - 6, Y = 13)
    addRow(0, 6, 13f, TileType.CARVED_STONE)

    // (Tiles 8..20 = Three ascending DELAYED_CRUMBLE monsoon stairs!)

    // 2. Mid breather stone platform (Tiles 22 - 25, Y = 11.5) — hosts REAL Checkpoint Bell
    addRow(22, 25, 11.5f, TileType.CARVED_STONE)

    // (Tiles 27..33.5 = Alternating phase-shifted TIMED_BLINK_PLATFORM pair)
    // (Tile 35 = DISAPPEARING_FLOOR lip right before Stone Patrol Deck)

    // 3. Stone Patrol Deck (Tiles 36 - 44, Y = 12.5)
    addRow(36, 44, 12.5f, TileType.CARVED_STONE)

    // (Tiles 46 - 47 = DISAPPEARING_FLOOR bridge)

    // 4. Bait Coin Stone Island (Tiles 48 - 50, Y = 12.5) + stepping slab (52, Y = 12.5)
    addRow(48, 50, 12.5f, TileType.CARVED_STONE)
    addRow(52, 52, 12.5f, TileType.CARVED_STONE)

    // 5. Final Sanctum Platform (Tiles 54 - 57, chained vanishing 58..59, then 60 - 64, Y = 12.5)
    addRow(54, 57, 12.5f, TileType.CARVED_STONE)
    addRow(60, 64, 12.5f, TileType.CARVED_STONE)

    val exitX = 55.6f * T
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

    // Fair mid-stage checkpoint on the breather stone ledge after ascending crumble stairs
    tiles.add(
        GameTile(
            id = nextId++,
            x = 23.5f * T,
            y = 10.5f * T,
            width = T,
            height = T,
            type = TileType.CHECKPOINT_BELL,
            isSolid = false
        )
    )

    val coins = listOf(
        Coin(id = 1, x = 19.0f * T, y = 8.9f * T),   // Reward atop the 3rd crumbling stair
        Coin(id = 2, x = 30.25f * T, y = 9.8f * T),  // Mid-air coin between alternating blink pads
        Coin(id = 3, x = 40.6f * T, y = 10.0f * T),  // Bait coin triggering a single Pancake Press
        Coin(id = 4, x = 49.2f * T, y = 10.4f * T)   // Bait coin triggering a comic Wall Punch Glove
    )

    val lag = when (difficulty) {
      DifficultyTier.NORMAL -> 0
      DifficultyTier.HARD -> -1
      DifficultyTier.NIGHTMARE -> -2
    }

    val blinkCycle = when (difficulty) {
      DifficultyTier.NORMAL -> 132
      DifficultyTier.HARD -> 124
      DifficultyTier.NIGHTMARE -> 120
    }

    val trollTraps = listOf(
        // Beat 1a: Stair 1 Delayed Crumble (8..10, Y = 13)
        TrollTrap(
            id = 1,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 8f * T,
            initialY = 13f * T,
            width = T * 3f,
            height = T * 0.8f,
            telegraphDurationFrames = (20 + lag).coerceAtLeast(14),
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "DON'T PAUSE!"
        ),
        // Beat 1b: Stair 2 Delayed Crumble (13..15, Y = 11.8)
        TrollTrap(
            id = 2,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 13f * T,
            initialY = 11.8f * T,
            width = T * 3f,
            height = T * 0.8f,
            telegraphDurationFrames = (18 + lag).coerceAtLeast(14),
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "KEEP CLIMBING!"
        ),
        // Beat 1c: Stair 3 Delayed Crumble (18..20, Y = 10.6)
        TrollTrap(
            id = 3,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 18f * T,
            initialY = 10.6f * T,
            width = T * 3f,
            height = T * 0.8f,
            telegraphDurationFrames = (16 + lag).coerceAtLeast(14),
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED
        ),
        // Beat 2a: Blink Pad A (phase 0 — starts solid!)
        TrollTrap(
            id = 4,
            type = TrollTrapType.TIMED_BLINK_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 27.0f * T,
            initialY = 11.5f * T,
            width = T * 2.5f,
            height = 28f,
            cycleFrames = blinkCycle,
            phaseOffsetFrames = 0,
            killsPlayer = false
        ),
        // Beat 2b: Blink Pad B (180-degree phase shift — solid when Pad A ghosts out!)
        TrollTrap(
            id = 5,
            type = TrollTrapType.TIMED_BLINK_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 31.0f * T,
            initialY = 11.5f * T,
            width = T * 2.5f,
            height = 28f,
            cycleFrames = blinkCycle,
            phaseOffsetFrames = blinkCycle / 2,
            killsPlayer = false
        ),
        // Beat 2c: Playful vanishing lip at landing edge (Tile 35)
        TrollTrap(
            id = 6,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 35f * T,
            initialY = 12.5f * T,
            width = T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "KEEP GOING!"
        ),
        // Beat 3a: Oscillating visible Moving Spike patrolling left half of Stone Deck (37.3 -> 38.8)
        TrollTrap(
            id = 7,
            type = TrollTrapType.MOVING_SPIKE,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 37.3f * T,
            initialY = 12.5f * T - 30f,
            width = 44f,
            height = 30f,
            targetX = 38.8f * T,
            targetY = 12.5f * T - 30f,
            cycleFrames = when (difficulty) {
              DifficultyTier.NORMAL -> 102
              DifficultyTier.HARD -> 94
              DifficultyTier.NIGHTMARE -> 90
            },
            killsPlayer = true,
            quipPopup = "WATCH STEP!"
        ),
        // Beat 3b: Single telegraphed Pancake Press triggered by greedy Coin #3 on Patrol Deck
        TrollTrap(
            id = 8,
            type = TrollTrapType.PANCAKE_PRESS,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 3,
            chainDelayFrames = 0,
            initialX = 40.0f * T,
            initialY = 5.4f * T,
            width = 54f,
            height = 54f,
            targetX = 40.0f * T,
            targetY = 12.5f * T - 54f,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            moveSpeed = 13.8f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "PANCAKE PLAN!"
        ),
        // Beat 4a: Vanishing bridge planks before Island (46..47)
        TrollTrap(
            id = 9,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 46f * T,
            initialY = 12.5f * T,
            width = T * 2f,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "SLIPPERY!"
        ),
        // Beat 4b: Single comic Wall Punch Glove triggered by Coin #4 on the island edge
        TrollTrap(
            id = 10,
            type = TrollTrapType.WALL_PUNCH_GLOVE,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 4,
            chainDelayFrames = 4,
            initialX = 50.2f * T,
            initialY = 12.5f * T - 52f,
            width = 44f,
            height = 52f,
            targetX = 48.0f * T,
            targetY = 12.5f * T - 52f,
            telegraphDurationFrames = (10 + lag).coerceAtLeast(6),
            launchImpulseVx = -12.0f,
            launchImpulseVy = -6.0f,
            activeDurationFrames = 45,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "ISLAND PUNCH!"
        ),
        // Beat 5a: Runaway Sun Gate hops 55.6T -> 61.5T and triggers vanishing floor 58..59!
        TrollTrap(
            id = 11,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = exitX,
            initialY = exitY,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 54.6f * T,
            triggerMaxX = 57.6f * T,
            triggerMinY = 8.5f * T,
            triggerMaxY = 13.0f * T,
            telegraphDurationFrames = 0,
            linkedDoorTargetX = 61.5f * T,
            linkedDoorTargetY = exitY,
            linkedTrapId = 12,
            killsPlayer = false,
            quipPopup = "FLOOR'S IDEA!"
        ),
        // Beat 5b: Chained Disappearing Floor at 58..59 drops out when the gate relocates!
        TrollTrap(
            id = 12,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 11,
            chainDelayFrames = 0,
            initialX = 58.0f * T,
            initialY = 12.5f * T,
            width = T * 2f,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "SEE YA FLOOR!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 4,
        title = "The Floor Has Plans",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 25,
        difficulty = difficulty,
        subtitle = "Timing & Betrayal",
        description = "Crumbling monsoon stairs, blinking phase pads, a pancake coin bait, and an exit that drops the bridge.",
        theme = LevelTheme.MONSOON_RUN,
        hasHeavyRain = true,
        trollTraps = trollTraps,
        isTrollLevel = true
    )
  }
}
