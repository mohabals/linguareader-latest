package com.example // ⚠️ Ensure this matches your project's true package location

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel

// --- FIREBASE IMPORTS ADDED SOBERLY HERE ---
import com.google.firebase.FirebaseApp

import com.example.ui.LibraryScreen
import com.example.ui.ReaderScreen
import com.example.ui.SavedScreen
import com.example.ui.SettingsScreen
import com.example.ui.pressScale
import com.example.ui.VerificationPendingScreen
import com.example.ui.WikipediaReaderComponent
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.DsGlass
import com.example.ui.theme.DsShapes
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.rememberDsPalette
import com.example.viewmodel.ReaderViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // 🚀 CRITICAL CORE LAYER: Start Firebase services right on initialization
        FirebaseApp.initializeApp(this)

        setContent {
            val viewModel: ReaderViewModel = viewModel()
            val isDarkModeSetting by viewModel.isDarkMode.collectAsState()
            val appThemeStyle by viewModel.appTheme.collectAsState()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val darkTheme = when (isDarkModeSetting) {
                null -> systemDark
                true -> true
                false -> false
            }
            MyApplicationTheme(darkTheme = darkTheme, appThemeStyle = appThemeStyle) {
                CompositionLocalProvider(com.example.ui.theme.LocalAppThemeStyle provides appThemeStyle) {
                    com.example.ui.theme.GlassyBackground {
                        MainAppContainer(viewModel)
                    }
                }
            }
        }
    }
}

enum class ReaderScreenType {
    DISCOVER, LIBRARY, FEED, SAVED, SETTINGS
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MainAppContainer(viewModel: ReaderViewModel) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    val isEmailVerified by viewModel.isEmailVerifiedFlow.collectAsState()
    val isOnboardingCompleted by viewModel.isOnboardingCompleted.collectAsState()

    if (!isLoggedIn) {
        com.example.ui.PremiumLoginScreen(
            viewModel = viewModel,
            onLoginSuccess = {},
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    if (!isEmailVerified) {
        VerificationPendingScreen(
            viewModel = viewModel,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    if (!isOnboardingCompleted) {
        com.example.ui.PremiumOnboardingScreen(
            viewModel = viewModel,
            onFinished = {},
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    // Keep the selected tab across rotation/process death (enums are Serializable).
    var currentScreen by rememberSaveable { mutableStateOf(ReaderScreenType.DISCOVER) }

    // Full-screen reading: the reading mode (Bilingual Feed /
    // Single Cards) is hoisted here so the top-bar menu can switch it.
    var readViewMode by rememberSaveable { mutableStateOf("side-by-side_feed") }
    var showFeedMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = currentScreen != ReaderScreenType.DISCOVER) {
        currentScreen = ReaderScreenType.DISCOVER
    }

    // Read Live viewer state (feature-reading-mode): the overlay is
    // rendered here, on top of whatever tab is active, so opening an
    // article lands in the FEED tab (Active Read). Registered after the
    // tab BackHandler, so it takes precedence while the viewer is open:
    // back closes the article and returns to Discover.
    val wikiViewerOpen by viewModel.wikiViewerOpen.collectAsState()
    val activeWikiArticle by viewModel.activeWikipediaArticle.collectAsState()
    BackHandler(enabled = wikiViewerOpen) {
        viewModel.closeWikipediaArticle()
        currentScreen = ReaderScreenType.DISCOVER
    }

    // Progress state (feature-progress): for the background-job banner
    // on non-Discover tabs.
    val isWikiLoading by viewModel.isWikiLoading.collectAsState()
    val wikiInProgress by viewModel.wikiArticleInProgress.collectAsState()
    val wikiTranslatedCount by viewModel.wikiTranslatedCount.collectAsState()
    val wikiTotalSentences by viewModel.wikiTotalSentences.collectAsState()
    val wikiProgress by viewModel.wikiTranslationProgress.collectAsState()
    val wikiMsg by viewModel.wikiMessage.collectAsState()

    var isScrolling by remember { mutableStateOf(false) }
    // The dock hides while scrolling in Feed/Saved; reset it on every tab
    // change so it never stays hidden on a tab that never scrolls.
    LaunchedEffect(currentScreen) { isScrolling = false }

    var isDockRevealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isDockRevealed = true
    }

    // A Wikipedia import navigates to the feed on success even if the user
    // switched tabs mid-import (fix-back). DiscoverScreen used to own this
    // collector, but it is disposed on tab switch, so the navigation was
    // lost; MainActivity stays composed, so no import result is missed.
    LaunchedEffect(Unit) {
        viewModel.importResult.collect { result ->
            if (result is ReaderViewModel.ImportResult.Success &&
                result.message.contains("Wikipedia")
            ) {
                currentScreen = ReaderScreenType.FEED
            }
        }
    }
    
    val activeStory by viewModel.activeStory.collectAsState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = if (com.example.ui.theme.LocalAppThemeStyle.current == "glassy") Color.Transparent else MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentScreen != ReaderScreenType.FEED) {
                AnimatedVisibility(
                    visible = !isScrolling,
                    enter = slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = tween(durationMillis = 250)
                    ) + fadeIn(animationSpec = tween(150)),
                    exit = slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = tween(durationMillis = 250)
                    ) + fadeOut(animationSpec = tween(150))
                ) {
                    val isDark = LocalIsDarkTheme.current
                    
                    val entranceYOffset by animateDpAsState(
                        targetValue = if (isDockRevealed) 0.dp else 24.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "DockEntranceY"
                    )
                    val entranceScale by animateFloatAsState(
                        targetValue = if (isDockRevealed) 1f else 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "DockEntranceScale"
                    )
                    val entranceAlpha by animateFloatAsState(
                        targetValue = if (isDockRevealed) 1f else 0f,
                        animationSpec = tween(650),
                        label = "DockEntranceAlpha"
                    )

                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(start = 24.dp, end = 24.dp, bottom = 16.dp)
                            .fillMaxWidth()
                            .height(100.dp)
                            .graphicsLayer {
                                translationY = entranceYOffset.toPx()
                                scaleX = entranceScale
                                scaleY = entranceScale
                                alpha = entranceAlpha
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            GlassyNavItem(
                                selected = currentScreen == ReaderScreenType.DISCOVER,
                                onClick = { currentScreen = ReaderScreenType.DISCOVER },
                                icon = {
                                    Icon(
                                        imageVector = if (currentScreen == ReaderScreenType.DISCOVER) Icons.Filled.Explore else Icons.Outlined.Explore,
                                        contentDescription = "Discover Content",
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                label = "Explore"
                            )

                            GlassyNavItem(
                                selected = currentScreen == ReaderScreenType.LIBRARY,
                                onClick = { currentScreen = ReaderScreenType.LIBRARY },
                                icon = {
                                    Icon(
                                        imageVector = if (currentScreen == ReaderScreenType.LIBRARY) Icons.Filled.Home else Icons.Outlined.Home,
                                        contentDescription = "Home",
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                label = "Home"
                            )

                            GlassyNavItem(
                                selected = currentScreen == ReaderScreenType.FEED,
                                onClick = { currentScreen = ReaderScreenType.FEED },
                                icon = {
                                    Icon(
                                        imageVector = if (currentScreen == ReaderScreenType.FEED) Icons.Filled.MenuBook else Icons.Outlined.MenuBook,
                                        contentDescription = "Reading Feed",
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                label = "Active Read"
                            )

                            GlassyNavItem(
                                selected = currentScreen == ReaderScreenType.SAVED,
                                onClick = { currentScreen = ReaderScreenType.SAVED },
                                icon = {
                                    Icon(
                                        imageVector = if (currentScreen == ReaderScreenType.SAVED) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = "Saved Reviews",
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                label = "Reviews"
                            )

                            GlassyNavItem(
                                selected = currentScreen == ReaderScreenType.SETTINGS,
                                onClick = { currentScreen = ReaderScreenType.SETTINGS },
                                icon = {
                                    Icon(
                                        imageVector = if (currentScreen == ReaderScreenType.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                        contentDescription = "Settings",
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                label = "Settings"
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (com.example.ui.theme.LocalAppThemeStyle.current == "glassy") Color.Transparent else MaterialTheme.colorScheme.background)
            ) {
            // Background job progress (feature-progress): shown on
            // non-Discover tabs while a Read Live translation or an Import
            // runs in the background. Discover keeps its own banner; the
            // reader header shows progress instead when the viewer is open.
            // Disappears when the job ends (isWikiLoading off).
            if (isWikiLoading && !wikiViewerOpen && currentScreen != ReaderScreenType.DISCOVER) {
                val backgroundTranslation = wikiInProgress != null
                val backgroundBannerText = if (backgroundTranslation) {
                    "Translating in background: $wikiTranslatedCount / $wikiTotalSentences"
                } else {
                    wikiMsg ?: "Loading..."
                }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(DesignTokens.CornerMedium),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = backgroundBannerText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (backgroundTranslation) {
                            LinearProgressIndicator(
                                progress = { wikiProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            if (currentScreen != ReaderScreenType.DISCOVER) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        // Full-screen reading: on the FEED
                        // the title row sits right under the status bar with
                        // minimal padding, so content starts immediately.
                        .padding(top = if (currentScreen == ReaderScreenType.FEED) 0.dp else DesignTokens.Space16, bottom = if (currentScreen == ReaderScreenType.FEED) 4.dp else 8.dp, start = if (currentScreen == ReaderScreenType.FEED) 12.dp else 24.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentScreen == ReaderScreenType.FEED) {
                        IconButton(
                            onClick = { currentScreen = ReaderScreenType.DISCOVER },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Go Home",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (currentScreen) {
                                ReaderScreenType.DISCOVER -> ""
                                ReaderScreenType.LIBRARY -> "MY STORIES HOME"
                                ReaderScreenType.FEED -> activeStory?.let { "READING: ${it.title.uppercase()}" } ?: "BILINGUAL STORY FEED"
                                ReaderScreenType.SAVED -> "STARRED VOCABULARY REVIEWS"
                                ReaderScreenType.SETTINGS -> "APPLICATION CONTROL PANEL"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = DesignTokens.LabelFloor,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when (currentScreen) {
                                ReaderScreenType.DISCOVER -> ""
                                ReaderScreenType.LIBRARY -> "Collections Deck"
                                ReaderScreenType.FEED -> activeStory?.title ?: "No story selected"
                                ReaderScreenType.SAVED -> "Saved Reads"
                                ReaderScreenType.SETTINGS -> "System Settings"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    // Full-screen reading: menu icon in the top bar.
                    // The Bilingual Feed / Single Cards toggle and the
                    // story search/browse live here now (Discover), so the
                    // reading view itself is just the title + the cards.
                    if (currentScreen == ReaderScreenType.FEED) {
                        Box {
                            IconButton(
                                onClick = { showFeedMenu = true },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Reading options",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            DropdownMenu(
                                expanded = showFeedMenu,
                                onDismissRequest = { showFeedMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Bilingual Feed") },
                                    onClick = {
                                        readViewMode = "side-by-side_feed"
                                        showFeedMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.ViewStream,
                                            contentDescription = null,
                                            tint = if (readViewMode == "side-by-side_feed") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Single Cards") },
                                    onClick = {
                                        readViewMode = "classic"
                                        showFeedMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.ViewAgenda,
                                            contentDescription = null,
                                            tint = if (readViewMode == "classic") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Discover stories") },
                                    onClick = {
                                        showFeedMenu = false
                                        currentScreen = ReaderScreenType.DISCOVER
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Tab Crossfade (Polish PR D): a simple 200ms crossfade between
            // tabs. Scroll position is kept because each screen's list state
            // is rememberSaveable (see the screens' list/scroll states).
            Crossfade(
                targetState = currentScreen,
                animationSpec = tween(durationMillis = 200),
                modifier = Modifier.weight(1f)
            ) { screen ->
                when (screen) {
                    ReaderScreenType.DISCOVER -> com.example.ui.DiscoverScreen(
                        viewModel = viewModel,
                        onOpenArticle = { currentScreen = ReaderScreenType.FEED },
                        modifier = Modifier.fillMaxSize()
                    )
                    ReaderScreenType.LIBRARY -> LibraryScreen(viewModel = viewModel, onNavigateToFeed = { currentScreen = ReaderScreenType.FEED }, onNavigateToDiscover = { currentScreen = ReaderScreenType.DISCOVER }, modifier = Modifier.fillMaxSize())
                    ReaderScreenType.FEED -> ReaderScreen(viewModel = viewModel, onScrollStateChanged = { isScrolling = it }, onNavigateToLibrary = { currentScreen = ReaderScreenType.LIBRARY }, onNavigateToDiscover = { currentScreen = ReaderScreenType.DISCOVER }, readViewMode = readViewMode, onReadViewModeChange = { readViewMode = it }, modifier = Modifier.fillMaxSize())
                    ReaderScreenType.SAVED -> SavedScreen(viewModel = viewModel, onScrollStateChanged = { isScrolling = it }, onNavigateToFeed = { currentScreen = ReaderScreenType.FEED }, modifier = Modifier.fillMaxSize())
                    ReaderScreenType.SETTINGS -> SettingsScreen(viewModel = viewModel, modifier = Modifier.fillMaxSize())
                }
            }
        }

            // Read Live overlay (feature-reading-mode): on top of whatever
            // tab is active. The bottom nav dock is the Scaffold bottomBar,
            // so it stays visible below the article, as before.
            if (wikiViewerOpen) {
                activeWikiArticle?.let { article ->
                    WikipediaReaderComponent(
                        viewModel = viewModel,
                        article = article,
                        onClose = {
                            viewModel.closeWikipediaArticle()
                            currentScreen = ReaderScreenType.DISCOVER
                        }
                    )
                }
            }
        }

        // --- Celebration & Shield Protection Popups Removed ---
    }
}

@Composable
fun RowScope.GlassyNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: String
) {
    val isDark = LocalIsDarkTheme.current
    val ds = rememberDsPalette()
    val liftOffset by animateDpAsState(targetValue = if (selected) (-10).dp else 0.dp, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow), label = "NavItemLift")
    val scale by animateFloatAsState(targetValue = if (selected) 1.18f else 1.0f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow), label = "DockIconScale")
    val pocketShadowElevation by animateDpAsState(targetValue = if (selected) 6.dp else 1.5.dp, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow), label = "PocketShadow")

    // DS PR 5: tokenized content color. Dark selected stays the deliberate
    // brand teal (#00FFCC); everything else comes from ds.*. The teal is
    // kept because replacing it with ds.accent would make the selected state
    // less clear in dark mode.
    val contentColor = if (isDark) {
        if (selected) Color(0xFF00FFCC) else ds.secondary
    } else {
        if (selected) ds.accent else ds.secondary
    }

    // DS PR 5: selective glass via DsGlass (light white 72% / dark black
    // 60%). One surface for both states; selected is distinguished by the
    // lift, scale and dot, not by pocket opacity. Icons stay readable:
    // accent/teal + secondary on the glass in both themes.
    val pocketColor = if (isDark) DsGlass.DarkSurface else DsGlass.LightSurface

    val pocketBlurEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        android.graphics.RenderEffect.createBlurEffect(15f, 15f, android.graphics.Shader.TileMode.CLAMP).asComposeRenderEffect()
    } else null

    // Press-scale (Polish PR D): 100ms, graphicsLayer lambda, on the nav
    // item itself. Composes with the selected-state scale on the inner Box.
    // The clickable keeps its default ripple (PR A) via LocalIndication;
    // only the interactionSource is shared with the press-scale.
    val navPressSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .pressScale(navPressSource)
            .clickable(
                interactionSource = navPressSource,
                indication = LocalIndication.current,
                onClick = onClick,
                role = Role.Tab
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationY = liftOffset.toPx()
                    scaleX = scale
                    scaleY = scale
                }
                .size(52.dp)
                .shadow(
                    elevation = pocketShadowElevation,
                    shape = RoundedCornerShape(22.dp),
                    clip = false,
                    ambientColor = if (isDark) Color(0xFF00FFCC).copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.05f),
                    spotColor = if (isDark) Color(0xFFFF007F).copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.10f)
                )
                .drawBehind {
                    drawRoundRect(color = pocketColor, cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()))
                }
                .border(width = DsShapes.BorderWidth, color = ds.border, shape = RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (pocketBlurEffect != null) {
                Box(modifier = Modifier.fillMaxSize().graphicsLayer { renderEffect = pocketBlurEffect })
            }
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                icon()
            }
        }
        
        Spacer(modifier = Modifier.height(4.dp))
        
        AnimatedVisibility(
            visible = selected,
            enter = scaleIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = scaleOut() + fadeOut()
        ) {
            Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(if (isDark) Color(0xFF00FFCC) else ds.accent))
        }
        
        if (!selected) {
            Spacer(modifier = Modifier.height(5.dp))
        }
    }
}
