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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LevelTheme
import com.example.ui.AppScreen
import com.example.ui.CampaignLevelUi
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
import com.example.ui.theme.SunGold

private data class LevelRangeBand(
    val id: String,
    val label: String,
    val startOrder: Int,
    val endOrder: Int
)

private val CAMPAIGN_BANDS = listOf(
    LevelRangeBand("1_10", "1–10", 1, 10),
    LevelRangeBand("11_30", "11–30", 11, 30),
    LevelRangeBand("31_60", "31–60", 31, 60),
    LevelRangeBand("61_100", "61–100", 61, 100),
    LevelRangeBand("101_150", "101–150", 101, 150),
    LevelRangeBand("151_200", "151–200", 151, 200),
    LevelRangeBand("all", "ALL 200", 1, 200)
)

/**
 * Clean, straightforward 200-level Campaign Level Selection screen.
 * Displays unlocked, completed, current, and locked states clearly with zero progression clutter.
 */
@Composable
fun LevelSelectScreen(
    viewModel: GameStateViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
  val campaignLevels by viewModel.campaignLevels.collectAsState()
  val highestUnlocked by viewModel.highestUnlockedOrderIndex.collectAsState()
  val selectedCharacter by viewModel.selectedCharacter.collectAsState()
  val completedCount = remember(campaignLevels) { campaignLevels.count { it.isCompleted } }
  val totalLevels = campaignLevels.size.coerceAtLeast(1)

  val initialBandId = remember(highestUnlocked) {
    CAMPAIGN_BANDS.firstOrNull {
      it.id != "all" && highestUnlocked in it.startOrder..it.endOrder
    }?.id ?: "1_10"
  }
  var selectedBandId by remember { mutableStateOf(initialBandId) }
  val activeBand = remember(selectedBandId) {
    CAMPAIGN_BANDS.firstOrNull { it.id == selectedBandId } ?: CAMPAIGN_BANDS.first()
  }
  val visibleLevels = remember(campaignLevels, activeBand) {
    campaignLevels.filter { it.orderIndex in activeBand.startOrder..activeBand.endOrder }
  }
  val runnerAccent = Color(selectedCharacter.accentColorHex)

  Column(
      modifier = modifier
          .fillMaxSize()
          .background(
              Brush.verticalGradient(
                  colors = listOf(CanopyDeep, Color(0xFF0E2128), ForestNight)
              )
          )
          .safeDrawingPadding()
          .padding(horizontal = 18.dp, vertical = 12.dp)
          .testTag("screen_level_select")
  ) {
    Column(
        modifier = Modifier
            .widthIn(max = 880.dp)
            .fillMaxSize()
            .align(Alignment.CenterHorizontally)
    ) {
      // Header bar: Back + Title/Progress + Quick Runner button
      Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
          IconButton(
              onClick = onBack,
              modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(CanopySurface)
                  .border(1.5.dp, MysticTeal, RoundedCornerShape(12.dp))
                  .testTag("button_level_select_back")
          ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Main Menu",
                tint = MistCream
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
                text = "SELECT LEVEL",
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
                color = SunGold,
                modifier = Modifier.testTag("text_level_select_title")
            )
            Text(
                text = "$completedCount / $totalLevels CLEARED  •  UNLOCKED UP TO LEVEL $highestUnlocked",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = PaleCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("text_level_select_summary")
            )
          }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Quick Character Selection shortcut
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CanopySurface,
            border = BorderStroke(1.4.dp, runnerAccent.copy(alpha = 0.9f)),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  viewModel.openCharacterSelection(returnTo = AppScreen.LEVEL_SELECT)
                }
                .testTag("button_level_select_characters")
        ) {
          Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = "Change Runner",
                tint = runnerAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = selectedCharacter.displayName.uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                color = MistCream,
                maxLines = 1
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Range filter bar so all 200 levels are 1 tap away
      LazyRow(
          modifier = Modifier
              .fillMaxWidth()
              .testTag("level_select_band_row"),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(vertical = 2.dp)
      ) {
        items(CAMPAIGN_BANDS, key = { it.id }) { band ->
          val isSelected = band.id == activeBand.id
          Surface(
              shape = RoundedCornerShape(11.dp),
              color = if (isSelected) AmberRune else CanopyPanel,
              border = BorderStroke(
                  width = if (isSelected) 1.6.dp else 1.dp,
                  color = if (isSelected) SunGold else CanopyBorder
              ),
              modifier = Modifier
                  .heightIn(min = 40.dp)
                  .clip(RoundedCornerShape(11.dp))
                  .clickable { selectedBandId = band.id }
                  .testTag("level_band_${band.id}")
          ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
              Text(
                  text = band.label,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Black,
                  letterSpacing = 0.5.sp,
                  color = if (isSelected) ForestNight else MistCream
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Campaign level grid
      LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 152.dp),
          modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .testTag("level_select_grid"),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 12.dp)
      ) {
        items(visibleLevels, key = { it.challengeId }) { level ->
          CampaignLevelCard(
              level = level,
              onClick = {
                if (level.isUnlocked) {
                  viewModel.startCampaignLevel(level.challengeId, enforceUnlock = true)
                }
              }
          )
        }
      }
    }
  }
}

@Composable
private fun CampaignLevelCard(
    level: CampaignLevelUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
  val themeAccent = themeAccentColor(level.theme)
  val borderColor = when {
    level.isCurrent -> AmberRune
    level.isCompleted -> EmeraldTrail.copy(alpha = 0.85f)
    level.isUnlocked -> themeAccent.copy(alpha = 0.72f)
    else -> CanopyBorder
  }
  val containerColor = when {
    level.isCurrent -> Color(0xFF1A2F38)
    level.isUnlocked -> CanopyPanel
    else -> Color(0xFF0A161C)
  }
  val statusLabel = when {
    level.isCurrent -> "NEXT"
    level.isCompleted -> "CLEARED"
    level.isUnlocked -> "PLAY"
    else -> "LOCKED"
  }

  Surface(
      shape = RoundedCornerShape(14.dp),
      color = containerColor,
      border = BorderStroke(if (level.isCurrent) 2.dp else 1.2.dp, borderColor),
      modifier = modifier
          .fillMaxWidth()
          .heightIn(min = 96.dp)
          .alpha(if (level.isUnlocked) 1f else 0.58f)
          .clip(RoundedCornerShape(14.dp))
          .semantics {
            contentDescription = "Level ${level.orderIndex}, ${level.title}, $statusLabel"
          }
          .clickable(enabled = level.isUnlocked, onClick = onClick)
          .testTag("level_card_${level.challengeId}")
  ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top row: Level number pill + status indicator
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          Box(
              modifier = Modifier
                  .size(8.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (level.isUnlocked) themeAccent else MutedSlate)
          )
          Text(
              text = "LEVEL ${level.orderIndex}",
              fontSize = 13.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 0.5.sp,
              color = if (level.isCurrent) SunGold else MistCream
          )
        }

        when {
          !level.isUnlocked -> {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Locked",
                tint = MutedSlate,
                modifier = Modifier.size(16.dp)
            )
          }
          level.isCompleted -> {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Completed",
                tint = EmeraldTrail,
                modifier = Modifier.size(17.dp)
            )
          }
          level.isCurrent -> {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(AmberRune)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                  text = "NEXT",
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Black,
                  color = ForestNight
              )
            }
          }
          else -> {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Playable",
                tint = PaleCyan,
                modifier = Modifier.size(17.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Level Title
      Text(
          text = level.title,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = if (level.isUnlocked) MistCream else MutedSlate,
          maxLines = 2,
          lineHeight = 15.sp,
          overflow = TextOverflow.Ellipsis
      )

      Spacer(modifier = Modifier.height(6.dp))

      // Bottom metadata row: Stars (if cleared) or subtle theme tag
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
            text = themeShortLabel(level.theme),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (level.isUnlocked) themeAccent else MutedSlate,
            maxLines = 1
        )
        if (level.isCompleted && level.stars > 0) {
          Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            for (s in 1..3) {
              Icon(
                  imageVector = Icons.Default.Star,
                  contentDescription = null,
                  tint = if (s <= level.stars) SunGold else Color(0xFF283A44),
                  modifier = Modifier.size(12.dp)
              )
            }
          }
        }
      }
    }
  }
}

private fun themeAccentColor(theme: LevelTheme): Color = when (theme) {
  LevelTheme.WHISPERING_WOODS -> Color(0xFF34D399)
  LevelTheme.HOLLOW_OF_ECHOES -> Color(0xFF38BDF8)
  LevelTheme.RUINS_OF_LOST_KING -> Color(0xFFFBBF24)
  LevelTheme.MONSOON_RUN -> Color(0xFF60A5FA)
  LevelTheme.TEMPLE_OF_LAST_LIGHT -> Color(0xFFC084FC)
}

private fun themeShortLabel(theme: LevelTheme): String = when (theme) {
  LevelTheme.WHISPERING_WOODS -> "Woods"
  LevelTheme.HOLLOW_OF_ECHOES -> "Cavern"
  LevelTheme.RUINS_OF_LOST_KING -> "Ruins"
  LevelTheme.MONSOON_RUN -> "Monsoon"
  LevelTheme.TEMPLE_OF_LAST_LIGHT -> "Temple"
}
