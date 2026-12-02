package com.example.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlinx.coroutines.launch
import com.example.R
import com.example.model.Story
import com.example.model.StoryGroup
import com.example.viewmodel.ReaderViewModel
import com.example.ui.theme.DsElevation
import com.example.ui.theme.DsShapes
import com.example.ui.theme.DsSizes
import com.example.ui.theme.DsSpacing
import com.example.ui.theme.DsType
import com.example.ui.theme.rememberDsPalette
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: ReaderViewModel,
    onNavigateToFeed: () -> Unit,
    onNavigateToDiscover: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val groups by viewModel.groups.collectAsState()
    val allStories by viewModel.allStories.collectAsState()
    val activeStory by viewModel.activeStory.collectAsState()
    val context = LocalContext.current
    val ds = rememberDsPalette()

    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showCreateStoryDialog by remember { mutableStateOf<StoryGroup?>(null) }
    var showGTranslateShortcutDialog by remember { mutableStateOf<String?>(null) }
    // Pending deletes: deleting is destructive, so both ask first (was one tap).
    var groupPendingDelete by remember { mutableStateOf<StoryGroup?>(null) }
    var storyPendingDelete by remember { mutableStateOf<Story?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        if (groups.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(DsSpacing.Large)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.lucide_graduation_cap),
                        contentDescription = "Empty Library",
                        tint = ds.secondary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(DsSpacing.Medium))
                    Text(
                        text = "Your Library is empty",
                        style = DsType.Title2.copy(fontWeight = FontWeight.Bold),
                        color = ds.primary
                    )
                    Spacer(modifier = Modifier.height(DsSpacing.Small))
                    Text(
                        text = "Create category groups to organize your bilingual text materials, articles, and book chapters. You can start by loading classic samples or imports.",
                        style = DsType.BodySmall,
                        color = ds.secondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 320.dp)
                    )
                    Spacer(modifier = Modifier.height(DsSpacing.Large))
                    Button(
                        onClick = { showCreateGroupDialog = true }
                    ) {
                        Icon(painter = painterResource(R.drawable.lucide_plus), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                        Text("Create Story Group")
                    }
                }
            }
        } else {
            var expandedGroupId by remember { mutableStateOf<Int?>(null) }

            var showCategoriesDialog by remember { mutableStateOf(false) }
            var showStoriesDialog by remember { mutableStateOf(false) }
            var showBookmarksDialog by remember { mutableStateOf(false) }

            val automaticWikiArticles by viewModel.automaticWikipediaArticles.collectAsState()
            val isAutomaticWikiLoading by viewModel.isAutomaticWikiLoading.collectAsState()
            val wikiLang by viewModel.wikiSelectedLanguage.collectAsState()
            val wikiTargetLang by viewModel.wikiTargetLanguage.collectAsState()

            // Scroll state is rememberSaveable (Polish PR D) so the tab
            // Crossfade keeps the scroll position on tab switch.
            val libraryScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(libraryScrollState)
                    .padding(top = DsSpacing.XSmall, bottom = DsSpacing.Large),
                verticalArrangement = Arrangement.Top
            ) {
                // 1. Dashboard Stats Tiles Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DsSpacing.Medium, vertical = DsSpacing.Small),
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    DashboardStatTile(
                        label = "Categories",
                        value = "${groups.size}",
                        icon = painterResource(R.drawable.lucide_folder_open),
                        onClick = { showCategoriesDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    DashboardStatTile(
                        label = "Stories",
                        value = "${allStories.size}",
                        icon = painterResource(R.drawable.lucide_book_open),
                        onClick = { showStoriesDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    val bookmarkedCount = allStories.count { it.lastReadIndex > 0 }
                    DashboardStatTile(
                        label = "Bookmarks",
                        value = "$bookmarkedCount",
                        icon = painterResource(R.drawable.lucide_circle_check),
                        onClick = { showBookmarksDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                // 2. Control buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DsSpacing.Medium, vertical = DsSpacing.Small),
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    Button(
                        onClick = { showCreateGroupDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = DsSizes.MinTouchTarget)
                            .shadow(
                                elevation = DsElevation.Subtle,
                                clip = false,
                                shape = RoundedCornerShape(DsShapes.Button),
                                ambientColor = DsElevation.SubtleShadow,
                                spotColor = DsElevation.SubtleShadow
                            ),
                        shape = RoundedCornerShape(DsShapes.Button),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ds.accent,
                            contentColor = ds.onAccent
                        )
                    ) {
                        Icon(painter = painterResource(R.drawable.lucide_folder_plus), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                        Text("New Group", style = DsType.Footnote, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    val currentActiveGroup = expandedGroupId?.let { id -> groups.find { it.id == id } } ?: groups.firstOrNull()
                    Button(
                        onClick = { currentActiveGroup?.let { showCreateStoryDialog = it } },
                        enabled = currentActiveGroup != null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = DsSizes.MinTouchTarget),
                        shape = RoundedCornerShape(DsShapes.Button),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ds.surfaceElevated,
                            contentColor = ds.primary
                        )
                    ) {
                        Icon(painter = painterResource(R.drawable.lucide_file_plus), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                        Text("Add Story +", style = DsType.Footnote, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.height(DsSpacing.Small))

                // 3. Responsive Collections Grid (fits 100% inside screen width, zero overlap)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DsSpacing.Medium)
                ) {
                    val columns = when {
                        maxWidth < 320.dp -> 1
                        maxWidth >= 640.dp -> 3
                        else -> 2
                    }
                    val groupRows = remember(groups, columns) { groups.chunked(columns) }

                    Column(verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)) {
                        groupRows.forEach { rowGroups ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                            ) {
                                rowGroups.forEach { group ->
                                    val index = groups.indexOfFirst { it.id == group.id }.coerceAtLeast(0)
                                    val isExpanded = expandedGroupId == group.id
                                    val groupStories = allStories.filter { it.groupId == group.id }

                                    // Neutral category card (DS PR 3): solid ds.surface,
                                    // 1dp ds.border, no gradient. DS PR 7 adds the shared
                                    // subtle elevation (4dp, black 14%) — borders unchanged.
                                    Card(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(172.dp)
                                            .shadow(
                                                elevation = DsElevation.Subtle,
                                                clip = false,
                                                shape = RoundedCornerShape(DsShapes.CardSmall),
                                                ambientColor = DsElevation.SubtleShadow,
                                                spotColor = DsElevation.SubtleShadow
                                            )
                                            .clickable {
                                                expandedGroupId = if (isExpanded) null else group.id
                                            },
                                        colors = CardDefaults.cardColors(containerColor = ds.surface),
                                        shape = RoundedCornerShape(DsShapes.CardSmall),
                                        border = androidx.compose.foundation.BorderStroke(DsShapes.BorderWidth, ds.border)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(DsSpacing.Medium)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                // Top metadata & index badge (no overlap)
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "CATEGORY #${index + 1}",
                                                            style = DsType.Caption.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                letterSpacing = 1.sp,
                                                                color = ds.accent
                                                            ),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Spacer(modifier = Modifier.width(DsSpacing.XSmall))
                                                        Text(
                                                            text = "%02d".format(index + 1),
                                                            style = DsType.Headline.copy(
                                                                fontWeight = FontWeight.Black,
                                                                color = ds.secondary
                                                            )
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.height(DsSpacing.XSmall))

                                                    Text(
                                                        text = group.name,
                                                        style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                                                        color = ds.primary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )

                                                    Spacer(modifier = Modifier.height(DsSpacing.Small))

                                                    Surface(
                                                        color = ds.surfaceElevated,
                                                        shape = RoundedCornerShape(DsShapes.ButtonSmall)
                                                    ) {
                                                        Text(
                                                            text = pluralStringResource(
                                                                R.plurals.story_count,
                                                                groupStories.size,
                                                                groupStories.size
                                                            ),
                                                            style = DsType.Caption.copy(fontWeight = FontWeight.Bold),
                                                            color = ds.accent,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = DsSpacing.Small, vertical = DsSpacing.XSmall)
                                                        )
                                                    }
                                                }

                                                // Bottom card actions
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                                                    ) {
                                                        IconButton(
                                                            onClick = { showCreateStoryDialog = group },
                                                            colors = IconButtonDefaults.iconButtonColors(
                                                                containerColor = ds.surfaceElevated
                                                            ),
                                                            modifier = Modifier.sizeIn(minWidth = DsSizes.MinTouchTarget, minHeight = DsSizes.MinTouchTarget)
                                                        ) {
                                                            Icon(
                                                                painter = painterResource(R.drawable.lucide_file_plus),
                                                                contentDescription = "Quick Add Story Inside",
                                                                tint = ds.primary,
                                                                modifier = Modifier.size(DsSizes.IconSmall)
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { groupPendingDelete = group },
                                                            colors = IconButtonDefaults.iconButtonColors(
                                                                containerColor = ds.surfaceElevated
                                                            ),
                                                            modifier = Modifier.sizeIn(minWidth = DsSizes.MinTouchTarget, minHeight = DsSizes.MinTouchTarget)
                                                        ) {
                                                            Icon(
                                                                painter = painterResource(R.drawable.lucide_trash),
                                                                contentDescription = "Delete Group",
                                                                tint = ds.error,
                                                                modifier = Modifier.size(DsSizes.IconSmall)
                                                            )
                                                        }
                                                    }

                                                    Box(
                                                        modifier = Modifier
                                                            .sizeIn(minWidth = DsSizes.MinTouchTarget, minHeight = DsSizes.MinTouchTarget)
                                                            .clip(RoundedCornerShape(DsShapes.Input))
                                                            .background(ds.surfaceElevated),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(if (isExpanded) R.drawable.lucide_chevron_up else R.drawable.lucide_chevron_down),
                                                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                                                            tint = ds.primary,
                                                            modifier = Modifier.size(DsSizes.IconSmall)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Keep trailing partial row aligned cleanly
                                repeat(columns - rowGroups.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }

                            // Full-width expanded stories drawer below this row
                            val expandedGroupInRow = rowGroups.find { it.id == expandedGroupId }
                            AnimatedVisibility(visible = expandedGroupInRow != null) {
                                expandedGroupInRow?.let { expGroup ->
                                    val expStories = allStories.filter { it.groupId == expGroup.id }
                                    // Neutral expanded drawer (DS PR 3): same treatment
                                    // as the category card — solid ds.surface, 1dp border.
                                    // DS PR 7: same shared subtle elevation as the card.
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .shadow(
                                                elevation = DsElevation.Subtle,
                                                clip = false,
                                                shape = RoundedCornerShape(DsShapes.CardSmall),
                                                ambientColor = DsElevation.SubtleShadow,
                                                spotColor = DsElevation.SubtleShadow
                                            ),
                                        colors = CardDefaults.cardColors(containerColor = ds.surface),
                                        shape = RoundedCornerShape(DsShapes.CardSmall),
                                        border = androidx.compose.foundation.BorderStroke(DsShapes.BorderWidth, ds.border)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(DsSpacing.Medium),
                                            verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = expGroup.name,
                                                    style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                                                    color = ds.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = pluralStringResource(
                                                        R.plurals.story_count,
                                                        expStories.size,
                                                        expStories.size
                                                    ),
                                                    style = DsType.Caption.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = ds.accent
                                                    )
                                                )
                                            }

                                            HorizontalDivider(color = ds.border, thickness = 1.dp)

                                            if (expStories.isEmpty()) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = DsSpacing.Medium),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.lucide_book),
                                                        contentDescription = null,
                                                        tint = ds.secondary,
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(DsSpacing.Small))
                                                    Text(
                                                        text = "No stories inside this category",
                                                        style = DsType.Footnote.copy(fontWeight = FontWeight.Bold),
                                                        color = ds.secondary
                                                    )
                                                    Spacer(modifier = Modifier.height(DsSpacing.Small))
                                                    Button(
                                                        onClick = { showCreateStoryDialog = expGroup },
                                                        // DS PR 7: shared subtle elevation on this
                                                        // primary accent button.
                                                        modifier = Modifier.shadow(
                                                            elevation = DsElevation.Subtle,
                                                            clip = false,
                                                            shape = RoundedCornerShape(DsShapes.Input),
                                                            ambientColor = DsElevation.SubtleShadow,
                                                            spotColor = DsElevation.SubtleShadow
                                                        ),
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = ds.accent,
                                                            contentColor = ds.onAccent
                                                        ),
                                                        shape = RoundedCornerShape(DsShapes.Input)
                                                    ) {
                                                        Icon(painter = painterResource(R.drawable.lucide_plus), contentDescription = null, modifier = Modifier.size(DsSizes.IconSmall))
                                                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                                                        Text("Add Story", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            } else {
                                                expStories.forEachIndexed { storyIdx, story ->
                                                    val isSelected = activeStory?.id == story.id
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(DsShapes.Input))
                                                            .background(
                                                                if (isSelected) ds.surfaceElevated
                                                                else Color.Transparent
                                                            )
                                                            .clickable {
                                                                viewModel.selectStory(story)
                                                                Toast.makeText(context, "Opening story: ${story.title}", Toast.LENGTH_SHORT).show()
                                                                onNavigateToFeed()
                                                            }
                                                            .padding(horizontal = DsSpacing.Medium, vertical = DsSpacing.Small),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(RoundedCornerShape(DsShapes.ButtonSmall))
                                                                .background(
                                                                    if (isSelected) ds.accent
                                                                    else ds.surfaceElevated
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "%02d".format(storyIdx + 1),
                                                                style = DsType.Caption.copy(
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (isSelected) ds.onAccent else ds.primary
                                                                )
                                                            )
                                                        }

                                                        Spacer(modifier = Modifier.width(DsSpacing.Small))

                                                        Text(
                                                            text = story.title,
                                                            style = DsType.BodySmall.copy(fontWeight = FontWeight.Medium),
                                                            color = ds.primary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )

                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(DsSpacing.XSmall)
                                                        ) {
                                                            Icon(
                                                                painter = painterResource(if (story.lastReadIndex > 0) R.drawable.lucide_bookmark else R.drawable.lucide_play),
                                                                contentDescription = if (story.lastReadIndex > 0) "In progress" else "Not started",
                                                                tint = if (story.lastReadIndex > 0) ds.success else ds.secondary,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            IconButton(
                                                                onClick = { storyPendingDelete = story },
                                                                modifier = Modifier.sizeIn(minWidth = DsSizes.MinTouchTarget, minHeight = DsSizes.MinTouchTarget)
                                                            ) {
                                                                Icon(
                                                                    painter = painterResource(R.drawable.lucide_x),
                                                                    contentDescription = "Delete Story",
                                                                    tint = ds.secondary,
                                                                    modifier = Modifier.size(DsSizes.IconSmall)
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
                }

                // 4. AUTOMATIC WIKIPEDIA SPOTLIGHTS (Properly inside Column, below Collections Grid)
                Spacer(modifier = Modifier.height(DsSpacing.Large))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DsSpacing.Medium),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.lucide_globe),
                                contentDescription = null,
                                tint = ds.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "WIKIPEDIA SPOTLIGHTS",
                                style = DsType.Caption.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                ),
                                color = ds.accent
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Daily Bilingual Reads in ${wikiLang.uppercase()}",
                            style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                            color = ds.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { viewModel.loadAutomaticWikipediaArticles(wikiLang) },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = ds.surfaceElevated,
                            contentColor = ds.primary
                        ),
                        modifier = Modifier.sizeIn(minWidth = DsSizes.MinTouchTarget, minHeight = DsSizes.MinTouchTarget)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.lucide_refresh_cw),
                            contentDescription = "Sync spot news",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(DsSpacing.Small))

                if (isAutomaticWikiLoading) {
                    // Static loading placeholder (Polish PR C): fixed-height
                    // cards matching the loaded article cards (216dp), no
                    // shimmer and no animation, so the layout never jumps.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DsSpacing.Medium),
                        horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                    ) {
                        repeat(2) {
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(216.dp),
                                shape = RoundedCornerShape(DsShapes.CardSmall),
                                colors = CardDefaults.cardColors(
                                    containerColor = ds.surfaceElevated
                                )
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(92.dp)
                                            .background(ds.surface)
                                    )
                                    Spacer(modifier = Modifier.height(DsSpacing.Small))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.8f)
                                            .height(DsSpacing.Medium)
                                            .padding(start = DsSpacing.Medium)
                                            .background(ds.surface, RoundedCornerShape(4.dp))
                                    )
                                    Spacer(modifier = Modifier.height(DsSpacing.Small))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.6f)
                                            .height(DsSpacing.Small)
                                            .padding(start = DsSpacing.Medium)
                                            .background(ds.surface, RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                } else if (automaticWikiArticles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DsSpacing.Medium, vertical = DsSpacing.Medium),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyState(
                            icon = painterResource(R.drawable.lucide_newspaper),
                            message = "No spotlight articles found.",
                            actionLabel = "Refresh",
                            onAction = { viewModel.loadAutomaticWikipediaArticles(wikiLang) }
                        )
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DsSpacing.Medium)
                    ) {
                        val wikiColumns = when {
                            maxWidth < 320.dp -> 1
                            maxWidth >= 640.dp -> 3
                            else -> 2
                        }
                        val wikiRows = remember(automaticWikiArticles, wikiColumns) {
                            automaticWikiArticles.chunked(wikiColumns)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)) {
                            wikiRows.forEach { rowArticles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                                ) {
                                    rowArticles.forEach { article ->
                                        Card(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(216.dp)
                                                // DS PR 7: unified to the shared subtle elevation
                                                // (was a plain 2dp shadow with default colours).
                                                .shadow(
                                                    elevation = DsElevation.Subtle,
                                                    clip = false,
                                                    shape = RoundedCornerShape(DsShapes.CardSmall),
                                                    ambientColor = DsElevation.SubtleShadow,
                                                    spotColor = DsElevation.SubtleShadow
                                                )
                                                .clip(RoundedCornerShape(DsShapes.CardSmall))
                                                .clickable {
                                                    viewModel.selectAndTranslateWikipediaArticle(
                                                        lang = wikiLang,
                                                        targetLang = wikiTargetLang,
                                                        title = article.title
                                                    )
                                                    Toast.makeText(context, "Consulting Wikipedia: ${article.title}", Toast.LENGTH_SHORT).show()
                                                },
                                            colors = CardDefaults.cardColors(
                                                containerColor = ds.surfaceElevated
                                            )
                                        ) {
                                            Column(modifier = Modifier.fillMaxSize()) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(92.dp)
                                                        .background(ds.surface)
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
                                                        Box(
                                                            modifier = Modifier.fillMaxSize().background(
                                                                androidx.compose.ui.graphics.Brush.linearGradient(
                                                                    getCollectionGradient(article.pageId.toInt())
                                                                )
                                                            ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                painter = painterResource(R.drawable.lucide_book_open),
                                                                contentDescription = null,
                                                                tint = Color.White.copy(alpha = 0.6f),
                                                                modifier = Modifier.size(32.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(DsSpacing.Medium),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = article.title,
                                                        style = DsType.BodySmall.copy(fontWeight = FontWeight.Bold),
                                                        color = ds.primary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )

                                                    Text(
                                                        text = if (article.snippet.isNotBlank()) article.snippet else "Press to open live bilingual translation read...",
                                                        style = DsType.Caption,
                                                        color = ds.secondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    repeat(wikiColumns - rowArticles.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Popups / Overlays for each top stat tile when pressed
            if (showCategoriesDialog) {
                Dialog(onDismissRequest = { showCategoriesDialog = false }) {
                    Surface(
                        shape = RoundedCornerShape(DsShapes.Sheet),
                        border = androidx.compose.foundation.BorderStroke(DsShapes.BorderWidth, ds.border),
                        color = ds.surfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(DsSpacing.Medium)
                            .widthIn(max = 400.dp)
                    ) {
                        Column(modifier = Modifier.padding(DsSpacing.Large)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                            ) {
                                Icon(painter = painterResource(R.drawable.lucide_folder), contentDescription = null, tint = ds.accent)
                                Text("All Categories", style = DsType.Title2.copy(fontWeight = FontWeight.Bold))
                            }
                            Spacer(modifier = Modifier.height(DsSpacing.Medium))
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 300.dp),
                                verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                            ) {
                                itemsIndexed(groups) { idx, grp ->
                                    val count = allStories.count { it.groupId == grp.id }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(DsShapes.CardSmall))
                                            .background(ds.surfaceElevated)
                                            .clickable {
                                                expandedGroupId = grp.id
                                                showCategoriesDialog = false
                                            }
                                            .padding(DsSpacing.Medium),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(grp.name, fontWeight = FontWeight.Bold, color = ds.primary)
                                            Text(
                                                text = pluralStringResource(R.plurals.story_count, count, count),
                                                style = DsType.Footnote,
                                                color = ds.secondary
                                            )
                                        }
                                        Icon(painter = painterResource(R.drawable.lucide_chevron_right), contentDescription = null, tint = ds.accent)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(DsSpacing.Medium))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showCategoriesDialog = false }) {
                                    Text("Close")
                                }
                            }
                        }
                    }
                }
            }

            if (showStoriesDialog) {
                Dialog(onDismissRequest = { showStoriesDialog = false }) {
                    Surface(
                        shape = RoundedCornerShape(DsShapes.Sheet),
                        border = androidx.compose.foundation.BorderStroke(DsShapes.BorderWidth, ds.border),
                        color = ds.surfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(DsSpacing.Medium)
                            .widthIn(max = 400.dp)
                    ) {
                        Column(modifier = Modifier.padding(DsSpacing.Large)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                            ) {
                                Icon(painter = painterResource(R.drawable.lucide_book), contentDescription = null, tint = ds.accent)
                                Text("All Stories", style = DsType.Title2.copy(fontWeight = FontWeight.Bold))
                            }
                            Spacer(modifier = Modifier.height(DsSpacing.Medium))
                            if (allStories.isEmpty()) {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    EmptyState(
                                        icon = painterResource(R.drawable.lucide_book),
                                        message = "No stories in your library yet.",
                                        actionLabel = "Browse Discover",
                                        onAction = onNavigateToDiscover
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 300.dp),
                                    verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                                ) {
                                    items(allStories, key = { story -> story.id }, contentType = { "story" }) { story ->
                                        val grp = groups.find { it.id == story.groupId }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(DsShapes.CardSmall))
                                                .background(ds.surfaceElevated)
                                                .clickable {
                                                    viewModel.selectStory(story)
                                                    Toast.makeText(context, "Opening story: ${story.title}", Toast.LENGTH_SHORT).show()
                                                    onNavigateToFeed()
                                                    showStoriesDialog = false
                                                }
                                                .padding(DsSpacing.Medium),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(story.title, fontWeight = FontWeight.Bold, color = ds.primary)
                                                Text(grp?.name ?: "No Category", style = DsType.Footnote, color = ds.secondary)
                                            }
                                            Icon(painter = painterResource(R.drawable.lucide_play), contentDescription = null, tint = ds.accent)
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(DsSpacing.Medium))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showStoriesDialog = false }) {
                                    Text("Close")
                                }
                            }
                        }
                    }
                }
            }

            if (showBookmarksDialog) {
                Dialog(onDismissRequest = { showBookmarksDialog = false }) {
                    Surface(
                        shape = RoundedCornerShape(DsShapes.Sheet),
                        border = androidx.compose.foundation.BorderStroke(DsShapes.BorderWidth, ds.border),
                        color = ds.surfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(DsSpacing.Medium)
                            .widthIn(max = 400.dp)
                    ) {
                        Column(modifier = Modifier.padding(DsSpacing.Large)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                            ) {
                                Icon(painter = painterResource(R.drawable.lucide_bookmark), contentDescription = null, tint = ds.accent)
                                Text("Saved Bookmarks", style = DsType.Title2.copy(fontWeight = FontWeight.Bold))
                            }
                            Spacer(modifier = Modifier.height(DsSpacing.Medium))
                            val bookmarkedStories = allStories.filter { it.lastReadIndex > 0 }
                            if (bookmarkedStories.isEmpty()) {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    EmptyState(
                                        icon = painterResource(R.drawable.lucide_bookmark),
                                        message = "No active bookmarks.",
                                        actionLabel = "Read a story",
                                        onAction = onNavigateToFeed
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 300.dp),
                                    verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                                ) {
                                    items(bookmarkedStories, key = { story -> story.id }, contentType = { "story" }) { story ->
                                        val grp = groups.find { it.id == story.groupId }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(DsShapes.CardSmall))
                                                .background(ds.surfaceElevated)
                                                .clickable {
                                                    viewModel.selectStory(story)
                                                    Toast.makeText(context, "Resuming story: ${story.title}", Toast.LENGTH_SHORT).show()
                                                    onNavigateToFeed()
                                                    showBookmarksDialog = false
                                                }
                                                .padding(DsSpacing.Medium),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(story.title, fontWeight = FontWeight.Bold, color = ds.primary)
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(grp?.name ?: "No Category", style = DsType.Footnote, color = ds.secondary)
                                                    Text(" • ", style = DsType.Footnote, color = ds.secondary)
                                                    Text("Card #${story.lastReadIndex + 1}", style = DsType.Footnote.copy(fontWeight = FontWeight.Bold), color = ds.accent)
                                                }
                                            }
                                            Icon(painter = painterResource(R.drawable.lucide_bookmark), contentDescription = null, tint = ds.accent)
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(DsSpacing.Medium))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showBookmarksDialog = false }) {
                                    Text("Close")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 🏆 Immersive Live Wikipedia Reader view Overlay
        val activeWikiArticle by viewModel.activeWikipediaArticle.collectAsState()
        activeWikiArticle?.let { article ->
            WikipediaReaderComponent(
                viewModel = viewModel,
                article = article,
                onClose = { viewModel.closeWikipediaArticle() }
            )
        }
    }

    // Dialog Create Category Group
    if (showCreateGroupDialog) {
        Dialog(onDismissRequest = { showCreateGroupDialog = false }) {
            Surface(
                shape = RoundedCornerShape(DsShapes.Sheet),
                border = androidx.compose.foundation.BorderStroke(DsShapes.BorderWidth, ds.border),
                color = ds.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(DsSpacing.Medium)
            ) {
                var groupNameInput by remember { mutableStateOf("") }

                Column(
                    modifier = Modifier.padding(DsSpacing.Large)
                ) {
                    Text(
                        text = "Create Group Category",
                        style = DsType.Title2.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(DsSpacing.Medium))

                    OutlinedTextField(
                        value = groupNameInput,
                        onValueChange = { groupNameInput = it },
                        placeholder = { Text("E.g. German Readings, Italian Clips") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(DsShapes.Input)
                    )

                    Spacer(modifier = Modifier.height(DsSpacing.Large))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showCreateGroupDialog = false }) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                        Button(
                            onClick = {
                                viewModel.addGroup(groupNameInput)
                                showCreateGroupDialog = false
                            }
                        ) {
                            Text("Create")
                        }
                    }
                }
            }
        }
    }

    // Confirm before deleting a group (and all its stories).
    groupPendingDelete?.let { group ->
        AlertDialog(
            shape = RoundedCornerShape(DsShapes.Sheet),
            containerColor = ds.surfaceElevated,
            tonalElevation = 0.dp,
            onDismissRequest = { groupPendingDelete = null },
            title = { Text("Delete group?") },
            text = { Text("“${group.name}” and all its stories will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGroup(group)
                        groupPendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ds.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { groupPendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    // Confirm before deleting a story.
    storyPendingDelete?.let { story ->
        AlertDialog(
            shape = RoundedCornerShape(DsShapes.Sheet),
            containerColor = ds.surfaceElevated,
            tonalElevation = 0.dp,
            onDismissRequest = { storyPendingDelete = null },
            title = { Text("Delete story?") },
            text = { Text("“${story.title}” and its sentences will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteStory(story)
                        storyPendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ds.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { storyPendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    // Google Translate Shortcut App Launcher overlay dialog (Premium Add-On)
    showGTranslateShortcutDialog?.let { currentLabel ->
        Dialog(onDismissRequest = { showGTranslateShortcutDialog = null }) {
            Surface(
                shape = RoundedCornerShape(DsShapes.Sheet),
                border = androidx.compose.foundation.BorderStroke(DsShapes.BorderWidth, ds.border),
                color = ds.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(DsSpacing.Medium)
                    .widthIn(max = 410.dp)
            ) {
                var translateTextInput by remember { mutableStateOf("") }
                
                Column(
                    modifier = Modifier.padding(DsSpacing.Large)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.lucide_languages),
                            contentDescription = "Google Translate Toolkit",
                            tint = ds.accent,
                            modifier = Modifier.size(DsSizes.IconMedium)
                        )
                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                        Text(
                            text = "Google Translate Quick Tool",
                            style = DsType.Headline.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(DsSpacing.Small))
                    
                    Text(
                        text = "Access Google Scholar translation instantly! Paste any difficult word, line, or idiom you are studying from your list below to translate in the target Google Translate utility:",
                        style = DsType.Footnote,
                        color = ds.secondary
                    )
                    
                    Spacer(modifier = Modifier.height(DsSpacing.Medium))
                    
                    OutlinedTextField(
                        value = translateTextInput,
                        onValueChange = { translateTextInput = it },
                        placeholder = { Text("Type word / paste idiom here...") },
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        shape = RoundedCornerShape(DsShapes.Input)
                    )
                    
                    Spacer(modifier = Modifier.height(DsSpacing.Large))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showGTranslateShortcutDialog = null }) {
                            Text("Dismiss")
                        }
                        Spacer(modifier = Modifier.width(DsSpacing.Small))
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
                            enabled = translateTextInput.isNotBlank()
                        ) {
                            Text("Open Translate App")
                        }
                    }
                }
            }
        }
    }

    // Dialog Create Story inside selected Category Group (Contains Direct File Import contract)
    showCreateStoryDialog?.let { targetGroup ->
        Dialog(onDismissRequest = { showCreateStoryDialog = null }) {
            Surface(
                shape = RoundedCornerShape(DsShapes.Sheet),
                border = androidx.compose.foundation.BorderStroke(DsShapes.BorderWidth, ds.border),
                color = ds.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(DsSpacing.Medium)
                    .widthIn(max = 450.dp)
            ) {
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

                Column(
                    modifier = Modifier.padding(DsSpacing.Large)
                ) {
                    Text(
                        text = "Add Story to '${targetGroup.name}'",
                        style = DsType.Title2.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(DsSpacing.Medium))

                    OutlinedTextField(
                        value = storyTitleInput,
                        onValueChange = { storyTitleInput = it },
                        label = { Text("Story Title") },
                        placeholder = { Text("E.g. Chapter 1, Short Story") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(DsShapes.Input)
                    )

                    Spacer(modifier = Modifier.height(DsSpacing.Medium))

                    Text(
                        text = "Bilingual text input (formatted: Original | Translation per line):",
                        style = DsType.Footnote,
                        color = ds.secondary
                    )
                    Spacer(modifier = Modifier.height(DsSpacing.XSmall))

                    OutlinedTextField(
                        value = rawBilingualContentInput,
                        onValueChange = { rawBilingualContentInput = it },
                        placeholder = { Text("Or write/paste sentences here...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        shape = RoundedCornerShape(DsShapes.Input)
                    )

                    Spacer(modifier = Modifier.height(DsSpacing.Medium))

                    // Import Text File Trigger Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(DsShapes.Input))
                            .background(ds.surfaceElevated)
                            .clickable {
                                filePickerLauncher.launch("text/plain")
                            }
                            .padding(DsSpacing.Medium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.lucide_paperclip),
                            contentDescription = "Upload Text File",
                            tint = ds.accent,
                            modifier = Modifier.size(DsSizes.IconSmall)
                        )
                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                        Text(
                            text = "Import from a (.txt) Text File",
                            style = DsType.Footnote.copy(fontWeight = FontWeight.Bold),
                            color = ds.accent
                        )
                    }

                    Spacer(modifier = Modifier.height(DsSpacing.Large))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showCreateStoryDialog = null }) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(DsSpacing.Small))
                        Button(
                            onClick = {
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
                            enabled = storyTitleInput.isNotBlank()
                        ) {
                            Text("Create & Read")
                        }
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
    // DS PR 6 fix: Painter (from painterResource), not ImageVector —
    // vectorResource does not resolve in this project's Compose version.
    icon: androidx.compose.ui.graphics.painter.Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ds = rememberDsPalette()
    Card(
        // DS PR 7: shared subtle elevation (4dp, black 14%). The Card's own
        // elevation stays at the default (0) so the shadow comes only from
        // this Modifier — no double shadow. Border stays 1dp.
        modifier = modifier
            .shadow(
                elevation = DsElevation.Subtle,
                clip = false,
                shape = RoundedCornerShape(DsShapes.CardSmall),
                ambientColor = DsElevation.SubtleShadow,
                spotColor = DsElevation.SubtleShadow
            )
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = ds.surfaceElevated
        ),
        shape = RoundedCornerShape(DsShapes.CardSmall),
        border = androidx.compose.foundation.BorderStroke(
            DsShapes.BorderWidth,
            ds.border
        )
    ) {
        Column(
            modifier = Modifier
                .padding(DsSpacing.Medium)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = ds.accent,
                modifier = Modifier.size(DsSizes.IconSmall)
            )
            Spacer(modifier = Modifier.height(DsSpacing.Small))
            Text(
                text = value,
                style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                color = ds.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = DsType.Caption,
                color = ds.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun getCollectionGradient(groupId: Int): List<Color> {
    return when (groupId % 5) {
        0 -> listOf(Color(0xFF2E3D30), Color(0xFF4A5D4E)) // Deep Forest Pine
        1 -> listOf(Color(0xFF3B2F2F), Color(0xFF5A4A4A)) // Cozy Warm Walnut
        2 -> listOf(Color(0xFF2B3A4A), Color(0xFF42576C)) // Soft Slate Blue
        3 -> listOf(Color(0xFF4A3E3D), Color(0xFF6B5B5A)) // Earthy Terracotta/Mocha
        else -> listOf(Color(0xFF2E2C33), Color(0xFF4A4652)) // Rich Mysterious Obsidian/Grape
    }
}
