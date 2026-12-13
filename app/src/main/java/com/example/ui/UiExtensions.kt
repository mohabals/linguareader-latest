package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

data class CardFocusSource(
    val focusIndex: Int,
    val focusFraction: Float
) {
    fun focusOf(itemIndex: Int): Float = when (itemIndex) {
        focusIndex -> 1f - focusFraction
        focusIndex + 1 -> focusFraction
        else -> 0f
    }
}

/**
 * How far below the top of the list the focus line sits. Roughly one card, so
 * the focused card is the second one at rest instead of the card directly
 * under the reader header.
 */
val ReaderFocusLine: Dp = 170.dp

/**
 * One scroll-derived focus source per list, shared by every card in it.
 *
 * Each card used to run its own derived state that read the list's layout info
 * and searched the visible items for the first one, twice per card (once for
 * the scale/alpha effect, once for the card's depth). The list now works the
 * scroll fraction out once and each card derives its focus from that value.
 */
@Composable
fun rememberCardFocusSource(
    listState: LazyListState,
    focusLine: Dp = ReaderFocusLine
): State<CardFocusSource> {
    val linePx = with(LocalDensity.current) { focusLine.toPx() }
    return remember(listState, linePx) {
        derivedStateOf {
            val visible = listState.layoutInfo.visibleItemsInfo
            // The card that covers the focus line is the focused one. The line
            // sits a little way down from the top of the list so the focused
            // card is not pressed against the header: at rest the second card
            // is the raised one (Mohab, Dec 11).
            val atLine = visible.firstOrNull { it.offset <= linePx && it.offset + it.size > linePx }
                ?: visible.firstOrNull()
            if (atLine == null) {
                CardFocusSource(0, 0f)
            } else {
                val fraction = if (atLine.size > 0) {
                    ((linePx - atLine.offset).toFloat() / atLine.size).coerceIn(0f, 1f)
                } else {
                    0f
                }
                CardFocusSource(atLine.index, fraction)
            }
        }
    }
}

/**
 * How focused a card is, from 0 (one of the dimmed neighbours) to 1 (the card
 * on the focus line). The reader uses it for depth: the focused card sits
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
// (docs/design/glassy-design-system.md, section 6): the card on the focus line
// is the focused one, reaching 1.06 scale and full opacity, the cards
// around it sit at 0.94 scale and 0.45 alpha, and the focus crossfades from one
// card to the next over the focused card's scroll fraction.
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

/**
 * One card per swipe.
 *
 * A LazyColumn lets the finger drag the content as far as the finger travels and
 * then adds a fling on top of it, so one flick crossed two or three cards and the
 * focus went with it (Mohab, Dec 12: the raised card went #2, #3, #5, #8 across
 * one short clip). The list therefore stops handling the gesture itself and this
 * modifier turns one drag into exactly one card, landing that card on the focus
 * line.
 */
@Composable
fun rememberOneCardPager(listState: LazyListState, focusLine: Dp = ReaderFocusLine): Modifier {
    val scope = rememberCoroutineScope()
    val linePx = with(LocalDensity.current) { focusLine.roundToPx() }
    // The card the reader is on. Kept here rather than derived from the layout
    // each time: a step that is computed from a half-scrolled layout can skip a
    // card, which is exactly the defect this fixes.
    val current = remember(listState) { mutableIntStateOf(-1) }
    return remember(listState, linePx, scope) {
        Modifier.pointerInput(listState, linePx) {
            var total = 0f
            detectVerticalDragGestures(
                onDragStart = { total = 0f },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    total += dragAmount
                },
                onDragEnd = {
                    // The reader restores its saved position when it opens, so the
                    // first gesture must start from the card that is actually on
                    // the line, not from an assumed zero.
                    if (current.intValue < 0) {
                        val visible = listState.layoutInfo.visibleItemsInfo
                        current.intValue = visible
                            .firstOrNull { it.offset <= linePx && it.offset + it.size > linePx }
                            ?.index
                            ?: listState.firstVisibleItemIndex
                    }
                    android.util.Log.d("CardPager", "gesture total=${total} from=${current.intValue}")
                    if (kotlin.math.abs(total) > 40f) {
                        val last = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                        val next = (current.intValue + if (total < 0f) 1 else -1).coerceIn(0, last)
                        android.util.Log.d("CardPager", "step ${current.intValue} -> $next")
                        if (next != current.intValue) {
                            current.intValue = next
                            scope.launch {
                                // Land the target card on the focus line. The first
                                // flick after the reader opens used to move only a
                                // few pixels: the distance came from layout info that
                                // was still settling, so the step looked like a nudge.
                                // Scrolling to the item needs no current offset at
                                // all, and the correction after it reads the fresh
                                // layout, so the first flick lands like every other.
                                listState.animateScrollToItem(next)
                                val info = listState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.index == next }
                                if (info != null) {
                                    val delta = info.offset - linePx
                                    if (kotlin.math.abs(delta) > 2f) {
                                        listState.animateScrollBy(delta.toFloat())
                                    }
                                }
                            }
                        }
                    }
                    total = 0f
                },
                onDragCancel = { total = 0f }
            )
        }
    }
}

/**
 * Masks the band above the focus line.
 *
 * Cards scroll up through that band on their way out. Without a mask the card
 * above the focused one stays readable and is cut off right under the reader
 * header (Mohab, Dec 12). Drawn over the list's own content, so it needs no
 * layout change at the call site and it never takes a touch.
 */
fun Modifier.readerFocusScrim(background: Color, focusLine: Dp = ReaderFocusLine): Modifier =
    this.drawWithContent {
        drawContent()
        val linePx = focusLine.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                0f to background,
                0.85f to background,
                1f to background.copy(alpha = 0f),
                startY = 0f,
                endY = linePx
            ),
            size = Size(size.width, linePx)
        )
    }

/**
 * The edge above the focus line.
 *
 * A short fade from the card surface, so the card that just left is a dim,
 * clearly inactive sliver instead of a readable line or an empty band. Shared by
 * both reading modes and the wiki reader so the three surfaces look the same.
 */
@Composable
fun ReaderFocusScrim(modifier: Modifier = Modifier) {
    val surface = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ReaderFocusLine)
            .background(
                Brush.verticalGradient(
                    0f to surface,
                    0.6f to surface,
                    1f to surface.copy(alpha = 0f)
                )
            )
    )
}
