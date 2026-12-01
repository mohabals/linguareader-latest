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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import com.example.ui.theme.DesignTokens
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (LocalAppThemeStyle.current == "glassy") Color.Transparent
                else MaterialTheme.colorScheme.background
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
                .padding(top = 12.dp, start = DesignTokens.Space16, end = DesignTokens.Space16)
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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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
                                MaterialTheme.colorScheme.primaryContainer,
                                CircleShape
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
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
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wikipedia_search_bar")
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Source language selector
            Text(
                text = "Source language",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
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
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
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
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp)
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
            if (wikiLoading || wikiMsg != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isWikiError) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        }
                    ),
                    shape = RoundedCornerShape(DesignTokens.CornerMedium),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = DesignTokens.Space8)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(DesignTokens.Space16)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (wikiLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(DesignTokens.Space24),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(DesignTokens.Space8))
                            }
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (isWikiError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        }
                        if (backgroundTranslation) {
                            LinearProgressIndicator(
                                progress = { wikiProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = DesignTokens.Space8)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (tWikiSearch.isEmpty() && !wikiLoading) {
                LazyColumn(
                    state = discoverHomeListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (recentSearches.isEmpty() && offlineCaches.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoStories,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Search Wikipedia above to read live or import an article.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Your recent searches and saved offline articles will show up here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.clearRecentSearches() }) {
                                    Text("Clear", style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor))
                                }
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(offlineCaches, key = { it.title }, contentType = { "cache" }) { cached ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.15f)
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
                                    modifier = Modifier.padding(DesignTokens.Space16),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Book,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cached.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${cached.lang.uppercase()} → ${cached.targetLang.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "Offline",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(wikiSuggestions, key = { it.pageId }, contentType = { "article" }) { article ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(DesignTokens.Space16)) {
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
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surface),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoStories,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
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

                                Spacer(modifier = Modifier.height(DesignTokens.Space8))

                                Text(
                                    text = article.snippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.weight(1.5f).heightIn(min = DesignTokens.MinTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ChromeReaderMode,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(DesignTokens.Space8))
                                        Text(
                                            text = "Read Live",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = DesignTokens.LabelFloor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            viewModel.importWikipediaArticle(article.title, targetLang)
                                            onOpenArticle()
                                        },
                                        enabled = !wikiLoading,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = DesignTokens.MinTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SaveAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Import",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor)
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
