package com.rafyvitto.phoneplus.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material.icons.outlined.Voicemail
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rafyvitto.phoneplus.ui.HomeTab
import com.rafyvitto.phoneplus.ui.theme.LocalGlass
import com.rafyvitto.phoneplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.phoneplus.ui.theme.glassBorder
import com.rafyvitto.phoneplus.ui.theme.glassSurface

internal data class TabSpec(val tab: HomeTab, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

internal val TABS = listOf(
    TabSpec(HomeTab.FAVORITES, "Favorites", Icons.Outlined.StarOutline, Icons.Filled.Star),
    TabSpec(HomeTab.RECENTS, "Recents", Icons.Outlined.Schedule, Icons.Filled.Schedule),
    TabSpec(HomeTab.CONTACTS, "Contacts", Icons.Outlined.Contacts, Icons.Filled.Contacts),
    TabSpec(HomeTab.VOICEMAIL, "Voicemail", Icons.Outlined.Voicemail, Icons.Filled.Voicemail),
)

/**
 * Badges on the tab icons: unread missed calls on Recents, waiting voicemail on Voicemail
 * ([voicemail] > 0 is a count, < 0 means "waiting, count unknown" and shows a dot, 0 is none).
 */
internal data class TabBadges(val unreadMissed: Int = 0, val voicemail: Int = 0)

/**
 * Corner radii for the search bar and bottom navigation bar: full pill ends by default, squared
 * corners when the "Squared bars" setting is on. JVM unit-testable.
 */
object BarShapeMath {
    const val SEARCH_HEIGHT_DP = 56f
    const val NAV_HEIGHT_DP = 68f
    const val NAV_INSET_DP = 6f
    const val SQUARED_CORNER_DP = 16f

    fun searchCornerDp(squared: Boolean): Float = if (squared) SQUARED_CORNER_DP else SEARCH_HEIGHT_DP / 2f
    fun navCornerDp(squared: Boolean): Float = if (squared) SQUARED_CORNER_DP else NAV_HEIGHT_DP / 2f

    /** The selection indicator sits [NAV_INSET_DP] inside the bar, so its corners shrink to stay concentric. */
    fun navIndicatorCornerDp(squared: Boolean): Float = (navCornerDp(squared) - NAV_INSET_DP).coerceAtLeast(4f)
}

internal fun tabIndex(tab: HomeTab): Int = TABS.indexOfFirst { it.tab == tab }.coerceAtLeast(0)

/** Swipe-between-sections motion, JVM unit-testable. */
object HomePagerMotion {
    /** How far (in pages, 0..1) [page] is from the centre of the screen. */
    fun distance(currentPage: Int, currentPageOffsetFraction: Float, page: Int): Float =
        kotlin.math.abs((currentPage - page) + currentPageOffsetFraction).coerceIn(0f, 1f)

    /** Sections fade out fully by the time they're half a page away, so the crossover is a fade. */
    fun alpha(distance: Float): Float = (1f - distance * 2f).coerceIn(0f, 1f)

    /** Slight settle-back while a section leaves. */
    fun scale(distance: Float): Float = 1f - 0.06f * distance
}

@Composable
private fun TabIcon(spec: TabSpec, selected: Boolean, badges: TabBadges) {
    val icon = if (selected) spec.selectedIcon else spec.icon
    val count = when (spec.tab) {
        HomeTab.RECENTS -> badges.unreadMissed
        HomeTab.VOICEMAIL -> badges.voicemail
        else -> 0
    }
    when {
        count > 0 -> BadgedBox(badge = { Badge { Text(count.toString()) } }) {
            Icon(icon, contentDescription = null)
        }
        count < 0 -> BadgedBox(badge = { Badge() }) {
            Icon(icon, contentDescription = null)
        }
        else -> Icon(icon, contentDescription = null)
    }
}

/**
 * Expressive design: the adaptive Material navigation (bar on phones, rail on large screens).
 * Glass designs: no frame here; [GlassNavBar] floats over the content instead.
 */
@Composable
internal fun HomeNavigationFrame(
    glassActive: Boolean,
    selected: HomeTab,
    badges: TabBadges,
    onSelect: (HomeTab) -> Unit,
    content: @Composable () -> Unit,
) {
    if (glassActive) {
        content()
        return
    }
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TABS.forEach { spec ->
                val isSelected = selected == spec.tab
                item(
                    selected = isSelected,
                    onClick = { onSelect(spec.tab) },
                    icon = { TabIcon(spec, isSelected, badges) },
                    label = { Text(spec.label, maxLines = 1) },
                )
            }
        },
        content = content,
    )
}

/**
 * Floating Frosted / Liquid Glass tab bar: a glass pill over the scrolling lists, with a tinted
 * glass indicator that springs between tabs.
 */
@Composable
internal fun GlassNavBar(selected: HomeTab, badges: TabBadges, onSelect: (HomeTab) -> Unit, squared: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val haptics = LocalHapticFeedback.current
    val selectedIndex = TABS.indexOfFirst { it.tab == selected }.coerceAtLeast(0)
    // Pill <-> squared corners morph with a spring when the setting changes.
    val barCorner by animateDpAsState(BarShapeMath.navCornerDp(squared).dp, M3ExpressiveMotion.defaultSpatial(), label = "navCorner")
    val indicatorCorner by animateDpAsState(BarShapeMath.navIndicatorCornerDp(squared).dp, M3ExpressiveMotion.defaultSpatial(), label = "navIndicatorCorner")
    val barShape = RoundedCornerShape(barCorner)
    val indicatorShape = RoundedCornerShape(indicatorCorner)
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(BarShapeMath.NAV_HEIGHT_DP.dp)
                .glassSurface(barShape, cs.surfaceContainer, tintAlpha = 0.28f, refraction = 0.45f)
                .padding(BarShapeMath.NAV_INSET_DP.dp),
        ) {
            val itemWidth = maxWidth / TABS.size
            val indicatorX by animateDpAsState(itemWidth * selectedIndex, M3ExpressiveMotion.defaultSpatial(), label = "navIndicator")
            val indicatorBorder = glassBorder(glass, emphasized = glass.isAurora)
            Box(
                Modifier
                    .offset { androidx.compose.ui.unit.IntOffset(indicatorX.roundToPx(), 0) }
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(indicatorShape)
                    .background(if (glass.isAurora) cs.primaryContainer else glass.tint(cs.secondaryContainer))
                    .then(indicatorBorder?.let { Modifier.border(it, indicatorShape) } ?: Modifier),
            )
            Row(Modifier.fillMaxSize()) {
                TABS.forEach { spec ->
                    val isSelected = spec.tab == selected
                    val fg by animateColorAsState(
                        if (isSelected) cs.onSecondaryContainer else cs.onSurfaceVariant,
                        M3ExpressiveMotion.fastEffects(),
                        label = "navFg",
                    )
                    val iconScale by animateFloatAsState(if (isSelected) 1.08f else 1f, M3ExpressiveMotion.fastSpatial(), label = "navScale")
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(indicatorShape)
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(spec.tab)
                                },
                            ),
                    ) {
                        Box(
                            Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                        ) {
                            androidx.compose.runtime.CompositionLocalProvider(
                                androidx.compose.material3.LocalContentColor provides fg,
                            ) { TabIcon(spec, isSelected, badges) }
                        }
                        Text(
                            spec.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dialpad button for the glass designs: coloured (primary-tinted) glass, a gentle edge bend that
 * doesn't smear on a small control, and the Expressive squish into a tighter shape when pressed.
 */
@Composable
internal fun GlassDialpadFab(onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 18.dp else 28.dp, M3ExpressiveMotion.fastSpatial(), label = "fabCorner")
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, M3ExpressiveMotion.fastSpatial(), label = "fabScale")
    val shape = RoundedCornerShape(corner)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(76.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .glassSurface(
                shape = shape,
                color = cs.primaryContainer,
                tintAlpha = 0.50f,
                refraction = 0.30f,
                highlight = 1f,
                accent = true,
            )
            .semantics { contentDescription = "Open dialpad" }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick()
            },
    ) {
        Icon(Icons.Filled.Dialpad, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(30.dp))
    }
}
