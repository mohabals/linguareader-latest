package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.model.FeedArticle
import com.example.model.FeedSource
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.flow.collect

// The design system applies to this screen only, so each screen can move over
// on its own turn without restyling the whole app at once.
@Composable
fun ForYouFeed(
    viewModel: ReaderViewModel,
    onOpenArticle: () -> Unit,
    onBottomBarHidden: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    searchHeader: @Composable () -> Unit = {}
) {
    DesignSystemTheme(darkTheme = LocalIsDarkTheme.current) {
        ForYouFeedContent(
            viewModel = viewModel,
            onOpenArticle = onOpenArticle,
            onBottomBarHidden = onBottomBarHidden,
            modifier = modifier,
            listState = listState,
            searchHeader = searchHeader
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ForYouFeedContent(
    viewModel: ReaderViewModel,
    onOpenArticle: () -> Unit,
    onBottomBarHidden: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    searchHeader: @Composable () -> Unit = {}
) {
    val feedArticles by viewModel.feedArticles.collectAsStateWithLifecycle()
    val feedSelectedTopic by viewModel.feedSelectedTopic.collectAsStateWithLifecycle()
    val feedIsLoading by viewModel.feedIsLoading.collectAsStateWithLifecycle()
    val deckReadyCount by viewModel.deckReadyCount.collectAsStateWithLifecycle()
    val feedIsRefreshing by viewModel.feedIsRefreshing.collectAsStateWithLifecycle()
    val feedIsLoadingMore by viewModel.feedIsLoadingMore.collectAsStateWithLifecycle()
    val feedError by viewModel.feedError.collectAsStateWithLifecycle()
    val feedHasMore by viewModel.feedHasMore.collectAsStateWithLifecycle()
    val feedLanguage by viewModel.feedLanguage.collectAsStateWithLifecycle()
    val interests by viewModel.interests.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUserFlow.collectAsStateWithLifecycle()
    val offlineArticles by viewModel.offlineArticles.collectAsStateWithLifecycle()
    val recentSearchHistory by viewModel.recentSearchHistory.collectAsStateWithLifecycle()
    val feedImagesEnabled by viewModel.feedImagesEnabled.collectAsStateWithLifecycle()
    val translateArticleTitles by viewModel.translateArticleTitles.collectAsStateWithLifecycle()
    val likedArticleIds by viewModel.likedArticleIds.collectAsStateWithLifecycle()
    val savedArticleIds by viewModel.savedArticleIds.collectAsStateWithLifecycle()
    val feedTitleTranslations by viewModel.feedTitleTranslations.collectAsStateWithLifecycle()
    // The Saved chip is a filter over the feed: it lists only the articles the
    // reader saved. It lives on Explore so saving and finding an article again
    // stay on one screen.
    var showSavedOnly by remember { mutableStateOf(false) }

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

    // The feed's scroll state is owned by the caller (DiscoverScreen) so the
    // adaptive header can follow the same scroll without a second source of
    // truth. The dock follows the main Explore feed the same way it follows
    // search results, so both lists behave identically.
    HideBottomBarOnScroll(listState, onBottomBarHidden)

    LaunchedEffect(translateArticleTitles, feedArticles) {
        if (translateArticleTitles && feedArticles.isNotEmpty()) {
            viewModel.translateFeedTitles()
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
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

    // "Pick your interests" sheet (DS PR 15): the same shared sheet
    // Settings uses, opened from the prompt shown when no interests
    // are saved.
    var showInterestsSheet by remember { mutableStateOf(false) }

    // The Saved chip filters this same list, so the filtered list is computed
    // once here and used by both the header and the list body.
    val savedFeed = feedArticles.filter { it.id in savedArticleIds }

    // One list for the whole screen. The search field, the "For you" heading
    // and the topic chips are items of it, so a scroll takes them off screen
    // instead of leaving a fixed block of chrome above the cards. Keys and
    // content types are set per item kind so a refresh keeps every card's
    // identity (and the scroll position) while the list reuses its slots.
    PullToRefreshBox(
        isRefreshing = feedIsRefreshing,
        onRefresh = { viewModel.refreshFeed() },
        state = rememberPullToRefreshState(),
        modifier = modifier
    ) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            exploreScrollingHeader(
                searchHeader = searchHeader,
                onRefresh = { viewModel.refreshFeed() },
                topics = topics,
                selectedTopic = feedSelectedTopic,
                onSelectTopic = { topic ->
                    viewModel.selectFeedTopic(topic)
                    showSavedOnly = false
                },
                showSavedOnly = showSavedOnly,
                onToggleSaved = { showSavedOnly = !showSavedOnly },
                showInterestsPrompt = !showSavedOnly && interests.isEmpty(),
                onPickInterests = { showInterestsSheet = true }
            )

                    if (offlineArticles.isNotEmpty()) {
                        item(key = "offline_section", contentType = "feedOffline") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                Text(
                                    text = "Saved offline",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                offlineArticles.forEach { cached ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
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
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Book,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cached.title,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${cached.lang.uppercase()} → ${cached.targetLang.uppercase()}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(
                                                    text = "Offline",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(
                                                        horizontal = 8.dp,
                                                        vertical = 4.dp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

            when {
                feedIsLoading && feedArticles.isEmpty() -> {
                    items(4, key = { "feed_skeleton_$it" }, contentType = { "feedSkeleton" }) {
                        FeedSkeletonCard()
                    }
                }
                feedErrorMessage != null && feedArticles.isEmpty() -> {
                    item(key = "feed_error", contentType = "feedState") {
                        FeedStateMessage(
                            icon = Icons.Default.CloudOff,
                            title = feedErrorMessage,
                            detail = null,
                            onRetry = { viewModel.loadFeed() }
                        )
                    }
                }
                feedArticles.isEmpty() -> {
                    item(key = "feed_empty", contentType = "feedState") {
                        FeedStateMessage(
                            icon = Icons.Default.MenuBook,
                            title = "No articles yet.",
                            detail = "Try another topic or pull to refresh.",
                            onRetry = { viewModel.loadFeed() }
                        )
                    }
                }
                showSavedOnly && savedFeed.isEmpty() -> {
                    item(key = "saved_empty", contentType = "feedState") {
                        SavedEmptyState(onBrowseFeed = { showSavedOnly = false })
                    }
                }
                showSavedOnly -> {
                    items(savedFeed, key = { it.id }, contentType = { "feedCard" }) { article ->
                        FeedCard(
                            article = article,
                            viewModel = viewModel,
                            onOpenArticle = onOpenArticle,
                            imagesEnabled = feedImagesEnabled,
                            translatedTitle = feedTitleTranslations[article.id],
                            isLiked = likedArticleIds.contains(article.id),
                            isSaved = savedArticleIds.contains(article.id)
                        )
                    }
                }
                else -> {
                    if (deckReadyCount > 0) {
                        item(key = "deck_ready", contentType = "feedMeta") {
                            Text(
                                text = "$deckReadyCount ready offline",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
                            )
                        }
                    }

                    items(feedArticles, key = { it.id }, contentType = { "feedCard" }) { article ->
                        FeedCard(
                            article = article,
                            viewModel = viewModel,
                            onOpenArticle = onOpenArticle,
                            imagesEnabled = feedImagesEnabled,
                            translatedTitle = feedTitleTranslations[article.id],
                            isLiked = likedArticleIds.contains(article.id),
                            isSaved = savedArticleIds.contains(article.id)
                        )
                    }

                    if (feedIsLoadingMore) {
                        item(key = "loading_more", contentType = "feedMeta") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    if (recentSearchHistory.isNotEmpty()) {
                        item(key = "recent_searches", contentType = "feedMeta") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                Text(
                                    text = "Recent searches",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    recentSearchHistory.forEach { q ->
                                        SuggestionChip(
                                            onClick = {
                                                viewModel.wikiSearchQuery.value = q
                                                viewModel.searchWikipedia()
                                            },
                                            label = { Text(q) }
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

    if (showInterestsSheet) {
        InterestsSheet(
            currentInterests = interests,
            onSave = { selected ->
                viewModel.saveInterestsAndRefreshFeed(
                    nativeLang = currentUser?.nativeLanguage ?: "English",
                    targetLang = currentUser?.targetLanguage ?: "Spanish",
                    newInterests = selected
                )
                showInterestsSheet = false
            },
            onDismiss = { showInterestsSheet = false }
        )
    }
}

/**
 * The parts of Explore that scroll away with the feed: the search field the
 * caller owns, the "For you" heading, the topic chips and the interests
 * prompt. They are list items, not a fixed block above the list, so scrolling
 * gives the cards the whole screen.
 */
private fun LazyListScope.exploreScrollingHeader(
    searchHeader: @Composable () -> Unit,
    onRefresh: () -> Unit,
    topics: List<String>,
    selectedTopic: String,
    onSelectTopic: (String) -> Unit,
    showSavedOnly: Boolean,
    onToggleSaved: () -> Unit,
    showInterestsPrompt: Boolean,
    onPickInterests: () -> Unit
) {
    item(key = "explore_search", contentType = "exploreHeader") {
        Box(modifier = Modifier.padding(bottom = 4.dp)) {
            searchHeader()
        }
    }
    item(key = "explore_title", contentType = "exploreHeader") {
        ForYouHeading(onRefresh = onRefresh)
    }
    item(key = "explore_chips", contentType = "exploreHeader") {
        TopicChips(
            topics = topics,
            selectedTopic = selectedTopic,
            onSelectTopic = onSelectTopic,
            showSavedOnly = showSavedOnly,
            onToggleSaved = onToggleSaved
        )
    }
    if (showInterestsPrompt) {
        item(key = "explore_interests_prompt", contentType = "exploreHeader") {
            PickInterestsPrompt(onClick = onPickInterests)
        }
    }
}

@Composable
private fun ForYouHeading(onRefresh: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "For you",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = onRefresh) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Refresh feed"
            )
        }
    }
}

@Composable
private fun TopicChips(
    topics: List<String>,
    selectedTopic: String,
    onSelectTopic: (String) -> Unit,
    showSavedOnly: Boolean,
    onToggleSaved: () -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_topic_chips")
    ) {
        items(topics, key = { it }, contentType = { "topicChip" }) { topic ->
            FilterChip(
                selected = topic == selectedTopic,
                onClick = { onSelectTopic(topic) },
                label = { Text(topic) },
                modifier = Modifier.semantics { contentDescription = "Topic $topic" }
            )
        }
        item(key = "savedChip", contentType = "savedChip") {
            FilterChip(
                selected = showSavedOnly,
                onClick = onToggleSaved,
                label = { Text("Saved") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.semantics { contentDescription = "Saved filter" }
            )
        }
    }
}

// No interests saved yet: a prompt at the top of the feed that opens the same
// interests sheet as Settings. The feed still loads (trending + Global Voices /
// Wikisource) underneath. The prompt is about the interests that shape the
// feed, so it has no business sitting above a filtered list of saved articles.
@Composable
private fun PickInterestsPrompt(onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pick_interests_prompt")
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pick your interests",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose topics to personalize your feed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FeedSkeletonCard() {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(10.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        RoundedCornerShape(4.dp)
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(16.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        RoundedCornerShape(4.dp)
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        RoundedCornerShape(4.dp)
                    )
            )
        }
    }
}

// Error and empty states are list items too, so the search field and the chips
// stay on screen while the feed has nothing to show.
@Composable
private fun FeedStateMessage(
    icon: ImageVector,
    title: String,
    detail: String?,
    onRetry: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        if (detail != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text("Retry")
        }
    }
}

// Nothing saved yet: say what the chip does and give a way back.
@Composable
private fun SavedEmptyState(onBrowseFeed: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp)
            .testTag("saved_empty_state")
    ) {
        Icon(
            imageVector = Icons.Default.BookmarkBorder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Nothing saved yet",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Tap Save on any article and it lands here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onBrowseFeed) {
            Text("Browse the feed")
        }
    }
}

@Composable
private fun FeedCard(
    article: FeedArticle,
    viewModel: ReaderViewModel,
    onOpenArticle: () -> Unit,
    imagesEnabled: Boolean,
    translatedTitle: String?,
    isLiked: Boolean,
    isSaved: Boolean
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_card")
            .clickable {
                viewModel.selectFeedArticle(article)
                onOpenArticle()
            }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Source line first, the way a post carries its byline.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = article.sourceLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = article.language.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (!translatedTitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = translatedTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = article.excerpt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            // Photos are optional: with the setting off the card never asks for
            // the image, so nothing is downloaded.
            if (imagesEnabled) {
                val imageUrlRaw = article.imageUrl
                if (imageUrlRaw != null) {
                    val imageUrl = if (imageUrlRaw.startsWith("//")) {
                        "https:" + imageUrlRaw
                    } else {
                        imageUrlRaw.replace("http://", "https://")
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    // Ask Coil for the size the card actually draws. Without a
                    // size it decodes the original, which on a full-width photo
                    // is several times the pixels this 180dp box can show, and
                    // that decode happens on the frame the card scrolls in.
                    val density = LocalDensity.current
                    val screenWidthDp = LocalConfiguration.current.screenWidthDp
                    val cardWidthPx = with(density) { screenWidthDp.dp.roundToPx() }
                    val imageHeightPx = with(density) { 180.dp.roundToPx() }
                    val context = LocalContext.current
                    val imageRequest = remember(imageUrl, cardWidthPx, imageHeightPx) {
                        ImageRequest.Builder(context)
                            .data(imageUrl)
                            .addHeader("User-Agent", "BilingualReader/1.0 (Android; contact: app user)")
                            .size(cardWidthPx, imageHeightPx)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        error = rememberVectorPainter(Icons.Default.MenuBook),
                        contentDescription = article.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FeedAction(
                    icon = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    label = "Like",
                    active = isLiked,
                    onClick = { viewModel.toggleArticleLike(article.id) }
                )
                FeedAction(
                    icon = Icons.Default.Download,
                    label = "Download",
                    active = false,
                    enabled = article.source == FeedSource.WIKIPEDIA,
                    onClick = {
                        viewModel.importWikipediaArticle(
                            article.title,
                            viewModel.profileNativeIso()
                        )
                    }
                )
                Spacer(modifier = Modifier.weight(1f))
                FeedAction(
                    icon = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    label = "Save",
                    active = isSaved,
                    onClick = { viewModel.toggleArticleSaved(article.id) }
                )
            }
        }
    }
}

@Composable
private fun FeedAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tint
        )
    }
}
