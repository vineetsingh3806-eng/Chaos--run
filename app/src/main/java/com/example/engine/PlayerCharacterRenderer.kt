package com.example.engine

import android.graphics.Canvas
import com.example.data.AaravState
import com.example.data.DeathChoreographyType
import com.example.data.PlayableCharacter
import com.example.data.Player
import kotlin.math.PI
import kotlin.math.sin

/**
 * Unified 60 FPS character renderer supporting all four playable runners
 * (Aarav, Golu, Vega, Roko) across all 8 animation states and Settings previews.
 * Reuses pre-allocated paints/paths for zero per-frame allocations.
 */
class PlayerCharacterRenderer(
    private val aaravRenderer: AaravCharacterRenderer = AaravCharacterRenderer()
) {
  private val alternateDrawers = AlternateCharacterDrawers()
  private val previewPlayer = Player(x = 0f, y = 0f)

  fun drawCharacter(
      canvas: Canvas,
      character: PlayableCharacter,
      player: Player,
      cameraX: Float,
      cameraY: Float
  ) {
    if (character == PlayableCharacter.AARAV) {
      aaravRenderer.drawPlayer(canvas, player, cameraX, cameraY)
      return
    }

    if (player.invulnerableFrames % 4 in 1..2) {
      return
    }

    val screenX = player.x - cameraX
    val screenY = player.y - cameraY

    canvas.save()
    canvas.translate(screenX + player.collisionWidth / 2f, screenY + player.collisionHeight)

    if (!player.facingRight) {
      canvas.scale(-1f, 1f)
    }

    applyStateBodyTransform(canvas, player)

    val tick = player.stateTimerFrames
    when (character) {
      PlayableCharacter.GOLU -> alternateDrawers.drawGolu(canvas, player, tick)
      PlayableCharacter.VEGA -> alternateDrawers.drawVega(canvas, player, tick)
      PlayableCharacter.ROKO -> alternateDrawers.drawRoko(canvas, player, tick)
      PlayableCharacter.AARAV -> Unit
    }

    canvas.restore()
  }

  /**
   * Renders a clean, centered vector character preview for Settings selection cards
   * and automated multi-state rendering tests.
   */
  fun drawPreview(
      canvas: Canvas,
      character: PlayableCharacter,
      width: Float,
      height: Float,
      animTick: Int = 0,
      state: AaravState = AaravState.IDLE,
      facingRight: Boolean = true
  ) {
    if (width <= 0f || height <= 0f) return
    val scale = (minOf(width / 46f, height / 64f)).coerceAtLeast(0.4f)

    previewPlayer.x = 0f
    previewPlayer.y = 0f
    previewPlayer.vx = if (state == AaravState.RUN) 3.8f else 0f
    previewPlayer.vy = when (state) {
      AaravState.JUMP_UP -> -8f
      AaravState.FALL_DOWN -> 6f
      else -> 0f
    }
    previewPlayer.facingRight = facingRight
    previewPlayer.state = state
    previewPlayer.stateTimerFrames = animTick
    previewPlayer.invulnerableFrames = 0

    canvas.save()
    canvas.translate(width * 0.5f, height * 0.90f)
    canvas.scale(scale, scale)
    // Offset camera so character bottom-center lands cleanly at (0, 0)
    drawCharacter(
        canvas = canvas,
        character = character,
        player = previewPlayer,
        cameraX = previewPlayer.collisionWidth * 0.5f,
        cameraY = previewPlayer.collisionHeight
    )
    canvas.restore()
  }

  private fun applyStateBodyTransform(canvas: Canvas, player: Player) {
    when (player.state) {
      AaravState.DEATH -> applyDeathChoreographyTransform(canvas, player)
      AaravState.LAND -> {
        val squashProgress = (player.stateTimerFrames.coerceAtMost(6)) / 6f
        val scaleY = 0.80f + 0.20f * squashProgress
        val scaleX = 1.15f - 0.15f * squashProgress
        canvas.scale(scaleX, scaleY)
      }
      AaravState.JUMP_UP -> canvas.scale(0.92f, 1.08f)
      AaravState.FALL_DOWN -> canvas.scale(0.96f, 1.04f)
      AaravState.DAMAGE -> {
        canvas.rotate(-8f)
        canvas.scale(1.06f, 0.94f)
      }
      else -> Unit
    }
  }

  companion object {
    fun applyDeathChoreographyTransform(canvas: Canvas, player: Player) {
      val p = player.deathChoreographyProgress.coerceIn(0f, 1f)
      when (player.activeDeathChoreography) {
        DeathChoreographyType.PANCAKE_SQUASH,
        DeathChoreographyType.BOULDER_CRUSH -> {
          val squash = (p * 1.55f).coerceIn(0f, 1f)
          val elasticBounce = if (p > 0.35f) sin(((p - 0.35f) / 0.65f) * PI).toFloat() * 0.08f else 0f
          val scaleX = 1f + 1.28f * squash - elasticBounce * 1.1f
          val scaleY = (1f - 0.84f * squash + elasticBounce).coerceAtLeast(0.14f)
          canvas.scale(scaleX, scaleY)
        }
        DeathChoreographyType.HUNGRY_FLOOR_SWALLOW -> {
          val shrink = (1f - 0.86f * p).coerceAtLeast(0.12f)
          canvas.translate(0f, -14f * (1f - p))
          canvas.rotate(sin(p * 26.0).toFloat() * 18f)
          canvas.scale(shrink, shrink)
        }
        DeathChoreographyType.SKY_HIGH_IMPALE -> {
          if (p < 0.48f) {
            canvas.scale(0.84f, 1.22f)
          } else {
            canvas.translate(0f, -26f)
            canvas.rotate(180f)
            canvas.scale(1.32f, 0.42f)
            canvas.translate(0f, 26f)
          }
        }
        DeathChoreographyType.FAKE_EXIT_SLICE -> {
          canvas.translate(0f, -20f)
          canvas.rotate(-68f * p)
          canvas.scale(1.08f, (0.95f - 0.22f * p).coerceAtLeast(0.65f))
          canvas.translate(0f, 20f)
        }
        DeathChoreographyType.WALL_PUNCH_KNOCKOUT,
        DeathChoreographyType.PENDULUM_SMASH -> {
          canvas.translate(0f, -24f)
          canvas.rotate(p * 480f)
          if (p > 0.72f) {
            val splat = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
            canvas.scale(1f - 0.35f * splat, 1f + 0.35f * splat)
          }
          canvas.translate(0f, 24f)
        }
        DeathChoreographyType.BEAR_TRAP_CHOMP -> {
          val shiver = sin(p * 42.0).toFloat() * 3.2f * (1f - p * 0.4f)
          canvas.translate(shiver, 0f)
          canvas.scale(0.86f, 1.10f)
        }
        DeathChoreographyType.BRIDGE_PLUNGE -> {
          canvas.translate(0f, -22f)
          canvas.rotate(165f * p)
          canvas.scale(0.92f, 1.06f)
          canvas.translate(0f, 22f)
        }
        DeathChoreographyType.COMBO_CHAIN -> {
          canvas.translate(0f, -24f)
          if (p < 0.55f) {
            canvas.rotate(p * 540f)
          } else {
            val splat = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
            canvas.rotate(297f)
            canvas.scale(1f + 0.42f * splat, (1f - 0.48f * splat).coerceAtLeast(0.45f))
          }
          canvas.translate(0f, 24f)
        }
        DeathChoreographyType.NONE,
        DeathChoreographyType.GENERIC_SPIN -> {
          val progress = (player.stateTimerFrames / 24f).coerceIn(0f, 1f)
          canvas.translate(0f, -24f)
          canvas.rotate(player.stateTimerFrames * 19f)
          val scale = 1.0f + 0.14f * sin(progress * PI).toFloat()
          canvas.scale(scale, scale)
          canvas.translate(0f, 24f)
        }
      }
    }
  }
}
