package com.example.data

/**
 * Shared geometry and trap builder utilities for Phase 11 expansion challenges (ch_37..ch_200).
 * Guarantees safe spawn areas, reachable SUN_GATE exits, zero tall vertical spike-gate barriers,
 * and deterministic per-challenge variation across 10 archetypes.
 */
internal object ChaosPackCommon {
  const val T = World1Levels.TILE_SIZE

  class TrapBuilder {
    private var idSeq = 1
    val traps = mutableListOf<TrollTrap>()

    fun nextId(): Int = idSeq++

    fun add(trap: TrollTrap): TrollTrap {
      traps.add(trap)
      return trap
    }
  }

  fun addRow(
      tiles: MutableList<GameTile>,
      nextId: () -> Int,
      startTileX: Int,
      endTileX: Int,
      tileY: Float,
      type: TileType
  ) {
    if (endTileX < startTileX) return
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

  fun addWallBlock(
      tiles: MutableList<GameTile>,
      nextId: () -> Int,
      tileX: Float,
      topTileY: Float,
      tilesTall: Int,
      type: TileType = TileType.CARVED_STONE
  ) {
    for (i in 0 until tilesTall) {
      tiles.add(
          GameTile(
              id = nextId(),
              x = tileX * T,
              y = (topTileY + i) * T,
              width = T,
              height = T,
              type = type
          )
      )
    }
  }

  fun addCheckpoint(
      tiles: MutableList<GameTile>,
      nextId: () -> Int,
      tileX: Float,
      floorTileY: Float = 13f
  ) {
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

  fun addSunGate(
      tiles: MutableList<GameTile>,
      nextId: () -> Int,
      exitX: Float,
      exitY: Float
  ) {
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

  fun addCoin(coins: MutableList<Coin>, id: Int, tileX: Float, tileY: Float) {
    coins.add(Coin(id = id, x = tileX * T, y = tileY * T))
  }

  fun floorTypeFor(theme: LevelTheme): TileType = when (theme) {
    LevelTheme.WHISPERING_WOODS -> TileType.MOSSY_TIMBER
    LevelTheme.HOLLOW_OF_ECHOES -> TileType.CARVED_STONE
    LevelTheme.RUINS_OF_LOST_KING -> TileType.CARVED_STONE
    LevelTheme.MONSOON_RUN -> TileType.SLIPPERY_STONE
    LevelTheme.TEMPLE_OF_LAST_LIGHT -> TileType.CARVED_STONE
  }

  /**
   * Resolves behavior category & telegraph frames so early/mid expansion mixes readable clues
   * with zero-warning surprise ambushes, while nightmare tier (ch_161..ch_200) enforces
   * zero-telegraph & null quips on lethal SURPRISE traps.
   */
  fun surpriseCategory(orderIndex: Int, slot: Int): TrapBehaviorCategory {
    return when {
      orderIndex >= 161 -> TrapBehaviorCategory.SURPRISE
      (orderIndex + slot) % 2 == 0 -> TrapBehaviorCategory.SURPRISE
      else -> TrapBehaviorCategory.TELEGRAPHED
    }
  }

  fun telegraphFor(
      orderIndex: Int,
      category: TrapBehaviorCategory,
      normalTelegraph: Int
  ): Int {
    if (category == TrapBehaviorCategory.SURPRISE) return 0
    return if (orderIndex >= 121) normalTelegraph.coerceAtLeast(14) else normalTelegraph.coerceAtLeast(16)
  }

  fun quipOrNull(orderIndex: Int, category: TrapBehaviorCategory, isLethal: Boolean, text: String): String? {
    if (category == TrapBehaviorCategory.SURPRISE && isLethal) return null
    return text
  }

  fun speedFor(orderIndex: Int, base: Float): Float {
    val tierScale = when {
      orderIndex <= 80 -> 1.0f
      orderIndex <= 120 -> 1.06f
      orderIndex <= 160 -> 1.12f
      else -> 1.18f
    }
    return (base * tierScale).coerceIn(4.6f, 9.8f)
  }

  fun pursuitSpeedFor(orderIndex: Int, base: Float): Float {
    val tierScale = when {
      orderIndex <= 80 -> 0.92f
      orderIndex <= 120 -> 0.98f
      orderIndex <= 160 -> 1.03f
      else -> 1.08f
    }
    return (base * tierScale).coerceIn(3.4f, 4.6f)
  }

  /**
   * Applies deterministic tier-band progression variants across ch_67..ch_200 (stageBand 1..5),
   * giving each 30-challenge act distinct verticality, patrols, pendulums, timed platforms,
   * or coin-bait hazards while keeping ch_37..ch_66 (stageBand 0) pristine and strictly honoring
   * zero-warning SURPRISE rules on ch_161..ch_200.
   */
  fun applyStageBandVariant(
      meta: ExpansionChallengeMeta,
      tiles: MutableList<GameTile>,
      nextTile: () -> Int,
      coins: MutableList<Coin>,
      drums: MutableList<BounceDrum>,
      critters: MutableList<ForestCritter>,
      pendulums: MutableList<SwingingPendulum>,
      tb: TrapBuilder
  ) {
    val idx = meta.orderIndex
    val cycle = (idx - 37).coerceAtLeast(0) / 10
    val stageBand = cycle / 3
    if (stageBand <= 0) return

    val coinId = (coins.maxOfOrNull { it.id } ?: 0) + 1
    when (stageBand) {
      1 -> {
        addRow(tiles, nextTile, 4, 5, 8.3f, TileType.MOSSY_TIMBER)
        addCoin(coins, coinId, 5.0f, 7.0f)
        critters.add(
            ForestCritter(
                id = (critters.maxOfOrNull { it.id } ?: 0) + 1,
                x = 4.6f * T,
                y = 13f * T - 26f,
                baseY = 13f * T - 26f,
                minX = 3.8f * T,
                maxX = 6.3f * T,
                vx = 1.7f,
                behavior = CritterBehavior.PATROL
            )
        )
      }
      2 -> {
        addRow(tiles, nextTile, 4, 6, 8.3f, TileType.CARVED_STONE)
        addCoin(coins, coinId, 5.5f, 7.0f)
        pendulums.add(
            SwingingPendulum(
                id = (pendulums.maxOfOrNull { it.id } ?: 0) + 1,
                anchorX = 5.5f * T,
                anchorY = 4.4f * T,
                length = 3.2f * T,
                maxAngleRad = 0.68f,
                periodFrames = 144,
                bobRadius = 15f
            )
        )
      }
      3 -> {
        addRow(tiles, nextTile, 4, 7, 7.8f, TileType.MOSSY_TIMBER)
        addCoin(coins, coinId, 6.0f, 6.5f)
        drums.add(
            BounceDrum(
                id = (drums.maxOfOrNull { it.id } ?: 0) + 1,
                x = 3.9f * T,
                y = 13f * T - 22f,
                launchVy = -15.4f
            )
        )
        tb.add(
            TrollTrap(
                id = tb.nextId(),
                type = TrollTrapType.TIMED_BLINK_PLATFORM,
                triggerType = TrapTriggerType.ON_TIMER_CYCLE,
                initialX = 8.0f * T,
                initialY = 7.8f * T,
                width = 2.0f * T,
                height = 0.8f * T,
                cycleFrames = 132,
                telegraphDurationFrames = 0,
                behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
                killsPlayer = false
            )
        )
      }
      4 -> {
        addRow(tiles, nextTile, 4, 8, 8.2f, TileType.CARVED_STONE)
        addCoin(coins, coinId, 5.4f, 11.4f)
        val catBait = surpriseCategory(idx, 4)
        tb.add(
            TrollTrap(
                id = tb.nextId(),
                type = TrollTrapType.FALLING_CEILING_BLOCK,
                triggerType = TrapTriggerType.ON_COIN_COLLECTED,
                triggerCoinId = coinId,
                initialX = 5.2f * T,
                initialY = 6.8f * T,
                width = 50f,
                height = 50f,
                targetX = 5.2f * T,
                targetY = 13f * T - 50f,
                moveSpeed = speedFor(idx, 9.2f),
                telegraphDurationFrames = telegraphFor(idx, catBait, 14),
                behaviorCategory = catBait,
                killsPlayer = true,
                quipPopup = quipOrNull(idx, catBait, true, "COIN BAIT!")
            )
        )
      }
      else -> {
        addRow(tiles, nextTile, 4, 9, 7.9f, TileType.CARVED_STONE)
        addCoin(coins, coinId, 5.8f, 4.0f)
        drums.add(
            BounceDrum(
                id = (drums.maxOfOrNull { it.id } ?: 0) + 1,
                x = 3.9f * T,
                y = 13f * T - 22f,
                launchVy = -15.6f
            )
        )
        pendulums.add(
            SwingingPendulum(
                id = (pendulums.maxOfOrNull { it.id } ?: 0) + 1,
                anchorX = 6.8f * T,
                anchorY = 4.2f * T,
                length = 3.1f * T,
                maxAngleRad = 0.72f,
                periodFrames = 136,
                bobRadius = 15f
            )
        )
        tb.add(
            TrollTrap(
                id = tb.nextId(),
                type = TrollTrapType.YO_YO_PLATFORM,
                triggerType = TrapTriggerType.ON_TIMER_CYCLE,
                initialX = 4.8f * T,
                initialY = 7.0f * T,
                width = 2.0f * T,
                height = 0.8f * T,
                targetX = 4.8f * T,
                targetY = 5.2f * T,
                cycleFrames = 116,
                telegraphDurationFrames = 0,
                behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
                killsPlayer = false
            )
        )
      }
    }
  }
}
