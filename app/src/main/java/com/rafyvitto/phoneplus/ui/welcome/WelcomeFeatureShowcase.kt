package com.rafyvitto.phoneplus.ui.welcome

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.DevicesFold
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiCalling3
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafyvitto.phoneplus.ui.theme.AuroraColors
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class WelcomeShowcaseFeatureId {
    DESIGN_SYSTEMS,
    INCOMING_CALLS,
    SPAM_AND_RECORDING,
    ADAPTIVE_FOLDABLE,
    M3_EXPRESSIVE_MOTION,
}

@Immutable
internal data class WelcomeShowcaseFeature(
    val id: WelcomeShowcaseFeatureId,
    val chipLabel: String,
    val eyebrow: String,
    val title: String,
    val description: String,
    val badgeIcon: ImageVector,
    val badgeShape: Shape,
    val highlights: List<String>,
)

internal object WelcomeFeatureShowcaseCatalog {
    fun buildFeatures(): List<WelcomeShowcaseFeature> = listOf(
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.DESIGN_SYSTEMS,
            chipLabel = "Themes & Glass",
            eyebrow = "FIVE DESIGN SYSTEMS",
            title = "Red Crimson, Aurora & Glass",
            description = "Pitch obsidian Red Crimson with electric crimson rims, velvet plum Aurora Expressive, AGSL Liquid Glass, and M3 Frosted acrylic.",
            badgeIcon = Icons.Filled.AutoAwesome,
            badgeShape = M3ExpressivePolygons.Cookie9Sided,
            highlights = listOf("Red Crimson", "Aurora Expressive", "Liquid Glass"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.INCOMING_CALLS,
            chipLabel = "Incoming Calls",
            eyebrow = "FULL-SCREEN & POP-UP",
            title = "HD Caller Photo & Glass Pop-up",
            description = "Full-bleed high-resolution caller photos on your home and lock screen, plus a compact glass pop-up while inside other apps.",
            badgeIcon = Icons.Filled.Fullscreen,
            badgeShape = M3ExpressivePolygons.Cookie12Sided,
            highlights = listOf("HD Caller Backdrop", "Balanced Controls", "Smart Home Detection"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.SPAM_AND_RECORDING,
            chipLabel = "Protection",
            eyebrow = "SCREENING & RECORDING",
            title = "Spam Screening & Call Recording",
            description = "Silence unknown or spoofed callers, block number prefixes, and record calls via Shizuku with live Wi-Fi & HD badges.",
            badgeIcon = Icons.Filled.Shield,
            badgeShape = M3ExpressivePolygons.Clover4Leaf,
            highlights = listOf("Caller Screening", "Shizuku Recording", "HD / Wi-Fi Badges"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.ADAPTIVE_FOLDABLE,
            chipLabel = "Foldables",
            eyebrow = "ADAPTIVE & COVER SCREEN",
            title = "Dual-Pane, Tabletop & Flip Cover",
            description = "Unfold into hinge-aware two-pane contacts, fold half-open for tabletop calls, or answer directly from the Galaxy Z Flip outer cover screen.",
            badgeIcon = Icons.Filled.DevicesFold,
            badgeShape = M3ExpressivePolygons.Sunny,
            highlights = listOf("Flip Cover Calls", "Hinge-Aware Split", "Tabletop Mode"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.M3_EXPRESSIVE_MOTION,
            chipLabel = "M3 Expressive",
            eyebrow = "MATERIAL 3 1.5.0",
            title = "Expressive Controls & Physics",
            description = "Canonical 6-spring Spatial & Effects motion, RoundedPolygon avatars, morphing switches, and connected button groups.",
            badgeIcon = Icons.Filled.AutoAwesome,
            badgeShape = M3ExpressivePolygons.SoftBurst,
            highlights = listOf("6-Spring Physics", "Polygon Avatars", "Connected Buttons"),
        ),
    )
}

@Composable
private fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Studio-grade interactive feature showcase card (modernized to match LauncherMaterialPlus commit
 * `7b34516`): crisp Foldate pill tabs, deep obsidian studio render stages with realistic mini-device
 * diagrams, and clean caption & highlight pills.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WelcomeFeatureShowcaseCard(
    modifier: Modifier = Modifier,
    isLargeScreen: Boolean = false,
) {
    val features = remember { WelcomeFeatureShowcaseCatalog.buildFeatures() }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { features.size })
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    var autoPlay by remember(reducedMotion) { mutableStateOf(!reducedMotion) }

    val masterPhase = if (reducedMotion) {
        0.24f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "WelcomeStudioClock")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 10800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "WelcomeStudioPhase",
        ).value
    }

    val spatialSlowSpec = if (reducedMotion) snap<Float>() else MaterialTheme.motionScheme.slowSpatialSpec()
    val spatialDefaultSpec = if (reducedMotion) snap<Float>() else MaterialTheme.motionScheme.defaultSpatialSpec()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val contentFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    LaunchedEffect(reducedMotion, autoPlay, pagerState.currentPage, pagerState.isScrollInProgress, features.size) {
        if (reducedMotion || !autoPlay || pagerState.isScrollInProgress) return@LaunchedEffect
        delay(5600L)
        if (!pagerState.isScrollInProgress && autoPlay) {
            val next = (pagerState.currentPage + 1) % features.size
            pagerState.animateScrollToPage(next, animationSpec = spatialSlowSpec)
        }
    }

    val cs = MaterialTheme.colorScheme
    val activeFeature = features[pagerState.currentPage]

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.42f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: Foldate-style crisp pill tabs + pause/play toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    features.forEachIndexed { idx, feature ->
                        val isSelected = pagerState.currentPage == idx
                        val pillBg by animateColorAsState(
                            targetValue = if (isSelected) cs.primary else cs.surfaceContainerHigh,
                            animationSpec = effectsSpec,
                            label = "StudioPillBg_$idx",
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (isSelected) cs.onPrimary else cs.onSurfaceVariant,
                            animationSpec = effectsSpec,
                            label = "StudioPillFg_$idx",
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { selected = isSelected }
                                .clickable(
                                    role = Role.Tab,
                                    onClick = {
                                        autoPlay = false
                                        scope.launch {
                                            pagerState.animateScrollToPage(
                                                idx,
                                                animationSpec = spatialDefaultSpec,
                                            )
                                        }
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = pillBg,
                                contentColor = pillFg,
                            ) {
                                Text(
                                    text = feature.chipLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { if (!reducedMotion) autoPlay = !autoPlay },
                    enabled = !reducedMotion,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(cs.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (autoPlay && !reducedMotion) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (autoPlay && !reducedMotion) "Pause showcase" else "Play showcase",
                            tint = if (!reducedMotion) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Studio-Grade Animated Render Stage (Foldate-inspired dark obsidian canvas)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isLargeScreen) 276.dp else 244.dp)
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("Previous feature") {
                                autoPlay = false
                                val prev = (pagerState.currentPage - 1 + features.size) % features.size
                                scope.launch { pagerState.animateScrollToPage(prev, animationSpec = spatialDefaultSpec) }
                                true
                            },
                            CustomAccessibilityAction("Next feature") {
                                autoPlay = false
                                val next = (pagerState.currentPage + 1) % features.size
                                scope.launch { pagerState.animateScrollToPage(next, animationSpec = spatialDefaultSpec) }
                                true
                            },
                        )
                    },
                pageSpacing = 12.dp,
            ) { page ->
                val feature = features[page]
                StudioStageFrame(accentPrimary = cs.primary, accentTertiary = cs.tertiary) {
                    ShowcaseVisualStage(
                        featureId = feature.id,
                        masterPhase = masterPhase,
                    )
                }
            }

            // Clean Feature Caption + Highlight Pills
            AnimatedContent(
                targetState = activeFeature,
                transitionSpec = { fadeIn(contentFadeSpec) togetherWith fadeOut(contentFadeSpec) },
                label = "WelcomeStudioCaption",
            ) { feature ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveHeroBadge(
                            icon = feature.badgeIcon,
                            size = 44.dp,
                            iconSize = 21.dp,
                            shape = feature.badgeShape,
                            containerColor = cs.primary.copy(alpha = 0.16f),
                            contentColor = cs.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = feature.eyebrow,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = cs.primary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            )
                            Text(
                                text = feature.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Text(
                        text = feature.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        lineHeight = 19.sp,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        feature.highlights.forEach { tag ->
                            Surface(
                                shape = CircleShape,
                                color = cs.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Pill Page Dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Feature ${pagerState.currentPage + 1} of ${features.size}: ${activeFeature.title}"
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(features.size) { idx ->
                    ExpressivePageDot(
                        selected = pagerState.currentPage == idx,
                        activeColor = cs.primary,
                        inactiveColor = cs.outlineVariant.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressivePageDot(
    selected: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    activeWidthDp: Dp = 22.dp,
    inactiveWidthDp: Dp = 7.dp,
    dotHeightDp: Dp = 7.dp,
) {
    val width by animateDpAsState(
        targetValue = if (selected) activeWidthDp else inactiveWidthDp,
        animationSpec = M3ExpressiveMotion.fastSpatial(),
        label = "PageDotWidth",
    )
    val color by animateColorAsState(
        targetValue = if (selected) activeColor else inactiveColor,
        animationSpec = M3ExpressiveMotion.fastEffects(),
        label = "PageDotColor",
    )
    Box(
        modifier = Modifier
            .padding(horizontal = 3.dp)
            .size(width = width, height = dotHeightDp)
            .clip(CircleShape)
            .background(color),
    )
}

/**
 * Deep obsidian studio backdrop modeled on Foldate & LauncherMaterialPlus showcase cards,
 * softly bloomed with the active theme's primary/tertiary accents so mini-device renders pop.
 */
@Composable
private fun StudioStageFrame(
    accentPrimary: Color,
    accentTertiary: Color,
    content: @Composable BoxScope.() -> Unit,
) {
    val stageShape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(stageShape)
            .background(Color(0xFF0A0B14))
            .background(
                Brush.radialGradient(
                    colors = listOf(accentPrimary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(120f, 80f),
                    radius = 420f,
                ),
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(accentTertiary.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(640f, 440f),
                    radius = 440f,
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.10f), stageShape),
        content = content,
    )
}

@Composable
private fun ShowcaseVisualStage(
    featureId: WelcomeShowcaseFeatureId,
    masterPhase: Float,
) {
    val fastPhase = (masterPhase * 3f) % 1f
    when (featureId) {
        WelcomeShowcaseFeatureId.DESIGN_SYSTEMS -> DesignSystemsStudioRender(masterPhase)
        WelcomeShowcaseFeatureId.INCOMING_CALLS -> IncomingCallsStudioRender(fastPhase)
        WelcomeShowcaseFeatureId.SPAM_AND_RECORDING -> ProtectionStudioRender(fastPhase)
        WelcomeShowcaseFeatureId.ADAPTIVE_FOLDABLE -> FoldableStudioRender(masterPhase)
        WelcomeShowcaseFeatureId.M3_EXPRESSIVE_MOTION -> ExpressiveControlsStudioRender(fastPhase)
    }
}

private fun pingPong(phase: Float): Float = (0.5f - 0.5f * cos(phase * 2f * PI.toFloat()))

// ================================================================================================
// Shared Studio Mini-Device Canvas Helpers
// ================================================================================================

private data class StyleVisualSpec(
    val tint: Color,
    val alpha: Float,
    val rim: Brush,
    val primary: Color,
    val secondary: Color,
)

private fun DrawScope.drawStudioBezel(
    rect: Rect,
    cornerRadius: Float,
    accent: Color,
) {
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.06f), accent.copy(alpha = 0.28f)),
            start = rect.topLeft,
            end = rect.bottomRight,
        ),
        topLeft = Offset(rect.left - 2.5f, rect.top - 2.5f),
        size = Size(rect.width + 5f, rect.height + 5f),
        cornerRadius = CornerRadius(cornerRadius + 2.5f, cornerRadius + 2.5f),
    )
}

private fun DrawScope.drawMiniGlassSurface(
    rect: Rect,
    fill: Color,
    rimBrush: Brush?,
    cornerRadius: Float,
) {
    val cr = CornerRadius(cornerRadius, cornerRadius)
    drawRoundRect(color = fill, topLeft = rect.topLeft, size = rect.size, cornerRadius = cr)
    if (rimBrush != null) {
        drawRoundRect(
            brush = rimBrush,
            topLeft = rect.topLeft,
            size = rect.size,
            cornerRadius = cr,
            style = Stroke(width = 1.6f),
        )
    }
}

@Composable
private fun StudioModePills(
    labels: List<String>,
    activeIdx: Int,
    activeColors: List<Color>,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { idx, label ->
            val active = idx == activeIdx
            val activeTint = activeColors.getOrElse(idx) { AuroraColors.Orchid }
            Surface(
                shape = CircleShape,
                color = if (active) activeTint.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.06f),
                border = if (active) BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)) else null,
            ) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) Color.White else Color.White.copy(alpha = 0.55f),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

// ================================================================================================
// Stage 1: Aurora Expressive / Liquid Glass / M3 Frosted Studio Mini-Dialer
// ================================================================================================

@Composable
private fun DesignSystemsStudioRender(masterPhase: Float) {
    val styleLabels = listOf("Red Crimson", "Aurora", "Liquid Glass", "Frosted")
    val activeIdx = ((masterPhase * 4f).toInt()).coerceIn(0, 3)
    val localT = (masterPhase * 4f) % 1f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StudioModePills(
            labels = styleLabels,
            activeIdx = activeIdx,
            activeColors = listOf(RedCrimsonColors.Crimson, AuroraColors.Orchid, Color.White, AuroraColors.Cyan),
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 10.dp),
        ) {
            val w = size.width
            val h = size.height
            val sweepX = pingPong(localT) * w

            val spec = when (activeIdx) {
                0 -> StyleVisualSpec(
                    tint = RedCrimsonColors.CardDark,
                    alpha = 0.94f,
                    rim = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.24f), RedCrimsonColors.Crimson.copy(alpha = 0.78f), Color.White.copy(alpha = 0.22f)),
                        start = Offset(sweepX * 0.25f, 0f),
                        end = Offset(w, h),
                    ),
                    primary = RedCrimsonColors.Crimson,
                    secondary = RedCrimsonColors.HotRose,
                )
                1 -> StyleVisualSpec(
                    tint = Color(0xFF231A3E),
                    alpha = 0.90f,
                    rim = Brush.linearGradient(
                        listOf(AuroraColors.Orchid, AuroraColors.Iris, AuroraColors.Cyan),
                        start = Offset(sweepX * 0.25f, 0f),
                        end = Offset(w, h),
                    ),
                    primary = AuroraColors.Orchid,
                    secondary = AuroraColors.Cyan,
                )
                2 -> StyleVisualSpec(
                    tint = Color.White,
                    alpha = 0.16f,
                    rim = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.92f), Color.White.copy(alpha = 0.20f), AuroraColors.Cyan.copy(alpha = 0.75f)),
                        start = Offset(sweepX * 0.6f, 0f),
                        end = Offset(sweepX * 0.6f + w * 0.45f, h),
                    ),
                    primary = Color(0xFF9CEBFF),
                    secondary = Color(0xFFE0C3FF),
                )
                else -> StyleVisualSpec(
                    tint = Color(0xFF2B2F40),
                    alpha = 0.76f,
                    rim = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.10f)),
                    ),
                    primary = Color(0xFFAFB8FF),
                    secondary = Color(0xFF72D8EB),
                )
            }

            // Realistic mini-phone dialer centered in studio frame
            val devH = h * 0.94f
            val devW = (devH * 1.44f).coerceAtMost(w * 0.88f)
            val rect = Rect(
                left = (w - devW) * 0.5f,
                top = (h - devH) * 0.5f,
                right = (w + devW) * 0.5f,
                bottom = (h + devH) * 0.5f,
            )
            val cr = rect.height * 0.10f
            drawStudioBezel(rect, cr, spec.secondary)

            val screenPath = Path().apply {
                addRoundRect(RoundRect(rect, CornerRadius(cr, cr)))
            }
            clipPath(screenPath) {
                // Dark ambient phone canvas
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF20133D), Color(0xFF121024), Color(0xFF0D2138)),
                        start = rect.topLeft,
                        end = rect.bottomRight,
                    ),
                    topLeft = rect.topLeft,
                    size = rect.size,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(spec.primary.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(rect.left + rect.width * 0.78f, rect.top + rect.height * 0.24f),
                        radius = rect.width * 0.45f,
                    ),
                    radius = rect.width * 0.45f,
                    center = Offset(rect.left + rect.width * 0.78f, rect.top + rect.height * 0.24f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(spec.secondary.copy(alpha = 0.26f), Color.Transparent),
                        center = Offset(rect.left + rect.width * 0.20f, rect.top + rect.height * 0.76f),
                        radius = rect.width * 0.42f,
                    ),
                    radius = rect.width * 0.42f,
                    center = Offset(rect.left + rect.width * 0.20f, rect.top + rect.height * 0.76f),
                )

                val padX = rect.width * 0.065f
                // Top search bar pill
                val searchRect = Rect(
                    left = rect.left + padX,
                    top = rect.top + rect.height * 0.10f,
                    right = rect.right - padX,
                    bottom = rect.top + rect.height * 0.25f,
                )
                drawMiniGlassSurface(searchRect, spec.tint.copy(alpha = spec.alpha), spec.rim, searchRect.height * 0.5f)
                drawCircle(
                    color = spec.primary,
                    radius = searchRect.height * 0.25f,
                    center = Offset(searchRect.left + searchRect.height * 0.55f, searchRect.center.y),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(searchRect.left + searchRect.height * 1.05f, searchRect.center.y - 3f),
                    size = Size(searchRect.width * 0.36f, 6f),
                    cornerRadius = CornerRadius(3f, 3f),
                )

                // Recent call rows (left column) + Dialpad preview card (right column)
                val midX = rect.left + rect.width * 0.52f
                val rowColors = listOf(Color(0xFFD29AF7), Color(0xFF5ED0FC), Color(0xFF4ADE80))
                val rowStartY = rect.top + rect.height * 0.31f
                val rowH = rect.height * 0.135f
                for (i in 0 until 3) {
                    val ry = rowStartY + i * (rowH + rect.height * 0.035f)
                    val rowRect = Rect(rect.left + padX, ry, midX - padX * 0.35f, ry + rowH)
                    drawMiniGlassSurface(rowRect, spec.tint.copy(alpha = spec.alpha * 0.92f), spec.rim, rowH * 0.42f)
                    drawCircle(
                        color = rowColors[i],
                        radius = rowH * 0.32f,
                        center = Offset(rowRect.left + rowH * 0.50f, rowRect.center.y),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset(rowRect.left + rowH * 0.98f, rowRect.top + rowH * 0.26f),
                        size = Size(rowRect.width * 0.42f, rowH * 0.20f),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.40f),
                        topLeft = Offset(rowRect.left + rowH * 0.98f, rowRect.top + rowH * 0.58f),
                        size = Size(rowRect.width * 0.28f, rowH * 0.15f),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                }

                // Right column: Frosted mini dialpad preview
                val padRect = Rect(
                    left = midX + padX * 0.25f,
                    top = rowStartY,
                    right = rect.right - padX,
                    bottom = rowStartY + rowH * 3f + rect.height * 0.07f,
                )
                drawMiniGlassSurface(padRect, spec.tint.copy(alpha = spec.alpha), spec.rim, rect.height * 0.08f)
                val cols = 3
                val rows = 3
                val cellW = (padRect.width - 16f) / cols
                val cellH = (padRect.height - 16f) / rows
                val keyR = minOf(cellW, cellH) * 0.32f
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val cx = padRect.left + 8f + cellW * (c + 0.5f)
                        val cy = padRect.top + 8f + cellH * (r + 0.5f)
                        drawCircle(
                            color = Color.White.copy(alpha = if (r == 1 && c == 1) 0.26f else 0.12f),
                            radius = keyR,
                            center = Offset(cx, cy),
                        )
                    }
                }

                // Bottom floating One UI / Glass navigation pill
                val pillW = rect.width * 0.54f
                val pillH = rect.height * 0.135f
                val pillRect = Rect(
                    left = rect.center.x - pillW * 0.5f,
                    top = rect.bottom - pillH - rect.height * 0.055f,
                    right = rect.center.x + pillW * 0.5f,
                    bottom = rect.bottom - rect.height * 0.055f,
                )
                drawMiniGlassSurface(pillRect, spec.tint.copy(alpha = spec.alpha), spec.rim, pillH * 0.5f)
                // Active indicator pill inside nav bar
                val activeTabIdx = ((localT * 3f).toInt()).coerceIn(0, 2)
                val tabW = pillRect.width / 3f
                drawRoundRect(
                    color = spec.primary.copy(alpha = 0.36f),
                    topLeft = Offset(pillRect.left + tabW * activeTabIdx + 4f, pillRect.top + 3f),
                    size = Size(tabW - 8f, pillH - 6f),
                    cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f),
                )
                for (t in 0 until 3) {
                    drawCircle(
                        color = if (t == activeTabIdx) Color.White else Color.White.copy(alpha = 0.45f),
                        radius = pillH * 0.20f,
                        center = Offset(pillRect.left + tabW * (t + 0.5f), pillRect.center.y),
                    )
                }

                // Liquid Glass diagonal specular reflection sweep
                if (activeIdx == 2) {
                    val bandX = rect.left + (rect.width + rect.height) * localT - rect.height * 0.5f
                    drawLine(
                        brush = Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                            start = Offset(bandX - 40f, rect.top),
                            end = Offset(bandX + 40f, rect.bottom),
                        ),
                        start = Offset(bandX, rect.top - 20f),
                        end = Offset(bandX - rect.height * 0.45f, rect.bottom + 20f),
                        strokeWidth = rect.width * 0.16f,
                    )
                }
            }
        }
    }
}

// ================================================================================================
// Stage 2: Full-Screen HD Incoming Call + Compact Glass Pop-up
// ================================================================================================

@Composable
private fun IncomingCallsStudioRender(phase: Float) {
    val showPopup = phase >= 0.52f
    val pulse = pingPong(phase * 2f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StudioModePills(
            labels = listOf("Full-Screen HD", "In-App Glass Pop-up"),
            activeIdx = if (showPopup) 1 else 0,
            activeColors = listOf(AuroraColors.Orchid, AuroraColors.Cyan),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (!showPopup) {
                // Full-screen incoming call mini-phone card with evenly sized Answer / Message / Decline
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF19142B),
                    border = BorderStroke(1.2.dp, AuroraColors.Orchid.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth(0.90f)
                        .fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        AuroraColors.Orchid.copy(alpha = 0.24f),
                                        Color(0xFF141126),
                                        Color(0xFF0E1B2B),
                                    ),
                                ),
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(M3ExpressivePolygons.Cookie9Sided)
                                        .background(
                                            Brush.linearGradient(listOf(AuroraColors.Orchid, AuroraColors.Cyan)),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("EV", color = Color(0xFF150E24), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                }
                                Column {
                                    Text(
                                        text = "Elena Vance",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Incoming · HD Voice · Mobile",
                                        color = Color.White.copy(alpha = 0.68f),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }

                            // Evenly sized Answer, Message, and Decline pill controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StudioCallActionChip(
                                    icon = Icons.Filled.Call,
                                    label = "Answer",
                                    color = CallColors.Answer.copy(alpha = 0.85f + 0.15f * pulse),
                                    modifier = Modifier.weight(1f),
                                )
                                StudioCallActionChip(
                                    icon = Icons.AutoMirrored.Filled.Message,
                                    label = "Message",
                                    color = CallColors.Message,
                                    modifier = Modifier.weight(1f),
                                )
                                StudioCallActionChip(
                                    icon = Icons.Filled.CallEnd,
                                    label = "Decline",
                                    color = CallColors.HangUp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            } else {
                // Compact floating Glass incoming-call pop-up hovering over a dimmed background app
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF131522))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                        .padding(12.dp),
                ) {
                    // Dimmed background app lines
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.55f)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f)),
                        )
                        Box(
                            Modifier
                                .fillMaxWidth(0.82f)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.07f)),
                        )
                        Box(
                            Modifier
                                .fillMaxWidth(0.68f)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.07f)),
                        )
                    }

                    // Floating Frosted Glass heads-up banner
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF232944).copy(alpha = 0.90f),
                        border = BorderStroke(1.2.dp, AuroraColors.Cyan.copy(alpha = 0.60f)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(AuroraColors.Cyan.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("EV", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Elena Vance", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("Incoming call · Pop-up", color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.labelSmall)
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(CallColors.HangUp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(CallColors.Answer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioCallActionChip(
    icon: ImageVector,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = color,
        modifier = modifier.height(36.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ================================================================================================
// Stage 3: Spam Screening & Shizuku Call Recording Studio Render
// ================================================================================================

@Composable
private fun ProtectionStudioRender(phase: Float) {
    val pulse = pingPong(phase * 2f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Spam screening intercepted card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF1F1629),
            border = BorderStroke(1.dp, Color(0xFFFF6B81).copy(alpha = 0.50f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(M3ExpressivePolygons.Clover4Leaf)
                        .background(Color(0xFFFF6B81).copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFFFF8FA0), modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Spoofed caller silenced",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "+1 (800) 555-0199 · Blocked by prefix rule",
                        color = Color.White.copy(alpha = 0.66f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFF6B81).copy(alpha = 0.22f),
                ) {
                    Text(
                        text = "BLOCKED",
                        color = Color(0xFFFF9AA8),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }

        // Shizuku Call Recording live waveform + HD / Wi-Fi quality badges
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF151C2F),
            border = BorderStroke(1.dp, AuroraColors.Cyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FiberManualRecord,
                            contentDescription = null,
                            tint = Color(0xFFFF5A5F).copy(alpha = 0.45f + 0.55f * pulse),
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "REC 01:42 · Shizuku",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioMiniBadge(Icons.Filled.Hd, "HD", AuroraColors.Cyan)
                        StudioMiniBadge(Icons.Filled.WifiCalling3, "Wi-Fi", AuroraColors.Orchid)
                    }
                }

                // Live animated audio waveform bars
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                ) {
                    val bars = 24
                    val step = size.width / bars
                    val barW = step * 0.48f
                    for (i in 0 until bars) {
                        val wave = 0.25f + 0.75f * ((sin((i * 0.55f) + phase * 2f * PI.toFloat()) + 1f) * 0.5f)
                        val bh = (size.height * wave).coerceAtLeast(4f)
                        val barColor = lerp(AuroraColors.Orchid, AuroraColors.Cyan, i.toFloat() / (bars - 1))
                        drawRoundRect(
                            color = barColor.copy(alpha = 0.85f),
                            topLeft = Offset(i * step + (step - barW) * 0.5f, (size.height - bh) * 0.5f),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioMiniBadge(icon: ImageVector, label: String, tint: Color) {
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.42f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
            Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ================================================================================================
// Stage 4: Adaptive Foldables — Dual-Pane (180°), Tabletop (115°), & Flip Cover Screen (0°)
// ================================================================================================

@Composable
private fun FoldableStudioRender(masterPhase: Float) {
    val modes = listOf("Unfolded · 180°", "Tabletop · 115°", "Flip Cover · 0°")
    val activeIdx = ((masterPhase * 3f).toInt()).coerceIn(0, 2)
    val localT = (masterPhase * 3f) % 1f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StudioModePills(
            labels = modes,
            activeIdx = activeIdx,
            activeColors = listOf(AuroraColors.Cyan, AuroraColors.Orchid, Color(0xFF4ADE80)),
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 10.dp),
        ) {
            val w = size.width
            val h = size.height
            val rimBrush = Brush.linearGradient(listOf(AuroraColors.Orchid, AuroraColors.Cyan))

            when (activeIdx) {
                0 -> {
                    // Unfolded 180° Dual-Pane Contacts + Detail split across center hinge crease
                    val devH = h * 0.90f
                    val devW = (devH * 1.62f).coerceAtMost(w * 0.90f)
                    val rect = Rect((w - devW) * 0.5f, (h - devH) * 0.5f, (w + devW) * 0.5f, (h + devH) * 0.5f)
                    val cr = devH * 0.10f
                    drawStudioBezel(rect, cr, AuroraColors.Cyan)
                    val path = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(cr, cr))) }
                    clipPath(path) {
                        drawRect(Color(0xFF151228), topLeft = rect.topLeft, size = rect.size)
                        val midX = rect.center.x
                        // Left pane: contact list
                        val pad = rect.width * 0.045f
                        val rowH = rect.height * 0.16f
                        for (i in 0 until 4) {
                            val ry = rect.top + pad + i * (rowH + rect.height * 0.045f)
                            val selectedRow = i == ((localT * 4f).toInt().coerceIn(0, 3))
                            drawMiniGlassSurface(
                                Rect(rect.left + pad, ry, midX - pad * 0.6f, ry + rowH),
                                fill = if (selectedRow) AuroraColors.Orchid.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.07f),
                                rimBrush = if (selectedRow) rimBrush else null,
                                cornerRadius = rowH * 0.4f,
                            )
                            drawCircle(
                                color = if (selectedRow) AuroraColors.Cyan else Color.White.copy(alpha = 0.35f),
                                radius = rowH * 0.26f,
                                center = Offset(rect.left + pad + rowH * 0.45f, ry + rowH * 0.5f),
                            )
                        }
                        // Center hinge crease highlight
                        drawLine(
                            color = Color.White.copy(alpha = 0.16f),
                            start = Offset(midX, rect.top + 8f),
                            end = Offset(midX, rect.bottom - 8f),
                            strokeWidth = 2f,
                        )
                        // Right pane: Contact detail card
                        val detailRect = Rect(midX + pad * 0.6f, rect.top + pad, rect.right - pad, rect.bottom - pad)
                        drawMiniGlassSurface(detailRect, Color(0xFF211A3A), rimBrush, cr * 0.7f)
                        drawCircle(
                            brush = Brush.linearGradient(listOf(AuroraColors.Orchid, AuroraColors.Cyan)),
                            radius = detailRect.height * 0.18f,
                            center = Offset(detailRect.center.x, detailRect.top + detailRect.height * 0.30f),
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.85f),
                            topLeft = Offset(detailRect.center.x - detailRect.width * 0.28f, detailRect.top + detailRect.height * 0.56f),
                            size = Size(detailRect.width * 0.56f, 8f),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                        // Call / Message action circles
                        drawCircle(CallColors.Answer, radius = detailRect.height * 0.09f, center = Offset(detailRect.center.x - detailRect.width * 0.16f, detailRect.bottom - detailRect.height * 0.18f))
                        drawCircle(AuroraColors.Cyan, radius = detailRect.height * 0.09f, center = Offset(detailRect.center.x + detailRect.width * 0.16f, detailRect.bottom - detailRect.height * 0.18f))
                    }
                }
                1 -> {
                    // Tabletop 115° call layout (top half caller info, horizontal hinge, bottom half controls)
                    val devH = h * 0.90f
                    val devW = (devH * 1.15f).coerceAtMost(w * 0.72f)
                    val rect = Rect((w - devW) * 0.5f, (h - devH) * 0.5f, (w + devW) * 0.5f, (h + devH) * 0.5f)
                    val cr = devH * 0.11f
                    drawStudioBezel(rect, cr, AuroraColors.Orchid)
                    val path = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(cr, cr))) }
                    clipPath(path) {
                        drawRect(Color(0xFF151228), topLeft = rect.topLeft, size = rect.size)
                        val midY = rect.center.y
                        // Top half: Caller avatar & duration
                        drawCircle(
                            brush = Brush.linearGradient(listOf(AuroraColors.Orchid, AuroraColors.Cyan)),
                            radius = rect.height * 0.14f,
                            center = Offset(rect.center.x, rect.top + rect.height * 0.24f),
                        )
                        // Horizontal hinge crease
                        drawLine(
                            color = AuroraColors.Orchid.copy(alpha = 0.55f),
                            start = Offset(rect.left + 8f, midY),
                            end = Offset(rect.right - 8f, midY),
                            strokeWidth = 2.5f,
                        )
                        // Bottom half: Mute / Keypad / Speaker / End Call
                        val btnY = midY + rect.height * 0.24f
                        val btnColors = listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.18f), AuroraColors.Cyan.copy(alpha = 0.35f), CallColors.HangUp)
                        val step = rect.width / 5f
                        btnColors.forEachIndexed { idx, col ->
                            drawCircle(col, radius = rect.height * 0.085f, center = Offset(rect.left + step * (idx + 1), btnY))
                        }
                    }
                }
                else -> {
                    // Folded 0° Flip Cover Screen (Flex Window) with Answer left, Reply center, Decline right
                    val devH = h * 0.88f
                    val devW = (devH * 1.06f).coerceAtMost(w * 0.65f)
                    val rect = Rect((w - devW) * 0.5f, (h - devH) * 0.5f, (w + devW) * 0.5f, (h + devH) * 0.5f)
                    val cr = devH * 0.18f
                    drawStudioBezel(rect, cr, Color(0xFF4ADE80))
                    val path = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(cr, cr))) }
                    clipPath(path) {
                        drawRect(
                            brush = Brush.linearGradient(
                                listOf(Color(0xFF23173C), Color(0xFF101322), Color(0xFF0E2334)),
                                start = rect.topLeft,
                                end = rect.bottomRight,
                            ),
                            topLeft = rect.topLeft,
                            size = rect.size,
                        )
                        // Cover caller badge
                        drawCircle(
                            brush = Brush.linearGradient(listOf(AuroraColors.Orchid, AuroraColors.Cyan)),
                            radius = rect.height * 0.16f,
                            center = Offset(rect.center.x, rect.top + rect.height * 0.31f),
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.88f),
                            topLeft = Offset(rect.center.x - rect.width * 0.24f, rect.top + rect.height * 0.52f),
                            size = Size(rect.width * 0.48f, 7f),
                            cornerRadius = CornerRadius(3.5f, 3.5f),
                        )
                        // Answer (left), Reply (center), Decline (right)
                        val rowY = rect.bottom - rect.height * 0.20f
                        val pulseScale = 1f + 0.08f * pingPong(localT * 2f)
                        drawCircle(CallColors.Answer, radius = rect.height * 0.105f * pulseScale, center = Offset(rect.left + rect.width * 0.24f, rowY))
                        drawCircle(Color.White.copy(alpha = 0.22f), radius = rect.height * 0.08f, center = Offset(rect.center.x, rowY))
                        drawCircle(CallColors.HangUp, radius = rect.height * 0.105f, center = Offset(rect.right - rect.width * 0.24f, rowY))
                    }
                }
            }
        }
    }
}

// ================================================================================================
// Stage 5: Material 3 Expressive 1.5.0 Controls & Spring Physics Studio Render
// ================================================================================================

@Composable
private fun ExpressiveControlsStudioRender(phase: Float) {
    val activeSeg = ((phase * 3f).toInt()).coerceIn(0, 2)
    val switchOn = phase >= 0.45f
    val springProgress = pingPong(phase)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Row 1: Morphing RoundedPolygon avatar badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                M3ExpressivePolygons.Cookie9Sided to AuroraColors.Orchid,
                M3ExpressivePolygons.Sunny to AuroraColors.Cyan,
                M3ExpressivePolygons.Clover4Leaf to Color(0xFF4ADE80),
                M3ExpressivePolygons.SoftBurst to Color(0xFFFBBF24),
            ).forEachIndexed { idx, (shape, color) ->
                val active = idx == ((phase * 4f).toInt().coerceIn(0, 3))
                Box(
                    modifier = Modifier
                        .size(if (active) 48.dp else 40.dp)
                        .clip(shape)
                        .background(color.copy(alpha = if (active) 0.90f else 0.28f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (active) Color(0xFF100E1B) else color,
                        modifier = Modifier.size(if (active) 22.dp else 18.dp),
                    )
                }
            }
        }

        // Row 2: Living connected segmented pill track + animated expressive switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
                    .padding(3.dp),
            ) {
                listOf("Spatial", "Effects", "Spring").forEachIndexed { idx, label ->
                    val on = idx == activeSeg
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (on) AuroraColors.Orchid else Color.Transparent)
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (on) Color(0xFF160E27) else Color.White.copy(alpha = 0.65f),
                        )
                    }
                }
            }

            // Animated M3 Expressive switch pill
            Box(
                modifier = Modifier
                    .size(width = 50.dp, height = 28.dp)
                    .clip(CircleShape)
                    .background(if (switchOn) AuroraColors.Cyan else Color.White.copy(alpha = 0.16f))
                    .padding(3.dp),
                contentAlignment = if (switchOn) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (switchOn) 22.dp else 16.dp)
                        .clip(CircleShape)
                        .background(if (switchOn) Color(0xFF0A1D29) else Color.White.copy(alpha = 0.75f)),
                )
            }
        }

        // Row 3: Live spring physics response curve
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            val path = Path()
            val samples = 48
            for (i in 0..samples) {
                val t = i.toFloat() / samples
                val damped = 1f - kotlin.math.exp(-4.2f * t) * cos(11f * t)
                val x = t * size.width
                val y = size.height * (0.86f - damped * 0.62f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(listOf(AuroraColors.Orchid, AuroraColors.Cyan)),
                style = Stroke(width = 3f, cap = StrokeCap.Round),
            )
            val dotX = springProgress * size.width
            val dotDamped = 1f - kotlin.math.exp(-4.2f * springProgress) * cos(11f * springProgress)
            val dotY = size.height * (0.86f - dotDamped * 0.62f)
            drawCircle(Color.White, radius = 5.5f, center = Offset(dotX, dotY))
        }
    }
}
