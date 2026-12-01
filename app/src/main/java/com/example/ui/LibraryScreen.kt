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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.theme.DesignTokens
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
                    modifier = Modifier.padding(DesignTokens.Space24)
                ) {
                    Icon(
                        imageVector = Icons.Default.Class,
                        contentDescription = "Empty Library",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Your Library is empty",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Create category groups to organize your bilingual text materials, articles, and book chapters. You can start by loading classic samples or imports.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 320.dp)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { showCreateGroupDialog = true }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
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
                    .padding(top = 4.dp, bottom = DesignTokens.Space24),
                verticalArrangement = Arrangement.Top
            ) {
                // 1. Dashboard Stats Tiles Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignTokens.Space16, vertical = DesignTokens.Space8),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12)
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

                // 2. Control buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignTokens.Space16, vertical = DesignTokens.Space8),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showCreateGroupDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(DesignTokens.Space8))
                        Text("New Group", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    val currentActiveGroup = expandedGroupId?.let { id -> groups.find { it.id == id } } ?: groups.firstOrNull()
                    Button(
                        onClick = { currentActiveGroup?.let { showCreateStoryDialog = it } },
                        enabled = currentActiveGroup != null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Icon(Icons.Default.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(DesignTokens.Space8))
                        Text("Add Story +", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.height(DesignTokens.Space12))

                // 3. Responsive Collections Grid (fits 100% inside screen width, zero overlap)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignTokens.Space16)
                ) {
                    val columns = when {
                        maxWidth < 320.dp -> 1
                        maxWidth >= 640.dp -> 3
                        else -> 2
                    }
                    val groupRows = remember(groups, columns) { groups.chunked(columns) }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        groupRows.forEach { rowGroups ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowGroups.forEach { group ->
                                    val index = groups.indexOfFirst { it.id == group.id }.coerceAtLeast(0)
                                    val isExpanded = expandedGroupId == group.id
                                    val groupStories = allStories.filter { it.groupId == group.id }
                                    val gradientColors = getCollectionGradient(group.id)

                                    Card(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(172.dp)
                                            .shadow(
                                                elevation = if (isExpanded) 10.dp else 4.dp,
                                                shape = RoundedCornerShape(DesignTokens.CornerLarge)
                                            )
                                            .clip(RoundedCornerShape(DesignTokens.CornerLarge))
                                            .clickable {
                                                expandedGroupId = if (isExpanded) null else group.id
                                            },
                                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                                                        colors = gradientColors
                                                    )
                                                )
                                                .padding(DesignTokens.Space16)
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
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = DesignTokens.LabelFloor,
                                                                fontWeight = FontWeight.Bold,
                                                                letterSpacing = 1.sp,
                                                                color = Color.White.copy(alpha = 0.65f)
                                                            ),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "%02d".format(index + 1),
                                                            style = MaterialTheme.typography.titleMedium.copy(
                                                                fontWeight = FontWeight.Black,
                                                                color = Color.White.copy(alpha = 0.25f)
                                                            )
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.height(4.dp))

                                                    Text(
                                                        text = group.name,
                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                            fontSize = 20.sp,
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )

                                                    Spacer(modifier = Modifier.height(DesignTokens.Space8))

                                                    Surface(
                                                        color = Color.White.copy(alpha = 0.18f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Text(
                                                            text = pluralStringResource(
                                                                R.plurals.story_count,
                                                                groupStories.size,
                                                                groupStories.size
                                                            ),
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = DesignTokens.LabelFloor,
                                                                color = Color.White,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = DesignTokens.Space8, vertical = DesignTokens.Space4)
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
                                                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                                                    ) {
                                                        IconButton(
                                                            onClick = { showCreateStoryDialog = group },
                                                            colors = IconButtonDefaults.iconButtonColors(
                                                                containerColor = Color.White.copy(alpha = 0.14f)
                                                            ),
                                                            modifier = Modifier.sizeIn(minWidth = DesignTokens.MinTouchTarget, minHeight = DesignTokens.MinTouchTarget)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.PostAdd,
                                                                contentDescription = "Quick Add Story Inside",
                                                                tint = Color.White,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { groupPendingDelete = group },
                                                            colors = IconButtonDefaults.iconButtonColors(
                                                                containerColor = Color.White.copy(alpha = 0.08f)
                                                            ),
                                                            modifier = Modifier.sizeIn(minWidth = DesignTokens.MinTouchTarget, minHeight = DesignTokens.MinTouchTarget)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.DeleteOutline,
                                                                contentDescription = "Delete Group",
                                                                tint = Color.White.copy(alpha = 0.85f),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }

                                                    Box(
                                                        modifier = Modifier
                                                            .sizeIn(minWidth = DesignTokens.MinTouchTarget, minHeight = DesignTokens.MinTouchTarget)
                                                            .clip(RoundedCornerShape(DesignTokens.CornerMedium))
                                                            .background(Color.White.copy(alpha = 0.25f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(18.dp)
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
                                    val expGradient = getCollectionGradient(expGroup.id)
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(DesignTokens.CornerLarge)),
                                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                                                        colors = expGradient
                                                    )
                                                )
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = expGroup.name,
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontSize = 20.sp,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    ),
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
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = DesignTokens.LabelFloor,
                                                        color = Color.White.copy(alpha = 0.8f),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                            }

                                            HorizontalDivider(color = Color.White.copy(alpha = 0.18f), thickness = 1.dp)

                                            if (expStories.isEmpty()) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 12.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Book,
                                                        contentDescription = null,
                                                        tint = Color.White.copy(alpha = 0.85f),
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = "No stories inside this category",
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                        color = Color.White.copy(alpha = 0.85f)
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Button(
                                                        onClick = { showCreateStoryDialog = expGroup },
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = Color.White.copy(alpha = 0.2f),
                                                            contentColor = Color.White
                                                        ),
                                                        shape = RoundedCornerShape(DesignTokens.CornerMedium)
                                                    ) {
                                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(DesignTokens.Space8))
                                                        Text("Add Story", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            } else {
                                                expStories.forEachIndexed { storyIdx, story ->
                                                    val isSelected = activeStory?.id == story.id
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(
                                                                if (isSelected) Color.White.copy(alpha = 0.22f)
                                                                else Color.White.copy(alpha = 0.08f)
                                                            )
                                                            .clickable {
                                                                viewModel.selectStory(story)
                                                                Toast.makeText(context, "Opening story: ${story.title}", Toast.LENGTH_SHORT).show()
                                                                onNavigateToFeed()
                                                            }
                                                            .padding(horizontal = 12.dp, vertical = DesignTokens.Space8),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(RoundedCornerShape(DesignTokens.CornerSmall))
                                                                .background(
                                                                    if (isSelected) Color.White
                                                                    else Color.White.copy(alpha = 0.15f)
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "%02d".format(storyIdx + 1),
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    fontSize = DesignTokens.LabelFloor,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (isSelected) Color.Black else Color.White
                                                                )
                                                            )
                                                        }

                                                        Spacer(modifier = Modifier.width(DesignTokens.Space8))

                                                        Text(
                                                            text = story.title,
                                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )

                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = if (story.lastReadIndex > 0) Icons.Default.Bookmark else Icons.Default.PlayArrow,
                                                                contentDescription = if (story.lastReadIndex > 0) "In progress" else "Not started",
                                                                tint = if (story.lastReadIndex > 0) Color(0xFF81C784) else Color.White,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            IconButton(
                                                                onClick = { storyPendingDelete = story },
                                                                modifier = Modifier.sizeIn(minWidth = DesignTokens.MinTouchTarget, minHeight = DesignTokens.MinTouchTarget)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Close,
                                                                    contentDescription = "Delete Story",
                                                                    tint = Color.White.copy(alpha = 0.7f),
                                                                    modifier = Modifier.size(16.dp)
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
                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignTokens.Space16),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "WIKIPEDIA SPOTLIGHTS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = DesignTokens.LabelFloor,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Daily Bilingual Reads in ${wikiLang.uppercase()}",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { viewModel.loadAutomaticWikipediaArticles(wikiLang) },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.sizeIn(minWidth = DesignTokens.MinTouchTarget, minHeight = DesignTokens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync spot news",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isAutomaticWikiLoading) {
                    // Static loading placeholder (Polish PR C): fixed-height
                    // cards matching the loaded article cards (216dp), no
                    // shimmer and no animation, so the layout never jumps.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DesignTokens.Space16),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        repeat(2) {
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(216.dp),
                                shape = RoundedCornerShape(DesignTokens.CornerLarge),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(92.dp)
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.8f)
                                            .height(16.dp)
                                            .padding(start = 12.dp)
                                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.6f)
                                            .height(12.dp)
                                            .padding(start = 12.dp)
                                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                } else if (automaticWikiArticles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DesignTokens.Space16, vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyState(
                            icon = Icons.Default.Article,
                            message = "No spotlight articles found.",
                            actionLabel = "Refresh",
                            onAction = { viewModel.loadAutomaticWikipediaArticles(wikiLang) }
                        )
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DesignTokens.Space16)
                    ) {
                        val wikiColumns = when {
                            maxWidth < 320.dp -> 1
                            maxWidth >= 640.dp -> 3
                            else -> 2
                        }
                        val wikiRows = remember(automaticWikiArticles, wikiColumns) {
                            automaticWikiArticles.chunked(wikiColumns)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            wikiRows.forEach { rowArticles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowArticles.forEach { article ->
                                        Card(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(216.dp)
                                                .shadow(2.dp, RoundedCornerShape(DesignTokens.CornerLarge))
                                                .clip(RoundedCornerShape(DesignTokens.CornerLarge))
                                                .clickable {
                                                    viewModel.selectAndTranslateWikipediaArticle(
                                                        lang = wikiLang,
                                                        targetLang = wikiTargetLang,
                                                        title = article.title
                                                    )
                                                    Toast.makeText(context, "Consulting Wikipedia: ${article.title}", Toast.LENGTH_SHORT).show()
                                                },
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            )
                                        ) {
                                            Column(modifier = Modifier.fillMaxSize()) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(92.dp)
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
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
                                                                imageVector = Icons.Default.MenuBook,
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
                                                        .padding(DesignTokens.Space12),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = article.title,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )

                                                    Text(
                                                        text = if (article.snippet.isNotBlank()) article.snippet else "Press to open live bilingual translation read...",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        shape = RoundedCornerShape(28.dp),
                        tonalElevation = 6.dp,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .widthIn(max = 400.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("All Categories", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 300.dp),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Space12)
                            ) {
                                itemsIndexed(groups) { idx, grp ->
                                    val count = allStories.count { it.groupId == grp.id }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                            .clickable {
                                                expandedGroupId = grp.id
                                                showCategoriesDialog = false
                                            }
                                            .padding(DesignTokens.Space16),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(grp.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                            Text(
                                                text = pluralStringResource(R.plurals.story_count, count, count),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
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
                        shape = RoundedCornerShape(28.dp),
                        tonalElevation = 6.dp,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .widthIn(max = 400.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Book, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("All Stories", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                            }
                            Spacer(modifier = Modifier.height(16.dp))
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
                                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Space12)
                                ) {
                                    items(allStories, key = { story -> story.id }, contentType = { "story" }) { story ->
                                        val grp = groups.find { it.id == story.groupId }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                                .clickable {
                                                    viewModel.selectStory(story)
                                                    Toast.makeText(context, "Opening story: ${story.title}", Toast.LENGTH_SHORT).show()
                                                    onNavigateToFeed()
                                                    showStoriesDialog = false
                                                }
                                                .padding(DesignTokens.Space16),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(story.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                                Text(grp?.name ?: "No Category", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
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
                        shape = RoundedCornerShape(28.dp),
                        tonalElevation = 6.dp,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .widthIn(max = 400.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Saved Bookmarks", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                            }
                            Spacer(modifier = Modifier.height(16.dp))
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
                                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Space12)
                                ) {
                                    items(bookmarkedStories, key = { story -> story.id }, contentType = { "story" }) { story ->
                                        val grp = groups.find { it.id == story.groupId }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                                .clickable {
                                                    viewModel.selectStory(story)
                                                    Toast.makeText(context, "Resuming story: ${story.title}", Toast.LENGTH_SHORT).show()
                                                    onNavigateToFeed()
                                                    showBookmarksDialog = false
                                                }
                                                .padding(DesignTokens.Space16),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(story.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(grp?.name ?: "No Category", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(" • ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text("Card #${story.lastReadIndex + 1}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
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
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                var groupNameInput by remember { mutableStateOf("") }

                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Create Group Category",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = groupNameInput,
                        onValueChange = { groupNameInput = it },
                        placeholder = { Text("E.g. German Readings, Italian Clips") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showCreateGroupDialog = false }) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(12.dp))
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
            onDismissRequest = { groupPendingDelete = null },
            title = { Text("Delete group?") },
            text = { Text("“${group.name}” and all its stories will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGroup(group)
                        groupPendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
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
            onDismissRequest = { storyPendingDelete = null },
            title = { Text("Delete story?") },
            text = { Text("“${story.title}” and its sentences will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteStory(story)
                        storyPendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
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
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .widthIn(max = 410.dp)
            ) {
                var translateTextInput by remember { mutableStateOf("") }
                
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = "Google Translate Toolkit",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(DesignTokens.Space8))
                        Text(
                            text = "Google Translate Quick Tool",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Text(
                        text = "Access Google Scholar translation instantly! Paste any difficult word, line, or idiom you are studying from your list below to translate in the target Google Translate utility:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    OutlinedTextField(
                        value = translateTextInput,
                        onValueChange = { translateTextInput = it },
                        placeholder = { Text("Type word / paste idiom here...") },
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        shape = MaterialTheme.shapes.medium
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showGTranslateShortcutDialog = null }) {
                            Text("Dismiss")
                        }
                        Spacer(modifier = Modifier.width(12.dp))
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
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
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
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Add Story to '${targetGroup.name}'",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = storyTitleInput,
                        onValueChange = { storyTitleInput = it },
                        label = { Text("Story Title") },
                        placeholder = { Text("E.g. Chapter 1, Short Story") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Bilingual text input (formatted: Original | Translation per line):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedTextField(
                        value = rawBilingualContentInput,
                        onValueChange = { rawBilingualContentInput = it },
                        placeholder = { Text("Or write/paste sentences here...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        shape = MaterialTheme.shapes.medium
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Import Text File Trigger Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable {
                                filePickerLauncher.launch("text/plain")
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Attachment,
                            contentDescription = "Upload Text File",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Import from a (.txt) Text File",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showCreateStoryDialog = null }) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(12.dp))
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
        ),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
        )
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(DesignTokens.Space8))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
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
