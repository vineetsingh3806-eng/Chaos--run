package com.example.engine

import android.graphics.*
import com.example.data.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class AmbientEffectKind {
  SUN_MOTES,
  CRYSTAL_FIREFLIES,
  WARM_DUST,
  STORM_RAIN,
  FLOATING_LANTERNS
}

data class LevelAtmosphereProfile(
    val id: String,
    val label: String,
    val skyTop: Int,
    val skyMid: Int,
    val skyBottom: Int,
    val mistColor: Int,
    val ambientWashColor: Int,
    val ambientEffect: AmbientEffectKind,
    val ambientAccentColor: Int
)

/**
 * Zero-allocation Canvas Renderer for World 1 Expansion Levels and 200-level campaign atmospheres:
 * - Distinct atmospheric backdrops, lighting moods & ambient particles per level/theme
 * - SoundSwitchNode, ECHO_BRIDGE, SOUND_GATE, FALSE_PATH_WALL
 * - OrbitingPlatform (astrolabe stone slabs & spiked clockwork gears) & CollapsingPillar
 * - WaterCurrentZone, SLIPPERY_STONE, LightningHazard, Heavy Rain & Sky Flashes
 * - LevelRelic prism artifacts & Darkness Lantern radial cutout overlay
 */
class ExpansionAtlasRenderer {
  companion object {
    // Handcrafted signature atmospheres for Levels 1-5 (distinct mood, sky, lighting & ambient motion)
    val LEVEL_1_MORNING_CLEARING = LevelAtmosphereProfile(
        id = "l1_sunlit_morning_clearing",
        label = "Sunlit Morning Clearing",
        skyTop = 0xFF54BEF2.toInt(),
        skyMid = 0xFF9DE3FA.toInt(),
        skyBottom = 0xFFECFBF1.toInt(),
        mistColor = 0x33EEF9F0,
        ambientWashColor = 0x00000000,
        ambientEffect = AmbientEffectKind.SUN_MOTES,
        ambientAccentColor = 0x88FEF9C3.toInt()
    )
    val LEVEL_2_EMERALD_TWILIGHT = LevelAtmosphereProfile(
        id = "l2_emerald_twilight_hollow",
        label = "Emerald Twilight Hollow",
        skyTop = 0xFF225F7A.toInt(),
        skyMid = 0xFF4798B0.toInt(),
        skyBottom = 0xFFC2F0EE.toInt(),
        mistColor = 0x3AD5F7F5,
        ambientWashColor = 0x140E4A59,
        ambientEffect = AmbientEffectKind.CRYSTAL_FIREFLIES,
        ambientAccentColor = 0xAA67E8F9.toInt()
    )
    val LEVEL_3_GOLDEN_RUINS = LevelAtmosphereProfile(
        id = "l3_golden_sandstone_ruins",
        label = "Golden Hour Sandstone Ruins",
        skyTop = 0xFFD97848.toInt(),
        skyMid = 0xFFF2B37A.toInt(),
        skyBottom = 0xFFFEEDCA.toInt(),
        mistColor = 0x34FBF0D4,
        ambientWashColor = 0x12F59E0B,
        ambientEffect = AmbientEffectKind.WARM_DUST,
        ambientAccentColor = 0x88FDE68A.toInt()
    )
    val LEVEL_4_MONSOON_STORM = LevelAtmosphereProfile(
        id = "l4_stormy_monsoon_downpour",
        label = "Stormy Monsoon Downpour",
        skyTop = 0xFF2D4F72.toInt(),
        skyMid = 0xFF5D87A8.toInt(),
        skyBottom = 0xFFC9DFEA.toInt(),
        mistColor = 0x3EDAEBF2,
        ambientWashColor = 0x161E3A5F,
        ambientEffect = AmbientEffectKind.STORM_RAIN,
        ambientAccentColor = 0x7AE0F2FE.toInt()
    )
    val LEVEL_5_LANTERN_DUSK_TEMPLE = LevelAtmosphereProfile(
        id = "l5_lantern_dusk_temple",
        label = "Lantern-Lit Dusk Temple",
        skyTop = 0xFF363E8C.toInt(),
        skyMid = 0xFF7B69B8.toInt(),
        skyBottom = 0xFFF7CB94.toInt(),
        mistColor = 0x32FCE8BF,
        ambientWashColor = 0x14312E81,
        ambientEffect = AmbientEffectKind.FLOATING_LANTERNS,
        ambientAccentColor = 0xB8FDE047.toInt()
    )

    private val woodsVariants = arrayOf(
        LEVEL_1_MORNING_CLEARING,
        LevelAtmosphereProfile(
            id = "woods_golden_glade",
            label = "Golden Canopy Glade",
            skyTop = 0xFF4CA8D8.toInt(),
            skyMid = 0xFF9FD9CE.toInt(),
            skyBottom = 0xFFF8F2D6.toInt(),
            mistColor = 0x32F6F5DC,
            ambientWashColor = 0x10F59E0B,
            ambientEffect = AmbientEffectKind.SUN_MOTES,
            ambientAccentColor = 0x88FDE68A.toInt()
        ),
        LevelAtmosphereProfile(
            id = "woods_misty_dawn",
            label = "Misty Pine Dawn",
            skyTop = 0xFF4F92B8.toInt(),
            skyMid = 0xFF8CC9D8.toInt(),
            skyBottom = 0xFFDCF4EE.toInt(),
            mistColor = 0x38E2F6F0,
            ambientWashColor = 0x100F766E,
            ambientEffect = AmbientEffectKind.CRYSTAL_FIREFLIES,
            ambientAccentColor = 0x8899F6E4.toInt()
        )
    )

    private val cavernVariants = arrayOf(
        LEVEL_2_EMERALD_TWILIGHT,
        LevelAtmosphereProfile(
            id = "cavern_cobalt_grotto",
            label = "Cobalt Fissure Grotto",
            skyTop = 0xFF2B5288.toInt(),
            skyMid = 0xFF568CB8.toInt(),
            skyBottom = 0xFFCDE9F4.toInt(),
            mistColor = 0x38D5EEFA,
            ambientWashColor = 0x141E3A8A,
            ambientEffect = AmbientEffectKind.CRYSTAL_FIREFLIES,
            ambientAccentColor = 0x99BAE6FD.toInt()
        ),
        LevelAtmosphereProfile(
            id = "cavern_jade_mist",
            label = "Jade Echo Basin",
            skyTop = 0xFF2D767F.toInt(),
            skyMid = 0xFF63B4B8.toInt(),
            skyBottom = 0xFFD9F6EC.toInt(),
            mistColor = 0x36DDF7EE,
            ambientWashColor = 0x10115E59,
            ambientEffect = AmbientEffectKind.SUN_MOTES,
            ambientAccentColor = 0x99CCFBF1.toInt()
        )
    )

    private val ruinsVariants = arrayOf(
        LEVEL_3_GOLDEN_RUINS,
        LevelAtmosphereProfile(
            id = "ruins_sunlit_steppe",
            label = "Sunlit Sandstone Steppe",
            skyTop = 0xFF5EA7DC.toInt(),
            skyMid = 0xFFAAD7F4.toInt(),
            skyBottom = 0xFFF8E8C6.toInt(),
            mistColor = 0x30FAF0D7,
            ambientWashColor = 0x00000000,
            ambientEffect = AmbientEffectKind.WARM_DUST,
            ambientAccentColor = 0x80FEF3C7.toInt()
        ),
        LevelAtmosphereProfile(
            id = "ruins_crimson_dusk",
            label = "Amber Dusk Citadel",
            skyTop = 0xFFB85D58.toInt(),
            skyMid = 0xFFE69872.toInt(),
            skyBottom = 0xFFFCE2BA.toInt(),
            mistColor = 0x34FDE8C8,
            ambientWashColor = 0x149A3412,
            ambientEffect = AmbientEffectKind.WARM_DUST,
            ambientAccentColor = 0x99FDBA74.toInt()
        )
    )

    private val monsoonVariants = arrayOf(
        LEVEL_4_MONSOON_STORM,
        LevelAtmosphereProfile(
            id = "monsoon_coastal_breeze",
            label = "Coastal Monsoon Breeze",
            skyTop = 0xFF4F8AB2.toInt(),
            skyMid = 0xFF8BBCD4.toInt(),
            skyBottom = 0xFFDCEEF2.toInt(),
            mistColor = 0x3ADEEEF4,
            ambientWashColor = 0x0C0369A1,
            ambientEffect = AmbientEffectKind.STORM_RAIN,
            ambientAccentColor = 0x66E0F2FE.toInt()
        ),
        LevelAtmosphereProfile(
            id = "monsoon_silver_squall",
            label = "Silver Squall Crossing",
            skyTop = 0xFF3E6178.toInt(),
            skyMid = 0xFF729BAE.toInt(),
            skyBottom = 0xFFD3E6EB.toInt(),
            mistColor = 0x3ADAECEF,
            ambientWashColor = 0x14334155,
            ambientEffect = AmbientEffectKind.STORM_RAIN,
            ambientAccentColor = 0x72BAE6FD.toInt()
        )
    )

    private val templeVariants = arrayOf(
        LEVEL_5_LANTERN_DUSK_TEMPLE,
        LevelAtmosphereProfile(
            id = "temple_twilight_sanctum",
            label = "Twilight Sun Sanctum",
            skyTop = 0xFF5272C4.toInt(),
            skyMid = 0xFF9EB4E8.toInt(),
            skyBottom = 0xFFFADCA5.toInt(),
            mistColor = 0x2DFCE8BF,
            ambientWashColor = 0x0C3730A3,
            ambientEffect = AmbientEffectKind.FLOATING_LANTERNS,
            ambientAccentColor = 0xA8FDE68A.toInt()
        ),
        LevelAtmosphereProfile(
            id = "temple_saffron_horizon",
            label = "Saffron Horizon Spire",
            skyTop = 0xFF4B427E.toInt(),
            skyMid = 0xFF9D72A8.toInt(),
            skyBottom = 0xFFFCC89B.toInt(),
            mistColor = 0x32FDE0B8,
            ambientWashColor = 0x126D28D9,
            ambientEffect = AmbientEffectKind.FLOATING_LANTERNS,
            ambientAccentColor = 0xB0FBBF24.toInt()
        )
    )

    /**
     * Deterministic zero-allocation per-level atmosphere resolver.
     * Levels 1-5 receive distinct handcrafted atmospheres; Levels 6-200 vary across
     * multiple themed lighting/weather profiles based on order index and seed.
     */
    fun resolveAtmosphereProfile(
        theme: LevelTheme,
        levelOrderIndex: Int = 0,
        levelSeed: Long = 0L
    ): LevelAtmosphereProfile {
      when (levelOrderIndex) {
        1 -> return LEVEL_1_MORNING_CLEARING
        2 -> return LEVEL_2_EMERALD_TWILIGHT
        3 -> return LEVEL_3_GOLDEN_RUINS
        4 -> return LEVEL_4_MONSOON_STORM
        5 -> return LEVEL_5_LANTERN_DUSK_TEMPLE
      }
      val variants = when (theme) {
        LevelTheme.WHISPERING_WOODS -> woodsVariants
        LevelTheme.HOLLOW_OF_ECHOES -> cavernVariants
        LevelTheme.RUINS_OF_LOST_KING -> ruinsVariants
        LevelTheme.MONSOON_RUN -> monsoonVariants
        LevelTheme.TEMPLE_OF_LAST_LIGHT -> templeVariants
      }
      val rawIndex = if (levelOrderIndex > 0) {
        levelOrderIndex + ((levelSeed ushr 3) and 0x7FFL).toInt()
      } else {
        (levelSeed and 0x7FFFFFFFL).toInt()
      }
      val variantIdx = ((rawIndex % variants.size) + variants.size) % variants.size
      return variants[variantIdx]
    }
  }

  private val rectTemp = RectF()
  private val subRectTemp = RectF()
  private val pathTemp = Path()

  private val paintSky = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintMist = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintAmbientWash = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintSunHalo = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintSunCore = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintCloud = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintCloudShade = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintHillFar = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintHillMid = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintHillTrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = 2f
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val paintTreeTrunk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7B5B47.toInt() }
  private val paintTreeCanopy = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintTreeShade = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintSilhouette = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintSilhouetteShade = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintBgOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = 1.6f
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val paintValleyHaze = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintSunRay = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintDetailStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = 1.8f
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val paintAmberGlint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintGlow = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintFill = Paint(Paint.ANTI_ALIAS_FLAG)
  private val paintStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = 2.5f
    strokeCap = Paint.Cap.ROUND
  }
  private val paintDashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = 2.2f
    pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
  }
  private val paintOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = 0xFF0F172A.toInt()
    style = Paint.Style.STROKE
    strokeWidth = 2f
  }
  private val paintRain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = 0x66E0F2FE
    style = Paint.Style.STROKE
    strokeWidth = 1.9f
    strokeCap = Paint.Cap.ROUND
  }

  private val lanternCutoutShader = RadialGradient(
      0f,
      0f,
      250f,
      intArrayOf(0xFFFFFFFF.toInt(), 0xE6FFFFFF.toInt(), 0x55FFFFFF, 0x00FFFFFF),
      floatArrayOf(0f, 0.45f, 0.78f, 1f),
      Shader.TileMode.CLAMP
  )
  private val paintLanternCutout = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    shader = lanternCutoutShader
    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
  }
  private val paintWarmLanternGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = 0x26FDE68A
  }
  private val paintLightmap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    isFilterBitmap = true
  }
  private var lightmapBitmap: Bitmap? = null
  private var lightmapCanvas: Canvas? = null
  private var lightmapSrcRect = Rect()
  private var lightmapDstRect = RectF()

  private var cachedTheme: LevelTheme? = null
  private var cachedProfileId: String? = null
  private var cachedHeight: Float = -1f
  private var cachedBgShader: LinearGradient? = null
  private var cachedMistShader: LinearGradient? = null

  var lastRenderedAtmosphereProfile: LevelAtmosphereProfile? = null
    private set

  fun drawThemeBackdrop(
      canvas: Canvas,
      theme: LevelTheme,
      viewW: Float,
      viewH: Float,
      cameraX: Float,
      animTick: Int,
      levelSeed: Long = 0L,
      levelOrderIndex: Int = 0
  ) {
    if (viewW <= 0f || viewH <= 0f) return

    val profile = resolveAtmosphereProfile(theme, levelOrderIndex, levelSeed)
    lastRenderedAtmosphereProfile = profile

    if (cachedTheme != theme ||
        cachedProfileId != profile.id ||
        cachedHeight != viewH ||
        cachedBgShader == null ||
        cachedMistShader == null) {
      val skyColors = intArrayOf(profile.skyTop, profile.skyMid, profile.skyBottom)
      cachedBgShader = LinearGradient(0f, 0f, 0f, viewH, skyColors, floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
      cachedMistShader = LinearGradient(0f, viewH * 0.64f, 0f, viewH, intArrayOf(0x00FFFFFF, profile.mistColor), null, Shader.TileMode.CLAMP)
      cachedTheme = theme
      cachedProfileId = profile.id
      cachedHeight = viewH
      paintSky.shader = cachedBgShader
      paintMist.shader = cachedMistShader
    }
    canvas.drawRect(0f, 0f, viewW, viewH, paintSky)

    val seedHash = ((levelSeed xor (levelSeed ushr 16) xor (levelOrderIndex.toLong() * 313L)) * 2654435761L).let {
      ((it xor (it ushr 16)) and 0x7FFFFFFFL).toInt()
    }

    when (theme) {
      LevelTheme.WHISPERING_WOODS -> drawWoodsParallax(canvas, viewW, viewH, cameraX, animTick, seedHash)
      LevelTheme.HOLLOW_OF_ECHOES -> drawCavernParallax(canvas, viewW, viewH, cameraX, animTick, seedHash)
      LevelTheme.RUINS_OF_LOST_KING -> drawRuinsParallax(canvas, viewW, viewH, cameraX, animTick, seedHash)
      LevelTheme.MONSOON_RUN -> drawMonsoonParallax(canvas, viewW, viewH, cameraX, animTick, seedHash)
      LevelTheme.TEMPLE_OF_LAST_LIGHT -> drawTempleParallax(canvas, viewW, viewH, cameraX, animTick, seedHash)
    }

    // Subtle per-level mood tint wash (kept faint so foreground platforms, hazards & runners stay crisp)
    if (profile.ambientWashColor != 0) {
      paintAmbientWash.color = profile.ambientWashColor
      canvas.drawRect(0f, 0f, viewW, viewH, paintAmbientWash)
    }

    // Lightweight zero-allocation ambient particles reinforcing each level's distinct atmosphere
    drawAtmosphereAmbientLayer(canvas, profile, viewW, viewH, cameraX, animTick, seedHash)

    // Subtle ground-level atmospheric separation so foreground platforms, traps, and player pop cleanly
    canvas.drawRect(0f, viewH * 0.64f, viewW, viewH, paintMist)
  }

  private fun drawAtmosphereAmbientLayer(
      canvas: Canvas,
      profile: LevelAtmosphereProfile,
      viewW: Float,
      viewH: Float,
      cameraX: Float,
      animTick: Int,
      seed: Int
  ) {
    when (profile.ambientEffect) {
      AmbientEffectKind.SUN_MOTES -> {
        paintAmberGlint.color = profile.ambientAccentColor
        for (i in 0..5) {
          val px = ((viewW * (0.10f + i * 0.16f) - cameraX * 0.14f + sin(animTick * 0.025 + i * 1.3).toFloat() * 16f) % viewW + viewW) % viewW
          val py = viewH * (0.28f + (i % 3) * 0.14f) + cos(animTick * 0.03 + i).toFloat() * 10f
          canvas.drawCircle(px, py, 2.4f + (i % 2) * 1.1f, paintAmberGlint)
        }
      }
      AmbientEffectKind.CRYSTAL_FIREFLIES -> {
        for (i in 0..6) {
          val px = ((viewW * (0.08f + i * 0.14f) - cameraX * 0.18f + sin(animTick * 0.035 + i * 1.7 + seed).toFloat() * 18f) % viewW + viewW) % viewW
          val py = viewH * (0.26f + (i % 4) * 0.13f) + cos(animTick * 0.04 + i * 1.2).toFloat() * 12f
          val pulse = (110 + (sin(animTick * 0.08 + i * 1.9) * 85).toInt()).coerceIn(40, 210)
          paintAmberGlint.color = profile.ambientAccentColor
          paintAmberGlint.alpha = pulse / 3
          canvas.drawCircle(px, py, 7.5f, paintAmberGlint)
          paintAmberGlint.alpha = pulse
          canvas.drawCircle(px, py, 2.6f, paintAmberGlint)
        }
        paintAmberGlint.alpha = 255
      }
      AmbientEffectKind.WARM_DUST -> {
        paintAmberGlint.color = profile.ambientAccentColor
        for (i in 0..6) {
          val px = ((viewW * (0.06f + i * 0.14f) - cameraX * 0.16f - animTick * 0.45f) % viewW + viewW) % viewW
          val py = viewH * (0.34f + (i % 3) * 0.14f) + sin(animTick * 0.03 + i * 1.4).toFloat() * 9f
          canvas.drawCircle(px, py, 2.2f + (i % 3) * 0.6f, paintAmberGlint)
        }
      }
      AmbientEffectKind.STORM_RAIN -> {
        paintRain.color = profile.ambientAccentColor
        paintRain.strokeWidth = 1.6f
        for (i in 0..13) {
          val rx = ((viewW * ((i * 0.077f + (seed % 7) * 0.015f) % 1f) - cameraX * 0.22f - animTick * 2.8f) % viewW + viewW) % viewW
          val ry = ((viewH * ((i * 0.19f) % 1f) + animTick * 7.2f) % (viewH + 36f)) - 18f
          canvas.drawLine(rx, ry, rx - 7f, ry + 18f, paintRain)
        }
      }
      AmbientEffectKind.FLOATING_LANTERNS -> {
        for (i in 0..4) {
          val lx = ((viewW * (0.14f + i * 0.18f) - cameraX * 0.12f + sin(animTick * 0.02 + i * 1.5).toFloat() * 14f) % viewW + viewW) % viewW
          val ly = viewH * (0.58f - (i % 3) * 0.13f) - ((animTick * 0.22f + i * 37f) % (viewH * 0.28f))
          paintAmberGlint.color = 0x33FDE047
          canvas.drawCircle(lx, ly, 10f, paintAmberGlint)
          paintAmberGlint.color = profile.ambientAccentColor
          rectTemp.set(lx - 3.5f, ly - 5f, lx + 3.5f, ly + 5f)
          canvas.drawRoundRect(rectTemp, 2.5f, 2.5f, paintAmberGlint)
        }
      }
    }
  }

  private fun drawHandcraftedCloud(
      canvas: Canvas,
      cx: Float,
      cy: Float,
      scale: Float,
      variant: Int,
      fillColor: Int,
      shadeColor: Int
  ) {
    paintCloud.color = fillColor
    paintCloudShade.color = shadeColor
    when (variant % 3) {
      0 -> {
        // Wide flat-bottom cumulus
        rectTemp.set(cx - 34f * scale, cy + 1f * scale, cx + 34f * scale, cy + 17f * scale)
        canvas.drawRoundRect(rectTemp, 8f * scale, 8f * scale, paintCloudShade)
        rectTemp.set(cx - 32f * scale, cy - 2f * scale, cx + 32f * scale, cy + 14f * scale)
        canvas.drawRoundRect(rectTemp, 7f * scale, 7f * scale, paintCloud)
        canvas.drawCircle(cx - 18f * scale, cy - 3f * scale, 13f * scale, paintCloud)
        canvas.drawCircle(cx + 3f * scale, cy - 10f * scale, 18f * scale, paintCloud)
        canvas.drawCircle(cx + 21f * scale, cy - 2f * scale, 11f * scale, paintCloud)
      }
      1 -> {
        // Asymmetric twin puff drifting gently
        rectTemp.set(cx - 24f * scale, cy + 2f * scale, cx + 26f * scale, cy + 14f * scale)
        canvas.drawRoundRect(rectTemp, 6f * scale, 6f * scale, paintCloudShade)
        rectTemp.set(cx - 23f * scale, cy, cx + 25f * scale, cy + 12f * scale)
        canvas.drawRoundRect(rectTemp, 6f * scale, 6f * scale, paintCloud)
        canvas.drawCircle(cx - 8f * scale, cy - 5f * scale, 14f * scale, paintCloud)
        canvas.drawCircle(cx + 12f * scale, cy - 2f * scale, 10f * scale, paintCloud)
      }
      else -> {
        // Long wispy horizontal cloud band
        rectTemp.set(cx - 38f * scale, cy + 1f * scale, cx + 38f * scale, cy + 11f * scale)
        canvas.drawRoundRect(rectTemp, 5f * scale, 5f * scale, paintCloudShade)
        rectTemp.set(cx - 36f * scale, cy - 1f * scale, cx + 36f * scale, cy + 9f * scale)
        canvas.drawRoundRect(rectTemp, 5f * scale, 5f * scale, paintCloud)
        canvas.drawCircle(cx - 10f * scale, cy - 3f * scale, 11f * scale, paintCloud)
      }
    }
  }

  private fun drawOrganicRidgeLayer(
      canvas: Canvas,
      viewW: Float,
      viewH: Float,
      camX: Float,
      parallax: Float,
      span: Float,
      baseRatio: Float,
      fillColor: Int,
      rimColor: Int,
      heights: FloatArray,
      seedOffset: Int,
      mesaMode: Boolean = false
  ) {
    paintHillFar.color = fillColor
    paintHillTrim.color = rimColor
    val totalPattern = heights.size
    val worldOffset = camX * parallax + (seedOffset % span.toInt().coerceAtLeast(1))
    val firstTile = kotlin.math.floor(worldOffset / span).toInt() - 1
    val endTile = kotlin.math.ceil((worldOffset + viewW) / span).toInt() + 1
    val baseY = viewH * baseRatio

    pathTemp.reset()
    pathTemp.moveTo(-40f, viewH + 4f)
    var started = false
    for (tileIdx in firstTile..endTile) {
      val sx = tileIdx * span - worldOffset
      val hIdx = ((tileIdx + seedOffset) % totalPattern + totalPattern) % totalPattern
      val nextIdx = ((tileIdx + 1 + seedOffset) % totalPattern + totalPattern) % totalPattern
      val h0 = heights[hIdx]
      val h1 = heights[nextIdx]
      val shoulderY = baseY - (h0 + h1) * 0.16f
      val peakY = baseY - h0
      if (!started) {
        pathTemp.lineTo(sx, shoulderY)
        started = true
      }
      if (mesaMode) {
        val plateauW = span * (0.34f + (hIdx % 3) * 0.08f)
        val plateauStart = sx + span * 0.24f
        pathTemp.lineTo(plateauStart, peakY)
        pathTemp.lineTo(plateauStart + plateauW, peakY)
        pathTemp.lineTo(sx + span, shoulderY)
      } else {
        val peakShift = 0.36f + (hIdx % 3) * 0.14f
        pathTemp.quadTo(sx + span * peakShift, peakY, sx + span, shoulderY)
      }
    }
    pathTemp.lineTo(viewW + 40f, viewH + 4f)
    pathTemp.close()
    canvas.drawPath(pathTemp, paintHillFar)
    canvas.drawPath(pathTemp, paintHillTrim)
  }

  private fun drawWoodsParallax(
      canvas: Canvas,
      viewW: Float,
      viewH: Float,
      camX: Float,
      tick: Int,
      seed: Int
  ) {
    // Clean morning sun (subtle 2-ring warmth, placed per-level without heavy glow)
    val sunShift = (seed % 7) * 0.03f
    val sunX = viewW * (0.72f + sunShift * 0.5f) - ((camX * 0.015f) % 60f)
    val sunY = viewH * (0.17f + (seed % 3) * 0.025f)
    paintSunHalo.color = 0x38FDE68A
    canvas.drawCircle(sunX, sunY, 44f, paintSunHalo)
    paintSunCore.color = 0xFFFEF08A.toInt()
    canvas.drawCircle(sunX, sunY, 24f, paintSunCore)

    // Soft morning sunbeams filtering diagonally behind the canopy
    paintSunRay.color = 0x16FEF9C3
    for (r in 0..2) {
      val spread = (r - 1) * 44f
      pathTemp.reset()
      pathTemp.moveTo(sunX + spread * 0.25f - 10f, sunY + 12f)
      pathTemp.lineTo(sunX + spread * 0.25f + 16f, sunY + 12f)
      pathTemp.lineTo(sunX - 150f + spread * 1.4f, viewH * 0.72f)
      pathTemp.lineTo(sunX - 205f + spread * 1.4f, viewH * 0.72f)
      pathTemp.close()
      canvas.drawPath(pathTemp, paintSunRay)
    }

    // Hand-shaped drifting clouds at varied heights & scales
    val cloudSpan = 410f
    val cloudWorld = camX * 0.045f + tick * 0.09f + (seed % 190)
    val cStart = kotlin.math.floor(cloudWorld / cloudSpan).toInt() - 1
    val cEnd = kotlin.math.ceil((cloudWorld + viewW) / cloudSpan).toInt() + 1
    for (i in cStart..cEnd) {
      val idx = ((i + seed) % 5 + 5) % 5
      if (idx == 3) continue // Intentional sky breathing gap
      val cx = i * cloudSpan - cloudWorld + 110f + (idx * 37f % 70f)
      val cy = viewH * (0.12f + (idx % 3) * 0.055f)
      val scale = 0.78f + (idx % 3) * 0.16f
      drawHandcraftedCloud(canvas, cx, cy, scale, idx, 0xF0FFFFFF.toInt(), 0xFFD8EFF8.toInt())
    }

    // Far pale sage mountains (0.08x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.08f, span = 340f, baseRatio = 0.69f,
        fillColor = 0xFFA2D8CF.toInt(), rimColor = 0xFF88C4BC.toInt(),
        heights = floatArrayOf(82f, 118f, 64f, 102f, 74f),
        seedOffset = seed
    )

    // Subtle atmospheric valley mist separating far mountains & mid hills
    paintValleyHaze.color = 0x26E8F8F2
    canvas.drawRect(0f, viewH * 0.56f, viewW, viewH * 0.74f, paintValleyHaze)

    // Mid-far rolling meadow slopes (0.15x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.15f, span = 290f, baseRatio = 0.75f,
        fillColor = 0xFF79CA9E.toInt(), rimColor = 0xFF60B587.toInt(),
        heights = floatArrayOf(58f, 40f, 72f, 48f),
        seedOffset = seed + 3
    )

    // Tiny calm floating forest sun motes in the distant clearing
    paintAmberGlint.color = 0x55FEF9C3
    for (m in 0..3) {
      val mx = ((viewW * (0.18f + m * 0.22f) - camX * 0.19f + sin(tick * 0.025 + m * 1.4).toFloat() * 14f) % viewW + viewW) % viewW
      val my = viewH * (0.50f + (m % 2) * 0.08f) + cos(tick * 0.03 + m).toFloat() * 7f
      canvas.drawCircle(mx, my, 2.2f + (m % 2) * 0.8f, paintAmberGlint)
    }

    // Near grassy ridge + curated non-repeating woodland landmarks (0.24x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.24f, span = 260f, baseRatio = 0.82f,
        fillColor = 0xFF5BB783.toInt(), rimColor = 0xFF3E9866.toInt(),
        heights = floatArrayOf(38f, 26f, 46f, 30f),
        seedOffset = seed + 7
    )

    val propSpan = 310f
    val propWorld = camX * 0.24f + (seed % 211)
    val pStart = kotlin.math.floor(propWorld / propSpan).toInt() - 1
    val pEnd = kotlin.math.ceil((propWorld + viewW) / propSpan).toInt() + 1
    paintBgOutline.color = 0xFF2B6F50.toInt()

    for (slot in pStart..pEnd) {
      val pattern = ((slot + seed) % 5 + 5) % 5
      val baseX = slot * propSpan - propWorld + 90f + ((pattern * 29) % 55)
      val groundY = viewH * 0.79f + ((pattern % 3) - 1) * 7f
      when (pattern) {
        0 -> {
          // Layered broadleaf oak with forked trunk & subtle ground shadow
          paintSilhouetteShade.color = 0x44245C40
          rectTemp.set(baseX - 24f, groundY + 4f, baseX + 26f, groundY + 12f)
          canvas.drawOval(rectTemp, paintSilhouetteShade)

          paintTreeTrunk.color = 0xFF7A5641.toInt()
          rectTemp.set(baseX - 6f, groundY - 58f, baseX + 6f, groundY + 8f)
          canvas.drawRoundRect(rectTemp, 3f, 3f, paintTreeTrunk)
          canvas.drawRoundRect(rectTemp, 3f, 3f, paintBgOutline)
          // Side branch
          canvas.drawLine(baseX + 2f, groundY - 34f, baseX + 16f, groundY - 46f, paintTreeTrunk.apply { strokeWidth = 5f })

          paintTreeShade.color = 0xFF369265.toInt()
          canvas.drawCircle(baseX - 16f, groundY - 52f, 18f, paintTreeShade)
          canvas.drawCircle(baseX + 17f, groundY - 54f, 16f, paintTreeShade)
          paintTreeCanopy.color = 0xFF47AB77.toInt()
          canvas.drawCircle(baseX, groundY - 68f, 24f, paintTreeCanopy)
          canvas.drawCircle(baseX - 13f, groundY - 58f, 15f, paintTreeCanopy)
          canvas.drawCircle(baseX + 14f, groundY - 59f, 14f, paintTreeCanopy)
          canvas.drawCircle(baseX, groundY - 68f, 24f, paintBgOutline)
        }
        1 -> {
          // Twin slender pines of unequal heights + mossy stone
          for (p in 0..1) {
            val px = baseX + (if (p == 0) -18f else 22f)
            val ph = if (p == 0) 64f else 48f
            paintTreeTrunk.color = 0xFF6B4C3B.toInt()
            rectTemp.set(px - 3.5f, groundY - 14f, px + 3.5f, groundY + 6f)
            canvas.drawRoundRect(rectTemp, 2f, 2f, paintTreeTrunk)

            paintTreeCanopy.color = if (p == 0) 0xFF358A63.toInt() else 0xFF3E9B70.toInt()
            pathTemp.reset()
            pathTemp.moveTo(px, groundY - ph - 16f)
            pathTemp.lineTo(px + 18f, groundY - 12f)
            pathTemp.lineTo(px - 18f, groundY - 12f)
            pathTemp.close()
            canvas.drawPath(pathTemp, paintTreeCanopy)
            canvas.drawPath(pathTemp, paintBgOutline)
          }
        }
        2 -> {
          // Wild meadow shrub cluster + weathered wooden trail post
          paintTreeCanopy.color = 0xFF45A874.toInt()
          canvas.drawCircle(baseX - 10f, groundY - 4f, 13f, paintTreeCanopy)
          canvas.drawCircle(baseX + 8f, groundY - 2f, 11f, paintTreeCanopy)
          canvas.drawCircle(baseX - 10f, groundY - 4f, 13f, paintBgOutline)

          paintTreeTrunk.color = 0xFF836148.toInt()
          rectTemp.set(baseX + 26f, groundY - 24f, baseX + 32f, groundY + 6f)
          canvas.drawRoundRect(rectTemp, 2f, 2f, paintTreeTrunk)
          rectTemp.set(baseX + 20f, groundY - 22f, baseX + 39f, groundY - 14f)
          canvas.drawRoundRect(rectTemp, 2f, 2f, paintTreeTrunk)
          canvas.drawRoundRect(rectTemp, 2f, 2f, paintBgOutline)
        }
        3 -> {
          // Open grassy clearing with one small round bush (clean visual breathing room)
          paintTreeShade.color = 0xFF48A976.toInt()
          canvas.drawCircle(baseX + 12f, groundY + 2f, 12f, paintTreeShade)
          canvas.drawCircle(baseX + 12f, groundY + 2f, 12f, paintBgOutline)
        }
        else -> {
          // Curved birch/sapling + low pebble mound
          paintTreeTrunk.color = 0xFF9C846E.toInt()
          rectTemp.set(baseX - 3.5f, groundY - 42f, baseX + 3.5f, groundY + 6f)
          canvas.drawRoundRect(rectTemp, 3f, 3f, paintTreeTrunk)
          paintTreeCanopy.color = 0xFF56BA85.toInt()
          canvas.drawCircle(baseX, groundY - 48f, 17f, paintTreeCanopy)
          canvas.drawCircle(baseX, groundY - 48f, 17f, paintBgOutline)
        }
      }
    }
  }

  private fun drawCavernParallax(
      canvas: Canvas,
      viewW: Float,
      viewH: Float,
      camX: Float,
      tick: Int,
      seed: Int
  ) {
    // Subterranean sunlit fissure grotto — upper limestone overhang framing bright mist valley
    val canyonShift = ((seed % 5) - 2) * 0.03f
    val fissureX = viewW * (0.68f + canyonShift) - ((camX * 0.015f) % 50f)
    val fissureY = viewH * 0.22f
    paintSunHalo.color = 0x38CCFBF1
    canvas.drawCircle(fissureX, fissureY, 40f, paintSunHalo)
    paintSunCore.color = 0xFFECFEFF.toInt()
    canvas.drawCircle(fissureX, fissureY, 19f, paintSunCore)

    // Soft diagonal sunlit fissure shafts descending into the echo cavern
    paintSunRay.color = 0x16ECFEFF
    for (r in 0..1) {
      val shift = r * 52f
      pathTemp.reset()
      pathTemp.moveTo(fissureX - 18f + shift * 0.3f, fissureY + 8f)
      pathTemp.lineTo(fissureX + 12f + shift * 0.3f, fissureY + 8f)
      pathTemp.lineTo(fissureX - 110f + shift, viewH * 0.76f)
      pathTemp.lineTo(fissureX - 160f + shift, viewH * 0.76f)
      pathTemp.close()
      canvas.drawPath(pathTemp, paintSunRay)
    }

    // Upper cavern rock strata silhouette with stalactites along ceiling (0.14x parallax)
    paintSilhouette.color = 0xFF3A7B92.toInt()
    paintBgOutline.color = 0xFF28586B.toInt()
    val ceilSpan = 260f
    val ceilWorld = camX * 0.14f + (seed % 170)
    val cStart = kotlin.math.floor(ceilWorld / ceilSpan).toInt() - 1
    val cEnd = kotlin.math.ceil((ceilWorld + viewW) / ceilSpan).toInt() + 1
    pathTemp.reset()
    pathTemp.moveTo(-40f, -4f)
    for (i in cStart..cEnd) {
      val sx = i * ceilSpan - ceilWorld
      val v = ((i + seed) % 4 + 4) % 4
      val baseRoof = viewH * (0.07f + (v % 2) * 0.03f)
      pathTemp.lineTo(sx, baseRoof)
      pathTemp.lineTo(sx + ceilSpan * 0.34f, baseRoof + 24f + v * 7f)
      pathTemp.lineTo(sx + ceilSpan * 0.56f, baseRoof + 6f)
      pathTemp.lineTo(sx + ceilSpan * 0.80f, baseRoof + 18f + ((v + 1) % 3) * 8f)
    }
    pathTemp.lineTo(viewW + 40f, -4f)
    pathTemp.close()
    canvas.drawPath(pathTemp, paintSilhouette)
    canvas.drawPath(pathTemp, paintBgOutline)

    // Far limestone canyon walls (0.10x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.10f, span = 330f, baseRatio = 0.67f,
        fillColor = 0xFF77BDCE.toInt(), rimColor = 0xFF5EA6B9.toInt(),
        heights = floatArrayOf(108f, 76f, 126f, 88f),
        seedOffset = seed + 2,
        mesaMode = true
    )

    paintValleyHaze.color = 0x24CCFBF1
    canvas.drawRect(0f, viewH * 0.56f, viewW, viewH * 0.74f, paintValleyHaze)

    // Mid-far turquoise grotto terraces (0.17x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.17f, span = 280f, baseRatio = 0.76f,
        fillColor = 0xFF5BA7BC.toInt(), rimColor = 0xFF458DA3.toInt(),
        heights = floatArrayOf(62f, 44f, 74f, 52f),
        seedOffset = seed + 5
    )

    // Curated grotto formations: stone archways, tapered crystal clusters & shrine steps (0.26x)
    val propSpan = 340f
    val propWorld = camX * 0.26f + (seed % 233)
    val pStart = kotlin.math.floor(propWorld / propSpan).toInt() - 1
    val pEnd = kotlin.math.ceil((propWorld + viewW) / propSpan).toInt() + 1
    paintBgOutline.color = 0xFF2D6C80.toInt()

    for (slot in pStart..pEnd) {
      val pattern = ((slot + seed) % 4 + 4) % 4
      val baseX = slot * propSpan - propWorld + 70f + ((pattern * 31) % 60)
      val groundY = viewH * 0.77f + (pattern % 2) * 10f
      when (pattern) {
        0 -> {
          // Grounded curved limestone natural arch spanning down to ground
          paintSilhouette.color = 0xFF478EA6.toInt()
          pathTemp.reset()
          pathTemp.moveTo(baseX - 42f, viewH + 4f)
          pathTemp.lineTo(baseX - 38f, groundY - 56f)
          pathTemp.quadTo(baseX, groundY - 88f, baseX + 38f, groundY - 56f)
          pathTemp.lineTo(baseX + 42f, viewH + 4f)
          pathTemp.lineTo(baseX + 20f, viewH + 4f)
          pathTemp.lineTo(baseX + 18f, groundY - 48f)
          pathTemp.quadTo(baseX, groundY - 66f, baseX - 18f, groundY - 48f)
          pathTemp.lineTo(baseX - 20f, viewH + 4f)
          pathTemp.close()
          canvas.drawPath(pathTemp, paintSilhouette)
          canvas.drawPath(pathTemp, paintBgOutline)
        }
        1 -> {
          // Grounded faceted mineral spire cluster nestled on stone ledge
          paintSilhouette.color = 0xFF4596AD.toInt()
          rectTemp.set(baseX - 28f, groundY - 12f, baseX + 28f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 6f, 6f, paintSilhouette)

          paintFill.color = 0xFF7EE0DC.toInt()
          pathTemp.reset()
          pathTemp.moveTo(baseX - 14f, groundY - 10f)
          pathTemp.lineTo(baseX - 5f, groundY - 48f)
          pathTemp.lineTo(baseX + 4f, groundY - 10f)
          pathTemp.close()
          canvas.drawPath(pathTemp, paintFill)
          canvas.drawPath(pathTemp, paintBgOutline)

          paintFill.color = 0xFF5DC4C4.toInt()
          pathTemp.reset()
          pathTemp.moveTo(baseX + 2f, groundY - 10f)
          pathTemp.lineTo(baseX + 14f, groundY - 34f)
          pathTemp.lineTo(baseX + 20f, groundY - 10f)
          pathTemp.close()
          canvas.drawPath(pathTemp, paintFill)
          canvas.drawPath(pathTemp, paintBgOutline)

          val shimmer = 95 + (sin(tick * 0.06 + slot) * 45).toInt()
          paintAmberGlint.color = 0xFFE0FFFF.toInt()
          paintAmberGlint.alpha = shimmer.coerceIn(50, 160)
          canvas.drawCircle(baseX - 5f, groundY - 37f, 2.8f, paintAmberGlint)
          paintAmberGlint.alpha = 255
        }
        2 -> {
          // Distant carved echo shrine plinth grounded into ridge
          paintSilhouette.color = 0xFF478DA4.toInt()
          rectTemp.set(baseX - 24f, groundY - 40f, baseX + 24f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintSilhouette)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintBgOutline)
          paintSilhouetteShade.color = 0xFF346D80.toInt()
          rectTemp.set(baseX - 10f, groundY - 26f, baseX + 10f, groundY + 6f)
          canvas.drawRoundRect(rectTemp, 6f, 6f, paintSilhouetteShade)
        }
        else -> {
          // Quiet open grotto ridge with stepped limestone boulders
          paintSilhouette.color = 0xFF4B94AC.toInt()
          rectTemp.set(baseX - 20f, groundY - 14f, baseX + 18f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 7f, 7f, paintSilhouette)
          canvas.drawRoundRect(rectTemp, 7f, 7f, paintBgOutline)
        }
      }
    }
  }

  private fun drawRuinsParallax(
      canvas: Canvas,
      viewW: Float,
      viewH: Float,
      camX: Float,
      tick: Int,
      seed: Int
  ) {
    // Warm sandstone steppe sun
    val sunX = viewW * (0.76f - (seed % 4) * 0.04f) - ((camX * 0.015f) % 60f)
    val sunY = viewH * 0.19f
    paintSunHalo.color = 0x3BFDE68A
    canvas.drawCircle(sunX, sunY, 46f, paintSunHalo)
    paintSunCore.color = 0xFFFEF08A.toInt()
    canvas.drawCircle(sunX, sunY, 26f, paintSunCore)

    val cloudSpan = 450f
    val cloudWorld = camX * 0.05f + tick * 0.08f + (seed % 160)
    val cStart = kotlin.math.floor(cloudWorld / cloudSpan).toInt() - 1
    val cEnd = kotlin.math.ceil((cloudWorld + viewW) / cloudSpan).toInt() + 1
    for (i in cStart..cEnd) {
      val idx = ((i + seed) % 4 + 4) % 4
      if (idx == 2) continue
      val cx = i * cloudSpan - cloudWorld + 120f + idx * 28f
      val cy = viewH * (0.14f + (idx % 2) * 0.06f)
      drawHandcraftedCloud(canvas, cx, cy, 0.85f + (idx % 2) * 0.15f, idx + 1, 0xECFFFBEB.toInt(), 0xFFF3E2B8.toInt())
    }

    // Distant soaring steppe birds (calm V silhouettes)
    paintDetailStroke.color = 0xAA8C6B53.toInt()
    paintDetailStroke.strokeWidth = 1.6f
    for (b in 0..1) {
      val bx = ((viewW * (0.26f + b * 0.14f) - camX * 0.03f + tick * 0.14f + (seed % 70)) % (viewW + 80f)) - 40f
      val by = viewH * (0.21f + b * 0.045f) + sin(tick * 0.05 + b).toFloat() * 3f
      val wing = 5f + (b % 2) * 1.5f
      pathTemp.reset()
      pathTemp.moveTo(bx - wing, by - 2f)
      pathTemp.quadTo(bx - wing * 0.45f, by - 4.5f, bx, by)
      pathTemp.quadTo(bx + wing * 0.45f, by - 4.5f, bx + wing, by - 2f)
      canvas.drawPath(pathTemp, paintDetailStroke)
    }

    // Flat-topped sandstone mesas (0.09x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.09f, span = 380f, baseRatio = 0.69f,
        fillColor = 0xFFE9C7A3.toInt(), rimColor = 0xFFD4AC84.toInt(),
        heights = floatArrayOf(96f, 64f, 114f, 76f),
        seedOffset = seed + 1,
        mesaMode = true
    )

    paintValleyHaze.color = 0x28FAF0D7
    canvas.drawRect(0f, viewH * 0.56f, viewW, viewH * 0.74f, paintValleyHaze)

    // Mid rolling desert dunes (0.16x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.16f, span = 330f, baseRatio = 0.76f,
        fillColor = 0xFFDFAC84.toInt(), rimColor = 0xFFC79067.toInt(),
        heights = floatArrayOf(54f, 36f, 66f, 44f),
        seedOffset = seed + 4
    )

    // Hand-placed weathered kingdom ruins: broken pillars, intact stone archway, olive shrub (0.27x)
    val propSpan = 350f
    val propWorld = camX * 0.27f + (seed % 241)
    val pStart = kotlin.math.floor(propWorld / propSpan).toInt() - 1
    val pEnd = kotlin.math.ceil((propWorld + viewW) / propSpan).toInt() + 1
    paintBgOutline.color = 0xFF8C5A40.toInt()

    for (slot in pStart..pEnd) {
      val pattern = ((slot + seed) % 5 + 5) % 5
      val baseX = slot * propSpan - propWorld + 80f + ((pattern * 37) % 50)
      val groundY = viewH * 0.76f + (pattern % 2) * 8f
      paintSilhouette.color = 0xFFC88B6E.toInt()
      paintSilhouetteShade.color = 0xFFB07257.toInt()
      when (pattern) {
        0 -> {
          // Broken asymmetric twin columns + fallen cap block + subtle masonry lines
          rectTemp.set(baseX - 24f, groundY - 76f, baseX - 2f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintSilhouette)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintBgOutline)
          canvas.drawLine(baseX - 22f, groundY - 46f, baseX - 4f, groundY - 46f, paintBgOutline)
          rectTemp.set(baseX + 22f, groundY - 40f, baseX + 44f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintSilhouette)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintBgOutline)
          rectTemp.set(baseX + 52f, groundY - 12f, baseX + 74f, groundY + 6f)
          canvas.drawRoundRect(rectTemp, 3f, 3f, paintSilhouetteShade)
          canvas.drawRoundRect(rectTemp, 3f, 3f, paintBgOutline)
        }
        1 -> {
          // Intact sandstone triumphal gateway silhouette
          rectTemp.set(baseX - 44f, groundY - 72f, baseX + 44f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 5f, 5f, paintSilhouette)
          canvas.drawRoundRect(rectTemp, 5f, 5f, paintBgOutline)
          rectTemp.set(baseX - 50f, groundY - 82f, baseX + 50f, groundY - 68f)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintSilhouetteShade)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintBgOutline)
          // Hollow sky-lit inner doorway
          paintFill.color = 0xFFF2D8AE.toInt()
          rectTemp.set(baseX - 18f, groundY - 48f, baseX + 18f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 16f, 16f, paintFill)
        }
        2 -> {
          // Low ruined stone parapet + dry desert olive tree
          rectTemp.set(baseX - 34f, groundY - 18f, baseX + 16f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 3f, 3f, paintSilhouette)
          canvas.drawRoundRect(rectTemp, 3f, 3f, paintBgOutline)

          paintTreeTrunk.color = 0xFF8C6349.toInt()
          rectTemp.set(baseX + 26f, groundY - 36f, baseX + 33f, groundY + 6f)
          canvas.drawRoundRect(rectTemp, 2f, 2f, paintTreeTrunk)
          paintTreeCanopy.color = 0xFF8AA87A.toInt()
          canvas.drawCircle(baseX + 29f, groundY - 42f, 15f, paintTreeCanopy)
          canvas.drawCircle(baseX + 18f, groundY - 36f, 11f, paintTreeCanopy)
          canvas.drawCircle(baseX + 29f, groundY - 42f, 15f, paintBgOutline)
        }
        3 -> {
          // Weathered milestone obelisk
          pathTemp.reset()
          pathTemp.moveTo(baseX, groundY - 58f)
          pathTemp.lineTo(baseX + 12f, groundY - 42f)
          pathTemp.lineTo(baseX + 15f, viewH + 4f)
          pathTemp.lineTo(baseX - 15f, viewH + 4f)
          pathTemp.lineTo(baseX - 12f, groundY - 42f)
          pathTemp.close()
          canvas.drawPath(pathTemp, paintSilhouette)
          canvas.drawPath(pathTemp, paintBgOutline)
        }
        else -> {
          // Open sunlit dune slope for clean negative space
          rectTemp.set(baseX - 18f, groundY - 10f, baseX + 22f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 6f, 6f, paintSilhouetteShade)
        }
      }
    }
  }

  private fun drawMonsoonParallax(
      canvas: Canvas,
      viewW: Float,
      viewH: Float,
      camX: Float,
      tick: Int,
      seed: Int
  ) {
    // Pale sunlit break behind breezy coastal monsoon clouds
    val sunX = viewW * (0.78f - (seed % 3) * 0.04f) - ((camX * 0.015f) % 60f)
    val sunY = viewH * 0.17f
    paintSunHalo.color = 0x35FEF9C3
    canvas.drawCircle(sunX, sunY, 38f, paintSunHalo)
    paintSunCore.color = 0xFFFEF08A.toInt()
    canvas.drawCircle(sunX, sunY, 20f, paintSunCore)

    // Sweeping wind-stretched clouds drifting steadily
    val cloudSpan = 350f
    val cloudWorld = camX * 0.07f + tick * 0.18f + (seed % 140)
    val cStart = kotlin.math.floor(cloudWorld / cloudSpan).toInt() - 1
    val cEnd = kotlin.math.ceil((cloudWorld + viewW) / cloudSpan).toInt() + 1
    for (i in cStart..cEnd) {
      val idx = ((i + seed) % 4 + 4) % 4
      val cx = i * cloudSpan - cloudWorld + 110f + idx * 18f
      val cy = viewH * (0.12f + (idx % 3) * 0.05f)
      drawHandcraftedCloud(canvas, cx, cy, 0.92f + (idx % 2) * 0.18f, 2, 0xE6EEF7FC.toInt(), 0xFFC5DFEB.toInt())
    }

    // Crisp coastal mountain peaks (0.10x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.10f, span = 340f, baseRatio = 0.67f,
        fillColor = 0xFF83B8CE.toInt(), rimColor = 0xFF6B9FB6.toInt(),
        heights = floatArrayOf(112f, 78f, 134f, 90f, 70f),
        seedOffset = seed + 2
    )

    // Breezy sea-mist band separating coastal peaks & mid hills
    paintValleyHaze.color = 0x26E0F2FE
    canvas.drawRect(0f, viewH * 0.56f, viewW, viewH * 0.74f, paintValleyHaze)

    // Rolling jade monsoon hillside (0.18x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.18f, span = 300f, baseRatio = 0.75f,
        fillColor = 0xFF60B0B4.toInt(), rimColor = 0xFF49979C.toInt(),
        heights = floatArrayOf(64f, 44f, 74f, 52f),
        seedOffset = seed + 6
    )

    // Curated stone viaduct bridges, wind-bent bamboo & trail lantern shrines (0.28x)
    val propSpan = 360f
    val propWorld = camX * 0.28f + (seed % 251)
    val pStart = kotlin.math.floor(propWorld / propSpan).toInt() - 1
    val pEnd = kotlin.math.ceil((propWorld + viewW) / propSpan).toInt() + 1
    paintBgOutline.color = 0xFF336D82.toInt()

    for (slot in pStart..pEnd) {
      val pattern = ((slot + seed) % 4 + 4) % 4
      val baseX = slot * propSpan - propWorld + 85f + ((pattern * 23) % 45)
      val groundY = viewH * 0.75f + (pattern % 2) * 8f
      when (pattern) {
        0 -> {
          // Curved stone viaduct span grounded solidly
          paintSilhouette.color = 0xFF518FA8.toInt()
          pathTemp.reset()
          pathTemp.moveTo(baseX - 74f, viewH + 4f)
          pathTemp.lineTo(baseX - 74f, groundY - 46f)
          pathTemp.lineTo(baseX + 74f, groundY - 46f)
          pathTemp.lineTo(baseX + 74f, viewH + 4f)
          pathTemp.lineTo(baseX + 46f, viewH + 4f)
          pathTemp.lineTo(baseX + 46f, groundY - 12f)
          pathTemp.quadTo(baseX + 24f, groundY - 32f, baseX + 8f, groundY - 12f)
          pathTemp.lineTo(baseX + 8f, viewH + 4f)
          pathTemp.lineTo(baseX - 8f, viewH + 4f)
          pathTemp.lineTo(baseX - 8f, groundY - 12f)
          pathTemp.quadTo(baseX - 24f, groundY - 32f, baseX - 46f, groundY - 12f)
          pathTemp.lineTo(baseX - 46f, viewH + 4f)
          pathTemp.close()
          canvas.drawPath(pathTemp, paintSilhouette)
          canvas.drawPath(pathTemp, paintBgOutline)
        }
        1 -> {
          // Wind-leaning bamboo grove (gentle breeze tilt, crisp leaves)
          val sway = (sin(tick * 0.04 + slot) * 2.5f).toFloat()
          paintTreeTrunk.color = 0xFF459A84.toInt()
          paintTreeTrunk.strokeWidth = 4.5f
          for (b in -1..1) {
            val bx = baseX + b * 14f
            val topY = groundY - (56f + ((b + 1) % 2) * 14f)
            canvas.drawLine(bx, groundY + 14f, bx + 10f + sway, topY, paintTreeTrunk)
            paintTreeCanopy.color = 0xFF59B496.toInt()
            canvas.drawCircle(bx + 12f + sway, topY, 9f, paintTreeCanopy)
            canvas.drawCircle(bx + 4f + sway, topY + 12f, 7f, paintTreeCanopy)
          }
        }
        2 -> {
          // Weathered peaked-roof wooden shelter / trail shrine with warm shelter lantern
          paintSilhouette.color = 0xFF4D899E.toInt()
          rectTemp.set(baseX - 18f, groundY - 26f, baseX - 12f, viewH + 4f)
          canvas.drawRect(rectTemp, paintSilhouette)
          rectTemp.set(baseX + 12f, groundY - 26f, baseX + 18f, viewH + 4f)
          canvas.drawRect(rectTemp, paintSilhouette)
          pathTemp.reset()
          pathTemp.moveTo(baseX - 30f, groundY - 24f)
          pathTemp.lineTo(baseX, groundY - 46f)
          pathTemp.lineTo(baseX + 30f, groundY - 24f)
          pathTemp.close()
          canvas.drawPath(pathTemp, paintSilhouette)
          canvas.drawPath(pathTemp, paintBgOutline)

          paintAmberGlint.color = 0xAAFEF08A.toInt()
          canvas.drawCircle(baseX, groundY - 17f, 4f, paintAmberGlint)
        }
        else -> {
          // Open breezy slope
          paintSilhouetteShade.color = 0xFF539AA3.toInt()
          canvas.drawCircle(baseX, groundY + 4f, 13f, paintSilhouetteShade)
        }
      }
    }
  }

  private fun drawTempleParallax(
      canvas: Canvas,
      viewW: Float,
      viewH: Float,
      camX: Float,
      tick: Int,
      seed: Int
  ) {
    // Low golden-hour sanctuary sun resting calmly behind mountain silhouette
    val sunX = viewW * (0.74f - (seed % 4) * 0.04f) - ((camX * 0.015f) % 60f)
    val sunY = viewH * 0.36f
    paintSunHalo.color = 0x3DFDE68A
    canvas.drawCircle(sunX, sunY, 56f, paintSunHalo)
    paintSunCore.color = 0xFFFEEBA0.toInt()
    canvas.drawCircle(sunX, sunY, 32f, paintSunCore)

    // Soft fan of warm amber sanctuary sunset rays
    paintSunRay.color = 0x15FDE68A
    for (r in -1..1) {
      pathTemp.reset()
      pathTemp.moveTo(sunX - 10f, sunY)
      pathTemp.lineTo(sunX + 10f, sunY)
      pathTemp.lineTo(sunX + r * 145f + 56f, viewH * 0.72f)
      pathTemp.lineTo(sunX + r * 145f - 28f, viewH * 0.72f)
      pathTemp.close()
      canvas.drawPath(pathTemp, paintSunRay)
    }

    val cloudSpan = 430f
    val cloudWorld = camX * 0.045f + tick * 0.08f + (seed % 180)
    val cStart = kotlin.math.floor(cloudWorld / cloudSpan).toInt() - 1
    val cEnd = kotlin.math.ceil((cloudWorld + viewW) / cloudSpan).toInt() + 1
    for (i in cStart..cEnd) {
      val idx = ((i + seed) % 4 + 4) % 4
      if (idx == 1) continue
      val cx = i * cloudSpan - cloudWorld + 115f + idx * 24f
      val cy = viewH * (0.13f + (idx % 2) * 0.06f)
      drawHandcraftedCloud(canvas, cx, cy, 0.88f, idx, 0xE8FFF5E1.toInt(), 0xFFF3D4B0.toInt())
    }

    // Far twilight indigo ridges (0.10x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.10f, span = 370f, baseRatio = 0.68f,
        fillColor = 0xFF9894D6.toInt(), rimColor = 0xFF7D79BD.toInt(),
        heights = floatArrayOf(102f, 72f, 118f, 84f),
        seedOffset = seed + 3
    )

    // Golden-rose sanctuary haze band separating far mountain ridges & dusk terraces
    paintValleyHaze.color = 0x24FCE8BF
    canvas.drawRect(0f, viewH * 0.56f, viewW, viewH * 0.74f, paintValleyHaze)

    // Mid-far dusk violet terraced hills (0.18x)
    drawOrganicRidgeLayer(
        canvas, viewW, viewH, camX,
        parallax = 0.18f, span = 320f, baseRatio = 0.76f,
        fillColor = 0xFF8379C2.toInt(), rimColor = 0xFF6B62AB.toInt(),
        heights = floatArrayOf(58f, 40f, 68f, 46f),
        seedOffset = seed + 5
    )

    // Grounded sanctuary architecture: tiered pagoda, colonnade dome, temple gate, cypress terrace (0.28x)
    val propSpan = 360f
    val propWorld = camX * 0.28f + (seed % 263)
    val pStart = kotlin.math.floor(propWorld / propSpan).toInt() - 1
    val pEnd = kotlin.math.ceil((propWorld + viewW) / propSpan).toInt() + 1
    paintBgOutline.color = 0xFF4F468A.toInt()

    for (slot in pStart..pEnd) {
      val pattern = ((slot + seed) % 4 + 4) % 4
      val baseX = slot * propSpan - propWorld + 85f + ((pattern * 29) % 48)
      val groundY = viewH * 0.75f + (pattern % 2) * 8f
      paintSilhouette.color = 0xFF7165B0.toInt()
      paintSilhouetteShade.color = 0xFF5D5299.toInt()
      val glowPulse = 140 + (sin(tick * 0.05 + slot) * 45).toInt()
      when (pattern) {
        0 -> {
          // Grounded tiered sanctuary pagoda resting on wide stone plinth + warm shrine lantern glow
          rectTemp.set(baseX - 38f, groundY - 12f, baseX + 38f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintSilhouetteShade)
          rectTemp.set(baseX - 24f, groundY - 62f, baseX + 24f, groundY - 10f)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintSilhouette)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintBgOutline)
          // Lower & upper curved eaves
          for (tier in 0..1) {
            val ey = groundY - 36f - tier * 26f
            val ew = if (tier == 0) 38f else 28f
            pathTemp.reset()
            pathTemp.moveTo(baseX - ew, ey)
            pathTemp.lineTo(baseX, ey - 16f)
            pathTemp.lineTo(baseX + ew, ey)
            pathTemp.close()
            canvas.drawPath(pathTemp, paintSilhouetteShade)
            canvas.drawPath(pathTemp, paintBgOutline)
          }
          paintAmberGlint.color = 0xFFFDE047.toInt()
          paintAmberGlint.alpha = glowPulse.coerceIn(90, 210)
          canvas.drawCircle(baseX, groundY - 22f, 4.2f, paintAmberGlint)
          paintAmberGlint.alpha = 255
        }
        1 -> {
          // Grounded temple dome seated firmly atop wide carved terrace
          rectTemp.set(baseX - 42f, groundY - 34f, baseX + 42f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 5f, 5f, paintSilhouette)
          canvas.drawRoundRect(rectTemp, 5f, 5f, paintBgOutline)
          rectTemp.set(baseX - 24f, groundY - 60f, baseX + 24f, groundY - 20f)
          canvas.drawArc(rectTemp, 180f, 180f, true, paintSilhouetteShade)
          canvas.drawArc(rectTemp, 180f, 180f, true, paintBgOutline)
          // Finial spire
          rectTemp.set(baseX - 3f, groundY - 72f, baseX + 3f, groundY - 58f)
          canvas.drawRoundRect(rectTemp, 2f, 2f, paintSilhouetteShade)
        }
        2 -> {
          // Twin sanctuary gate pillars + curved crossbar + gentle lantern glow
          rectTemp.set(baseX - 26f, groundY - 52f, baseX - 16f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 3f, 3f, paintSilhouette)
          rectTemp.set(baseX + 16f, groundY - 52f, baseX + 26f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 3f, 3f, paintSilhouette)
          rectTemp.set(baseX - 36f, groundY - 58f, baseX + 36f, groundY - 47f)
          canvas.drawRoundRect(rectTemp, 5f, 5f, paintSilhouetteShade)
          canvas.drawRoundRect(rectTemp, 5f, 5f, paintBgOutline)
          paintAmberGlint.color = 0xFFFDE68A.toInt()
          paintAmberGlint.alpha = glowPulse.coerceIn(90, 200)
          canvas.drawCircle(baseX, groundY - 42f, 3.5f, paintAmberGlint)
          paintAmberGlint.alpha = 255
        }
        else -> {
          // Quiet terraced courtyard wall & single slender cypress
          rectTemp.set(baseX - 32f, groundY - 10f, baseX + 32f, viewH + 4f)
          canvas.drawRoundRect(rectTemp, 4f, 4f, paintSilhouette)
          paintSilhouetteShade.color = 0xFF5D6B8E.toInt()
          pathTemp.reset()
          pathTemp.moveTo(baseX, groundY - 58f)
          pathTemp.lineTo(baseX + 10f, groundY - 8f)
          pathTemp.lineTo(baseX - 10f, groundY - 8f)
          pathTemp.close()
          canvas.drawPath(pathTemp, paintSilhouetteShade)
          canvas.drawPath(pathTemp, paintBgOutline)
        }
      }
    }
  }

  fun drawExpansionTile(
      canvas: Canvas,
      tile: GameTile,
      rect: RectF,
      animTick: Int
  ) {
    when (tile.type) {
      TileType.ECHO_BRIDGE -> {
        if (tile.isSolid) {
          paintFill.color = 0xFF0E7490.toInt()
          canvas.drawRoundRect(rect, 6f, 6f, paintFill)
          subRectTemp.set(rect.left + 4f, rect.top + 4f, rect.right - 4f, rect.top + 10f)
          paintFill.color = 0xFF67E8F9.toInt()
          canvas.drawRoundRect(subRectTemp, 3f, 3f, paintFill)
          paintStroke.color = 0xFF2DD4BF.toInt()
          canvas.drawRoundRect(rect, 6f, 6f, paintStroke)
        } else {
          // Dormant ghost outline showing where the echo slab will materialize
          paintFill.color = 0x220891B2
          canvas.drawRoundRect(rect, 6f, 6f, paintFill)
          paintDashed.color = 0x9938BDF8.toInt()
          canvas.drawRoundRect(rect, 6f, 6f, paintDashed)
        }
      }

      TileType.SOUND_GATE -> {
        // Carved monolithic sonic seal barrier (disappears when matching chime rings)
        paintFill.color = 0xFF1E293B.toInt()
        canvas.drawRoundRect(rect, 5f, 5f, paintFill)
        paintStroke.color = 0xFF2DD4BF.toInt()
        canvas.drawRoundRect(rect, 5f, 5f, paintStroke)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val pulse = 7f + (sin(animTick * 0.14 + tile.id) * 2.5f).toFloat()
        canvas.drawCircle(cx, cy, pulse, paintStroke)
      }

      TileType.FALSE_PATH_WALL -> {
        if (!tile.isTriggered) {
          // Solid-looking stone block hiding a secret passage
          paintFill.color = 0xFF3F4E5E.toInt()
          canvas.drawRoundRect(rect, 4f, 4f, paintFill)
          canvas.drawRoundRect(rect, 4f, 4f, paintOutline)
          paintStroke.color = 0x5567E8F9
          canvas.drawLine(rect.left + 8f, rect.top + 12f, rect.centerX(), rect.centerY(), paintStroke)
          canvas.drawLine(rect.centerX(), rect.centerY(), rect.right - 10f, rect.bottom - 10f, paintStroke)
        } else {
          // Revealed illusion wall (translucent dashed shimmer)
          paintFill.color = 0x2838BDF8
          canvas.drawRoundRect(rect, 4f, 4f, paintFill)
          paintDashed.color = 0x8867E8F9.toInt()
          canvas.drawRoundRect(rect, 4f, 4f, paintDashed)
        }
      }

      TileType.SLIPPERY_STONE -> {
        // Wet rain-slicked slate with glossy cyan-white specular gleam
        paintFill.color = 0xFF2C4A5E.toInt()
        canvas.drawRoundRect(rect, 5f, 5f, paintFill)
        subRectTemp.set(rect.left, rect.top, rect.right, rect.top + 10f)
        paintFill.color = 0xFF7DD3FC.toInt()
        canvas.drawRoundRect(subRectTemp, 4f, 4f, paintFill)
        paintStroke.color = 0xFFE0F2FE.toInt()
        val shimmerShift = ((animTick * 1.4f + tile.id * 9f) % rect.width())
        val sx = (rect.left + shimmerShift).coerceIn(rect.left + 4f, rect.right - 12f)
        canvas.drawLine(sx, rect.top + 4f, (sx + 10f).coerceAtMost(rect.right - 3f), rect.top + 4f, paintStroke)
        canvas.drawRoundRect(rect, 5f, 5f, paintOutline)
      }

      else -> Unit
    }
  }

  fun drawSoundSwitch(
      canvas: Canvas,
      sw: SoundSwitchNode,
      camX: Float,
      camY: Float,
      animTick: Int
  ) {
    val sx = sw.x - camX
    val sy = sw.y - camY
    if (sx < -90f || sx > canvas.width + 90f) return

    // Pedestal base
    rectTemp.set(sx - 12f, sy + 10f, sx + 12f, sy + 28f)
    paintFill.color = 0xFF334155.toInt()
    canvas.drawRoundRect(rectTemp, 4f, 4f, paintFill)
    canvas.drawRoundRect(rectTemp, 4f, 4f, paintOutline)

    // Expanding sonic rings when activated
    if (sw.isActivated) {
      val ringR = sw.radius + 8f + ((animTick % 24) * 1.4f)
      paintStroke.color = 0xAA2DD4BF.toInt()
      canvas.drawCircle(sx, sy, ringR, paintStroke)
      if (sw.durationFrames > 0) {
        val ratio = (sw.remainingFrames.toFloat() / sw.durationFrames.toFloat()).coerceIn(0f, 1f)
        rectTemp.set(sx - 20f, sy - 34f, sx + 20f, sy - 28f)
        paintFill.color = 0xAA0F172A.toInt()
        canvas.drawRoundRect(rectTemp, 3f, 3f, paintFill)
        subRectTemp.set(sx - 19f, sy - 33f, sx - 19f + 38f * ratio, sy - 29f)
        paintFill.color = if (ratio < 0.25f) 0xFFF59E0B.toInt() else 0xFF2DD4BF.toInt()
        canvas.drawRoundRect(subRectTemp, 2f, 2f, paintFill)
      }
    } else {
      val idlePulse = sw.radius * 0.72f + (sin(animTick * 0.1) * 3f).toFloat()
      paintStroke.color = 0x6667E8F9
      canvas.drawCircle(sx, sy, idlePulse, paintStroke)
    }

    // Resonant crystal gong diamond
    val r = 15f
    pathTemp.reset()
    pathTemp.moveTo(sx, sy - r)
    pathTemp.lineTo(sx + r * 0.8f, sy)
    pathTemp.lineTo(sx, sy + r)
    pathTemp.lineTo(sx - r * 0.8f, sy)
    pathTemp.close()
    paintFill.color = if (sw.isActivated) 0xFF2DD4BF.toInt() else 0xFF0E7490.toInt()
    canvas.drawPath(pathTemp, paintFill)
    canvas.drawPath(pathTemp, paintOutline)
    paintGlow.color = if (sw.isActivated) 0xFFCCFBF1.toInt() else 0xFF67E8F9.toInt()
    canvas.drawCircle(sx, sy, 5f, paintGlow)
  }

  fun drawOrbitingPlatform(
      canvas: Canvas,
      op: OrbitingPlatform,
      camX: Float,
      camY: Float,
      animTick: Int
  ) {
    val px = op.pivotX - camX
    val py = op.pivotY - camY
    val ox = op.x - camX
    val oy = op.y - camY
    val cx = ox + op.width / 2f
    val cy = oy + op.height / 2f
    if (cx < -240f || cx > canvas.width + 240f) return

    // Astrolabe track ring & mechanical arm
    paintDashed.color = if (op.isHazardGear) 0x55EF4444 else 0x55F59E0B
    canvas.drawCircle(px, py, op.orbitRadius, paintDashed)
    paintStroke.color = 0xFF78350F.toInt()
    canvas.drawLine(px, py, cx, cy, paintStroke)

    // Pivot hub
    paintFill.color = 0xFF92400E.toInt()
    canvas.drawCircle(px, py, 9f, paintFill)
    canvas.drawCircle(px, py, 9f, paintOutline)

    if (op.isHazardGear) {
      val gearR = op.width * 0.45f
      paintGlow.color = 0x55EF4444
      canvas.drawCircle(cx, cy, gearR + 5f, paintGlow)
      paintFill.color = 0xFF991B1B.toInt()
      canvas.drawCircle(cx, cy, gearR, paintFill)
      // Spinning gear teeth
      val spin = animTick * 0.09f
      paintStroke.color = 0xFFFCA5A5.toInt()
      for (t in 0..7) {
        val a = spin + t * (PI / 4.0).toFloat()
        val tx = cx + cos(a.toDouble()).toFloat() * (gearR + 5f)
        val ty = cy + sin(a.toDouble()).toFloat() * (gearR + 5f)
        canvas.drawLine(cx, cy, tx, ty, paintStroke)
      }
      paintFill.color = 0xFFFDE047.toInt()
      canvas.drawCircle(cx, cy, 6f, paintFill)
    } else {
      rectTemp.set(ox, oy, ox + op.width, oy + op.height)
      paintFill.color = 0xFF57534E.toInt()
      canvas.drawRoundRect(rectTemp, 6f, 6f, paintFill)
      subRectTemp.set(ox + 6f, oy + 4f, ox + op.width - 6f, oy + 10f)
      paintFill.color = 0xFFD97706.toInt()
      canvas.drawRoundRect(subRectTemp, 3f, 3f, paintFill)
      canvas.drawRoundRect(rectTemp, 6f, 6f, paintOutline)
    }
  }

  fun drawCollapsingPillar(
      canvas: Canvas,
      pillar: CollapsingPillar,
      camX: Float,
      camY: Float,
      animTick: Int
  ) {
    val jitterX = if (pillar.phase == TrapPhase.WARNING) ((animTick % 4) - 1.5f) * 2.2f else 0f
    val px = pillar.x - camX + jitterX
    val py = pillar.topY + pillar.currentDropY - camY
    if (px + pillar.width < -64f || px > canvas.width + 64f) return

    rectTemp.set(px, py, px + pillar.width, py + pillar.height)
    paintFill.color = if (pillar.phase == TrapPhase.WARNING) 0xFF78350F.toInt() else 0xFF57534E.toInt()
    canvas.drawRoundRect(rectTemp, 5f, 5f, paintFill)

    // Carved capital & vertical flutes
    subRectTemp.set(px - 4f, py, px + pillar.width + 4f, py + 14f)
    paintFill.color = if (pillar.phase == TrapPhase.WARNING) 0xFFF59E0B.toInt() else 0xFFA8A29E.toInt()
    canvas.drawRoundRect(subRectTemp, 4f, 4f, paintFill)
    canvas.drawRoundRect(subRectTemp, 4f, 4f, paintOutline)

    paintStroke.color = 0xFF292524.toInt()
    canvas.drawLine(px + pillar.width * 0.33f, py + 18f, px + pillar.width * 0.33f, py + pillar.height - 8f, paintStroke)
    canvas.drawLine(px + pillar.width * 0.67f, py + 18f, px + pillar.width * 0.67f, py + pillar.height - 8f, paintStroke)
    canvas.drawRoundRect(rectTemp, 5f, 5f, paintOutline)
  }

  fun drawWaterCurrent(
      canvas: Canvas,
      zone: WaterCurrentZone,
      camX: Float,
      camY: Float,
      animTick: Int
  ) {
    val zx = zone.x - camX
    val zy = zone.y - camY
    if (zx + zone.width < -64f || zx > canvas.width + 64f) return

    rectTemp.set(zx, zy, zx + zone.width, zy + zone.height)
    paintFill.color = 0x550284C7
    canvas.drawRoundRect(rectTemp, 6f, 6f, paintFill)

    val dir = if (zone.flowVx >= 0f) 1f else -1f
    paintStroke.color = 0xAA7DD3FC.toInt()
    val spacing = 48f
    val shift = ((animTick * dir * 3.4f) % spacing + spacing) % spacing
    var wx = zx + shift
    while (wx < zx + zone.width - 14f) {
      val wy1 = zy + zone.height * 0.32f
      val wy2 = zy + zone.height * 0.68f
      canvas.drawLine(wx, wy1, wx + 18f * dir, wy1, paintStroke)
      canvas.drawLine(wx + 8f, wy2, wx + 24f * dir, wy2, paintStroke)
      // Directional chevron arrow
      canvas.drawLine(wx + 18f * dir, wy1, wx + 12f * dir, wy1 - 5f, paintStroke)
      canvas.drawLine(wx + 18f * dir, wy1, wx + 12f * dir, wy1 + 5f, paintStroke)
      wx += spacing
    }
  }

  fun drawLightningHazard(
      canvas: Canvas,
      hz: LightningHazard,
      camX: Float,
      camY: Float,
      animTick: Int
  ) {
    val hx = hz.x - camX
    val topY = hz.topY - camY
    val botY = hz.groundY - camY
    if (hx < -80f || hx > canvas.width + 80f) return

    when (hz.phase) {
      TrapPhase.ARMED -> {
        // Subtle storm static node overhead
        paintGlow.color = 0x4438BDF8
        canvas.drawCircle(hx, topY + 12f, 8f, paintGlow)
      }
      TrapPhase.WARNING -> {
        val alpha = 110 + ((sin(animTick * 0.55) * 90).toInt()).coerceIn(-80, 120)
        rectTemp.set(hx - hz.width * 0.38f, topY, hx + hz.width * 0.38f, botY)
        paintFill.color = 0xFF38BDF8.toInt()
        paintFill.alpha = alpha
        canvas.drawRect(rectTemp, paintFill)
        paintFill.alpha = 255
        paintStroke.color = 0xFFE0F2FE.toInt()
        canvas.drawCircle(hx, botY - 4f, hz.width * 0.45f, paintStroke)
      }
      TrapPhase.ACTIVE -> {
        rectTemp.set(hx - hz.width * 0.5f, topY, hx + hz.width * 0.5f, botY)
        paintFill.color = 0xAABAE6FD.toInt()
        canvas.drawRect(rectTemp, paintFill)
        paintStroke.color = 0xFFFFFFFF.toInt()
        pathTemp.reset()
        pathTemp.moveTo(hx, topY)
        val steps = 6
        val stepH = (botY - topY) / steps
        for (i in 1..steps) {
          val offset = if (i % 2 == 0) -11f else 11f
          pathTemp.lineTo(hx + offset, topY + i * stepH)
        }
        canvas.drawPath(pathTemp, paintStroke)
        paintGlow.color = 0xCCFFFFFF.toInt()
        canvas.drawCircle(hx, botY - 4f, 18f, paintGlow)
      }
      TrapPhase.COOLDOWN -> Unit
    }
  }

  fun drawRelic(
      canvas: Canvas,
      relic: LevelRelic,
      camX: Float,
      camY: Float,
      animTick: Int
  ) {
    if (relic.isCollected) return
    val rx = relic.x - camX
    val bob = (sin(animTick * 0.09 + relic.levelId) * 5f).toFloat()
    val ry = relic.y - camY + bob
    if (rx < -80f || rx > canvas.width + 80f) return

    paintGlow.color = 0x5538BDF8
    canvas.drawCircle(rx, ry, relic.radius + 10f, paintGlow)
    paintStroke.color = 0xFFBAE6FD.toInt()
    canvas.drawCircle(rx, ry, relic.radius + 2f, paintStroke)

    val r = relic.radius * 0.85f
    pathTemp.reset()
    pathTemp.moveTo(rx, ry - r)
    pathTemp.lineTo(rx + r * 0.72f, ry)
    pathTemp.lineTo(rx, ry + r)
    pathTemp.lineTo(rx - r * 0.72f, ry)
    pathTemp.close()
    paintFill.color = 0xFF0EA5E9.toInt()
    canvas.drawPath(pathTemp, paintFill)
    canvas.drawPath(pathTemp, paintOutline)
    paintGlow.color = 0xFFFDE047.toInt()
    canvas.drawCircle(rx, ry, 5f, paintGlow)
  }

  fun drawThemeAtmosphereOverlay(
      canvas: Canvas,
      engine: ChaosGameEngine,
      viewW: Float,
      viewH: Float,
      camX: Float,
      camY: Float,
      animTick: Int
  ) {
    // 1. Clean Monsoon Rain streaks (subtle and uncluttered)
    if (engine.level.hasHeavyRain) {
      for (i in 0..21) {
        val seed = i * 131
        val rx = ((seed + animTick * 6f) % (viewW + 120f)) - 60f
        val ry = ((i * 73f + animTick * 15f) % (viewH + 60f)) - 30f
        canvas.drawLine(rx, ry, rx - 9f, ry + 22f, paintRain)
      }
    }

    // 2. Lightning storm sky flash
    if (engine.lightningFlashFrames > 0) {
      val alpha = (engine.lightningFlashFrames * 24).coerceIn(0, 140)
      canvas.drawColor(Color.argb(alpha, 224, 242, 254))
    }

    // 3. Darkness Cavern / Lantern Mist radial lighting cutout around player, chimes, relics & exit gate
    // Uses a cached 1/8-resolution offscreen lightmap bitmap instead of full-viewport saveLayer.
    val useLantern = engine.level.hasDarknessLantern || engine.activeModifiers.contains(ChaosModifier.LANTERN_MIST)
    if (useLantern && viewW > 0f && viewH > 0f) {
      val lmW = (viewW / 8f).toInt().coerceAtLeast(1)
      val lmH = (viewH / 8f).toInt().coerceAtLeast(1)
      var bmp = lightmapBitmap
      var lmCanvas = lightmapCanvas
      if (bmp == null || bmp.isRecycled || bmp.width != lmW || bmp.height != lmH || lmCanvas == null) {
        bmp?.recycle()
        bmp = Bitmap.createBitmap(lmW, lmH, Bitmap.Config.ARGB_8888)
        lmCanvas = Canvas(bmp)
        lightmapBitmap = bmp
        lightmapCanvas = lmCanvas
        lightmapSrcRect.set(0, 0, lmW, lmH)
      }
      lightmapDstRect.set(0f, 0f, viewW, viewH)

      val scaleX = lmW.toFloat() / viewW
      val scaleY = lmH.toFloat() / viewH
      val fogColor = if (engine.activeModifiers.contains(ChaosModifier.LANTERN_MIST) && !engine.level.hasDarknessLantern) {
        0x94070B18.toInt()
      } else {
        0xA4040914.toInt()
      }
      lmCanvas.drawColor(fogColor, PorterDuff.Mode.SRC)
      lmCanvas.save()
      lmCanvas.scale(scaleX, scaleY)

      val px = engine.player.x + engine.player.collisionWidth / 2f - camX
      val py = engine.player.y + engine.player.collisionHeight / 2f - camY
      lmCanvas.save()
      lmCanvas.translate(px, py)
      lmCanvas.drawCircle(0f, 0f, 250f, paintLanternCutout)
      lmCanvas.restore()

      val gx = engine.currentExitX + 24f - camX
      val gy = engine.currentExitY + 24f - camY
      if (gx in -180f..(viewW + 180f)) {
        lmCanvas.save()
        lmCanvas.translate(gx, gy)
        lmCanvas.scale(0.65f, 0.65f)
        lmCanvas.drawCircle(0f, 0f, 250f, paintLanternCutout)
        lmCanvas.restore()
      }

      for (sw in engine.soundSwitches) {
        val sx = sw.x - camX
        val sy = sw.y - camY
        if (sx in -160f..(viewW + 160f)) {
          lmCanvas.save()
          lmCanvas.translate(sx, sy)
          val s = if (sw.isActivated) 0.72f else 0.45f
          lmCanvas.scale(s, s)
          lmCanvas.drawCircle(0f, 0f, 250f, paintLanternCutout)
          lmCanvas.restore()
        }
      }

      for (relic in engine.relics) {
        if (relic.isCollected) continue
        val rx = relic.x - camX
        val ry = relic.y - camY
        if (rx in -140f..(viewW + 140f)) {
          lmCanvas.save()
          lmCanvas.translate(rx, ry)
          lmCanvas.scale(0.55f, 0.55f)
          lmCanvas.drawCircle(0f, 0f, 250f, paintLanternCutout)
          lmCanvas.restore()
        }
      }

      lmCanvas.restore()
      canvas.drawBitmap(bmp, lightmapSrcRect, lightmapDstRect, paintLightmap)

      // Subtle warm lantern rim around player
      canvas.drawCircle(px, py, 96f, paintWarmLanternGlow)
    }
  }

  fun release() {
    lightmapBitmap?.recycle()
    lightmapBitmap = null
    lightmapCanvas = null
  }
}
