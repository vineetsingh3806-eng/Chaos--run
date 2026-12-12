package com.example.ui.screens

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AaravState
import com.example.data.ChallengeCatalog
import com.example.data.PlayableCharacter
import com.example.engine.PlayerCharacterRenderer
import com.example.ui.AppScreen
import com.example.ui.GameStateViewModel
import com.example.ui.theme.AmberRune
import com.example.ui.theme.CanopyPanel
import com.example.ui.theme.ForestNight
import com.example.ui.theme.MistCream
import com.example.ui.theme.MysticTeal
import com.example.ui.theme.PaleCyan
import com.example.ui.theme.SunGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Clean, focused Home Screen for CHAOS RUN — TROLL LEVEL: DIE AGAIN.
 * Exposes ONLY:
 * 1. TROLL LEVEL: DIE AGAIN title/logo & animated selected runner preview
 * 2. Prominent TAP TO PLAY button (starts Level 1 or resumes active/unlocked level)
 * 3. LEVELS button (direct 200-level selector)
 * 4. RUNNERS / CHARACTERS button (direct character picker)
 * 5. SETTINGS button (audio, vibration, touch controls, how to play)
 */
@Composable
fun MainMenuView(
    viewModel: GameStateViewModel,
    modifier: Modifier = Modifier
) {
  val selectedCharacter by viewModel.selectedCharacter.collectAsState()
  val activeChallengeId by viewModel.activeCampaignChallengeId.collectAsState()
  val activeLevelNumber = remember(activeChallengeId) {
    ChallengeCatalog.findById(activeChallengeId)?.orderIndex ?: 1
  }
  val runnerAccent = Color(selectedCharacter.accentColorHex)

  val infiniteTransition = rememberInfiniteTransition(label = "homeScenicAtmosphere")
  val titleFloat by infiniteTransition.animateFloat(
      initialValue = -2.0f,
      targetValue = 2.0f,
      animationSpec = infiniteRepeatable(
          animation = tween(3200, easing = EaseInOutSine),
          repeatMode = RepeatMode.Reverse
      ),
      label = "titleFloat"
  )
  val cloudPhase by infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
          animation = tween(28000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart
      ),
      label = "cloudPhase"
  )
  val idleBreathTick by infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 24f,
      animationSpec = infiniteRepeatable(
          animation = tween(2600, easing = EaseInOutSine),
          repeatMode = RepeatMode.Reverse
      ),
      label = "idleBreathTick"
  )
  val ctaBreath by infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
          animation = tween(2400, easing = EaseInOutSine),
          repeatMode = RepeatMode.Reverse
      ),
      label = "ctaBreath"
  )

  Box(
      modifier = modifier
          .fillMaxSize()
          .testTag("screen_main_menu")
  ) {
    // 1. Softly veiled illustrated forest concept artwork backdrop
    Image(
        painter = painterResource(id = R.drawable.img_chaos_run_concept_1794492614247),
        contentDescription = "Illustrated twilight forest clearing background",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop
    )

    // 2. Harmonized twilight atmosphere scrim for soft depth and effortless legibility
    val scrimBrush = remember {
      Brush.verticalGradient(
          colors = listOf(
              Color(0xC8081B24),
              Color(0x940D2733),
              Color(0xDE061116)
          )
      )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimBrush)
    )

    // 3. Restrained 2D cartoon sky, drifting clouds, layered forest hills, and selected runner idle preview
    MenuCartoonVistaLayer(
        selectedCharacter = selectedCharacter,
        cloudPhase = cloudPhase,
        idleBreathTick = idleBreathTick,
        modifier = Modifier.fillMaxSize()
    )

    // 4. Clean Centered Menu Hierarchy
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
      val compactHeight = maxHeight < 370.dp
      val titleFontSize = if (compactHeight) 28.sp else 34.sp
      val titleLineHeight = if (compactHeight) 32.sp else 39.sp

      Column(
          modifier = Modifier
              .align(Alignment.Center)
              .widthIn(max = 468.dp)
              .fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(if (compactHeight) 14.dp else 20.dp)
      ) {
        // 1. TROLL LEVEL: DIE AGAIN Title / Logo
        val dividerBrush = remember {
          Brush.horizontalGradient(
              colors = listOf(
                  Color.Transparent,
                  AmberRune,
                  SunGold,
                  AmberRune,
                  Color.Transparent
              )
          )
        }
        Column(
            modifier = Modifier
                .graphicsLayer { translationY = titleFloat.dp.toPx() }
                .testTag("home_logo_container"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
          Text(
              text = "TROLL LEVEL: DIE AGAIN",
              style = TextStyle(
                  fontSize = titleFontSize,
                  lineHeight = titleLineHeight,
                  fontWeight = FontWeight.Black,
                  letterSpacing = 2.2.sp,
                  color = MistCream,
                  shadow = Shadow(
                      color = Color(0xCC040B0E),
                      offset = Offset(0f, 4f),
                      blurRadius = 6f
                  )
              ),
              textAlign = TextAlign.Center,
              maxLines = 2,
              modifier = Modifier.testTag("text_home_title")
          )
          Box(
              modifier = Modifier
                  .width(148.dp)
                  .height(4.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(dividerBrush)
          )
        }

        // 2. Strong, Tactile TAP TO PLAY CTA (starts Level 1 or resumes active/unlocked level)
        val ctaBorderColor = Color(0xFFFDE68A).copy(alpha = 0.65f + 0.30f * ctaBreath)
        Button(
            onClick = { viewModel.startOrContinueContinuousRun() },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmberRune,
                contentColor = ForestNight
            ),
            border = BorderStroke(2.dp, ctaBorderColor),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 8.dp,
                pressedElevation = 2.dp
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = Color(0xAA040A0D),
                    spotColor = Color(0xCC040A0D)
                )
                .testTag("button_tap_to_start")
        ) {
          Icon(
              imageVector = Icons.Default.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(28.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
              text = if (activeLevelNumber > 1) "PLAY • LEVEL $activeLevelNumber" else "TAP TO PLAY",
              fontSize = 19.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 1.6.sp,
              maxLines = 1
          )
        }

        // 3. Clean Secondary Navigation: LEVELS, CHARACTERS, SETTINGS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          OutlinedButton(
              onClick = { viewModel.openLevelSelect(returnTo = AppScreen.MAIN_MENU) },
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.5.dp, MysticTeal.copy(alpha = 0.85f)),
              colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = CanopyPanel,
                  contentColor = PaleCyan
              ),
              modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 50.dp)
                  .testTag("button_levels")
          ) {
            Icon(
                imageVector = Icons.Default.GridView,
                contentDescription = null,
                tint = MysticTeal,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "LEVELS",
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
          }

          OutlinedButton(
              onClick = { viewModel.openCharacterSelection(returnTo = AppScreen.MAIN_MENU) },
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.5.dp, runnerAccent.copy(alpha = 0.85f)),
              colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = CanopyPanel,
                  contentColor = MistCream
              ),
              modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 50.dp)
                  .testTag("button_characters")
          ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = runnerAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "RUNNERS",
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
          }

          OutlinedButton(
              onClick = { viewModel.showSettings() },
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.5.dp, AmberRune.copy(alpha = 0.78f)),
              colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = CanopyPanel,
                  contentColor = Color(0xFFFDE68A)
              ),
              modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 50.dp)
                  .testTag("button_settings")
          ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = null,
                tint = Color(0xFFFDE68A),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "SETTINGS",
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
          }
        }
      }
    }
  }
}

private class MenuVistaCache {
  var lastW: Float = -1f
  var lastH: Float = -1f
  val farRidgePath = Path()
  val midHillsPath = Path()
  val foregroundKnollPath = Path()
  val pineSilhouettePath = Path()
  var sunGlowBrush: Brush? = null
  var valleyMistBrush: Brush? = null
  val characterRenderer = PlayerCharacterRenderer()
}

@Composable
private fun MenuCartoonVistaLayer(
    selectedCharacter: PlayableCharacter,
    cloudPhase: Float,
    idleBreathTick: Float,
    modifier: Modifier = Modifier
) {
  val cache = remember { MenuVistaCache() }
  Canvas(
      modifier = modifier
          .semantics {
            contentDescription = "Main menu runner preview: ${selectedCharacter.displayName}"
          }
          .testTag("main_menu_character_preview")
  ) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@Canvas

    if (cache.lastW != w || cache.lastH != h) {
      cache.lastW = w
      cache.lastH = h

      cache.sunGlowBrush = Brush.radialGradient(
          colors = listOf(
              Color(0x2EFDE68A),
              Color(0x1467E8F9),
              Color.Transparent
          ),
          center = Offset(w * 0.76f, h * 0.22f),
          radius = maxOf(w, h) * 0.34f
      )
      cache.valleyMistBrush = Brush.verticalGradient(
          colors = listOf(
              Color.Transparent,
              Color(0x285EEAD4),
              Color(0x1A091318)
          ),
          startY = h * 0.56f,
          endY = h * 0.86f
      )

      // Distant soft sage-blue mountain ridge
      cache.farRidgePath.reset()
      cache.farRidgePath.moveTo(0f, h)
      cache.farRidgePath.lineTo(0f, h * 0.67f)
      cache.farRidgePath.quadraticTo(w * 0.16f, h * 0.54f, w * 0.34f, h * 0.65f)
      cache.farRidgePath.quadraticTo(w * 0.54f, h * 0.57f, w * 0.73f, h * 0.64f)
      cache.farRidgePath.quadraticTo(w * 0.89f, h * 0.55f, w, h * 0.63f)
      cache.farRidgePath.lineTo(w, h)
      cache.farRidgePath.close()

      // Mid rolling forest hills
      cache.midHillsPath.reset()
      cache.midHillsPath.moveTo(0f, h)
      cache.midHillsPath.lineTo(0f, h * 0.77f)
      cache.midHillsPath.quadraticTo(w * 0.22f, h * 0.69f, w * 0.48f, h * 0.77f)
      cache.midHillsPath.quadraticTo(w * 0.76f, h * 0.83f, w, h * 0.72f)
      cache.midHillsPath.lineTo(w, h)
      cache.midHillsPath.close()

      // Foreground mossy clearing knoll (anchors Aarav subtly on lower-left)
      cache.foregroundKnollPath.reset()
      cache.foregroundKnollPath.moveTo(0f, h)
      cache.foregroundKnollPath.lineTo(0f, h * 0.84f)
      cache.foregroundKnollPath.quadraticTo(w * 0.17f, h * 0.79f, w * 0.36f, h * 0.89f)
      cache.foregroundKnollPath.quadraticTo(w * 0.68f, h * 0.94f, w, h * 0.85f)
      cache.foregroundKnollPath.lineTo(w, h)
      cache.foregroundKnollPath.close()

      // Restrained right-side distant woodland pine cluster silhouette
      cache.pineSilhouettePath.reset()
      val rx = w * 0.90f
      val ry = h * 0.78f
      cache.pineSilhouettePath.moveTo(rx, ry - h * 0.14f)
      cache.pineSilhouettePath.lineTo(rx + w * 0.045f, ry + 18f)
      cache.pineSilhouettePath.lineTo(rx - w * 0.045f, ry + 18f)
      cache.pineSilhouettePath.close()
    }

    // 1. Soft upper clearing moon/glow
    cache.sunGlowBrush?.let { brush ->
      drawCircle(
          brush = brush,
          radius = maxOf(w, h) * 0.34f,
          center = Offset(w * 0.76f, h * 0.22f)
      )
    }
    drawCircle(
        color = Color(0x28FFFBEB),
        radius = minOf(w, h) * 0.055f,
        center = Offset(w * 0.76f, h * 0.22f)
    )

    // 2. Calm drifting indie-cartoon clouds
    val c1X = ((cloudPhase * (w + 260f)) - 130f)
    val c2X = (((cloudPhase + 0.44f) % 1f) * (w + 260f)) - 130f
    val c3X = (((cloudPhase + 0.76f) % 1f) * (w + 240f)) - 120f
    drawSoftMenuCloud(Offset(c1X, h * 0.17f), scale = (w / 900f).coerceIn(0.65f, 1.1f), alpha = 0.22f)
    drawSoftMenuCloud(Offset(c2X, h * 0.28f), scale = (w / 1050f).coerceIn(0.55f, 0.95f), alpha = 0.16f)
    drawSoftMenuCloud(Offset(c3X, h * 0.12f), scale = (w / 1150f).coerceIn(0.50f, 0.85f), alpha = 0.14f)

    // 3. Layered forest hills & subtle misty valley band
    drawPath(cache.farRidgePath, color = Color(0xFF102A33))
    cache.valleyMistBrush?.let { brush ->
      drawRect(
          brush = brush,
          topLeft = Offset(0f, h * 0.56f),
          size = Size(w, h * 0.30f)
      )
    }
    drawPath(cache.midHillsPath, color = Color(0xFF0C222A))
    drawPath(cache.pineSilhouettePath, color = Color(0xFF0A1D24))
    drawPath(cache.foregroundKnollPath, color = Color(0xFF08171D))
    drawPath(
        cache.foregroundKnollPath,
        color = Color(0x3814B8A6),
        style = Stroke(width = 2.2f)
    )

    // 4. Subtle grounded selected-runner idle sprite on the lower-left grassy knoll (non-intrusive)
    if (h >= 240f && w >= 300f) {
      val anchorX = if (w > h) w * 0.11f else w * 0.14f
      val anchorY = h * 0.855f
      val charScale = (minOf(w, h) / 420f).coerceIn(0.95f, 1.55f)
      val previewW = 46f * charScale
      val previewH = 64f * charScale

      // Subtle grounded shadow oval under the active runner
      drawOval(
          color = Color(0x5503080B),
          topLeft = Offset(anchorX - 18f * charScale, anchorY - 4f * charScale),
          size = Size(36f * charScale, 8f * charScale)
      )
      drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        native.save()
        native.translate(anchorX - previewW * 0.5f, anchorY - previewH * 0.90f)
        cache.characterRenderer.drawPreview(
            canvas = native,
            character = selectedCharacter,
            width = previewW,
            height = previewH,
            animTick = idleBreathTick.toInt(),
            state = AaravState.IDLE,
            facingRight = true
        )
        native.restore()
      }
    }

    // 5. Three tiny warm firefly accents softly floating near the grass edge
    val driftAngle = cloudPhase * 2f * PI.toFloat()
    for (i in 0..2) {
      val fx = w * (0.14f + i * 0.34f) + sin(driftAngle + i * 2.1f) * 12f
      val fy = h * (0.76f + (i % 2) * 0.08f) + cos(driftAngle * 0.8f + i) * 7f
      val alpha = (0.18f + 0.14f * sin(driftAngle + i * 1.7f)).coerceIn(0.08f, 0.34f)
      drawCircle(
          color = SunGold.copy(alpha = alpha),
          radius = 2.8f,
          center = Offset(fx, fy)
      )
    }
  }
}

private fun DrawScope.drawSoftMenuCloud(
    center: Offset,
    scale: Float,
    alpha: Float
) {
  val baseColor = Color(0xFFE0F2FE).copy(alpha = alpha)
  val shadeColor = Color(0xFF94A3B8).copy(alpha = alpha * 0.65f)
  drawRoundRect(
      color = shadeColor,
      topLeft = Offset(center.x - 42f * scale, center.y + 2f * scale),
      size = Size(84f * scale, 18f * scale),
      cornerRadius = CornerRadius(9f * scale, 9f * scale)
  )
  drawRoundRect(
      color = baseColor,
      topLeft = Offset(center.x - 40f * scale, center.y - 2f * scale),
      size = Size(80f * scale, 16f * scale),
      cornerRadius = CornerRadius(8f * scale, 8f * scale)
  )
  drawCircle(
      color = baseColor,
      radius = 15f * scale,
      center = Offset(center.x - 18f * scale, center.y - 4f * scale)
  )
  drawCircle(
      color = baseColor,
      radius = 20f * scale,
      center = Offset(center.x + 4f * scale, center.y - 10f * scale)
  )
  drawCircle(
      color = baseColor,
      radius = 13f * scale,
      center = Offset(center.x + 24f * scale, center.y - 2f * scale)
  )
}
