package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import com.example.audio.MusicScreenContext
import com.example.audio.ProceduralAudioEngine
import com.example.data.AdaptiveTier
import com.example.data.ChallengeAttemptMetrics
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeMasteryProgress
import com.example.data.ChaosModifier
import com.example.data.CharacterSkill
import com.example.data.ContinuousRunPersistedState
import com.example.data.ControlButtonSize
import com.example.data.ControlLayoutMode
import com.example.data.DailyChallengeSpec
import com.example.data.DifficultyTier
import com.example.data.LevelTheme
import com.example.data.LockedChallengeConfig
import com.example.data.MasteryCatalog
import com.example.data.OfflineCalendarDate
import com.example.data.OfflineDailyChallengeGenerator
import com.example.data.Phase4RetentionSnapshot
import com.example.data.PlayableCharacter
import com.example.data.RunCompletionSummary
import com.example.data.RunLaunchMode
import com.example.data.SaveRepository
import com.example.data.StoryClueId
import com.example.data.World1Levels
import com.example.engine.AttemptRetryTransition
import com.example.engine.ChallengeCompletionOutcome
import com.example.engine.ChaosGameEngine
import com.example.engine.ChaosGameRenderer
import com.example.engine.ContinuousRunCoordinator
import com.example.engine.HapticCue
import com.example.ui.input.MultiTouchControlState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class AppScreen {
  MAIN_MENU,
  LEVEL_SELECT,
  GAMEPLAY,
  RUN_COMPLETION,
  PROGRESSION_HUB,
  PLAY_HUB,
  CHARACTER_SELECTION,
  TOUCH_CONTROLS,
  HOW_TO_PLAY,
  SETTINGS
}

enum class PlayHubTab {
  DAILY,
  MASTERY,
  MODIFIERS
}

data class GameSession(
    val sessionId: Long,
    val engine: ChaosGameEngine,
    val renderer: ChaosGameRenderer
)

data class CampaignLevelUi(
    val challengeId: String,
    val orderIndex: Int,
    val title: String,
    val theme: LevelTheme,
    val isUnlocked: Boolean,
    val isCompleted: Boolean,
    val isCurrent: Boolean,
    val stars: Int
)

data class LevelProgressUi(
    val levelId: Int,
    val title: String,
    val subtitle: String,
    val mechanicTag: String,
    val isUnlocked: Boolean,
    val isCompleted: Boolean,
    val stars: Int,
    val bestTimeMs: Long,
    val bestScore: Int,
    val relicsFound: Int,
    val totalRelics: Int
)

data class VictoryResult(
    val timeMs: Long,
    val coinsCollected: Int,
    val totalCoins: Int,
    val stars: Int,
    val cluesDiscoveredCount: Int,
    val totalClues: Int = StoryClueId.entries.size,
    val resonanceStoneFound: Boolean = false,
    val score: Int = 0,
    val diyasLit: Int = 0,
    val totalDiyas: Int = 0,
    val difficulty: DifficultyTier = DifficultyTier.NORMAL,
    val levelId: Int = 1,
    val levelTitle: String = "Whispering Woods",
    val nextLevelUnlocked: Boolean = false,
    val relicsFoundCount: Int = 0,
    val totalRelics: Int = 0,
    val deathsCount: Int = 0,
    val isTrollLevel: Boolean = false,
    val launchMode: RunLaunchMode = RunLaunchMode.SINGLE_STAGE,
    val challengeId: String = "ch_01",
    val activeModifiers: Set<ChaosModifier> = emptySet(),
    val dailyDateKey: String? = null,
    val isDailyNewCompletion: Boolean = false,
    val newlyEarnedMasteryIds: Set<String> = emptySet(),
    val totalChallengeMasteryStars: Int = 0,
    val unlockedSkills: List<CharacterSkill> = emptyList()
)

class GameStateViewModel(
    application: Application,
    @Suppress("UNUSED_PARAMETER") savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {
  constructor(application: Application) : this(application, SavedStateHandle())

  val saveRepository = SaveRepository(application)
  val audioEngine = ProceduralAudioEngine(context = application)
  val touchControlState = MultiTouchControlState()
  val continuousCoordinator: ContinuousRunCoordinator

  private val _currentScreen = MutableStateFlow(AppScreen.MAIN_MENU)
  val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

  private val _activeLevelId = MutableStateFlow(1)
  val activeLevelId: StateFlow<Int> = _activeLevelId.asStateFlow()

  private val _runLaunchMode = MutableStateFlow(RunLaunchMode.SINGLE_STAGE)
  val runLaunchMode: StateFlow<RunLaunchMode> = _runLaunchMode.asStateFlow()

  private val _gameSession = MutableStateFlow<GameSession?>(null)
  val gameSession: StateFlow<GameSession?> = _gameSession.asStateFlow()

  private val _victoryResult = MutableStateFlow<VictoryResult?>(null)
  val victoryResult: StateFlow<VictoryResult?> = _victoryResult.asStateFlow()

  private val _isUserPaused = MutableStateFlow(false)
  val isUserPaused: StateFlow<Boolean> = _isUserPaused.asStateFlow()

  private val _isHostPaused = MutableStateFlow(false)
  val isHostPaused: StateFlow<Boolean> = _isHostPaused.asStateFlow()

  private val _isWindowFocusLost = MutableStateFlow(false)
  val isWindowFocusLost: StateFlow<Boolean> = _isWindowFocusLost.asStateFlow()

  private val _isEffectivePaused = MutableStateFlow(false)
  val isEffectivePaused: StateFlow<Boolean> = _isEffectivePaused.asStateFlow()

  private val _isMusicMuted = MutableStateFlow(!saveRepository.isMusicEnabled())
  val isMusicMuted: StateFlow<Boolean> = _isMusicMuted.asStateFlow()

  private val _isMusicEnabled = MutableStateFlow(saveRepository.isMusicEnabled())
  val isMusicEnabled: StateFlow<Boolean> = _isMusicEnabled.asStateFlow()

  private val _isSfxEnabled = MutableStateFlow(saveRepository.isSfxEnabled())
  val isSfxEnabled: StateFlow<Boolean> = _isSfxEnabled.asStateFlow()

  private val _musicVolume = MutableStateFlow(saveRepository.getMusicVolume())
  val musicVolume: StateFlow<Float> = _musicVolume.asStateFlow()

  private val _sfxVolume = MutableStateFlow(saveRepository.getSfxVolume())
  val sfxVolume: StateFlow<Float> = _sfxVolume.asStateFlow()

  private val _isVibrationEnabled = MutableStateFlow(saveRepository.isVibrationEnabled())
  val isVibrationEnabled: StateFlow<Boolean> = _isVibrationEnabled.asStateFlow()

  private val _isOnboardingCompleted = MutableStateFlow(saveRepository.isOnboardingCompleted())
  val isOnboardingCompleted: StateFlow<Boolean> = _isOnboardingCompleted.asStateFlow()

  private val _isOnboardingModalOpen = MutableStateFlow(false)
  val isOnboardingModalOpen: StateFlow<Boolean> = _isOnboardingModalOpen.asStateFlow()

  private val _selectedCharacter = MutableStateFlow(saveRepository.getSelectedCharacter())
  val selectedCharacter: StateFlow<PlayableCharacter> = _selectedCharacter.asStateFlow()

  private val _controlLayoutMode = MutableStateFlow(saveRepository.getControlLayoutMode())
  val controlLayoutMode: StateFlow<ControlLayoutMode> = _controlLayoutMode.asStateFlow()

  private val _controlButtonSize = MutableStateFlow(saveRepository.getControlButtonSize())
  val controlButtonSize: StateFlow<ControlButtonSize> = _controlButtonSize.asStateFlow()

  private val _controlOpacity = MutableStateFlow(saveRepository.getControlOpacity())
  val controlOpacity: StateFlow<Float> = _controlOpacity.asStateFlow()

  private val _discoveredClues = MutableStateFlow(saveRepository.getDiscoveredClues())
  val discoveredClues: StateFlow<Set<StoryClueId>> = _discoveredClues.asStateFlow()

  private val _isResonanceDiscovered = MutableStateFlow(saveRepository.isResonanceStoneDiscovered())
  val isResonanceDiscovered: StateFlow<Boolean> = _isResonanceDiscovered.asStateFlow()

  private val _bestTimeMs = MutableStateFlow(saveRepository.getBestTime(1, 1))
  val bestTimeMs: StateFlow<Long> = _bestTimeMs.asStateFlow()

  private val _bestStars = MutableStateFlow(saveRepository.getStars(1, 1))
  val bestStars: StateFlow<Int> = _bestStars.asStateFlow()

  private val _bestScore = MutableStateFlow(saveRepository.getBestScore(1, 1))
  val bestScore: StateFlow<Int> = _bestScore.asStateFlow()

  private val _levelsProgress = MutableStateFlow(buildLevelsProgress())
  val levelsProgress: StateFlow<List<LevelProgressUi>> = _levelsProgress.asStateFlow()

  private val _continuousPersistedState: MutableStateFlow<ContinuousRunPersistedState>
  val continuousPersistedState: StateFlow<ContinuousRunPersistedState>

  private val _highestUnlockedOrderIndex = MutableStateFlow(1)
  val highestUnlockedOrderIndex: StateFlow<Int> = _highestUnlockedOrderIndex.asStateFlow()

  private val _activeCampaignChallengeId = MutableStateFlow(ChallengeCatalog.entries.first().challengeId)
  val activeCampaignChallengeId: StateFlow<String> = _activeCampaignChallengeId.asStateFlow()

  private val _campaignLevels = MutableStateFlow<List<CampaignLevelUi>>(emptyList())
  val campaignLevels: StateFlow<List<CampaignLevelUi>> = _campaignLevels.asStateFlow()

  private val _runCompletionSummary = MutableStateFlow<RunCompletionSummary?>(null)
  val runCompletionSummary: StateFlow<RunCompletionSummary?> = _runCompletionSummary.asStateFlow()

  private val _isFieldNotesOpen = MutableStateFlow(false)
  val isFieldNotesOpen: StateFlow<Boolean> = _isFieldNotesOpen.asStateFlow()

  private val _isChapterTrailOpen = MutableStateFlow(false)
  val isChapterTrailOpen: StateFlow<Boolean> = _isChapterTrailOpen.asStateFlow()

  private val _lastSaveError = MutableStateFlow(false)
  val lastSaveError: StateFlow<Boolean> = _lastSaveError.asStateFlow()

  private val _hasDismissedFirstRunHint = MutableStateFlow(saveRepository.isOnboardingCompleted())
  val hasDismissedFirstRunHint: StateFlow<Boolean> = _hasDismissedFirstRunHint.asStateFlow()

  var dailyDateProvider: () -> OfflineCalendarDate = { OfflineCalendarDate.todayLocal() }

  private val _retentionSnapshot = MutableStateFlow(saveRepository.loadPhase4RetentionSnapshot())
  val retentionSnapshot: StateFlow<Phase4RetentionSnapshot> = _retentionSnapshot.asStateFlow()

  private val _recentSkillUnlock = MutableStateFlow<CharacterSkill?>(null)
  val recentSkillUnlock: StateFlow<CharacterSkill?> = _recentSkillUnlock.asStateFlow()

  private val _selectedModifiers = MutableStateFlow<Set<ChaosModifier>>(emptySet())
  val selectedModifiers: StateFlow<Set<ChaosModifier>> = _selectedModifiers.asStateFlow()

  private val _dailyChallengeSpec = MutableStateFlow(
      OfflineDailyChallengeGenerator.forDate(OfflineCalendarDate.todayLocal())
  )
  val dailyChallengeSpec: StateFlow<DailyChallengeSpec> = _dailyChallengeSpec.asStateFlow()

  private val _playHubTab = MutableStateFlow(PlayHubTab.DAILY)
  val playHubTab: StateFlow<PlayHubTab> = _playHubTab.asStateFlow()

  private var hubReturnScreen: AppScreen = AppScreen.MAIN_MENU
  private var levelSelectReturnScreen: AppScreen = AppScreen.MAIN_MENU
  private var playHubReturnScreen: AppScreen = AppScreen.PROGRESSION_HUB
  private var characterSelectionReturnScreen: AppScreen = AppScreen.MAIN_MENU
  private var touchControlsReturnScreen: AppScreen = AppScreen.SETTINGS
  private var howToPlayReturnScreen: AppScreen = AppScreen.MAIN_MENU
  private var challengeHubReturnScreen: AppScreen = AppScreen.PROGRESSION_HUB

  private val persistenceExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "ChaosRunPersistence").apply { isDaemon = true }
  }

  private var nextSessionId = 0L

  val gameEngine: ChaosGameEngine?
    get() = _gameSession.value?.engine

  val gameRenderer: ChaosGameRenderer?
    get() = _gameSession.value?.renderer

  private fun isOnRenderThread(): Boolean =
      Thread.currentThread().name == "ChaosRunRenderThread"

  private fun recordSaveOutcome(succeeded: Boolean): Boolean {
    _lastSaveError.value = !succeeded
    return succeeded
  }

  private fun persistCriticalBoundary(
      waitOnRenderThread: Boolean = false,
      operation: () -> Boolean
  ) {
    if (isOnRenderThread() && !waitOnRenderThread) {
      try {
        persistenceExecutor.execute {
          val ok = try {
            operation()
          } catch (_: Throwable) {
            false
          }
          recordSaveOutcome(ok)
        }
      } catch (_: Throwable) {
        recordSaveOutcome(false)
      }
      return
    }

    val ok = try {
      if (persistenceExecutor.isShutdown) {
        operation()
      } else {
        persistenceExecutor.submit(Callable {
          try {
            operation()
          } catch (_: Throwable) {
            false
          }
        }).get()
      }
    } catch (_: Throwable) {
      false
    }
    recordSaveOutcome(ok)
  }

  fun flushPendingPersistence() {
    if (isOnRenderThread() || persistenceExecutor.isShutdown) return
    try {
      persistenceExecutor.submit {}.get()
    } catch (_: Throwable) {
      // Best-effort drain of queued persistence operations
    }
  }

  fun clearSaveError() {
    _lastSaveError.value = false
  }

  init {
    saveRepository.migrateIfNeeded()
    _retentionSnapshot.value = saveRepository.loadPhase4RetentionSnapshot()
    _dailyChallengeSpec.value = OfflineDailyChallengeGenerator.forDate(dailyDateProvider())
    val persisted = saveRepository.loadContinuousRunState()
    continuousCoordinator = ContinuousRunCoordinator(
        catalog = ChallengeCatalog.entries,
        initialRecords = persisted.challengeRecords,
        bestRunTimeMs = persisted.bestRunTimeMs,
        bestRunScore = persisted.bestRunScore,
        bestRunLeastDeaths = persisted.bestRunLeastDeaths
    )
    continuousCoordinator.restoreFromPersisted(persisted)
    _continuousPersistedState = MutableStateFlow(persisted)
    continuousPersistedState = _continuousPersistedState.asStateFlow()
    syncCampaignProgress(persisted)
    if (persisted.isRunCompleted) {
      _runCompletionSummary.value = continuousCoordinator.buildRunCompletionSummary()
    }

    audioEngine.isMusicEnabled = saveRepository.isMusicEnabled()
    audioEngine.isSfxEnabled = saveRepository.isSfxEnabled()
    audioEngine.musicVolume = saveRepository.getMusicVolume()
    audioEngine.sfxVolume = saveRepository.getSfxVolume()
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    audioEngine.startMusic()

    // Reliable process-death recovery for an interrupted foreground continuous run
    if (persisted.isRunActive && persisted.isRunInForeground && !persisted.isRunCompleted) {
      val recoveredConfig = continuousCoordinator.restoreFromPersisted(persisted)
      launchContinuousSession(
          lockedConfig = recoveredConfig,
          attemptToken = continuousCoordinator.currentAttemptToken,
          launchMode = RunLaunchMode.CONTINUOUS_PROGRESSION,
          initialDeathsInChallenge = persisted.currentChallengeDeaths
      )
    }
  }

  private fun buildLevelsProgress(): List<LevelProgressUi> {
    return World1Levels.catalog.map { meta ->
      val relicIds = World1Levels.relicIdsForLevel(meta.levelId)
      val foundCount = saveRepository.getDiscoveredRelicIds(relicIds).size
      LevelProgressUi(
          levelId = meta.levelId,
          title = meta.title,
          subtitle = meta.subtitle,
          mechanicTag = meta.mechanicTag,
          isUnlocked = saveRepository.isLevelUnlocked(1, meta.levelId),
          isCompleted = saveRepository.isLevelCompleted(1, meta.levelId),
          stars = saveRepository.getStars(1, meta.levelId),
          bestTimeMs = saveRepository.getBestTime(1, meta.levelId),
          bestScore = saveRepository.getBestScore(1, meta.levelId),
          relicsFound = foundCount,
          totalRelics = relicIds.size
      )
    }
  }

  private fun computeHighestUnlockedOrderIndex(persisted: ContinuousRunPersistedState): Int {
    val total = ChallengeCatalog.entries.size
    var highest = 1

    for (id in persisted.completedChallengeIds) {
      val order = ChallengeCatalog.findById(id)?.orderIndex ?: continue
      highest = maxOf(highest, (order + 1).coerceAtMost(total))
    }
    for ((id, rec) in persisted.challengeRecords) {
      if (!rec.completed) continue
      val order = ChallengeCatalog.findById(id)?.orderIndex ?: continue
      highest = maxOf(highest, (order + 1).coerceAtMost(total))
    }
    for (legacyLvl in 1..5) {
      if (saveRepository.isLevelCompleted(1, legacyLvl)) {
        highest = maxOf(highest, (legacyLvl + 1).coerceAtMost(total))
      }
    }
    if (persisted.isRunActive && !persisted.isRunCompleted) {
      val activeOrder = ChallengeCatalog.findById(persisted.activeChallengeId)?.orderIndex ?: 1
      highest = maxOf(highest, activeOrder.coerceIn(1, total))
    }
    if (persisted.isRunCompleted) {
      highest = total
    }
    return highest.coerceIn(1, total)
  }

  private fun resolveActiveCampaignChallengeId(
      persisted: ContinuousRunPersistedState,
      highestUnlocked: Int
  ): String {
    if (persisted.isRunActive && !persisted.isRunCompleted) {
      val activeEntry = ChallengeCatalog.findById(persisted.activeChallengeId)
      if (activeEntry != null && activeEntry.orderIndex >= highestUnlocked) {
        return activeEntry.challengeId
      }
    }
    return ChallengeCatalog.findByOrderIndex(highestUnlocked)?.challengeId
        ?: ChallengeCatalog.entries.first().challengeId
  }

  private fun buildCampaignLevels(
      persisted: ContinuousRunPersistedState,
      highestUnlocked: Int,
      activeId: String
  ): List<CampaignLevelUi> {
    return ChallengeCatalog.entries.map { entry ->
      val record = persisted.challengeRecords[entry.challengeId]
      val legacyCompleted = if (entry.legacyWorldId == 1 && entry.legacyLevelId != null) {
        saveRepository.isLevelCompleted(1, entry.legacyLevelId)
      } else {
        false
      }
      val legacyStars = if (entry.legacyWorldId == 1 && entry.legacyLevelId != null) {
        saveRepository.getStars(1, entry.legacyLevelId)
      } else {
        0
      }
      val isCompleted = (record?.completed == true) ||
          persisted.completedChallengeIds.contains(entry.challengeId) ||
          legacyCompleted
      val isUnlocked = entry.orderIndex <= highestUnlocked || isCompleted
      val stars = maxOf(record?.stars ?: 0, legacyStars).coerceIn(0, 3)
      CampaignLevelUi(
          challengeId = entry.challengeId,
          orderIndex = entry.orderIndex,
          title = entry.title,
          theme = entry.theme,
          isUnlocked = isUnlocked,
          isCompleted = isCompleted,
          isCurrent = entry.challengeId == activeId,
          stars = stars
      )
    }
  }

  private fun syncCampaignProgress(persisted: ContinuousRunPersistedState) {
    val highest = computeHighestUnlockedOrderIndex(persisted)
    val activeId = resolveActiveCampaignChallengeId(persisted, highest)
    _highestUnlockedOrderIndex.value = highest
    _activeCampaignChallengeId.value = activeId
    _campaignLevels.value = buildCampaignLevels(persisted, highest, activeId)
  }

  fun isChallengeUnlocked(challengeId: String): Boolean {
    val entry = ChallengeCatalog.findById(challengeId) ?: return false
    if (entry.orderIndex <= _highestUnlockedOrderIndex.value) return true
    val persisted = _continuousPersistedState.value
    if (persisted.completedChallengeIds.contains(challengeId)) return true
    if (persisted.challengeRecords[challengeId]?.completed == true) return true
    if (entry.legacyWorldId == 1 && entry.legacyLevelId != null &&
        saveRepository.isLevelCompleted(1, entry.legacyLevelId)) {
      return true
    }
    return false
  }

  fun openLevelSelect(returnTo: AppScreen = _currentScreen.value) {
    levelSelectReturnScreen = when (returnTo) {
      AppScreen.RUN_COMPLETION -> AppScreen.RUN_COMPLETION
      else -> AppScreen.MAIN_MENU
    }
    touchControlState.clearAll()
    touchControlState.bindEngine(null)
    _isUserPaused.value = true
    syncEffectivePause()
    _victoryResult.value = null
    _recentSkillUnlock.value = null
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    persistCriticalBoundary {
      saveRepository.setContinuousRunInForeground(false, syncCommit = true)
    }
    refreshSavedProgress()
    audioEngine.setThemeAndIntensity(LevelTheme.WHISPERING_WOODS, AdaptiveTier.STANDARD)
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    audioEngine.playUiClick()
    _currentScreen.value = AppScreen.LEVEL_SELECT
  }

  fun closeLevelSelect() {
    audioEngine.playUiClick()
    when (levelSelectReturnScreen) {
      AppScreen.RUN_COMPLETION -> openRunCompletionScreen()
      else -> returnToMainMenu()
    }
  }

  fun startCampaignLevel(
      challengeId: String,
      enforceUnlock: Boolean = true
  ): Boolean {
    val entry = ChallengeCatalog.findById(challengeId) ?: return false
    if (enforceUnlock && !isChallengeUnlocked(entry.challengeId)) {
      return false
    }
    val config = ChallengeCatalog.createLockedConfig(entry.challengeId) ?: return false
    persistCriticalBoundary {
      saveRepository.setContinuousRunInForeground(false, syncCommit = true)
    }
    launchSingleStageSession(levelId = entry.orderIndex, lockedConfig = config)
    return true
  }

  fun startNextCampaignLevel(): Boolean {
    val currentOrder = _gameSession.value?.engine?.activeChallengeId?.let {
      ChallengeCatalog.findById(it)?.orderIndex
    } ?: _activeLevelId.value
    val nextEntry = ChallengeCatalog.findByOrderIndex(currentOrder + 1) ?: return false
    return startCampaignLevel(nextEntry.challengeId, enforceUnlock = true)
  }

  /**
   * Starts a continuous run or resumes an active unfinished run / unlocked campaign frontier.
   */
  fun startOrContinueContinuousRun() {
    flushPendingPersistence()
    val persisted = saveRepository.loadContinuousRunState()
    syncCampaignProgress(persisted)
    if (persisted.isRunActive && !persisted.isRunCompleted) {
      val config = continuousCoordinator.restoreFromPersisted(persisted)
      val foregroundState = continuousCoordinator.exportPersistedState(
          schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
          isRunInForeground = true
      )
      persistCriticalBoundary {
        saveRepository.saveContinuousRunState(foregroundState, syncCommit = true)
      }
      val reloaded = saveRepository.loadContinuousRunState()
      _continuousPersistedState.value = reloaded
      syncCampaignProgress(reloaded)
      launchContinuousSession(
          lockedConfig = config,
          attemptToken = continuousCoordinator.currentAttemptToken,
          launchMode = RunLaunchMode.CONTINUOUS_PROGRESSION,
          initialDeathsInChallenge = persisted.currentChallengeDeaths
      )
    } else if (!persisted.isRunCompleted && _highestUnlockedOrderIndex.value > 1) {
      startCampaignLevel(_activeCampaignChallengeId.value, enforceUnlock = false)
    } else {
      startNewContinuousRun()
    }
  }

  fun startNewContinuousRun() {
    val firstConfig = continuousCoordinator.startNewRun(preserveBestRecords = true)
    val state = continuousCoordinator.exportPersistedState(
        schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
        isRunInForeground = true
    )
    persistCriticalBoundary {
      saveRepository.saveContinuousRunState(state, syncCommit = true)
    }
    _continuousPersistedState.value = state
    syncCampaignProgress(state)
    _runCompletionSummary.value = null
    _recentSkillUnlock.value = null
    launchContinuousSession(
        lockedConfig = firstConfig,
        attemptToken = continuousCoordinator.currentAttemptToken,
        launchMode = RunLaunchMode.CONTINUOUS_PROGRESSION,
        initialDeathsInChallenge = 0
    )
  }

  fun replayCompletedChallenge(challengeId: String) {
    val config = ChallengeCatalog.createLockedConfig(challengeId) ?: return
    persistCriticalBoundary {
      saveRepository.setContinuousRunInForeground(false, syncCommit = true)
    }
    launchContinuousSession(
        lockedConfig = config,
        attemptToken = System.nanoTime(),
        launchMode = RunLaunchMode.REPLAY,
        initialDeathsInChallenge = 0
    )
  }

  fun refreshDailyChallenge(date: OfflineCalendarDate = dailyDateProvider()) {
    _dailyChallengeSpec.value = OfflineDailyChallengeGenerator.forDate(date)
  }

  fun openProgressionHub(fromCompletionScreen: Boolean = false) {
    hubReturnScreen = if (fromCompletionScreen) AppScreen.RUN_COMPLETION else AppScreen.MAIN_MENU
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    _victoryResult.value = null
    _recentSkillUnlock.value = null
    refreshSavedProgress()
    refreshDailyChallenge()
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    _currentScreen.value = AppScreen.PROGRESSION_HUB
  }

  fun closeProgressionHub() {
    if (hubReturnScreen == AppScreen.RUN_COMPLETION) {
      openRunCompletionScreen()
    } else {
      returnToMainMenu()
    }
  }

  fun selectPlayHubTab(tab: PlayHubTab) {
    if (_playHubTab.value != tab) {
      _playHubTab.value = tab
      audioEngine.playUiClick()
    }
  }

  fun openPlayHub(
      initialTab: PlayHubTab? = null,
      returnTo: AppScreen = _currentScreen.value
  ) {
    playHubReturnScreen = when (returnTo) {
      AppScreen.PROGRESSION_HUB -> AppScreen.PROGRESSION_HUB
      AppScreen.RUN_COMPLETION -> AppScreen.RUN_COMPLETION
      AppScreen.SETTINGS -> AppScreen.SETTINGS
      else -> AppScreen.MAIN_MENU
    }
    if (initialTab != null) {
      _playHubTab.value = initialTab
    }
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    _victoryResult.value = null
    refreshSavedProgress()
    refreshDailyChallenge()
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    audioEngine.playUiClick()
    _currentScreen.value = AppScreen.PLAY_HUB
  }

  fun closePlayHub() {
    audioEngine.playUiClick()
    when (playHubReturnScreen) {
      AppScreen.PROGRESSION_HUB -> {
        refreshSavedProgress()
        audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
        _currentScreen.value = AppScreen.PROGRESSION_HUB
      }
      AppScreen.RUN_COMPLETION -> openRunCompletionScreen()
      AppScreen.SETTINGS -> showSettings()
      else -> returnToMainMenu()
    }
  }

  fun openCharacterSelection(returnTo: AppScreen = _currentScreen.value) {
    characterSelectionReturnScreen = when (returnTo) {
      AppScreen.LEVEL_SELECT -> AppScreen.LEVEL_SELECT
      AppScreen.PROGRESSION_HUB -> AppScreen.PROGRESSION_HUB
      AppScreen.PLAY_HUB -> AppScreen.PLAY_HUB
      AppScreen.RUN_COMPLETION -> AppScreen.RUN_COMPLETION
      else -> AppScreen.MAIN_MENU
    }
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    _victoryResult.value = null
    refreshSavedProgress()
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    audioEngine.playUiClick()
    _currentScreen.value = AppScreen.CHARACTER_SELECTION
  }

  fun closeCharacterSelection() {
    audioEngine.playUiClick()
    when (characterSelectionReturnScreen) {
      AppScreen.LEVEL_SELECT -> {
        refreshSavedProgress()
        audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
        _currentScreen.value = AppScreen.LEVEL_SELECT
      }
      AppScreen.PROGRESSION_HUB -> {
        refreshSavedProgress()
        audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
        _currentScreen.value = AppScreen.PROGRESSION_HUB
      }
      AppScreen.PLAY_HUB -> {
        refreshSavedProgress()
        refreshDailyChallenge()
        audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
        _currentScreen.value = AppScreen.PLAY_HUB
      }
      AppScreen.RUN_COMPLETION -> openRunCompletionScreen()
      else -> returnToMainMenu()
    }
  }

  fun openTouchControls(returnTo: AppScreen = _currentScreen.value) {
    touchControlsReturnScreen = when (returnTo) {
      AppScreen.SETTINGS -> AppScreen.SETTINGS
      AppScreen.PLAY_HUB -> AppScreen.PLAY_HUB
      AppScreen.PROGRESSION_HUB -> AppScreen.PROGRESSION_HUB
      else -> AppScreen.MAIN_MENU
    }
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    refreshSavedProgress()
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    audioEngine.playUiClick()
    _currentScreen.value = AppScreen.TOUCH_CONTROLS
  }

  fun closeTouchControls() {
    audioEngine.playUiClick()
    when (touchControlsReturnScreen) {
      AppScreen.SETTINGS -> showSettings()
      AppScreen.PLAY_HUB -> {
        refreshSavedProgress()
        refreshDailyChallenge()
        audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
        _currentScreen.value = AppScreen.PLAY_HUB
      }
      AppScreen.PROGRESSION_HUB -> {
        refreshSavedProgress()
        audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
        _currentScreen.value = AppScreen.PROGRESSION_HUB
      }
      else -> returnToMainMenu()
    }
  }

  fun returnToProgressionHub() {
    touchControlState.clearAll()
    touchControlState.bindEngine(null)
    _isUserPaused.value = true
    syncEffectivePause()
    _victoryResult.value = null
    _recentSkillUnlock.value = null
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    persistCriticalBoundary {
      saveRepository.setContinuousRunInForeground(false, syncCommit = true)
    }
    audioEngine.setThemeAndIntensity(LevelTheme.WHISPERING_WOODS, AdaptiveTier.STANDARD)
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    refreshSavedProgress()
    refreshDailyChallenge()
    _currentScreen.value = challengeHubReturnScreen
  }

  fun toggleModifierSelection(modifier: ChaosModifier) {
    val next = _selectedModifiers.value.toMutableSet()
    if (!next.add(modifier)) {
      next.remove(modifier)
    }
    _selectedModifiers.value = next
    audioEngine.playUiClick()
  }

  fun setSelectedModifiers(modifiers: Set<ChaosModifier>) {
    _selectedModifiers.value = modifiers.toSet()
  }

  fun clearSelectedModifiers() {
    _selectedModifiers.value = emptySet()
    audioEngine.playUiClick()
  }

  fun launchMasteryOrModifierChallenge(
      challengeId: String,
      modifiers: Set<ChaosModifier> = _selectedModifiers.value
  ) {
    challengeHubReturnScreen = if (_currentScreen.value == AppScreen.PLAY_HUB) {
      AppScreen.PLAY_HUB
    } else {
      AppScreen.PROGRESSION_HUB
    }
    val tier = if (modifiers.contains(ChaosModifier.TRAP_RUSH)) {
      AdaptiveTier.RELENTLESS
    } else {
      AdaptiveTier.STANDARD
    }
    val config = ChallengeCatalog.createLockedConfig(challengeId, tier) ?: return
    persistCriticalBoundary {
      saveRepository.setContinuousRunInForeground(false, syncCommit = true)
    }
    launchContinuousSession(
        lockedConfig = config,
        attemptToken = System.nanoTime(),
        launchMode = RunLaunchMode.MASTERY_CHALLENGE,
        initialDeathsInChallenge = 0,
        modifiers = modifiers.toSet(),
        dailyDateKey = null
    )
  }

  fun launchDailyChallenge(date: OfflineCalendarDate = dailyDateProvider()) {
    challengeHubReturnScreen = if (_currentScreen.value == AppScreen.PLAY_HUB) {
      AppScreen.PLAY_HUB
    } else {
      AppScreen.PROGRESSION_HUB
    }
    val spec = OfflineDailyChallengeGenerator.forDate(date)
    _dailyChallengeSpec.value = spec
    val config = ChallengeCatalog.createLockedConfig(spec.challengeId, spec.adaptiveTier) ?: return
    persistCriticalBoundary {
      saveRepository.setContinuousRunInForeground(false, syncCommit = true)
    }
    launchContinuousSession(
        lockedConfig = config,
        attemptToken = System.nanoTime(),
        launchMode = RunLaunchMode.DAILY_CHALLENGE,
        initialDeathsInChallenge = 0,
        modifiers = spec.modifiers,
        dailyDateKey = spec.dateKey
    )
  }

  fun dismissSkillUnlockBanner() {
    _recentSkillUnlock.value = null
  }

  fun openRunCompletionScreen() {
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    _victoryResult.value = null
    _runCompletionSummary.value = continuousCoordinator.buildRunCompletionSummary()
    audioEngine.setScreenAudioContext(MusicScreenContext.COMPLETION)
    _currentScreen.value = AppScreen.RUN_COMPLETION
  }

  fun returnToRunCompletion() {
    touchControlState.clearAll()
    _isUserPaused.value = true
    syncEffectivePause()
    _victoryResult.value = null
    _isFieldNotesOpen.value = false
    _runCompletionSummary.value = continuousCoordinator.buildRunCompletionSummary()
    audioEngine.setScreenAudioContext(MusicScreenContext.COMPLETION)
    _currentScreen.value = AppScreen.RUN_COMPLETION
  }

  fun retryCurrentChallenge() {
    val session = _gameSession.value
    if (session == null) {
      startOrContinueContinuousRun()
      return
    }
    touchControlState.clearAll()
    _isUserPaused.value = false
    _isHostPaused.value = false
    _isWindowFocusLost.value = false
    _victoryResult.value = null
    _isFieldNotesOpen.value = false

    val mode = session.engine.launchMode
    if (mode == RunLaunchMode.CONTINUOUS_PROGRESSION) {
      val config = continuousCoordinator.prepareRetryCurrentChallenge()
      val state = continuousCoordinator.exportPersistedState(
          schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
          isRunInForeground = true
      )
      persistCriticalBoundary {
        saveRepository.saveContinuousRunState(state, syncCommit = true)
      }
      _continuousPersistedState.value = state
      audioEngine.onTransitionOrRetry(suppressAmbientMs = 150L, playRetryCue = true)
      session.engine.loadChallenge(
          lockedConfig = config,
          attemptToken = continuousCoordinator.currentAttemptToken,
          launchMode = RunLaunchMode.CONTINUOUS_PROGRESSION,
          discoveredRelics = saveRepository.getDiscoveredRelicIds(config.levelDefinition.relics.map { it.id }),
          preserveCumulativeStats = true,
          initialDeathsInChallenge = continuousCoordinator.currentChallengeDeaths,
          cumulativeTimerMs = continuousCoordinator.cumulativeRunTimerMs,
          cumulativeDeaths = continuousCoordinator.cumulativeDeaths
      )
    } else {
      session.engine.resetCurrentChallenge(clearInputs = true)
    }
    syncEffectivePause()
    _currentScreen.value = AppScreen.GAMEPLAY
  }

  fun startLevel1() {
    startLevel(levelId = 1)
  }

  fun startLevel(
      levelId: Int,
      enforceUnlock: Boolean = true
  ) {
    if (enforceUnlock && !saveRepository.isLevelUnlocked(1, levelId)) {
      return
    }
    val config = ChallengeCatalog.fromLegacyLevel(1, levelId)
        ?: return
    persistCriticalBoundary {
      saveRepository.setContinuousRunInForeground(false, syncCommit = true)
    }
    launchSingleStageSession(levelId = levelId, lockedConfig = config)
  }

  private fun launchContinuousSession(
      lockedConfig: LockedChallengeConfig,
      attemptToken: Long,
      launchMode: RunLaunchMode,
      initialDeathsInChallenge: Int,
      modifiers: Set<ChaosModifier> = emptySet(),
      dailyDateKey: String? = null
  ) {
    val levelDef = lockedConfig.levelDefinition
    touchControlState.clearAll()
    _isUserPaused.value = false
    _isHostPaused.value = false
    _isWindowFocusLost.value = false
    _victoryResult.value = null
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    _activeLevelId.value = lockedConfig.orderIndex
    _runLaunchMode.value = launchMode

    val existingSession = _gameSession.value
    if (existingSession != null && _currentScreen.value == AppScreen.GAMEPLAY &&
        existingSession.engine.launchMode == launchMode) {
      existingSession.engine.loadChallenge(
          lockedConfig = lockedConfig,
          attemptToken = attemptToken,
          launchMode = launchMode,
          discoveredRelics = saveRepository.getDiscoveredRelicIds(levelDef.relics.map { it.id }),
          preserveCumulativeStats = (launchMode == RunLaunchMode.CONTINUOUS_PROGRESSION),
          initialDeathsInChallenge = initialDeathsInChallenge,
          cumulativeTimerMs = if (launchMode == RunLaunchMode.CONTINUOUS_PROGRESSION) continuousCoordinator.cumulativeRunTimerMs else 0L,
          cumulativeDeaths = if (launchMode == RunLaunchMode.CONTINUOUS_PROGRESSION) continuousCoordinator.cumulativeDeaths else 0,
          modifiers = modifiers,
          dailyDateKey = dailyDateKey
      )
      existingSession.engine.selectedCharacter = _selectedCharacter.value
      existingSession.renderer.selectedCharacter = _selectedCharacter.value
      touchControlState.bindEngine(existingSession.engine)
      _currentScreen.value = AppScreen.GAMEPLAY
      syncEffectivePause()
      return
    }

    val initialRelics = saveRepository.getDiscoveredRelicIds(levelDef.relics.map { it.id })
    val renderer = ChaosGameRenderer(getApplication()).apply {
      selectedCharacter = _selectedCharacter.value
    }

    lateinit var newEngine: ChaosGameEngine
    newEngine = ChaosGameEngine(
        level = levelDef,
        audioEngine = audioEngine,
        initialDiscoveredClues = saveRepository.getDiscoveredClues(),
        initialResonanceDiscovered = saveRepository.isResonanceStoneDiscovered(),
        onClueDiscovered = { clueId ->
          saveRepository.saveClueDiscovered(clueId)
          _discoveredClues.value = saveRepository.getDiscoveredClues()
        },
        onResonanceDiscovered = {
          saveRepository.saveResonanceStoneDiscovered()
          _isResonanceDiscovered.value = true
        },
        initialDiscoveredRelics = initialRelics,
        onRelicDiscovered = { relic ->
          saveRepository.saveRelicDiscovered(relic.id)
          refreshLevelCatalogStatsOnly()
        },
        lockedChallengeConfig = lockedConfig,
        initialCompletedChallengeIds = if (launchMode == RunLaunchMode.CONTINUOUS_PROGRESSION) {
          continuousCoordinator.completedChallengeIds.toSet()
        } else {
          emptySet()
        },
        initialCumulativeRunTimerMs = if (launchMode == RunLaunchMode.CONTINUOUS_PROGRESSION) {
          continuousCoordinator.cumulativeRunTimerMs
        } else {
          0L
        },
        initialCumulativeDeathCount = if (launchMode == RunLaunchMode.CONTINUOUS_PROGRESSION) {
          continuousCoordinator.cumulativeDeaths
        } else {
          0
        },
        initialAttemptToken = attemptToken,
        initialLaunchMode = launchMode,
        initialChallengeDeaths = initialDeathsInChallenge,
        onChallengeDeathAttributed = { challengeId, challengeDeaths, cumulativeDeaths, causeKey ->
          if (_gameSession.value?.engine !== newEngine) return@ChaosGameEngine
          if (newEngine.launchMode == RunLaunchMode.CONTINUOUS_PROGRESSION) {
            continuousCoordinator.recordDeath(
                challengeId = challengeId,
                challengeDeathsOverride = challengeDeaths,
                cumulativeDeathsOverride = cumulativeDeaths,
                trapCauseKey = causeKey
            )
            val persistedState = continuousCoordinator.exportPersistedState(
                schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
                isRunInForeground = (_currentScreen.value == AppScreen.GAMEPLAY)
            )
            _continuousPersistedState.value = persistedState
            persistCriticalBoundary {
              saveRepository.saveContinuousRunState(persistedState, syncCommit = true)
            }
          }
        },
        onAttemptRetryConfigRequested = { _, _, _ ->
          if (_gameSession.value?.engine !== newEngine) return@ChaosGameEngine null
          if (newEngine.launchMode == RunLaunchMode.CONTINUOUS_PROGRESSION) {
            val nextLocked = continuousCoordinator.prepareRetryCurrentChallenge()
            val persistedState = continuousCoordinator.exportPersistedState(
                schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
                isRunInForeground = (_currentScreen.value == AppScreen.GAMEPLAY)
            )
            _continuousPersistedState.value = persistedState
            persistCriticalBoundary {
              saveRepository.saveContinuousRunState(persistedState, syncCommit = true)
            }
            AttemptRetryTransition(
                lockedConfig = nextLocked,
                attemptToken = continuousCoordinator.currentAttemptToken
            )
          } else {
            null
          }
        },
        onLevelCompleted = { timeMs, coinsCollected, totalCoins ->
          if (_gameSession.value?.engine !== newEngine) return@ChaosGameEngine
          handleEngineCompleted(
              engine = newEngine,
              timeMs = timeMs,
              coinsCollected = coinsCollected,
              totalCoins = totalCoins
          )
        },
        initialSelectedCharacter = _selectedCharacter.value,
        initialModifiers = modifiers,
        initialDailyDateKey = dailyDateKey,
        onHapticCue = { cue -> triggerHaptic(cue) }
    )

    val session = GameSession(
        sessionId = ++nextSessionId,
        engine = newEngine,
        renderer = renderer
    )
    _gameSession.value = session
    touchControlState.bindEngine(newEngine)
    _currentScreen.value = AppScreen.GAMEPLAY
    syncEffectivePause()
  }

  private fun launchSingleStageSession(
      levelId: Int,
      lockedConfig: LockedChallengeConfig
  ) {
    touchControlState.clearAll()
    _isUserPaused.value = false
    _isHostPaused.value = false
    _isWindowFocusLost.value = false
    _victoryResult.value = null
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    _activeLevelId.value = levelId
    _runLaunchMode.value = RunLaunchMode.SINGLE_STAGE

    val levelDef = lockedConfig.levelDefinition
    val initialRelics = saveRepository.getDiscoveredRelicIds(levelDef.relics.map { it.id })
    val renderer = ChaosGameRenderer(getApplication()).apply {
      selectedCharacter = _selectedCharacter.value
    }

    lateinit var newEngine: ChaosGameEngine
    newEngine = ChaosGameEngine(
        level = levelDef,
        audioEngine = audioEngine,
        initialDiscoveredClues = saveRepository.getDiscoveredClues(),
        initialResonanceDiscovered = saveRepository.isResonanceStoneDiscovered(),
        onClueDiscovered = { clueId ->
          saveRepository.saveClueDiscovered(clueId)
          _discoveredClues.value = saveRepository.getDiscoveredClues()
        },
        onResonanceDiscovered = {
          saveRepository.saveResonanceStoneDiscovered()
          _isResonanceDiscovered.value = true
        },
        initialDiscoveredRelics = initialRelics,
        onRelicDiscovered = { relic ->
          saveRepository.saveRelicDiscovered(relic.id)
          refreshLevelCatalogStatsOnly()
        },
        lockedChallengeConfig = lockedConfig,
        initialLaunchMode = RunLaunchMode.SINGLE_STAGE,
        onLevelCompleted = { timeMs, coinsCollected, totalCoins ->
          if (_gameSession.value?.engine !== newEngine) return@ChaosGameEngine
          handleEngineCompleted(
              engine = newEngine,
              timeMs = timeMs,
              coinsCollected = coinsCollected,
              totalCoins = totalCoins
          )
        },
        initialSelectedCharacter = _selectedCharacter.value,
        onHapticCue = { cue -> triggerHaptic(cue) }
    )

    val session = GameSession(
        sessionId = ++nextSessionId,
        engine = newEngine,
        renderer = renderer
    )
    _gameSession.value = session
    touchControlState.bindEngine(newEngine)
    _currentScreen.value = AppScreen.GAMEPLAY
    syncEffectivePause()
  }

  private fun handleEngineCompleted(
      engine: ChaosGameEngine,
      timeMs: Long,
      coinsCollected: Int,
      totalCoins: Int
  ) {
    val activeLevelDef = engine.level
    val finalScore = engine.score
    val challengeId = engine.activeChallengeId
    val attemptToken = engine.challengeAttemptToken
    val challengeDeaths = engine.deathCount
    val activeModifiers = engine.activeModifiers.toSet()
    val dailyDateKey = engine.dailyDateKey

    when (engine.launchMode) {
      RunLaunchMode.CONTINUOUS_PROGRESSION -> {
        val outcome = continuousCoordinator.onChallengeCompleted(
            challengeId = challengeId,
            attemptToken = attemptToken,
            timeMs = timeMs,
            score = finalScore,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            parTimeSeconds = activeLevelDef.parTimeSeconds,
            isTrollLevel = activeLevelDef.isTrollLevel,
            challengeDeaths = challengeDeaths,
            engineCumulativeRunTimerMs = engine.cumulativeRunTimerMs,
            engineCumulativeDeaths = engine.cumulativeDeathCount
        )
        when (outcome) {
          ChallengeCompletionOutcome.IgnoredDuplicate -> return
          is ChallengeCompletionOutcome.NextChallenge -> {
            touchControlState.clearAll()
            val persistedState = continuousCoordinator.exportPersistedState(
                schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
                isRunInForeground = true
            )
            _continuousPersistedState.value = persistedState
            syncCampaignProgress(persistedState)
            _activeLevelId.value = outcome.nextConfig.orderIndex
            persistCriticalBoundary {
              val savedBoundary = saveRepository.saveChallengeCompletionBoundary(
                  state = persistedState,
                  completedChallengeId = outcome.completedChallengeId,
                  record = outcome.completedRecord,
                  syncCommit = true
              )
              evaluateMasteryAndSkillsSync(
                  challengeId = challengeId,
                  timeMs = timeMs,
                  challengeDeaths = challengeDeaths,
                  coinsCollected = coinsCollected,
                  totalCoins = totalCoins,
                  usedCheckpoint = engine.usedCheckpointInAttempt,
                  score = finalScore
              )
              savedBoundary
            }

            val nextRelics = saveRepository.getDiscoveredRelicIds(
                outcome.nextConfig.levelDefinition.relics.map { it.id }
            )
            engine.completedChallengeIds.add(outcome.completedChallengeId)
            engine.loadChallenge(
                lockedConfig = outcome.nextConfig,
                attemptToken = outcome.nextAttemptToken,
                launchMode = RunLaunchMode.CONTINUOUS_PROGRESSION,
                discoveredRelics = nextRelics,
                preserveCumulativeStats = true,
                initialDeathsInChallenge = 0,
                cumulativeTimerMs = outcome.cumulativeRunTimerMs,
                cumulativeDeaths = outcome.cumulativeDeaths
            )
          }
          is ChallengeCompletionOutcome.RunCompleted -> {
            touchControlState.clearAll()
            val persistedState = continuousCoordinator.exportPersistedState(
                schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
                isRunInForeground = false
            )
            _continuousPersistedState.value = persistedState
            syncCampaignProgress(persistedState)
            _runCompletionSummary.value = outcome.summary
            persistCriticalBoundary(waitOnRenderThread = true) {
              val savedBoundary = saveRepository.saveChallengeCompletionBoundary(
                  state = persistedState,
                  completedChallengeId = outcome.completedChallengeId,
                  record = outcome.completedRecord,
                  syncCommit = true
              )
              evaluateMasteryAndSkillsSync(
                  challengeId = challengeId,
                  timeMs = timeMs,
                  challengeDeaths = challengeDeaths,
                  coinsCollected = coinsCollected,
                  totalCoins = totalCoins,
                  usedCheckpoint = engine.usedCheckpointInAttempt,
                  score = finalScore
              )
              savedBoundary
            }
            refreshLevelCatalogStatsOnly()
            _victoryResult.value = null
            _isUserPaused.value = false
            syncEffectivePause()
            _currentScreen.value = AppScreen.RUN_COMPLETION
          }
        }
      }

      RunLaunchMode.REPLAY -> {
        touchControlState.clearAll()
        val updatedRecord = continuousCoordinator.recordReplayCompletionIfImproved(
            challengeId = challengeId,
            timeMs = timeMs,
            score = finalScore,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            parTimeSeconds = activeLevelDef.parTimeSeconds,
            isTrollLevel = activeLevelDef.isTrollLevel,
            challengeDeaths = challengeDeaths
        )
        var masteryEval = MasteryEvalResult()
        persistCriticalBoundary(waitOnRenderThread = true) {
          val ok = saveRepository.saveReplayChallengeRecordIfImproved(
              challengeId = challengeId,
              record = updatedRecord,
              syncCommit = true
          )
          masteryEval = evaluateMasteryAndSkillsSync(
              challengeId = challengeId,
              timeMs = timeMs,
              challengeDeaths = challengeDeaths,
              coinsCollected = coinsCollected,
              totalCoins = totalCoins,
              usedCheckpoint = engine.usedCheckpointInAttempt,
              score = finalScore
          )
          ok
        }
        _runCompletionSummary.value = continuousCoordinator.buildRunCompletionSummary()
        val replayState = continuousCoordinator.exportPersistedState(
            schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
            isRunInForeground = false
        )
        _continuousPersistedState.value = replayState
        syncCampaignProgress(replayState)
        refreshLevelCatalogStatsOnly()

        val litDiyas = engine.diyas.count { it.isLit }
        val totalDiyas = engine.diyas.size
        val stars = ContinuousRunCoordinator.computeStars(
            levelDef = activeLevelDef,
            timeMs = timeMs,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            deathsCount = challengeDeaths
        )
        val relicIds = activeLevelDef.relics.map { it.id }
        _victoryResult.value = VictoryResult(
            timeMs = timeMs,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            stars = stars,
            cluesDiscoveredCount = saveRepository.getDiscoveredClueCount(),
            totalClues = StoryClueId.entries.size,
            resonanceStoneFound = saveRepository.isResonanceStoneDiscovered(),
            score = finalScore,
            diyasLit = litDiyas,
            totalDiyas = totalDiyas,
            difficulty = DifficultyTier.NORMAL,
            levelId = activeLevelDef.levelId,
            levelTitle = activeLevelDef.title,
            nextLevelUnlocked = false,
            relicsFoundCount = saveRepository.getDiscoveredRelicIds(relicIds).size,
            totalRelics = activeLevelDef.relics.size,
            deathsCount = challengeDeaths,
            isTrollLevel = activeLevelDef.isTrollLevel,
            launchMode = RunLaunchMode.REPLAY,
            challengeId = challengeId,
            newlyEarnedMasteryIds = masteryEval.newlyEarnedMasteryIds,
            totalChallengeMasteryStars = masteryEval.challengeMasteryStars,
            unlockedSkills = masteryEval.unlockedSkills
        )
      }

      RunLaunchMode.MASTERY_CHALLENGE -> {
        touchControlState.clearAll()
        var masteryEval = MasteryEvalResult()
        persistCriticalBoundary(waitOnRenderThread = true) {
          if (activeModifiers.isNotEmpty()) {
            // Modifier runs are stored strictly in isolated modifier records; never overwrite normal records
            saveRepository.saveModifierChallengeRecord(
                challengeId = challengeId,
                modifiers = activeModifiers,
                timeMs = timeMs,
                score = finalScore,
                deaths = challengeDeaths,
                syncCommit = true
            )
          } else {
            val updatedRecord = continuousCoordinator.recordReplayCompletionIfImproved(
                challengeId = challengeId,
                timeMs = timeMs,
                score = finalScore,
                coinsCollected = coinsCollected,
                totalCoins = totalCoins,
                parTimeSeconds = activeLevelDef.parTimeSeconds,
                isTrollLevel = activeLevelDef.isTrollLevel,
                challengeDeaths = challengeDeaths
            )
            saveRepository.saveReplayChallengeRecordIfImproved(
                challengeId = challengeId,
                record = updatedRecord,
                syncCommit = true
            )
          }
          masteryEval = evaluateMasteryAndSkillsSync(
              challengeId = challengeId,
              timeMs = timeMs,
              challengeDeaths = challengeDeaths,
              coinsCollected = coinsCollected,
              totalCoins = totalCoins,
              usedCheckpoint = engine.usedCheckpointInAttempt,
              score = finalScore
          )
          true
        }
        refreshLevelCatalogStatsOnly()

        val litDiyas = engine.diyas.count { it.isLit }
        val totalDiyas = engine.diyas.size
        val stars = ContinuousRunCoordinator.computeStars(
            levelDef = activeLevelDef,
            timeMs = timeMs,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            deathsCount = challengeDeaths
        )
        val relicIds = activeLevelDef.relics.map { it.id }
        _victoryResult.value = VictoryResult(
            timeMs = timeMs,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            stars = stars,
            cluesDiscoveredCount = saveRepository.getDiscoveredClueCount(),
            totalClues = StoryClueId.entries.size,
            resonanceStoneFound = saveRepository.isResonanceStoneDiscovered(),
            score = finalScore,
            diyasLit = litDiyas,
            totalDiyas = totalDiyas,
            difficulty = DifficultyTier.NORMAL,
            levelId = activeLevelDef.levelId,
            levelTitle = activeLevelDef.title,
            nextLevelUnlocked = false,
            relicsFoundCount = saveRepository.getDiscoveredRelicIds(relicIds).size,
            totalRelics = activeLevelDef.relics.size,
            deathsCount = challengeDeaths,
            isTrollLevel = activeLevelDef.isTrollLevel,
            launchMode = RunLaunchMode.MASTERY_CHALLENGE,
            challengeId = challengeId,
            activeModifiers = activeModifiers,
            newlyEarnedMasteryIds = masteryEval.newlyEarnedMasteryIds,
            totalChallengeMasteryStars = masteryEval.challengeMasteryStars,
            unlockedSkills = masteryEval.unlockedSkills
        )
      }

      RunLaunchMode.DAILY_CHALLENGE -> {
        touchControlState.clearAll()
        val resolvedDateKey = dailyDateKey ?: _dailyChallengeSpec.value.dateKey
        var isNewDaily = false
        var masteryEval = MasteryEvalResult()
        persistCriticalBoundary(waitOnRenderThread = true) {
          isNewDaily = saveRepository.recordDailyCompletionIfNew(
              dateKey = resolvedDateKey,
              syncCommit = true
          )
          if (activeModifiers.isNotEmpty()) {
            saveRepository.saveModifierChallengeRecord(
                challengeId = challengeId,
                modifiers = activeModifiers,
                timeMs = timeMs,
                score = finalScore,
                deaths = challengeDeaths,
                syncCommit = true
            )
          }
          masteryEval = evaluateMasteryAndSkillsSync(
              challengeId = challengeId,
              timeMs = timeMs,
              challengeDeaths = challengeDeaths,
              coinsCollected = coinsCollected,
              totalCoins = totalCoins,
              usedCheckpoint = engine.usedCheckpointInAttempt,
              score = finalScore
          )
          true
        }
        refreshLevelCatalogStatsOnly()

        val litDiyas = engine.diyas.count { it.isLit }
        val totalDiyas = engine.diyas.size
        val stars = ContinuousRunCoordinator.computeStars(
            levelDef = activeLevelDef,
            timeMs = timeMs,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            deathsCount = challengeDeaths
        )
        val relicIds = activeLevelDef.relics.map { it.id }
        _victoryResult.value = VictoryResult(
            timeMs = timeMs,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            stars = stars,
            cluesDiscoveredCount = saveRepository.getDiscoveredClueCount(),
            totalClues = StoryClueId.entries.size,
            resonanceStoneFound = saveRepository.isResonanceStoneDiscovered(),
            score = finalScore,
            diyasLit = litDiyas,
            totalDiyas = totalDiyas,
            difficulty = DifficultyTier.NORMAL,
            levelId = activeLevelDef.levelId,
            levelTitle = activeLevelDef.title,
            nextLevelUnlocked = false,
            relicsFoundCount = saveRepository.getDiscoveredRelicIds(relicIds).size,
            totalRelics = activeLevelDef.relics.size,
            deathsCount = challengeDeaths,
            isTrollLevel = activeLevelDef.isTrollLevel,
            launchMode = RunLaunchMode.DAILY_CHALLENGE,
            challengeId = challengeId,
            activeModifiers = activeModifiers,
            dailyDateKey = resolvedDateKey,
            isDailyNewCompletion = isNewDaily,
            newlyEarnedMasteryIds = masteryEval.newlyEarnedMasteryIds,
            totalChallengeMasteryStars = masteryEval.challengeMasteryStars,
            unlockedSkills = masteryEval.unlockedSkills
        )
      }

      RunLaunchMode.SINGLE_STAGE -> {
        touchControlState.clearAll()
        val entry = ChallengeCatalog.findById(challengeId)
        val orderIndex = entry?.orderIndex ?: activeLevelDef.levelId
        val litDiyas = engine.diyas.count { it.isLit }
        val totalDiyas = engine.diyas.size
        val stars = ContinuousRunCoordinator.computeStars(
            levelDef = activeLevelDef,
            timeMs = timeMs,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            deathsCount = challengeDeaths
        )
        val updatedRecord = continuousCoordinator.recordReplayCompletionIfImproved(
            challengeId = challengeId,
            timeMs = timeMs,
            score = finalScore,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            parTimeSeconds = activeLevelDef.parTimeSeconds,
            isTrollLevel = activeLevelDef.isTrollLevel,
            challengeDeaths = challengeDeaths
        )
        var masteryEval = MasteryEvalResult()
        var savedState = _continuousPersistedState.value
        persistCriticalBoundary(waitOnRenderThread = true) {
          if (entry?.legacyWorldId == 1 && entry.legacyLevelId != null) {
            saveRepository.saveBestTime(1, entry.legacyLevelId, timeMs)
            saveRepository.saveStars(1, entry.legacyLevelId, stars)
            saveRepository.saveBestScore(1, entry.legacyLevelId, finalScore)
          }
          val currentPersisted = saveRepository.loadContinuousRunState()
          val mergedCompleted = currentPersisted.completedChallengeIds + challengeId
          val mergedRecords = currentPersisted.challengeRecords.toMutableMap().apply {
            put(challengeId, updatedRecord)
          }
          val prevHighest = computeHighestUnlockedOrderIndex(currentPersisted)
          val nextHighest = maxOf(
              prevHighest,
              (orderIndex + 1).coerceAtMost(ChallengeCatalog.entries.size)
          )
          val currentActiveOrder = ChallengeCatalog.findById(currentPersisted.activeChallengeId)?.orderIndex ?: 1
          val resolvedActiveOrder = maxOf(currentActiveOrder, nextHighest)
          val resolvedActiveEntry = ChallengeCatalog.findByOrderIndex(resolvedActiveOrder)
              ?: ChallengeCatalog.entries.first()
          val advancedActiveChallenge = resolvedActiveEntry.challengeId != currentPersisted.activeChallengeId
          val nextState = currentPersisted.copy(
              schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
              isRunInForeground = false,
              activeChallengeId = resolvedActiveEntry.challengeId,
              activeChallengeSeed = resolvedActiveEntry.challengeSeed,
              activeConfigVersion = resolvedActiveEntry.configVersion,
              currentChallengeDeaths = if (advancedActiveChallenge) 0 else currentPersisted.currentChallengeDeaths,
              completedChallengeIds = mergedCompleted,
              challengeRecords = mergedRecords
          )
          val ok = saveRepository.saveChallengeCompletionBoundary(
              state = nextState,
              completedChallengeId = challengeId,
              record = updatedRecord,
              syncCommit = true
          )
          savedState = saveRepository.loadContinuousRunState()
          masteryEval = evaluateMasteryAndSkillsSync(
              challengeId = challengeId,
              timeMs = timeMs,
              challengeDeaths = challengeDeaths,
              coinsCollected = coinsCollected,
              totalCoins = totalCoins,
              usedCheckpoint = engine.usedCheckpointInAttempt,
              score = finalScore
          )
          ok
        }
        _continuousPersistedState.value = savedState
        continuousCoordinator.restoreFromPersisted(savedState)
        syncCampaignProgress(savedState)
        refreshLevelCatalogStatsOnly()
        val clueCount = saveRepository.getDiscoveredClueCount()
        val stoneFound = saveRepository.isResonanceStoneDiscovered()
        val relicIds = activeLevelDef.relics.map { it.id }
        val relicsFoundCount = saveRepository.getDiscoveredRelicIds(relicIds).size
        val nextEntry = ChallengeCatalog.findByOrderIndex(orderIndex + 1)
        val nextUnlocked = nextEntry != null && isChallengeUnlocked(nextEntry.challengeId)
        _victoryResult.value = VictoryResult(
            timeMs = timeMs,
            coinsCollected = coinsCollected,
            totalCoins = totalCoins,
            stars = stars,
            cluesDiscoveredCount = clueCount,
            totalClues = StoryClueId.entries.size,
            resonanceStoneFound = stoneFound,
            score = finalScore,
            diyasLit = litDiyas,
            totalDiyas = totalDiyas,
            difficulty = DifficultyTier.NORMAL,
            levelId = orderIndex,
            levelTitle = activeLevelDef.title,
            nextLevelUnlocked = nextUnlocked,
            relicsFoundCount = relicsFoundCount,
            totalRelics = activeLevelDef.relics.size,
            deathsCount = challengeDeaths,
            isTrollLevel = activeLevelDef.isTrollLevel,
            launchMode = RunLaunchMode.SINGLE_STAGE,
            challengeId = challengeId,
            newlyEarnedMasteryIds = masteryEval.newlyEarnedMasteryIds,
            totalChallengeMasteryStars = masteryEval.challengeMasteryStars,
            unlockedSkills = masteryEval.unlockedSkills
        )
      }
    }
    if (_victoryResult.value != null) {
      audioEngine.setScreenAudioContext(MusicScreenContext.COMPLETION)
    }
  }

  private data class MasteryEvalResult(
      val newlyEarnedMasteryIds: Set<String> = emptySet(),
      val challengeMasteryStars: Int = 0,
      val unlockedSkills: List<CharacterSkill> = emptyList()
  )

  private fun evaluateMasteryAndSkillsSync(
      challengeId: String,
      timeMs: Long,
      challengeDeaths: Int,
      coinsCollected: Int,
      totalCoins: Int,
      usedCheckpoint: Boolean,
      score: Int
  ): MasteryEvalResult {
    val prevSnapshot = saveRepository.loadPhase4RetentionSnapshot()
    val prevChallengeEarned = prevSnapshot.masteryByChallenge[challengeId]?.completedObjectiveIds ?: emptySet()

    val metrics = ChallengeAttemptMetrics(
        challengeId = challengeId,
        completed = true,
        timeMs = timeMs,
        deaths = challengeDeaths,
        coinsCollected = coinsCollected,
        totalCoins = totalCoins,
        usedCheckpoint = usedCheckpoint,
        score = score
    )
    val earnedThisAttempt = MasteryCatalog.evaluateAttempt(metrics)
    val newlyEarned = earnedThisAttempt - prevChallengeEarned
    if (newlyEarned.isNotEmpty()) {
      saveRepository.saveMasteryObjectivesEarned(challengeId, earnedThisAttempt, syncCommit = true)
    }
    val zeroDeathAdded = (challengeDeaths == 0 && !prevSnapshot.zeroDeathChallenges.contains(challengeId))
    val coinGreedyAdded = (totalCoins > 0 && coinsCollected >= totalCoins && !prevSnapshot.coinGreedyEarned)
    if (zeroDeathAdded || coinGreedyAdded) {
      saveRepository.recordMilestoneFlags(
          zeroDeathChallengeId = if (zeroDeathAdded) challengeId else null,
          coinGreedyEarned = coinGreedyAdded,
          syncCommit = true
      )
    }

    val newlyUnlockedSkills = saveRepository.unlockSkillsForCompletedChallenge(challengeId, syncCommit = true)
    if (newlyUnlockedSkills.isNotEmpty()) {
      _recentSkillUnlock.value = newlyUnlockedSkills.first()
    }

    val mergedMastery = if (newlyEarned.isNotEmpty()) {
      prevSnapshot.masteryByChallenge.toMutableMap().apply {
        put(challengeId, ChallengeMasteryProgress(challengeId, prevChallengeEarned + newlyEarned))
      }
    } else {
      prevSnapshot.masteryByChallenge
    }
    val finalSnapshot = prevSnapshot.copy(
        masteryByChallenge = mergedMastery,
        zeroDeathChallenges = if (zeroDeathAdded) prevSnapshot.zeroDeathChallenges + challengeId else prevSnapshot.zeroDeathChallenges,
        coinGreedyEarned = prevSnapshot.coinGreedyEarned || coinGreedyAdded,
        unlockedSkills = prevSnapshot.unlockedSkills + newlyUnlockedSkills
    )
    _retentionSnapshot.value = finalSnapshot
    val totalChallengeStars = finalSnapshot.masteryByChallenge[challengeId]?.masteryStars ?: 0
    return MasteryEvalResult(
        newlyEarnedMasteryIds = newlyEarned,
        challengeMasteryStars = totalChallengeStars,
        unlockedSkills = newlyUnlockedSkills
    )
  }

  fun startNextLevel() {
    startNextCampaignLevel()
  }

  fun setUserPaused(paused: Boolean) {
    if (paused) {
      touchControlState.clearAll()
    }
    _isUserPaused.value = paused
    syncEffectivePause()
  }

  fun onHostPaused() {
    val wasAlreadyHostPaused = _isHostPaused.value
    touchControlState.clearAll()
    audioEngine.pause()
    _isHostPaused.value = true
    syncEffectivePause()
    val sessionEngine = _gameSession.value?.engine
    if (!wasAlreadyHostPaused &&
        sessionEngine != null &&
        sessionEngine.launchMode == RunLaunchMode.CONTINUOUS_PROGRESSION &&
        _currentScreen.value == AppScreen.GAMEPLAY &&
        !continuousCoordinator.isRunCompleted) {
      val persisted = continuousCoordinator.exportPersistedState(
          schemaVersion = SaveRepository.SAVE_SCHEMA_VERSION,
          isRunInForeground = true
      )
      _continuousPersistedState.value = persisted
      persistCriticalBoundary {
        saveRepository.saveContinuousRunState(persisted, syncCommit = true)
      }
    } else {
      flushPendingPersistence()
    }
  }

  fun onHostResumed() {
    touchControlState.clearAll()
    audioEngine.resume()
    _isHostPaused.value = false
    _isWindowFocusLost.value = false
    syncEffectivePause()
  }

  fun onWindowFocusChanged(hasFocus: Boolean) {
    if (!hasFocus) {
      touchControlState.clearAll()
      _isWindowFocusLost.value = true
    } else {
      _isWindowFocusLost.value = false
    }
    syncEffectivePause()
  }

  private fun syncEffectivePause() {
    val effective = _isUserPaused.value ||
        _isHostPaused.value ||
        _isWindowFocusLost.value ||
        _isFieldNotesOpen.value ||
        _isOnboardingModalOpen.value
    _isEffectivePaused.value = effective
    _gameSession.value?.engine?.isPaused = effective
    if (_currentScreen.value == AppScreen.GAMEPLAY) {
      audioEngine.setScreenAudioContext(
          when {
            effective -> MusicScreenContext.PAUSED
            _victoryResult.value != null -> MusicScreenContext.COMPLETION
            else -> MusicScreenContext.GAMEPLAY
          }
      )
    }
  }

  fun returnToMainMenu() {
    touchControlState.clearAll()
    touchControlState.bindEngine(null)
    _isUserPaused.value = true
    syncEffectivePause()
    _victoryResult.value = null
    _recentSkillUnlock.value = null
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    persistCriticalBoundary {
      saveRepository.setContinuousRunInForeground(false, syncCommit = true)
    }
    audioEngine.setThemeAndIntensity(LevelTheme.WHISPERING_WOODS, AdaptiveTier.STANDARD)
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    refreshSavedProgress()
    _currentScreen.value = AppScreen.MAIN_MENU
  }

  fun showHowToPlay(returnTo: AppScreen = _currentScreen.value) {
    howToPlayReturnScreen = when (returnTo) {
      AppScreen.SETTINGS -> AppScreen.SETTINGS
      AppScreen.PLAY_HUB -> AppScreen.PLAY_HUB
      AppScreen.PROGRESSION_HUB -> AppScreen.PROGRESSION_HUB
      else -> AppScreen.MAIN_MENU
    }
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    audioEngine.playUiClick()
    _currentScreen.value = AppScreen.HOW_TO_PLAY
  }

  fun closeHowToPlay() {
    audioEngine.playUiClick()
    when (howToPlayReturnScreen) {
      AppScreen.SETTINGS -> showSettings()
      AppScreen.PLAY_HUB -> {
        refreshSavedProgress()
        refreshDailyChallenge()
        audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
        _currentScreen.value = AppScreen.PLAY_HUB
      }
      AppScreen.PROGRESSION_HUB -> {
        refreshSavedProgress()
        audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
        _currentScreen.value = AppScreen.PROGRESSION_HUB
      }
      else -> returnToMainMenu()
    }
  }

  fun showSettings() {
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    audioEngine.setScreenAudioContext(MusicScreenContext.MENU)
    _currentScreen.value = AppScreen.SETTINGS
  }

  fun openFieldNotes() {
    refreshSavedProgress()
    _isChapterTrailOpen.value = false
    _isFieldNotesOpen.value = true
    syncEffectivePause()
  }

  fun closeFieldNotes() {
    _isFieldNotesOpen.value = false
    syncEffectivePause()
  }

  fun openChapterTrail() {
    refreshSavedProgress()
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = true
  }

  fun closeChapterTrail() {
    _isChapterTrailOpen.value = false
  }

  fun restartLevel() {
    val mode = _gameSession.value?.engine?.launchMode ?: _runLaunchMode.value
    if (mode == RunLaunchMode.CONTINUOUS_PROGRESSION ||
        mode == RunLaunchMode.REPLAY ||
        mode == RunLaunchMode.MASTERY_CHALLENGE ||
        mode == RunLaunchMode.DAILY_CHALLENGE) {
      retryCurrentChallenge()
    } else {
      val activeChallengeId = _gameSession.value?.engine?.activeChallengeId
      if (activeChallengeId != null && ChallengeCatalog.findById(activeChallengeId) != null) {
        startCampaignLevel(activeChallengeId, enforceUnlock = false)
      } else {
        startLevel(_activeLevelId.value, enforceUnlock = false)
      }
    }
  }

  private fun refreshLevelCatalogStatsOnly() {
    _discoveredClues.value = saveRepository.getDiscoveredClues()
    _isResonanceDiscovered.value = saveRepository.isResonanceStoneDiscovered()
    _bestTimeMs.value = saveRepository.getBestTime(1, 1)
    _bestStars.value = saveRepository.getStars(1, 1)
    _bestScore.value = saveRepository.getBestScore(1, 1)
    _levelsProgress.value = buildLevelsProgress()
  }

  fun refreshSavedProgress() {
    refreshLevelCatalogStatsOnly()
    val reloaded = saveRepository.loadContinuousRunState()
    _continuousPersistedState.value = reloaded
    syncCampaignProgress(reloaded)
    val retention = saveRepository.loadPhase4RetentionSnapshot()
    _retentionSnapshot.value = retention
    _isOnboardingCompleted.value = saveRepository.isOnboardingCompleted()
    _isVibrationEnabled.value = saveRepository.isVibrationEnabled()
    _selectedCharacter.value = saveRepository.getSelectedCharacter()
    _controlLayoutMode.value = saveRepository.getControlLayoutMode()
    _controlButtonSize.value = saveRepository.getControlButtonSize()
    _controlOpacity.value = saveRepository.getControlOpacity()
    _gameSession.value?.renderer?.selectedCharacter = _selectedCharacter.value
    _gameSession.value?.engine?.selectedCharacter = _selectedCharacter.value
    val musicEnabled = saveRepository.isMusicEnabled()
    val sfxEnabled = saveRepository.isSfxEnabled()
    val musicVol = saveRepository.getMusicVolume()
    val sfxVol = saveRepository.getSfxVolume()
    _isMusicEnabled.value = musicEnabled
    _isMusicMuted.value = !musicEnabled
    _isSfxEnabled.value = sfxEnabled
    _musicVolume.value = musicVol
    _sfxVolume.value = sfxVol
    audioEngine.isMusicEnabled = musicEnabled
    audioEngine.isSfxEnabled = sfxEnabled
    audioEngine.musicVolume = musicVol
    audioEngine.sfxVolume = sfxVol
  }

  fun openOnboardingModal() {
    _isFieldNotesOpen.value = false
    _isChapterTrailOpen.value = false
    _isOnboardingModalOpen.value = true
    audioEngine.playUiClick()
    syncEffectivePause()
  }

  fun closeOnboardingModal(markCompleted: Boolean = true) {
    _isOnboardingModalOpen.value = false
    if (markCompleted) {
      completeOnboarding(syncCommit = true)
    }
    audioEngine.playUiClick()
    syncEffectivePause()
  }

  fun completeOnboarding(syncCommit: Boolean = true) {
    val ok = saveRepository.setOnboardingCompleted(true, syncCommit = syncCommit)
    recordSaveOutcome(ok)
    _isOnboardingCompleted.value = true
    _hasDismissedFirstRunHint.value = true
    _isOnboardingModalOpen.value = false
    syncEffectivePause()
  }

  fun dismissFirstRunControlHint(markOnboardingCompleted: Boolean = true) {
    _hasDismissedFirstRunHint.value = true
    if (markOnboardingCompleted && !_isOnboardingCompleted.value) {
      val ok = saveRepository.setOnboardingCompleted(true, syncCommit = true)
      recordSaveOutcome(ok)
      _isOnboardingCompleted.value = true
    }
  }

  fun toggleMusic() {
    val newState = !audioEngine.isMusicEnabled
    audioEngine.isMusicEnabled = newState
    saveRepository.setMusicEnabled(newState)
    _isMusicEnabled.value = newState
    _isMusicMuted.value = !newState
  }

  fun toggleSfx() {
    val newState = !audioEngine.isSfxEnabled
    audioEngine.isSfxEnabled = newState
    saveRepository.setSfxEnabled(newState)
    _isSfxEnabled.value = newState
    if (newState) {
      audioEngine.playUiClick()
    }
  }

  fun setMusicVolume(vol: Float) {
    val clamped = vol.coerceIn(0f, 1f)
    audioEngine.musicVolume = clamped
    saveRepository.setMusicVolume(clamped)
    _musicVolume.value = clamped
  }

  fun setSfxVolume(vol: Float) {
    val clamped = vol.coerceIn(0f, 1f)
    audioEngine.sfxVolume = clamped
    saveRepository.setSfxVolume(clamped)
    _sfxVolume.value = clamped
  }

  fun toggleVibration() {
    setVibrationEnabled(!_isVibrationEnabled.value)
  }

  fun setVibrationEnabled(enabled: Boolean) {
    _isVibrationEnabled.value = enabled
    saveRepository.setVibrationEnabled(enabled)
    if (enabled) {
      triggerHaptic(HapticCue.JUMP)
    }
  }

  fun selectCharacter(character: PlayableCharacter, syncCommit: Boolean = true) {
    val ok = saveRepository.setSelectedCharacter(character, syncCommit = syncCommit)
    recordSaveOutcome(ok)
    _selectedCharacter.value = character
    _gameSession.value?.renderer?.selectedCharacter = character
    _gameSession.value?.engine?.selectedCharacter = character
    audioEngine.playUiClick()
  }

  fun setControlLayoutMode(mode: ControlLayoutMode, syncCommit: Boolean = true) {
    val ok = saveRepository.setControlLayoutMode(mode, syncCommit = syncCommit)
    recordSaveOutcome(ok)
    _controlLayoutMode.value = mode
    audioEngine.playUiClick()
  }

  fun setControlButtonSize(size: ControlButtonSize, syncCommit: Boolean = true) {
    val ok = saveRepository.setControlButtonSize(size, syncCommit = syncCommit)
    recordSaveOutcome(ok)
    _controlButtonSize.value = size
    audioEngine.playUiClick()
  }

  fun setControlOpacity(opacity: Float, syncCommit: Boolean = true) {
    val clamped = if (opacity.isFinite()) {
      opacity.coerceIn(SaveRepository.MIN_CONTROL_OPACITY, SaveRepository.MAX_CONTROL_OPACITY)
    } else {
      1.0f
    }
    val ok = saveRepository.setControlOpacity(clamped, syncCommit = syncCommit)
    recordSaveOutcome(ok)
    _controlOpacity.value = clamped
  }

  fun resetControlSettings(syncCommit: Boolean = true) {
    val ok = saveRepository.resetControlPreferences(syncCommit = syncCommit)
    recordSaveOutcome(ok)
    _controlLayoutMode.value = ControlLayoutMode.DEFAULT
    _controlButtonSize.value = ControlButtonSize.DEFAULT
    _controlOpacity.value = 1.0f
    audioEngine.playUiClick()
  }

  fun triggerHaptic(cue: HapticCue) {
    if (!_isVibrationEnabled.value) return
    val durationMs = when (cue) {
      HapticCue.JUMP -> 12L
      HapticCue.TRAP_IMPACT -> 24L
      HapticCue.DEATH -> 34L
      HapticCue.VICTORY -> 42L
    }
    try {
      val app = getApplication<Application>()
      val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
      if (vibrator?.hasVibrator() == true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          val amp = when (cue) {
            HapticCue.JUMP -> 70
            HapticCue.TRAP_IMPACT -> 150
            HapticCue.DEATH -> 190
            HapticCue.VICTORY -> 160
          }
          vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amp))
        } else {
          @Suppress("DEPRECATION")
          vibrator.vibrate(durationMs)
        }
      }
    } catch (_: Throwable) {
      // Safe fallback in headless test environments or devices without haptic motors
    }
  }

  override fun onCleared() {
    super.onCleared()
    touchControlState.clearAll()
    flushPendingPersistence()
    persistenceExecutor.shutdown()
    try {
      persistenceExecutor.awaitTermination(500L, TimeUnit.MILLISECONDS)
    } catch (_: InterruptedException) {
      // Ignore interruption on teardown
    }
    audioEngine.release()
  }
}
