package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ControlButtonSize
import com.example.data.ControlLayoutMode
import com.example.data.SaveRepository
import com.example.ui.GameStateViewModel
import com.example.ui.theme.AmberRune
import com.example.ui.theme.CanopyBorder
import com.example.ui.theme.CanopyDeep
import com.example.ui.theme.CanopyPanel
import com.example.ui.theme.CanopySurface
import com.example.ui.theme.EmeraldTrail
import com.example.ui.theme.ForestNight
import com.example.ui.theme.MistCream
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.MysticTeal
import com.example.ui.theme.PaleCyan
import com.example.ui.theme.SlateMist
import com.example.ui.theme.SunGold
import kotlin.math.roundToInt

/**
 * Dedicated Touch Controls customization screen wired directly to SaveRepository
 * preferences read by GameplayView's multi-touch virtual control layer.
 */
@Composable
fun TouchControlsScreen(
    viewModel: GameStateViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
  val layoutMode by viewModel.controlLayoutMode.collectAsState()
  val buttonSize by viewModel.controlButtonSize.collectAsState()
  val opacity by viewModel.controlOpacity.collectAsState()

  Column(
      modifier = modifier
          .fillMaxSize()
          .background(
              Brush.verticalGradient(
                  colors = listOf(CanopyDeep, Color(0xFF0E2128), ForestNight)
              )
          )
          .safeDrawingPadding()
          .padding(horizontal = 20.dp, vertical = 12.dp)
          .testTag("screen_touch_controls")
  ) {
    Column(
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxSize()
            .align(Alignment.CenterHorizontally)
    ) {
      // Top Bar
      Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          IconButton(
              onClick = onBack,
              modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(CanopySurface)
                  .border(1.5.dp, MysticTeal, RoundedCornerShape(12.dp))
                  .testTag("button_touch_controls_back")
          ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MistCream
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
                text = "TOUCH CONTROLS",
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.3.sp,
                color = SunGold,
                modifier = Modifier.testTag("text_touch_controls_title")
            )
            Text(
                text = "MULTI-TOUCH LAYOUT • SIZE • OPACITY",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = PaleCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
          }
        }

        OutlinedButton(
            onClick = { viewModel.resetControlSettings(syncCommit = true) },
            shape = RoundedCornerShape(11.dp),
            border = BorderStroke(1.2.dp, AmberRune.copy(alpha = 0.8f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = CanopySurface,
                contentColor = AmberRune
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("button_reset_touch_controls")
        ) {
          Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = "Reset Touch Controls",
              tint = AmberRune,
              modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text("RESET", fontSize = 11.5.sp, fontWeight = FontWeight.Black)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Scrollable Customization Body
      Column(
          modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .testTag("section_touch_controls"),
          verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // 1. Handedness / Layout Mode
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CanopyPanel)
                .border(1.dp, CanopyBorder, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
              text = "CONTROL LAYOUT",
              fontSize = 11.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 0.8.sp,
              color = SunGold
          )
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            for (mode in ControlLayoutMode.entries) {
              val isSelected = layoutMode == mode
              Surface(
                  shape = RoundedCornerShape(11.dp),
                  color = if (isSelected) MysticTeal.copy(alpha = 0.22f) else CanopySurface,
                  border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, if (isSelected) MysticTeal else CanopyBorder),
                  modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .clip(RoundedCornerShape(11.dp))
                      .semantics { selected = isSelected }
                      .clickable { viewModel.setControlLayoutMode(mode, syncCommit = true) }
                      .testTag("button_control_layout_${mode.id}")
              ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                  Text(
                      text = mode.label,
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (isSelected) MistCream else SlateMist,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }

        // 2. Button Size + Opacity Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Button Size Selector
          Column(
              modifier = Modifier
                  .weight(1.1f)
                  .clip(RoundedCornerShape(14.dp))
                  .background(CanopyPanel)
                  .border(1.dp, CanopyBorder, RoundedCornerShape(14.dp))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
                text = "BUTTON SIZE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                color = SunGold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              for (sizeOption in ControlButtonSize.entries) {
                val isSelected = buttonSize == sizeOption
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) AmberRune.copy(alpha = 0.22f) else CanopySurface,
                    border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, if (isSelected) AmberRune else CanopyBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics { selected = isSelected }
                        .clickable { viewModel.setControlButtonSize(sizeOption, syncCommit = true) }
                        .testTag("button_control_size_${sizeOption.id}")
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = sizeOption.label.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isSelected) SunGold else SlateMist
                    )
                  }
                }
              }
            }
          }

          // Opacity Slider
          Column(
              modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(14.dp))
                  .background(CanopyPanel)
                  .border(1.dp, CanopyBorder, RoundedCornerShape(14.dp))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                  text = "OPACITY",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Black,
                  letterSpacing = 0.8.sp,
                  color = SunGold
              )
              Text(
                  text = "${(opacity * 100f).roundToInt()}%",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Black,
                  color = PaleCyan,
                  modifier = Modifier.testTag("text_control_opacity_value")
              )
            }
            Slider(
                value = opacity,
                onValueChange = { viewModel.setControlOpacity(it, syncCommit = true) },
                valueRange = SaveRepository.MIN_CONTROL_OPACITY..SaveRepository.MAX_CONTROL_OPACITY,
                colors = SliderDefaults.colors(
                    thumbColor = MysticTeal,
                    activeTrackColor = MysticTeal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slider_control_opacity")
            )
          }
        }

        // 3. Live Landscape Preview Matching GameplayView Alignment & Scaling
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CanopyPanel)
                .border(1.dp, CanopyBorder, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
              text = "LIVE GAMEPLAY PREVIEW (MULTI-TOUCH & DOUBLE JUMP READY)",
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 0.7.sp,
              color = PaleCyan
          )
          val previewScale = buttonSize.scale * 0.68f
          val dpadSizeDp = (66f * previewScale).roundToInt().coerceAtLeast(38)
          val jumpSizeDp = (74f * previewScale).roundToInt().coerceAtLeast(42)

          Box(
              modifier = Modifier
                  .fillMaxWidth()
                  .height(82.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color(0xFF071318))
                  .border(1.dp, CanopyBorder, RoundedCornerShape(12.dp))
                  .padding(horizontal = 16.dp, vertical = 10.dp)
                  .testTag("touch_controls_preview")
          ) {
            val dpadAlign = if (layoutMode == ControlLayoutMode.SWAPPED) Alignment.CenterEnd else Alignment.CenterStart
            val jumpAlign = if (layoutMode == ControlLayoutMode.SWAPPED) Alignment.CenterStart else Alignment.CenterEnd

            Row(
                modifier = Modifier
                    .align(dpadAlign)
                    .graphicsLayer { alpha = opacity.coerceIn(0.45f, 1f) },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
              PreviewPadCircle(
                  icon = Icons.AutoMirrored.Filled.ArrowBack,
                  desc = "Preview Move Left",
                  accent = MysticTeal,
                  sizeDp = dpadSizeDp
              )
              PreviewPadCircle(
                  icon = Icons.AutoMirrored.Filled.ArrowForward,
                  desc = "Preview Move Right",
                  accent = EmeraldTrail,
                  sizeDp = dpadSizeDp
              )
            }

            Box(
                modifier = Modifier
                    .align(jumpAlign)
                    .graphicsLayer { alpha = opacity.coerceIn(0.45f, 1f) }
            ) {
              PreviewPadCircle(
                  icon = Icons.Default.ArrowUpward,
                  desc = "Preview Jump",
                  accent = AmberRune,
                  sizeDp = jumpSizeDp
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Button(
          onClick = onBack,
          colors = ButtonDefaults.buttonColors(containerColor = MysticTeal),
          shape = RoundedCornerShape(13.dp),
          modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("button_touch_controls_done")
      ) {
        Text(
            text = "SAVE & RETURN",
            fontWeight = FontWeight.Black,
            letterSpacing = 0.6.sp,
            fontSize = 14.sp,
            color = ForestNight
        )
      }
    }
  }
}

@Composable
private fun PreviewPadCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    accent: Color,
    sizeDp: Int
) {
  Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
          .size(sizeDp.dp)
          .clip(CircleShape)
          .background(Color(0xBB192A33))
          .border(2.dp, accent, CircleShape)
  ) {
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = MistCream,
        modifier = Modifier.size((sizeDp * 0.46f).dp)
    )
  }
}
