package com.rafyvitto.phoneplus.ui.welcome

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DevicesFold
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafyvitto.phoneplus.ui.theme.CallColors
import com.rafyvitto.phoneplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.theme.M3ExpressivePolygons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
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
            chipLabel = "Aurora & Glass",
            eyebrow = "DESIGN SYSTEMS",
            title = "Aurora Expressive & Glass",
            description = "Velvet plum Aurora surfaces with orchid-cyan rims and scalloped badges, plus AGSL Liquid Glass and M3 Frosted.",
            badgeIcon = Icons.Default.AutoAwesome,
            badgeShape = M3ExpressivePolygons.Cookie9Sided,
            highlights = listOf("Aurora Expressive", "Liquid Glass", "M3 Frosted"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.INCOMING_CALLS,
            chipLabel = "Incoming Calls",
            eyebrow = "FULL-SCREEN & POP-UP",
            title = "HD Caller Photo & Glass Pop-up",
            description = "Full-bleed high-resolution caller photos on your home and lock screen, plus a compact pop-up while inside other apps.",
            badgeIcon = Icons.Default.Fullscreen,
            badgeShape = M3ExpressivePolygons.Cookie12Sided,
            highlights = listOf("HD Caller Backdrop", "Swipe Answer Orb", "Smart Home Detection"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.SPAM_AND_RECORDING,
            chipLabel = "Protection",
            eyebrow = "SCREENING & RECORDING",
            title = "Spam Screening & Call Recording",
            description = "Silence unknown or spoofed callers, block number prefixes, and record calls via Shizuku with live Wi-Fi & HD badges.",
            badgeIcon = Icons.Default.Shield,
            badgeShape = M3ExpressivePolygons.Clover4Leaf,
            highlights = listOf("Caller Screening", "Shizuku Recording", "HD / Wi-Fi Badges"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.ADAPTIVE_FOLDABLE,
            chipLabel = "Foldables",
            eyebrow = "ADAPTIVE LAYOUTS",
            title = "Two-Pane & Tabletop Foldables",
            description = "Unfold into side-by-side lists and contact details, or rest half-open in tabletop mode during calls.",
            badgeIcon = Icons.Default.DevicesFold,
            badgeShape = M3ExpressivePolygons.Sunny,
            highlights = listOf("Dual-Pane Contacts", "Hinge-Aware Split", "Tabletop Call UI"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.M3_EXPRESSIVE_MOTION,
            chipLabel = "M3 Expressive",
            eyebrow = "MATERIAL 3 1.5.0",
            title = "Expressive Controls & Physics",
            description = "Canonical 6-spring Spatial & Effects motion, RoundedPolygon avatars, morphing switches, and connected button groups.",
            badgeIcon = Icons.Default.AutoAwesome,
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
 * Interactive Material 3 Expressive feature tour card ported from LauncherMaterialPlus's
 * WelcomeFeatureShowcaseCard. Auto-advances smoothly through PhoneMaterial+'s capabilities,
 * supports swipe & chip jumps, and pauses when the user taps pause or interacts manually.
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

    val loopPhase = if (reducedMotion) {
        0.28f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "WelcomeShowcaseClock")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "WelcomeShowcasePhase",
        ).value
    }

    val spatialSlowSpec = if (reducedMotion) snap<Float>() else MaterialTheme.motionScheme.slowSpatialSpec()
    val spatialDefaultSpec = if (reducedMotion) snap<Float>() else MaterialTheme.motionScheme.defaultSpatialSpec()
    val cornerChipSpec = if (reducedMotion) snap<Dp>() else MaterialTheme.motionScheme.fastSpatialSpec()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val contentFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    LaunchedEffect(reducedMotion, autoPlay, pagerState.currentPage, pagerState.isScrollInProgress, features.size) {
        if (reducedMotion || !autoPlay || pagerState.isScrollInProgress) return@LaunchedEffect
        delay(4000L)
        if (!pagerState.isScrollInProgress && autoPlay) {
            val next = (pagerState.currentPage + 1) % features.size
            pagerState.animateScrollToPage(next, animationSpec = spatialSlowSpec)
        }
    }

    val cs = MaterialTheme.colorScheme
    val activeFeature = features[pagerState.currentPage]

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
                        val chipBg by animateColorAsState(
                            targetValue = if (isSelected) cs.primary else cs.surfaceContainerHigh,
                            animationSpec = effectsSpec,
                            label = "TourChipBg_$idx",
                        )
                        val chipFg by animateColorAsState(
                            targetValue = if (isSelected) cs.onPrimary else cs.onSurfaceVariant,
                            animationSpec = effectsSpec,
                            label = "TourChipFg_$idx",
                        )
                        val corner by animateDpAsState(
                            targetValue = if (isSelected) 16.dp else 10.dp,
                            animationSpec = cornerChipSpec,
                            label = "TourChipCorner_$idx",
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
                                shape = RoundedCornerShape(corner),
                                color = chipBg,
                                contentColor = chipFg,
                                modifier = Modifier.clip(RoundedCornerShape(corner)),
                            ) {
                                Text(
                                    text = feature.chipLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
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
                            imageVector = if (autoPlay && !reducedMotion) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (autoPlay && !reducedMotion) "Pause showcase" else "Play showcase",
                            tint = if (!reducedMotion) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isLargeScreen) 236.dp else 214.dp)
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
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLowest,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        cs.primaryContainer.copy(alpha = 0.45f),
                                        cs.surfaceContainerLow,
                                        cs.tertiaryContainer.copy(alpha = 0.36f),
                                    ),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        ShowcaseVisualStage(featureId = feature.id, phase = loopPhase)
                    }
                }
            }

            AnimatedContent(
                targetState = activeFeature,
                transitionSpec = { fadeIn(contentFadeSpec) togetherWith fadeOut(contentFadeSpec) },
                label = "ShowcaseFeatureCopy",
            ) { feature ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveHeroBadge(
                            icon = feature.badgeIcon,
                            shape = feature.badgeShape,
                            size = 46.dp,
                            iconSize = 22.dp,
                            containerColor = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pagerState.currentPage + 1}/${features.size} • ${feature.eyebrow}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary,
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
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        feature.highlights.forEachIndexed { hIdx, label ->
                            Surface(
                                shape = CircleShape,
                                color = if (hIdx == 0) cs.secondaryContainer else cs.surfaceContainerHigh,
                                contentColor = if (hIdx == 0) cs.onSecondaryContainer else cs.onSurfaceVariant,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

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
                        inactiveColor = cs.outlineVariant,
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

@Composable
private fun ShowcaseVisualStage(featureId: WelcomeShowcaseFeatureId, phase: Float) {
    when (featureId) {
        WelcomeShowcaseFeatureId.DESIGN_SYSTEMS -> DesignSystemsRender(phase)
        WelcomeShowcaseFeatureId.INCOMING_CALLS -> IncomingCallRender(phase)
        WelcomeShowcaseFeatureId.SPAM_AND_RECORDING -> ProtectionRender(phase)
        WelcomeShowcaseFeatureId.ADAPTIVE_FOLDABLE -> FoldableSplitRender(phase)
        WelcomeShowcaseFeatureId.M3_EXPRESSIVE_MOTION -> M3ExpressiveControlsRender(phase)
    }
}

private fun pingPong(phase: Float): Float = (0.5f - 0.5f * cos(phase * 2f * PI.toFloat()))

@Composable
private fun DesignSystemsRender(phase: Float) {
    val cs = MaterialTheme.colorScheme
    val sweep = pingPong(phase)
    val tiltX = sin(phase * 2f * PI.toFloat()) * 14f

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Liquid Glass preview card
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(cs.primary.copy(alpha = 0.24f), cs.tertiary.copy(alpha = 0.14f)),
                        start = Offset(sweep * 180f, 0f),
                        end = Offset(180f + sweep * 120f, 220f),
                    ),
                )
                .border(
                    width = 1.4.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.78f),
                            Color.White.copy(alpha = 0.18f),
                            cs.primary.copy(alpha = 0.55f),
                        ),
                        start = Offset(tiltX * 3f, 0f),
                        end = Offset(160f + tiltX * 4f, 180f),
                    ),
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(shape = CircleShape, color = cs.primaryContainer.copy(alpha = 0.85f)) {
                    Text(
                        text = "Liquid Glass",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(M3ExpressivePolygons.Cookie9Sided)
                                .background(cs.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(13.dp))
                        }
                        Text("Dialer", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.dp, Color.White.copy(alpha = 0.50f), CircleShape),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(cs.primary, cs.secondary, cs.tertiary, cs.primaryContainer).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(c),
                            )
                        }
                    }
                }
            }
        }

        // Aurora Expressive preview card
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(22.dp))
                .background(com.rafyvitto.phoneplus.ui.theme.AuroraColors.Card)
                .border(
                    width = 1.4.dp,
                    brush = com.rafyvitto.phoneplus.ui.theme.auroraAccentBrush(dark = true, alpha = 0.85f),
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = com.rafyvitto.phoneplus.ui.theme.AuroraColors.Cookie,
                    border = BorderStroke(
                        0.9.dp,
                        com.rafyvitto.phoneplus.ui.theme.auroraAccentBrush(dark = true, alpha = 0.72f),
                    ),
                ) {
                    Text(
                        text = "Aurora",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(2) { idx ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = com.rafyvitto.phoneplus.ui.theme.AuroraColors.Surface,
                            border = BorderStroke(
                                0.8.dp,
                                com.rafyvitto.phoneplus.ui.theme.auroraAccentBrush(dark = true, alpha = 0.45f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(if (idx == 0) M3ExpressivePolygons.Cookie9Sided else M3ExpressivePolygons.Clover4Leaf)
                                        .background(com.rafyvitto.phoneplus.ui.theme.AuroraColors.Cookie),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (idx == 0) com.rafyvitto.phoneplus.ui.theme.AuroraColors.Orchid
                                                else com.rafyvitto.phoneplus.ui.theme.AuroraColors.Cyan,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = com.rafyvitto.phoneplus.ui.theme.AuroraColors.Surface,
                    border = BorderStroke(
                        0.9.dp,
                        com.rafyvitto.phoneplus.ui.theme.auroraAccentBrush(dark = true, alpha = 0.65f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = com.rafyvitto.phoneplus.ui.theme.AuroraColors.Cyan,
                        )
                        Text("Search contacts", fontSize = 10.sp, color = Color(0xFFB8AECB), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingCallRender(phase: Float) {
    val cs = MaterialTheme.colorScheme
    val pulse = pingPong(phase)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Full-screen incoming call mock
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF1A1D24),
                            cs.primary.copy(alpha = 0.35f),
                            Color(0xFF0E0E10),
                        ),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Alex Rivera",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "HD · Mobile",
                        fontSize = 9.sp,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size((34 + 14 * pulse).dp)
                            .clip(CircleShape)
                            .background(CallColors.Answer.copy(alpha = (1f - pulse) * 0.45f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = CallColors.Answer, modifier = Modifier.size(18.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(CallColors.HangUp)
                            .padding(horizontal = 4.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Decline",
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(CallColors.Message)
                            .padding(horizontal = 4.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Message",
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Compact heads-up glass pop-up mock
        Column(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceContainerHigh.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = ((-4f + 8f * pulse)).dp),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(M3ExpressivePolygons.Cookie12Sided)
                                .background(cs.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("A", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Incoming call", fontSize = 9.sp, color = cs.onSurfaceVariant)
                            Text("Alex Rivera", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = cs.onSurface, maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(CallColors.HangUp)
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(CallColors.Answer)
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Pop-up in apps • Full screen on Home",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtectionRender(phase: Float) {
    val cs = MaterialTheme.colorScheme
    val wave = pingPong(phase)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = cs.surfaceContainerHigh,
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(M3ExpressivePolygons.Clover4Leaf)
                        .background(CallColors.Warning.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF231A00), modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Possible spoofed number", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.onSurface)
                    Text("Silenced automatically by screening rules", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = CallColors.HangUp.copy(alpha = 0.14f + 0.12f * wave),
                border = BorderStroke(1.dp, CallColors.HangUp.copy(alpha = 0.5f)),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Default.FiberManualRecord, contentDescription = null, tint = CallColors.HangUp, modifier = Modifier.size(12.dp))
                    Text("REC 01:24", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                }
            }
            Surface(
                shape = CircleShape,
                color = cs.primaryContainer,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("HD • Wi-Fi Call", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
private fun FoldableSplitRender(phase: Float) {
    val cs = MaterialTheme.colorScheme
    val unfold = pingPong(phase)
    val leftRotY = (1f - unfold) * 38f
    val rightRotY = (1f - unfold) * -38f
    val deg = (55 + unfold * 125).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(shape = CircleShape, color = cs.primaryContainer) {
            Text(
                text = "Hinge: $deg° • ${if (unfold > 0.65f) "Two-Pane View" else "Tabletop Call"}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width((84 + 26 * unfold).dp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        rotationY = leftRotY
                        transformOrigin = TransformOrigin(1f, 0.5f)
                        cameraDistance = 12f * density
                    }
                    .clip(RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(cs.surfaceContainerHigh)
                    .border(
                        1.dp,
                        cs.outlineVariant,
                        RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                    )
                    .padding(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    repeat(3) { i ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(M3ExpressivePolygons.Cookie9Sided)
                                    .background(if (i == 0) cs.primary else cs.secondaryContainer),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(if (i == 0) cs.primaryContainer else cs.surfaceContainerHighest),
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(0.84f)
                    .clip(CircleShape)
                    .background(cs.outlineVariant.copy(alpha = 0.65f)),
            )

            Box(
                modifier = Modifier
                    .width((84 + 26 * unfold).dp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        rotationY = rightRotY
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        cameraDistance = 12f * density
                    }
                    .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp))
                    .background(cs.surfaceContainerHigh)
                    .border(
                        1.dp,
                        cs.outlineVariant,
                        RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp),
                    )
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(M3ExpressivePolygons.Sunny)
                            .background(cs.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(cs.secondaryContainer),
                    )
                }
            }
        }
    }
}

@Composable
private fun M3ExpressiveControlsRender(phase: Float) {
    val cs = MaterialTheme.colorScheme
    val wave = pingPong(phase)
    val switchOn = phase > 0.5f
    val selectedSeg = (phase * 3f).toInt().coerceIn(0, 2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    M3ExpressivePolygons.Cookie9Sided to cs.primary,
                    M3ExpressivePolygons.Clover4Leaf to cs.secondary,
                    M3ExpressivePolygons.Sunny to cs.tertiary,
                ).forEachIndexed { idx, (shape, color) ->
                    val s = 0.92f + 0.14f * pingPong((phase + idx * 0.25f) % 1f)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .graphicsLayer {
                                scaleX = s
                                scaleY = s
                            }
                            .clip(shape)
                            .background(color),
                    )
                }
            }

            val thumbOffset by animateDpAsState(
                targetValue = if (switchOn) 24.dp else 4.dp,
                animationSpec = M3ExpressiveMotion.fastSpatial(),
                label = "ShowcaseSwitchThumb",
            )
            val trackColor by animateColorAsState(
                targetValue = if (switchOn) cs.primary else cs.surfaceContainerHighest,
                animationSpec = M3ExpressiveMotion.fastEffects(),
                label = "ShowcaseSwitchTrack",
            )
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .height(30.dp)
                    .clip(CircleShape)
                    .background(trackColor),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                        .size(if (switchOn) 22.dp else 16.dp)
                        .clip(CircleShape)
                        .background(if (switchOn) cs.onPrimary else cs.outline),
                    contentAlignment = Alignment.Center,
                ) {
                    if (switchOn) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = cs.primary, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        val sliderFrac = 0.22f + 0.62f * wave
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            val trackH = 14.dp.toPx()
            val trackY = (size.height - trackH) / 2f
            val handleW = 4.dp.toPx()
            val handleH = 30.dp.toPx()
            val gap = 5.dp.toPx()
            val handleX = size.width * sliderFrac
            val cr = CornerRadius(trackH / 2f, trackH / 2f)

            val activeEnd = (handleX - handleW / 2f - gap).coerceAtLeast(0f)
            if (activeEnd > 2f) {
                drawRoundRect(cs.primary, Offset(0f, trackY), Size(activeEnd, trackH), cr)
            }
            val inStart = (handleX + handleW / 2f + gap).coerceAtMost(size.width)
            if (size.width - inStart > 2f) {
                drawRoundRect(cs.secondaryContainer, Offset(inStart, trackY), Size(size.width - inStart, trackH), cr)
            }
            drawRoundRect(
                color = cs.primary,
                topLeft = Offset(handleX - handleW / 2f, (size.height - handleH) / 2f),
                size = Size(handleW, handleH),
                cornerRadius = CornerRadius(handleW / 2f, handleW / 2f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            listOf("Spatial", "Spring", "Effects").forEachIndexed { idx, label ->
                val sel = idx == selectedSeg
                val weight by animateFloatAsState(
                    targetValue = if (sel) 1.24f else 1f,
                    animationSpec = M3ExpressiveMotion.fastSpatial(),
                    label = "ShowcaseSegW_$idx",
                )
                val segShape = RoundedCornerShape(
                    topStart = if (idx == 0 || sel) 20.dp else 8.dp,
                    bottomStart = if (idx == 0 || sel) 20.dp else 8.dp,
                    topEnd = if (idx == 2 || sel) 20.dp else 8.dp,
                    bottomEnd = if (idx == 2 || sel) 20.dp else 8.dp,
                )
                Surface(
                    shape = segShape,
                    color = if (sel) cs.primary else cs.surfaceContainerHigh,
                    contentColor = if (sel) cs.onPrimary else cs.onSurfaceVariant,
                    modifier = Modifier
                        .weight(weight)
                        .heightIn(min = 34.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
