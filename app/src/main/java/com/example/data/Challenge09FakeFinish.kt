package com.example.data

/**
 * Challenge 09: "The Fake Finish"
 *
 * Central Mechanics: Harmless & lethal decoy shrines, EXIT_SLAM_CAGE (vaultable iron cage around
 * finish path that unlocks deterministically without trapping the player) & FLEEING_SUN_GATE
 * (multi-hop runaway exit gate that stops permanently after bounded hops).
 */
object Challenge09FakeFinish {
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

    // 1. Launchpad (0..3) -> Split Bridge (4..5) -> Fake Door Gauntlet (6..13, Y=13) with step stone (7..8.5, Y=11.4)
    addRow(0, 3, 13f, TileType.CARVED_STONE)
    addRow(6, 13, 13f, TileType.CARVED_STONE)
    addRow(7, 8, 11.4f, TileType.CARVED_STONE)

    // 2. Checkpoint Sanctuary (15..23, Y=13) + step-over ledge above Fake Bell (16.1..17.4, Y=11.1)
    addRow(15, 23, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId++, x = 16.1f * T, y = 11.1f * T, width = 1.3f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    tiles.add(
        GameTile(
            id = nextId++,
            x = 20.5f * T,
            y = 12f * T,
            width = T,
            height = T,
            type = TileType.CHECKPOINT_BELL,
            isSolid = false
        )
    )

    // 3. Slam Cage Corridor (24..31, Y=13) with elevated perch outside cage (29.0..30.3, Y=10.8)
    addRow(24, 31, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId++, x = 29.0f * T, y = 10.8f * T, width = 1.3f * T, height = 0.6f * T, type = TileType.CARVED_STONE))

    // 4. Fleeing Sun Gate Plaza (32..35 solid -> 36 disappearing -> 38..47 solid, Y=13)
    addRow(32, 35, 13f, TileType.CARVED_STONE)
    addRow(38, 47, 13f, TileType.CARVED_STONE)

    val initialExitX = 34.0f * T
    val initialExitY = 10f * T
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

    val coins = listOf(
        Coin(id = 1, x = 4.8f * T, y = 9.8f * T),
        Coin(id = 2, x = 10.6f * T, y = 8.6f * T),
        Coin(id = 3, x = 27.0f * T, y = 8.6f * T),
        Coin(id = 4, x = 38.6f * T, y = 11.5f * T),
        Coin(id = 5, x = 42.8f * T, y = 9.1f * T) // Optional Double-Jump coin above Sun Gate chase lane
    )

    val trollTraps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 9.8f * T,
            initialY = 10.0f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 9.0f * T,
            triggerMaxX = 12.2f * T,
            triggerMinY = 10.2f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DECOY GATE!"
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.FAKE_CHECKPOINT,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 16.5f * T,
            initialY = 12.0f * T,
            width = T,
            height = T,
            triggerMinX = 15.8f * T,
            triggerMaxX = 17.8f * T,
            triggerMinY = 11.4f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "NOT THIS BELL!"
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.EXIT_SLAM_CAGE,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 25.4f * T,
            initialY = 10.0f * T,
            width = 2.8f * T,
            height = 3f * T,
            triggerMinX = 24.8f * T,
            triggerMaxX = 28.4f * T,
            triggerMinY = 10.0f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            effectDurationFrames = 55,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CAGED!"
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.FLEEING_SUN_GATE,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = initialExitX,
            initialY = initialExitY,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = initialExitX - 0.8f * T,
            triggerMaxX = initialExitX + 2.4f * T,
            triggerMinY = initialExitY - 0.5f * T,
            triggerMaxY = initialExitY + 3.2f * T,
            telegraphDurationFrames = 6,
            targetX = 39.2f * T,
            targetY = 10.0f * T,
            secondaryX = 44.0f * T,
            secondaryY = 10.0f * T,
            maxActivations = 2,
            killsPlayer = false,
            quipPopup = "OVER HERE!"
        ),
        // Combo: Slam Cage #3 triggers a delayed ceiling drop cleanly beyond the cage exit at 30.8T
        TrollTrap(
            id = 5,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 3,
            chainDelayFrames = 56,
            initialX = 30.8f * T,
            initialY = 6.2f * T,
            width = 50f,
            height = 52f,
            telegraphDurationFrames = 0,
            targetX = 30.8f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 13.5f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "FREEDOM DROP!"
        ),
        // Mid-plaza disappearing floor between Sun Gate initial perch and first hop
        TrollTrap(
            id = 6,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 36.0f * T,
            initialY = 13f * T,
            width = 1.6f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "MIND THE PLAZA!"
        ),
        // Combo: Fleeing Sun Gate #4 wakes an instant pursuit spike mid-chase (well clear of Pancake Press #15)
        TrollTrap(
            id = 7,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 4,
            chainDelayFrames = 18,
            initialX = 40.5f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "EYES DOWN!"
        ),
        // Opening Split Bridge breaks up the long intro sprint
        TrollTrap(
            id = 8,
            type = TrollTrapType.SPLIT_BRIDGE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 4.0f * T,
            initialY = 13f * T,
            width = 2.0f * T,
            height = T,
            telegraphDurationFrames = 12,
            killsPlayer = false,
            quipPopup = "SPLIT START!"
        ),
        // Optional Coin #1 above Split Bridge triggers a delayed spike ahead at 7.9T (safe landing at 6.0..7.5T!)
        TrollTrap(
            id = 9,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 1,
            chainDelayFrames = 16,
            initialX = 7.9f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 55,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DOOR TAX!"
        ),
        // Coin #2 above Fake Exit #1 triggers a delayed ceiling slab ahead at 12.6T
        TrollTrap(
            id = 10,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 2,
            chainDelayFrames = 14,
            initialX = 12.6f * T,
            initialY = 5.8f * T,
            width = 48f,
            height = 48f,
            targetX = 12.6f * T,
            targetY = 13f * T - 48f,
            moveSpeed = 14.0f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "ROOF COLLAPSE!"
        ),
        // Delayed betrayal switch right of Checkpoint Bell arms a reversing saw strictly OUTSIDE Slam Cage #3
        TrollTrap(
            id = 11,
            type = TrollTrapType.BETRAYAL_SWITCH,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 22.2f * T,
            initialY = 13f * T - 22f,
            width = 44f,
            height = 22f,
            telegraphDurationFrames = 0,
            linkedTrapId = 12,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DOOR MECHANISM?"
        ),
        TrollTrap(
            id = 12,
            type = TrollTrapType.REVERSING_HAZARD,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 11,
            chainDelayFrames = 42,
            initialX = 31.4f * T,
            initialY = 13f * T - 38f,
            width = 38f,
            height = 38f,
            targetX = 28.8f * T,
            targetY = 13f * T - 38f,
            moveSpeed = 5.2f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 160,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CAGE AMBUSH!"
        ),
        // Grabbing optional high Coin #5 near the fleeing Sun Gate triggers a reverse Moving Crush Wall from the right
        TrollTrap(
            id = 13,
            type = TrollTrapType.MOVING_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 5,
            chainDelayFrames = 4,
            initialX = 46.6f * T,
            initialY = 13f * T - 76f,
            width = T,
            height = 76f,
            targetX = 42.4f * T,
            targetY = 13f * T - 76f,
            moveSpeed = 6.0f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "EXIT AMBUSH!"
        ),
        // Non-lethal funny spring past Fake Bell bounces players playfully toward the real Checkpoint Bell!
        TrollTrap(
            id = 14,
            type = TrollTrapType.SKY_HIGH_SPRING,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 18.2f * T,
            initialY = 13f * T - 22f,
            width = 44f,
            height = 22f,
            triggerMinX = 17.8f * T,
            triggerMaxX = 19.2f * T,
            triggerMinY = 10.8f * T,
            triggerMaxY = 13.4f * T,
            telegraphDurationFrames = 0,
            launchImpulseVy = -6.8f,
            cycleFrames = 90,
            activeDurationFrames = 45,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "UP YOU GO!"
        ),
        // Pancake Press slams down along the Sun Gate chase lane cleanly past #7
        TrollTrap(
            id = 15,
            type = TrollTrapType.PANCAKE_PRESS,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 4,
            chainDelayFrames = 30,
            initialX = 42.8f * T,
            initialY = 5.4f * T,
            width = 54f,
            height = 54f,
            targetX = 42.8f * T,
            targetY = 13f * T - 54f,
            telegraphDurationFrames = 0,
            moveSpeed = 14.5f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "FLAT FINISH!"
        ),
        // Harmless decoy Sun Gate gag on the first plaza poofs innocently to lull the player before Decoy #1!
        TrollTrap(
            id = 16,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 6.2f * T,
            initialY = 10.0f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 6.0f * T,
            triggerMaxX = 8.4f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 26,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "JUST PAINT!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 9,
        title = "The Fake Finish",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = initialExitX,
        exitY = initialExitY,
        parTimeSeconds = 30,
        difficulty = difficulty,
        subtitle = "Slam Cages & Fleeing Gates",
        description = "Vault slam cages or wait for their release, dodge decoy shrines, and corner the fleeing Sun Gate!",
        theme = LevelTheme.RUINS_OF_LOST_KING,
        trollTraps = trollTraps,
        isTrollLevel = true
    )
  }
}
