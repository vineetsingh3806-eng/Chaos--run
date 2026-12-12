package com.example.data

/**
 * Challenge 07: "Tilted Trouble"
 *
 * Central Mechanics: TILTING_PLANK (weight-balanced seesaw bridges)
 * & TRAILING_SPIKE (bounded speed pursuit spike with genuine safe overhead escape ledges).
 */
object Challenge07TiltedTrouble {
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

    // 1. Opening launchpad (0..4, Y=13) + disappearing edge (5) -> Pit (6..9) bridged by Tilting Plank #1
    addRow(0, 4, 13f, TileType.CARVED_STONE)

    // 2. Chase terrace #1 (10..18, Y=13) with genuine safe raised perch (13.5..15.5, Y=11.3) & false-wall cavern tease (17.8, Y=11..12)
    addRow(10, 18, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId++, x = 13.5f * T, y = 11.3f * T, width = 2.0f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    tiles.add(GameTile(id = nextId++, x = 17.8f * T, y = 11.0f * T, width = T, height = 2f * T, type = TileType.FALSE_PATH_WALL, isSolid = false))

    // Pit (19..22) bridged by Tilting Plank #2, with a tempting lower decoy slab beneath for Hungry Floor #17
    tiles.add(GameTile(id = nextId++, x = 20.1f * T, y = 13.8f * T, width = 1.6f * T, height = 0.8f * T, type = TileType.CARVED_STONE))

    // 3. Checkpoint sanctuary (23..28, Y=13)
    addRow(23, 28, 13f, TileType.CARVED_STONE)
    tiles.add(
        GameTile(
            id = nextId++,
            x = 24.5f * T,
            y = 12f * T,
            width = T,
            height = T,
            type = TileType.CHECKPOINT_BELL,
            isSolid = false
        )
    )

    // 4. Pursuit runway #2 (29..40, Y=13) with safe overhead alcove (33.0..35.2, Y=11.2)
    addRow(29, 40, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId++, x = 33.0f * T, y = 11.2f * T, width = 2.2f * T, height = 0.6f * T, type = TileType.CARVED_STONE))

    // Pit (41..44) bridged by Tilting Plank #3

    // 5. Exit sanctum (45..53, Y=13)
    addRow(45, 53, 13f, TileType.CARVED_STONE)
    val exitX = 47.6f * T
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
        Coin(id = 1, x = 3.3f * T, y = 10.6f * T), // Optional high opening coin
        Coin(id = 2, x = 14.0f * T, y = 7.6f * T), // Optional Double-Jump coin above safe perch
        Coin(id = 3, x = 20.9f * T, y = 10.5f * T),
        Coin(id = 4, x = 34.1f * T, y = 9.5f * T),
        Coin(id = 5, x = 46.0f * T, y = 9.4f * T)  // Optional high coin before exit gate
    )

    val trollTraps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.TILTING_PLANK,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 6.0f * T,
            initialY = 12.8f * T,
            width = 3.6f * T,
            height = 18f,
            maxTiltDegrees = 20f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.TRAILING_SPIKE,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 10.2f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            triggerMinX = 11.4f * T,
            triggerMaxX = 13.8f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 6,
            targetX = 17.5f * T,
            targetY = 13f * T - 30f,
            moveSpeed = 5.2f,
            activeDurationFrames = 240,
            killsPlayer = true,
            quipPopup = "RIGHT BEHIND YOU!"
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.TILTING_PLANK,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 19.0f * T,
            initialY = 12.6f * T,
            width = 3.8f * T,
            height = 18f,
            maxTiltDegrees = 22f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.TRAILING_SPIKE,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 29.2f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            triggerMinX = 30.4f * T,
            triggerMaxX = 33.0f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 6,
            targetX = 38.6f * T,
            targetY = 13f * T - 30f,
            moveSpeed = 5.4f,
            activeDurationFrames = 260,
            killsPlayer = true,
            quipPopup = "RUN FASTER!"
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.TILTING_PLANK,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 41.0f * T,
            initialY = 12.5f * T,
            width = 3.5f * T,
            height = 18f,
            maxTiltDegrees = 20f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        // Combo: Trailing Spike #4 pursuit wakes a ceiling keystone ahead on the runway (33..35.2T alcove stays safe!)
        TrollTrap(
            id = 6,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 4,
            chainDelayFrames = 24,
            initialX = 36.4f * T,
            initialY = 6.5f * T,
            width = 50f,
            height = 52f,
            telegraphDurationFrames = 0,
            targetX = 36.4f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 13.5f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CUT OFF!"
        ),
        // Relocating Sun Gate finale: hops smoothly onto 51.0T
        TrollTrap(
            id = 7,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = exitX,
            initialY = exitY,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 46.6f * T,
            triggerMaxX = 49.6f * T,
            triggerMinY = 8.0f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            linkedDoorTargetX = 51.0f * T,
            linkedDoorTargetY = exitY,
            killsPlayer = false,
            quipPopup = "TILTED GATE!"
        ),
        // Opening launch edge drops cleanly before Plank #1
        TrollTrap(
            id = 8,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 5.0f * T,
            initialY = 13f * T,
            width = T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "SLIPPED!"
        ),
        // Greedy optional Coin #2 perch reward arms a delayed lower floor spike ahead at 16.0T
        TrollTrap(
            id = 9,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 2,
            chainDelayFrames = 12,
            initialX = 16.0f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "PERCH TRAP!"
        ),
        // High optional Coin #5 jump bait drops a ceiling keystone along the exit lane
        TrollTrap(
            id = 10,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 5,
            chainDelayFrames = 6,
            initialX = 48.6f * T,
            initialY = 5.6f * T,
            width = 50f,
            height = 50f,
            telegraphDurationFrames = 0,
            targetX = 48.6f * T,
            targetY = 13f * T - 50f,
            moveSpeed = 14.5f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "GATE CRUSHER!"
        ),
        // Optional Coin #1 triggers a delayed floor spike ahead at 4.6T (jumping early clears both cleanly)
        TrollTrap(
            id = 11,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 1,
            chainDelayFrames = 10,
            initialX = 4.5f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 60,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "GREEDY START!"
        ),
        // Mid-jump ambush above Tilting Plank #2 when vaulting toward Coin #3
        TrollTrap(
            id = 12,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_JUMP_ABOVE,
            initialX = 20.1f * T,
            initialY = 5.4f * T,
            width = 48f,
            height = 48f,
            triggerMinX = 19.6f * T,
            triggerMaxX = 22.0f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 12.2f * T,
            targetX = 20.1f * T,
            targetY = 12.6f * T - 48f,
            moveSpeed = 13.5f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "AIR AMBUSH!"
        ),
        // Hidden Betrayal Switch past Checkpoint Bell silently arms a delayed runway spike
        TrollTrap(
            id = 13,
            type = TrollTrapType.BETRAYAL_SWITCH,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 26.5f * T,
            initialY = 13f * T - 22f,
            width = 44f,
            height = 22f,
            telegraphDurationFrames = 0,
            linkedTrapId = 14,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "HARMLESS CLICK?"
        ),
        TrollTrap(
            id = 14,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 13,
            chainDelayFrames = 38,
            initialX = 30.0f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 60,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "LATE BITE!"
        ),
        // Rolling Boulder joins the Trailing Spike chase along Runway #2 (dodgeable via overhead alcove 33..35.2T!)
        TrollTrap(
            id = 15,
            type = TrollTrapType.ROLLING_BOULDER,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 4,
            chainDelayFrames = 16,
            initialX = 39.2f * T,
            initialY = 13f * T - 48f,
            width = 48f,
            height = 48f,
            targetX = 30.0f * T,
            targetY = 13f * T - 48f,
            telegraphDurationFrames = 10,
            moveSpeed = 6.8f,
            activeDurationFrames = 150,
            killsPlayer = true,
            quipPopup = "BOULDER CHASE!"
        ),
        // Pancake Press slams down onto the right half of the perch ONLY if player Double-Jumps for optional Coin #2
        TrollTrap(
            id = 16,
            type = TrollTrapType.PANCAKE_PRESS,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 2,
            chainDelayFrames = 18,
            initialX = 14.7f * T,
            initialY = 5.4f * T,
            width = 54f,
            height = 54f,
            targetX = 14.7f * T,
            targetY = 11.3f * T - 54f,
            telegraphDurationFrames = 0,
            moveSpeed = 13.5f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "PANCAKED!"
        ),
        // Hungry Floor guards the tempting lower decoy slab beneath Tilting Plank #2 (upper seesaw stays clean!)
        TrollTrap(
            id = 17,
            type = TrollTrapType.HUNGRY_FLOOR,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 20.1f * T,
            initialY = 13.8f * T,
            width = 1.6f * T,
            height = T,
            triggerMinX = 19.6f * T,
            triggerMaxX = 22.0f * T,
            triggerMinY = 13.2f * T,
            triggerMaxY = 14.6f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 52,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CHOMP!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 7,
        title = "Tilted Trouble",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 30,
        difficulty = difficulty,
        subtitle = "Seesaw Planks & Trailing Spikes",
        description = "Shift your weight across responsive seesaw planks and climb overhead ledges to shake off trailing spikes.",
        theme = LevelTheme.HOLLOW_OF_ECHOES,
        trollTraps = trollTraps,
        isTrollLevel = true
    )
  }
}
