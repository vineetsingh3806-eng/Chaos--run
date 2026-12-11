package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AppScreen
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
 * Minimal Settings screen containing ONLY:
 * - Background Music ON/OFF + Music Volume slider
 * - Sound Effects ON/OFF + Sound Effects Volume slider
 * - Vibration ON/OFF
 */
@Composable
fun SettingsModal(
    viewModel: GameStateViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
  val musicEnabled by viewModel.isMusicEnabled.collectAsState()
  val sfxEnabled by viewModel.isSfxEnabled.collectAsState()
  val musicVolume by viewModel.musicVolume.collectAsState()
  val sfxVolume by viewModel.sfxVolume.collectAsState()
  val vibrationEnabled by viewModel.isVibrationEnabled.collectAsState()

  Box(
      modifier = modifier
          .fillMaxSize()
          .background(
              Brush.verticalGradient(
                  colors = listOf(CanopyDeep, Color(0xFF0E2128), ForestNight)
              )
          )
          .safeDrawingPadding()
          .testTag("screen_settings"),
      contentAlignment = Alignment.Center
  ) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CanopyPanel),
        border = BorderStroke(1.8.dp, AmberRune.copy(alpha = 0.85f)),
        modifier = Modifier
            .widthIn(max = 620.dp)
            .fillMaxWidth(0.94f)
            .padding(4.dp)
            .shadow(14.dp, RoundedCornerShape(20.dp))
    ) {
      Column(
          modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(9.dp)
      ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(
                text = "SETTINGS",
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp,
                color = MistCream,
                modifier = Modifier.testTag("text_settings_title")
            )
            Text(
                text = "Music, sound effects & vibration",
                fontSize = 11.5.sp,
                color = MutedSlate
            )
          }
          IconButton(
              onClick = onBack,
              modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(CanopySurface)
                  .border(1.2.dp, CanopyBorder, RoundedCornerShape(12.dp))
                  .testTag("button_settings_back")
          ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = AmberRune
            )
          }
        }

        // Scrollable controls body
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          MusicMixCard(
              musicEnabled = musicEnabled,
              musicVolume = musicVolume,
              onToggleMusic = { viewModel.toggleMusic() },
              onVolumeChange = { viewModel.setMusicVolume(it) },
              modifier = Modifier.fillMaxWidth()
          )

          SfxMixCard(
              sfxEnabled = sfxEnabled,
              sfxVolume = sfxVolume,
              onToggleSfx = { viewModel.toggleSfx() },
              onVolumeChange = { viewModel.setSfxVolume(it) },
              modifier = Modifier.fillMaxWidth()
          )

          VibrationControlRow(
              vibrationEnabled = vibrationEnabled,
              onToggle = { viewModel.setVibrationEnabled(it) },
              modifier = Modifier.fillMaxWidth()
          )

          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
                onClick = { viewModel.openTouchControls(returnTo = AppScreen.SETTINGS) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.3.dp, MysticTeal.copy(alpha = 0.85f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CanopySurface,
                    contentColor = PaleCyan
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("button_open_touch_controls")
            ) {
              Icon(
                  imageVector = Icons.Default.TouchApp,
                  contentDescription = "Customize Touch Controls",
                  tint = MysticTeal,
                  modifier = Modifier.size(17.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                  text = "TOUCH CONTROLS",
                  fontWeight = FontWeight.Black,
                  fontSize = 12.sp,
                  maxLines = 1
              )
            }

            OutlinedButton(
                onClick = { viewModel.showHowToPlay(returnTo = AppScreen.SETTINGS) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.3.dp, AmberRune.copy(alpha = 0.85f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CanopySurface,
                    contentColor = SunGold
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("button_open_how_to_play")
            ) {
              Icon(
                  imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                  contentDescription = "Open How to Play",
                  tint = AmberRune,
                  modifier = Modifier.size(17.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                  text = "HOW TO PLAY",
                  fontWeight = FontWeight.Black,
                  fontSize = 12.sp,
                  maxLines = 1
              )
            }
          }
        }

        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(containerColor = MysticTeal),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp),
            shape = RoundedCornerShape(13.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("button_settings_save")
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
}

@Composable
private fun MusicMixCard(
    musicEnabled: Boolean,
    musicVolume: Float,
    onToggleMusic: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
  Row(
      modifier = modifier
          .clip(RoundedCornerShape(13.dp))
          .background(CanopySurface)
          .border(1.2.dp, if (musicEnabled) AmberRune.copy(alpha = 0.45f) else CanopyBorder, RoundedCornerShape(13.dp))
          .padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(156.dp)) {
      Icon(
          imageVector = Icons.AutoMirrored.Filled.VolumeUp,
          contentDescription = null,
          tint = AmberRune,
          modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text(
            text = "Background Music",
            color = SlateMist,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Text(
            text = if (musicEnabled) "${(musicVolume * 100f).roundToInt()}%" else "OFF",
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            color = if (musicEnabled) SunGold else MutedSlate
        )
      }
    }
    Slider(
        value = musicVolume,
        onValueChange = onVolumeChange,
        valueRange = 0f..1f,
        enabled = musicEnabled,
        colors = SliderDefaults.colors(
            thumbColor = AmberRune,
            activeTrackColor = AmberRune
        ),
        modifier = Modifier
            .weight(1f)
            .testTag("slider_music_volume")
    )
    Switch(
        checked = musicEnabled,
        onCheckedChange = { onToggleMusic() },
        colors = SwitchDefaults.colors(
            checkedThumbColor = ForestNight,
            checkedTrackColor = AmberRune
        ),
        modifier = Modifier.testTag("switch_music")
    )
  }
}

@Composable
private fun SfxMixCard(
    sfxEnabled: Boolean,
    sfxVolume: Float,
    onToggleSfx: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
  Row(
      modifier = modifier
          .clip(RoundedCornerShape(13.dp))
          .background(CanopySurface)
          .border(1.2.dp, if (sfxEnabled) MysticTeal.copy(alpha = 0.48f) else CanopyBorder, RoundedCornerShape(13.dp))
          .padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(156.dp)) {
      Icon(
          imageVector = Icons.Default.GraphicEq,
          contentDescription = null,
          tint = MysticTeal,
          modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text(
            text = "Sound Effects",
            color = SlateMist,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Text(
            text = if (sfxEnabled) "${(sfxVolume * 100f).roundToInt()}%" else "OFF",
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            color = if (sfxEnabled) PaleCyan else MutedSlate
        )
      }
    }
    Slider(
        value = sfxVolume,
        onValueChange = onVolumeChange,
        valueRange = 0f..1f,
        enabled = sfxEnabled,
        colors = SliderDefaults.colors(
            thumbColor = MysticTeal,
            activeTrackColor = MysticTeal
        ),
        modifier = Modifier
            .weight(1f)
            .testTag("slider_sfx_volume")
    )
    Switch(
        checked = sfxEnabled,
        onCheckedChange = { onToggleSfx() },
        colors = SwitchDefaults.colors(
            checkedThumbColor = ForestNight,
            checkedTrackColor = MysticTeal
        ),
        modifier = Modifier.testTag("switch_sfx")
    )
  }
}

@Composable
private fun VibrationControlRow(
    vibrationEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
  Row(
      modifier = modifier
          .clip(RoundedCornerShape(13.dp))
          .background(CanopySurface)
          .border(1.2.dp, if (vibrationEnabled) EmeraldTrail.copy(alpha = 0.45f) else CanopyBorder, RoundedCornerShape(13.dp))
          .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Icon(
          imageVector = Icons.Default.Vibration,
          contentDescription = null,
          tint = EmeraldTrail,
          modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text(
            text = "Vibration",
            color = SlateMist,
            fontWeight = FontWeight.Bold,
            fontSize = 13.5.sp
        )
        Text(
            text = if (vibrationEnabled) "ON" else "OFF",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Black,
            color = if (vibrationEnabled) Color(0xFF34D399) else MutedSlate
        )
      }
    }
    Switch(
        checked = vibrationEnabled,
        onCheckedChange = onToggle,
        colors = SwitchDefaults.colors(
            checkedThumbColor = ForestNight,
            checkedTrackColor = EmeraldTrail
        ),
        modifier = Modifier.testTag("switch_vibration")
    )
  }
}
