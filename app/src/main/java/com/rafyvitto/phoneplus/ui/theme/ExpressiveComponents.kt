package com.rafyvitto.phoneplus.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Material 3 Expressive 5-tier component sizing scale (XS-XL). */
enum class ExpressiveButtonSize(
    val containerHeight: Dp,
    val horizontalPadding: Dp,
    val iconSize: Dp,
    val pressedCorner: Dp,
) {
    XS(32.dp, 12.dp, 16.dp, 8.dp),
    S(40.dp, 16.dp, 18.dp, 10.dp),
    M(48.dp, 20.dp, 20.dp, 12.dp),
    L(56.dp, 24.dp, 22.dp, 14.dp),
    XL(64.dp, 32.dp, 26.dp, 16.dp),
}

enum class ExpressiveButtonVariant { FILLED, TONAL, OUTLINED, ELEVATED, DESTRUCTIVE }

/**
 * Shape-morphing M3 Expressive button (ported from MotoFoldCher): full pill at rest, morphs toward
 * a rounded square on press with a spring scale + haptic tick.
 */
@Composable
fun ExpressiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: ExpressiveButtonSize = ExpressiveButtonSize.M,
    variant: ExpressiveButtonVariant = ExpressiveButtonVariant.FILLED,
    horizontalPadding: Dp = size.horizontalPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val glass = LocalGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) size.pressedCorner else size.containerHeight / 2f,
        animationSpec = M3ExpressiveMotion.fastSpatial(),
        label = "ExpressiveButtonCorner",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = M3ExpressiveMotion.fastSpatial(),
        label = "ExpressiveButtonScale",
    )
    val cs = MaterialTheme.colorScheme
    // Frosted / Liquid Glass: enabled, non-outlined buttons are real blurred glass (backdrop blur +
    // bevel / lens rim) tinted with their accent, not just a translucent fill.
    val realGlass = glass.active && enabled && variant != ExpressiveButtonVariant.OUTLINED
    // On glass a filled button uses the container pair so its label stays readable over any backdrop.
    val filledGlass = realGlass && variant == ExpressiveButtonVariant.FILLED
    val targetBg = when (variant) {
        ExpressiveButtonVariant.FILLED -> if (filledGlass) cs.primaryContainer else cs.primary
        ExpressiveButtonVariant.TONAL -> cs.secondaryContainer
        ExpressiveButtonVariant.OUTLINED -> Color.Transparent
        ExpressiveButtonVariant.ELEVATED -> cs.surfaceContainerLow
        ExpressiveButtonVariant.DESTRUCTIVE -> cs.errorContainer
    }
    val targetFg = when (variant) {
        ExpressiveButtonVariant.FILLED -> if (filledGlass) cs.onPrimaryContainer else cs.onPrimary
        ExpressiveButtonVariant.TONAL -> cs.onSecondaryContainer
        ExpressiveButtonVariant.OUTLINED, ExpressiveButtonVariant.ELEVATED -> cs.primary
        ExpressiveButtonVariant.DESTRUCTIVE -> cs.onErrorContainer
    }
    val bg by animateColorAsState(
        when {
            !enabled -> cs.onSurface.copy(alpha = 0.12f)
            realGlass -> targetBg.copy(alpha = 1f)
            else -> glass.tint(targetBg, strong = variant == ExpressiveButtonVariant.FILLED)
        },
        M3ExpressiveMotion.fastEffects(),
        label = "ExpressiveButtonBg",
    )
    val fg by animateColorAsState(
        if (enabled) targetFg else cs.onSurface.copy(alpha = 0.38f),
        M3ExpressiveMotion.fastEffects(),
        label = "ExpressiveButtonFg",
    )
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        shape = shape,
        color = if (realGlass) Color.Transparent else bg,
        contentColor = fg,
        shadowElevation = if (variant == ExpressiveButtonVariant.ELEVATED && enabled && !realGlass) 3.dp else 0.dp,
        border = when {
            variant == ExpressiveButtonVariant.OUTLINED ->
                BorderStroke(1.dp, if (enabled) cs.outline else cs.onSurface.copy(alpha = 0.12f))
            realGlass -> null // the glass bevel / lens rim draws the edge
            glass.isAurora || glass.isRedCrimson -> glassBorder(glass, emphasized = variant == ExpressiveButtonVariant.FILLED)
            else -> glassBorder(glass)
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(size.containerHeight)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                if (realGlass) {
                    Modifier.glassSurface(
                        shape = shape,
                        color = bg,
                        tintAlpha = GlassMath.buttonTintAlpha(variant == ExpressiveButtonVariant.ELEVATED),
                        blurStrength = 0.65f,
                        refraction = 0.3f,
                        accent = variant != ExpressiveButtonVariant.ELEVATED,
                    )
                } else {
                    Modifier.clip(shape).glassSheen(glass)
                },
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

/** Icon + label convenience wrapper around [ExpressiveButton]. */
@Composable
fun ExpressiveIconLabelButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ExpressiveButtonVariant = ExpressiveButtonVariant.TONAL,
    size: ExpressiveButtonSize = ExpressiveButtonSize.M,
    enabled: Boolean = true,
) {
    ExpressiveButton(onClick = onClick, modifier = modifier, variant = variant, size = size, enabled = enabled) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(size.iconSize))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp),
            maxLines = 1,
        )
    }
}

data class ExpressiveButtonGroupItem<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * M3 Expressive connected button group (ported from MotoFoldCher): 2dp gaps, pill outer ends,
 * inner corners that morph on press and become full pills when selected.
 */
@Composable
fun <T> ExpressiveConnectedButtonGroup(
    items: List<ExpressiveButtonGroupItem<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
) {
    if (items.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    val glass = LocalGlass.current
    var pressedIndex by remember { mutableIntStateOf(-1) }
    BoxWithConstraints(modifier.fillMaxWidth().height(height)) {
    // Narrow containers (e.g. the list pane on an unfolded foldable): drop the icons first so
    // labels like "Contacts" never get cut off. The selected segment keeps its icon if it fits.
    val perItem = maxWidth / items.size
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(ExpressiveShapeMath.CONNECTED_GROUP_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val checked = item.value == selectedValue
            val pressed = pressedIndex == index
            val targetWeight = when {
                pressed -> 1.14f
                pressedIndex >= 0 -> 0.96f
                checked -> 1.06f
                else -> 1f
            }
            val animatedWeight by animateFloatAsState(targetWeight, M3ExpressiveMotion.fastSpatial(), label = "w$index")
            val corners = ExpressiveShapeMath.connectedButtonCorners(index, items.size, height.value, checked, pressed)
            val startCorner by animateDpAsState(corners.startDp.dp, M3ExpressiveMotion.fastSpatial(), label = "s$index")
            val endCorner by animateDpAsState(corners.endDp.dp, M3ExpressiveMotion.fastSpatial(), label = "e$index")
            // Glass designs: every segment is real blurred glass; the selected one gets a
            // primaryContainer tint on top (coloured glass) so its label stays readable.
            val bg by animateColorAsState(
                when {
                    glass.active && checked -> glass.tint(MaterialTheme.colorScheme.primaryContainer)
                    glass.active -> Color.Transparent
                    glass.isAurora && checked -> MaterialTheme.colorScheme.primaryContainer
                    glass.isAurora -> MaterialTheme.colorScheme.surfaceContainerLow
                    checked -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                M3ExpressiveMotion.fastEffects(),
                label = "bg$index",
            )
            val fg by animateColorAsState(
                when {
                    glass.active && checked -> MaterialTheme.colorScheme.onPrimaryContainer
                    glass.active -> MaterialTheme.colorScheme.onSurface
                    glass.isAurora && checked -> MaterialTheme.colorScheme.onPrimaryContainer
                    glass.isAurora -> MaterialTheme.colorScheme.onSurfaceVariant
                    checked -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                M3ExpressiveMotion.fastEffects(),
                label = "fg$index",
            )
            val shape = RoundedCornerShape(
                topStart = startCorner,
                bottomStart = startCorner,
                topEnd = endCorner,
                bottomEnd = endCorner,
            )
            val themedSegBorder = if (glass.isAurora || glass.isRedCrimson) glassBorder(glass, emphasized = checked) else null
            Box(
                modifier = Modifier
                    .weight(animatedWeight.coerceAtLeast(0.5f))
                    .fillMaxHeight()
                    .then(
                        if (glass.active) {
                            Modifier.glassSurface(shape, MaterialTheme.colorScheme.surfaceContainerHigh, tintAlpha = 0.26f, refraction = 0.35f)
                        } else {
                            Modifier.clip(shape)
                        },
                    )
                    .background(bg)
                    .then(if (themedSegBorder != null) Modifier.border(themedSegBorder, shape) else Modifier)
                    .semantics { selected = checked }
                    .pointerInput(item.value, index) {
                        detectTapGestures(
                            onPress = {
                                pressedIndex = index
                                val released = tryAwaitRelease()
                                pressedIndex = -1
                                if (released) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(item.value)
                                }
                            },
                        )
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (item.icon != null && (perItem >= 108.dp || (checked && perItem >= 92.dp))) {
                        Icon(item.icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (checked) FontWeight.Bold else FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    }
}

/** M3 Expressive switch (52x32 pill track, morphing thumb with embedded glyph). */
@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val thumbSize by animateDpAsState(
        targetValue = when {
            pressed -> 28.dp
            checked -> 24.dp
            else -> 16.dp
        },
        animationSpec = M3ExpressiveMotion.fastSpatial(),
        label = "thumbSize",
    )
    val thumbProgress by animateFloatAsState(if (checked) 1f else 0f, M3ExpressiveMotion.fastSpatial(), label = "thumbPos")
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val auroraChecked = glass.isAurora && checked
    val trackColor by animateColorAsState(if (checked) cs.primary else cs.surfaceContainerHighest, M3ExpressiveMotion.fastEffects(), label = "track")
    val borderColor by animateColorAsState(if (checked) Color.Transparent else cs.outline, M3ExpressiveMotion.fastEffects(), label = "border")
    val thumbColor by animateColorAsState(
        when {
            auroraChecked -> if (glass.dark) AuroraColors.Surface else Color.White
            checked -> cs.onPrimary
            else -> cs.outline
        },
        M3ExpressiveMotion.fastEffects(),
        label = "thumb",
    )
    val iconColor by animateColorAsState(
        when {
            auroraChecked -> if (glass.dark) AuroraColors.Cyan else AuroraColors.LightOrchid
            checked -> cs.primary
            else -> cs.surfaceContainerHighest
        },
        M3ExpressiveMotion.fastEffects(),
        label = "icon",
    )

    val density = LocalDensity.current
    val trackWidth = 52.dp
    val trackWidthPx = with(density) { trackWidth.toPx() }
    val thumbSizePx = with(density) { thumbSize.toPx() }
    val minCenterPx = with(density) { 16.dp.toPx() }
    val centerPx = minCenterPx + (trackWidthPx - 2 * minCenterPx) * thumbProgress
    val offsetXPx = (centerPx - thumbSizePx / 2f).roundToInt()

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .pointerInput(enabled, checked) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        val ok = tryAwaitRelease()
                        pressed = false
                        if (ok) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckedChange(!checked)
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = if (auroraChecked) Color.Transparent else trackColor,
            border = if (checked) null else BorderStroke(2.dp, borderColor),
            modifier = Modifier
                .size(width = trackWidth, height = 32.dp)
                .then(
                    if (auroraChecked) {
                        Modifier.clip(CircleShape).background(auroraAccentBrush(dark = glass.dark))
                    } else {
                        Modifier
                    },
                ),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(offsetXPx, 0) }
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(thumbColor),
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Icon(Icons.Default.Check, null, tint = iconColor, modifier = Modifier.size(16.dp))
                    } else if (pressed) {
                        Icon(Icons.Default.Close, null, tint = iconColor, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

/**
 * Android 16 / M3 Expressive segmented row: stacked rows use 24dp outer corners, 6dp inner corners
 * and 2dp gaps. Selected rows morph to full 24dp pills; pressed rows squish to 14dp.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpressiveSegmentedRow(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val corners = ExpressiveShapeMath.settingsRowCorners(index, count, selected)
    val topCorner by animateDpAsState(if (pressed) 14.dp else corners.topDp.dp, M3ExpressiveMotion.fastSpatial(), label = "top$index")
    val bottomCorner by animateDpAsState(if (pressed) 14.dp else corners.bottomDp.dp, M3ExpressiveMotion.fastSpatial(), label = "bot$index")
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    // Accent rows (selected, or an opaque accent container like primaryContainer — surface tokens
    // are already see-through on glass) become real blurred, accent-tinted glass.
    val accentGlass = glass.active && (selected || containerColor.alpha >= 0.99f)
    val bg by animateColorAsState(
        when {
            accentGlass -> (if (selected) cs.secondaryContainer else containerColor).copy(alpha = 1f)
            else -> glass.tint(if (selected) cs.secondaryContainer else containerColor)
        },
        M3ExpressiveMotion.fastEffects(),
        label = "bg$index",
    )
    val fg by animateColorAsState(if (selected) cs.onSecondaryContainer else cs.onSurface, M3ExpressiveMotion.fastEffects(), label = "fg$index")
    val shape = RoundedCornerShape(topStart = topCorner, topEnd = topCorner, bottomStart = bottomCorner, bottomEnd = bottomCorner)
    Surface(
        shape = shape,
        color = if (accentGlass) Color.Transparent else bg,
        contentColor = fg,
        // Frosted / Liquid Glass / Aurora: hairline or orchid-cyan rim + soft sheen behind fill.
        border = if (accentGlass) null else glassBorder(glass, emphasized = selected),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (accentGlass) {
                    Modifier.glassSurface(
                        shape = shape,
                        color = bg,
                        tintAlpha = GlassMath.buttonTintAlpha(neutral = false),
                        blurStrength = 0.7f,
                        refraction = 0.35f,
                        accent = true,
                    )
                } else {
                    Modifier.clip(shape).glassSheen(glass)
                },
            )
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick?.invoke()
                        },
                        onLongClick = onLongClick?.let {
                            {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                it()
                            }
                        },
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Row(modifier = Modifier.padding(contentPadding), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** Container for stacked [ExpressiveSegmentedRow]s separated by 2dp M3E gaps. */
@Composable
fun ExpressiveSegmentedColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ExpressiveShapeMath.SETTINGS_CARD_GAP_DP.dp),
        content = content,
    )
}

/** M3 Expressive floating toolbar (64dp pill, level-3 elevation, standard or vibrant roles). */
@Composable
fun ExpressiveFloatingToolbar(
    modifier: Modifier = Modifier,
    vibrant: Boolean = true,
    height: Dp = 64.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (vibrant) cs.primaryContainer else cs.surfaceContainer,
        contentColor = if (vibrant) cs.onPrimaryContainer else cs.onSurfaceVariant,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        modifier = modifier.height(height),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

/** Action button for [ExpressiveFloatingToolbar] with morphing pill selection + press bounce. */
@Composable
fun ExpressiveToolbarActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    vibrantToolbar: Boolean = true,
    showLabel: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, M3ExpressiveMotion.fastSpatial(), label = "tbScale")
    val cs = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        when {
            selected && vibrantToolbar -> cs.surfaceContainer
            selected -> cs.secondaryContainer
            pressed -> LocalContentColor.current.copy(alpha = 0.12f)
            else -> Color.Transparent
        },
        M3ExpressiveMotion.fastEffects(),
        label = "tbBg",
    )
    val fg by animateColorAsState(
        when {
            selected && vibrantToolbar -> cs.onSurface
            selected -> cs.onSecondaryContainer
            else -> LocalContentColor.current
        },
        M3ExpressiveMotion.fastEffects(),
        label = "tbFg",
    )
    val corner by animateDpAsState(if (pressed) 14.dp else 24.dp, M3ExpressiveMotion.fastSpatial(), label = "tbCorner")
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = if (showLabel) 14.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
                if (showLabel) {
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

/** Contrasting geometric hero badge using genuine RoundedPolygon M3 Expressive shapes. */
@Composable
fun ExpressiveHeroBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    shape: Shape = M3ExpressivePolygons.Cookie9Sided,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    val resolvedShape = resolveBadgeShape(LocalGlass.current, shape)
    Box(
        modifier = modifier
            .size(size)
            .clip(resolvedShape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(iconSize))
    }
}

/** Official M3 1.5 Expressive morphing-polygon loading indicator. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLoadingIndicator(modifier: Modifier = Modifier, size: Dp = 48.dp) {
    ContainedLoadingIndicator(
        modifier = modifier.size(size),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )
}
