package com.example.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.model.Story
import com.example.model.StoryGroup
import com.example.ui.lab.LabLargeTitle
import com.example.ui.lab.LabRow
import com.example.ui.lab.LabScaffold
import com.example.ui.lab.LabSection
import com.example.ui.lab.LabSheet
import com.example.ui.lab.LabSpacing
import com.example.ui.lab.LabSpring
import com.example.ui.lab.LabType
import com.example.ui.lab.labColors
import com.example.ui.lab.rememberLabHaptics
import com.example.ui.lab.LabRadius
import com.example.viewmodel.ReaderViewModel

/**
 * Library (Home) tab, rebuilt on the lab design foundation (Milestone 1).
 *
 * LabScaffold + LabLargeTitle ("Library"), grouped sections for collections
 * and Wikipedia spotlights, systemBlue accents, spring expand/collapse and
 * haptics on key taps. All state, ViewModel calls, navigation and dialog
 * flows are unchanged — only the presentation moved.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: ReaderViewModel,
    onNavigateToFeed: () -> Unit,
    onNavigateToDiscover: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val allStories by viewModel.allStories.collectAsStateWithLifecycle()
    val activeStory by viewModel.activeStory.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = labColors()
    val haptics = rememberLabHaptics()

    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showCreateStoryDialog by remember { mutableStateOf<StoryGroup?>(null) }
    var showGTranslateShortcutDialog by remember { mutableStateOf<String?>(null) }
    // Pending deletes: deleting is destructive, so both ask first.
    var groupPendingDelete by remember { mutableStateOf<StoryGroup?>(null) }
    var storyPendingDelete by remember { mutableStateOf<Story?>(null) }

    // Scroll state is rememberSaveable so the tab keeps its scroll position
    // on tab switch.
    val libraryScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    LabScaffold(
        title = "Library",
        scrollState = libraryScrollState,
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (groups.isEmpty()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    LabLargeTitle("Library")
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(LabSpacing.s24)
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "Empty Library",
                                tint = colors.tertiaryLabel,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(LabSpacing.s16))
                            Text(
                                text = "Your Library is empty",
                                style = LabType.title2,
                                color = colors.label
                            )
                            Spacer(modifier = Modifier.height(LabSpacing.s8))
                            Text(
                                text = "Create category groups to organize your bilingual text materials, articles, and book chapters. You can start by loading classic samples or imports.",
                                style = LabType.subheadline,
                                color = colors.secondaryLabel,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 320.dp)
                            )
                            Spacer(modifier = Modifier.height(LabSpacing.s24))
                            Button(
                                onClick = { haptics.tap(); showCreateGroupDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.systemBlue,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(LabRadius.s12)
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(LabSpacing.s8))
                                Text("Create Story Group")
                            }
                        }
                    }
                }
            } else {
                var expandedGroupId by remember { mutableStateOf<Int?>(null) }

                var showCategoriesDialog by remember { mutableStateOf(false) }
                var showStoriesDialog by remember { mutableStateOf(false) }
                var showBookmarksDialog by remember { mutableStateOf(false) }

                val automaticWikiArticles by viewModel.automaticWikipediaArticles.collectAsStateWithLifecycle()
                val isAutomaticWikiLoading by viewModel.isAutomaticWikiLoading.collectAsStateWithLifecycle()
                val wikiLang by viewModel.wikiSelectedLanguage.collectAsStateWithLifecycle()
                val wikiTargetLang by viewModel.wikiTargetLanguage.collectAsStateWithLifecycle()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(libraryScrollState)
                ) {
                    LabLargeTitle("Library")

                    // 1. Dashboard stats
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8),
                        horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                    ) {
                        DashboardStatTile(
                            label = "Categories",
                            value = "${groups.size}",
                            icon = Icons.Default.FolderOpen,
                            onClick = { showCategoriesDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                        DashboardStatTile(
                            label = "Stories",
                            value = "${allStories.size}",
                            icon = Icons.Default.MenuBook,
                            onClick = { showStoriesDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                        val bookmarkedCount = allStories.count { it.lastReadIndex > 0 }
                        DashboardStatTile(
                            label = "Bookmarks",
                            value = "$bookmarkedCount",
                            icon = Icons.Default.CheckCircle,
                            onClick = { showBookmarksDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 2. Primary actions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8),
                        horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                    ) {
                        Button(
                            onClick = { haptics.tap(); showCreateGroupDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(LabRadius.s12),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.systemBlue,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(imageVector = Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(LabSpacing.s8))
                            Text("New Group", style = LabType.callout, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        val currentActiveGroup = expandedGroupId?.let { id -> groups.find { it.id == id } } ?: groups.firstOrNull()
                        Button(
                            onClick = { haptics.tap(); currentActiveGroup?.let { showCreateStoryDialog = it } },
                            enabled = currentActiveGroup != null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(LabRadius.s12),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.card,
                                contentColor = colors.label
                            )
                        ) {
                            Icon(imageVector = Icons.Default.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(LabSpacing.s8))
                            Text("Add Story +", style = LabType.callout, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // 3. Collections — one grouped card; each group is a row
                    // that expands in place (spring) to reveal its stories.
                    LabSection(header = "Collections") {
                        groups.forEachIndexed { index, group ->
                            val isExpanded = expandedGroupId == group.id
                            val groupStories = allStories.filter { it.groupId == group.id }
                            val chevronRotation by animateFloatAsState(
                                targetValue = if (isExpanded) 180f else 0f,
                                animationSpec = LabSpring.content<Float>(),
                                label = "groupChevron"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable {
                                        haptics.tap()
                                        expandedGroupId = if (isExpanded) null else group.id
                                    }
                                    .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8),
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
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(LabSpacing.s12))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.name,
                                        style = LabType.body,
                                        color = colors.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = pluralStringResource(
                                            R.plurals.story_count,
                                            groupStories.size,
                                            groupStories.size
                                        ),
                                        style = LabType.subheadline,
                                        color = colors.secondaryLabel
                                    )
                                }
                                IconButton(
                                    onClick = { haptics.tap(); groupPendingDelete = group },
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Group",
                                        tint = colors.systemRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                                    tint = colors.tertiaryLabel,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer { rotationZ = chevronRotation }
                                )
                            }

                            // Expanded stories drawer, inside the same card.
                            AnimatedVisibility(
                                visible = isExpanded,
                                enter = expandVertically(animationSpec = LabSpring.content<IntSize>()),
                                exit = shrinkVertically(animationSpec = LabSpring.content<IntSize>())
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    HorizontalDivider(
                                        color = colors.separator,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(start = 56.dp)
                                    )
                                    if (groupStories.isEmpty()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = LabSpacing.s16),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Book,
                                                contentDescription = null,
                                                tint = colors.secondaryLabel,
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Spacer(modifier = Modifier.height(LabSpacing.s8))
                                            Text(
                                                text = "No stories inside this category",
                                                style = LabType.subheadline,
                                                color = colors.secondaryLabel
                                            )
                                            Spacer(modifier = Modifier.height(LabSpacing.s8))
                                            Button(
                                                onClick = { haptics.tap(); showCreateStoryDialog = group },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = colors.systemBlue,
                                                    contentColor = Color.White
                                                ),
                                                shape = RoundedCornerShape(LabRadius.s12)
                                            ) {
                                                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                                Spacer(modifier = Modifier.width(LabSpacing.s8))
                                                Text("Add Story", style = LabType.headline)
                                            }
                                        }
                                    } else {
                                        groupStories.forEachIndexed { storyIdx, story ->
                                            val isSelected = activeStory?.id == story.id
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(if (isSelected) colors.fill else Color.Transparent)
                                                    .clickable {
                                                        haptics.tap()
                                                        viewModel.selectStory(story)
                                                        Toast.makeText(context, "Opening story: ${story.title}", Toast.LENGTH_SHORT).show()
                                                        onNavigateToFeed()
                                                    }
                                                    .padding(
                                                        start = 56.dp,
                                                        end = LabSpacing.s16,
                                                        top = LabSpacing.s8,
                                                        bottom = LabSpacing.s8
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(RoundedCornerShape(LabRadius.s8))
                                                        .background(if (isSelected) colors.systemBlue else colors.fill),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "%02d".format(storyIdx + 1),
                                                        style = LabType.caption1.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isSelected) Color.White else colors.label
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(LabSpacing.s8))
                                                Text(
                                                    text = story.title,
                                                    style = LabType.body,
                                                    color = colors.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    imageVector = if (story.lastReadIndex > 0) Icons.Default.Bookmark else Icons.Default.PlayArrow,
                                                    contentDescription = if (story.lastReadIndex > 0) "In progress" else "Not started",
                                                    tint = if (story.lastReadIndex > 0) colors.systemBlue else colors.tertiaryLabel,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                IconButton(
                                                    onClick = { haptics.tap(); storyPendingDelete = story },
                                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Delete Story",
                                                        tint = colors.secondaryLabel,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (index < groups.size - 1) {
                                HorizontalDivider(
                                    color = colors.separator,
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(start = 56.dp)
                                )
                            }
                        }
                    }

                    // 4. Wikipedia Spotlights — list rows with thumbnails.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = LabSpacing.s16,
                                end = LabSpacing.s16,
                                top = LabSpacing.s24,
                                bottom = LabSpacing.s8
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wikipedia Spotlights",
                                style = LabType.title2,
                                color = colors.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Daily Bilingual Reads in ${wikiLang.uppercase()}",
                                style = LabType.subheadline,
                                color = colors.secondaryLabel
                            )
                        }
                        IconButton(
                            onClick = { haptics.tap(); viewModel.loadAutomaticWikipediaArticles(wikiLang) },
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(LabRadius.s28))
                                .background(colors.fill)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sync spot news",
                                tint = colors.systemBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (isAutomaticWikiLoading) {
                        // Static loading placeholder: fixed-height rows matching
                        // the loaded article rows, no shimmer and no animation,
                        // so the layout never jumps.
                        LabSection {
                            repeat(2) { idx ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(LabSpacing.s16),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(LabRadius.s12))
                                            .background(colors.fill)
                                    )
                                    Spacer(modifier = Modifier.width(LabSpacing.s12))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.8f)
                                                .height(LabSpacing.s16)
                                                .background(colors.fill, RoundedCornerShape(LabRadius.s8))
                                        )
                                        Spacer(modifier = Modifier.height(LabSpacing.s8))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.6f)
                                                .height(LabSpacing.s8)
                                                .background(colors.fill, RoundedCornerShape(LabRadius.s8))
                                        )
                                    }
                                }
                                if (idx == 0) {
                                    HorizontalDivider(
                                        color = colors.separator,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(start = 92.dp)
                                    )
                                }
                            }
                        }
                    } else if (automaticWikiArticles.isEmpty()) {
                        LabSection {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = LabSpacing.s16),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Article,
                                    contentDescription = null,
                                    tint = colors.secondaryLabel,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(LabSpacing.s8))
                                Text(
                                    text = "No spotlight articles found.",
                                    style = LabType.subheadline,
                                    color = colors.secondaryLabel
                                )
                                Spacer(modifier = Modifier.height(LabSpacing.s8))
                                Button(
                                    onClick = { haptics.tap(); viewModel.loadAutomaticWikipediaArticles(wikiLang) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.systemBlue,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(LabRadius.s12)
                                ) {
                                    Text("Refresh", style = LabType.headline)
                                }
                            }
                        }
                    } else {
                        LabSection {
                            automaticWikiArticles.forEachIndexed { idx, article ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.tap()
                                            viewModel.selectAndTranslateWikipediaArticle(
                                                lang = wikiLang,
                                                targetLang = wikiTargetLang,
                                                title = article.title
                                            )
                                            Toast.makeText(context, "Consulting Wikipedia: ${article.title}", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(LabSpacing.s16),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(LabRadius.s12))
                                            .background(colors.fill),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!article.imageUrl.isNullOrEmpty()) {
                                            AsyncImage(
                                                model = coil.request.ImageRequest.Builder(context)
                                                    .data(article.imageUrl!!.let { u -> if (u.startsWith("//")) "https:" + u else u.replace("http://", "https://") })
                                                    .addHeader("User-Agent", "BilingualReader/1.0 (Android; contact: app user)")
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = "Spotlight Banner",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.MenuBook,
                                                contentDescription = null,
                                                tint = colors.secondaryLabel,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(LabSpacing.s12))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = article.title,
                                            style = LabType.headline,
                                            color = colors.label,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (article.snippet.isNotBlank()) article.snippet else "Press to open live bilingual translation read...",
                                            style = LabType.subheadline,
                                            color = colors.secondaryLabel,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.tertiaryLabel,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (idx < automaticWikiArticles.size - 1) {
                                    HorizontalDivider(
                                        color = colors.separator,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(start = 92.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(LabSpacing.s24))
                }

                // Stat-tile sheets (inside the else branch: they expand groups).
                if (showCategoriesDialog) {
                    LabSheet(onDismissRequest = { showCategoriesDialog = false }) {
                        Text("All Categories", style = LabType.title3, color = colors.label)
                        Spacer(modifier = Modifier.height(LabSpacing.s8))
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                        ) {
                            items(groups, key = { grp -> grp.id }) { grp ->
                                val count = allStories.count { it.groupId == grp.id }
                                LabRow(
                                    title = grp.name,
                                    subtitle = pluralStringResource(R.plurals.story_count, count, count),
                                    icon = Icons.Default.Folder,
                                    showChevron = true,
                                    divider = false,
                                    onClick = {
                                        expandedGroupId = grp.id
                                        showCategoriesDialog = false
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(LabSpacing.s16))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = { showCategoriesDialog = false },
                                colors = ButtonDefaults.textButtonColors(contentColor = colors.systemBlue)
                            ) {
                                Text("Close")
                            }
                        }
                    }
                }

                if (showStoriesDialog) {
                    LabSheet(onDismissRequest = { showStoriesDialog = false }) {
                        Text("All Stories", style = LabType.title3, color = colors.label)
                        Spacer(modifier = Modifier.height(LabSpacing.s8))
                        if (allStories.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                EmptyState(
                                    icon = Icons.Default.Book,
                                    message = "No stories in your library yet.",
                                    actionLabel = "Browse Discover",
                                    onAction = onNavigateToDiscover
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 300.dp),
                                verticalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                            ) {
                                items(allStories, key = { story -> story.id }) { story ->
                                    val grp = groups.find { it.id == story.groupId }
                                    LabRow(
                                        title = story.title,
                                        subtitle = grp?.name ?: "No Category",
                                        icon = Icons.Default.PlayArrow,
                                        showChevron = true,
                                        divider = false,
                                        onClick = {
                                            viewModel.selectStory(story)
                                            Toast.makeText(context, "Opening story: ${story.title}", Toast.LENGTH_SHORT).show()
                                            onNavigateToFeed()
                                            showStoriesDialog = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(LabSpacing.s16))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = { showStoriesDialog = false },
                                colors = ButtonDefaults.textButtonColors(contentColor = colors.systemBlue)
                            ) {
                                Text("Close")
                            }
                        }
                    }
                }

                if (showBookmarksDialog) {
                    LabSheet(onDismissRequest = { showBookmarksDialog = false }) {
                        Text("Saved Bookmarks", style = LabType.title3, color = colors.label)
                        Spacer(modifier = Modifier.height(LabSpacing.s8))
                        val bookmarkedStories = allStories.filter { it.lastReadIndex > 0 }
                        if (bookmarkedStories.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                EmptyState(
                                    icon = Icons.Default.Bookmark,
                                    message = "No active bookmarks.",
                                    actionLabel = "Read a story",
                                    onAction = onNavigateToFeed
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 300.dp),
                                verticalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                            ) {
                                items(bookmarkedStories, key = { story -> story.id }) { story ->
                                    val grp = groups.find { it.id == story.groupId }
                                    LabRow(
                                        title = story.title,
                                        subtitle = "${grp?.name ?: "No Category"} • Card #${story.lastReadIndex + 1}",
                                        icon = Icons.Default.Bookmark,
                                        showChevron = true,
                                        divider = false,
                                        onClick = {
                                            viewModel.selectStory(story)
                                            Toast.makeText(context, "Resuming story: ${story.title}", Toast.LENGTH_SHORT).show()
                                            onNavigateToFeed()
                                            showBookmarksDialog = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(LabSpacing.s16))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = { showBookmarksDialog = false },
                                colors = ButtonDefaults.textButtonColors(contentColor = colors.systemBlue)
                            ) {
                                Text("Close")
                            }
                        }
                    }
                }
            }

            // Immersive Live Wikipedia Reader view overlay.
            val activeWikiArticle by viewModel.activeWikipediaArticle.collectAsStateWithLifecycle()
            activeWikiArticle?.let { article ->
                WikipediaReaderComponent(
                    viewModel = viewModel,
                    article = article,
                    onClose = { viewModel.closeWikipediaArticle() }
                )
            }
        }
    }

    // Dialog: Create Category Group
    if (showCreateGroupDialog) {
        LabSheet(onDismissRequest = { showCreateGroupDialog = false }) {
            var groupNameInput by remember { mutableStateOf("") }

            Text(
                text = "Create Group Category",
                style = LabType.title3,
                color = colors.label
            )
            Spacer(modifier = Modifier.height(LabSpacing.s16))

            OutlinedTextField(
                value = groupNameInput,
                onValueChange = { groupNameInput = it },
                placeholder = { Text("E.g. German Readings, Italian Clips") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(LabRadius.s12),
                colors = labTextFieldColors()
            )

            Spacer(modifier = Modifier.height(LabSpacing.s24))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { showCreateGroupDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.systemBlue)
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(LabSpacing.s8))
                Button(
                    onClick = {
                        haptics.confirm()
                        viewModel.addGroup(groupNameInput)
                        showCreateGroupDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.systemBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(LabRadius.s12)
                ) {
                    Text("Create")
                }
            }
        }
    }

    // Confirm before deleting a group (and all its stories).
    groupPendingDelete?.let { group ->
        LabSheet(onDismissRequest = { groupPendingDelete = null }) {
            Text("Delete group?", style = LabType.title3, color = colors.label)
            Spacer(modifier = Modifier.height(LabSpacing.s8))
            Text(
                "“${group.name}” and all its stories will be permanently deleted.",
                style = LabType.body,
                color = colors.secondaryLabel
            )
            Spacer(modifier = Modifier.height(LabSpacing.s16))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { groupPendingDelete = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.systemBlue)
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(LabSpacing.s8))
                TextButton(
                    onClick = {
                        haptics.confirm()
                        viewModel.deleteGroup(group)
                        groupPendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.systemRed)
                ) {
                    Text("Delete")
                }
            }
        }
    }

    // Confirm before deleting a story.
    storyPendingDelete?.let { story ->
        LabSheet(onDismissRequest = { storyPendingDelete = null }) {
            Text("Delete story?", style = LabType.title3, color = colors.label)
            Spacer(modifier = Modifier.height(LabSpacing.s8))
            Text(
                "“${story.title}” and its sentences will be permanently deleted.",
                style = LabType.body,
                color = colors.secondaryLabel
            )
            Spacer(modifier = Modifier.height(LabSpacing.s16))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { storyPendingDelete = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.systemBlue)
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(LabSpacing.s8))
                TextButton(
                    onClick = {
                        haptics.confirm()
                        viewModel.deleteStory(story)
                        storyPendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.systemRed)
                ) {
                    Text("Delete")
                }
            }
        }
    }

    // Google Translate Shortcut App Launcher overlay dialog (Premium Add-On)
    showGTranslateShortcutDialog?.let { currentLabel ->
        LabSheet(onDismissRequest = { showGTranslateShortcutDialog = null }) {
            var translateTextInput by remember { mutableStateOf("") }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Translate,
                    contentDescription = "Google Translate Toolkit",
                    tint = colors.systemBlue,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(LabSpacing.s8))
                Text(
                    text = "Google Translate Quick Tool",
                    style = LabType.title3,
                    color = colors.label
                )
            }

            Spacer(modifier = Modifier.height(LabSpacing.s8))

            Text(
                text = "Access Google Scholar translation instantly! Paste any difficult word, line, or idiom you are studying from your list below to translate in the target Google Translate utility:",
                style = LabType.subheadline,
                color = colors.secondaryLabel
            )

            Spacer(modifier = Modifier.height(LabSpacing.s16))

            OutlinedTextField(
                value = translateTextInput,
                onValueChange = { translateTextInput = it },
                placeholder = { Text("Type word / paste idiom here...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                shape = RoundedCornerShape(LabRadius.s12),
                colors = labTextFieldColors()
            )

            Spacer(modifier = Modifier.height(LabSpacing.s24))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { showGTranslateShortcutDialog = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.systemBlue)
                ) {
                    Text("Dismiss")
                }
                Spacer(modifier = Modifier.width(LabSpacing.s8))
                Button(
                    onClick = {
                        if (translateTextInput.isNotBlank()) {
                            try {
                                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, translateTextInput)
                                    `package` = "com.google.android.apps.translate"
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                val encodedText = java.net.URLEncoder.encode(translateTextInput, "UTF-8")
                                val webIntent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://translate.google.com/?sl=auto&tl=en&text=$encodedText&op=translate")
                                )
                                context.startActivity(webIntent)
                            }
                        }
                        showGTranslateShortcutDialog = null
                    },
                    enabled = translateTextInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.systemBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(LabRadius.s12)
                ) {
                    Text("Open Translate App")
                }
            }
        }
    }

    // Dialog: Create Story inside selected Category Group (Contains Direct File Import contract)
    showCreateStoryDialog?.let { targetGroup ->
        LabSheet(onDismissRequest = { showCreateStoryDialog = null }) {
            var storyTitleInput by remember { mutableStateOf("") }
            var rawBilingualContentInput by remember { mutableStateOf("") }

            val filePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri ->
                uri?.let {
                    val contentResolver = context.contentResolver
                    try {
                        contentResolver.openInputStream(uri)?.use { inputStream ->
                            val txt = inputStream.bufferedReader().use { reader -> reader.readText() }
                            rawBilingualContentInput = txt
                            Toast.makeText(context, "Loaded file contents into editor!", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Error loading file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }

            // Tall sheet: scroll so nothing clips on small screens.
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Add Story to '${targetGroup.name}'",
                    style = LabType.title3,
                    color = colors.label
                )
                Spacer(modifier = Modifier.height(LabSpacing.s16))

                OutlinedTextField(
                    value = storyTitleInput,
                    onValueChange = { storyTitleInput = it },
                    label = { Text("Story Title") },
                    placeholder = { Text("E.g. Chapter 1, Short Story") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(LabRadius.s12),
                    colors = labTextFieldColors()
                )

                Spacer(modifier = Modifier.height(LabSpacing.s16))

                Text(
                    text = "Bilingual text input (formatted: Original | Translation per line):",
                    style = LabType.subheadline,
                    color = colors.secondaryLabel
                )
                Spacer(modifier = Modifier.height(LabSpacing.s4))

                OutlinedTextField(
                    value = rawBilingualContentInput,
                    onValueChange = { rawBilingualContentInput = it },
                    placeholder = { Text("Or write/paste sentences here...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    shape = RoundedCornerShape(LabRadius.s12),
                    colors = labTextFieldColors()
                )

                Spacer(modifier = Modifier.height(LabSpacing.s16))

                // Import Text File Trigger Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LabRadius.s12))
                        .background(colors.fill)
                        .clickable {
                            haptics.tap()
                            filePickerLauncher.launch("text/plain")
                        }
                        .padding(LabSpacing.s16),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = "Upload Text File",
                        tint = colors.systemBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(LabSpacing.s8))
                    Text(
                        text = "Import from a (.txt) Text File",
                        style = LabType.subheadline.copy(fontWeight = FontWeight.Bold),
                        color = colors.systemBlue
                    )
                }

                Spacer(modifier = Modifier.height(LabSpacing.s24))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showCreateStoryDialog = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.systemBlue)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(LabSpacing.s8))
                    Button(
                        onClick = {
                            haptics.confirm()
                            viewModel.addStoryToGroup(
                                groupId = targetGroup.id,
                                title = storyTitleInput,
                                content = rawBilingualContentInput,
                                onSuccess = {
                                    showCreateStoryDialog = null
                                    onNavigateToFeed()
                                }
                            )
                        },
                        enabled = storyTitleInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.systemBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(LabRadius.s12)
                    ) {
                        Text("Create & Read")
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = labColors()
    val haptics = rememberLabHaptics()
    Surface(
        modifier = modifier.clickable { haptics.tap(); onClick() },
        color = colors.card,
        shape = RoundedCornerShape(LabRadius.s16)
    ) {
        Column(
            modifier = Modifier
                .padding(LabSpacing.s16)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.systemBlue,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(LabSpacing.s8))
            Text(
                text = value,
                style = LabType.title2,
                color = colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = LabType.footnote,
                color = colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Lab-styled text field colors (systemBlue focus, separator border, lab text). */
@Composable
private fun labTextFieldColors(): TextFieldColors {
    val colors = labColors()
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.label,
        unfocusedTextColor = colors.label,
        focusedBorderColor = colors.systemBlue,
        unfocusedBorderColor = colors.separator,
        cursorColor = colors.systemBlue,
        focusedLabelColor = colors.systemBlue,
        unfocusedLabelColor = colors.secondaryLabel,
        focusedPlaceholderColor = colors.tertiaryLabel,
        unfocusedPlaceholderColor = colors.tertiaryLabel
    )
}
