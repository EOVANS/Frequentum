package com.trilink.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

@Composable
internal fun Modifier.tabStripDrag(
    pager: PagerState,
    enabled: Boolean,
    layoutDirection: LayoutDirection,
): Modifier {
    val stripWidth = remember { mutableIntStateOf(0) }
    // A slot on the strip represents a whole pager page.
    val scale = remember(pager) {
        {
            val width = stripWidth.intValue
            val pageSize = pager.layoutInfo.pageSize
            if (width > 0 && pageSize > 0) pageSize.toFloat() * RadioTab.entries.size / width else 1f
        }
    }
    val stripScroll = remember(pager, scale) {
        object : ScrollableState by pager {
            override fun dispatchRawDelta(delta: Float): Float {
                val ratio = scale()
                return pager.dispatchRawDelta(delta * ratio) / ratio
            }

            override suspend fun scroll(
                scrollPriority: MutatePriority,
                block: suspend ScrollScope.() -> Unit,
            ) {
                val ratio = scale()
                pager.scroll(scrollPriority) { block(scaledBy(ratio)) }
            }
        }
    }
    val stripFling = remember(pager, stripWidth) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val slotWidth = stripWidth.intValue.toFloat() / pager.pageCount
                if (slotWidth <= 0f) return initialVelocity

                val position = pager.currentPage + pager.currentPageOffsetFraction
                // A quick release biases the destination in the direction of the gesture.
                val velocityBias = (initialVelocity * 0.12f / slotWidth).coerceIn(-0.5f, 0.5f)
                val target = (position + velocityBias).roundToInt().coerceIn(0, pager.pageCount - 1)
                with(pager) { updateTargetPage(target) }

                // Animate from the exact released position, in the same units as the drag.
                val distance = (target - position) * slotWidth
                val releaseVelocity = initialVelocity.coerceIn(minOf(0f, distance * 8), maxOf(0f, distance * 8))
                var previous = 0f
                animate(
                    initialValue = 0f,
                    targetValue = distance,
                    initialVelocity = releaseVelocity,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                        visibilityThreshold = 0.1f,
                    ),
                ) { value, _ ->
                    scrollBy(value - previous)
                    previous = value
                }
                return 0f
            }
        }
    }
    return onSizeChanged { stripWidth.intValue = it.width }.scrollable(
        state = stripScroll,
        orientation = Orientation.Horizontal,
        enabled = enabled,
        flingBehavior = stripFling,
        reverseDirection = layoutDirection == LayoutDirection.Rtl,
    )
}

private fun ScrollScope.scaledBy(ratio: Float): ScrollScope =
    object : ScrollScope {
        override fun scrollBy(pixels: Float): Float = this@scaledBy.scrollBy(pixels * ratio) / ratio
    }
