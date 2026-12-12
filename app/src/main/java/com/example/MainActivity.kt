package com.example // ⚠️ Ensure this matches your project's true package location

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import com.example.util.DisplayTitle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

// --- FIREBASE IMPORTS ADDED SOBERLY HERE ---
import com.google.firebase.FirebaseApp

import com.example.ui.DesignSpecimenScreen
import com.example.ui.LibraryScreen
import com.example.ui.ReaderScreen
import com.example.ui.SavedScreen
import com.example.ui.SettingsScreen
import com.example.ui.SignInScreen
import com.example.ui.SignUpScreen
import com.example.ui.VerificationPendingScreen
import com.example.ui.WikipediaReaderComponent
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.viewmodel.ReaderViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // 🚀 CRITICAL CORE LAYER: Start Firebase services right on initialization
        FirebaseApp.initializeApp(this)

        // Offline Stage 2 QA hook: a capture launches the app with this extra to
        // enqueue the refill work once, with its real constraints.
        if (intent?.getBooleanExtra("offline_prefetch_qa", false) == true) {
            com.example.offline.OfflinePrefetchWorker.scheduleNow(this)
        }

        setContent {
            val viewModel: ReaderViewModel = viewModel()
            val isDarkModeSetting by viewModel.isDarkMode.collectAsStateWithLifecycle()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val darkTheme = when (isDarkModeSetting) {
                null -> systemDark
                true -> true
                false -> false
            }
            DesignSystemTheme(darkTheme = darkTheme) {
                MainAppContainer(viewModel)
            }
        }
    }
}

enum class ReaderScreenType {
    DISCOVER, LIBRARY, FEED, SAVED, SETTINGS
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainAppContainer(viewModel: ReaderViewModel) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    val isEmailVerified by viewModel.isEmailVerifiedFlow.collectAsStateWithLifecycle()
    val isOnboardingCompleted by viewModel.isOnboardingCompleted.collectAsStateWithLifecycle()

    // Auth entry: shown only when the user has neither an account nor
    // guest mode. A guest (uid "guest_user_uid") counts as logged in, so
    // they enter Explore directly with no account. Sign-up is a mode of
    // this same entry flow, not a separate screen in the nav graph.
    var authShowSignUp by remember { mutableStateOf(false) }

    if (!isLoggedIn) {
        if (authShowSignUp) {
            SignUpScreen(
                viewModel = viewModel,
                onBackToSignIn = { authShowSignUp = false },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            SignInScreen(
                viewModel = viewModel,
                onCreateAccount = { authShowSignUp = true },
                modifier = Modifier.fillMaxSize()
            )
        }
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

    // Design-system specimen (debug only): opened from the "Design system"
    // row at the bottom of Settings. The branch is gated on
    // BuildConfig.DEBUG, so in a release build there is no path to it.
    var showDesignSpecimen by remember { mutableStateOf(false) }
    if (BuildConfig.DEBUG && showDesignSpecimen) {
        DesignSpecimenScreen(
            onBack = { showDesignSpecimen = false },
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
    val wikiViewerOpen by viewModel.wikiViewerOpen.collectAsStateWithLifecycle()
    val activeWikiArticle by viewModel.activeWikipediaArticle.collectAsStateWithLifecycle()
    BackHandler(enabled = wikiViewerOpen) {
        viewModel.closeWikipediaArticle()
        currentScreen = ReaderScreenType.DISCOVER
    }

    // Progress state (feature-progress): for the background-job banner
    // on non-Discover tabs.
    val isWikiLoading by viewModel.isWikiLoading.collectAsStateWithLifecycle()
    val wikiInProgress by viewModel.wikiArticleInProgress.collectAsStateWithLifecycle()
    val wikiTranslatedCount by viewModel.wikiTranslatedCount.collectAsStateWithLifecycle()
    val wikiTotalSentences by viewModel.wikiTotalSentences.collectAsStateWithLifecycle()
    val wikiProgress by viewModel.wikiTranslationProgress.collectAsStateWithLifecycle()
    val wikiMsg by viewModel.wikiMessage.collectAsStateWithLifecycle()

    // The dock follows the list: it slides away when the reader scrolls down
    // through Explore or Words and comes back as soon as they scroll up.
    // Reset it on every tab change so it never stays hidden on a tab that
    // has not been scrolled yet.
    var hideBottomBar by remember { mutableStateOf(false) }
    LaunchedEffect(currentScreen) { hideBottomBar = false }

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
    
    val activeStory by viewModel.activeStory.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentScreen != ReaderScreenType.FEED) {
                AnimatedVisibility(
                    visible = !hideBottomBar,
                    enter = slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = tween(durationMillis = 250)
                    ) + fadeIn(animationSpec = tween(150)),
                    exit = slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = tween(durationMillis = 250)
                    ) + fadeOut(animationSpec = tween(150))
                ) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentScreen == ReaderScreenType.DISCOVER,
                            onClick = { currentScreen = ReaderScreenType.DISCOVER },
                            icon = {
                                AnimatedNavIcon(
                                    selected = currentScreen == ReaderScreenType.DISCOVER,
                                    icon = Icons.Default.Explore,
                                    description = "Discover Content"
                                )
                            },
                            label = { Text("Explore", maxLines = 1, softWrap = false) }
                        )
                        NavigationBarItem(
                            selected = currentScreen == ReaderScreenType.LIBRARY,
                            onClick = { currentScreen = ReaderScreenType.LIBRARY },
                            icon = {
                                AnimatedNavIcon(
                                    selected = currentScreen == ReaderScreenType.LIBRARY,
                                    icon = Icons.Default.Home,
                                    description = "Home"
                                )
                            },
                            label = { Text("Home", maxLines = 1, softWrap = false) }
                        )
                        NavigationBarItem(
                            selected = currentScreen == ReaderScreenType.FEED,
                            onClick = { currentScreen = ReaderScreenType.FEED },
                            icon = {
                                AnimatedNavIcon(
                                    selected = currentScreen == ReaderScreenType.FEED,
                                    icon = Icons.Default.MenuBook,
                                    description = "Reading Feed"
                                )
                            },
                            label = { Text("Reading", maxLines = 1, softWrap = false) }
                        )
                        NavigationBarItem(
                            selected = currentScreen == ReaderScreenType.SAVED,
                            onClick = { currentScreen = ReaderScreenType.SAVED },
                            icon = {
                                AnimatedNavIcon(
                                    selected = currentScreen == ReaderScreenType.SAVED,
                                    icon = Icons.Default.Bookmark,
                                    description = "Words"
                                )
                            },
                            label = { Text("Words", maxLines = 1, softWrap = false) }
                        )
                        NavigationBarItem(
                            selected = currentScreen == ReaderScreenType.SETTINGS,
                            onClick = { currentScreen = ReaderScreenType.SETTINGS },
                            icon = {
                                AnimatedNavIcon(
                                    selected = currentScreen == ReaderScreenType.SETTINGS,
                                    icon = Icons.Default.Settings,
                                    description = "Settings"
                                )
                            },
                            label = { Text("Settings", maxLines = 1, softWrap = false) }
                        )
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
                    .background(MaterialTheme.colorScheme.background)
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
                    shape = RoundedCornerShape(12.dp),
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
            val readerBarView = androidx.compose.ui.platform.LocalView.current
            // System bar icons follow the app theme on every screen. The reader
            // header is dark in both themes, so its icons stay light, and the
            // navigation bar has to match the theme too instead of keeping
            // whatever the last screen left behind.
            val isDarkTheme = LocalIsDarkTheme.current
            SideEffect {
                val w = (readerBarView.context as android.app.Activity).window
                val bars = androidx.core.view.WindowCompat.getInsetsController(w, readerBarView)
                bars.isAppearanceLightStatusBars =
                    currentScreen != ReaderScreenType.FEED && !isDarkTheme
                bars.isAppearanceLightNavigationBars = !isDarkTheme
            }
            if (currentScreen != ReaderScreenType.DISCOVER) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (currentScreen == ReaderScreenType.FEED) androidx.compose.ui.graphics.Color(0xFF0E0E11) else androidx.compose.ui.graphics.Color.Transparent)
                        .statusBarsPadding()
                        // Full-screen reading: on the FEED
                        // the title row sits right under the status bar with
                        // minimal padding, so content starts immediately.
                        .padding(top = if (currentScreen == ReaderScreenType.FEED) 0.dp else 16.dp, bottom = if (currentScreen == ReaderScreenType.FEED) 4.dp else 8.dp, start = if (currentScreen == ReaderScreenType.FEED) 12.dp else 24.dp, end = 24.dp),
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
                                tint = (if (currentScreen == ReaderScreenType.FEED) androidx.compose.ui.graphics.Color(0xFFE6E1E5) else MaterialTheme.colorScheme.onBackground)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (currentScreen) {
                                ReaderScreenType.DISCOVER -> ""
                                ReaderScreenType.LIBRARY -> "MY STORIES HOME"
                                // The imported title carries a "[WP:RU->AR]" tag that
                                // belongs in the database, not on screen.
                                ReaderScreenType.FEED -> activeStory?.let { "READING: ${DisplayTitle.clean(it.title).uppercase()}" } ?: "BILINGUAL STORY FEED"
                                ReaderScreenType.SAVED -> "STARRED VOCABULARY REVIEWS"
                                ReaderScreenType.SETTINGS -> "APPLICATION CONTROL PANEL"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            ),
                            // On the dark reader header the theme's secondary
                            // text colour disappears, so the eyebrow is the
                            // reader's own light tone, held back a little.
                            color = if (currentScreen == ReaderScreenType.FEED) {
                                androidx.compose.ui.graphics.Color(0xFFE6E1E5).copy(alpha = 0.72f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when (currentScreen) {
                                ReaderScreenType.DISCOVER -> ""
                                ReaderScreenType.LIBRARY -> "Collections Deck"
                                ReaderScreenType.FEED -> DisplayTitle.clean(activeStory?.title).ifBlank { "No story selected" }
                                ReaderScreenType.SAVED -> "Vocabulary"
                                ReaderScreenType.SETTINGS -> "System Settings"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = (if (currentScreen == ReaderScreenType.FEED) androidx.compose.ui.graphics.Color(0xFFE6E1E5) else MaterialTheme.colorScheme.onBackground),
                            // A long article title must never take most of the
                            // screen: two lines, then an ellipsis.
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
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
                                    tint = (if (currentScreen == ReaderScreenType.FEED) androidx.compose.ui.graphics.Color(0xFFE6E1E5) else MaterialTheme.colorScheme.onBackground)
                                )
                            }
                        }
                        if (showFeedMenu) {
                            ModalBottomSheet(onDismissRequest = { showFeedMenu = false }) {
                                Column(Modifier.padding(24.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                readViewMode = "side-by-side_feed"
                                                showFeedMenu = false
                                            }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ViewList,
                                            contentDescription = null,
                                            tint = if (readViewMode == "side-by-side_feed") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Text("Bilingual Feed")
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                readViewMode = "classic"
                                                showFeedMenu = false
                                            }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.List,
                                            contentDescription = null,
                                            tint = if (readViewMode == "classic") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Text("Single Cards")
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                showFeedMenu = false
                                                currentScreen = ReaderScreenType.DISCOVER
                                            }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Text("Discover stories")
                                    }
                                }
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
                        onBottomBarHidden = { hideBottomBar = it },
                        modifier = Modifier.fillMaxSize()
                    )
                    ReaderScreenType.LIBRARY -> LibraryScreen(viewModel = viewModel, onNavigateToFeed = { currentScreen = ReaderScreenType.FEED }, onNavigateToDiscover = { currentScreen = ReaderScreenType.DISCOVER }, modifier = Modifier.fillMaxSize())
                    ReaderScreenType.FEED -> ReaderScreen(viewModel = viewModel, onScrollStateChanged = { hideBottomBar = it }, onNavigateToLibrary = { currentScreen = ReaderScreenType.LIBRARY }, onNavigateToDiscover = { currentScreen = ReaderScreenType.DISCOVER }, readViewMode = readViewMode, onReadViewModeChange = { readViewMode = it }, modifier = Modifier.fillMaxSize())
                    ReaderScreenType.SAVED -> SavedScreen(viewModel = viewModel, onScrollStateChanged = { hideBottomBar = it }, onNavigateToFeed = { currentScreen = ReaderScreenType.FEED }, modifier = Modifier.fillMaxSize())
                    ReaderScreenType.SETTINGS -> SettingsScreen(viewModel = viewModel, onOpenDesignSystem = { showDesignSpecimen = true }, modifier = Modifier.fillMaxSize())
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

/**
 * The selected destination's icon grows into place with a short spring and the
 * unselected ones sit slightly smaller, so the current tab reads at a glance
 * and the change is visible the moment it happens. Material 3 keeps the pill
 * indicator; this only moves the icon itself.
 */
@Composable
private fun AnimatedNavIcon(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.84f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "nav-icon-scale"
    )
    Icon(
        imageVector = icon,
        contentDescription = description,
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    )
}
