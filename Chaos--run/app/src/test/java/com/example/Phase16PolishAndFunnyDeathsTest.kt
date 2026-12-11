package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioStreamHandle
import com.example.audio.AudioTrackBackend
import com.example.audio.ProceduralAudioEngine
import com.example.audio.SfxCue
import android.graphics.Bitmap
import android.graphics.Canvas
import com.example.data.AdaptiveTier
import com.example.data.ChallengeCatalog
import com.example.data.CharacterSkill
import com.example.data.ControlLayoutMode
import com.example.data.DeathChoreographyType
import com.example.data.TileType
import com.example.data.TrapBehaviorCategory
import com.example.data.TrapTriggerType
import com.example.data.TrollTrap
import com.example.data.TrollTrapState
import com.example.data.TrollTrapType
import com.example.data.World1Levels
import com.example.engine.ChaosGameEngine
import com.example.engine.TileAtlasRenderer
import com.example.engine.TrapFairnessPolicy
import com.example.ui.GameStateViewModel
import com.example.ui.screens.NotificationPlacementResolver
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Phase 16 verification suite:
 * 1. Bottom-centre Skill Unlock & Control Hint placement across Portrait, Landscape, Tablet, Swapped Controls.
 * 2. Auto-dismiss (~2.3s), non-pausing, non-blocking, compact two-line presentation.
 * 3. Early-level (ch_01..ch_10) funny death variety, clean respawns, single-death counting,
 *    and full 200-challenge TrapFairnessPolicy compliance across all AdaptiveTiers.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h412dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase16PolishAndFunnyDeathsTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  private lateinit var app: Application
  private val t = World1Levels.TILE_SIZE

  private class FakeStreamHandle : AudioStreamHandle {
    override fun play() = Unit
    override fun pause() = Unit
    override fun stop() = Unit
    override fun release() = Unit
    override fun writeBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int): Int = sizeInShorts
    override fun writeNonBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int): Int = sizeInShorts
  }

  private class FakeAudioBackend : AudioTrackBackend {
    override fun createMusicTrack(sampleRate: Int): AudioStreamHandle = FakeStreamHandle()
    override fun createSfxTrack(sampleRate: Int): AudioStreamHandle = FakeStreamHandle()
  }

  private fun createAudioEngine(): ProceduralAudioEngine {
    var clockMs = 2_000L
    return ProceduralAudioEngine(
        trackBackend = FakeAudioBackend(),
        context = null,
        timeProviderMs = {
          clockMs += 500L
          clockMs
        }
    )
  }

  @Before
  fun setUp() {
    app = ApplicationProvider.getApplicationContext()
    app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)
        .edit()
        .clear()
        .commit()
  }

  private fun overlaps(a: Rect, b: Rect): Boolean =
      a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top

  private fun reachExitGate(engine: ChaosGameEngine) {
    val startingEpoch = engine.challengeEpoch
    var steps = 0
    while (!engine.isVictorious && engine.challengeEpoch == startingEpoch && steps < 12) {
      engine.readWorldStateLocked {
        val gate = engine.tiles.first { it.type == TileType.SUN_GATE }
        engine.player.x = gate.x + 24f
        engine.player.y = gate.y + 4f
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.isGrounded = true
      }
      engine.update()
      steps++
    }
  }

  @Test
  fun test01_bottomCenterResolverClearOfControlsAcrossPortraitLandscapeTabletAndSwapped() {
    data class ViewportCase(
        val label: String,
        val widthPx: Float,
        val heightPx: Float,
        val swapped: Boolean,
        val expectAboveFallback: Boolean
    )

    val cases = listOf(
        ViewportCase("Portrait 412x915", 824f, 1830f, swapped = false, expectAboveFallback = true),
        ViewportCase("Portrait Swapped", 824f, 1830f, swapped = true, expectAboveFallback = true),
        ViewportCase("Landscape 840x412", 1680f, 824f, swapped = false, expectAboveFallback = false),
        ViewportCase("Landscape Swapped", 1680f, 824f, swapped = true, expectAboveFallback = false),
        ViewportCase("Tablet 1200x800", 2400f, 1600f, swapped = false, expectAboveFallback = false)
    )

    for (c in cases) {
      val safe = Rect(44f, 16f, c.widthPx - 44f, c.heightPx - 32f)
      val hud = Rect(44f, 16f, c.widthPx - 44f, 128f)
      val leftW = 148f
      val rightW = 164f
      val jumpW = 172f
      val dpadGap = 36f
      val bottomY = safe.bottom
      val controls = if (!c.swapped) {
        listOf(
            Rect(safe.left, bottomY - leftW, safe.left + leftW, bottomY),
            Rect(safe.left + leftW + dpadGap, bottomY - rightW, safe.left + leftW + dpadGap + rightW, bottomY),
            Rect(safe.right - jumpW, bottomY - jumpW, safe.right, bottomY)
        )
      } else {
        listOf(
            Rect(safe.left, bottomY - jumpW, safe.left + jumpW, bottomY),
            Rect(safe.right - leftW - dpadGap - rightW, bottomY - rightW, safe.right - leftW - dpadGap, bottomY),
            Rect(safe.right - leftW, bottomY - leftW, safe.right, bottomY)
        )
      }

      val result = NotificationPlacementResolver.resolveBottomCenterBannerPlacement(
          safeAreaBounds = safe,
          hudBounds = hud,
          controlBounds = controls,
          bannerWidthPx = 480f,
          bannerHeightPx = 92f,
          gapPx = 20f,
          bottomMarginPx = 12f,
          minCorridorWidthPx = 352f
      )

      assertEquals("${c.label} fallback mode mismatch", c.expectAboveFallback, result.isAboveControlsFallback)
      assertTrue("${c.label} must stay inside safe left/right", result.rect.left >= safe.left - 1f && result.rect.right <= safe.right + 1f)
      assertTrue("${c.label} must stay below HUD", result.rect.top >= hud.bottom)
      assertTrue("${c.label} must stay above safe bottom", result.rect.bottom <= safe.bottom + 1f)
      assertTrue("${c.label} must stay in bottom half of screen", result.rect.top >= c.heightPx * 0.50f)
      val expectedCenter = (safe.left + safe.right) * 0.5f
      assertTrue("${c.label} must be horizontally centered", abs(result.rect.center.x - expectedCenter) <= 2f)
      for (ctrl in controls) {
        assertFalse("${c.label} banner overlapped control $ctrl", overlaps(result.rect, ctrl))
      }
    }
  }

  @Test
  fun test02_skillUnlockBannerDisplaysBottomCenterAutoDismissesAround2300msWithoutPausing() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
      vm.startOrContinueContinuousRun()
    }
    composeTestRule.waitForIdle()
    val engine = vm.gameEngine!!

    composeTestRule.activityRule.scenario.onActivity {
      reachExitGate(engine)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()

    assertEquals(CharacterSkill.COYOTE_LEAP, vm.recentSkillUnlock.value)
    composeTestRule.onNodeWithTag("banner_skill_unlocked").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_banner_skill_header", useUnmergedTree = true)
        .assertTextEquals("SKILL UNLOCKED")
    composeTestRule.onNodeWithTag("text_banner_skill_title", useUnmergedTree = true)
        .assertTextEquals("COYOTE LEAP")

    // Check bottom-center placement and zero overlap with HUD, virtual buttons, or center playfield
    val bannerBounds = composeTestRule.onNodeWithTag("banner_skill_unlocked").fetchSemanticsNode().boundsInRoot
    val rootBounds = composeTestRule.onRoot().fetchSemanticsNode().boundsInRoot
    val hudBounds = composeTestRule.onNodeWithTag("hud_top_bar").fetchSemanticsNode().boundsInRoot
    val leftBounds = composeTestRule.onNodeWithTag("control_left").fetchSemanticsNode().boundsInRoot
    val rightBounds = composeTestRule.onNodeWithTag("control_right").fetchSemanticsNode().boundsInRoot
    val jumpBounds = composeTestRule.onNodeWithTag("control_jump").fetchSemanticsNode().boundsInRoot

    assertTrue("Skill banner must appear in bottom region", bannerBounds.top >= rootBounds.height * 0.65f)
    assertTrue("Skill banner must be horizontally near center", abs(bannerBounds.center.x - rootBounds.center.x) <= rootBounds.width * 0.12f)
    assertFalse("Skill banner must not cover HUD", overlaps(bannerBounds, hudBounds))
    assertFalse("Skill banner must not overlap Left control", overlaps(bannerBounds, leftBounds))
    assertFalse("Skill banner must not overlap Right control", overlaps(bannerBounds, rightBounds))
    assertFalse("Skill banner must not overlap Jump control", overlaps(bannerBounds, jumpBounds))

    // Non-pausing & engine keeps advancing while banner is visible
    assertFalse(vm.isUserPaused.value)
    assertFalse(engine.isPaused)
    val timeBefore = engine.challengeTimerMs
    val xBefore = engine.player.x
    composeTestRule.activityRule.scenario.onActivity {
      engine.inputRight = true
      repeat(5) { engine.update() }
      engine.inputRight = false
    }
    assertTrue("Engine time must advance while banner is shown", engine.challengeTimerMs > timeBefore)
    assertTrue("Player must keep moving while banner is shown", engine.player.x > xBefore)

    // Still visible at ~1.5s, dismissed cleanly after passing 2.3s
    ShadowLooper.idleMainLooper(1500L, TimeUnit.MILLISECONDS)
    composeTestRule.mainClock.advanceTimeBy(1500L)
    composeTestRule.waitForIdle()
    assertEquals(CharacterSkill.COYOTE_LEAP, vm.recentSkillUnlock.value)
    composeTestRule.onNodeWithTag("banner_skill_unlocked").assertIsDisplayed()

    ShadowLooper.idleMainLooper(1100L, TimeUnit.MILLISECONDS)
    composeTestRule.mainClock.advanceTimeBy(1100L)
    composeTestRule.waitForIdle()
    assertNull("Skill banner should auto-dismiss after ~2.3s", vm.recentSkillUnlock.value)
    assertEquals(0, composeTestRule.onAllNodesWithTag("banner_skill_unlocked").fetchSemanticsNodes().size)
  }

  @Test
  fun test03_swappedControlsKeepBottomCenterBannerClearAndTouchResponsive() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
      vm.setControlLayoutMode(ControlLayoutMode.SWAPPED)
      vm.startOrContinueContinuousRun()
    }
    composeTestRule.waitForIdle()
    val engine = vm.gameEngine!!

    composeTestRule.activityRule.scenario.onActivity {
      reachExitGate(engine)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("banner_skill_unlocked").assertIsDisplayed()
    val bannerBounds = composeTestRule.onNodeWithTag("banner_skill_unlocked").fetchSemanticsNode().boundsInRoot
    val leftBounds = composeTestRule.onNodeWithTag("control_left").fetchSemanticsNode().boundsInRoot
    val rightBounds = composeTestRule.onNodeWithTag("control_right").fetchSemanticsNode().boundsInRoot
    val jumpBounds = composeTestRule.onNodeWithTag("control_jump").fetchSemanticsNode().boundsInRoot

    // Verify swapped ordering (Jump on left, D-pad on right) and zero overlap
    assertTrue("Jump must be on left when SWAPPED", jumpBounds.center.x < leftBounds.center.x)
    assertFalse(overlaps(bannerBounds, leftBounds))
    assertFalse(overlaps(bannerBounds, rightBounds))
    assertFalse(overlaps(bannerBounds, jumpBounds))

    // Multi-touch controls stay 100% responsive while banner is visible
    composeTestRule.onRoot().performTouchInput {
      down(0, rightBounds.center)
      down(1, jumpBounds.center)
    }
    composeTestRule.waitForIdle()
    assertTrue(engine.inputRight && engine.inputJump)
    composeTestRule.onRoot().performTouchInput {
      up(1)
      up(0)
    }
  }

  @Test
  fun test04_earlyLevelsTriggerVariedFunnyDeathsWithSingleDeathAndCleanReset() {
    val audio = createAudioEngine()

    // 1. Level 1 (ch_01): Greedy Bear Trap on Coin #1 -> BEAR_TRAP_CHOMP
    val ch01 = ChallengeCatalog.createLockedConfig("ch_01", AdaptiveTier.STANDARD)!!
    val engine1 = ChaosGameEngine(level = ch01.levelDefinition, audioEngine = audio, lockedChallengeConfig = ch01)
    val bearTrap1 = engine1.trollTraps.first { it.id == 16 && it.type == TrollTrapType.BEAR_TRAP_SNAP }
    val coin1 = engine1.coins.first { it.id == 1 }
    engine1.readWorldStateLocked {
      engine1.player.x = coin1.x - engine1.player.collisionWidth * 0.5f
      engine1.player.y = coin1.y - engine1.player.collisionHeight * 0.5f
    }
    engine1.update() // collects Coin #1
    assertTrue("Coin #1 must be collected", coin1.isCollected)
    engine1.readWorldStateLocked {
      engine1.player.x = bearTrap1.initialX + 6f
      engine1.player.y = 13f * t - engine1.player.collisionHeight
      engine1.player.isGrounded = true
    }
    var ticks = 0
    while (!engine1.isDying && ticks < 25) {
      engine1.update()
      ticks++
    }
    assertTrue("ch_01 Coin #1 bear trap must trigger dying state", engine1.isDying)
    assertEquals(DeathChoreographyType.BEAR_TRAP_CHOMP, engine1.activeDeathChoreography)
    assertEquals(SfxCue.BEAR_TRAP_CLAMP, audio.lastPlayedCue)
    repeat(32) { engine1.update() }
    assertFalse(engine1.isDying)
    assertEquals("Must register strictly 1 death", 1, engine1.deathCount)
    assertEquals(TrollTrapState.ARMED, bearTrap1.state)

    // 2. Level 2 (ch_02): Hungry Floor -> HUNGRY_FLOOR_SWALLOW + Rolling Boulder -> BOULDER_CRUSH
    val ch02 = ChallengeCatalog.createLockedConfig("ch_02", AdaptiveTier.STANDARD)!!
    val engine2 = ChaosGameEngine(level = ch02.levelDefinition, audioEngine = audio, lockedChallengeConfig = ch02)
    val hungry2 = engine2.trollTraps.first { it.id == 18 && it.type == TrollTrapType.HUNGRY_FLOOR }
    engine2.readWorldStateLocked {
      engine2.player.x = 28.4f * t
      engine2.player.y = 13f * t - engine2.player.collisionHeight
      engine2.player.isGrounded = true
    }
    ticks = 0
    while (!engine2.isDying && ticks < 35) {
      engine2.update()
      ticks++
    }
    assertTrue("ch_02 Hungry Floor must swallow player", engine2.isDying)
    assertEquals(DeathChoreographyType.HUNGRY_FLOOR_SWALLOW, engine2.activeDeathChoreography)
    assertEquals(SfxCue.MONSTER_CHOMP, audio.lastPlayedCue)
    repeat(32) { engine2.update() }
    assertFalse(engine2.isDying)
    assertEquals(1, engine2.deathCount)
    assertTrue("Hungry floor must restore solidity after respawn", hungry2.isSolid)
    assertEquals(TrollTrapState.ARMED, hungry2.state)

    // Trigger Coin #2 Rolling Boulder in ch_02
    val boulder2 = engine2.trollTraps.first { it.id == 19 && it.type == TrollTrapType.ROLLING_BOULDER }
    val coin2 = engine2.coins.first { it.id == 2 }
    engine2.readWorldStateLocked {
      engine2.player.x = coin2.x - engine2.player.collisionWidth * 0.5f
      engine2.player.y = coin2.y - engine2.player.collisionHeight * 0.5f
    }
    engine2.update()
    assertTrue("Coin #2 must be collected", coin2.isCollected)
    engine2.readWorldStateLocked {
      engine2.player.x = 18.0f * t
      engine2.player.y = 13f * t - engine2.player.collisionHeight
      engine2.player.isGrounded = true
    }
    ticks = 0
    while (!engine2.isDying && ticks < 60) {
      engine2.update()
      ticks++
    }
    assertTrue("ch_02 Coin #2 Rolling Boulder must bonk player", engine2.isDying)
    assertEquals(DeathChoreographyType.BOULDER_CRUSH, engine2.activeDeathChoreography)
    repeat(32) { engine2.update() }
    assertEquals(2, engine2.deathCount)
    assertEquals(TrollTrapState.ARMED, boulder2.state)

    // 3. Level 3 (ch_03): Sky-High Spring -> SKY_HIGH_IMPALE & Fake Exit -> FAKE_EXIT_SLICE
    val ch03 = ChallengeCatalog.createLockedConfig("ch_03", AdaptiveTier.STANDARD)!!
    val engine3 = ChaosGameEngine(level = ch03.levelDefinition, audioEngine = audio, lockedChallengeConfig = ch03)
    val spring3 = engine3.trollTraps.first { it.id == 14 && it.type == TrollTrapType.SKY_HIGH_SPRING }
    engine3.readWorldStateLocked {
      engine3.player.x = 11.4f * t
      engine3.player.y = 13f * t - engine3.player.collisionHeight
      engine3.player.isGrounded = true
    }
    ticks = 0
    while (!engine3.isDying && ticks < 25) {
      engine3.update()
      ticks++
    }
    assertTrue("ch_03 Sky-High Spring must launch into ceiling", engine3.isDying)
    assertEquals(DeathChoreographyType.SKY_HIGH_IMPALE, engine3.activeDeathChoreography)
    repeat(32) { engine3.update() }
    assertEquals(1, engine3.deathCount)
    assertEquals(TrollTrapState.ARMED, spring3.state)

    val fakeExit3 = engine3.trollTraps.first { it.type == TrollTrapType.FAKE_EXIT_DOOR }
    engine3.readWorldStateLocked {
      engine3.player.x = fakeExit3.initialX + 10f
      engine3.player.y = 13f * t - engine3.player.collisionHeight
      engine3.player.isGrounded = true
    }
    ticks = 0
    while (!engine3.isDying && ticks < 25) {
      engine3.update()
      ticks++
    }
    assertTrue("ch_03 Fake Exit Door must slice player", engine3.isDying)
    assertEquals(DeathChoreographyType.FAKE_EXIT_SLICE, engine3.activeDeathChoreography)
    repeat(32) { engine3.update() }
    assertEquals(2, engine3.deathCount)

    // 4. Level 4 (ch_04): Pancake Press on Coin #1 -> PANCAKE_SQUASH
    val ch04 = ChallengeCatalog.createLockedConfig("ch_04", AdaptiveTier.STANDARD)!!
    val engine4 = ChaosGameEngine(level = ch04.levelDefinition, audioEngine = audio, lockedChallengeConfig = ch04)
    val coin4 = engine4.coins.first { it.id == 1 }
    engine4.readWorldStateLocked {
      engine4.player.x = coin4.x - engine4.player.collisionWidth * 0.5f
      engine4.player.y = coin4.y - engine4.player.collisionHeight * 0.5f
    }
    engine4.update()
    assertTrue("Coin #1 in ch_04 must be collected", coin4.isCollected)
    engine4.readWorldStateLocked {
      engine4.player.x = 4.8f * t
      engine4.player.y = 13f * t - engine4.player.collisionHeight
      engine4.player.isGrounded = true
    }
    ticks = 0
    while (!engine4.isDying && ticks < 40) {
      engine4.update()
      ticks++
    }
    assertTrue("ch_04 Coin #1 Pancake Press must pancake player", engine4.isDying)
    assertEquals(DeathChoreographyType.PANCAKE_SQUASH, engine4.activeDeathChoreography)
    assertEquals(SfxCue.CRUSHER_SQUASH, audio.lastPlayedCue)
    repeat(32) { engine4.update() }
    assertEquals(1, engine4.deathCount)

    // 5. Level 6 (ch_06): Wall Punch Glove -> WALL_PUNCH_KNOCKOUT
    val ch06 = ChallengeCatalog.createLockedConfig("ch_06", AdaptiveTier.STANDARD)!!
    val engine6 = ChaosGameEngine(level = ch06.levelDefinition, audioEngine = audio, lockedChallengeConfig = ch06)
    val glove6 = engine6.trollTraps.first { it.id == 16 && it.type == TrollTrapType.WALL_PUNCH_GLOVE }
    engine6.readWorldStateLocked {
      engine6.player.x = 47.4f * t
      engine6.player.y = 13f * t - engine6.player.collisionHeight
      engine6.player.isGrounded = true
    }
    ticks = 0
    while (!engine6.isDying && ticks < 25) {
      engine6.update()
      ticks++
    }
    assertTrue("ch_06 Wall Punch Glove must knock out player", engine6.isDying)
    assertEquals(DeathChoreographyType.WALL_PUNCH_KNOCKOUT, engine6.activeDeathChoreography)
    assertEquals(SfxCue.BOXING_PUNCH, audio.lastPlayedCue)
    repeat(32) { engine6.update() }
    assertFalse(engine6.isDying)
    assertEquals(1, engine6.deathCount)
    assertEquals(TrollTrapState.ARMED, glove6.state)
  }

  @Test
  fun test05_earlyLevels01To10VarietyAndFullCatalogFairnessPreserved() {
    val earlyChoreographyTraps = (1..10).flatMap { idx ->
      val id = "ch_%02d".format(idx)
      val def = ChallengeCatalog.findById(id)
      assertNotNull("Challenge $id must exist", def)
      val lvl = def!!.buildLevel()
      lvl.trollTraps.map { it.type }
    }.toSet()

    val expectedEarlyVariety = listOf(
        TrollTrapType.BEAR_TRAP_SNAP,
        TrollTrapType.HUNGRY_FLOOR,
        TrollTrapType.ROLLING_BOULDER,
        TrollTrapType.SKY_HIGH_SPRING,
        TrollTrapType.PANCAKE_PRESS,
        TrollTrapType.WALL_PUNCH_GLOVE,
        TrollTrapType.FAKE_EXIT_DOOR
    )
    for (type in expectedEarlyVariety) {
      assertTrue("Early levels (1..10) must feature funny death trap $type", earlyChoreographyTraps.contains(type))
    }

    // Verify ch_04 and ch_05 Coin #1 gags are distinct (no repeated identical setup)
    val ch04Coin1Types = ChallengeCatalog.findById("ch_04")!!.buildLevel()
        .trollTraps.filter { it.triggerType == TrapTriggerType.ON_COIN_COLLECTED && it.triggerCoinId == 1 }
        .map { it.type }.toSet()
    val ch05Coin1Types = ChallengeCatalog.findById("ch_05")!!.buildLevel()
        .trollTraps.filter { it.triggerType == TrapTriggerType.ON_COIN_COLLECTED && it.triggerCoinId == 1 }
        .map { it.type }.toSet()
    assertNotEquals("ch_04 and ch_05 should not duplicate the same Coin #1 gag combo", ch04Coin1Types, ch05Coin1Types)

    // Verify designated SURPRISE funny traps in ch_01..ch_10 have 0 telegraph frames
    for (idx in 1..10) {
      val lvl = ChallengeCatalog.findById("ch_%02d".format(idx))!!.buildLevel()
      for (trap in lvl.trollTraps.filter { it.behaviorCategory == TrapBehaviorCategory.SURPRISE }) {
        assertEquals("ch_%02d SURPRISE trap #${trap.id} must have 0 telegraph".format(idx), 0, trap.telegraphDurationFrames)
      }
    }

    // Verify disguised ARMED surprise traps look visually distinct from triggered ACTIVE state
    val tileRenderer = TileAtlasRenderer()
    val surpriseTypes = listOf(
        TrollTrapType.PANCAKE_PRESS,
        TrollTrapType.SKY_HIGH_SPRING,
        TrollTrapType.WALL_PUNCH_GLOVE,
        TrollTrapType.BEAR_TRAP_SNAP
    )
    for (type in surpriseTypes) {
      val armedTrap = TrollTrap(
          id = 99,
          type = type,
          triggerType = TrapTriggerType.ON_PROXIMITY_X,
          initialX = 200f,
          initialY = 300f,
          width = 48f,
          height = 48f,
          targetX = 140f,
          targetY = 500f,
          telegraphDurationFrames = 0,
          behaviorCategory = TrapBehaviorCategory.SURPRISE,
          state = TrollTrapState.ARMED,
          auxProgress = 0f
      )
      val activeTrap = armedTrap.copy(state = TrollTrapState.ACTIVE, auxProgress = 0.85f)
      val bmpArmed = Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888)
      val bmpActive = Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888)
      tileRenderer.drawTrollTrap(Canvas(bmpArmed), armedTrap, 0f, 0f, 10)
      tileRenderer.drawTrollTrap(Canvas(bmpActive), activeTrap, 0f, 0f, 10)
      var diff = 0
      for (x in 60 until 320 step 8) {
        for (y in 100 until 540 step 8) {
          if (bmpArmed.getPixel(x, y) != bmpActive.getPixel(x, y)) diff++
        }
      }
      assertTrue("Surprise $type must disguise when ARMED and reveal on ACTIVE (diff=$diff)", diff >= 4)
    }

    // All 200 challenges stay fair across all 4 AdaptiveTiers
    for (entry in ChallengeCatalog.entries) {
      for (tier in AdaptiveTier.entries) {
        val failures = TrapFairnessPolicy.validateChallengeTraps(entry, tier).filter { !it.isFair }
        assertTrue(
            "${entry.challengeId} @ $tier failed TrapFairnessPolicy: ${failures.joinToString { "${it.trapType}:${it.reason}" }}",
            failures.isEmpty()
        )
      }
    }
  }
}
