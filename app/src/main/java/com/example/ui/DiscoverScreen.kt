package com.example.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChromeReaderMode
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import com.example.ui.theme.LocalAppThemeStyle
import com.example.ui.theme.DsShapes
import com.example.ui.theme.DsSizes
import com.example.ui.theme.DsSpacing
import com.example.ui.theme.DsType
import com.example.ui.theme.rememberDsPalette
import com.example.util.LanguageUtils
import com.example.viewmodel.ReaderViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    viewModel: ReaderViewModel,
    onOpenArticle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    val wikiQuery by viewModel.wikiSearchQuery.collectAsState()
    val wikiLang by viewModel.wikiSelectedLanguage.collectAsState()
    val wikiLoading by viewModel.isWikiLoading.collectAsState()
    val wikiMsg by viewModel.wikiMessage.collectAsState()

    // Background Read Live progress (fix-back): shown in the banner while a
    // translation keeps running after the reader was closed.
    val wikiViewerOpen by viewModel.wikiViewerOpen.collectAsState()
    val wikiInProgress by viewModel.wikiArticleInProgress.collectAsState()
    val wikiTranslatedCount by viewModel.wikiTranslatedCount.collectAsState()
    val wikiTotalSentences by viewModel.wikiTotalSentences.collectAsState()
    val wikiProgress by viewModel.wikiTranslationProgress.collectAsState()

    val wikiSuggestions by viewModel.wikiSearchSuggestions.collectAsState()
    val recentSearches by viewModel.recentSearchHistory.collectAsState()
    val offlineCaches by viewModel.offlineArticles.collectAsState()
    val targetLang by viewModel.wikiTargetLanguage.collectAsState()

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
    val discoverHomeListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val discoverResultsListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    val wikiLangs = remember {
        listOf(
            "es" to "Spanish",
            "ar" to "Arabic",
            "de" to "German",
            "fr" to "French",
            "it" to "Italian",
            "ru" to "Russian",
            "pt" to "Portuguese",
            "en" to "English"
        )
    }

    val wikiTargetLangs = remember {
        listOf(
            "en" to "English",
            "es" to "Spanish",
            "fr" to "French",
            "de" to "German",
            "it" to "Italian",
            "ru" to "Russian",
            "ar" to "Arabic"
        )
    }

    val ds = rememberDsPalette()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (LocalAppThemeStyle.current == "glassy") Color.Transparent
                else ds.background
            )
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
                .padding(top = DsSpacing.Medium, start = DsSpacing.Medium, end = DsSpacing.Medium)
        ) {
            // Single top Wikipedia search bar
            OutlinedTextField(
                value = tWikiSearch,
                onValueChange = {
                    tWikiSearch = it
                    viewModel.wikiSearchQuery.value = it
                    viewModel.searchWikipedia()
                },
                placeholder = { Text("Search Wikipedia") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Wikipedia",
                        tint = ds.secondary
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (tWikiSearch.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    tWikiSearch = ""
                                    viewModel.wikiSearchQuery.value = ""
                                    viewModel.searchWikipedia()
                                }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.searchWikipedia()
                            },
                            modifier = Modifier.background(
                                ds.surfaceElevated,
                                CircleShape
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "Search",
                                tint = ds.primary
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        focusManager.clearFocus()
                        viewModel.searchWikipedia()
                    }
                ),
                shape = RoundedCornerShape(DsShapes.Card),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ds.accent,
                    unfocusedBorderColor = ds.border,
                    focusedContainerColor = ds.surface,
                    unfocusedContainerColor = ds.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wikipedia_search_bar")
            )

            Spacer(modifier = Modifier.height(DsSpacing.Small))

            // Source language selector
            Text(
                text = "Source language",
                style = DsType.Caption,
                color = ds.secondary
            )
            Spacer(modifier = Modifier.height(DsSpacing.XSmall))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = DsSpacing.Small)
            ) {
                items(wikiLangs, key = { it.first }, contentType = { "lang" }) { (code, label) ->
                    val selected = wikiLang == code
                    FilterChip(
                        selected = selected,
                        onClick = {
                            viewModel.wikiSelectedLanguage.value = code
                            if (LanguageUtils.toIsoCode(targetLang) == code) {
                                val displayName = LanguageUtils.toDisplayName(code)
                                viewModel.wikiMessage.value =
                                    "Source and translation languages are both $displayName. Choose a different translation language."
                            } else if (viewModel.wikiMessage.value?.startsWith("Source and translation languages") == true) {
                                viewModel.wikiMessage.value = null
                            }
                            viewModel.searchWikipedia()
                        },
                        label = { Text(label) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null
                    )
                }
            }

            // Target translation language selector
            Text(
                text = "Translate to",
                style = DsType.Caption,
                color = ds.secondary
            )
            Spacer(modifier = Modifier.height(DsSpacing.XSmall))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = DsSpacing.Small)
                    .testTag("wikipedia_target_language_row")
            ) {
                items(wikiTargetLangs, key = { it.first }, contentType = { "lang" }) { (code, label) ->
                    val selected = LanguageUtils.toIsoCode(targetLang) == code
                    FilterChip(
                        selected = selected,
                        onClick = {
                            viewModel.wikiTargetLanguage.value = code
                            if (LanguageUtils.toIsoCode(wikiLang) == code) {
                                viewModel.wikiMessage.value =
                                    "Source and translation languages are both $label. Choose a different translation language."
                            } else if (viewModel.wikiMessage.value?.startsWith("Source and translation languages") == true) {
                                viewModel.wikiMessage.value = null
                            }
                        },
                        label = { Text(label) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null
                    )
                }
            }

            if (LanguageUtils.toIsoCode(wikiLang) == LanguageUtils.toIsoCode(targetLang)) {
                Text(
                    text = "Source and translation language are the same (${LanguageUtils.toDisplayName(targetLang)}). Pick a different target language.",
                    style = DsType.Caption,
                    color = ds.error,
                    modifier = Modifier.padding(bottom = DsSpacing.Small)
                )
            }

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
            if (wikiLoading && !backgroundTranslation) {
                // Static skeleton placeholders for the search results while
                // they load (DS PR 5): same shape as a result card (CardSmall,
                // surfaceElevated, 1dp border, 54dp thumb + two text bars in
                // ds.surface). No spinner, no animation.
                Column(
                    verticalArrangement = Arrangement.spacedBy(DsSpacing.Small),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = DsSpacing.Small)
                ) {
                    repeat(3) {
                        Card(
                            shape = RoundedCornerShape(DsShapes.CardSmall),
                            colors = CardDefaults.cardColors(
                                containerColor = ds.surfaceElevated
                            ),
                            border = BorderStroke(
                                DsShapes.BorderWidth,
                                ds.border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(DsSpacing.Medium),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(DsShapes.ButtonSmall))
                                        .background(ds.surface)
                                )
                                Spacer(modifier = Modifier.width(DsSpacing.Small))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.7f)
                                            .height(DsSpacing.Medium)
                                            .background(ds.surface, RoundedCornerShape(4.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.45f)
                                            .height(DsSpacing.Small)
                                            .background(ds.surface, RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (wikiLoading || wikiMsg != null) {
                // Status / error banner (background-translation progress or a
                // message). No spinner: the LinearProgressIndicator carries
                // translation progress, and search loading uses the skeleton
                // above.
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = ds.surfaceElevated
                    ),
                    shape = RoundedCornerShape(DsShapes.Input),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = DsSpacing.Small)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(DsSpacing.Medium)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bannerText,
                                style = DsType.BodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (isWikiError) {
                                    ds.error
                                } else {
                                    ds.primary
                                }
                            )
                        }
                        if (backgroundTranslation) {
                            LinearProgressIndicator(
                                progress = { wikiProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = DsSpacing.Small)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(DsSpacing.XSmall))

            if (tWikiSearch.isEmpty() && !wikiLoading) {
                LazyColumn(
                    state = discoverHomeListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(DsSpacing.Small),
                    contentPadding = PaddingValues(bottom = DsSpacing.Large)
                ) {
                    if (recentSearches.isEmpty() && offlineCaches.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = DsSpacing.Large),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoStories,
                                    contentDescription = null,
                                    tint = ds.accent,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(DsSpacing.Small))
                                Text(
                                    text = "Search Wikipedia above to read live or import an article.",
                                    style = DsType.BodySmall,
                                    color = ds.secondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(DsSpacing.XSmall))
                                Text(
                                    text = "Your recent searches and saved offline articles will show up here.",
                                    style = DsType.Footnote,
                                    color = ds.secondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (recentSearches.isNotEmpty()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Recent searches",
                                    style = DsType.Caption,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ds.secondary
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.clearRecentSearches() }) {
                                    Text("Clear", style = DsType.Caption)
                                }
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small),
                                verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                            ) {
                                recentSearches.forEach { q ->
                                    SuggestionChip(
                                        onClick = {
                                            tWikiSearch = q
                                            viewModel.wikiSearchQuery.value = q
                                            viewModel.searchWikipedia()
                                        },
                                        label = { Text(q) }
                                    )
                                }
                            }
                        }
                    }

                    if (offlineCaches.isNotEmpty()) {
                        item {
                            Text(
                                text = "Saved offline",
                                style = DsType.Caption,
                                fontWeight = FontWeight.SemiBold,
                                color = ds.secondary,
                                modifier = Modifier.padding(top = DsSpacing.XSmall)
                            )
                        }
                        items(offlineCaches, key = { it.title }, contentType = { "cache" }) { cached ->
                            Card(
                                shape = RoundedCornerShape(DsShapes.Input),
                                colors = CardDefaults.cardColors(
                                    containerColor = ds.surfaceElevated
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
                                    modifier = Modifier.padding(DsSpacing.Medium),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Book,
                                        contentDescription = null,
                                        tint = ds.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(DsSpacing.Small))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cached.title,
                                            style = DsType.BodySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${cached.lang.uppercase()} → ${cached.targetLang.uppercase()}",
                                            style = DsType.Caption,
                                            color = ds.secondary
                                        )
                                    }
                                    Surface(
                                        color = ds.surfaceElevated,
                                        shape = RoundedCornerShape(DsShapes.ButtonSmall)
                                    ) {
                                        Text(
                                            text = "Offline",
                                            style = DsType.Caption,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = DsSpacing.Small, vertical = DsSpacing.XSmall),
                                            color = ds.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = discoverResultsListState,
                    verticalArrangement = Arrangement.spacedBy(DsSpacing.Small),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = DsSpacing.Large)
                ) {
                    items(wikiSuggestions, key = { it.pageId }, contentType = { "article" }) { article ->
                        Card(
                            shape = RoundedCornerShape(DsShapes.CardSmall),
                            colors = CardDefaults.cardColors(
                                containerColor = ds.surfaceElevated
                            ),
                            border = BorderStroke(
                                1.dp,
                                ds.border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(DsSpacing.Medium)) {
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
                                            error = rememberVectorPainter(Icons.Default.AutoStories),
                                            contentDescription = article.title,
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(DsShapes.ButtonSmall))
                                                .background(ds.surface),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(DsShapes.ButtonSmall))
                                                .background(
                                                    ds.surfaceElevated
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoStories,
                                                contentDescription = null,
                                                tint = ds.accent,
                                                modifier = Modifier.size(DsSizes.IconMedium)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = article.title,
                                            style = DsType.Headline,
                                            fontWeight = FontWeight.Bold,
                                            color = ds.primary
                                        )
                                        if (!article.description.isNullOrEmpty()) {
                                            Text(
                                                text = article.description,
                                                style = DsType.Footnote,
                                                color = ds.accent,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(DsSpacing.Small))

                                Text(
                                    text = article.snippet,
                                    style = DsType.Footnote,
                                    color = ds.secondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(DsSpacing.Small))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                                ) {
                                    Button(
                                        onClick = {
                                            viewModel.selectAndTranslateWikipediaArticle(
                                                lang = wikiLang,
                                                targetLang = targetLang,
                                                title = article.title
                                            )
                                            onOpenArticle()
                                        },
                                        enabled = !wikiLoading,
                                        shape = RoundedCornerShape(DsShapes.Input),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ds.accent,
                                            contentColor = ds.onAccent
                                        ),
                                        modifier = Modifier.weight(1.5f).heightIn(min = DsSizes.MinTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ChromeReaderMode,
                                            contentDescription = null,
                                            modifier = Modifier.size(DsSizes.IconSmall)
                                        )
                                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                                        Text(
                                            text = "Read Live",
                                            style = DsType.Caption,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            viewModel.importWikipediaArticle(article.title, targetLang)
                                            onOpenArticle()
                                        },
                                        enabled = !wikiLoading,
                                        shape = RoundedCornerShape(DsShapes.Input),
                                        modifier = Modifier.weight(1f).heightIn(min = DsSizes.MinTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SaveAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(DsSizes.IconSmall)
                                        )
                                        Spacer(modifier = Modifier.width(DsSpacing.XSmall))
                                        Text(
                                            text = "Import",
                                            style = DsType.Caption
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
