package com.adventdigital.hisword.ui.layout

import com.russhwolf.settings.Settings
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AdaptiveLayoutTest {

    @AfterTest
    fun tearDown() {
        AdaptiveLayoutBridge.clearForTesting()
    }

    @Test
    fun compactIphoneKeepsFloatingBottomPillAndPhoneLayout() {
        val state = AdaptiveLayoutState(
            windowWidthDp = 390f,
            windowHeightDp = 844f,
            horizontalSizeClass = WindowSizeClass.COMPACT,
            verticalSizeClass = WindowSizeClass.REGULAR,
            systemBarEdge = null,
        )

        assertFalse(state.isWideLayout)
        assertFalse(state.usesVerticalTabBar)
        assertNull(state.sideTabEdge)
        assertFalse(state.tabsSitLow)
        assertFalse(state.tabsShareSystemColumn)
        assertEquals(0f, state.columnSideInsetDp)
        assertEquals(120f, state.readerTabBarClearanceDp)
        assertEquals(390f, state.contentWidthDp)
    }

    @Test
    fun narrowIpadSplitViewStaysCompactPhoneLayout() {
        val state = AdaptiveLayoutState(
            windowWidthDp = 375f,
            windowHeightDp = 1024f,
            horizontalSizeClass = WindowSizeClass.COMPACT,
            verticalSizeClass = WindowSizeClass.REGULAR,
            systemBarEdge = null,
        )

        assertFalse(state.isWideLayout)
        assertFalse(state.usesVerticalTabBar)
        assertNull(state.sideTabEdge)
    }

    @Test
    fun ipadFullScreenUsesWideLayoutLeadingTopSidebarAndReadableColumn() {
        val state = AdaptiveLayoutState(
            windowWidthDp = 1366f,
            windowHeightDp = 1024f,
            horizontalSizeClass = WindowSizeClass.REGULAR,
            verticalSizeClass = WindowSizeClass.REGULAR,
            systemBarEdge = null,
            lastSystemBarEdge = SideEdge.LEADING,
        )

        assertTrue(state.isWideLayout)
        assertTrue(state.usesVerticalTabBar)
        assertEquals(SideEdge.LEADING, state.sideTabEdge)
        assertFalse(state.tabsSitLow)
        assertFalse(state.tabsShareSystemColumn)
        assertEquals(76f, state.sideTabWidthDp)
        assertEquals(12f, state.sideTabTopClearanceDp)
        assertEquals(1290f, state.contentWidthDp)
        assertEquals((1290f - ReadableWidth.CONTENT_DP) / 2f, state.columnSideInsetDp)
        assertEquals(40f, state.readerTabBarClearanceDp)
    }

    @Test
    fun iphoneDuoOuterCompactDisplayFollowsSystemEdgeAndSitsLow() {
        val state = AdaptiveLayoutState(
            windowWidthDp = 390f,
            windowHeightDp = 844f,
            horizontalSizeClass = WindowSizeClass.COMPACT,
            verticalSizeClass = WindowSizeClass.REGULAR,
            systemBarEdge = SideEdge.TRAILING,
            safeInsetTrailingDp = 0f,
        )

        // Outer Duo display is compact -> Bookmarks stays plain list (not split view)
        assertFalse(state.isWideLayout)
        assertTrue(state.usesVerticalTabBar)
        assertEquals(SideEdge.TRAILING, state.sideTabEdge)
        assertTrue(state.tabsSitLow)
        assertFalse(state.tabsShareSystemColumn)
        assertEquals(76f, state.sideTabWidthDp)
        assertEquals(12f, state.sideTabTopClearanceDp)
    }

    @Test
    fun iphoneDuoLandscapeSharesSystemColumnWith96ptTopClearance() {
        val state = AdaptiveLayoutState(
            windowWidthDp = 852f,
            windowHeightDp = 393f,
            horizontalSizeClass = WindowSizeClass.REGULAR,
            verticalSizeClass = WindowSizeClass.COMPACT,
            systemBarEdge = SideEdge.TRAILING,
            safeInsetTrailingDp = 62f,
        )

        assertFalse(state.isWideLayout) // vertical size class is compact
        assertTrue(state.usesVerticalTabBar)
        assertEquals(SideEdge.TRAILING, state.sideTabEdge)
        assertTrue(state.tabsSitLow)
        assertTrue(state.tabsShareSystemColumn)
        assertEquals(62f, state.tabEdgeInsetDp)
        assertEquals(62f, state.sideTabWidthDp)
        assertEquals(96f, state.sideTabTopClearanceDp)
        assertEquals(790f, state.contentWidthDp)
    }

    @Test
    fun iphoneDuoLandscapeEnforcesMinimum60dpSharedColumnWidth() {
        val state = AdaptiveLayoutState(
            windowWidthDp = 852f,
            windowHeightDp = 393f,
            horizontalSizeClass = WindowSizeClass.COMPACT,
            verticalSizeClass = WindowSizeClass.COMPACT,
            systemBarEdge = SideEdge.LEADING,
            safeInsetLeadingDp = 48f,
        )

        assertTrue(state.tabsShareSystemColumn)
        assertEquals(60f, state.sideTabWidthDp)
        assertEquals(96f, state.sideTabTopClearanceDp)
    }

    @Test
    fun iphoneDuoOpenPortraitPreservesLastSystemBarEdgeWithoutJumping() {
        val settings = InMemorySettings()
        AdaptiveLayoutBridge.hydrate(settings)

        // First pose: Duo closed/landscape on trailing edge -> persisted
        AdaptiveLayoutBridge.updateFromIos(
            widthDp = 390.0,
            heightDp = 844.0,
            horizontalRegular = false,
            verticalRegular = true,
            systemBarEdgeName = "trailing",
            safeTopDp = 59.0,
            safeBottomDp = 34.0,
            safeLeadingDp = 0.0,
            safeTrailingDp = 0.0,
        )
        assertEquals("trailing", settings.getStringOrNull(AdaptiveLayoutState.LAST_EDGE_PREF_KEY))

        // Second pose: Duo open in portrait (regular x regular, systemBarEdge = nil)
        AdaptiveLayoutBridge.updateFromIos(
            widthDp = 840.0,
            heightDp = 1100.0,
            horizontalRegular = true,
            verticalRegular = true,
            systemBarEdgeName = null,
            safeTopDp = 24.0,
            safeBottomDp = 20.0,
            safeLeadingDp = 0.0,
            safeTrailingDp = 0.0,
        )
        val openState = AdaptiveLayoutState.fromWindowDimensions(
            widthDp = 840f,
            heightDp = 1100f,
            nativeMetrics = AdaptiveLayoutBridge.nativeMetrics.value,
            lastSystemBarEdge = AdaptiveLayoutBridge.lastSystemBarEdge.value,
        )

        assertTrue(openState.isWideLayout)
        assertTrue(openState.usesVerticalTabBar)
        assertEquals(SideEdge.TRAILING, openState.sideTabEdge)
        assertFalse(openState.tabsSitLow)
    }

    @Test
    fun safeFallbackTextWidthIsNeverUnboundedOrZero() {
        val giantTablet = AdaptiveLayoutState(
            windowWidthDp = 2560f,
            windowHeightDp = 1600f,
            horizontalSizeClass = WindowSizeClass.REGULAR,
            verticalSizeClass = WindowSizeClass.REGULAR,
        )
        assertEquals(ReadableWidth.TEXT_DP - 60f, giantTablet.safeFallbackTextWidthDp)

        val tinyWindow = AdaptiveLayoutState(
            windowWidthDp = 220f,
            windowHeightDp = 400f,
            horizontalSizeClass = WindowSizeClass.COMPACT,
            verticalSizeClass = WindowSizeClass.COMPACT,
        )
        assertEquals(200f, tinyWindow.safeFallbackTextWidthDp)
    }

    @Test
    fun composeWindowFallbackDetectsAndroidTabletAndPhoneCleanly() {
        val phone = AdaptiveLayoutState.fromWindowDimensions(widthDp = 411f, heightDp = 915f)
        assertFalse(phone.isWideLayout)
        assertFalse(phone.usesVerticalTabBar)

        val tablet = AdaptiveLayoutState.fromWindowDimensions(widthDp = 1280f, heightDp = 800f)
        assertTrue(tablet.isWideLayout)
        assertTrue(tablet.usesVerticalTabBar)
        assertEquals(SideEdge.LEADING, tablet.sideTabEdge)

        val unfoldedFoldable = AdaptiveLayoutState.fromWindowDimensions(widthDp = 841f, heightDp = 701f)
        assertTrue(unfoldedFoldable.isWideLayout)
        assertTrue(unfoldedFoldable.usesVerticalTabBar)
    }

    // ---- Android Foldable Postures (Book Mode, Tabletop Mode, Folded Cover, Split-Screen) ----

    @Test
    fun androidFoldableCoverDisplayKeepsCompactPhoneLayout() {
        AdaptiveLayoutBridge.updateFromAndroid(
            widthDp = 360f,
            heightDp = 800f,
            foldPosture = FoldPosture.FLAT,
            hinge = null,
        )
        val state = AdaptiveLayoutState.fromWindowDimensions(
            widthDp = 360f,
            heightDp = 800f,
            nativeMetrics = AdaptiveLayoutBridge.nativeMetrics.value,
        )

        assertFalse(state.isWideLayout)
        assertFalse(state.usesVerticalTabBar)
        assertFalse(state.isBookMode)
        assertFalse(state.isTabletopMode)
        assertFalse(state.hasSeparatingVerticalHinge)
        assertEquals(0f, state.verticalHingeGapDp)
        assertEquals(120f, state.readerTabBarClearanceDp)
    }

    @Test
    fun androidFoldableBookModeAlignsSplitPanesAroundVerticalHinge() {
        val hinge = HingeBoundsDp(
            leftDp = 408f,
            topDp = 0f,
            rightDp = 432f,
            bottomDp = 701f,
            orientation = HingeOrientation.VERTICAL,
            isSeparating = true,
            isOccluding = true,
        )
        AdaptiveLayoutBridge.updateFromAndroid(
            widthDp = 840f,
            heightDp = 701f,
            foldPosture = FoldPosture.BOOK,
            hinge = hinge,
        )
        val state = AdaptiveLayoutState.fromWindowDimensions(
            widthDp = 840f,
            heightDp = 701f,
            nativeMetrics = AdaptiveLayoutBridge.nativeMetrics.value,
        )

        assertTrue(state.isWideLayout)
        assertTrue(state.isBookMode)
        assertFalse(state.isTabletopMode)
        assertTrue(state.hasSeparatingVerticalHinge)
        assertEquals(408f, state.verticalHingeLeadingPaneWidthDp)
        assertEquals(24f, state.verticalHingeGapDp)
        assertEquals(40f, state.readerTabBarClearanceDp)
    }

    @Test
    fun androidFoldableTabletopModeSplitsTopReadingAndBottomDeckAroundHorizontalHinge() {
        val hinge = HingeBoundsDp(
            leftDp = 0f,
            topDp = 390f,
            rightDp = 701f,
            bottomDp = 414f,
            orientation = HingeOrientation.HORIZONTAL,
            isSeparating = true,
            isOccluding = true,
        )
        AdaptiveLayoutBridge.updateFromAndroid(
            widthDp = 701f,
            heightDp = 804f,
            foldPosture = FoldPosture.TABLETOP,
            hinge = hinge,
        )
        val state = AdaptiveLayoutState.fromWindowDimensions(
            widthDp = 701f,
            heightDp = 804f,
            nativeMetrics = AdaptiveLayoutBridge.nativeMetrics.value,
        )

        assertTrue(state.isWideLayout)
        assertTrue(state.isTabletopMode)
        assertFalse(state.isBookMode)
        assertTrue(state.hasSeparatingHorizontalHinge)
        assertEquals(390f, state.horizontalHingeTopPaneHeightDp)
        assertEquals(24f, state.horizontalHingeGapDp)
    }

    @Test
    fun androidSplitScreenNarrowWindowOnFoldableStaysCompact() {
        AdaptiveLayoutBridge.updateFromAndroid(
            widthDp = 410f,
            heightDp = 701f,
            foldPosture = FoldPosture.FLAT,
            hinge = null,
        )
        val state = AdaptiveLayoutState.fromWindowDimensions(
            widthDp = 410f,
            heightDp = 701f,
            nativeMetrics = AdaptiveLayoutBridge.nativeMetrics.value,
        )

        assertFalse(state.isWideLayout)
        assertFalse(state.usesVerticalTabBar)
        assertNull(state.verticalHingeLeadingPaneWidthDp)
        assertNull(state.horizontalHingeTopPaneHeightDp)
    }

    @Test
    fun androidZeroWidthNonOccludingCreaseStillEnforcesMinimumHingeGap() {
        val zeroWidthFold = HingeBoundsDp(
            leftDp = 420f,
            topDp = 0f,
            rightDp = 420f,
            bottomDp = 700f,
            orientation = HingeOrientation.VERTICAL,
            isSeparating = true,
            isOccluding = false,
        )
        val state = AdaptiveLayoutState(
            windowWidthDp = 840f,
            windowHeightDp = 700f,
            horizontalSizeClass = WindowSizeClass.REGULAR,
            verticalSizeClass = WindowSizeClass.REGULAR,
            foldPosture = FoldPosture.BOOK,
            hinge = zeroWidthFold,
        )

        assertTrue(state.hasSeparatingVerticalHinge)
        assertEquals(12f, state.verticalHingeGapDp)
        assertEquals(420f, state.verticalHingeLeadingPaneWidthDp)
    }

    private class InMemorySettings : Settings {
        private val data = mutableMapOf<String, Any>()
        override val keys: Set<String> get() = data.keys
        override val size: Int get() = data.size
        override fun clear() = data.clear()
        override fun remove(key: String) { data.remove(key) }
        override fun hasKey(key: String): Boolean = data.containsKey(key)
        override fun putInt(key: String, value: Int) { data[key] = value }
        override fun getInt(key: String, defaultValue: Int): Int = data[key] as? Int ?: defaultValue
        override fun getIntOrNull(key: String): Int? = data[key] as? Int
        override fun putLong(key: String, value: Long) { data[key] = value }
        override fun getLong(key: String, defaultValue: Long): Long = data[key] as? Long ?: defaultValue
        override fun getLongOrNull(key: String): Long? = data[key] as? Long
        override fun putString(key: String, value: String) { data[key] = value }
        override fun getString(key: String, defaultValue: String): String = data[key] as? String ?: defaultValue
        override fun getStringOrNull(key: String): String? = data[key] as? String
        override fun putFloat(key: String, value: Float) { data[key] = value }
        override fun getFloat(key: String, defaultValue: Float): Float = data[key] as? Float ?: defaultValue
        override fun getFloatOrNull(key: String): Float? = data[key] as? Float
        override fun putDouble(key: String, value: Double) { data[key] = value }
        override fun getDouble(key: String, defaultValue: Double): Double = data[key] as? Double ?: defaultValue
        override fun getDoubleOrNull(key: String): Double? = data[key] as? Double
        override fun putBoolean(key: String, value: Boolean) { data[key] = value }
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = data[key] as? Boolean ?: defaultValue
        override fun getBooleanOrNull(key: String): Boolean? = data[key] as? Boolean
    }
}
