package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CharacterSkill
import com.example.ui.theme.CanopyBorder
import com.example.ui.theme.CanopyDeep
import com.example.ui.theme.CanopySurface
import com.example.ui.theme.MistCream
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SlateMist

@Composable
internal fun CharacterSkillUnlocksSection(
    unlockedSkills: Set<CharacterSkill>
) {
  Column(
      modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(bottom = 8.dp)
          .testTag("rewards_scroll_container"),
      verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    for (skill in CharacterSkill.sortedByMilestone) {
      CharacterSkillMilestoneCard(
          skill = skill,
          unlocked = unlockedSkills.contains(skill)
      )
    }
  }
}

@Composable
private fun CharacterSkillMilestoneCard(
    skill: CharacterSkill,
    unlocked: Boolean
) {
  val accent = Color(skill.accentColorHex)
  val cardBg = if (unlocked) Color(0xFF132D36) else CanopySurface.copy(alpha = 0.88f)
  val borderColor = if (unlocked) accent else CanopyBorder

  Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(cardBg)
          .border(
              width = if (unlocked) 1.8.dp else 1.dp,
              color = borderColor,
              shape = RoundedCornerShape(14.dp)
          )
          .padding(horizontal = 14.dp, vertical = 12.dp)
          .testTag("skill_card_${skill.id}")
  ) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
    ) {
      Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(if (unlocked) accent.copy(alpha = 0.22f) else CanopyDeep.copy(alpha = 0.7f))
              .border(
                  width = 1.2.dp,
                  color = if (unlocked) accent.copy(alpha = 0.78f) else CanopyBorder,
                  shape = CircleShape
              )
      ) {
        Icon(
            imageVector = if (unlocked) Icons.Default.CheckCircle else Icons.Default.Lock,
            contentDescription = if (unlocked) "Unlocked" else "Locked",
            tint = if (unlocked) accent else MutedSlate,
            modifier = Modifier.size(20.dp)
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column {
        Text(
            text = skill.displayName,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Black,
            color = if (unlocked) MistCream else MutedSlate,
            modifier = Modifier.testTag("skill_name_${skill.id}")
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = skill.description,
            fontSize = 11.5.sp,
            color = if (unlocked) SlateMist else Color(0xFF64748B)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (unlocked) {
              "Unlocked at Level ${skill.requiredLevelOrder}: ${skill.requiredLevelTitle}"
            } else {
              "Requires Level ${skill.requiredLevelOrder}: ${skill.requiredLevelTitle}"
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (unlocked) accent else Color(0xFFFBBF24),
            modifier = Modifier.testTag(
                if (unlocked) "skill_milestone_${skill.id}" else "skill_requirement_${skill.id}"
            )
        )
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    Text(
        text = if (unlocked) "UNLOCKED" else "LOCKED",
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 0.6.sp,
        color = if (unlocked) CanopyDeep else MutedSlate,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (unlocked) accent else CanopyDeep.copy(alpha = 0.75f))
            .border(
                width = 1.dp,
                color = if (unlocked) accent else CanopyBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag("skill_status_${skill.id}")
    )
  }
}
