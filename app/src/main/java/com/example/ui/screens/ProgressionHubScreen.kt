package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CharacterSkill
import com.example.ui.AppScreen
import com.example.ui.GameStateViewModel
import com.example.ui.theme.AmberRune
import com.example.ui.theme.CanopyBorder
import com.example.ui.theme.CanopyDeep
import com.example.ui.theme.CanopyPanel
import com.example.ui.theme.CanopySurface
import com.example.ui.theme.ForestNight
import com.example.ui.theme.MistCream
import com.example.ui.theme.MysticTeal
import com.example.ui.theme.PaleCyan
import com.example.ui.theme.SlateMist
import com.example.ui.theme.SunGold

/**
 * Dedicated Rewards screen used exclusively for milestone-based Character Skill Unlocks.
 * Displays each skill, its required campaign level, and clearly distinguished locked/unlocked states.
 */
@Composable
fun ProgressionHubScreen(
    viewModel: GameStateViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
  val retention by viewModel.retentionSnapshot.collectAsState()
  val selectedCharacter by viewModel.selectedCharacter.collectAsState()
  val unlockedCount = retention.unlockedSkills.size
  val totalSkills = CharacterSkill.entries.size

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
          .testTag("screen_progression_hub")
  ) {
    Column(
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxSize()
            .align(Alignment.CenterHorizontally)
    ) {
      // Top Header Bar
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
                  .testTag("button_hub_back")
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
                text = "REWARDS",
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp,
                color = Color(0xFFFFD700),
                modifier = Modifier.testTag("text_rewards_title")
            )
            Text(
                text = "CHARACTER SKILL UNLOCKS",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = PaleCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("text_rewards_subtitle")
            )
          }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(11.dp))
                .background(CanopySurface)
                .border(1.2.dp, MysticTeal.copy(alpha = 0.85f), RoundedCornerShape(11.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .testTag("hub_unlocked_skills_badge")
        ) {
          Icon(
              imageVector = Icons.Default.Bolt,
              contentDescription = "Unlocked Skills",
              tint = SunGold,
              modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
              text = "$unlockedCount/$totalSkills UNLOCKED",
              fontSize = 12.sp,
              fontWeight = FontWeight.Black,
              color = Color(0xFFE0F2FE)
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Milestone guidance strip + accessible Character Selection entry point
      Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(CanopyPanel)
              .border(1.dp, CanopyBorder, RoundedCornerShape(12.dp))
              .padding(horizontal = 14.dp, vertical = 7.dp)
              .testTag("card_skill_unlocks_summary")
      ) {
        Text(
            text = "Complete designated campaign levels to unlock runner skills automatically.",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = SlateMist,
            modifier = Modifier.weight(1f)
        )
        val runnerAccent = Color(selectedCharacter.accentColorHex)
        OutlinedButton(
            onClick = { viewModel.openPlayHub(returnTo = AppScreen.PROGRESSION_HUB) },
            shape = RoundedCornerShape(11.dp),
            border = BorderStroke(1.5.dp, AmberRune.copy(alpha = 0.85f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = CanopySurface,
                contentColor = AmberRune
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("button_open_play_hub")
        ) {
          Icon(
              imageVector = Icons.Default.Explore,
              contentDescription = "Open Play Hub",
              tint = AmberRune,
              modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
              text = "PLAY HUB",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 0.6.sp,
              maxLines = 1
          )
        }
        OutlinedButton(
            onClick = { viewModel.openCharacterSelection(returnTo = AppScreen.PROGRESSION_HUB) },
            shape = RoundedCornerShape(11.dp),
            border = BorderStroke(1.5.dp, runnerAccent.copy(alpha = 0.85f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = CanopySurface,
                contentColor = runnerAccent
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("button_open_character_selection")
        ) {
          Icon(
              imageVector = Icons.Default.Person,
              contentDescription = "Select Runner",
              tint = runnerAccent,
              modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
              text = "RUNNERS • ${selectedCharacter.displayName.uppercase()}",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 0.6.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Rewards Body: Exclusively Character Skill Unlocks
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        CharacterSkillUnlocksSection(unlockedSkills = retention.unlockedSkills)
      }
    }
  }
}
