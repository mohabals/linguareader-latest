package com.example.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs

fun Modifier.centerFocusEffect(
    itemIndex: Int,
    listState: LazyListState
): Modifier = this.composed {
    val scaleAndAlpha by remember(itemIndex, listState) {
        derivedStateOf {
            val firstVisibleIndex = listState.firstVisibleItemIndex
            val firstVisibleOffset = listState.firstVisibleItemScrollOffset
            
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            val firstVisibleItem = visibleItems.find { it.index == firstVisibleIndex }
            val firstVisibleSize = firstVisibleItem?.size ?: 1
            
            val fraction = if (firstVisibleSize > 0) {
                (firstVisibleOffset.toFloat() / firstVisibleSize).coerceIn(0f, 1f)
            } else {
                0f
            }
            
            when {
                itemIndex < firstVisibleIndex -> {
                    Pair(0.97f, 0.7f)
                }
                itemIndex == firstVisibleIndex -> {
                    val progress = 1f - fraction
                    val alpha = 0.7f + progress * 0.3f
                    val scale = 0.97f + progress * 0.03f
                    Pair(scale, alpha)
                }
                itemIndex == firstVisibleIndex + 1 -> {
                    val progress = fraction
                    val alpha = 0.7f + progress * 0.3f
                    val scale = 0.97f + progress * 0.03f
                    Pair(scale, alpha)
                }
                else -> {
                    Pair(0.97f, 0.7f)
                }
            }
        }
    }
    
    this.graphicsLayer {
        scaleX = scaleAndAlpha.first
        scaleY = scaleAndAlpha.first
        alpha = scaleAndAlpha.second
    }
}
