package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioIntensity
import com.example.audio.AudioLifecycleState
import com.example.audio.AudioStreamHandle
import com.example.audio.AudioTrackBackend
import com.example.audio.MusicScreenContext
import com.example.audio.ProceduralAudioEngine
import com.example.data.LevelTheme
import com.example.engine.ExpansionAtlasRenderer
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
class AudioMenuBackgroundPolishTest {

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

  private class CountingAudioBackend : AudioTrackBackend {
    val musicTracksCreated = AtomicInteger(0)

    override fun createMusicTrack(sampleRate: Int): AudioStreamHandle {
      musicTracksCreated.incrementAndGet()
      return NoOpHandle()
    }

    override fun createSfxTrack(sampleRate: Int): AudioStreamHandle = NoOpHandle()

    private class NoOpHandle : AudioStreamHandle {
      override fun play() = Unit
      override fun pause() = Unit
      override fun stop() = Unit
      override fun release() = Unit
      override fun writeBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int): Int {
        try {
          Thread.sleep(5L)
        } catch (_: InterruptedException) {
          return -1
        }
        return sizeInShorts
      }

      override fun writeNonBlocking(buffer: ShortArray, offsetInShorts: Int, sizeInShorts: Int): Int =
          sizeInShorts
    }
  }

  @Test
  fun test01_softMusicSynthesisIsBoundedAndContinuousAcrossLongSessions() {
    val engine = ProceduralAudioEngine(trackBackend = CountingAudioBackend())
    val buffer = ShortArray(8192)

    for (theme in LevelTheme.entries) {
      engine.setThemeAndIntensity(theme)
      val profile = engine.currentThemeProfile()
      val state = ProceduralAudioEngine.MusicSynthState()
      var maxAbsPeak = 0
      var maxBoundaryJump = 0
      var prevTailSample = 0

      // Simulate full 128-step loop twice (256 steps) + theme modulation check
      repeat(256) { step ->
        val written = engine.synthesizeMusicStep(
            state = state,
            profile = profile,
            intensity = if (step < 128) AudioIntensity.CALM else AudioIntensity.STANDARD,
            targetGain = 0.44,
            outBuffer = buffer
        )
        assertTrue("Synthesized step samples must be positive", written > 256)
        if (step > 0) {
          val boundaryJump = abs(buffer[0].toInt() - prevTailSample)
          if (boundaryJump > maxBoundaryJump) {
            maxBoundaryJump = boundaryJump
          }
        }
        for (i in 0 until written) {
          val sampleAbs = abs(buffer[i].toInt())
          if (sampleAbs > maxAbsPeak) maxAbsPeak = sampleAbs
        }
        prevTailSample = buffer[written - 1].toInt()
      }

      assertTrue(
          "Theme $theme peak amplitude ($maxAbsPeak) should remain warm and below harsh clipping",
          maxAbsPeak in 300..22000
      )
      assertTrue(
          "Theme $theme step boundary jump ($maxBoundaryJump) must remain click-free",
          maxBoundaryJump < 1600
      )
    }

    engine.release()
  }

  @Test
  fun test02_musicScreenContextsDuckedBelowSfxAndDoNotRestartTrack() {
    val backend = CountingAudioBackend()
    val engine = ProceduralAudioEngine(trackBackend = backend)
    engine.musicVolume = 0.8f
    engine.sfxVolume = 0.8f

    engine.setScreenAudioContext(MusicScreenContext.GAMEPLAY)
    val gameplayGain = engine.computeEffectiveMusicGain()
    engine.setScreenAudioContext(MusicScreenContext.COMPLETION)
    val completionGain = engine.computeEffectiveMusicGain()
    engine.setScreenAudioContext(MusicScreenContext.MENU)
    val menuGain = engine.computeEffectiveMusicGain()
    engine.setScreenAudioContext(MusicScreenContext.PAUSED)
    val pausedGain = engine.computeEffectiveMusicGain()
    val sfxGain = engine.computeEffectiveSfxGain()

    assertTrue("Paused music gain ($pausedGain) < Menu gain ($menuGain)", pausedGain < menuGain)
    assertTrue("Menu music gain ($menuGain) < Gameplay gain ($gameplayGain)", menuGain < gameplayGain)
    assertTrue("Completion gain ($completionGain) < Gameplay gain ($gameplayGain)", completionGain < gameplayGain)
    assertTrue("Gameplay music ($gameplayGain) stays softer than SFX ($sfxGain)", gameplayGain < sfxGain)

    engine.startMusic()
    assertEquals(1, backend.musicTracksCreated.get())
    assertEquals(AudioLifecycleState.PLAYING, engine.currentLifecycleState)

    // Screen context / theme changes while music is active must not tear down or recreate the track
    engine.setScreenAudioContext(MusicScreenContext.GAMEPLAY)
    engine.setThemeAndIntensity(LevelTheme.TEMPLE_OF_LAST_LIGHT)
    engine.startMusic()
    assertEquals(1, backend.musicTracksCreated.get())

    engine.release()
    assertEquals(AudioLifecycleState.RELEASED, engine.currentLifecycleState)
  }

  @Test
  fun test03_mainMenuCartoonVistaAndCleanActionsDisplayed() {
    composeTestRule.onNodeWithTag("screen_main_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_logo_container").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_home_title")
        .assertIsDisplayed()
        .assertTextEquals("TROLL LEVEL: DIE AGAIN")
    composeTestRule.onNodeWithTag("button_tap_to_start").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_levels").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_characters").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_settings").assertIsDisplayed()

    // Main menu should remain uncluttered (no mode cards, rewards clutter, or campaign clutter)
    assertEquals(0, composeTestRule.onAllNodesWithText("CONTINUE").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("PLAY 1-1").fetchSemanticsNodes().size)

    // Navigate cleanly to Settings, Levels, and Runners and verify smooth back navigation
    composeTestRule.onNodeWithTag("button_settings").performClick()
    composeTestRule.onNodeWithTag("screen_settings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_settings_save").performClick()
    composeTestRule.onNodeWithTag("screen_main_menu").assertIsDisplayed()

    composeTestRule.onNodeWithTag("button_levels").performClick()
    composeTestRule.onNodeWithTag("screen_level_select").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_level_select_back").performClick()
    composeTestRule.onNodeWithTag("screen_main_menu").assertIsDisplayed()

    composeTestRule.onNodeWithTag("button_characters").performClick()
    composeTestRule.onNodeWithTag("screen_character_selection").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_character_selection_back").performClick()
    composeTestRule.onNodeWithTag("screen_main_menu").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w360dp-h640dp-port-xhdpi")
  fun test04_mainMenuCompactPortraitLayoutRendersCleanly() {
    composeTestRule.onNodeWithTag("screen_main_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_logo_container").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_home_title").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_tap_to_start").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_levels").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_characters").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_settings").assertIsDisplayed()
  }

  @Test
  fun test05_fiveWorldBackdropsRenderDistinctlyAcrossResolutions() {
    val renderer = ExpansionAtlasRenderer()
    val viewports = listOf(800 to 480, 1920 to 1080)

    for ((w, h) in viewports) {
      val topSamples = mutableSetOf<Int>()
      for (theme in LevelTheme.entries) {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        renderer.drawThemeBackdrop(
            canvas = canvas,
            theme = theme,
            viewW = w.toFloat(),
            viewH = h.toFloat(),
            cameraX = 320f,
            animTick = 45,
            levelSeed = 42L
        )
        val topPixel = bmp.getPixel(36, 20)
        val lowerHorizon = bmp.getPixel(36, (h * 0.85f).toInt())
        assertNotEquals("Backdrop top sky should not be pure black on ${w}x${h}", Color.BLACK, topPixel)
        assertNotEquals("Backdrop horizon should separate from top sky on ${w}x${h} ($theme)", topPixel, lowerHorizon)
        topSamples.add(topPixel)
      }
      assertEquals("All 5 world themes should keep distinct skies on ${w}x${h}", LevelTheme.entries.size, topSamples.size)
    }

    renderer.release()
  }
}
