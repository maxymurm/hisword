package com.adventdigital.hisword.ui.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.min

/**
 * Shared readable column and floating-pill constraints for iPhone Duo, iPad,
 * Android Tablets, and Foldables (§3). Compact phones are narrower than all
 * three widths so compact layouts remain completely unchanged.
 */
object ReadableWidth {
    const val TEXT_DP: Float = 720f       // Bible Reader, GenBooks, Devotionals text column
    const val CONTENT_DP: Float = 840f    // Home, Search, Settings, Study Hub
    const val PILL_DP: Float = 520f       // Floating pills: chapter footer, TTS mini-player, search-hit bar

    val Text: Dp = TEXT_DP.dp
    val Content: Dp = CONTENT_DP.dp
    val Pill: Dp = PILL_DP.dp
}

enum class WindowSizeClass { COMPACT, REGULAR }

enum class SideEdge { LEADING, TRAILING }

/** Physical folding posture reported by Android Jetpack WindowManager `FoldingFeature` (and debug overrides). */
enum class FoldPosture {
    /** Flat / unfolded / non-foldable window. */
    FLAT,
    /** Half-opened with a vertical hinge (book / dual-pane reading posture). */
    BOOK,
    /** Half-opened with a horizontal hinge (tabletop / hands-free reading posture). */
    TABLETOP,
}

enum class HingeOrientation { NONE, VERTICAL, HORIZONTAL }

/**
 * Physical hinge / fold bounds in window-relative `dp` coordinates (never raw screen coordinates).
 */
data class HingeBoundsDp(
    val leftDp: Float,
    val topDp: Float,
    val rightDp: Float,
    val bottomDp: Float,
    val orientation: HingeOrientation,
    val isSeparating: Boolean = true,
    val isOccluding: Boolean = false,
) {
    val widthDp: Float get() = (rightDp - leftDp).coerceAtLeast(0f)
    val heightDp: Float get() = (bottomDp - topDp).coerceAtLeast(0f)
}

/**
 * Snapshot pushed by the native host:
 * - iOS SwiftUI (`iOSApp.swift`): `GeometryReader` + `horizontalSizeClass` + `verticalSizeClass` + `toolbarVerticalEdge`
 * - Android (`MainActivity.kt`): Jetpack WindowManager `WindowMetricsCalculator` + `WindowInfoTracker` (`FoldingFeature`)
 * Always derived from active window geometry and size classes — never `UIScreen`, idiom, `defaultDisplay`, or orientation locks.
 */
data class NativeWindowMetrics(
    val widthDp: Float,
    val heightDp: Float,
    val horizontalSizeClass: WindowSizeClass,
    val verticalSizeClass: WindowSizeClass,
    val systemBarEdge: SideEdge? = null,
    val safeInsetTopDp: Float = 0f,
    val safeInsetBottomDp: Float = 0f,
    val safeInsetLeadingDp: Float = 0f,
    val safeInsetTrailingDp: Float = 0f,
    val foldPosture: FoldPosture = FoldPosture.FLAT,
    val hinge: HingeBoundsDp? = null,
)

/**
 * Single source of truth for adaptive layout decisions across iPhone Duo, iPad,
 * Android Foldables (Folded, Flat, Book Mode, Tabletop Mode), Tablets, and compact phones.
 *
 * Two independent decisions:
 *  1. [sideTabEdge] != null (`usesVerticalTabBar`): system turned its own bars vertical
 *     (iPhone Duo closed / open in landscape) OR wide layout.
 *  2. [isWideLayout]: both horizontal and vertical size classes are REGULAR (iPad full screen,
 *     wide Split View, Duo open, unfolded Android Foldable / Tablet).
 * Plus Android foldable posture awareness ([isBookMode], [isTabletopMode], [hinge]).
 */
data class AdaptiveLayoutState(
    val windowWidthDp: Float = 390f,
    val windowHeightDp: Float = 844f,
    val horizontalSizeClass: WindowSizeClass = WindowSizeClass.COMPACT,
    val verticalSizeClass: WindowSizeClass = WindowSizeClass.REGULAR,
    val systemBarEdge: SideEdge? = null,
    val lastSystemBarEdge: SideEdge = SideEdge.LEADING,
    val safeInsetTopDp: Float = 0f,
    val safeInsetBottomDp: Float = 0f,
    val safeInsetLeadingDp: Float = 0f,
    val safeInsetTrailingDp: Float = 0f,
    val foldPosture: FoldPosture = FoldPosture.FLAT,
    val hinge: HingeBoundsDp? = null,
) {
    /** Wide layout: regular width AND regular height (iPad, wide Split View, Duo open, Tablet/Foldable). */
    val isWideLayout: Boolean
        get() = horizontalSizeClass == WindowSizeClass.REGULAR &&
            verticalSizeClass == WindowSizeClass.REGULAR

    /**
     * Edge where the vertical tab bar lives, or null on compact phones (floating bottom pill).
     * When the system uses vertical bars (Duo), follow its edge directly; on wide layouts with
     * no system vertical bar (Duo open in portrait), keep [lastSystemBarEdge] so tabs never jump.
     */
    val sideTabEdge: SideEdge?
        get() = when {
            systemBarEdge != null -> systemBarEdge
            isWideLayout -> lastSystemBarEdge
            else -> null
        }

    val usesVerticalTabBar: Boolean
        get() = sideTabEdge != null

    /** True only when the system itself turned bars vertical (iPhone Duo): tabs sit low at thumb height. */
    val tabsSitLow: Boolean
        get() = systemBarEdge != null

    /** Safe-area inset along [sideTabEdge], measured OUTSIDE the content row (§5). */
    val tabEdgeInsetDp: Float
        get() {
            if (!tabsSitLow) return 0f
            return when (sideTabEdge) {
                SideEdge.LEADING -> safeInsetLeadingDp
                SideEdge.TRAILING -> safeInsetTrailingDp
                null -> 0f
            }
        }

    /**
     * In Duo landscape, the system reserves a >=44pt side column for status items.
     * Move the app's side tabs INTO that column below 96pt clearance instead of standing beside it (§5).
     */
    val tabsShareSystemColumn: Boolean
        get() = tabEdgeInsetDp >= 44f

    val sideTabWidthDp: Float
        get() = if (tabsShareSystemColumn) max(tabEdgeInsetDp, 60f) else 76f

    val sideTabTopClearanceDp: Float
        get() = if (tabsShareSystemColumn) 96f else 12f

    /** Width of the content area (window less the side tab bar when vertical). */
    val contentWidthDp: Float
        get() = max(200f, windowWidthDp - if (usesVerticalTabBar) sideTabWidthDp else 0f)

    /** Horizontal safe-area-style column inset for Home / Search / Settings on wide layouts (§3a). */
    val columnSideInsetDp: Float
        get() = if (usesVerticalTabBar) max(0f, (contentWidthDp - ReadableWidth.CONTENT_DP) / 2f) else 0f

    /** Reader bottom pill clearance drops from 120dp to 40dp when tabs live on the side (§3b). */
    val readerTabBarClearanceDp: Float
        get() = if (usesVerticalTabBar) 40f else 120f

    /**
     * Duo-safe fallback width for off-window text measurement (§9):
     * never the device screen, never unbounded (`Float.MAX_VALUE`).
     */
    val safeFallbackTextWidthDp: Float
        get() {
            val base = if (contentWidthDp > 0f) contentWidthDp else 390f
            return max(200f, min(base, ReadableWidth.TEXT_DP) - 60f)
        }

    // ---- Android Foldable Posture & Hinge Helpers ----

    /** True when the device is half-opened with a vertical hinge (Book / dual-pane posture). */
    val isBookMode: Boolean
        get() = foldPosture == FoldPosture.BOOK &&
            hinge != null &&
            hinge.orientation == HingeOrientation.VERTICAL

    /** True when the device is half-opened with a horizontal hinge (Tabletop / hands-free posture). */
    val isTabletopMode: Boolean
        get() = foldPosture == FoldPosture.TABLETOP &&
            hinge != null &&
            hinge.orientation == HingeOrientation.HORIZONTAL

    /** True when a vertical fold/hinge separates or occludes left & right panes (Book mode or dual-screen). */
    val hasSeparatingVerticalHinge: Boolean
        get() = hinge != null &&
            hinge.orientation == HingeOrientation.VERTICAL &&
            (hinge.isSeparating || hinge.isOccluding || foldPosture == FoldPosture.BOOK)

    /** True when a horizontal fold/hinge separates top & bottom panes (Tabletop mode). */
    val hasSeparatingHorizontalHinge: Boolean
        get() = hinge != null &&
            hinge.orientation == HingeOrientation.HORIZONTAL &&
            (hinge.isSeparating || hinge.isOccluding || foldPosture == FoldPosture.TABLETOP)

    /**
     * Exact width for the left pane before a separating vertical hinge in window coordinates,
     * clamped so neither pane ever collapses below 220dp.
     */
    val verticalHingeLeadingPaneWidthDp: Float?
        get() {
            if (!hasSeparatingVerticalHinge) return null
            val h = hinge ?: return null
            val maxLeading = max(220f, windowWidthDp - h.widthDp - 220f)
            return h.leftDp.coerceIn(220f, maxLeading)
        }

    /** Physical hinge gap in `dp` for vertical split panes (at least 12dp when separating). */
    val verticalHingeGapDp: Float
        get() = if (hasSeparatingVerticalHinge) max(hinge?.widthDp ?: 0f, 12f) else 0f

    /** Exact height for the upper pane above a horizontal hinge in Tabletop Mode. */
    val horizontalHingeTopPaneHeightDp: Float?
        get() {
            if (!hasSeparatingHorizontalHinge) return null
            val h = hinge ?: return null
            val maxTop = max(200f, windowHeightDp - h.heightDp - 160f)
            return h.topDp.coerceIn(200f, maxTop)
        }

    /** Physical hinge gap in `dp` for horizontal Tabletop split (at least 16dp when separating). */
    val horizontalHingeGapDp: Float
        get() = if (hasSeparatingHorizontalHinge) max(hinge?.heightDp ?: 0f, 16f) else 0f

    companion object {
        const val LAST_EDGE_PREF_KEY = "tabs.systemBarEdge"

        fun fromWindowDimensions(
            widthDp: Float,
            heightDp: Float,
            nativeMetrics: NativeWindowMetrics? = null,
            lastSystemBarEdge: SideEdge = SideEdge.LEADING,
        ): AdaptiveLayoutState {
            if (nativeMetrics != null) {
                return AdaptiveLayoutState(
                    windowWidthDp = nativeMetrics.widthDp,
                    windowHeightDp = nativeMetrics.heightDp,
                    horizontalSizeClass = nativeMetrics.horizontalSizeClass,
                    verticalSizeClass = nativeMetrics.verticalSizeClass,
                    systemBarEdge = nativeMetrics.systemBarEdge,
                    lastSystemBarEdge = nativeMetrics.systemBarEdge ?: lastSystemBarEdge,
                    safeInsetTopDp = nativeMetrics.safeInsetTopDp,
                    safeInsetBottomDp = nativeMetrics.safeInsetBottomDp,
                    safeInsetLeadingDp = nativeMetrics.safeInsetLeadingDp,
                    safeInsetTrailingDp = nativeMetrics.safeInsetTrailingDp,
                    foldPosture = nativeMetrics.foldPosture,
                    hinge = nativeMetrics.hinge,
                )
            }
            // Window-size-class derivation for Compose fallback (600dp threshold = Material3 Medium/Expanded)
            val hClass = if (widthDp >= 600f) WindowSizeClass.REGULAR else WindowSizeClass.COMPACT
            val vClass = if (heightDp >= 600f) WindowSizeClass.REGULAR else WindowSizeClass.COMPACT
            return AdaptiveLayoutState(
                windowWidthDp = widthDp,
                windowHeightDp = heightDp,
                horizontalSizeClass = hClass,
                verticalSizeClass = vClass,
                systemBarEdge = null,
                lastSystemBarEdge = lastSystemBarEdge,
                foldPosture = FoldPosture.FLAT,
                hinge = null,
            )
        }
    }
}

/**
 * Cross-platform bridge allowing iOS SwiftUI (`iOSApp.swift`) to stream native window metrics,
 * size classes, `toolbarVerticalEdge`, and outer `safeAreaInsets` into shared Compose Multiplatform.
 */
object AdaptiveLayoutBridge {
    private val _nativeMetrics = MutableStateFlow<NativeWindowMetrics?>(null)
    val nativeMetrics: StateFlow<NativeWindowMetrics?> = _nativeMetrics.asStateFlow()

    private val _lastSystemBarEdge = MutableStateFlow(SideEdge.LEADING)
    val lastSystemBarEdge: StateFlow<SideEdge> = _lastSystemBarEdge.asStateFlow()

    private var settingsRef: Settings? = null

    fun hydrate(settings: Settings) {
        settingsRef = settings
        val saved = settings.getStringOrNull(AdaptiveLayoutState.LAST_EDGE_PREF_KEY)
        if (saved == "trailing") {
            _lastSystemBarEdge.value = SideEdge.TRAILING
        } else if (saved == "leading") {
            _lastSystemBarEdge.value = SideEdge.LEADING
        }
    }

    /**
     * Callable directly from iOS Swift (`AdaptiveLayoutBridge.shared.updateFromIos(...)`).
     * @param horizontalRegular true when `horizontalSizeClass == .regular`
     * @param verticalRegular true when `verticalSizeClass == .regular`
     * @param systemBarEdgeName `"leading"`, `"trailing"`, or `null`
     */
    fun updateFromIos(
        widthDp: Double,
        heightDp: Double,
        horizontalRegular: Boolean,
        verticalRegular: Boolean,
        systemBarEdgeName: String?,
        safeTopDp: Double,
        safeBottomDp: Double,
        safeLeadingDp: Double,
        safeTrailingDp: Double,
    ) {
        val edge = when (systemBarEdgeName?.lowercase()) {
            "leading" -> SideEdge.LEADING
            "trailing" -> SideEdge.TRAILING
            else -> null
        }
        if (edge != null) {
            _lastSystemBarEdge.value = edge
            settingsRef?.putString(
                AdaptiveLayoutState.LAST_EDGE_PREF_KEY,
                if (edge == SideEdge.TRAILING) "trailing" else "leading",
            )
        }
        _nativeMetrics.value = NativeWindowMetrics(
            widthDp = widthDp.toFloat(),
            heightDp = heightDp.toFloat(),
            horizontalSizeClass = if (horizontalRegular) WindowSizeClass.REGULAR else WindowSizeClass.COMPACT,
            verticalSizeClass = if (verticalRegular) WindowSizeClass.REGULAR else WindowSizeClass.COMPACT,
            systemBarEdge = edge,
            safeInsetTopDp = safeTopDp.toFloat(),
            safeInsetBottomDp = safeBottomDp.toFloat(),
            safeInsetLeadingDp = safeLeadingDp.toFloat(),
            safeInsetTrailingDp = safeTrailingDp.toFloat(),
        )
    }

    /**
     * Callable from Android `MainActivity` whenever Jetpack WindowManager `WindowMetricsCalculator`
     * or `WindowInfoTracker.windowLayoutInfo` (`FoldingFeature`) updates.
     */
    fun updateFromAndroid(
        widthDp: Float,
        heightDp: Float,
        foldPosture: FoldPosture = FoldPosture.FLAT,
        hinge: HingeBoundsDp? = null,
    ) {
        if (widthDp <= 0f || heightDp <= 0f) return
        val hClass = if (widthDp >= 600f) WindowSizeClass.REGULAR else WindowSizeClass.COMPACT
        val vClass = if (heightDp >= 600f) WindowSizeClass.REGULAR else WindowSizeClass.COMPACT
        _nativeMetrics.value = NativeWindowMetrics(
            widthDp = widthDp,
            heightDp = heightDp,
            horizontalSizeClass = hClass,
            verticalSizeClass = vClass,
            systemBarEdge = null,
            foldPosture = foldPosture,
            hinge = hinge,
        )
    }

    fun clearForTesting() {
        _nativeMetrics.value = null
        _lastSystemBarEdge.value = SideEdge.LEADING
        settingsRef = null
    }
}

val LocalAdaptiveLayout = compositionLocalOf { AdaptiveLayoutState() }

@Composable
fun ProvideAdaptiveLayout(content: @Composable () -> Unit) {
    val nativeMetrics by AdaptiveLayoutBridge.nativeMetrics.collectAsState()
    val lastEdge by AdaptiveLayoutBridge.lastSystemBarEdge.collectAsState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthDp = maxWidth.value
        val heightDp = maxHeight.value
        val layoutState = remember(widthDp, heightDp, nativeMetrics, lastEdge) {
            AdaptiveLayoutState.fromWindowDimensions(
                widthDp = widthDp,
                heightDp = heightDp,
                nativeMetrics = nativeMetrics,
                lastSystemBarEdge = lastEdge,
            )
        }
        CompositionLocalProvider(LocalAdaptiveLayout provides layoutState) {
            content()
        }
    }
}

data class AdaptiveTabItem(
    val id: Int,
    val label: String,
    val icon: ImageVector,
)

/**
 * Vertical edge tab bar used on iPhone Duo (thumb-low, sharing the system status column in landscape)
 * and on iPad / Android Tablets & Foldables (top-aligned sidebar) (§4, §5).
 * Automatically collapses labels to icons-only when vertical space is too tight (`BoxWithConstraints`
 * equivalent of SwiftUI `ViewThatFits(in: .vertical)`).
 */
@Composable
fun AdaptiveVerticalTabBar(
    items: List<AdaptiveTabItem>,
    selectedId: Int,
    onSelect: (Int) -> Unit,
    layout: AdaptiveLayoutState = LocalAdaptiveLayout.current,
    modifier: Modifier = Modifier,
) {
    val edge = layout.sideTabEdge ?: SideEdge.LEADING
    val barWidth = layout.sideTabWidthDp.dp
    val topClearance = layout.sideTabTopClearanceDp.dp
    val sitsLow = layout.tabsSitLow

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = modifier
            .width(barWidth)
            .fillMaxHeight(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val barInsetsModifier = if (layout.tabsShareSystemColumn) {
                Modifier.navigationBarsPadding()
            } else {
                Modifier.statusBarsPadding().navigationBarsPadding()
            }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .then(barInsetsModifier)
                    .padding(
                        top = topClearance,
                        bottom = if (sitsLow) 16.dp else 8.dp,
                    ),
            ) {
                // Estimate height needed for labelled buttons (58dp each) vs icon-only (44dp each)
                val showLabels = maxHeight >= (items.size * 58).dp && barWidth >= 60.dp
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (sitsLow) Arrangement.Bottom else Arrangement.Top,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (showLabels) 4.dp else 2.dp),
                    ) {
                        items.forEach { item ->
                            val active = item.id == selectedId
                            Surface(
                                onClick = { onSelect(item.id) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(
                                        horizontal = if (showLabels) 6.dp else 10.dp,
                                        vertical = if (showLabels) (if (sitsLow) 5.dp else 8.dp) else 8.dp,
                                    ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp),
                                    )
                                    if (showLabels) {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Hairline divider facing the content pane (trailing on leading bar, leading on trailing bar)
            Box(
                modifier = Modifier
                    .align(if (edge == SideEdge.LEADING) Alignment.CenterEnd else Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(0.5.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

/**
 * Centers content within [ReadableWidth.Content] (840dp) on wide layouts while keeping
 * full-bleed background color reaching all edges (zero two-tone margins, §3a).
 */
@Composable
fun ReadableContentContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = ReadableWidth.Content,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            content = content,
        )
    }
}
