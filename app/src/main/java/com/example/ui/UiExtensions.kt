package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

// DS PR 9 (ds-9-stock-m3) removed this effect to keep the reader on stock M3.
// Restored on Dec 10 at Mohab's request, with the numbers from the June build
// (docs/design/glassy-design-system.md, section 6): the card at the top of the
// list is the focused one, reaching 1.06 scale and full opacity, the cards
// around it sit at 0.94 scale and 0.45 alpha, and the focus crossfades from one
// card to the next over the top card's scroll fraction.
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
                itemIndex < firstVisibleIndex -> Pair(0.94f, 0.45f)
                itemIndex == firstVisibleIndex -> {
                    val progress = 1f - fraction
                    Pair(0.94f + progress * 0.12f, 0.45f + progress * 0.55f)
                }
                itemIndex == firstVisibleIndex + 1 -> {
                    val progress = fraction
                    Pair(0.94f + progress * 0.12f, 0.45f + progress * 0.55f)
                }
                else -> Pair(0.94f, 0.45f)
            }
        }
    }

    this.graphicsLayer {
        scaleX = scaleAndAlpha.first
        scaleY = scaleAndAlpha.first
        alpha = scaleAndAlpha.second
    }
}

/**
 * How focused a card is, from 0 (one of the dimmed neighbours) to 1 (the card
 * at the top of the list). The reader uses it for depth: the focused card sits
 * raised, its neighbours sit flat, and the two crossfade over the same scroll
 * fraction the scale/alpha effect uses.
 */
@Composable
fun rememberCardFocusFraction(itemIndex: Int, listState: LazyListState): Float {
    val fraction by remember(itemIndex, listState) {
        derivedStateOf {
            val firstVisibleIndex = listState.firstVisibleItemIndex
            val firstVisibleOffset = listState.firstVisibleItemScrollOffset
            val firstVisibleItem = listState.layoutInfo.visibleItemsInfo
                .find { it.index == firstVisibleIndex }
            val firstVisibleSize = firstVisibleItem?.size ?: 1
            val scrolled = if (firstVisibleSize > 0) {
                (firstVisibleOffset.toFloat() / firstVisibleSize).coerceIn(0f, 1f)
            } else {
                0f
            }
            when (itemIndex) {
                firstVisibleIndex -> 1f - scrolled
                firstVisibleIndex + 1 -> scrolled
                else -> 0f
            }
        }
    }
    return fraction
}

/**
 * Header shared by the auth screens: the app mark in a primary-container
 * disc, the app name in the design system's display face, and one line of
 * subtitle. Must be called inside DesignSystemTheme, which is what supplies
 * the display typography and the design colours.
 */
@Composable
fun AuthHeader(title: String, subtitle: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.MenuBook,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

data class CardFocusSource(
    val firstVisibleIndex: Int,
    val scrolledFraction: Float
) {
    fun focusOf(itemIndex: Int): Float = when (itemIndex) {
        firstVisibleIndex -> 1f - scrolledFraction
        firstVisibleIndex + 1 -> scrolledFraction
        else -> 0f
    }
}

/**
 * One scroll-derived focus source per list, shared by every card in it.
 *
 * Each card used to run its own derived state that read the list's layout info
 * and searched the visible items for the first one, twice per card (once for
 * the scale/alpha effect, once for the card's depth). The list now works the
 * scroll fraction out once and each card derives its focus from that value.
 */
@Composable
fun rememberCardFocusSource(listState: LazyListState): State<CardFocusSource> =
    remember(listState) {
        derivedStateOf {
            val firstIndex = listState.firstVisibleItemIndex
            val firstVisibleItem = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == firstIndex }
            val firstVisibleSize = firstVisibleItem?.size ?: 1
            val scrolled = if (firstVisibleSize > 0) {
                (listState.firstVisibleItemScrollOffset.toFloat() / firstVisibleSize)
                    .coerceIn(0f, 1f)
            } else {
                0f
            }
            CardFocusSource(firstIndex, scrolled)
        }
    }

/**
 * How focused a card is, from 0 (one of the dimmed neighbours) to 1 (the card
 * at the top of the list). The reader uses it for depth: the focused card sits
 * raised, its neighbours sit flat, and the two crossfade over the same scroll
 * fraction the scale/alpha effect uses.
 */
@Composable
fun rememberCardFocusFraction(source: State<CardFocusSource>, itemIndex: Int): Float {
    val fraction by remember(itemIndex, source) {
        derivedStateOf { source.value.focusOf(itemIndex) }
    }
    return fraction
}

// DS PR 9 (ds-9-stock-m3) removed this effect to keep the reader on stock M3.
// Restored on Dec 10 at Mohab's request, with the numbers from the June build
// (docs/design/glassy-design-system.md, section 6): the card at the top of the
// list is the focused one, reaching 1.06 scale and full opacity, the cards
// around it sit at 0.94 scale and 0.45 alpha, and the focus crossfades from one
// card to the next over the top card's scroll fraction.
//
// The fraction is read inside the layer block, in the draw phase, so scrolling
// updates scale and alpha without recomposing the card.
fun Modifier.centerFocusEffect(
    source: State<CardFocusSource>,
    itemIndex: Int
): Modifier = this.graphicsLayer {
    val focus = source.value.focusOf(itemIndex)
    val scale = 0.94f + focus * 0.12f
    scaleX = scale
    scaleY = scale
    alpha = 0.45f + focus * 0.55f
}
