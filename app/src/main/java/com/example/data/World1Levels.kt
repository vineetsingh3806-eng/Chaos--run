package com.example.data

data class World1LevelMeta(
    val levelId: Int,
    val title: String,
    val subtitle: String,
    val mechanicTag: String
)

/**
 * World 1 ("The Forest Is Watching") Level Catalog & Factory (Levels 1–5 / ch_01–ch_05).
 */
object World1Levels {
  const val TILE_SIZE = 48f

  val catalog: List<World1LevelMeta> = listOf(
      World1LevelMeta(1, "The Easy Start", "Wait... That Floor Moved?", "Wobbly Planks • Pop Spikes • Runaway Door"),
      World1LevelMeta(2, "The Fake Safe Path", "Trust Nothing You See", "Fake Safe Bridge • Boulder Bait • Upper Detour"),
      World1LevelMeta(3, "The Exit Is Lying", "So Close Yet So Far", "Decoy Exit • Crush Wall • Two-Hop Sun Gate"),
      World1LevelMeta(4, "The Floor Has Plans", "Timing & Betrayal", "Crumble Stairs • Blink Pads • Pancake Bait"),
      World1LevelMeta(5, "Almost There", "One Final Troll", "Fake Bell • Fake Door • High Sanctum Finale")
  )

  private val cachedRelicIds: Map<Int, List<String>> by lazy {
    (1..5).associateWith { id -> createLevel(id).relics.map { it.id } }
  }

  fun relicIdsForLevel(levelId: Int): List<String> = cachedRelicIds[levelId].orEmpty()

  fun createLevel(levelId: Int, difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    return when (levelId) {
      1 -> createLevel1(difficulty)
      2 -> Level12FakeSafePath.build(difficulty)
      3 -> Level13ExitIsLying.build(difficulty)
      4 -> Level14FloorHasPlans.build(difficulty)
      5 -> Level15AlmostThere.build(difficulty)
      else -> createLevel1(difficulty)
    }
  }

  /**
   * Level 1 (ch_01): "The Easy Start" — Sunlit Morning Clearing.
   *
   * Curated slapstick introduction:
   * - Generous safe warm-up runway (Tiles 0–10) with an honest welcome coin.
   * - Single readable comedy beats with breathing room between each gag:
   *   1) Wobbly crumbling plank bridge (Tiles 11–12)
   *   2) Telegraphed seam spike on stone clearing (Tile 18)
   *   3) Classic vanishing bridge gag (Tiles 22–23)
   *   4) Single coin-bait falling ceiling block (Tile 27)
   *   5) Signature runaway Sun Gate (Tile 36 -> 42.5) + vanishing gag pit (38–39) + clean landing!
   */
  fun createLevel1(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var nextId = 1

    fun addPlatform(startTileX: Int, endTileX: Int, tileY: Int, type: TileType) {
      for (tx in startTileX..endTileX) {
        tiles.add(
            GameTile(
                id = nextId++,
                x = tx * TILE_SIZE,
                y = tileY * TILE_SIZE,
                width = TILE_SIZE,
                height = TILE_SIZE,
                type = type
            )
        )
      }
    }

    // 1. Safe warm-up runway (Tiles 0 - 10, Y = 13) — lets first-time players feel run & Double Jump
    addPlatform(0, 10, 13, TileType.MOSSY_TIMBER)

    // (Tiles 11 - 12 = generous DELAYED_CRUMBLE wooden bridge, Tile 13 = open pit gap)

    // 2. Solid stone landing clearing (Tiles 14 - 21, Y = 13) — hosts readable pop-up spike at Tile 18
    addPlatform(14, 21, 13, TileType.CARVED_STONE)

    // (Tiles 22 - 23 = signature DISAPPEARING_FLOOR vanishing bridge!)

    // 3. Sunlit timber clearing (Tiles 24 - 31, Y = 13) — hosts single coin-bait falling ceiling block
    addPlatform(24, 31, 13, TileType.MOSSY_TIMBER)

    // (Tile 32 = crisp 1-tile hop gap)

    // 4. First threshold of exit door (Tiles 33 - 37, Y = 13)
    addPlatform(33, 37, 13, TileType.CARVED_STONE)

    // (Tiles 38 - 39 = cheeky DISAPPEARING_FLOOR gag pit right behind the hopping door!)

    // 5. Clean victory landing platform for the relocated Exit Door (Tiles 40 - 46, Y = 13)
    addPlatform(40, 46, 13, TileType.CARVED_STONE)

    // Exit Door starts invitingly at Tile 36, then hops cheerfully to Tile 42.5
    val initialExitX = 36f * TILE_SIZE
    val initialExitY = 10f * TILE_SIZE
    tiles.add(
        GameTile(
            id = nextId++,
            x = initialExitX,
            y = initialExitY,
            width = TILE_SIZE * 2f,
            height = TILE_SIZE * 3f,
            type = TileType.SUN_GATE,
            isSolid = false
        )
    )

    val coins = listOf(
        Coin(id = 1, x = 5.5f * TILE_SIZE, y = 11.2f * TILE_SIZE),  // Friendly honest warm-up jump coin
        Coin(id = 2, x = 15.5f * TILE_SIZE, y = 11.0f * TILE_SIZE), // Stone clearing jump reward before seam spike
        Coin(id = 3, x = 27.5f * TILE_SIZE, y = 11.4f * TILE_SIZE), // Shiny bait coin under ceiling block
        Coin(id = 4, x = 38.5f * TILE_SIZE, y = 10.4f * TILE_SIZE)  // Victory jump arc over gag pit
    )

    val reactionLag = when (difficulty) {
      DifficultyTier.NORMAL -> 0
      DifficultyTier.HARD -> -1
      DifficultyTier.NIGHTMARE -> -2
    }

    val trollTraps = listOf(
        // Beat 1: Generous wobbling wooden bridge (Tiles 11-12) — playful intro to collapsing floors
        TrollTrap(
            id = 1,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 11f * TILE_SIZE,
            initialY = 13f * TILE_SIZE,
            width = TILE_SIZE * 2f,
            height = TILE_SIZE,
            telegraphDurationFrames = (24 + reactionLag).coerceAtLeast(14),
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "WOBBLY!"
        ),
        // Beat 2: Readable seam spike on the stone clearing (Tile 18)
        TrollTrap(
            id = 3,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 18f * TILE_SIZE,
            initialY = 13f * TILE_SIZE - 32f,
            width = 52f,
            height = 32f,
            triggerMinX = 16.6f * TILE_SIZE,
            triggerMaxX = 19.3f * TILE_SIZE,
            triggerMinY = 9f * TILE_SIZE,
            triggerMaxY = 13.5f * TILE_SIZE,
            telegraphDurationFrames = (14 + reactionLag).coerceAtLeast(12),
            activeDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "WATCH YOUR TOES!"
        ),
        // Beat 3: Classic cartoon vanishing bridge (Tiles 22-23) — poofs right on footfall!
        TrollTrap(
            id = 2,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 22f * TILE_SIZE,
            initialY = 13f * TILE_SIZE,
            width = TILE_SIZE,
            height = TILE_SIZE,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "BYE FLOOR!"
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 23f * TILE_SIZE,
            initialY = 13f * TILE_SIZE,
            width = TILE_SIZE,
            height = TILE_SIZE,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE
        ),
        // Beat 4: Single telegraphed ceiling thwomp over shiny bait Coin #2 (Tile 27)
        TrollTrap(
            id = 4,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 27.0f * TILE_SIZE,
            initialY = 5.5f * TILE_SIZE,
            width = 56f,
            height = 56f,
            triggerMinX = 26.0f * TILE_SIZE,
            triggerMaxX = 28.6f * TILE_SIZE,
            triggerMinY = 8f * TILE_SIZE,
            triggerMaxY = 13.5f * TILE_SIZE,
            telegraphDurationFrames = (12 + reactionLag).coerceAtLeast(8),
            targetY = 13f * TILE_SIZE - 56f,
            moveSpeed = 13.5f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
            quipPopup = "BAITED!"
        ),
        // Beat 5a: Cheeky exit door leaps from Tile 36 to Tile 42.5 on approach!
        TrollTrap(
            id = 7,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = initialExitX,
            initialY = initialExitY,
            width = TILE_SIZE * 2f,
            height = TILE_SIZE * 3f,
            triggerMinX = initialExitX - 48f,
            triggerMaxX = initialExitX + TILE_SIZE * 2.5f,
            triggerMinY = 5f * TILE_SIZE,
            triggerMaxY = 13.5f * TILE_SIZE,
            telegraphDurationFrames = 0,
            linkedDoorTargetX = 42.5f * TILE_SIZE,
            linkedDoorTargetY = initialExitY,
            killsPlayer = false,
            quipPopup = "WAIT FOR ME!"
        ),
        // Beat 5b: Vanishing gag pit right behind the runaway door (Tiles 38-39)
        TrollTrap(
            id = 5,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 38f * TILE_SIZE,
            initialY = 13f * TILE_SIZE,
            width = TILE_SIZE,
            height = TILE_SIZE,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "ONE MORE HOP!"
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 39f * TILE_SIZE,
            initialY = 13f * TILE_SIZE,
            width = TILE_SIZE,
            height = TILE_SIZE,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 1,
        title = "The Easy Start",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2 * TILE_SIZE,
        spawnY = 11 * TILE_SIZE,
        exitX = initialExitX,
        exitY = initialExitY,
        parTimeSeconds = 20,
        difficulty = difficulty,
        subtitle = "Wait... That Floor Moved?",
        description = "A sunny warm-up trail hiding wobbly planks, a cheeky spike, a vanishing bridge, and a runaway door.",
        theme = LevelTheme.WHISPERING_WOODS,
        enableForestSetPieces = false,
        trollTraps = trollTraps,
        isTrollLevel = true
    )
  }
}
