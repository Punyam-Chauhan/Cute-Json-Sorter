package com.beautifuljsonsorter.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollChromeControllerTest {

    @Test
    fun tracksFingerOneToOneAndClampsCleanlyWithinBounds() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val state = ScrollChromeState(scope = scope, defaultBottomHeightPx = 200f)
        state.updateTopHeight(400)

        assertEquals(0f, state.topOffsetPx, 0.01f)
        assertEquals(0f, state.bottomFraction, 0.01f)

        // Horizontal scroll never moves vertical chrome
        state.nestedScrollConnection.onPostScroll(
            consumed = Offset(-150f, 0f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput
        )
        assertEquals(0f, state.topOffsetPx, 0.01f)
        assertEquals(0f, state.bottomFraction, 0.01f)

        // Downward scroll (consumed.y < 0) slides top up 1:1 & advances bottom collapse proportionally
        state.nestedScrollConnection.onPostScroll(
            consumed = Offset(0f, -100f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput
        )
        assertEquals(-100f, state.topOffsetPx, 0.01f)
        assertEquals(0.5f, state.bottomFraction, 0.01f)

        // Overshoot down clamps cleanly at -topHeightPx and 1f
        state.nestedScrollConnection.onPostScroll(
            consumed = Offset(0f, -600f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput
        )
        assertEquals(-400f, state.topOffsetPx, 0.01f)
        assertEquals(1f, state.bottomFraction, 0.01f)

        // Upward scroll (consumed.y > 0) brings chrome back immediately
        state.nestedScrollConnection.onPostScroll(
            consumed = Offset(0f, 120f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput
        )
        assertEquals(-280f, state.topOffsetPx, 0.01f)
        assertTrue(state.bottomFraction < 1f)

        // Unconsumed overscroll does nothing
        val beforeTop = state.topOffsetPx
        val beforeBottom = state.bottomFraction
        state.nestedScrollConnection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, 300f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(beforeTop, state.topOffsetPx, 0.01f)
        assertEquals(beforeBottom, state.bottomFraction, 0.01f)

        state.showImmediately()
        assertEquals(0f, state.topOffsetPx, 0.01f)
        assertEquals(0f, state.bottomFraction, 0.01f)
    }

    @Test
    fun heightUpdatesPreserveCollapsedOrClampedState() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val state = ScrollChromeState(scope = scope, defaultBottomHeightPx = 180f)
        state.updateTopHeight(300)

        state.nestedScrollConnection.onPostScroll(
            consumed = Offset(0f, -300f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput
        )
        assertEquals(-300f, state.topOffsetPx, 0.01f)

        // When already collapsed and header grows (e.g. chip added), keep collapsed neatly
        state.updateTopHeight(360)
        assertEquals(-360f, state.topOffsetPx, 0.01f)
    }
}
