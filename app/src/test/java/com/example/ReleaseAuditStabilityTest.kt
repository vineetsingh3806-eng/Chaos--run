package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioLifecycleState
import com.example.audio.AudioStreamHandle
import com.example.audio.AudioTrackBackend
import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeAttemptMetrics
import com.example.data.ChallengeCatalog
import com.example.data.CharacterSkill
import com.example.data.MasteryCatalog
import com.example.data.OfflineCalendarDate
import com.example.data.OfflineDailyChallengeGenerator
import com.example.data.RunLaunchMode
import com.example.data.SaveRepository
import com.example.data.TileType
import com.example.engine.ChallengeCompletionOutcome
import com.example.engine.ChaosGameEngine
import com.example.engine.ContinuousRunCoordinator
import com.example.ui.GameStateViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseAuditStabilityTest {

  private lateinit var app: Application

  private object NullAudioBackend : AudioTrackBackend {
    override fun createMusicTrack(sampleRate: Int): AudioStreamHandle? = null
    override fun createSfxTrack(sampleRate: Int): AudioStreamHandle? = null
  }

  private class RecordingStreamHandle(
      val blockingWrites: AtomicInteger = AtomicInteger(0),
      val nonBlockingWrites: AtomicInteger = AtomicInteger(0)
  ) : AudioStreamHandle {
    override fun play() {}
    override fun pause() {}
    override fun stop() {}
    override fun release() {}
    override fun writeBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int): Int {
      blockingWrites.incrementAndGet()
      try {
        Thread.sleep(5L)
      } catch (_: InterruptedException) {
        return -1
      }
      return sizeInShorts
    }

    override fun writeNonBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int): Int {
      nonBlockingWrites.incrementAndGet()
      return sizeInShorts
    }
  }

  @Before
  fun setUp() {
    app = ApplicationProvider.getApplicationContext()
    app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)
        .edit()
        .clear()
        .commit()
  }

  private fun reachExitGateOnCallerThread(engine: ChaosGameEngine, coinsCollectedCount: Int = 0) {
    engine.readWorldStateLocked {
      var remaining = coinsCollectedCount
      for (coin in engine.coins) {
        if (remaining > 0) {
          coin.isCollected = true
          remaining--
        } else {
          coin.isCollected = false
        }
      }
    }
    repeat(15) {
      if (!engine.isVictorious) {
        engine.readWorldStateLocked {
          val gate = engine.tiles.first { it.type == TileType.SUN_GATE }
          engine.player.x = gate.x + 24f
          engine.player.y = gate.y + 4f
          engine.player.vx = 0f
          engine.player.vy = 0f
          engine.player.isGrounded = true
        }
        engine.update()
      }
    }
  }

  @Test
  fun test01_rapidDeathRespawnAndCheckpointRollbackStress() {
    val audio = ProceduralAudioEngine(trackBackend = NullAudioBackend)
    val challengeIds = listOf("ch_01", "ch_06", "ch_12", "ch_37")
    for (id in challengeIds) {
      val def = ChallengeCatalog.findById(id)!!
      val level = def.buildLevel()
      val engine = ChaosGameEngine(
          level = level,
          audioEngine = audio,
          lockedChallengeConfig = def.lockConfig(AdaptiveTier.STANDARD)
      )

      // Activate checkpoint bell if present in this challenge
      val checkpointTile = engine.tiles.firstOrNull { it.type == TileType.CHECKPOINT_BELL }
      if (checkpointTile != null) {
        engine.readWorldStateLocked {
          engine.player.x = checkpointTile.x + 4f
          engine.player.y = checkpointTile.y + checkpointTile.height - engine.player.collisionHeight
          engine.player.vx = 0f
          engine.player.vy = 0f
        }
        engine.update()
        assertTrue("Checkpoint should activate on $id", engine.hasCheckpointActivated)
        assertNotNull("Checkpoint snapshot should exist on $id", engine.checkpointSnapshot)
      }

      // 25 repeated death -> choreographed spin -> respawn -> movement cycles
      for (cycle in 1..25) {
        engine.handlePlayerDeath("stress_cycle_$cycle")
        assertEquals(cycle, engine.deathCount)
        assertFalse(engine.player.x.isNaN())
        assertFalse(engine.player.y.isNaN())
        assertTrue(engine.particles.size == 64)
        assertTrue(engine.popups.size == 16)

        engine.inputRight = (cycle % 2 == 0)
        engine.inputJump = (cycle % 3 == 0)
        repeat(10) {
          engine.update()
        }
        engine.inputRight = false
        engine.inputJump = false
      }

      engine.resetCurrentChallenge(clearInputs = true)
      assertFalse(engine.hasCheckpointActivated)
      assertFalse(engine.isDying)
    }
    audio.release()
  }

  @Test
  fun test02_full200ChallengeSweepContinuousCoordinatorAndLazyMasteryConsistency() {
    assertEquals(200, ChallengeCatalog.entries.size)
    assertEquals(600, MasteryCatalog.totalPossibleStars)
    val allSpecs = MasteryCatalog.specs
    assertEquals(200, allSpecs.size)
    ChallengeCatalog.entries.forEachIndexed { idx, def ->
      assertEquals(allSpecs[idx], MasteryCatalog.specFor(def.challengeId))
    }

    val audio = ProceduralAudioEngine(trackBackend = NullAudioBackend)
    val coordinator = ContinuousRunCoordinator(catalog = ChallengeCatalog.entries)
    var config = coordinator.startNewRun(preserveBestRecords = false)

    // Walk all 200 stages through both ContinuousRunCoordinator and ChaosGameEngine updates
    ChallengeCatalog.entries.forEachIndexed { idx, def ->
      assertEquals(def.challengeId, config.challengeId)
      val engine = ChaosGameEngine(
          level = config.levelDefinition,
          audioEngine = audio,
          lockedChallengeConfig = config,
          initialAttemptToken = coordinator.currentAttemptToken,
          initialLaunchMode = RunLaunchMode.CONTINUOUS_PROGRESSION
      )
      engine.inputRight = true
      repeat(5) { engine.update() }
      assertFalse(engine.player.x.isNaN())

      val outcome = coordinator.onChallengeCompleted(
          challengeId = def.challengeId,
          attemptToken = coordinator.currentAttemptToken,
          timeMs = 9_500L + idx * 10L,
          score = 250,
          coinsCollected = 2,
          totalCoins = config.levelDefinition.coins.size,
          parTimeSeconds = config.levelDefinition.parTimeSeconds,
          isTrollLevel = config.levelDefinition.isTrollLevel,
          challengeDeaths = 0
      )
      if (idx < ChallengeCatalog.entries.lastIndex) {
        assertTrue(outcome is ChallengeCompletionOutcome.NextChallenge)
        config = (outcome as ChallengeCompletionOutcome.NextChallenge).nextConfig
      } else {
        assertTrue(outcome is ChallengeCompletionOutcome.RunCompleted)
        val completed = outcome as ChallengeCompletionOutcome.RunCompleted
        assertEquals(200, completed.completedChallengeIds.size)
        assertEquals(200, completed.summary.completedCount)
        assertEquals(200, completed.summary.totalChallenges)
        assertTrue(coordinator.isRunCompleted)
        assertFalse(coordinator.isRunActive)
      }
    }

    // Verify lazy evaluation + daily cache integrity
    val eval = MasteryCatalog.evaluateAttempt(
        ChallengeAttemptMetrics("ch_200", true, 10_000L, 0, 0, 5, false, 450)
    )
    assertTrue(eval.contains("ch_200_zero_deaths"))
    val d1 = OfflineDailyChallengeGenerator.forDate(OfflineCalendarDate(2026, 11, 30))
    val d2 = OfflineDailyChallengeGenerator.forDate(OfflineCalendarDate(2026, 11, 30))
    assertEquals(d1, d2)

    audio.release()
  }

  @Test
  fun test03_audioResilienceNullTracksMutedCpuSkipAndSlotPreservation() {
    // Part A: Null AudioTrack backend + 50x rapid lifecycle churn
    val nullAudio = ProceduralAudioEngine(trackBackend = NullAudioBackend)
    assertFalse(nullAudio.hasActiveMusicTrack())
    assertFalse(nullAudio.hasActiveSfxTrack())
    repeat(50) { i ->
      if (i % 2 == 0) {
        nullAudio.startMusic()
        nullAudio.pause()
        nullAudio.resume()
      } else {
        nullAudio.playJump()
        nullAudio.playDeath()
        nullAudio.playNearMiss()
        nullAudio.stop()
      }
    }
    nullAudio.release()
    assertEquals(AudioLifecycleState.RELEASED, nullAudio.currentLifecycleState)

    // Part B: Music muted skips DSP synthesis/writes, and SFX muted preserves cooldown/burst slots
    val musicHandle = RecordingStreamHandle()
    val sfxHandle = RecordingStreamHandle()
    val backend = object : AudioTrackBackend {
      override fun createMusicTrack(sampleRate: Int): AudioStreamHandle = musicHandle
      override fun createSfxTrack(sampleRate: Int): AudioStreamHandle = sfxHandle
    }
    var fakeTimeMs = 1_000L
    val engine = ProceduralAudioEngine(
        trackBackend = backend,
        timeProviderMs = { fakeTimeMs }
    )
    engine.musicVolume = 0f
    engine.startMusic()
    Thread.sleep(60L)
    assertTrue("Music thread should remain alive while waiting muted", engine.isMusicThreadAlive())
    assertEquals("Muted music must not synthesize/write zero samples", 0, musicHandle.blockingWrites.get())

    // Unmute music -> wait briefly -> writes resume immediately via notifyAll()
    engine.musicVolume = 0.8f
    var elapsed = 0L
    while (musicHandle.blockingWrites.get() == 0 && elapsed < 500L) {
      Thread.sleep(10L)
      elapsed += 10L
    }
    assertTrue("Unmuting music should wake music thread for PCM output", musicHandle.blockingWrites.get() > 0)

    // Muted SFX must not consume cooldown or burst-window slots
    engine.sfxVolume = 0f
    repeat(6) {
      engine.playNearMiss()
      engine.playJump()
    }
    assertEquals(0, engine.totalSfxPlayed)
    assertEquals(0, engine.totalSfxSuppressed)
    assertEquals(0, sfxHandle.nonBlockingWrites.get())

    engine.sfxVolume = 0.9f
    engine.playNearMiss()
    assertEquals(1, engine.totalSfxPlayed)
    assertEquals(0, engine.totalSfxSuppressed)
    assertEquals(1, sfxHandle.nonBlockingWrites.get())

    engine.release()
  }

  @Test
  fun test04_renderThreadCompletionPersistenceRaceRegression() {
    val vm = GameStateViewModel(app)
    vm.dailyDateProvider = { OfflineCalendarDate(2026, 11, 30) }

    // 1. Mastery completion invoked from ChaosRunRenderThread -> VictoryResult immediately populated
    vm.launchMasteryOrModifierChallenge("ch_01", emptySet())
    val engine1 = vm.gameEngine!!
    val renderThread1 = Thread({
      reachExitGateOnCallerThread(engine1, coinsCollectedCount = 0)
    }, "ChaosRunRenderThread")
    renderThread1.start()
    renderThread1.join(5_000L)
    assertFalse(renderThread1.isAlive)

    val result1 = vm.victoryResult.value
    assertNotNull("VictoryResult must be ready immediately after render-thread completion", result1)
    assertEquals(RunLaunchMode.MASTERY_CHALLENGE, result1!!.launchMode)
    assertEquals(3, result1.totalChallengeMasteryStars)
    assertTrue(result1.newlyEarnedMasteryIds.contains("ch_01_zero_deaths"))
    assertTrue(result1.newlyEarnedMasteryIds.contains("ch_01_no_coins"))
    assertTrue(result1.unlockedSkills.contains(CharacterSkill.COYOTE_LEAP))

    // 2. Daily completion invoked from ChaosRunRenderThread -> isDailyNewCompletion accurate immediately
    val dailyDate = (1..30).map { OfflineCalendarDate(2026, 11, it) }.first { d ->
      val spec = OfflineDailyChallengeGenerator.forDate(d)
      val def = ChallengeCatalog.findById(spec.challengeId)
      val lvl = def?.buildLevel()
      lvl != null &&
          lvl.guardianConfig?.isTempleBoss != true &&
          lvl.trollTraps.none {
            it.type == com.example.data.TrollTrapType.FLEEING_SUN_GATE ||
                it.type == com.example.data.TrollTrapType.EXIT_SLAM_CAGE
          }
    }
    vm.dailyDateProvider = { dailyDate }
    vm.launchDailyChallenge(dailyDate)
    val dailyEngine1 = vm.gameEngine!!
    val renderThread2 = Thread({
      reachExitGateOnCallerThread(dailyEngine1, coinsCollectedCount = 0)
    }, "ChaosRunRenderThread")
    renderThread2.start()
    renderThread2.join(5_000L)
    assertFalse(renderThread2.isAlive)
    assertTrue("Daily engine 1 should reach victory (${dailyEngine1.activeChallengeId})", dailyEngine1.isVictorious)
    assertEquals(true, vm.victoryResult.value?.isDailyNewCompletion)

    vm.launchDailyChallenge(dailyDate)
    val dailyEngine2 = vm.gameEngine!!
    val renderThread3 = Thread({
      reachExitGateOnCallerThread(dailyEngine2, coinsCollectedCount = 0)
    }, "ChaosRunRenderThread")
    renderThread3.start()
    renderThread3.join(5_000L)
    assertFalse(renderThread3.isAlive)
    assertTrue("Daily engine 2 should reach victory (${dailyEngine2.activeChallengeId})", dailyEngine2.isVictorious)
    assertEquals(false, vm.victoryResult.value?.isDailyNewCompletion)

    vm.audioEngine.release()
  }

  @Test
  fun test05_hostPausedIdempotencyAndCorruptedSaveRecovery() {
    val prefs = app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)

    // Part A: Corrupted JSON, wrong types, negative numbers, unknown IDs
    prefs.edit()
        .putInt("cr_schema_version", 3)
        .putBoolean("cr_run_active", true)
        .putString("cr_active_challenge_id", "ch_999")
        .putString("cr_active_adaptive_tier", "UNKNOWN_TIER")
        .putString("cr_completed_challenge_ids", "ch_01,bogus_id,ch_02")
        .putString("cr_cumulative_deaths", "not_an_int")
        .putInt("cr_cumulative_score", -500)
        .putString("cr_active_challenge_seed", "wrong_type")
        .putString("cr_adaptive_trap_deaths", "{not_json")
        .putString("cr_adaptive_recent_outcomes", "[{broken")
        .putString("p4_mastery_objectives_json", "{invalid_json")
        .putString("p4_modifier_records_json", "[not_object")
        .putString("p4_daily_completed_dates", "{broken_array")
        .commit()

    val repo = SaveRepository(app)
    val recovered = repo.loadContinuousRunState()
    assertEquals("ch_03", recovered.activeChallengeId)
    assertEquals(AdaptiveTier.STANDARD, recovered.activeAdaptiveTier)
    assertEquals(0, recovered.cumulativeScore)
    assertEquals(setOf("ch_01", "ch_02"), recovered.completedChallengeIds)

    val snapshot = repo.loadPhase4RetentionSnapshot()
    assertTrue(snapshot.masteryByChallenge.isEmpty())
    assertTrue(snapshot.modifierRecords.isEmpty())
    assertTrue(snapshot.dailyCompletedDates.isEmpty())

    // Part B: v1 -> v3 migration recovery without fabricating foreground auto-launch
    prefs.edit()
        .clear()
        .putInt("stars_1_1", 3)
        .putLong("best_time_1_1", 12_345L)
        .putInt("best_score_1_1", 550)
        .commit()
    val migratedRepo = SaveRepository(app)
    val migratedState = migratedRepo.loadContinuousRunState()
    assertEquals(SaveRepository.SAVE_SCHEMA_VERSION, migratedState.schemaVersion)
    assertFalse(migratedState.isRunInForeground)
    assertTrue(migratedState.completedChallengeIds.contains("ch_01"))
    assertTrue(migratedRepo.getUnlockedCharacterSkills().contains(CharacterSkill.COYOTE_LEAP))

    // Part C: Double onHostPaused() (onPause + onStop) preserves state cleanly across restart
    prefs.edit().clear().commit()
    val vm1 = GameStateViewModel(app)
    vm1.startNewContinuousRun()
    vm1.onHostPaused()
    vm1.onHostPaused() // second call from onStop()
    vm1.flushPendingPersistence()
    assertTrue(vm1.isHostPaused.value)
    assertTrue(vm1.gameEngine!!.isPaused)
    vm1.audioEngine.release()

    val vm2 = GameStateViewModel(app)
    assertTrue(vm2.continuousPersistedState.value.isRunActive)
    assertEquals("ch_01", vm2.continuousPersistedState.value.activeChallengeId)
    assertNotNull("Interrupted continuous foreground run should recover cleanly", vm2.gameEngine)
    vm2.audioEngine.release()
  }
}
