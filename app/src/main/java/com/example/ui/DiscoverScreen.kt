package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import com.example.ui.components.AppButton
import com.example.ui.components.AppButtonVariant
import com.example.ui.components.AppCard
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.designTokens
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DiscoverScreen(
    viewModel: ReaderViewModel,
    onOpenArticle: () -> Unit,
    onBottomBarHidden: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // The design system applies to this screen only, so every screen can move
    // over on its own turn without restyling the whole app at once.
    DesignSystemTheme(darkTheme = LocalIsDarkTheme.current) {
        DiscoverScreenContent(
            viewModel = viewModel,
            onOpenArticle = onOpenArticle,
            onBottomBarHidden = onBottomBarHidden,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DiscoverScreenContent(
    viewModel: ReaderViewModel,
    onOpenArticle: () -> Unit,
    onBottomBarHidden: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    val wikiQuery by viewModel.wikiSearchQuery.collectAsStateWithLifecycle()
    val wikiMsgFromSearch by viewModel.wikiMessageFromSearch.collectAsStateWithLifecycle()
    val wikiLoading by viewModel.isWikiLoading.collectAsStateWithLifecycle()
    val wikiMsg by viewModel.wikiMessage.collectAsStateWithLifecycle()

    // Background Read Live progress (fix-back): shown in the banner while a
    // translation keeps running after the reader was closed.
    val wikiViewerOpen by viewModel.wikiViewerOpen.collectAsStateWithLifecycle()
    val wikiInProgress by viewModel.wikiArticleInProgress.collectAsStateWithLifecycle()
    val wikiTranslatedCount by viewModel.wikiTranslatedCount.collectAsStateWithLifecycle()
    val wikiTotalSentences by viewModel.wikiTotalSentences.collectAsStateWithLifecycle()
    val wikiProgress by viewModel.wikiTranslationProgress.collectAsStateWithLifecycle()

    val wikiSuggestions by viewModel.wikiSearchSuggestions.collectAsStateWithLifecycle()

    var tWikiSearch by remember { mutableStateOf(wikiQuery) }

    LaunchedEffect(wikiQuery) {
        if (tWikiSearch != wikiQuery) {
            tWikiSearch = wikiQuery
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadOfflineArticlesIndex()
    }

    // Scroll states are rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position when switching tabs and coming back.
    val discoverResultsListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    // Search results are a list too, so the dock follows them the same way.
    HideBottomBarOnScroll(discoverResultsListState, onBottomBarHidden)

    // The Explore feed's scroll state lives here, not inside ForYouFeed, so the
    // adaptive header above the list can follow the same scroll. rememberSaveable
    // keeps the position across tab switches, the way the search results list
    // already does.
    val exploreListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val searchFocusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    var focusSearchRequested by remember { mutableStateOf(false) }
    // Set whenever the user types or clears in the search field. Losing focus
    // is not a reliable signal here: the field is disposed during the swap to
    // results mode and that reports a focus loss of its own.
    // LazyListState offsets are pixels, so the collapse threshold is converted
    // from dp instead of comparing raw pixels, which differ per density.
    var typingInSearch by remember { mutableStateOf(false) }
    // Where the caret sits. The field is rebuilt when the screen switches to
    // results mode, and a rebuilt field starts with the caret at the front,
    // which made typed characters land in front of the ones already there.
    var searchSelection by remember { mutableStateOf(TextRange(0)) }
    val hasQuery = tWikiSearch.isNotEmpty()
    val collapseThresholdPx = with(LocalDensity.current) { 24.dp.roundToPx() }

    // The search field is item 0 of the feed and the "For you" heading is item
    // 1, so the compact pill appears only once both of them are off screen.
    val searchCollapsed by remember(collapseThresholdPx) {
        derivedStateOf {
            exploreListState.firstVisibleItemIndex > 1 ||
                (exploreListState.firstVisibleItemIndex == 1 &&
                    exploreListState.firstVisibleItemScrollOffset > collapseThresholdPx)
        }
    }

    // The first typed character moves the field: in feed mode it is item 0 of
    // the list, and once a query exists the list is replaced by the results
    // list with the field pinned above it. That swap disposes the focused
    // field, which used to close the keyboard after one character. Carry the
    // focus across the swap so typing continues in the field that is on screen.
    LaunchedEffect(hasQuery) {
        if (typingInSearch) {
            searchSelection = TextRange(tWikiSearch.length)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(focusSearchRequested) {
        if (focusSearchRequested) {
            delay(300)
            runCatching { searchFocusRequester.requestFocus() }
            focusSearchRequested = false
        }
    }


    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                focusManager.clearFocus()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 16.dp, start = 16.dp, end = 16.dp)
        ) {
            // Search-results mode keeps the field above the results list; in
            // feed mode the same field is the first item of the feed list, so
            // the pinned copy only exists once a search is running.
            if (hasQuery) WikipediaSearchField(
                query = tWikiSearch,
                selection = searchSelection,
                onSelectionChange = { searchSelection = it },
                onQueryChange = { q ->
                    typingInSearch = true
                    tWikiSearch = q
                    viewModel.wikiSearchQuery.value = q
                    viewModel.searchWikipedia()
                },
                onClear = {
                    typingInSearch = true
                    tWikiSearch = ""
                    viewModel.wikiSearchQuery.value = ""
                    viewModel.searchWikipedia()
                },
                onSubmit = {
                    focusManager.clearFocus()
                    viewModel.searchWikipedia()
                },
                focusRequester = searchFocusRequester
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Progress / status banner. Error messages (failed search, failed
            // import, no results, no content, same-language) use the error
            // container so a failure reads as a failure, not as a status update.
            // The ViewModel's error strings all start with one of these prefixes.
            val isWikiError = wikiMsg?.let { msg ->
                msg.startsWith("No ") || msg.startsWith("Failed") ||
                    msg.startsWith("Unable") || msg.startsWith("The selected") ||
                    msg.startsWith("Source and translation")
            } ?: false
            // A translation running in the background (reader closed) shows
            // as a small non-blocking banner with its sentence progress.
            // It disappears on its own when the job ends (isWikiLoading off).
            val backgroundTranslation = wikiLoading && !wikiViewerOpen && wikiInProgress != null
            val bannerText = if (backgroundTranslation) {
                "Translating in background: $wikiTranslatedCount / $wikiTotalSentences"
            } else {
                wikiMsg ?: "Searching Wikipedia..."
            }
            // Skeletons are for a search, not for an article download. A
            // Download press runs the import, which sets the same wikiLoading
            // flag, and the search box is empty while it runs, so keying the
            // skeletons on wikiLoading alone replaced the whole Explore screen
            // with three placeholder cards and hid every progress message for
            // as long as the download took.
            if (wikiLoading && !backgroundTranslation && wikiQuery.isNotBlank()) {
                // Static skeleton placeholders for the search results while
                // they load: same shape as a result card (16dp corners,
                // surface, 1dp border, 54dp thumb + two text bars in
                // surfaceContainerLow). No spinner, no animation.
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    repeat(3) {
                        Card(
                            shape = RoundedCornerShape(MaterialTheme.designTokens.radii.lg),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.7f)
                                            .height(16.dp)
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(4.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.45f)
                                            .height(8.dp)
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (wikiLoading || (wikiMsg != null && (!wikiMsgFromSearch || wikiQuery.isNotBlank()))) {
                // Status / error banner (background-translation progress or a
                // message). No spinner: the LinearProgressIndicator carries
                // translation progress, and search loading uses the skeleton
                // above.
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = if (isWikiError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        if (backgroundTranslation) {
                            LinearProgressIndicator(
                                progress = { wikiProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // A background translation must not hide the feed: the banner above
            // already shows its progress, so the feed stays visible underneath.
            if (tWikiSearch.isEmpty() && (!wikiLoading || backgroundTranslation)) {
                ForYouFeed(
                    viewModel = viewModel,
                    onOpenArticle = onOpenArticle,
                    onBottomBarHidden = onBottomBarHidden,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    listState = exploreListState,
                    searchHeader = {
                        WikipediaSearchField(
                            query = tWikiSearch,
                            selection = searchSelection,
                            onSelectionChange = { searchSelection = it },
                            onQueryChange = { q ->
                                typingInSearch = true
                                tWikiSearch = q
                                viewModel.wikiSearchQuery.value = q
                                viewModel.searchWikipedia()
                            },
                            onClear = {
                                typingInSearch = true
                                tWikiSearch = ""
                                viewModel.wikiSearchQuery.value = ""
                                viewModel.searchWikipedia()
                            },
                            onSubmit = {
                                focusManager.clearFocus()
                                viewModel.searchWikipedia()
                            },
                            focusRequester = searchFocusRequester
                        )
                    }
                )
            } else {
                LazyColumn(
                    state = discoverResultsListState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    // A search that matches nothing used to leave this list
                    // empty, so the screen went blank under the search bar with
                    // no way to tell a slow search from a dead end.
                    if (wikiSuggestions.isEmpty() && !wikiLoading && wikiQuery.isNotBlank() && wikiMsg == null) {
                        item("no-results") {
                            EmptyState(
                                icon = Icons.Default.SearchOff,
                                message = "No articles found for \"${wikiQuery.trim()}\"",
                                actionLabel = "Clear search",
                                onAction = {
                                    viewModel.wikiSearchQuery.value = ""
                                    viewModel.searchWikipedia()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    items(wikiSuggestions, key = { it.pageId }, contentType = { "article" }) { article ->
                        AppCard(
                            radius = MaterialTheme.designTokens.radii.lg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (article.imageUrl != null) {
                                        val thumbUrl = article.imageUrl.let { u -> if (u.startsWith("//")) "https:" + u else u.replace("http://", "https://") }
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(thumbUrl)
                                                .addHeader("User-Agent", "BilingualReader/1.0 (Android; contact: app user)")
                                                .crossfade(true)
                                                .build(),
                                            error = rememberVectorPainter(Icons.Default.MenuBook),
                                            contentDescription = article.title,
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    MaterialTheme.colorScheme.surface
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MenuBook,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = article.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (!article.description.isNullOrEmpty()) {
                                            Text(
                                                text = article.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = article.snippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AppButton(
                                        text = "Read Live",
                                        onClick = {
                                            viewModel.selectAndTranslateWikipediaArticle(
                                                lang = viewModel.profileTargetIso(),
                                                targetLang = viewModel.profileNativeIso(),
                                                title = article.title
                                            )
                                            onOpenArticle()
                                        },
                                        enabled = !wikiLoading,
                                        modifier = Modifier.weight(1.5f),
                                        variant = AppButtonVariant.Filled,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.MenuBook,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    )

                                    AppButton(
                                        text = "Import",
                                        onClick = {
                                            viewModel.importWikipediaArticle(article.title, viewModel.profileNativeIso())
                                            onOpenArticle()
                                        },
                                        enabled = !wikiLoading,
                                        modifier = Modifier.weight(1f),
                                        variant = AppButtonVariant.Outlined,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // The only thing that stays on screen while scrolling: a compact search
        // pill, shown once the search field and the "For you" heading are both
        // off screen. It floats over the list rather than taking layout space,
        // so it cannot push the feed and cause a jump when it appears.
        AnimatedVisibility(
            // The pinned field is already on screen while a query is running.
            visible = searchCollapsed && !hasQuery,
            enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            CompactSearchPill(
                query = tWikiSearch,
                onClick = {
                    scope.launch { exploreListState.animateScrollToItem(0) }
                    focusSearchRequested = true
                }
            )
        }
    }
}

// The Explore search field. Used twice: as the first item of the feed list
// (where it scrolls away with the feed) and above the search results.
@Composable
private fun WikipediaSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    selection: TextRange = TextRange(query.length),
    onSelectionChange: (TextRange) -> Unit = {}
) {
    OutlinedTextField(
                value = TextFieldValue(query, selection),
                onValueChange = { typed ->
                    onSelectionChange(typed.selection)
                    onQueryChange(typed.text)
                },
                placeholder = { Text("Search Wikipedia") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Wikipedia",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = onClear) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                        IconButton(
                            onClick = onSubmit,
                            modifier = Modifier.background(
                                MaterialTheme.colorScheme.surface,
                                CircleShape
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("wikipedia_search_bar")
                    .then(
                        if (focusRequester != null) {
                            Modifier.focusRequester(focusRequester)
                        } else {
                            Modifier
                        }
                    )
            )
}

// The compact search entry that floats over the feed once the search field has
// scrolled away. Same visual language as the field it replaces, one tap to go
// back to the top and focus it.
@Composable
private fun CompactSearchPill(query: String, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag("explore_search_compact")
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search Wikipedia",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = query.ifBlank { "Search Wikipedia" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
