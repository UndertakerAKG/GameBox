package com.watersort.game.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.watersort.game.ui.theme.GameThemePalette
import kotlin.math.roundToInt

/**
 * Animated pulsing ring + bouncing finger pointer indicating exactly which bottle to tap
 * during the interactive tutorial level.
 */
@Composable
fun TutorialPointerOverlay(
    targetBottleIndex: Int?,
    bottleRects: Map<Int, Rect>,
    arenaOrigin: Offset,
    modifier: Modifier = Modifier
) {
    if (targetBottleIndex == null) return
    val rectRoot = bottleRects[targetBottleIndex] ?: return
    val rect = rectRoot.translate(-arenaOrigin.x, -arenaOrigin.y)

    val infinite = rememberInfiniteTransition(label = "tutorialPointer")
    val bouncePx by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fingerBounce"
    )
    val ringScale by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tapRing"
    )
    val ringAlpha by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tapRingAlpha"
    )

    val density = LocalDensity.current
    val fingerSizePx = with(density) { 38.dp.toPx() }

    Box(modifier = modifier.fillMaxSize()) {
        // Pulsing ripple ring near the center of the target bottle
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ringCenter = Offset(rect.center.x, rect.bottom - rect.height * 0.25f)
            val baseRadius = rect.width * 0.42f
            drawCircle(
                color = Color(0xFFFFD166).copy(alpha = ringAlpha),
                radius = baseRadius * ringScale,
                center = ringCenter,
                style = Stroke(width = 5f)
            )
        }

        // Bouncing pointing hand right below the target bottle
        Text(
            text = "👆",
            fontSize = 32.sp,
            modifier = Modifier.offset {
                IntOffset(
                    x = (rect.center.x - fingerSizePx * 0.5f).roundToInt(),
                    y = (rect.bottom + 4f + bouncePx).roundToInt()
                )
            }
        )
    }
}

@Composable
fun TutorialCompleteDialog(
    palette: GameThemePalette,
    onStartRealGame: () -> Unit,
    onReplayTutorial: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        val cardBg = if (palette.isDark) Color(0xFF1B264F) else Color(0xFFFFFAF5)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(cardBg)
                .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "🎓", fontSize = 46.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "教程通关！",
                fontSize = 25.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "你已经完全掌握倒水瓶规则啦！\n随时可以点击右上角「?」回顾玩法或使用撤销/提示道具。",
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onStartRealGame,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
            ) {
                Text(
                    text = "开始正式闯关  →",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onReplayTutorial,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "再练一次教程",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
            }
        }
    }
}
