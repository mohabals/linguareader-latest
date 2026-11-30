package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.SubcomposeAsyncImage
import com.example.model.FirestoreStory
import com.example.viewmodel.ReaderViewModel
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    viewModel: ReaderViewModel,
    onNavigateToFeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val featuredStories by viewModel.featuredStories.collectAsState()
    val trendingStories by viewModel.trendingStories.collectAsState()
    val latestStories by viewModel.latestStories.collectAsState()
    
    val searchQuery by viewModel.discoverSearchQuery.collectAsState()
    val selectedCategory by viewModel.selectedDiscoverCategory.collectAsState()
    val selectedLanguage by viewModel.selectedDiscoverLanguage.collectAsState()
    val selectedDifficulty by viewModel.selectedDiscoverDifficulty.collectAsState()
    
    val isLoading by viewModel.isDiscoverLoading.collectAsState()
    val isRefreshing by viewModel.isDiscoverRefreshing.collectAsState()
    val errorMsg by viewModel.discoverError.collectAsState()
    
    // Local bookmark continue reading story
    val localStories by viewModel.allStories.collectAsState()
    val continueReadingList = remember(localStories) {
        localStories.filter { it.lastReadIndex > 0 }.take(4)
    }

    var selectedStoryForDetails by remember { mutableStateOf<FirestoreStory?>(null) }
    val focusManager = LocalFocusManager.current
    var tSearchInput by remember { mutableStateOf(searchQuery) }

    LaunchedEffect(searchQuery) {
        if (tSearchInput != searchQuery) {
            tSearchInput = searchQuery
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (LocalAppThemeStyle.current == "glassy") Color.Transparent else MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            
            // 🔍 Search Bar & Filters Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = tSearchInput,
                    onValueChange = {
                        tSearchInput = it
                        viewModel.discoverSearchQuery.value = it
                        viewModel.fetchDiscoverData()
                    },
                    placeholder = { Text("Search stories, tags, categories...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search Icon",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (tSearchInput.isNotEmpty()) {
                            IconButton(onClick = {
                                tSearchInput = ""
                                viewModel.discoverSearchQuery.value = ""
                                viewModel.fetchDiscoverData()
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        focusManager.clearFocus()
                        viewModel.fetchDiscoverData()
                    }),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discover_search_bar")
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // 🏷️ Category horizontal filter chips
                CategoryAndLanguageFilterChips(
                    selectedCategory = selectedCategory,
                    selectedLanguage = selectedLanguage,
                    selectedDifficulty = selectedDifficulty,
                    onCategorySelect = { viewModel.selectStoryCategory(it) },
                    onLanguageSelect = { viewModel.selectStoryLanguage(it) },
                    onDifficultySelect = { viewModel.selectStoryDifficulty(it) },
                    onClearAll = { viewModel.clearDiscoverFilters() }
                )
            }

            // 📜 Scrollable content list
            if (isRefreshing && latestStories.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(strokeWidth = 3.dp)
                }
            } else {
                val lazyListState = rememberLazyListState()
                
                // Infinite paging detector
                val shouldLoadMore = remember {
                    derivedStateOf {
                        val layoutInfo = lazyListState.layoutInfo
                        val totalItems = layoutInfo.totalItemsCount
                        val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        totalItems > 0 && lastVisibleItem >= totalItems - 2
                    }
                }
                
                LaunchedEffect(shouldLoadMore.value) {
                    if (shouldLoadMore.value) {
                        viewModel.loadMoreLatestStories()
                    }
                }

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    
                    // Editorial Featured Hero Picker section (Only visible when no search query active)
                    if (searchQuery.isEmpty() && selectedCategory.isEmpty() && selectedLanguage.isEmpty() && featuredStories.isNotEmpty()) {
                        item {
                            FeaturedHeroSection(
                                stories = featuredStories,
                                onStoryClick = { selectedStoryForDetails = it }
                            )
                        }
                    }

                    // ⏰ Continue reading (Quick resumes)
                    if (continueReadingList.isNotEmpty() && searchQuery.isEmpty()) {
                        item {
                            ContinueReadingCarousel(
                                continueList = continueReadingList,
                                onResumeClick = { story ->
                                    viewModel.selectStory(story)
                                    onNavigateToFeed()
                                }
                            )
                        }
                    }

                    // 🔥 Trending Section
                    if (searchQuery.isEmpty() && selectedCategory.isEmpty() && selectedLanguage.isEmpty() && trendingStories.isNotEmpty()) {
                        item {
                            TrendingStoriesSection(
                                stories = trendingStories,
                                onStoryClick = { selectedStoryForDetails = it }
                            )
                        }
                    }

                    // 📑 Latest / Filtered Results Stream
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (searchQuery.isNotEmpty() || selectedCategory.isNotEmpty() || selectedLanguage.isNotEmpty() || selectedDifficulty.isNotEmpty()) {
                                    "FILTERED FEED RESULTS"
                                } else {
                                    "ALL LATEST RELEASES"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.3.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            
                            if (latestStories.isNotEmpty()) {
                                Text(
                                    text = "${latestStories.size} stories",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (latestStories.isEmpty() && !isLoading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.MenuBook,
                                        contentDescription = null,
                                        modifier = Modifier.size(64.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "No matching stories found",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Try clearing category tags, lowering difficulty, or adjusting your search phrase.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    TextButton(onClick = { viewModel.clearDiscoverFilters() }) {
                                        Text("Clear Filters")
                                    }
                                }
                            }
                        }
                    } else {
                        items(latestStories) { story ->
                            LatestStoryRowItem(
                                story = story,
                                onClick = { selectedStoryForDetails = story }
                            )
                        }
                    }

                    // Bottom loader spinner helper
                    if (isLoading && latestStories.isNotEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
                            }
                        }
                    }
                }
            }
        }

        // 🏆 Detailed metadata popup
        selectedStoryForDetails?.let { story ->
            StoryDetailsDialog(
                story = story,
                onDismiss = { selectedStoryForDetails = null },
                onBeginReading = {
                    viewModel.loadStoryFromFirestoreIntoReader(story) {
                        selectedStoryForDetails = null
                        onNavigateToFeed()
                    }
                }
            )
        }
    }
}

// ---------------- HARD FIDELITY VISUAL SUBCOMPOSABLES ----------------

@Composable
fun CategoryAndLanguageFilterChips(
    selectedCategory: String,
    selectedLanguage: String,
    selectedDifficulty: String,
    onCategorySelect: (String) -> Unit,
    onLanguageSelect: (String) -> Unit,
    onDifficultySelect: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val categories = listOf("Daily Life", "Adventure", "History", "Mystery", "Science Fiction")
    val languages = listOf("Spanish", "Russian", "Italian", "German", "French", "Japanese", "English")
    val difficulties = listOf("Beginner", "Elementary", "Intermediate", "Advanced")

    val hasActiveFilters = selectedCategory.isNotEmpty() || 
                           selectedLanguage.isNotEmpty() || 
                           selectedDifficulty.isNotEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasActiveFilters) {
                item {
                    IconButton(
                        onClick = onClearAll,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterListOff,
                            contentDescription = "Clear Fitlers",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Categories Group
            items(categories) { cat ->
                val selected = selectedCategory == cat
                FilterChipItem(
                    label = cat,
                    selected = selected,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = { onCategorySelect(cat) }
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Languages Group
            items(languages) { lang ->
                val selected = selectedLanguage == lang
                FilterChipItem(
                    label = lang,
                    selected = selected,
                    color = MaterialTheme.colorScheme.secondary,
                    onClick = { onLanguageSelect(lang) }
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Difficulties Group
            items(difficulties) { df ->
                val selected = selectedDifficulty == df
                FilterChipItem(
                    label = df,
                    selected = selected,
                    color = MaterialTheme.colorScheme.tertiary,
                    onClick = { onDifficultySelect(df) }
                )
            }
        }
    }
}

@Composable
fun FilterChipItem(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) color else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.12f)
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 11.5.sp
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(10.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
fun FeaturedHeroSection(
    stories: List<FirestoreStory>,
    onStoryClick: (FirestoreStory) -> Unit
) {
    var activeIdx by remember { mutableStateOf(0) }
    val activeStory = stories.getOrNull(activeIdx) ?: return
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "EDITORIAL PICK OF THE DAY",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            
            // Slider Dots indicator
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                stories.forEachIndexed { idx, _ ->
                    Box(
                        modifier = Modifier
                            .size(if (idx == activeIdx) 18.dp else 6.dp, 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (idx == activeIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            )
                            .clickable { activeIdx = idx }
                    )
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable { onStoryClick(activeStory) },
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                
                // Network Background Image
                SubcomposeAsyncImage(
                    model = activeStory.coverImageUrl,
                    loading = {
                        Box(modifier = Modifier.fillMaxSize().background(Color.DarkGray))
                    },
                    error = {
                        Box(modifier = Modifier.fillMaxSize().background(Color.DarkGray))
                    },
                    contentDescription = activeStory.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Dark Moody scrim gradient
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))
                            )
                        )
                )

                // Featured stamp text
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "  FEATURED  ",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.5.sp,
                            color = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                // Metadata overlay info
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFF00FFCC),
                            shape = CircleShape
                        ) {
                            Text(
                                text = "  ${activeStory.language.uppercase()}  ",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                        
                        Text(
                            text = "•  ${activeStory.category}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Text(
                        text = activeStory.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    Text(
                        text = activeStory.description,
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.75f)),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ContinueReadingCarousel(
    continueList: List<com.example.model.Story>,
    onResumeClick: (com.example.model.Story) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = "CONTINUE READING",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 10.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(continueList) { story ->
                Card(
                    modifier = Modifier
                        .width(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onResumeClick(story) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    ),
                    border = BorderStroke(width = 0.5.dp, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Play",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = story.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Card #${story.lastReadIndex + 1} bookmark",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrendingStoriesSection(
    stories: List<FirestoreStory>,
    onStoryClick: (FirestoreStory) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Text(
            text = "TRENDING WRITINGS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp
            ),
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 10.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(stories) { story ->
                Card(
                    modifier = Modifier
                        .width(260.dp)
                        .height(180.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onStoryClick(story) },
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        SubcomposeAsyncImage(
                            model = story.coverImageUrl,
                            loading = { Box(modifier = Modifier.fillMaxSize().background(Color.Gray)) },
                            error = { Box(modifier = Modifier.fillMaxSize().background(Color.Gray)) },
                            contentDescription = story.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Scrim
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                    )
                                )
                        )

                        // Score overlay Badge
                        Surface(
                            color = MaterialTheme.colorScheme.secondary,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.TrendingUp, null, tint = Color.White, modifier = Modifier.size(10.dp))
                                Text("TOP", fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color.White)
                            }
                        }

                        // Info
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = story.language,
                                    color = Color(0xFF00FFCC),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "•",
                                    color = Color.White.copy(alpha = 0.5f)
                                )
                                Text(
                                    text = story.difficulty,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(2.dp))
                            
                            Text(
                                text = story.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LatestStoryRowItem(
    story: FirestoreStory,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
        ),
        border = BorderStroke(width = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Little cover image thumbnail
            Card(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(12.dp)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                SubcomposeAsyncImage(
                    model = story.coverImageUrl,
                    loading = { Box(modifier = Modifier.fillMaxSize().background(Color.Gray)) },
                    error = { Box(modifier = Modifier.fillMaxSize().background(Color.Gray)) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = story.language,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "•",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        fontSize = 10.sp
                    )
                    Text(
                        text = story.difficulty,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = story.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onClick) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun StoryDetailsDialog(
    story: FirestoreStory,
    onDismiss: () -> Unit,
    onBeginReading: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header image
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    SubcomposeAsyncImage(
                        model = story.coverImageUrl,
                        loading = { Box(modifier = Modifier.fillMaxSize().background(Color.Gray)) },
                        error = { Box(modifier = Modifier.fillMaxSize().background(Color.Gray)) },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Close Button
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                            .size(32.dp)
                    ) {
                        Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }

                    // Scrim
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                                )
                            )
                    )

                    // Title
                    Text(
                        text = story.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    )
                }

                // Info Rows
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailBadge(label = story.language, color = MaterialTheme.colorScheme.primaryContainer, textStyleColor = MaterialTheme.colorScheme.onPrimaryContainer)
                        DetailBadge(label = story.category, color = MaterialTheme.colorScheme.secondaryContainer, textStyleColor = MaterialTheme.colorScheme.onSecondaryContainer)
                        DetailBadge(label = story.difficulty, color = MaterialTheme.colorScheme.tertiaryContainer, textStyleColor = MaterialTheme.colorScheme.onTertiaryContainer)
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "ABOUT THIS STORY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = story.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Reading specifications grid
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Schedule, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                            Text("TIME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Text("${story.readingTimeMinutes} min", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.HistoryEdu, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                            Text("LENGTH", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Text("${story.wordCount} words", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.TrendingUp, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                            Text("RATING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Text("%.1f Score".format(story.trendingScore * 10), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = onBeginReading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("begin_reading_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Begin Active Reading", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DetailBadge(
    label: String,
    color: Color,
    textStyleColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black, fontSize = 9.sp),
            color = textStyleColor
        )
    }
}
