package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.CharacterSkill
import com.example.data.SaveRepository
import com.example.data.TileType
import com.example.engine.ChaosGameEngine
import com.example.ui.AppScreen
import com.example.ui.GameStateViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h412dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase15CharacterSkillUnlocksRewardsTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  private lateinit var app: Application

  @Before
  fun setUp() {
    app = ApplicationProvider.getApplicationContext()
    app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)
        .edit()
        .clear()
        .commit()
  }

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
  fun test01_rewardsScreenExclusivelyShowsCharacterSkillUnlocksWithClearLockedAndUnlockedStates() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("button_rewards").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("screen_progression_hub").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_rewards_title").assertTextEquals("REWARDS")
    composeTestRule.onNodeWithTag("text_rewards_subtitle").assertTextEquals("CHARACTER SKILL UNLOCKS")
    composeTestRule.onNodeWithTag("hub_unlocked_skills_badge").assertIsDisplayed()

    // Every CharacterSkill card is shown, locked initially, with clear required level text
    for (skill in CharacterSkill.sortedByMilestone) {
      composeTestRule.onNodeWithTag("skill_card_${skill.id}").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("skill_status_${skill.id}").assertTextEquals("LOCKED")
      composeTestRule.onNodeWithTag("skill_requirement_${skill.id}")
          .assertIsDisplayed()
          .assertTextEquals("Requires Level ${skill.requiredLevelOrder}: ${skill.requiredLevelTitle}")
    }

    // Old rewards and forbidden reward systems must be completely absent
    val forbiddenWords = listOf(
        "TRAILS", "EFFECTS", "TITLES", "COINS", "GEMS", "POINTS",
        "CHESTS", "SKINS", "BADGES", "ACHIEVEMENTS", "MASTERY"
    )
    for (word in forbiddenWords) {
      assertEquals(
          "Forbidden reward term '$word' must not appear in Rewards",
          0,
          composeTestRule.onAllNodesWithText(word, substring = true, ignoreCase = true).fetchSemanticsNodes().size
      )
    }
    assertEquals(0, composeTestRule.onAllNodesWithTag("tab_rewards_all").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("hub_mastery_stars_badge").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("hub_equipped_title_badge").fetchSemanticsNodes().size)
  }

  @Test
  fun test02_completingDesignatedLevelUnlocksSkillAutomaticallyShowsConfirmationAndPersists() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
    }
    composeTestRule.waitForIdle()

    // Start continuous progression at ch_01 (milestone for COYOTE_LEAP)
    composeTestRule.onNodeWithTag("button_tap_to_start").performClick()
    composeTestRule.waitForIdle()
    assertEquals("ch_01", vm.gameEngine?.activeChallengeId)

    // Complete ch_01 -> transitions to ch_02, unlocks COYOTE_LEAP, shows confirmation banner
    composeTestRule.activityRule.scenario.onActivity {
      reachExitGate(vm.gameEngine!!)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()

    assertEquals("ch_02", vm.gameEngine?.activeChallengeId)
    assertEquals(CharacterSkill.COYOTE_LEAP, vm.recentSkillUnlock.value)
    assertTrue(vm.retentionSnapshot.value.isSkillUnlocked(CharacterSkill.COYOTE_LEAP))
    composeTestRule.onNodeWithTag("banner_skill_unlocked").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_banner_skill_header", useUnmergedTree = true).assertTextEquals("SKILL UNLOCKED")
    composeTestRule.onNodeWithTag("text_banner_skill_title", useUnmergedTree = true).assertTextEquals("COYOTE LEAP")
    assertFalse("Skill unlock banner must not pause gameplay", vm.isUserPaused.value)
    assertFalse("GameEngine must remain unpaused while banner is shown", vm.gameEngine!!.isPaused)

    fun overlaps(a: Rect, b: Rect): Boolean =
        a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top
    val bannerBounds = composeTestRule.onNodeWithTag("banner_skill_unlocked").fetchSemanticsNode().boundsInRoot
    val rootBounds = composeTestRule.onRoot().fetchSemanticsNode().boundsInRoot
    val hudBounds = composeTestRule.onNodeWithTag("hud_top_bar").fetchSemanticsNode().boundsInRoot
    val leftBounds = composeTestRule.onNodeWithTag("control_left").fetchSemanticsNode().boundsInRoot
    val rightBounds = composeTestRule.onNodeWithTag("control_right").fetchSemanticsNode().boundsInRoot
    val jumpBounds = composeTestRule.onNodeWithTag("control_jump").fetchSemanticsNode().boundsInRoot
    assertTrue("Skill banner must sit in the bottom half of the screen", bannerBounds.top >= rootBounds.height * 0.55f)
    assertFalse("Skill banner must not overlap HUD", overlaps(bannerBounds, hudBounds))
    assertFalse("Skill banner must not overlap left control", overlaps(bannerBounds, leftBounds))
    assertFalse("Skill banner must not overlap right control", overlaps(bannerBounds, rightBounds))
    assertFalse("Skill banner must not overlap jump control", overlaps(bannerBounds, jumpBounds))

    // Close current Activity & ViewModel completely, then launch a fresh ActivityScenario to simulate restart
    composeTestRule.activityRule.scenario.onActivity {
      vm.returnToMainMenu()
    }
    composeTestRule.waitForIdle()
    composeTestRule.activityRule.scenario.close()

    val scenario = ActivityScenario.launch(MainActivity::class.java)
    try {
      composeTestRule.waitForIdle()
      lateinit var restartedVm: GameStateViewModel
      scenario.onActivity { restartedVm = ViewModelProvider(it)[GameStateViewModel::class.java] }
      assertTrue(restartedVm !== vm)
      assertTrue(restartedVm.retentionSnapshot.value.isSkillUnlocked(CharacterSkill.COYOTE_LEAP))
      assertFalse(restartedVm.retentionSnapshot.value.isSkillUnlocked(CharacterSkill.JUMP_BUFFERING))

      composeTestRule.onNodeWithTag("button_rewards").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("skill_card_coyote_leap").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("skill_status_coyote_leap").assertTextEquals("UNLOCKED")
      composeTestRule.onNodeWithTag("skill_milestone_coyote_leap")
          .assertTextEquals("Unlocked at Level 1: The Easy Start")

      composeTestRule.onNodeWithTag("skill_card_jump_buffering").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("skill_status_jump_buffering").assertTextEquals("LOCKED")
      composeTestRule.onNodeWithTag("skill_requirement_jump_buffering")
          .assertTextEquals("Requires Level 3: The Exit Is Lying")
    } finally {
      scenario.close()
    }
  }

  @Test
  fun test03_recompletingUnlockedSkillAndNonMilestoneLevelsAvoidDuplicateConfirmations() {
    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
      vm.startOrContinueContinuousRun()
    }
    composeTestRule.waitForIdle()

    // Complete ch_01 -> unlocks COYOTE_LEAP and opens confirmation banner
    composeTestRule.activityRule.scenario.onActivity {
      reachExitGate(vm.gameEngine!!)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()
    assertEquals(CharacterSkill.COYOTE_LEAP, vm.recentSkillUnlock.value)

    // Dismiss confirmation, then complete ch_02 (not a skill milestone)
    composeTestRule.activityRule.scenario.onActivity {
      vm.dismissSkillUnlockBanner()
      assertEquals("ch_02", vm.gameEngine?.activeChallengeId)
      reachExitGate(vm.gameEngine!!)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()
    assertNull(vm.recentSkillUnlock.value)
    assertEquals(0, composeTestRule.onAllNodesWithTag("banner_skill_unlocked").fetchSemanticsNodes().size)
    assertEquals(setOf(CharacterSkill.COYOTE_LEAP), vm.retentionSnapshot.value.unlockedSkills)

    // Replay ch_01 (already unlocked): must NOT duplicate skill or re-trigger unlock banner
    composeTestRule.activityRule.scenario.onActivity {
      vm.replayCompletedChallenge("ch_01")
      reachExitGate(vm.gameEngine!!)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()

    assertNull("Already unlocked skill must not re-trigger banner", vm.recentSkillUnlock.value)
    assertTrue("VictoryDialog must not re-announce already unlocked skill", vm.victoryResult.value!!.unlockedSkills.isEmpty())
    assertEquals(0, composeTestRule.onAllNodesWithTag("text_victory_skill_unlocked").fetchSemanticsNodes().size)
    assertEquals(setOf(CharacterSkill.COYOTE_LEAP), vm.retentionSnapshot.value.unlockedSkills)
  }

  @Test
  fun test04_victoryDialogShowsUnlockConfirmationAndSchemaV3MigrationPreservesExistingProgress() {
    // Seed existing v2 save with completed ch_01 and ch_02
    val prefs = app.getSharedPreferences("chaos_run_save_data", Context.MODE_PRIVATE)
    prefs.edit()
        .putInt("cr_schema_version", 2)
        .putString("cr_completed_challenge_ids", "ch_01,ch_02")
        .putBoolean("cr_rec_ch_01_completed", true)
        .putBoolean("cr_rec_ch_02_completed", true)
        .putLong("best_time_1_1", 11_000L)
        .putInt("stars_1_1", 3)
        .commit()

    val repo = SaveRepository(app)
    repo.migrateIfNeeded()
    assertEquals(SaveRepository.SAVE_SCHEMA_VERSION, repo.getSchemaVersion())
    assertTrue(repo.loadContinuousRunState().completedChallengeIds.containsAll(listOf("ch_01", "ch_02")))
    // Existing ch_01 completion reconciles COYOTE_LEAP while ch_03 remains locked
    assertEquals(setOf(CharacterSkill.COYOTE_LEAP), repo.getUnlockedCharacterSkills())

    lateinit var vm: GameStateViewModel
    composeTestRule.activityRule.scenario.onActivity { activity ->
      vm = ViewModelProvider(activity)[GameStateViewModel::class.java]
      vm.refreshSavedProgress()
      // Complete ch_03 via single-stage launch -> VictoryDialog confirms JUMP_BUFFERING unlock
      vm.startLevel(3, enforceUnlock = false)
    }
    composeTestRule.waitForIdle()

    composeTestRule.activityRule.scenario.onActivity {
      reachExitGate(vm.gameEngine!!)
      vm.flushPendingPersistence()
    }
    composeTestRule.waitForIdle()

    assertEquals(listOf(CharacterSkill.JUMP_BUFFERING), vm.victoryResult.value!!.unlockedSkills)
    composeTestRule.onNodeWithTag("dialog_victory").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_victory_skill_unlocked").assertIsDisplayed()
    assertEquals(
        setOf(CharacterSkill.COYOTE_LEAP, CharacterSkill.JUMP_BUFFERING),
        SaveRepository(app).getUnlockedCharacterSkills()
    )
    assertEquals(AppScreen.GAMEPLAY, vm.currentScreen.value)
  }
}
