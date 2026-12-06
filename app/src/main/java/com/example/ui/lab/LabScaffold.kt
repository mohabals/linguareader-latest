package com.example.ui.lab

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Lab (Milestone 1) screen scaffold with a COLLAPSING large title.
 *
 * The screen owns its scroll container (LazyColumn / verticalScroll Column)
 * and passes its state in. The large title is placed by the screen as the
 * first item of that container via [LabLargeTitle]; this scaffold shows a
 * small centered title in a slim top bar once the content has scrolled.
 * The top bar always reserves its height so content never jumps.
 *
 * For screens whose scroll container is a staggered grid (Explore), pass no
 * state — the large title then stays fixed above the content.
 */
@Composable
fun LabScaffold(
    title: String,
    modifier: Modifier = Modifier,
    listState: LazyListState? = null,
    scrollState: ScrollState? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = labColors()
    val collapsed by remember(listState, scrollState) {
        derivedStateOf {
            when {
                listState != null ->
                    listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
                scrollState != null -> scrollState.value > 0
                else -> false
            }
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Slim top bar: always the same height; the small title fades in
        // once the large title has scrolled away.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(48.dp)
        ) {
            // The ColumnScope AnimatedVisibility overload is the one in scope
            // (we are inside the outer Column's content), but the immediate
            // receiver here is BoxScope, so call it on the outer Column's
            // scope explicitly.
            this@Column.AnimatedVisibility(
                visible = collapsed,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = title,
                    style = LabType.headline,
                    color = colors.label
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LabSpacing.s16),
                verticalAlignment = Alignment.CenterVertically
            ) {
                actions()
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

/**
 * The large (34sp) title, placed as the first item of the screen's scroll
 * container. It scrolls away naturally; [LabScaffold] shows the small title
 * in the top bar once it has.
 */
@Composable
fun LabLargeTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = LabType.largeTitle,
        color = labColors().label,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8)
    )
}
