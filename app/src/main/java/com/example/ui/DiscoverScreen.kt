package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import com.example.ui.lab.LabLargeTitle
import com.example.ui.lab.LabScaffold
import com.example.ui.lab.LabSpacing
import com.example.ui.lab.LabType
import com.example.ui.lab.labColors
import com.example.ui.lab.rememberLabHaptics
import com.example.ui.lab.LabRadius
import com.example.viewmodel.ReaderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    viewModel: ReaderViewModel,
    onOpenArticle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = labColors()
    val haptics = rememberLabHaptics()
    val focusManager = LocalFocusManager.current

    val wikiQuery by viewModel.wikiSearchQuery.collectAsStateWithLifecycle()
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

    // The Explore scroll container is a LazyVerticalStaggeredGrid inside
    // ForYouFeed, whose state is not a LazyListState — so no scroll state is
    // passed to LabScaffold and the large title stays fixed above the search
    // bar (Apple-style header for a search screen).
    LabScaffold(
        title = "Explore",
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    focusManager.clearFocus()
                }
        ) {
            LabLargeTitle("Explore")

            // Single top Wikipedia search bar
            OutlinedTextField(
                value = tWikiSearch,
                onValueChange = {
                    tWikiSearch = it
                    viewModel.wikiSearchQuery.value = it
                    viewModel.searchWikipedia()
                },
                placeholder = { Text("Search Wikipedia", style = LabType.body, color = colors.tertiaryLabel) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Wikipedia",
                        tint = colors.secondaryLabel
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
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = colors.secondaryLabel
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                haptics.tap()
                                focusManager.clearFocus()
                                viewModel.searchWikipedia()
                            },
                            modifier = Modifier.background(
                                colors.systemBlue,
                                CircleShape
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "Search",
                                tint = Color.White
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
                shape = RoundedCornerShape(LabRadius.s20),
                textStyle = LabType.body.copy(color = colors.label),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.systemBlue,
                    unfocusedBorderColor = colors.separator,
                    focusedContainerColor = colors.card,
                    unfocusedContainerColor = colors.card,
                    cursorColor = colors.systemBlue
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LabSpacing.s16)
                    .testTag("wikipedia_search_bar")
            )

            Spacer(modifier = Modifier.height(LabSpacing.s8))

            // Progress / status banner. Error messages (failed search, failed
            // import, no results, no content, same-language) use the error
            // color so a failure reads as a failure, not as a status update.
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
                // they load: same shape as a result card (16dp corners,
                // card surface, 54dp thumb + two text bars in fill).
                // No spinner, no animation.
                Column(
                    verticalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8)
                ) {
                    repeat(3) {
                        Card(
                            shape = RoundedCornerShape(LabRadius.s16),
                            colors = CardDefaults.cardColors(
                                containerColor = colors.card
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(LabSpacing.s16),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(LabRadius.s12))
                                        .background(colors.fill)
                                )
                                Spacer(modifier = Modifier.width(LabSpacing.s8))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.7f)
                                            .height(LabSpacing.s16)
                                            .background(colors.fill, RoundedCornerShape(LabRadius.s8))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.45f)
                                            .height(LabSpacing.s8)
                                            .background(colors.fill, RoundedCornerShape(LabRadius.s8))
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
                        containerColor = colors.card
                    ),
                    shape = RoundedCornerShape(LabRadius.s12),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(LabSpacing.s16)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bannerText,
                                style = LabType.body.copy(fontWeight = FontWeight.Medium),
                                color = if (isWikiError) {
                                    colors.systemRed
                                } else {
                                    colors.label
                                }
                            )
                        }
                        if (backgroundTranslation) {
                            LinearProgressIndicator(
                                progress = { wikiProgress },
                                color = colors.systemBlue,
                                trackColor = colors.fill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = LabSpacing.s8)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(LabSpacing.s4))

            // A background translation must not hide the feed: the banner above
            // already shows its progress, so the feed stays visible underneath.
            if (tWikiSearch.isEmpty() && (!wikiLoading || backgroundTranslation)) {
                ForYouFeed(
                    viewModel = viewModel,
                    onOpenArticle = onOpenArticle,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            } else {
                LazyColumn(
                    state = discoverResultsListState,
                    verticalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = LabSpacing.s16,
                        end = LabSpacing.s16,
                        bottom = LabSpacing.s24
                    )
                ) {
                    items(wikiSuggestions, key = { it.pageId }, contentType = { "article" }) { article ->
                        Card(
                            shape = RoundedCornerShape(LabRadius.s16),
                            colors = CardDefaults.cardColors(
                                containerColor = colors.card
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(LabSpacing.s16)) {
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
                                                .clip(RoundedCornerShape(LabRadius.s12))
                                                .background(colors.fill),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(LabSpacing.s8))
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(LabRadius.s12))
                                                .background(colors.fill),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MenuBook,
                                                contentDescription = null,
                                                tint = colors.systemBlue,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(LabSpacing.s8))
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = article.title,
                                            style = LabType.headline,
                                            color = colors.label
                                        )
                                        if (!article.description.isNullOrEmpty()) {
                                            Text(
                                                text = article.description,
                                                style = LabType.subheadline.copy(fontWeight = FontWeight.Medium),
                                                color = colors.systemBlue,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(LabSpacing.s8))

                                Text(
                                    text = article.snippet,
                                    style = LabType.subheadline,
                                    color = colors.secondaryLabel,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(LabSpacing.s8))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                                ) {
                                    Button(
                                        onClick = {
                                            haptics.tap()
                                            viewModel.selectAndTranslateWikipediaArticle(
                                                lang = viewModel.profileTargetIso(),
                                                targetLang = viewModel.profileNativeIso(),
                                                title = article.title
                                            )
                                            onOpenArticle()
                                        },
                                        enabled = !wikiLoading,
                                        shape = RoundedCornerShape(LabRadius.s12),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.systemBlue,
                                            contentColor = Color.White,
                                            disabledContainerColor = colors.fill,
                                            disabledContentColor = colors.secondaryLabel
                                        ),
                                        modifier = Modifier.weight(1.5f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MenuBook,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(LabSpacing.s8))
                                        Text(
                                            text = "Read Live",
                                            style = LabType.subheadline.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            haptics.tap()
                                            viewModel.importWikipediaArticle(article.title, viewModel.profileNativeIso())
                                            onOpenArticle()
                                        },
                                        enabled = !wikiLoading,
                                        shape = RoundedCornerShape(LabRadius.s12),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = colors.systemBlue,
                                            disabledContentColor = colors.secondaryLabel
                                        ),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.systemBlue),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(LabSpacing.s4))
                                        Text(
                                            text = "Import",
                                            style = LabType.subheadline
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
