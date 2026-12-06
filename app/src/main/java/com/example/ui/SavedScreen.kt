package com.example.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.example.R
import com.example.model.Story
import com.example.ui.lab.LabLargeTitle
import com.example.ui.lab.LabRow
import com.example.ui.lab.LabScaffold
import com.example.ui.lab.LabSection
import com.example.ui.lab.LabSpacing
import com.example.ui.lab.LabSpring
import com.example.ui.lab.LabType
import com.example.ui.lab.labColors
import com.example.ui.lab.rememberLabHaptics
import com.example.ui.lab.LabRadius
import com.example.viewmodel.ReaderViewModel

@Composable
fun SavedScreen(
    viewModel: ReaderViewModel,
    onScrollStateChanged: (Boolean) -> Unit,
    onNavigateToFeed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val savedSentences by viewModel.savedSentences.collectAsStateWithLifecycle()
    val fontSizeScale by viewModel.fontSizeScale.collectAsStateWithLifecycle()
    val allStories by viewModel.allStories.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val showTranslationAlways by viewModel.showTranslationAlways.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = labColors()
    val haptics = rememberLabHaptics()

    // Navigation back press handler
    var selectedStoryForReview by remember { mutableStateOf<Story?>(null) }

    BackHandler(enabled = selectedStoryForReview != null) {
        selectedStoryForReview = null
    }

    // Filtered sentences belonging specifically to the chosen story for review
    val storySentences = remember(savedSentences, selectedStoryForReview) {
        savedSentences.filter { it.storyId == selectedStoryForReview?.id }
    }

    // Auto-return to categories index list if there are no cards left for this story
    LaunchedEffect(storySentences) {
        if (selectedStoryForReview != null && storySentences.isEmpty()) {
            selectedStoryForReview = null
        }
    }

    // Send visual rest confirmation
    LaunchedEffect(Unit) {
        onScrollStateChanged(false)
    }

    // Hoisted item-independent callbacks: stable across recompositions, so a
    // review card only recomposes when its own sentence changes.
    // (Per-item callbacks — onToggleSaved, onAnalyze, onRevealTranslation —
    // stay inline; they capture per-item state.)
    val copyMessage = remember(context) { { message: String -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() } }
    val speakText = remember(viewModel) { { txt: String -> viewModel.speakText(txt) } }

    // Scroll states are hoisted (rememberSaveable) so the tab Crossfade keeps
    // the scroll position on tab switch, and so LabScaffold can watch them
    // for its collapsing small title.
    val deckListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val reviewListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    if (savedSentences.isEmpty()) {
        LabScaffold(
            title = "Reviews",
            modifier = modifier
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    icon = Icons.Default.Bookmark,
                    message = "Saved reviews is empty",
                    actionLabel = "Start reading",
                    onAction = onNavigateToFeed
                )
            }
        }
    } else if (selectedStoryForReview == null) {
        // Category deck — grouped sections on the lab look.
        val savedStories = remember(savedSentences, allStories) {
            val savedStoryIds = savedSentences.map { it.storyId }.toSet()
            allStories.filter { it.id in savedStoryIds }
        }

        val savedGroups = remember(savedStories, groups) {
            val savedGroupIds = savedStories.map { it.groupId }.toSet()
            groups.filter { it.id in savedGroupIds }
        }

        var expandedGroupId by remember { mutableStateOf<Int?>(null) }
        val coroutineScope = rememberCoroutineScope()

        LabScaffold(
            title = "Reviews",
            listState = deckListState,
            modifier = modifier
        ) {
            LazyColumn(
                state = deckListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = LabSpacing.s24),
                verticalArrangement = Arrangement.spacedBy(LabSpacing.s12)
            ) {
                item {
                    LabLargeTitle("Reviews")
                }
                item {
                    Text(
                        text = "Tap a category to see its stories, then tap a story to review its saved sentences.",
                        style = LabType.subheadline,
                        color = colors.secondaryLabel,
                        modifier = Modifier.padding(
                            horizontal = LabSpacing.s16,
                            vertical = LabSpacing.s8
                        )
                    )
                }
                item {
                    LabSection(header = "Overview") {
                        LabRow(
                            title = "Saved sentences",
                            icon = Icons.Default.Bookmark,
                            value = savedSentences.size.toString()
                        )
                        LabRow(
                            title = "Stories with saved sentences",
                            icon = Icons.Default.MenuBook,
                            value = savedStories.size.toString(),
                            divider = false
                        )
                    }
                }
                itemsIndexed(
                    items = savedGroups,
                    key = { _, group -> group.id }
                ) { index, group ->
                    val isExpanded = expandedGroupId == group.id
                    val groupStories = savedStories.filter { it.groupId == group.id }
                    val arrowRotation by animateFloatAsState(
                        targetValue = if (isExpanded) 180f else 0f,
                        animationSpec = LabSpring.snappy<Float>(),
                        label = "CategoryExpandArrow"
                    )

                    LabSection(
                        header = if (index == 0) "Categories" else null,
                        footer = if (index == savedGroups.lastIndex) {
                            "Tap a category to expand it and see its stories."
                        } else {
                            null
                        }
                    ) {
                        // Category header row — tap toggles expansion and
                        // scrolls the group into view.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable {
                                    haptics.tap()
                                    expandedGroupId = if (isExpanded) null else group.id
                                    coroutineScope.launch {
                                        // Items 0, 1 and 2 are the large title,
                                        // the intro text and the overview card.
                                        deckListState.animateScrollToItem(3 + index)
                                    }
                                }
                                .padding(
                                    horizontal = LabSpacing.s16,
                                    vertical = LabSpacing.s8
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(LabRadius.s8))
                                    .background(colors.systemBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CollectionsBookmark,
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(LabSpacing.s12))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.name,
                                    style = LabType.headline,
                                    color = colors.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.story_review_count,
                                        groupStories.size,
                                        groupStories.size
                                    ),
                                    style = LabType.subheadline,
                                    color = colors.secondaryLabel
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "Collapse" else "Expand",
                                tint = colors.tertiaryLabel,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer { rotationZ = arrowRotation }
                            )
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically(animationSpec = LabSpring.content<IntSize>()) + fadeIn(),
                            exit = shrinkVertically(animationSpec = LabSpring.content<IntSize>()) + fadeOut()
                        ) {
                            Column {
                                groupStories.forEachIndexed { storyIndex, story ->
                                    val storySavedCount = savedSentences.count { it.storyId == story.id }
                                    LabRow(
                                        title = story.title,
                                        icon = Icons.Default.MenuBook,
                                        value = storySavedCount.toString(),
                                        showChevron = true,
                                        divider = storyIndex < groupStories.lastIndex,
                                        onClick = { selectedStoryForReview = story }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Story review list — clean back header, SentenceItemView cards as-is.
        val isScrolling = reviewListState.isScrollInProgress
        LaunchedEffect(isScrolling) {
            onScrollStateChanged(isScrolling)
        }

        LabScaffold(
            title = selectedStoryForReview?.title ?: "Reviews",
            listState = reviewListState,
            modifier = modifier
        ) {
            // Back header — stays put above the scrolling list.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.tap()
                        selectedStoryForReview = null
                    }
                    .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBackIosNew,
                    contentDescription = "Back to categories",
                    tint = colors.systemBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(LabSpacing.s4))
                Text(
                    text = "Reviews",
                    style = LabType.headline,
                    color = colors.systemBlue
                )
            }

            LazyColumn(
                state = reviewListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = LabSpacing.s16,
                    end = LabSpacing.s16,
                    bottom = LabSpacing.s24
                ),
                verticalArrangement = Arrangement.spacedBy(LabSpacing.s12)
            ) {
                item {
                    LabLargeTitle(selectedStoryForReview?.title ?: "")
                }
                item {
                    Text(
                        text = if (storySentences.size == 1) "1 saved sentence" else "${storySentences.size} saved sentences",
                        style = LabType.footnote,
                        color = colors.secondaryLabel,
                        modifier = Modifier.padding(
                            start = LabSpacing.s16,
                            bottom = LabSpacing.s8
                        )
                    )
                }
                itemsIndexed(
                    items = storySentences,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "sentence" }
                ) { index, sentence ->
                    SentenceItemView(
                        sentence = sentence,
                        index = index,
                        isStoppedHere = false,
                        onMarkStopped = {},
                        onToggleSaved = { viewModel.toggleSavedDirect(sentence) },
                        onCopy = copyMessage,
                        fontSizeScale = fontSizeScale,
                        alwaysShowTranslation = showTranslationAlways,
                        translationLanguage = selectedStoryForReview?.translationLanguage.orEmpty(),
                        originalLanguage = selectedStoryForReview?.language.orEmpty(),
                        onAnalyze = {
                            com.example.api.GeminiClient.launchOnDeviceAnalysis(context, sentence.originalText)
                        },
                        onRevealTranslation = {
                            viewModel.logCardReviewed()
                        },
                        onSpeak = speakText
                    )
                }
            }
        }
    }
}
