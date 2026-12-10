package com.example.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow

/**
 * Hides the bottom bar while the list scrolls forward and brings it back as soon
 * as the list scrolls back, which is how Material's hide-on-scroll behaves. It
 * also brings the bar back at the top of the list, so it can never be lost, and
 * it ignores movement under a few pixels so a jittery finger does not flicker it.
 *
 * The screens own their list state, so each one calls this with its own state and
 * the host keeps a single [onHiddenChange] flag for the bar.
 */
@Composable
fun HideBottomBarOnScroll(
    state: LazyListState,
    onHiddenChange: (Boolean) -> Unit
) {
    LaunchedEffect(state) {
        var hidden = false
        var lastIndex = state.firstVisibleItemIndex
        var lastOffset = state.firstVisibleItemScrollOffset
        snapshotFlow {
            Triple(
                state.isScrollInProgress,
                state.firstVisibleItemIndex,
                state.firstVisibleItemScrollOffset
            )
        }.collect { (scrolling, index, offset) ->
            val moved = (index - lastIndex) * 10_000 + (offset - lastOffset)
            lastIndex = index
            lastOffset = offset
            if (!scrolling) return@collect
            when {
                index == 0 && offset == 0 && hidden -> {
                    hidden = false
                    onHiddenChange(false)
                }
                moved > 8 && !hidden -> {
                    hidden = true
                    onHiddenChange(true)
                }
                moved < -8 && hidden -> {
                    hidden = false
                    onHiddenChange(false)
                }
            }
        }
    }
}
