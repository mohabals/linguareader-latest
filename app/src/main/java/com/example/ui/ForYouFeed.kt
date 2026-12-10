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
import com.example.model.FeedArticle
import com.example.model.FeedSource
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.flow.collect

// The design system applies to this screen only, so each screen can move over
// on its own turn without restyling the whole app at once.
@Composable
fun ForYouFeed(viewModel: ReaderViewModel, onOpenArticle: () -> Unit, onBottomBarHidden: (Boolean) -> Unit = {}, modifier: Modifier = Modifier) {
    DesignSystemTheme(darkTheme = LocalIsDarkTheme.current) {
        ForYouFeedContent(viewModel = viewModel, onOpenArticle = onOpenArticle, onBottomBarHidden = onBottomBarHidden, modifier = modifier)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ForYouFeedContent(viewModel: ReaderViewModel, onOpenArticle: () -> Unit, onBottomBarHidden: (Boolean) -> Unit, modifier: Modifier = Modifier) {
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

    val listState = rememberLazyListState()
    // The dock follows the main Explore feed the same way it follows search
    // results, so both lists behave identically.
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

    Column(modifier = modifier) {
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
            IconButton(onClick = { viewModel.refreshFeed() }) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh feed"
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("feed_topic_chips")
        ) {
            items(topics, key = { it }, contentType = { "topicChip" }) { topic ->
                FilterChip(
                    selected = topic == feedSelectedTopic,
                    onClick = {
                        viewModel.selectFeedTopic(topic)
                        showSavedOnly = false
                    },
                    label = { Text(topic) },
                    modifier = Modifier.semantics { contentDescription = "Topic $topic" }
                )
            }
            item(key = "savedChip", contentType = "savedChip") {
                FilterChip(
                    selected = showSavedOnly,
                    onClick = { showSavedOnly = !showSavedOnly },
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

        Spacer(modifier = Modifier.height(8.dp))

        // No interests saved yet: a prompt at the top of the feed that
        // opens the same interests sheet as Settings. The feed still
        // loads (trending + Global Voices / Wikisource) underneath.
        // The prompt is about the interests that shape the feed, so it has no
        // business sitting above a filtered list of saved articles.
        if (!showSavedOnly && interests.isEmpty()) {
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
                    .clickable { showInterestsSheet = true }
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
            Spacer(modifier = Modifier.height(8.dp))
        }

        PullToRefreshBox(
            isRefreshing = feedIsRefreshing,
            onRefresh = { viewModel.refreshFeed() },
            state = rememberPullToRefreshState(),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (feedIsLoading && feedArticles.isEmpty()) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(4, contentType = { "feedSkeleton" }) {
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
                }
            } else if (feedErrorMessage != null && feedArticles.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = feedErrorMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { viewModel.loadFeed() }) {
                        Text("Retry")
                    }
                }
            } else if (feedArticles.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No articles yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Try another topic or pull to refresh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { viewModel.loadFeed() }) {
                        Text("Retry")
                    }
                }
            } else if (showSavedOnly) {
                val savedFeed = feedArticles.filter { it.id in savedArticleIds }
                if (savedFeed.isEmpty()) {
                    // Nothing saved yet: say what the chip does and give a way back.
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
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
                        Button(onClick = { showSavedOnly = false }) {
                            Text("Browse the feed")
                        }
                    }
                } else {
                    // Save on a card in this list unsaves it, so the card leaves
                    // the list as soon as it is tapped.
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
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
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (deckReadyCount > 0) {
                        item {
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
                        item {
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

                    if (offlineArticles.isNotEmpty()) {
                        item {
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

                    if (recentSearchHistory.isNotEmpty()) {
                        item {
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
