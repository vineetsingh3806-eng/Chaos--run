package com.example.data

/**
 * Phase 6 — Very Difficult Tier Challenges (ch_17 to ch_20).
 *
 * - ch_17: Clockwork Ambush (Conveyor + Pincer Walls + Chained Spike + Vertical Beam)
 * - ch_18: Skyward Mirage (Launch Pads + Evasive Platforms + Ember Basin + Fleeing Sun Gate)
 * - ch_19: Curse of the Totem (Mirror Curse Totems + Conveyors + Staggered Rune Beams)
 * - ch_20: Domino Cavern (Cascading ON_COIN_COLLECTED / ON_TRAP_ACTIVATED Domino Chains)
 */
object VeryDifficultChallenges17To20 {
  private const val T = World1Levels.TILE_SIZE

  private fun addRow(
      tiles: MutableList<GameTile>,
      nextId: () -> Int,
      startTileX: Int,
      endTileX: Int,
      tileY: Float,
      type: TileType
  ) {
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

  private fun addCheckpoint(tiles: MutableList<GameTile>, nextId: () -> Int, tileX: Float, floorTileY: Float = 13f) {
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

  private fun addSunGate(tiles: MutableList<GameTile>, nextId: () -> Int, exitX: Float, exitY: Float) {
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

  /**
   * ch_17: "Clockwork Ambush"
   * Mechanics: Reversing conveyor feeding Pincer Chamber + Vertical Rune Beam + Stalker Sprint & Clockwork Catwalk.
   */
  fun buildChallenge17(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    addRow(tiles, nextId, 0, 5, 13f, TileType.CARVED_STONE)
    // Conveyor 6..10 feeds stone Pincer Chamber 11..20 (+ optional upper Pincer Overpass 13.4..15.0, Y=10.2) -> disappearing seam 21..22 -> 23
    addRow(tiles, nextId, 11, 20, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId(), x = 13.4f * T, y = 10.2f * T, width = 1.6f * T, height = 0.5f * T, type = TileType.CARVED_STONE))
    addRow(tiles, nextId, 23, 23, 13f, TileType.CARVED_STONE)
    // Checkpoint Sanctuary 25..29 (hop 23->25)
    addRow(tiles, nextId, 25, 29, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 27.0f)
    // Conveyor 30..34 -> Clockwork Vertical Beam + Rebound Saw + Stalker Sprint 35..51 (+ Clockwork Catwalk 43.8..45.8, Y=10.5)
    addRow(tiles, nextId, 35, 51, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId(), x = 43.8f * T, y = 10.5f * T, width = 2.0f * T, height = 0.5f * T, type = TileType.CARVED_STONE))

    val exitX = 48.5f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 8.5f * T, y = 11.4f * T),
        Coin(id = 2, x = 14.2f * T, y = 8.8f * T),   // Optional Pincer Overpass reward cleanly above Pincer jaws
        Coin(id = 3, x = 32.5f * T, y = 11.2f * T),
        Coin(id = 4, x = 38.8f * T, y = 11.2f * T),
        Coin(id = 5, x = 44.8f * T, y = 9.0f * T)    // Optional Clockwork Catwalk reward cleanly above Stalker path
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.REVERSE_CONVEYOR_BELT,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 6f * T,
            initialY = 13f * T,
            width = 5f * T,
            height = T,
            cycleFrames = 96,
            gustFlipIntervalFrames = 96,
            gustForceX = 2.5f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.PINCER_WALLS,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 12.5f * T,
            initialY = 13f * T - 86f,
            width = 3.4f * T,
            height = 86f,
            triggerMinX = 11.8f * T,
            triggerMaxX = 15.8f * T,
            triggerMinY = 10.6f * T,
            triggerMaxY = 13.5f * T,
            minSafeGapWidth = 56f,
            telegraphDurationFrames = 8,
            moveSpeed = 5.8f,
            cycleFrames = 92,
            killsPlayer = true,
            quipPopup = "CENTER SAFE!"
        ),
        // Combo: Pincer Chamber #1 triggers a chained floor spike past the exit
        TrollTrap(
            id = 3,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 2,
            chainDelayFrames = 30,
            initialX = 17.5f * T,
            initialY = 13f * T - 30f,
            width = 48f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "AFTERSHOCK!"
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.REVERSE_CONVEYOR_BELT,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 30f * T,
            initialY = 13f * T,
            width = 5f * T,
            height = T,
            cycleFrames = 96,
            phaseOffsetFrames = 40,
            gustFlipIntervalFrames = 96,
            gustForceX = -2.6f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.REVERSING_HAZARD,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 36.6f * T,
            initialY = 13f * T - 38f,
            width = 38f,
            height = 38f,
            triggerMinX = 35.6f * T,
            triggerMaxX = 38.4f * T,
            targetX = 39.6f * T,
            targetY = 13f * T - 38f,
            moveSpeed = 5.4f,
            telegraphDurationFrames = 0,
            cycleFrames = 130,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "REBOUND SAW!"
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.STALKER_CRUSH_WALL,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 40.0f * T,
            initialY = 13f * T - 86f,
            width = T,
            height = 86f,
            triggerMinX = 41.8f * T,
            triggerMaxX = 44.0f * T,
            targetX = 46.8f * T,
            targetY = 13f * T - 86f,
            moveSpeed = 5.4f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 200,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "OUTRUN IT!"
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 21.1f * T,
            initialY = 13f * T,
            width = 1.8f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "MIND THE GAP!"
        ),
        // Optional Catwalk Coin #5 springs a delayed exit guard block cleanly ahead of Sun Gate
        TrollTrap(
            id = 8,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 5,
            chainDelayFrames = 8,
            initialX = 46.8f * T,
            initialY = 6.0f * T,
            width = 48f,
            height = 50f,
            targetX = 46.8f * T,
            targetY = 13f * T - 50f,
            moveSpeed = 14.0f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CLOCKWORK DROP!"
        ),
        // Vertical rhythmic Clockwork Rune Beam past Belt #2 requiring timing observation before Rebound Saw
        TrollTrap(
            id = 9,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 35.2f * T,
            initialY = 10.4f * T,
            width = 24f,
            height = 2.6f * T,
            telegraphDurationFrames = 14,
            activeDurationFrames = 32,
            cycleFrames = 104,
            killsPlayer = true,
            quipPopup = "CLOCKWORK BEAM!"
        ),
        // Harmless gear illusion before Disappearing Floor #7 rewards keen observation
        TrollTrap(
            id = 10,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 18.8f * T,
            initialY = 10.0f * T,
            width = 2f * T,
            height = 3f * T,
            triggerMinX = 18.3f * T,
            triggerMaxX = 20.4f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 24,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "WRONG COG!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 17,
        title = "Clockwork Ambush",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 34,
        difficulty = difficulty,
        subtitle = "Belts, Pincers & Clockwork Beams",
        description = "Time belt transfers through pincer jaws and vertical rune beams, then sprint below or perch atop the stalker finale.",
        theme = LevelTheme.RUINS_OF_LOST_KING,
        trollTraps = traps,
        isTrollLevel = true
    )
  }

  /**
   * ch_18: "Skyward Mirage"
   * Mechanics: LAUNCH_BETRAYAL_PAD + EVASIVE_PLATFORM + RISING_EMBER_SURGE + FLEEING_SUN_GATE + Overpass.
   */
  fun buildChallenge18(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    addRow(tiles, nextId, 0, 6, 13f, TileType.CARVED_STONE)
    // High sky islands over Ember Basin #1 (tiles 7..17, sunken floor Y=14.4)
    addRow(tiles, nextId, 7, 17, 14.4f, TileType.SOLID_EARTH)
    tiles.add(GameTile(id = nextId(), x = 7.8f * T, y = 9.8f * T, width = 3.0f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    // Evasive platform at 12.0..14.4 glides to 14.8..17.2 -> disappearing edge 18..19 -> 20..22
    addRow(tiles, nextId, 20, 22, 13f, TileType.CARVED_STONE)
    // Checkpoint Sanctuary 23..27
    addRow(tiles, nextId, 23, 27, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 25.0f)
    // Yo-yo lift over Ember Basin #2 (28..35) -> Fleeing Gate Finale Deck (36..52) + Overpass above Chase Spike (42.8..44.6, Y=10.4)
    addRow(tiles, nextId, 28, 35, 14.4f, TileType.SOLID_EARTH)
    tiles.add(GameTile(id = nextId(), x = 32.5f * T, y = 9.8f * T, width = 2.2f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    addRow(tiles, nextId, 36, 52, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId(), x = 42.8f * T, y = 10.4f * T, width = 1.8f * T, height = 0.5f * T, type = TileType.CARVED_STONE))

    val exitX = 41.0f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 9.3f * T, y = 8.4f * T),
        Coin(id = 2, x = 14.0f * T, y = 8.6f * T),
        Coin(id = 3, x = 30.2f * T, y = 7.2f * T),  // Intentional Double-Jump greed coin above Yo-Yo #4
        Coin(id = 4, x = 43.7f * T, y = 9.0f * T),  // Sky Terrace Overpass coin cleanly above Chase Spike #8
        Coin(id = 5, x = 49.0f * T, y = 11.4f * T)
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.LAUNCH_BETRAYAL_PAD,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 5.0f * T,
            initialY = 13f * T - 22f,
            width = 48f,
            height = 22f,
            launchImpulseVy = -16.6f,
            telegraphDurationFrames = 12,
            activeDurationFrames = 70,
            cycleFrames = 100,
            maxActivations = 3,
            killsPlayer = true,
            quipPopup = "SKY BOUND!"
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.RISING_EMBER_SURGE,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 7.2f * T,
            initialY = 13.6f * T,
            width = 9.6f * T,
            height = 0.8f * T,
            triggerMinX = 7.2f * T,
            triggerMaxX = 16.5f * T,
            triggerMinY = 6.0f * T,
            triggerMaxY = 14.8f * T,
            targetY = 11.2f * T,
            telegraphDurationFrames = 9,
            moveSpeed = 4.7f,
            effectDurationFrames = 46,
            cycleFrames = 108,
            killsPlayer = true
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.EVASIVE_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 12.0f * T,
            initialY = 10.2f * T,
            width = 2.4f * T,
            height = 24f,
            targetX = 14.8f * T,
            targetY = 10.2f * T,
            moveSpeed = 6.6f,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "SLIPPED SIDEWAYS!"
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.YO_YO_PLATFORM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 29.0f * T,
            initialY = 12.2f * T,
            width = 2.4f * T,
            height = 24f,
            targetX = 29.0f * T,
            targetY = 9.2f * T,
            cycleFrames = 104,
            killsPlayer = false
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.RISING_EMBER_SURGE,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 3,
            initialX = 28.2f * T,
            initialY = 13.6f * T,
            width = 6.6f * T,
            height = 0.8f * T,
            targetY = 11.0f * T,
            telegraphDurationFrames = 0,
            moveSpeed = 4.9f,
            effectDurationFrames = 46,
            cycleFrames = 106,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "COIN IGNITION!"
        ),
        // Fleeing Sun Gate hops twice: 41.0 -> 45.5 -> 49.0
        TrollTrap(
            id = 6,
            type = TrollTrapType.FLEEING_SUN_GATE,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = exitX,
            initialY = exitY,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 39.6f * T,
            triggerMaxX = 43.2f * T,
            triggerMinY = 9.0f * T,
            triggerMaxY = 13.5f * T,
            targetX = 45.5f * T,
            targetY = exitY,
            secondaryX = 49.0f * T,
            secondaryY = exitY,
            maxActivations = 2,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "TOO SLOW!"
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 18.0f * T,
            initialY = 13f * T,
            width = 1.8f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DROP IN!"
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 6,
            chainDelayFrames = 14,
            initialX = 43.2f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CHASE TRAP!"
        ),
        // Harmless mirage teaser right before the Fleeing Sun Gate terrace
        TrollTrap(
            id = 9,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 37.2f * T,
            initialY = 10.0f * T,
            width = T * 2f,
            height = T * 3f,
            triggerMinX = 36.7f * T,
            triggerMaxX = 38.8f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 22,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "WAIT FOR IT..."
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 18,
        title = "Skyward Mirage",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 34,
        difficulty = difficulty,
        subtitle = "Aerial Springs & Fleeing Gates",
        description = "Chain spring launches and sliding sky tiles over surging embers, then vault the terrace overpass to catch the fleeing Sun Gate.",
        theme = LevelTheme.MONSOON_RUN,
        trollTraps = traps,
        isTrollLevel = true
    )
  }

  /**
   * ch_19: "Curse of the Totem"
   * Mechanics: MIRROR_CURSE_TOTEM + REVERSE_CONVEYOR_BELT + Dual-Lane TELEGRAPHED_RUNE_BEAM + FAKE_SAFE_PLATFORM.
   */
  fun buildChallenge19(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    addRow(tiles, nextId, 0, 8, 13f, TileType.CARVED_STONE)
    // Conveyor belt 9..15 -> Stone safe staging 16..19 -> Disappearing edge 20..21 -> 22
    addRow(tiles, nextId, 16, 19, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 22, 22, 13f, TileType.CARVED_STONE)
    // Checkpoint Sanctuary 24..28 (1-tile gap 22->24)
    addRow(tiles, nextId, 24, 28, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 26.0f)
    // Dual-Lane Beam + Mirror Totem Terrace 29..41 + Upper Precision Bridge (34.8..39.4, Y=10.3) + Fake Safe gap 42.5..44.5 + Deck 46..52
    addRow(tiles, nextId, 29, 41, 13f, TileType.CARVED_STONE)
    tiles.add(GameTile(id = nextId(), x = 34.8f * T, y = 10.3f * T, width = 4.6f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    addRow(tiles, nextId, 46, 52, 13f, TileType.CARVED_STONE)

    val exitX = 49.0f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 3.8f * T, y = 10.4f * T),
        Coin(id = 2, x = 12.0f * T, y = 11.2f * T),
        Coin(id = 3, x = 36.0f * T, y = 8.9f * T),   // Upper Precision Bridge coin (staggered with high beam #9)
        Coin(id = 4, x = 43.5f * T, y = 9.2f * T),   // Risk coin floating squarely over deadly Fake Safe #6
        Coin(id = 5, x = 47.6f * T, y = 8.6f * T)    // Optional Double-Jump coin before threshold guard #10
    )

    val traps = listOf(
        TrollTrap(
            id = 1,
            type = TrollTrapType.MIRROR_CURSE_TOTEM,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 4.8f * T,
            initialY = 13f * T - 64f,
            width = 40f,
            height = 64f,
            triggerMinX = 4.0f * T,
            triggerMaxX = 6.4f * T,
            telegraphDurationFrames = 0,
            effectDurationFrames = 130,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "CONTROLS INVERTED!"
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.REVERSE_CONVEYOR_BELT,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 9f * T,
            initialY = 13f * T,
            width = 7f * T,
            height = T,
            cycleFrames = 98,
            gustFlipIntervalFrames = 98,
            gustForceX = -2.5f,
            telegraphDurationFrames = 0,
            killsPlayer = false
        ),
        // Ground-bounded ceiling slam at 18.2T so leaping clean over 18.2T skips it fairly
        TrollTrap(
            id = 3,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 18.2f * T,
            initialY = 6.2f * T,
            width = 52f,
            height = 52f,
            triggerMinX = 17.9f * T,
            triggerMaxX = 19.6f * T,
            triggerMinY = 11.6f * T,
            triggerMaxY = 13.5f * T,
            targetX = 18.2f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 14.0f,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "SKY DROP!"
        ),
        TrollTrap(
            id = 4,
            type = TrollTrapType.MIRROR_CURSE_TOTEM,
            triggerType = TrapTriggerType.ON_PROXIMITY_X,
            initialX = 30.5f * T,
            initialY = 13f * T - 64f,
            width = 40f,
            height = 64f,
            triggerMinX = 29.5f * T,
            triggerMaxX = 32.5f * T,
            telegraphDurationFrames = 0,
            effectDurationFrames = 125,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "MIRRORED AGAIN!"
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 33.5f * T,
            initialY = 13f * T - 26f,
            width = 6.5f * T,
            height = 24f,
            telegraphDurationFrames = 9,
            activeDurationFrames = 34,
            cycleFrames = 102,
            killsPlayer = true,
            quipPopup = "LOW BEAM!"
        ),
        // Bridge 42.5..44.5: Deadly spiked bridge — leap cleanly across via arc over Coin #4!
        TrollTrap(
            id = 6,
            type = TrollTrapType.FAKE_SAFE_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 42.5f * T,
            initialY = 13f * T,
            width = 2.0f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DON'T LINGER!"
        ),
        TrollTrap(
            id = 7,
            type = TrollTrapType.DISAPPEARING_FLOOR,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 20.1f * T,
            initialY = 13f * T,
            width = 1.8f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "HOLLOW STONE!"
        ),
        TrollTrap(
            id = 8,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 1,
            chainDelayFrames = 6,
            initialX = 7.2f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 55,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "TOTEM TAX!"
        ),
        // Interlocking Upper Precision Beam staggered out-of-phase with Low Beam #5
        TrollTrap(
            id = 9,
            type = TrollTrapType.TELEGRAPHED_RUNE_BEAM,
            triggerType = TrapTriggerType.ON_TIMER_CYCLE,
            initialX = 36.8f * T,
            initialY = 10.3f * T - 26f,
            width = 2.6f * T,
            height = 24f,
            telegraphDurationFrames = 12,
            activeDurationFrames = 30,
            cycleFrames = 112,
            phaseOffsetFrames = 48,
            killsPlayer = true,
            quipPopup = "HIGH BEAM!"
        ),
        // High greed Coin #5 above exit deck springs threshold spike #10 cleanly ahead of Sun Gate
        TrollTrap(
            id = 10,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 5,
            chainDelayFrames = 0,
            initialX = 48.2f * T,
            initialY = 13f * T - 30f,
            width = 44f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "FINAL CURSE!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 19,
        title = "Curse of the Totem",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 35,
        difficulty = difficulty,
        subtitle = "Mirror Curses & Dual-Lane Beams",
        description = "Control mirrored steering across shifting belts, alternate between low and high rune beam lanes, and clear the spiked chasm.",
        theme = LevelTheme.TEMPLE_OF_LAST_LIGHT,
        trollTraps = traps,
        isTrollLevel = true
    )
  }

  /**
   * ch_20: "Domino Cavern"
   * Mechanics: Multi-stage cascading ON_COIN_COLLECTED + ON_TRAP_ACTIVATED Domino Chains A, B, and Finale Chain C + 0-Coin Upper Route.
   */
  fun buildChallenge20(difficulty: DifficultyTier = DifficultyTier.NORMAL): LevelDefinition {
    val tiles = mutableListOf<GameTile>()
    var idSeq = 1
    val nextId = { idSeq++ }

    addRow(tiles, nextId, 0, 12, 13f, TileType.CARVED_STONE)
    // Safe upper arch 8..10, Fake Safe #7 at 11.5..13.5, Landing arch 14..16 (Y=10.2) vs Domino Floor #1 below
    addRow(tiles, nextId, 8, 10, 10.2f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 14, 16, 10.2f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 17, 23, 13f, TileType.CARVED_STONE)
    // Checkpoint Sanctuary 25..29
    addRow(tiles, nextId, 25, 29, 13f, TileType.CARVED_STONE)
    addCheckpoint(tiles, nextId, 27.0f)
    // Domino Hallway #2: Split Bridge -> Surge -> Snap -> Extended Finale Deck (43..53, supports 50.8T relocated gate!)
    addRow(tiles, nextId, 30, 32, 13f, TileType.CARVED_STONE)
    addRow(tiles, nextId, 36, 42, 14.4f, TileType.SOLID_EARTH)
    tiles.add(GameTile(id = nextId(), x = 38.0f * T, y = 10.6f * T, width = 2.4f * T, height = 0.6f * T, type = TileType.CARVED_STONE))
    addRow(tiles, nextId, 43, 53, 13f, TileType.CARVED_STONE)

    val exitX = 48.0f * T
    val exitY = 10f * T
    addSunGate(tiles, nextId, exitX, exitY)

    val coins = listOf(
        Coin(id = 1, x = 9.0f * T, y = 11.6f * T),   // Coin bait starts Domino Chain A (avoidable via upper arch for NO_COINS)
        Coin(id = 2, x = 12.4f * T, y = 6.2f * T),   // Optional high arch Double-Jump coin
        Coin(id = 3, x = 20.5f * T, y = 11.4f * T),
        Coin(id = 4, x = 39.2f * T, y = 9.2f * T),   // Optional ember island coin (skipped when running across island)
        Coin(id = 5, x = 45.5f * T, y = 8.4f * T)    // Optional high exit-deck coin
    )

    val traps = listOf(
        // Domino Chain A: Coin 1 -> Trap 1 (Crumble) -> Trap 2 (Rebound Saw) -> Trap 3 (Ceiling Block)
        TrollTrap(
            id = 1,
            type = TrollTrapType.DELAYED_CRUMBLE,
            triggerType = TrapTriggerType.ON_COIN_COLLECTED,
            triggerCoinId = 1,
            initialX = 13.0f * T,
            initialY = 13f * T,
            width = 3.0f * T,
            height = T,
            telegraphDurationFrames = 14,
            killsPlayer = false,
            linkedTrapId = 2,
            quipPopup = "CHAIN STARTED!"
        ),
        TrollTrap(
            id = 2,
            type = TrollTrapType.REVERSING_HAZARD,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 1,
            chainDelayFrames = 6,
            initialX = 17.2f * T,
            initialY = 13f * T - 38f,
            width = 38f,
            height = 38f,
            targetX = 20.5f * T,
            targetY = 13f * T - 38f,
            moveSpeed = 5.5f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 180,
            killsPlayer = true,
            linkedTrapId = 3,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DOMINO SAW!"
        ),
        TrollTrap(
            id = 3,
            type = TrollTrapType.FALLING_CEILING_BLOCK,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 2,
            chainDelayFrames = 8,
            initialX = 20.5f * T,
            initialY = 6.2f * T,
            width = 52f,
            height = 52f,
            telegraphDurationFrames = 0,
            targetX = 20.5f * T,
            targetY = 13f * T - 52f,
            moveSpeed = 13.8f,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DOMINO DROP!"
        ),
        // Domino Chain B: Split Bridge 32.5..35.9 -> Ember Surge -> Final Snap Spike
        TrollTrap(
            id = 4,
            type = TrollTrapType.SPLIT_BRIDGE,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 32.5f * T,
            initialY = 13f * T,
            width = 3.4f * T,
            height = T,
            telegraphDurationFrames = 12,
            killsPlayer = false,
            linkedTrapId = 5,
            quipPopup = "BRIDGE SPLIT!"
        ),
        TrollTrap(
            id = 5,
            type = TrollTrapType.RISING_EMBER_SURGE,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 4,
            chainDelayFrames = 6,
            initialX = 36.2f * T,
            initialY = 13.6f * T,
            width = 6.4f * T,
            height = 0.8f * T,
            targetY = 11.4f * T,
            telegraphDurationFrames = 0,
            moveSpeed = 4.8f,
            effectDurationFrames = 46,
            cycleFrames = 108,
            killsPlayer = true,
            linkedTrapId = 6,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DOMINO SURGE!"
        ),
        TrollTrap(
            id = 6,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 5,
            chainDelayFrames = 14,
            initialX = 44.5f * T,
            initialY = 13f * T - 30f,
            width = 48f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "FINAL SNAP!"
        ),
        // Upper arch trapdoor (non-lethal crumble) — vault cleanly 10.9T -> 14.0T or react fast
        TrollTrap(
            id = 7,
            type = TrollTrapType.FAKE_SAFE_PLATFORM,
            triggerType = TrapTriggerType.ON_STEP,
            initialX = 11.5f * T,
            initialY = 10.2f * T,
            width = 2.0f * T,
            height = T,
            telegraphDurationFrames = 0,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "UPPER TRAP!"
        ),
        // Harmless comedic mirage door ahead of Checkpoint Sanctuary
        TrollTrap(
            id = 8,
            type = TrollTrapType.FAKE_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = 21.8f * T,
            initialY = 10.0f * T,
            width = 2f * T,
            height = 3f * T,
            triggerMinX = 21.3f * T,
            triggerMaxX = 23.4f * T,
            triggerMinY = 9.5f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            activeDurationFrames = 24,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "WRONG DOMINO!"
        ),
        // Domino Chain C Finale Twist: Approaching Sun Gate (48.0T) relocates it to 50.8T & chains Final Spike #10!
        TrollTrap(
            id = 9,
            type = TrollTrapType.RELOCATING_EXIT_DOOR,
            triggerType = TrapTriggerType.ON_APPROACH_EXIT,
            initialX = exitX,
            initialY = exitY,
            width = 2f * T,
            height = 3f * T,
            triggerMinX = 46.8f * T,
            triggerMaxX = 49.0f * T,
            triggerMinY = 9.0f * T,
            triggerMaxY = 13.5f * T,
            telegraphDurationFrames = 0,
            linkedDoorTargetX = 50.8f * T,
            linkedDoorTargetY = exitY,
            linkedTrapId = 10,
            killsPlayer = false,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "ONE LAST CHAIN!"
        ),
        TrollTrap(
            id = 10,
            type = TrollTrapType.SURPRISE_SPIKE_POP,
            triggerType = TrapTriggerType.ON_TRAP_ACTIVATED,
            triggerSourceTrapId = 9,
            chainDelayFrames = 8,
            initialX = 49.6f * T,
            initialY = 13f * T - 30f,
            width = 40f,
            height = 30f,
            telegraphDurationFrames = 0,
            activeDurationFrames = 65,
            killsPlayer = true,
            behaviorCategory = TrapBehaviorCategory.SURPRISE,
            quipPopup = "DOMINO FINALE!"
        )
    )

    return LevelDefinition(
        worldId = 1,
        levelId = 20,
        title = "Domino Cavern",
        tiles = tiles,
        coins = coins,
        movingPlatforms = emptyList(),
        spawnX = 2f * T,
        spawnY = 11f * T,
        exitX = exitX,
        exitY = exitY,
        parTimeSeconds = 36,
        difficulty = difficulty,
        subtitle = "Cascading Chain Reactions",
        description = "Every bait coin, split bridge, and even the final Sun Gate triggers multi-stage domino chains — master the upper arches or leap the final snap.",
        theme = LevelTheme.HOLLOW_OF_ECHOES,
        trollTraps = traps,
        isTrollLevel = true
    )
  }
}
