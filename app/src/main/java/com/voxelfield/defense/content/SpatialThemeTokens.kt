package com.voxelfield.defense.content

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voxelfield.defense.game.MotionCadence
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.graphics.SpatialHoverStyle
import com.pico.spatial.ui.platform.Material
import com.pico.spatial.ui.platform.MaterialHighlight

/** Shared cubic motion curves calibrated to ArenaOpening's tactile rhythm. */
object SpatialCurves {
    val EaseOut = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val EaseInOut = CubicBezierEasing(0.65f, 0.0f, 0.35f, 1.0f)
}

/**
 * Pure PICO SpatialUI design tokens — frosted optical glass, specular rim highlights,
 * warm brushed-brass & holographic cyan accents, zero Material3 dependencies.
 */
object SpatialPalette {
    val GlassTop = Color(0xE2122129)
    val GlassBottom = Color(0xF00A141A)
    val GlassDarkTop = Color(0xEC0F1D25)
    val GlassDarkBottom = Color(0xF6081218)
    val GlassSubtle = Color(0x20FFFFFF)
    val GlassChip = Color(0x16FFFFFF)
    val BorderSoft = Color(0x52FFFFFF)
    val BorderHighlight = Color(0xCC7FF2E2)

    val BrassGold = Color(0xFFE8A555)
    val BrightGold = Color(0xFFFFD059)
    val HoloCyan = Color(0xFF7FF2E2)
    val MidCyan = Color(0xFF5AE3DB)
    val ArcViolet = Color(0xFFB589FF)
    val EmberOrange = Color(0xFFFF7A3D)
    val AlertRed = Color(0xFFFF5C4D)
    val MintPositive = Color(0xFF5CE8A7)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xD2D8EDF0)
    val TextMuted = Color(0x99B6D0D6)
    val InkDark = Color(0xFF101B20)
}

@Composable
fun SpatialGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color = SpatialPalette.BorderSoft,
    borderWidth: Dp = 1.4.dp,
    dark: Boolean = true,
    material: Material = Material.Thick,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val animBorderColor by animateColorAsState(
        targetValue = borderColor,
        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
        label = "glassBorderCol",
    )
    val animBorderW by animateDpAsState(
        targetValue = borderWidth,
        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
        label = "glassBorderW",
    )
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (dark) {
        Brush.verticalGradient(listOf(SpatialPalette.GlassDarkTop, SpatialPalette.GlassDarkBottom))
    } else {
        Brush.verticalGradient(listOf(SpatialPalette.GlassTop, SpatialPalette.GlassBottom))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .backgroundMaterial(true, material, MaterialHighlight.Automatic)
            .background(bgBrush, shape)
            .border(animBorderW, animBorderColor, shape)
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Native PICO SpatialOS eye-tracking hover highlight + tactile spring click-rebound modifier.
 * Apply to any interactive card, pill, or custom surface for crisp gaze feedback and bounce-back!
 */
fun Modifier.spatialInteractive(
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(14.dp),
    pressScale: Float = 0.94f,
    hoverStyle: SpatialHoverStyle = SpatialHoverStyle.Highlight,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressScale else 1.0f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = 560f),
        label = "spatialTapRebound",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(shape)
        .spatialHoverEffect(style = hoverStyle, enabled = enabled)
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun SpatialPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bgColor: Color = SpatialPalette.GlassSubtle,
    borderColor: Color = Color(0x38FFFFFF),
    textColor: Color = SpatialPalette.TextPrimary,
    fontSizeSp: Float = 13f,
    bold: Boolean = true,
    enabled: Boolean = true,
    selected: Boolean = false,
    cornerRadius: Dp = 14.dp,
    horizontalPadding: Dp = 10.dp,
    verticalPadding: Dp = 6.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.92f
            selected -> 1.02f
            else -> 1.0f
        },
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 580f),
        label = "pillScale",
    )
    val animBg by animateColorAsState(
        targetValue = if (enabled) bgColor else Color(0x14FFFFFF),
        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
        label = "pillBg",
    )
    val animBorder by animateColorAsState(
        targetValue = if (enabled) borderColor else Color(0x1EFFFFFF),
        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
        label = "pillBorder",
    )
    val animText by animateColorAsState(
        targetValue = if (enabled) textColor else Color(0x66FFFFFF),
        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
        label = "pillText",
    )
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .spatialHoverEffect(style = SpatialHoverStyle.Highlight, enabled = enabled)
            .background(animBg, shape)
            .border(1.dp, animBorder, shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = animText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontSize = fontSizeSp.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            ),
        )
    }
}

@Composable
fun SpatialProgressBar(
    progress: Float,
    fillColor: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = Color(0x28FFFFFF),
    height: Dp = 6.dp,
) {
    val animProg by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut),
        label = "progFill",
    )
    val animColor by animateColorAsState(
        targetValue = fillColor,
        animationSpec = tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut),
        label = "progColor",
    )
    val shape = RoundedCornerShape(height / 2)
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(trackColor, shape),
    ) {
        if (animProg > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animProg.coerceAtLeast(0.03f))
                    .clip(shape)
                    .background(animColor, shape),
            )
        }
    }
}

@Composable
fun BreakpointPipsBar(
    level: Int,
    tuningRelicLv: Int = 0,
    accentColor: Color = SpatialPalette.BrightGold,
    modifier: Modifier = Modifier,
) {
    val bp = com.voxelfield.defense.game.GameCatalog.breakpointProgress(level, tuningRelicLv)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (i in 0 until bp.stepsTotal) {
            val lit = i < bp.stepsFilled
            val isTip = i == bp.stepsFilled && bp.nearBreakthrough
            val pipCol by animateColorAsState(
                targetValue = when {
                    lit -> accentColor
                    isTip -> SpatialPalette.BrightGold.copy(alpha = 0.72f)
                    else -> Color(0x2AFFFFFF)
                },
                animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                label = "bpPip_$i",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (bp.nearBreakthrough) 4.dp else 3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(pipCol),
            )
        }
        if (bp.currentMult > 1.01f || bp.nearBreakthrough) {
            SpatialText(
                text = if (bp.nearBreakthrough) "→Lv.${bp.nextThreshold}" else String.format("×%.1f", bp.currentMult),
                sizeSp = 9f,
                color = if (bp.nearBreakthrough) SpatialPalette.BrightGold else accentColor,
                bold = true,
            )
        }
    }
}

/** Smooth pulsing 0..1 spotlight value for highlighting active tutorial targets. */
@Composable
fun rememberTutorialPulse(): Float {
    val transition = rememberInfiniteTransition(label = "tutPulse")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(820, easing = SpatialCurves.EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "tutPulseVal",
    )
    return value
}

@Composable
fun SpatialText(
    text: String,
    sizeSp: Float,
    color: Color = SpatialPalette.TextPrimary,
    bold: Boolean = false,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
        style = TextStyle(
            fontSize = sizeSp.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            lineHeight = (sizeSp * 1.28f).sp,
        ),
    )
}
