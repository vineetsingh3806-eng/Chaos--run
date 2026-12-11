package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioStreamHandle
import com.example.audio.AudioTrackBackend
import com.example.audio.DeathVoicePlayer
import com.example.audio.MusicScreenContext
import com.example.audio.ProceduralAudioEngine
import com.example.audio.SfxCue
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.DifficultyTier
import com.example.data.GameTile
import com.example.data.LevelDefinition
import com.example.data.LevelTheme
import com.example.data.SaveRepository
import com.example.data.TileType
import com.example.data.TrapBehaviorCategory
import com.example.data.TrapTriggerType
import com.example.data.TrollTrap
import com.example.data.TrollTrapState
import com.example.data.TrollTrapType
import com.example.engine.ChaosGameEngine
import com.example.ui.GameStateViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExactDeathVoiceIntegrationTest {

  private lateinit var app: Application

  private class NoOpAudioBackend : AudioTrackBackend {
    override fun createMusicTrack(sampleRate: Int): AudioStreamHandle? = null
    override fun createSfxTrack(sampleRate: Int): AudioStreamHandle = object : AudioStreamHandle {
      override fun play() = Unit
      override fun pause() = Unit
      override fun stop() = Unit
      override fun release() = Unit
      override fun writeBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int) = sizeInShorts
      override fun writeNonBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int) = sizeInShorts
    }
  }

  private class SpyDeathVoicePlayer : DeathVoicePlayer {
    var playCount = 0
    var pauseCount = 0
    var resumeCount = 0
    var stopCount = 0
    var releaseCount = 0
    var isReleased = false
    val playedVolumes = mutableListOf<Float>()

    override fun play(volume: Float): Boolean {
      if (isReleased) return false
      playCount++
      playedVolumes.add(volume)
      return true
    }

    override fun pause() {
      pauseCount++
    }

    override fun resume() {
      resumeCount++
    }

    override fun stop() {
      stopCount++
    }

    override fun release() {
      releaseCount++
      isReleased = true
    }

    override fun isReady(): Boolean = !isReleased
  }

  @Before
  fun setUp() {
    app = ApplicationProvider.getApplicationContext()
    app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)
        .edit()
        .clear()
        .commit()
  }

  private fun buildFlatTestLevel(traps: List<TrollTrap> = emptyList()): LevelDefinition {
    val t = 48f
    val tiles = mutableListOf<GameTile>()
    var id = 1
    for (x in 0..16) {
      tiles.add(
          GameTile(
              id = id++,
              x = x * t,
              y = 13f * t,
              width = t,
              height = t,
              type = TileType.MOSSY_TIMBER
          )
      )
    }
    tiles.add(
        GameTile(
            id = id,
            x = 14f * t,
            y = 10f * t,
            width = 2f * t,
            height = 3f * t,
            type = TileType.SUN_GATE,
            isSolid = false
        )
    )
    return LevelDefinition(
        worldId = 1,
        levelId = 999,
        title = "Death Voice Test",
        theme = LevelTheme.WHISPERING_WOODS,
        difficulty = DifficultyTier.NORMAL,
        tiles = tiles,
        coins = emptyList(),
        movingPlatforms = emptyList(),
        trollTraps = traps,
        spawnX = 2f * t,
        spawnY = 11f * t,
        exitX = 14f * t,
        exitY = 10f * t,
        isTrollLevel = true
    )
  }

  @Test
  fun test01_extractedDeathVoiceAssetExistsAndInitializesInAudioEngine() {
    app.resources.openRawResource(R.raw.sfx_death_voice).use { stream ->
      val bytes = stream.readBytes()
      assertTrue("Extracted OGG raw resource must be non-empty", bytes.size > 4096)
      assertEquals('O'.code.toByte(), bytes[0])
      assertEquals('g'.code.toByte(), bytes[1])
      assertEquals('g'.code.toByte(), bytes[2])
      assertEquals('S'.code.toByte(), bytes[3])
    }

    val audio = ProceduralAudioEngine(
        trackBackend = NoOpAudioBackend(),
        context = app
    )
    try {
      assertTrue(audio.hasActiveDeathVoicePlayer())
    } finally {
      audio.release()
    }
  }

  @Test
  fun test02_genuineDeathsPlayExactVoiceOncePerDeathAndAgainAfterRespawn() {
    val spyVoice = SpyDeathVoicePlayer()
    val audio = ProceduralAudioEngine(
        trackBackend = NoOpAudioBackend(),
        deathVoicePlayerOverride = spyVoice
    )
    val press = TrollTrap(
        id = 1,
        type = TrollTrapType.PANCAKE_PRESS,
        triggerType = TrapTriggerType.ON_PROXIMITY_X,
        initialX = 8f * 48f,
        initialY = 8.4f * 48f,
        width = 60f,
        height = 46f,
        triggerMinX = 7.2f * 48f,
        triggerMaxX = 9.4f * 48f,
        triggerMinY = 8f * 48f,
        triggerMaxY = 14f * 48f,
        targetX = 8f * 48f,
        targetY = 13f * 48f - 46f,
        moveSpeed = 12f,
        telegraphDurationFrames = 6,
        behaviorCategory = TrapBehaviorCategory.TELEGRAPHED,
        killsPlayer = true,
        quipPopup = "SQUISH!"
    )
    val engine = ChaosGameEngine(
        level = buildFlatTestLevel(listOf(press)),
        audioEngine = audio
    )

    // 1. Trigger a trap death and step through the entire death animation until respawn
    engine.readWorldStateLocked {
      engine.player.x = 8.4f * 48f
      engine.player.y = 13f * 48f - engine.player.collisionHeight
      engine.player.isGrounded = true
    }
    repeat(25) {
      if (!engine.isDying) engine.update()
    }
    assertTrue("Trap slam must enter dying state", engine.isDying)
    assertEquals("Exact death voice must trigger once on trap death", 1, spyVoice.playCount)
    assertEquals(1, audio.totalDeathVoicePlayed)
    assertEquals("Trap impact SFX cue must still be preserved", SfxCue.CRUSHER_SQUASH, audio.lastPlayedCue)

    // Stepping remaining death animation + respawn must NOT replay the death voice
    repeat(ChaosGameEngine.DEFAULT_DEATH_ANIM_FRAMES + 20) {
      engine.update()
    }
    assertFalse("Player must have respawned", engine.isDying)
    assertEquals(1, engine.deathCount)
    assertEquals("Respawn itself must not trigger another death voice", 1, spyVoice.playCount)
    assertEquals(TrollTrapState.ARMED, press.state)

    // 2. Trigger a second genuine death (pit fall) after respawn -> voice must play again
    engine.readWorldStateLocked {
      engine.player.y = engine.level.pitKillY + 32f
    }
    engine.update()
    assertEquals(2, engine.deathCount)
    assertEquals("Second death after respawn must play death voice again", 2, spyVoice.playCount)
    assertEquals(2, audio.totalDeathVoicePlayed)

    // 3. Generic death sequence (including multiple update ticks during animation) plays once
    engine.startDeathSequence("BONK!")
    repeat(ChaosGameEngine.DEFAULT_DEATH_ANIM_FRAMES + 2) {
      engine.update()
    }
    assertEquals(3, engine.deathCount)
    assertEquals("Third genuine death must play death voice exactly once", 3, spyVoice.playCount)

    audio.release()
  }

  @Test
  fun test03_jumpLandingMovementPauseMenuAndVictoryNeverTriggerDeathVoice() {
    val spyVoice = SpyDeathVoicePlayer()
    val audio = ProceduralAudioEngine(
        trackBackend = NoOpAudioBackend(),
        deathVoicePlayerOverride = spyVoice
    )
    val engine = ChaosGameEngine(
        level = buildFlatTestLevel(),
        audioEngine = audio
    )

    // Normal UI, pause, menu navigation, and resume contexts
    audio.setScreenAudioContext(MusicScreenContext.MENU)
    audio.playUiClick()
    audio.setScreenAudioContext(MusicScreenContext.GAMEPLAY)
    audio.setScreenAudioContext(MusicScreenContext.PAUSED)
    audio.pause()
    audio.resume()

    // Normal running, jumping, double-jumping, and landing
    engine.inputLeft = false
    engine.inputRight = true
    engine.inputJump = false
    repeat(10) { engine.update() }
    engine.inputJump = true
    repeat(4) { engine.update() }
    engine.inputJump = false
    repeat(4) { engine.update() }
    engine.inputJump = true // double jump
    repeat(4) { engine.update() }
    engine.inputRight = false
    engine.inputJump = false
    repeat(30) { engine.update() }

    assertTrue("Normal jump/land SFX must continue working", audio.totalSfxPlayed > 0)
    assertEquals(0, spyVoice.playCount)
    assertEquals(0, audio.totalDeathVoiceTriggered)

    // Victory / Sun Gate reach
    engine.readWorldStateLocked {
      engine.player.x = 14.3f * 48f
      engine.player.y = 11f * 48f
      engine.player.isGrounded = true
    }
    repeat(10) {
      if (!engine.isVictorious) engine.update()
    }
    assertTrue("Player must reach victory cleanly", engine.isVictorious)
    assertEquals("Victory must never trigger death voice", 0, spyVoice.playCount)
    assertEquals(0, audio.totalDeathVoiceTriggered)

    audio.release()
  }

  @Test
  fun test04_comfortableHeadroomVolumeMuteAndLifecycleReleaseWorkCleanly() {
    val spyVoice = SpyDeathVoicePlayer()
    val audio = ProceduralAudioEngine(
        trackBackend = NoOpAudioBackend(),
        deathVoicePlayerOverride = spyVoice
    )

    // Default SFX volume scales comfortably below 1.0 (0.9 * 0.92 * 0.60 ~= 0.497)
    assertTrue(audio.playDeathVoice())
    assertEquals(1, spyVoice.playCount)
    val defaultGain = spyVoice.playedVolumes.single()
    assertTrue("Default death voice gain must be comfortably attenuated (<0.75)", defaultGain in 0.35f..0.75f)

    // Muted SFX prevents playback
    audio.isSfxEnabled = false
    assertFalse(audio.playDeathVoice())
    assertEquals(1, spyVoice.playCount)
    assertEquals(1, audio.totalDeathVoiceSuppressed)

    // Zero volume prevents playback
    audio.isSfxEnabled = true
    audio.sfxVolume = 0f
    assertFalse(audio.playDeathVoice())
    assertEquals(1, spyVoice.playCount)

    // Pause stops/pauses voice and blocks playback while backgrounded
    audio.sfxVolume = 0.9f
    audio.startMusic()
    audio.pause()
    assertEquals(1, spyVoice.pauseCount)
    assertFalse(audio.playDeathVoice())

    audio.resume()
    assertTrue(spyVoice.resumeCount >= 1)
    assertTrue(audio.playDeathVoice())
    assertEquals(2, spyVoice.playCount)

    // Release cleans up SoundPool/player safely and blocks further triggers
    audio.release()
    assertEquals(1, spyVoice.releaseCount)
    assertTrue(spyVoice.isReleased)
    assertFalse(audio.hasActiveDeathVoicePlayer())
    assertFalse(audio.playDeathVoice())
    assertEquals(2, spyVoice.playCount)
  }

  @Test
  fun test05_viewModelPreserves200ChallengesSaveSchemaV3AndDeathVoicePlayer() {
    val vm = GameStateViewModel(app)
    try {
      assertTrue(vm.audioEngine.hasActiveDeathVoicePlayer())
      assertEquals(200, ChallengeCatalog.entries.size)
      assertEquals(3, SaveRepository.SAVE_SCHEMA_VERSION)
      assertEquals(AdaptiveTier.STANDARD, ChallengeCatalog.findById("ch_01")?.lockConfig(AdaptiveTier.STANDARD)?.selectedAdaptiveTier)
    } finally {
      vm.flushPendingPersistence()
      vm.audioEngine.release()
    }
  }
}
