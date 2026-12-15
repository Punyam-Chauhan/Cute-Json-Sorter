package com.beautifuljsonsorter.ui.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Finger-tracked, zero-recomposition dynamic scroll chrome controller.
 *
 * State floats ([topOffsetPx], [bottomFraction]) are intended to be read strictly inside layout
 * placement ([layoutTranslationY]) or GPU draw lambdas ([graphicsLayer]), so scrolling and snapping
 * never recompose screens or trigger sibling relayouts.
 */
@Stable
class ScrollChromeState(
    private val scope: CoroutineScope,
    defaultBottomHeightPx: Float
) {
    var topHeightPx by mutableFloatStateOf(0f)
        private set

    var bottomHeightPx by mutableFloatStateOf(defaultBottomHeightPx.coerceAtLeast(120f))
        private set

    /** Ranges cleanly from 0f (shown) down to -topHeightPx (hidden off top). */
    var topOffsetPx by mutableFloatStateOf(0f)
        private set

    /** Normalized [0f .. 1f]: 0f = bottom bar shown, 1f = bottom bar hidden off bottom. */
    var bottomFraction by mutableFloatStateOf(0f)
        private set

    val topCollapseFraction: Float
        get() = if (topHeightPx <= 1f) bottomFraction else (-topOffsetPx / topHeightPx).coerceIn(0f, 1f)

    var canScrollBackwardProvider: () -> Boolean = { true }

    private var snapJob: Job? = null
    private var lastDy: Float = 0f

    fun updateTopHeight(heightPx: Int) {
        if (heightPx <= 0) return
        val newH = heightPx.toFloat()
        val oldH = topHeightPx
        topHeightPx = newH
        if (oldH > 1f) {
            val wasCollapsed = -topOffsetPx >= oldH - 2f
            topOffsetPx = if (wasCollapsed) -newH else topOffsetPx.coerceIn(-newH, 0f)
        }
    }

    fun updateBottomHeight(heightPx: Int) {
        if (heightPx > 0) {
            bottomHeightPx = heightPx.toFloat().coerceAtLeast(120f)
        }
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput && abs(available.y) > 0.5f) {
                snapJob?.cancel()
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            val dy = consumed.y
            if (abs(dy) < 0.25f) return Offset.Zero

            lastDy = dy
            snapJob?.cancel()

            val maxTop = topHeightPx
            if (maxTop > 1f) {
                topOffsetPx = (topOffsetPx + dy).coerceIn(-maxTop, 0f)
            }
            bottomFraction = (bottomFraction - dy / bottomHeightPx).coerceIn(0f, 1f)
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            snapToNearestState(velocityY = available.y)
            return Velocity.Zero
        }
    }

    fun showImmediately() {
        snapJob?.cancel()
        lastDy = 0f
        topOffsetPx = 0f
        bottomFraction = 0f
    }

    fun animateToOpen() {
        if (topOffsetPx == 0f && bottomFraction == 0f) return
        launchSnapTo(targetClosed = false)
    }

    private fun snapToNearestState(velocityY: Float) {
        if (!canScrollBackwardProvider()) {
            launchSnapTo(targetClosed = false)
            return
        }
        val progress = if (topHeightPx > 1f) topCollapseFraction else bottomFraction
        if (progress <= 0.001f || progress >= 0.999f) return

        val shouldClose = when {
            velocityY > 350f -> false
            velocityY < -350f -> true
            lastDy > 0.5f -> progress >= 0.72f
            lastDy < -0.5f -> progress >= 0.28f
            else -> progress >= 0.5f
        }
        launchSnapTo(targetClosed = shouldClose)
    }

    private fun launchSnapTo(targetClosed: Boolean) {
        snapJob?.cancel()
        val startTop = topOffsetPx
        val endTop = if (targetClosed) -topHeightPx else 0f
        val startBottom = bottomFraction
        val endBottom = if (targetClosed) 1f else 0f

        snapJob = scope.launch {
            AnimationState(0f).animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
            ) {
                val t = value
                if (topHeightPx > 1f) {
                    topOffsetPx = startTop + (endTop - startTop) * t
                }
                bottomFraction = startBottom + (endBottom - startBottom) * t
            }
            topOffsetPx = endTop
            bottomFraction = endBottom
        }
    }
}

/**
 * Translates visuals and touch hit-testing bounds during layout placement only,
 * reading [offsetPxProvider] without forcing recomposition or sibling re-measurement.
 */
fun Modifier.layoutTranslationY(offsetPxProvider: () -> Int): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        placeable.placeRelative(0, offsetPxProvider())
    }
}

@Composable
fun rememberScrollChromeState(defaultBottomClearance: Dp = 80.dp): ScrollChromeState {
    val scope = rememberCoroutineScope()
    val defaultBottomPx = with(LocalDensity.current) { defaultBottomClearance.toPx() }
    return remember(scope, defaultBottomPx) {
        ScrollChromeState(scope = scope, defaultBottomHeightPx = defaultBottomPx)
    }
}
