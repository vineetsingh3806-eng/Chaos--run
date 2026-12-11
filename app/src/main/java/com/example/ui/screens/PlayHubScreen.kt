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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChallengeCatalog
import com.example.data.ChallengeDefinition
import com.example.data.ChaosModifier
import com.example.data.DailyChallengeSpec
import com.example.data.LevelTheme
import com.example.data.MasteryCatalog
import com.example.data.Phase4RetentionSnapshot
import com.example.ui.AppScreen
import com.example.ui.GameStateViewModel
import com.example.ui.PlayHubTab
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
import java.util.Locale

/**
 * Play Hub re-exposing existing verified CHAOS RUN systems:
 * - Daily Challenge (OfflineDailyChallengeGenerator + completion tracking)
 * - Mastery Objectives (MasteryCatalog 600 goals + real stored completion state)
 * - Gameplay Modifiers (4 engine-verified ChaosModifiers + isolated modifier records)
 * Plus direct navigation to Character Selection, Touch Controls, and How to Play.
 */
@Composable
fun PlayHubScreen(
    viewModel: GameStateViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
  val activeTab by viewModel.playHubTab.collectAsState()
  val dailySpec by viewModel.dailyChallengeSpec.collectAsState()
  val retention by viewModel.retentionSnapshot.collectAsState()
  val selectedModifiers by viewModel.selectedModifiers.collectAsState()
  val selectedCharacter by viewModel.selectedCharacter.collectAsState()
  val continuousState by viewModel.continuousPersistedState.collectAsState()

  Column(
      modifier = modifier
          .fillMaxSize()
          .background(
              Brush.verticalGradient(
                  colors = listOf(CanopyDeep, Color(0xFF0E2128), ForestNight)
              )
          )
          .safeDrawingPadding()
          .padding(horizontal = 18.dp, vertical = 10.dp)
          .testTag("screen_play_hub")
  ) {
    Column(
        modifier = Modifier
            .widthIn(max = 820.dp)
            .fillMaxSize()
            .align(Alignment.CenterHorizontally)
    ) {
      // Top Header + Quick Access Utility Actions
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
                  .testTag("button_play_hub_back")
          ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MistCream
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
                text = "PLAY HUB",
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
                color = SunGold,
                modifier = Modifier.testTag("text_play_hub_title")
            )
            Text(
                text = "DAILY • MASTERY • MODIFIERS",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
                color = PaleCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
          }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
          val runnerAccent = Color(selectedCharacter.accentColorHex)
          PlayHubUtilityButton(
              icon = Icons.Default.Person,
              label = selectedCharacter.displayName.uppercase(),
              contentDesc = "Choose Runner",
              accent = runnerAccent,
              testTag = "button_play_hub_runners",
              onClick = { viewModel.openCharacterSelection(returnTo = AppScreen.PLAY_HUB) }
          )
          PlayHubUtilityButton(
              icon = Icons.Default.TouchApp,
              label = "CONTROLS",
              contentDesc = "Touch Controls",
              accent = MysticTeal,
              testTag = "button_play_hub_controls",
              onClick = { viewModel.openTouchControls(returnTo = AppScreen.PLAY_HUB) }
          )
          PlayHubUtilityButton(
              icon = Icons.AutoMirrored.Filled.HelpOutline,
              label = "HELP",
              contentDesc = "How to Play",
              accent = AmberRune,
              testTag = "button_play_hub_help",
              onClick = { viewModel.showHowToPlay(returnTo = AppScreen.PLAY_HUB) }
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Primary Mode Tabs
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        PlayHubTabButton(
            label = "DAILY",
            icon = Icons.Default.CalendarToday,
            selected = activeTab == PlayHubTab.DAILY,
            accent = Color(0xFF38BDF8),
            testTag = "tab_play_hub_daily",
            onClick = { viewModel.selectPlayHubTab(PlayHubTab.DAILY) },
            modifier = Modifier.weight(1f)
        )
        PlayHubTabButton(
            label = "MASTERY",
            icon = Icons.Default.EmojiEvents,
            selected = activeTab == PlayHubTab.MASTERY,
            accent = EmeraldTrail,
            testTag = "tab_play_hub_mastery",
            onClick = { viewModel.selectPlayHubTab(PlayHubTab.MASTERY) },
            modifier = Modifier.weight(1f)
        )
        PlayHubTabButton(
            label = if (selectedModifiers.isEmpty()) "MODIFIERS" else "MODIFIERS (${selectedModifiers.size})",
            icon = Icons.Default.Tune,
            selected = activeTab == PlayHubTab.MODIFIERS,
            accent = AmberRune,
            testTag = "tab_play_hub_modifiers",
            onClick = { viewModel.selectPlayHubTab(PlayHubTab.MODIFIERS) },
            modifier = Modifier.weight(1f)
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (activeTab) {
          PlayHubTab.DAILY -> DailyChallengeTabContent(
              spec = dailySpec,
              retention = retention,
              onLaunchDaily = { viewModel.launchDailyChallenge() }
          )
          PlayHubTab.MASTERY -> MasteryObjectivesTabContent(
              retention = retention,
              selectedModifiers = selectedModifiers,
              onLaunchChallenge = { challengeId ->
                viewModel.launchMasteryOrModifierChallenge(challengeId, selectedModifiers)
              }
          )
          PlayHubTab.MODIFIERS -> ModifiersTabContent(
              selectedModifiers = selectedModifiers,
              retention = retention,
              defaultChallengeId = continuousState.activeChallengeId,
              onToggleModifier = { viewModel.toggleModifierSelection(it) },
              onClearModifiers = { viewModel.clearSelectedModifiers() },
              onLaunchWithModifiers = { challengeId ->
                viewModel.launchMasteryOrModifierChallenge(challengeId, selectedModifiers)
              }
          )
        }
      }
    }
  }
}

@Composable
private fun PlayHubUtilityButton(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
  OutlinedButton(
      onClick = onClick,
      shape = RoundedCornerShape(11.dp),
      border = BorderStroke(1.3.dp, accent.copy(alpha = 0.82f)),
      colors = ButtonDefaults.outlinedButtonColors(
          containerColor = CanopySurface,
          contentColor = accent
      ),
      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
      modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag(testTag)
  ) {
    Icon(
        imageVector = icon,
        contentDescription = contentDesc,
        tint = accent,
        modifier = Modifier.size(16.dp)
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
        text = label,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Black,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun PlayHubTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
  val bg = if (selected) accent.copy(alpha = 0.22f) else CanopySurface
  val border = if (selected) accent else CanopyBorder
  val contentColor = if (selected) accent else SlateMist

  Surface(
      shape = RoundedCornerShape(12.dp),
      color = bg,
      border = BorderStroke(if (selected) 1.8.dp else 1.dp, border),
      modifier = modifier
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(12.dp))
          .semantics { this.selected = selected }
          .clickable(onClick = onClick)
          .testTag(testTag)
  ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
          imageVector = icon,
          contentDescription = null,
          tint = contentColor,
          modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
          text = label,
          fontSize = 12.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 0.7.sp,
          color = contentColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun DailyChallengeTabContent(
    spec: DailyChallengeSpec,
    retention: Phase4RetentionSnapshot,
    onLaunchDaily: () -> Unit
) {
  val clearedToday = retention.dailyCompletedDates.contains(spec.dateKey)
  val statusColor = if (clearedToday) EmeraldTrail else Color(0xFF38BDF8)

  Column(
      modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .testTag("section_daily_challenge"),
      verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CanopyPanel)
            .border(1.6.dp, statusColor.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
              text = "DAILY CHALLENGE • ${spec.dateKey}",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 0.9.sp,
              color = Color(0xFF38BDF8),
              modifier = Modifier.testTag("text_daily_date_key")
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
              text = "CH ${spec.challengeOrderIndex} • ${spec.challengeTitle}",
              fontSize = 18.sp,
              fontWeight = FontWeight.Black,
              color = MistCream,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("text_daily_challenge_title")
          )
          Text(
              text = "${formatThemeName(spec.theme)} • Tier: ${spec.adaptiveTier.name}",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = SlateMist
          )
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
              text = if (clearedToday) "CLEARED TODAY" else "READY TO RUN",
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Black,
              color = ForestNight,
              modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(statusColor)
                  .padding(horizontal = 10.dp, vertical = 4.dp)
                  .testTag("text_daily_completion_status")
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
              text = "Total Daily Clears: ${retention.dailyTotalClears}",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = PaleCyan,
              modifier = Modifier.testTag("text_daily_total_clears")
          )
        }
      }

      // Active daily modifier pills
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
            text = "ACTIVE RULES:",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Black,
            color = MutedSlate
        )
        if (spec.modifiers.isEmpty()) {
          Text(
              text = "STANDARD",
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Black,
              color = MistCream,
              modifier = Modifier
                  .clip(RoundedCornerShape(7.dp))
                  .background(CanopySurface)
                  .border(1.dp, CanopyBorder, RoundedCornerShape(7.dp))
                  .padding(horizontal = 8.dp, vertical = 3.dp)
          )
        } else {
          for (mod in spec.modifiers) {
            val modColor = Color(mod.accentColorHex)
            Text(
                text = mod.displayName.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                color = modColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(modColor.copy(alpha = 0.16f))
                    .border(1.dp, modColor.copy(alpha = 0.8f), RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("daily_modifier_chip_${mod.id}")
            )
          }
        }
      }

      Text(
          text = "Offline deterministic daily trial — clearing records today's completion without overwriting your active campaign checkpoint.",
          fontSize = 11.5.sp,
          color = SlateMist
      )

      Button(
          onClick = onLaunchDaily,
          shape = RoundedCornerShape(13.dp),
          colors = ButtonDefaults.buttonColors(
              containerColor = Color(0xFF38BDF8),
              contentColor = ForestNight
          ),
          modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("button_play_daily")
      ) {
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (clearedToday) "REPLAY TODAY'S DAILY" else "PLAY DAILY CHALLENGE",
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp
        )
      }
    }
  }
}

@Composable
private fun MasteryObjectivesTabContent(
    retention: Phase4RetentionSnapshot,
    selectedModifiers: Set<ChaosModifier>,
    onLaunchChallenge: (String) -> Unit
) {
  Column(
      modifier = Modifier
          .fillMaxSize()
          .testTag("section_mastery_objectives"),
      verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Real Stored Progress Summary Banner
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CanopyPanel)
            .border(1.2.dp, EmeraldTrail.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
            text = "MASTERY GOALS: ${retention.totalMasteryStars} / ${MasteryCatalog.totalPossibleStars}",
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            color = EmeraldTrail,
            modifier = Modifier.testTag("text_mastery_summary_count")
        )
        Text(
            text = if (selectedModifiers.isEmpty()) {
              "Each trial has 3 skill goals evaluated automatically on clear."
            } else {
              "Active modifiers (${selectedModifiers.joinToString { it.shortLabel }}) will also apply on launch."
            },
            fontSize = 11.sp,
            color = SlateMist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
      }
    }

    LazyColumn(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("list_mastery_challenges"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
      items(ChallengeCatalog.entries, key = { it.challengeId }) { def ->
        val spec = remember(def.challengeId) { MasteryCatalog.specFor(def.challengeId) }
        val completedIds = retention.masteryByChallenge[def.challengeId]?.completedObjectiveIds ?: emptySet()
        if (spec != null) {
          MasteryChallengeRowCard(
              def = def,
              objectives = spec.objectives,
              completedObjectiveIds = completedIds,
              onPlay = { onLaunchChallenge(def.challengeId) }
          )
        }
      }
    }
  }
}

@Composable
private fun MasteryChallengeRowCard(
    def: ChallengeDefinition,
    objectives: List<com.example.data.MasteryObjectiveSpec>,
    completedObjectiveIds: Set<String>,
    onPlay: () -> Unit
) {
  val earnedCount = objectives.count { completedObjectiveIds.contains(it.id) }
  val allEarned = earnedCount == objectives.size && objectives.isNotEmpty()
  val borderColor = if (allEarned) EmeraldTrail else CanopyBorder

  Column(
      modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(13.dp))
          .background(CanopySurface)
          .border(if (allEarned) 1.6.dp else 1.dp, borderColor, RoundedCornerShape(13.dp))
          .padding(horizontal = 12.dp, vertical = 10.dp)
          .testTag("mastery_challenge_card_${def.challengeId}"),
      verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
            text = "CH ${def.orderIndex} • ${def.title}",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Black,
            color = MistCream,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${formatThemeName(def.theme)} • $earnedCount/${objectives.size} Completed",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (earnedCount > 0) EmeraldTrail else MutedSlate,
            modifier = Modifier.testTag("text_mastery_progress_${def.challengeId}")
        )
      }

      Spacer(modifier = Modifier.width(8.dp))

      Button(
          onClick = onPlay,
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(
              containerColor = MysticTeal,
              contentColor = ForestNight
          ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
          modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("button_play_mastery_${def.challengeId}")
      ) {
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = "Play ${def.title} for Mastery",
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "PLAY",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Black
        )
      }
    }

    for (obj in objectives) {
      val done = completedObjectiveIds.contains(obj.id)
      Row(
          modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(if (done) EmeraldTrail.copy(alpha = 0.14f) else CanopyDeep.copy(alpha = 0.65f))
              .padding(horizontal = 10.dp, vertical = 5.dp)
              .testTag("mastery_objective_${obj.id}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
          Icon(
              imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
              contentDescription = if (done) "Completed" else "Incomplete",
              tint = if (done) EmeraldTrail else MutedSlate,
              modifier = Modifier.size(15.dp)
          )
          Spacer(modifier = Modifier.width(7.dp))
          Column {
            Text(
                text = obj.title,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (done) MistCream else SlateMist
            )
            Text(
                text = obj.description,
                fontSize = 10.sp,
                color = MutedSlate
            )
          }
        }
        Text(
            text = if (done) "DONE" else "OPEN",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            color = if (done) EmeraldTrail else MutedSlate,
            modifier = Modifier.testTag("mastery_objective_status_${obj.id}")
        )
      }
    }
  }
}

@Composable
private fun ModifiersTabContent(
    selectedModifiers: Set<ChaosModifier>,
    retention: Phase4RetentionSnapshot,
    defaultChallengeId: String,
    onToggleModifier: (ChaosModifier) -> Unit,
    onClearModifiers: () -> Unit,
    onLaunchWithModifiers: (String) -> Unit
) {
  val challenges = ChallengeCatalog.entries
  val initialIndex = remember(defaultChallengeId) {
    challenges.indexOfFirst { it.challengeId == defaultChallengeId }.coerceAtLeast(0)
  }
  var targetIndex by remember { mutableIntStateOf(initialIndex) }
  val targetDef = challenges[targetIndex.coerceIn(0, challenges.lastIndex)]
  val comboKey = "${targetDef.challengeId}::${ChaosModifier.canonicalKey(selectedModifiers)}"
  val savedComboRecord = if (selectedModifiers.isEmpty()) null else retention.modifierRecords[comboKey]

  Column(
      modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .testTag("section_modifiers"),
      verticalArrangement = Arrangement.spacedBy(9.dp)
  ) {
    // Active Modifiers Status Strip
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CanopyPanel)
            .border(1.2.dp, AmberRune.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
            text = if (selectedModifiers.isEmpty()) {
              "ACTIVE MODIFIERS: NONE (STANDARD)"
            } else {
              "ACTIVE (${selectedModifiers.size}/4): ${selectedModifiers.joinToString(" + ") { it.shortLabel }} • +${selectedModifiers.size * 25}% SCORE"
            },
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Black,
            color = if (selectedModifiers.isEmpty()) SlateMist else SunGold,
            modifier = Modifier.testTag("text_modifiers_active_summary")
        )
        Text(
            text = "Modifier runs save to isolated records without overwriting campaign progress.",
            fontSize = 10.5.sp,
            color = MutedSlate
        )
      }

      if (selectedModifiers.isNotEmpty()) {
        OutlinedButton(
            onClick = onClearModifiers,
            shape = RoundedCornerShape(9.dp),
            border = BorderStroke(1.dp, MutedSlate),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("button_clear_modifiers")
        ) {
          Text("CLEAR", fontSize = 10.5.sp, fontWeight = FontWeight.Black, color = MistCream)
        }
      }
    }

    // 2x2 Grid of the 4 engine-verified ChaosModifiers
    val mods = ChaosModifier.entries
    for (rowMods in mods.chunked(2)) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        for (mod in rowMods) {
          val isSelected = selectedModifiers.contains(mod)
          ModifierToggleCard(
              modifierSpec = mod,
              isSelected = isSelected,
              onToggle = { onToggleModifier(mod) },
              modifier = Modifier.weight(1f)
          )
        }
      }
    }

    // Target Trial Selector + Launch Bar
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(CanopySurface)
            .border(1.2.dp, CanopyBorder, RoundedCornerShape(13.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      IconButton(
          onClick = { targetIndex = (targetIndex - 1 + challenges.size) % challenges.size },
          modifier = Modifier
              .size(48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(CanopyDeep)
              .testTag("button_modifier_prev_challenge")
      ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = "Previous Challenge",
            tint = PaleCyan
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
            text = "TRIAL CH ${targetDef.orderIndex} • ${targetDef.title}",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Black,
            color = MistCream,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_modifier_target_challenge")
        )
        Text(
            text = when {
              selectedModifiers.isEmpty() -> "Select modifiers above to track combo clears"
              savedComboRecord != null && savedComboRecord.clearsCount > 0 -> {
                "Combo Best: %.1fs • %d Clear(s)".format(
                    Locale.US,
                    savedComboRecord.bestTimeMs / 1000f,
                    savedComboRecord.clearsCount
                )
              }
              else -> "No clear recorded for this modifier combo yet"
            },
            fontSize = 10.5.sp,
            color = if (savedComboRecord != null && savedComboRecord.clearsCount > 0) EmeraldTrail else MutedSlate,
            modifier = Modifier.testTag("text_modifier_record_status")
        )
      }

      IconButton(
          onClick = { targetIndex = (targetIndex + 1) % challenges.size },
          modifier = Modifier
              .size(48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(CanopyDeep)
              .testTag("button_modifier_next_challenge")
      ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Next Challenge",
            tint = PaleCyan
        )
      }

      Button(
          onClick = { onLaunchWithModifiers(targetDef.challengeId) },
          shape = RoundedCornerShape(11.dp),
          colors = ButtonDefaults.buttonColors(
              containerColor = AmberRune,
              contentColor = ForestNight
          ),
          modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("button_launch_modifier_run")
      ) {
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = if (selectedModifiers.isEmpty()) "PLAY TRIAL" else "PLAY MODIFIED",
            fontSize = 12.sp,
            fontWeight = FontWeight.Black
        )
      }
    }
  }
}

@Composable
private fun ModifierToggleCard(
    modifierSpec: ChaosModifier,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
  val accent = Color(modifierSpec.accentColorHex)
  val bg = if (isSelected) accent.copy(alpha = 0.16f) else CanopySurface
  val borderColor = if (isSelected) accent else CanopyBorder

  Surface(
      shape = RoundedCornerShape(13.dp),
      color = bg,
      border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, borderColor),
      modifier = modifier
          .heightIn(min = 72.dp)
          .clip(RoundedCornerShape(13.dp))
          .semantics { selected = isSelected }
          .clickable(onClick = onToggle)
          .testTag("modifier_card_${modifierSpec.id}")
  ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
            text = modifierSpec.displayName,
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            color = if (isSelected) MistCream else SlateMist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (isSelected) accent else CanopyDeep)
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .testTag("modifier_status_${modifierSpec.id}")
        ) {
          Text(
              text = if (isSelected) "ACTIVE" else "OFF",
              fontSize = 9.sp,
              fontWeight = FontWeight.Black,
              color = if (isSelected) ForestNight else MutedSlate
          )
        }
      }
      Text(
          text = modifierSpec.description,
          fontSize = 10.5.sp,
          lineHeight = 14.sp,
          color = SlateMist,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
      )
    }
  }
}

private fun formatThemeName(theme: LevelTheme): String = when (theme) {
  LevelTheme.WHISPERING_WOODS -> "Whispering Woods"
  LevelTheme.HOLLOW_OF_ECHOES -> "Hollow of Echoes"
  LevelTheme.RUINS_OF_LOST_KING -> "Ruins of Lost King"
  LevelTheme.MONSOON_RUN -> "Monsoon Run"
  LevelTheme.TEMPLE_OF_LAST_LIGHT -> "Temple of Last Light"
}
