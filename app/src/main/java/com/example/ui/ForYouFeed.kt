package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.model.FeedArticle
import com.example.ui.lab.LabSpacing
import com.example.ui.lab.LabSpring
import com.example.ui.lab.LabType
import com.example.ui.lab.labColors
import com.example.ui.lab.rememberLabHaptics
import com.example.ui.lab.LabRadius
import com.example.ui.lab.labTouchTarget
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.flow.collect

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ForYouFeed(viewModel: ReaderViewModel, onOpenArticle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = labColors()
    val haptics = rememberLabHaptics()
    val feedArticles by viewModel.feedArticles.collectAsStateWithLifecycle()
    val feedSelectedTopic by viewModel.feedSelectedTopic.collectAsStateWithLifecycle()
    val feedIsLoading by viewModel.feedIsLoading.collectAsStateWithLifecycle()
    val feedIsRefreshing by viewModel.feedIsRefreshing.collectAsStateWithLifecycle()
    val feedIsLoadingMore by viewModel.feedIsLoadingMore.collectAsStateWithLifecycle()
    val feedError by viewModel.feedError.collectAsStateWithLifecycle()
    val feedHasMore by viewModel.feedHasMore.collectAsStateWithLifecycle()
    val feedLanguage by viewModel.feedLanguage.collectAsStateWithLifecycle()
    val interests by viewModel.interests.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUserFlow.collectAsStateWithLifecycle()
    val offlineArticles by viewModel.offlineArticles.collectAsStateWithLifecycle()
    val recentSearchHistory by viewModel.recentSearchHistory.collectAsStateWithLifecycle()

    // Capture the error in a plain local val: feedError is a delegated
    // property (by collectAsStateWithLifecycle), so the compiler cannot
    // smart-cast it to non-null after a null check.
    val feedErrorMessage = feedError

    val profileTargetName = currentUser?.targetLanguage

    LaunchedEffect(Unit) {
        viewModel.loadFeed()
    }

    LaunchedEffect(profileTargetName) {
        if (profileTargetName != null) {
            viewModel.loadFeed()
        }
    }

    val gridState = rememberLazyStaggeredGridState()

    LaunchedEffect(gridState) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { lastIndex ->
                if (lastIndex != null &&
                    lastIndex >= feedArticles.size - 4 &&
                    feedArticles.isNotEmpty() &&
                    !feedIsLoading &&
                    !feedIsRefreshing &&
                    !feedIsLoadingMore &&
                    feedHasMore
                ) {
                    viewModel.loadMoreFeed()
                }
            }
    }

    val topics = listOf("All") + interests

    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LabSpacing.s16)
        ) {
            Text(
                text = "For you",
                style = LabType.title2,
                color = colors.label
            )
            // Lab only: a small "Demo mode" chip in the header row. It sits
            // inline (no banner, nothing pushed down) so the feed keeps its
            // layout; main never shows it.
            if (BuildConfig.IS_LAB_BUILD) {
                Spacer(modifier = Modifier.width(LabSpacing.s8))
                Surface(
                    color = colors.fill,
                    shape = RoundedCornerShape(LabRadius.s8)
                ) {
                    Text(
                        text = "Demo mode",
                        style = LabType.caption1,
                        color = colors.secondaryLabel,
                        modifier = Modifier.padding(
                            horizontal = LabSpacing.s8,
                            vertical = LabSpacing.s4
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = {
                    haptics.tap()
                    viewModel.refreshFeed()
                },
                modifier = Modifier.labTouchTarget()
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh feed",
                    tint = colors.secondaryLabel
                )
            }
        }

        Spacer(modifier = Modifier.height(LabSpacing.s8))

        // Topic chips: a single scrollable row. A fade at the right edge
        // signals that it scrolls — without it the row reads as clipped.
        Box(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                contentPadding = PaddingValues(horizontal = LabSpacing.s16),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("feed_topic_chips")
            ) {
                items(topics, key = { it }, contentType = { "topicChip" }) { topic ->
                    val selected = topic == feedSelectedTopic
                    val chipBackground by animateColorAsState(
                        targetValue = if (selected) colors.systemBlue else colors.card,
                        animationSpec = LabSpring.snappy<Color>(),
                        label = "topicChipBackground"
                    )
                    val chipTextColor by animateColorAsState(
                        targetValue = if (selected) Color.White else colors.label,
                        animationSpec = LabSpring.snappy<Color>(),
                        label = "topicChipText"
                    )
                    Surface(
                        color = chipBackground,
                        shape = RoundedCornerShape(LabRadius.s20),
                        modifier = Modifier
                            .labTouchTarget()
                            .semantics { contentDescription = "Topic $topic" }
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    haptics.tap()
                                    viewModel.selectFeedTopic(topic)
                                }
                            )
                    ) {
                        Text(
                            text = topic,
                            style = LabType.subheadline.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                            color = chipTextColor,
                            modifier = Modifier.padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8)
                        )
                    }
                }
            }
            // Right-edge fade: transparent -> page background, so the last
            // visible chip dissolves instead of being cut off mid-chip.
            // Bounded height (48dp, the chip row height) — fillMaxHeight()
            // here made the chips-row Box take the whole remaining column
            // height, leaving the content Box below it with zero height
            // (the blank Explore: grid measured 1080 x 0).
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(48.dp)
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                colors.background.copy(alpha = 0f),
                                colors.background
                            )
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(LabSpacing.s8))

        PullToRefreshBox(
            isRefreshing = feedIsRefreshing,
            onRefresh = { viewModel.refreshFeed() },
            state = rememberPullToRefreshState(),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (feedIsLoading && feedArticles.isEmpty()) {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    verticalItemSpacing = LabSpacing.s8,
                    horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                    // Top padding: the grid sits below the fixed topic-chips
                    // row, so the first row must start clear of the chips —
                    // without it the first card's title/cover slides under
                    // the chips and reads as clipped.
                    contentPadding = PaddingValues(
                        start = LabSpacing.s16,
                        top = LabSpacing.s16,
                        end = LabSpacing.s16,
                        bottom = LabSpacing.s24
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(4, contentType = { "feedSkeleton" }) {
                        Card(
                            shape = RoundedCornerShape(LabRadius.s16),
                            colors = CardDefaults.cardColors(
                                containerColor = colors.card
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .background(colors.fill)
                                )
                                Column(
                                    modifier = Modifier.padding(LabSpacing.s12),
                                    verticalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.7f)
                                            .height(LabSpacing.s16)
                                            .background(
                                                colors.fill,
                                                RoundedCornerShape(LabRadius.s8)
                                            )
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.45f)
                                            .height(LabSpacing.s8)
                                            .background(
                                                colors.fill,
                                                RoundedCornerShape(LabRadius.s8)
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (feedErrorMessage != null && feedArticles.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(LabSpacing.s16)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = colors.systemBlue,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(LabSpacing.s8))
                    Text(
                        text = feedErrorMessage,
                        style = LabType.body,
                        color = colors.label,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(LabSpacing.s16))
                    Button(
                        onClick = {
                            haptics.tap()
                            viewModel.loadFeed()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.systemBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(LabRadius.s12)
                    ) {
                        Text("Retry", style = LabType.headline)
                    }
                }
            } else if (feedArticles.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(LabSpacing.s16)
                ) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = colors.systemBlue,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(LabSpacing.s8))
                    Text(
                        text = "No articles yet.",
                        style = LabType.body,
                        color = colors.label,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(LabSpacing.s4))
                    Text(
                        text = "Try another topic or pull to refresh.",
                        style = LabType.subheadline,
                        color = colors.secondaryLabel,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(LabSpacing.s16))
                    Button(
                        onClick = {
                            haptics.tap()
                            viewModel.loadFeed()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.systemBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(LabRadius.s12)
                    ) {
                        Text("Retry", style = LabType.headline)
                    }
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    verticalItemSpacing = LabSpacing.s8,
                    horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                    // Top padding: the grid sits below the fixed topic-chips
                    // row, so the first row must start clear of the chips —
                    // without it the first card's title/cover slides under
                    // the chips and reads as clipped.
                    contentPadding = PaddingValues(
                        start = LabSpacing.s16,
                        top = LabSpacing.s16,
                        end = LabSpacing.s16,
                        bottom = LabSpacing.s24
                    ),
                    state = gridState,
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(feedArticles, key = { it.id }, contentType = { "feedCard" }) { article ->
                        FeedCard(
                            article = article,
                            viewModel = viewModel,
                            onOpenArticle = onOpenArticle
                        )
                    }

                    if (feedIsLoadingMore) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(LabSpacing.s16)
                            ) {
                                CircularProgressIndicator(
                                    color = colors.systemBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    if (offlineArticles.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                                modifier = Modifier.padding(top = LabSpacing.s8)
                            ) {
                                Text(
                                    text = "Saved offline",
                                    style = LabType.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.secondaryLabel
                                )
                                offlineArticles.forEach { cached ->
                                    Card(
                                        shape = RoundedCornerShape(LabRadius.s12),
                                        colors = CardDefaults.cardColors(
                                            containerColor = colors.card
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(
                                                onClick = {
                                                    viewModel.selectAndTranslateWikipediaArticle(
                                                        lang = cached.lang,
                                                        targetLang = cached.targetLang,
                                                        title = cached.title
                                                    )
                                                    onOpenArticle()
                                                },
                                                role = Role.Button
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(LabSpacing.s12),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Book,
                                                contentDescription = null,
                                                tint = colors.systemBlue,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(LabSpacing.s8))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cached.title,
                                                    style = LabType.body.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.label
                                                )
                                                Text(
                                                    text = "${cached.lang.uppercase()} → ${cached.targetLang.uppercase()}",
                                                    style = LabType.subheadline,
                                                    color = colors.secondaryLabel
                                                )
                                            }
                                            Surface(
                                                color = colors.fill,
                                                shape = RoundedCornerShape(LabRadius.s12)
                                            ) {
                                                Text(
                                                    text = "Offline",
                                                    style = LabType.subheadline.copy(fontWeight = FontWeight.Bold),
                                                    modifier = Modifier.padding(
                                                        horizontal = LabSpacing.s8,
                                                        vertical = LabSpacing.s4
                                                    ),
                                                    color = colors.label
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (recentSearchHistory.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                                modifier = Modifier.padding(top = LabSpacing.s8)
                            ) {
                                Text(
                                    text = "Recent searches",
                                    style = LabType.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.secondaryLabel
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                                    verticalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                                ) {
                                    recentSearchHistory.forEach { q ->
                                        Surface(
                                            color = colors.card,
                                            shape = RoundedCornerShape(LabRadius.s20),
                                            modifier = Modifier.clickable(
                                                role = Role.Button,
                                                onClick = {
                                                    haptics.tap()
                                                    viewModel.wikiSearchQuery.value = q
                                                    viewModel.searchWikipedia()
                                                }
                                            )
                                        ) {
                                            Text(
                                                text = q,
                                                style = LabType.subheadline,
                                                color = colors.label,
                                                modifier = Modifier.padding(
                                                    horizontal = LabSpacing.s12,
                                                    vertical = LabSpacing.s8
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedCard(
    article: FeedArticle,
    viewModel: ReaderViewModel,
    onOpenArticle: () -> Unit
) {
    val colors = labColors()
    val haptics = rememberLabHaptics()
    Card(
        shape = RoundedCornerShape(LabRadius.s16),
        colors = CardDefaults.cardColors(
            containerColor = colors.card
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.tap()
                viewModel.selectFeedArticle(article)
                onOpenArticle()
            }
    ) {
        Column {
            val imageUrlRaw = article.imageUrl
            if (imageUrlRaw != null) {
                val imageUrl = if (imageUrlRaw.startsWith("//")) {
                    "https:" + imageUrlRaw
                } else {
                    imageUrlRaw.replace("http://", "https://")
                }
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imageUrl)
                        .addHeader("User-Agent", "BilingualReader/1.0 (Android; contact: app user)")
                        .crossfade(true)
                        .build(),
                    error = rememberVectorPainter(Icons.Default.MenuBook),
                    contentDescription = article.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(
                            RoundedCornerShape(
                                topStart = LabRadius.s16,
                                topEnd = LabRadius.s16
                            )
                        ),
                    contentScale = ContentScale.Crop
                )
            }
            Column(modifier = Modifier.padding(LabSpacing.s12)) {
                Text(
                    text = article.title,
                    style = LabType.headline,
                    color = colors.label,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(LabSpacing.s4))
                Text(
                    text = article.excerpt,
                    style = LabType.subheadline,
                    color = colors.secondaryLabel,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(LabSpacing.s8))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = article.sourceLabel,
                        style = LabType.caption1,
                        color = colors.secondaryLabel,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(LabRadius.s8),
                        color = colors.fill
                    ) {
                        Text(
                            text = article.language.uppercase(),
                            style = LabType.caption1.copy(fontWeight = FontWeight.Bold),
                            color = colors.label,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
