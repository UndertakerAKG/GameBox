package com.watersort.game.hub

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.ui.theme.GameThemePalette

/**
 * Fits a child container with exact [aspectRatio] (width / height) strictly inside both
 * available parent width and height, preventing any vertical or horizontal clipping across
 * Phone & Tablet in both Portrait and Landscape orientations.
 */
@Composable
fun FitAspectBox(
    aspectRatio: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val safeRatio = aspectRatio.coerceAtLeast(0.2f)
        val widthFromHeight = maxHeight * safeRatio
        val finalW = minOf(maxWidth, widthFromHeight)
        val finalH = finalW / safeRatio
        Box(
            modifier = Modifier.size(width = finalW, height = finalH),
            content = content
        )
    }
}

/**
 * Two-mode adaptive game body:
 * - Portrait (Phone & PAD): Vertical stack (optional topBar -> board -> bottomControls)
 * - Landscape (Phone & PAD): Side-by-side 2-pane Row (Board on left, Controls Deck on right)
 */
@Composable
fun ColumnScope.ResponsiveGameLayout(
    windowInfo: AdaptiveWindowInfo,
    boardContent: @Composable BoxScope.() -> Unit,
    controlsContent: @Composable ColumnScope.() -> Unit
) {
    if (windowInfo.useTwoPaneGameLayout) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                when {
                    windowInfo.isLargeTablet -> 24.dp
                    windowInfo.isTablet -> 18.dp
                    else -> 12.dp
                }
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(windowInfo.twoPaneBoardWeight)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
                content = boardContent
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = windowInfo.maxControlsWidth)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(
                        if (windowInfo.isCompactPhoneLandscape) 7.dp else 10.dp,
                        Alignment.CenterVertically
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = controlsContent
                )
            }
        }
    } else {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
            content = boardContent
        )
        Spacer(
            modifier = Modifier.height(
                when {
                    windowInfo.isLargeTablet -> 16.dp
                    windowInfo.isTablet -> 14.dp
                    windowInfo.isTallPhone -> 12.dp
                    else -> 8.dp
                }
            )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = windowInfo.maxControlsWidth)
                .padding(bottom = windowInfo.bottomErgonomicPadding),
            verticalArrangement = Arrangement.spacedBy(if (windowInfo.isLargeTablet) 10.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = controlsContent
        )
    }
}

/**
 * Shared themed scaffold for every mini-game in the Offline Collection.
 * Supports Phone & Tablet, Portrait & Landscape, optional Level Picker trigger on center title pill,
 * and Senior-friendly generous touch targets.
 */
@Composable
fun MiniGameScaffold(
    game: MiniGameDescriptor,
    palette: GameThemePalette,
    subtitle: String,
    isTutorialMode: Boolean,
    tutorialBannerText: String?,
    showRulesSheet: Boolean,
    controlSizeTier: ControlSizeTier = ControlSizeTier.LARGE,
    onOpenLevels: (() -> Unit)? = null,
    onBackToHub: () -> Unit,
    onOpenRules: () -> Unit,
    onCloseRules: () -> Unit,
    onStartTutorial: () -> Unit,
    onSkipTutorial: () -> Unit,
    onRestart: () -> Unit,
    content: @Composable ColumnScope.(AdaptiveWindowInfo) -> Unit
) {
    val windowInfo = rememberAdaptiveWindowInfo(controlSizeTier)
    BackHandler(onBack = onBackToHub)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.backgroundTop, palette.backgroundMid, palette.backgroundBottom)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientOrb1, Color.Transparent),
                    center = Offset(size.width * 0.14f, size.height * 0.15f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.14f, size.height * 0.15f),
                radius = size.width * 0.65f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientOrb2, Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.78f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.88f, size.height * 0.78f),
                radius = size.width * 0.65f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(
                    horizontal = windowInfo.horizontalPadding,
                    vertical = if (windowInfo.isCompactPhoneLandscape) 4.dp else if (windowInfo.isLandscape) 8.dp else 10.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Responsive Top Bar — center pill takes remaining width safely with ellipsis
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallGlassCircleButton(
                    label = "←",
                    palette = palette,
                    sizeDp = windowInfo.headerIconSize,
                    onClick = onBackToHub
                )

                val levelClickMod = if (onOpenLevels != null && !isTutorialMode) {
                    Modifier.clickable(onClick = onOpenLevels)
                } else Modifier

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surfaceGlass)
                        .border(
                            1.dp,
                            if (isTutorialMode) Color(0xAAFFD166) else palette.surfaceBorder,
                            RoundedCornerShape(18.dp)
                        )
                        .then(levelClickMod)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when {
                            isTutorialMode -> "🎓 ${game.title}·教程"
                            onOpenLevels != null -> "${game.iconEmoji} ${game.title} ▾"
                            else -> "${game.iconEmoji} ${game.title}"
                        },
                        fontSize = windowInfo.headerTitleSize,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontSize = if (windowInfo.seniorMode) 12.sp else 11.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isTutorialMode) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surfaceGlass)
                            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(16.dp))
                            .clickable(onClick = onSkipTutorial)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "跳过",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    val btnSize = windowInfo.headerIconSize
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onOpenLevels != null) {
                            SmallGlassCircleButton(label = "☰", palette = palette, sizeDp = btnSize, onClick = onOpenLevels)
                        }
                        SmallGlassCircleButton(label = "?", palette = palette, sizeDp = btnSize, onClick = onOpenRules)
                        SmallGlassCircleButton(label = "↻", palette = palette, sizeDp = btnSize, onClick = onRestart)
                    }
                }
            }

            if (tutorialBannerText != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x33FFD166))
                        .border(1.3.dp, Color(0xCCFFD166), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tutorialBannerText,
                        fontSize = if (windowInfo.seniorMode) 14.sp else 12.5.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            content(windowInfo)
        }

        if (showRulesSheet) {
            SharedGameGuideSheet(
                game = game,
                palette = palette,
                onStartTutorial = onStartTutorial,
                onDismiss = onCloseRules
            )
        }
    }
}

@Composable
fun SmallGlassCircleButton(
    label: String,
    palette: GameThemePalette,
    sizeDp: androidx.compose.ui.unit.Dp = 44.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(palette.surfaceGlass)
            .border(1.2.dp, palette.surfaceBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun GlassChipButton(
    text: String,
    selected: Boolean = false,
    palette: GameThemePalette,
    modifier: Modifier = Modifier,
    windowInfo: AdaptiveWindowInfo? = null,
    onClick: () -> Unit
) {
    val h = windowInfo?.chipHeight ?: 44.dp
    val sp = windowInfo?.chipFontSize ?: 14.sp
    Box(
        modifier = modifier
            .height(h)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.accentPrimary else palette.surfaceGlass)
            .border(
                1.2.dp,
                if (selected) Color.White.copy(alpha = 0.65f) else palette.surfaceBorder,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) {
                if (palette.isDark) Color(0xFF0A1228) else Color.White
            } else palette.textPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SharedGameResultDialog(
    emoji: String,
    title: String,
    message: String,
    primaryLabel: String,
    secondaryLabel: String? = null,
    palette: GameThemePalette,
    onPrimary: () -> Unit,
    onSecondary: (() -> Unit)? = null
) {
    Dialog(onDismissRequest = {}) {
        val cardBg = if (palette.isDark) Color(0xFF1B264F) else Color(0xFFFFFAF5)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(cardBg)
                .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = emoji, fontSize = 44.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                fontSize = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
            ) {
                Text(
                    text = primaryLabel,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                )
            }
            if (secondaryLabel != null && onSecondary != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = secondaryLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}
