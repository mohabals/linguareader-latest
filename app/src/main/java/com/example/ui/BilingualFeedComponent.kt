package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SentenceCard
import com.example.model.Story
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.GlassyCard
import com.example.ui.theme.LocalAppThemeStyle
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

// Word breakdown structure
data class WordParsingInfo(
    val word: String,
    val translation: String,
    val partOfSpeech: String,
    val phonetic: String,
    val contextNotes: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BilingualFeedComponent(
    viewModel: ReaderViewModel,
    onScrollStateChanged: (Boolean) -> Unit,
    onWordPopupOpenChanged: (Boolean) -> Unit = {},
    onNavigateToDiscover: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val stories by viewModel.allStories.collectAsState()
    val activeStory by viewModel.activeStory.collectAsState()
    val activeStoryId by viewModel.activeStoryId.collectAsState()
    val sentences by viewModel.sentences.collectAsState()
    val fontSizeScale by viewModel.fontSizeScale.collectAsState()
    val rawSearchText = remember { mutableStateOf("") }
    val context = LocalContext.current

    // Fallback if no story is selected yet, select the first available
    LaunchedEffect(activeStoryId, stories) {
        if (activeStoryId == null && stories.isNotEmpty()) {
            viewModel.selectStory(stories.first())
        }
    }

    // Filter stories based on query search
    val filteredStories = remember(stories, rawSearchText.value) {
        val q = rawSearchText.value.trim().lowercase()
        if (q.isEmpty()) {
            stories
        } else {
            stories.filter { it.title.lowercase().contains(q) }
        }
    }

    // Interactive parser selected word details panel state
    var selectedWordInfo by remember { mutableStateOf<WordParsingInfo?>(null) }

    // Hoisted item-independent callbacks: stable across recompositions, so a
    // feed card only recomposes when its own sentence actually changes.
    // (Per-item callbacks — onMarkStopped, onToggleSaved, onAnalyze,
    // onRevealTranslation — stay inline; they capture per-item state.)
    val copyMessage = remember(context) { { message: String -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() } }
    val speakText = remember(viewModel) { { txt: String -> viewModel.speakText(txt) } }
    val selectWord = remember {
        { word: String ->
            selectedWordInfo = getParserInfo(word) ?: WordParsingInfo(
                word = word,
                translation = "Searchable token",
                partOfSpeech = "Lexical Token",
                phonetic = "/${word.lowercase()}/",
                contextNotes = "Press the Speaker icon to hear or Gemini analysis to explore grammar."
            )
        }
    }

    // Tell the host (ReaderScreen) when the word popup opens/closes so it can
    // hide the floating action buttons that would otherwise cover the sheet.
    LaunchedEffect(selectedWordInfo) {
        onWordPopupOpenChanged(selectedWordInfo != null)
    }

    // Scroll states are rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position when switching tabs and coming back.
    val carouselListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val feedListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    // Keep carousel scrolled to the active story whenever activeStoryId changes
    LaunchedEffect(activeStoryId, filteredStories) {
        val targetId = activeStoryId ?: return@LaunchedEffect
        val idx = filteredStories.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            carouselListState.animateScrollToItem(idx)
        }
    }

    // Reset transient selection and scroll feed when switching stories
    LaunchedEffect(activeStoryId) {
        selectedWordInfo = null
        val targetScroll = activeStory?.lastReadIndex?.takeIf { it > 0 && it < sentences.size } ?: 0
        feedListState.scrollToItem(targetScroll)
    }

    val appThemeStyle = LocalAppThemeStyle.current
    val isGlassy = appThemeStyle == "glassy"

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("bilingual_feed_list")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Search & Filter Row input
            OutlinedTextField(
                value = rawSearchText.value,
                onValueChange = { rawSearchText.value = it },
                placeholder = { Text("Search stories / fables...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Icon") },
                trailingIcon = {
                    if (rawSearchText.value.isNotEmpty()) {
                        IconButton(onClick = { rawSearchText.value = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear Search")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .testTag("search_stories_field"),
                shape = RoundedCornerShape(DesignTokens.CornerLarge),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedContainerColor = if (isGlassy) Color(0x1F222222) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ),
                singleLine = true
            )

            // Horizontal Swipe Stories Row
            Text(
                text = "SWIPE STORIES TO FEED",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp)
            )

            if (filteredStories.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        icon = Icons.Default.SearchOff,
                        message = "No matching stories found.",
                        actionLabel = "Clear search",
                        onAction = { rawSearchText.value = "" }
                    )
                }
            } else {
                LazyRow(
                    state = carouselListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12)
                ) {
                    lazyItems(
                        items = filteredStories,
                        key = { it.id },
                        contentType = { "story" }
                    ) { story ->
                        val isSelected = activeStoryId == story.id

                        Box(
                            modifier = Modifier
                                .widthIn(min = 140.dp, max = 220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    } else {
                                        if (isGlassy) Color(0x0EFFFFFF) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable(
                                    onClick = {
                                        viewModel.selectStory(story)
                                        selectedWordInfo = null
                                    },
                                    role = Role.Button
                                )
                                .padding(horizontal = DesignTokens.Space16, vertical = DesignTokens.Space8),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Default.MenuBook else Icons.Default.Book,
                                    contentDescription = "Story indicator",
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = story.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // The main tap-to-expand reading feed content
            if (activeStory != null) {
                Text(
                    text = "BILINGUAL READING FEED",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp)
                )

                if (sentences.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyState(
                            icon = Icons.Default.MenuBook,
                            message = "No sentences loaded.",
                            actionLabel = "Browse Discover",
                            onAction = onNavigateToDiscover
                        )
                    }
                } else {
                    LaunchedEffect(feedListState.isScrollInProgress) {
                        onScrollStateChanged(feedListState.isScrollInProgress)
                    }

                    // Single-column tap-to-expand bilingual cards
                    LazyColumn(
                        state = feedListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("sentences_bilingual_feed"),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 140.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        itemsIndexed(
                            items = sentences,
                            key = { _, sent -> sent.id },
                            contentType = { _, _ -> "sentence" }
                        ) { index, sentence ->
                            val isStoppedHere = activeStory?.lastReadIndex == index
                            SentenceItemView(
                                sentence = sentence,
                                index = index,
                                isStoppedHere = isStoppedHere,
                                onMarkStopped = {
                                    activeStory?.let { story ->
                                        viewModel.updateStoryProgress(story.id, index)
                                    }
                                },
                                onToggleSaved = {
                                    viewModel.toggleSavedDirect(sentence)
                                },
                                onCopy = copyMessage,
                                fontSizeScale = fontSizeScale,
                                alwaysShowTranslation = false,
                                translationLanguage = activeStory?.translationLanguage.orEmpty(),
                                originalLanguage = activeStory?.language.orEmpty(),
                                onWordSelected = selectWord,
                                selectedWord = selectedWordInfo?.word,
                                isGlassy = isGlassy,
                                onAnalyze = {
                                    com.example.api.GeminiClient.launchOnDeviceAnalysis(context, sentence.originalText)
                                },
                                onRevealTranslation = {
                                    viewModel.logSentenceRead(sentence.id)
                                },
                                onSpeak = speakText
                            )
                        }
                    }
                }
            }
        }

        // Expanded Interactive Word Parser HUD Panel (Anchored to custom overlay sheet)
        // Fade + slight slide (Polish PR D): 180ms, slides from a quarter of
        // its height instead of the full height.
        AnimatedVisibility(
            visible = selectedWordInfo != null,
            enter = slideInVertically(animationSpec = tween(180), initialOffsetY = { it / 4 }) + fadeIn(animationSpec = tween(180)),
            exit = slideOutVertically(animationSpec = tween(180), targetOffsetY = { it / 4 }) + fadeOut(animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .zIndex(10f)
        ) {
            selectedWordInfo?.let { parseDetails ->
                WordParserHudOverlay(
                    parseDetails = parseDetails,
                    onSpeak = { viewModel.speakText(parseDetails.word) },
                    onAnalyze = {
                        com.example.api.GeminiClient.launchOnDeviceAnalysis(context, parseDetails.word)
                    },
                    onDismiss = { selectedWordInfo = null }
                )
            }
        }
    }
}

@Composable
fun WordParserHudOverlay(
    parseDetails: WordParsingInfo,
    onSpeak: () -> Unit,
    onDismiss: () -> Unit,
    onAnalyze: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    GlassyCard(
        shape = RoundedCornerShape(24.dp),
        depth = 6.dp,
        isClearVariant = false,
        modifier = modifier
            .fillMaxWidth()
            .shadow(16.dp, shape = RoundedCornerShape(24.dp))
            // Opaque solid background: GlassyCard is translucent by design in
            // both themes (liquid-glass surface / 50% surfaceVariant), so feed
            // text bled through the sheet. This solid layer sits underneath
            // the glass surface and makes the popup fully opaque.
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(DesignTokens.Space12)
        ) {
            // Word title & quick TTS row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = parseDetails.word,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                textDirection = TextDirection.Content
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = parseDetails.phonetic,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = parseDetails.partOfSpeech.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                    )
                }

                // Press-scale (Polish PR D): 100ms, graphicsLayer lambda.
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val speakPressSource = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onSpeak,
                        interactionSource = speakPressSource,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f), CircleShape)
                            .size(DesignTokens.MinTouchTarget)
                            .pressScale(speakPressSource)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Speak Tapped Word",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (onAnalyze != null) {
                        val analyzePressSource = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onAnalyze,
                            interactionSource = analyzePressSource,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape)
                                .size(DesignTokens.MinTouchTarget)
                                .pressScale(analyzePressSource)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "AI Analyze with Gemini",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val dismissPressSource = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onDismiss,
                        interactionSource = dismissPressSource,
                        modifier = Modifier
                            .size(DesignTokens.MinTouchTarget)
                            .pressScale(dismissPressSource)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss Parser",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(DesignTokens.Space8))

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

            Spacer(modifier = Modifier.height(DesignTokens.Space8))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.Translate,
                    contentDescription = "Translation Symbol",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = parseDetails.translation,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(DesignTokens.Space8))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .padding(12.dp)
            ) {
                Text(
                    text = parseDetails.contextNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// Built-in word breakdowns dictionary for classic tales to ensure a real, high-quality translation engine
fun getParserInfo(word: String): WordParsingInfo? {
    val clean = word.replace("[.,!?;:|()\"“”]".toRegex(), "").trim().lowercase()
    return when (clean) {
        "tortuga" -> WordParsingInfo(
            word = "tortuga",
            translation = "tortoise / turtle",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/toɾˈtuɣa/",
            contextNotes = "Derives from Late Latin 'tartaruca'. Represents steady, reliable progress in fables and Spanish literature."
        )
        "liebre" -> WordParsingInfo(
            word = "liebre",
            translation = "hare / jackrabbit",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/ˈljeβɾe/",
            contextNotes = "Derives from Latin 'lepus'. Symbol of fast, erratic, or overly confident actions in European folklore."
        )
        "corría" -> WordParsingInfo(
            word = "corría",
            translation = "ran / was running",
            partOfSpeech = "Verb (imperfect past)",
            phonetic = "/koˈri.a/",
            contextNotes = "Imperfect past of 'correr' (to run) for first or third-person singular. Suggests ongoing background speed."
        )
        "rápido" -> WordParsingInfo(
            word = "rápido",
            translation = "fast / quickly",
            partOfSpeech = "Adverb or Adjective",
            phonetic = "/ˈrapiðo/",
            contextNotes = "From Latin 'rapidus' (violent, swift). Used here adverbially to mark hare's speed."
        )
        "burlaba" -> WordParsingInfo(
            word = "burlaba",
            translation = "mocked / sneered",
            partOfSpeech = "Verb (imperfect past of burlarse)",
            phonetic = "/buɾˈlaβa/",
            contextNotes = "Reflexive verb 'burlarse de' (to make fun of / mock). Denotes habit of arrogance."
        )
        "desafió" -> WordParsingInfo(
            word = "desafió",
            translation = "challenged",
            partOfSpeech = "Verb (preterite past of desafiar)",
            phonetic = "/desaˈfjo/",
            contextNotes = "Third-person singular preterite of 'desafiar'. Indicates a completed, bold historical challenge."
        )
        "carrera" -> WordParsingInfo(
            word = "carrera",
            translation = "race / run / track",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/kaˈreɾa/",
            contextNotes = "From root 'carro' (cart). Represents structured athletic trials or paths."
        )
        "aceptó" -> WordParsingInfo(
            word = "aceptó",
            translation = "accepted",
            partOfSpeech = "Verb (preterite past of aceptar)",
            phonetic = "/asepˈto/",
            contextNotes = "Preterite past of 'aceptar' (to accept). Fast response of pride."
        )
        "segura" -> WordParsingInfo(
            word = "segura",
            translation = "sure / confident",
            partOfSpeech = "Adjective (feminine)",
            phonetic = "/seˈɣuɾa/",
            contextNotes = "Feminine singular of 'seguro'. Highlights arrogance and lack of self-doubt."
        )
        "siesta" -> WordParsingInfo(
            word = "siesta",
            translation = "afternoon nap / rest",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/ˈsjesta/",
            contextNotes = "Historically derives from Latin 'sexta' (sixth hour after sunrise - midday). Represents relaxation."
        )
        "dormía" -> WordParsingInfo(
            word = "dormía",
            translation = "slept / was sleeping",
            partOfSpeech = "Verb (imperfect past)",
            phonetic = "/doɾˈmi.a/",
            contextNotes = "Imperfect third-person singular of 'dormir' (to sleep). Background state during tortoise's advance."
        )
        "caminando" -> WordParsingInfo(
            word = "caminando",
            translation = "walking / marching",
            partOfSpeech = "Gerund (verb token)",
            phonetic = "/kamiˈnando/",
            contextNotes = "Gerund form of 'caminar' (to walk). Suggests active, rhythmic process."
        )
        "lentamente" -> WordParsingInfo(
            word = "lentamente",
            translation = "slowly",
            partOfSpeech = "Adverb",
            phonetic = "/lentamente/",
            contextNotes = "Combination of feminine adjective 'lenta' + adverbial loader '-mente'."
        )
        "meta" -> WordParsingInfo(
            word = "meta",
            translation = "goal / target / finish line",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/ˈmeta/",
            contextNotes = "Used in sports and learning achievements to designate target objectives."
        )
        "despertó" -> WordParsingInfo(
            word = "despertó",
            translation = "woke up",
            partOfSpeech = "Verb (preterite past)",
            phonetic = "/despeɾˈto/",
            contextNotes = "Preterite third-person singular of 'despertar' (to awaken). Abrupt return of consciousness."
        )
        "fuerzas" -> WordParsingInfo(
            word = "fuerzas",
            translation = "strengths / forces",
            partOfSpeech = "Noun (feminine plural)",
            phonetic = "/ˈfweɾθas/",
            contextNotes = "Plural of 'fuerza'. Emphasizes sudden athletic desperation."
        )
        "ganó" -> WordParsingInfo(
            word = "ganó",
            translation = "won",
            partOfSpeech = "Verb (preterite past)",
            phonetic = "/ɡaˈno/",
            contextNotes = "Preterite third-person singular of 'ganar' (to win/earn). Completed triumph."
        )
        "constancia" -> WordParsingInfo(
            word = "constancia",
            translation = "perseverance / consistency",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/konsˈtanθja/",
            contextNotes = "From Latin 'constantia' (perseverance, firmness). The primary moral value of the fable."
        )
        "vence" -> WordParsingInfo(
            word = "vence",
            translation = "defeats / beats",
            partOfSpeech = "Verb (present of vencer)",
            phonetic = "/ˈbenθe/",
            contextNotes = "Third-person singular present of 'vencer' (to defeat). Establishes universal truth."
        )
        "rapidez" -> WordParsingInfo(
            word = "rapidez",
            translation = "speed / swiftness",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/rapiˈðeθ/",
            contextNotes = "From 'rápido' + suffix '-ez' creating abstract quality noun."
        )
        
        // German words:
        "wind" -> WordParsingInfo(
            word = "Wind",
            translation = "wind / breeze",
            partOfSpeech = "Noun (masculine)",
            phonetic = "/vɪnt/",
            contextNotes = "German nouns are always capitalized. Shares same Proto-Germanic root as English 'wind'."
        )
        "weht" -> WordParsingInfo(
            word = "weht",
            translation = "blows",
            partOfSpeech = "Verb (present of wehen)",
            phonetic = "/veːt/",
            contextNotes = "Third-person singular present of 'wehen' (to blow / drift)."
        )
        "sanft" -> WordParsingInfo(
            word = "sanft",
            translation = "gently / softly",
            partOfSpeech = "Adverb or Adjective",
            phonetic = "/zanft/",
            contextNotes = "Equates to English 'soft' or 'gentle'. Adds peace to the evening scene."
        )
        "straßen" -> WordParsingInfo(
            word = "Straßen",
            translation = "streets / roads",
            partOfSpeech = "Noun (feminine plural)",
            phonetic = "/ˈʃtʁaːsn̩/",
            contextNotes = "Plural of 'Straße'. Broad thoroughfare channels."
        )
        "lichter" -> WordParsingInfo(
            word = "Lichter",
            translation = "lights / glows",
            partOfSpeech = "Noun (neuter plural)",
            phonetic = "/ˈlɪçtɐ/",
            contextNotes = "Plural of 'Licht' (light). Illuminates the urban evening scenery."
        )
        "stadt" -> WordParsingInfo(
            word = "Stadt",
            translation = "city / town",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/ʃtat/",
            contextNotes = "From Middle High German 'stat' (location / townplace)."
        )
        "begannen" -> WordParsingInfo(
            word = "begannen",
            translation = "began / started",
            partOfSpeech = "Verb (past of beginnen)",
            phonetic = "/bəˈɡanən/",
            contextNotes = "First/Third-person plural past tense of 'beginnen'. Ongoing change of ambient state."
        )
        "herrlich" -> WordParsingInfo(
            word = "herrlich",
            translation = "magnificently / gloriously",
            partOfSpeech = "Adverb",
            phonetic = "/ˈhɛʁlɪç/",
            contextNotes = "Adverb deriving from 'Herr' (lord). Denotes outstanding scale/glory of view."
        )
        "leuchten" -> WordParsingInfo(
            word = "leuchten",
            translation = "to glow / gleam / shine",
            partOfSpeech = "Verb (infinitive)",
            phonetic = "/ˈlɔʏçtn̩/",
            contextNotes = "Infinitive. Acts with 'begannen' as double verb structure."
        )
        "magischer" -> WordParsingInfo(
            word = "magischer",
            translation = "magical",
            partOfSpeech = "Adjective (masculine singular nominative)",
            phonetic = "/ˈmaːɡɪʃɐ/",
            contextNotes = "Masculine inflected form of 'magisch' modifying 'Moment'."
        )
        "sommerabend" -> WordParsingInfo(
            word = "Sommerabend",
            translation = "summer evening",
            partOfSpeech = "Noun (masculine compound)",
            phonetic = "/ˈzɔmɐˌaːbənt/",
            contextNotes = "Compound noun of 'Sommer' (summer) + 'Abend' (evening). Takes gender of last noun (masculine)."
        )
        "menschen" -> WordParsingInfo(
            word = "Menschen",
            translation = "people / humans",
            partOfSpeech = "Noun (masculine plural)",
            phonetic = "/ˈmɛnʃn̩/",
            contextNotes = "Plural of 'Mensch'. Generic term for collection of individuals."
        )
        "gemütlichen" -> WordParsingInfo(
            word = "gemütlichen",
            translation = "cozy / comfortable / relaxed",
            partOfSpeech = "Adjective (plural dative inflected)",
            phonetic = "/ɡəˈmyːtlɪçn̩/",
            contextNotes = "Adjective derived from 'Gemüt' (mind/soul). Key cultural concept representing cozy hospitality."
        )
        "straßencafés" -> WordParsingInfo(
            word = "Straßencafés",
            translation = "street cafes / sidewalk cafes",
            partOfSpeech = "Noun (neuter plural)",
            phonetic = "/ˈʃtʁaːsn̩kaˌfeːs/",
            contextNotes = "Compound of 'Straße' (street) + French loanword 'Café'."
        )
        "tranken" -> WordParsingInfo(
            word = "tranken",
            translation = "drank",
            partOfSpeech = "Verb (past of trinken)",
            phonetic = "/ˈtʁaŋkn̩/",
            contextNotes = "Plural past form of 'trinken'. Shares root with English 'drank'."
        )
        "kaffee" -> WordParsingInfo(
            word = "Kaffee",
            translation = "coffee",
            partOfSpeech = "Noun (masculine)",
            phonetic = "/ˈkafe/",
            contextNotes = "From Arabic 'qahwah' via Italian/French. Standard hot cafe beverage."
        )
        "plauderten" -> WordParsingInfo(
            word = "plauderten",
            translation = "chattered / chatted",
            partOfSpeech = "Verb (past of plaudern)",
            phonetic = "/ˈplaʊ̯dɐtn̩/",
            contextNotes = "To engage in soft, friendly casual conversation."
        )
        "lachten" -> WordParsingInfo(
            word = "lachten",
            translation = "laughed",
            partOfSpeech = "Verb (past of lachen)",
            phonetic = "/ˈlaxtn̩/",
            contextNotes = "Verb of laughing together."
        )
        "gemeinsam" -> WordParsingInfo(
            word = "gemeinsam",
            translation = "together / jointly",
            partOfSpeech = "Adverb",
            phonetic = "/ɡəˈmaɪ̯nzaːm/",
            contextNotes = "Suggests community and shared laughter."
        )
        "straßenmusiker" -> WordParsingInfo(
            word = "Straßenmusiker",
            translation = "street musician",
            partOfSpeech = "Noun (masculine)",
            phonetic = "/ˈʃtʁaːsn̩ˌmuːzɪkɐ/",
            contextNotes = "Compounded from 'Straße' and 'Musiker' (musician)."
        )
        "spielte" -> WordParsingInfo(
            word = "spielte",
            translation = "played",
            partOfSpeech = "Verb (past of spielen)",
            phonetic = "/ˈʃpiːltə/",
            contextNotes = "Past third-person singular of 'spielen' (to play)."
        )
        "melodie" -> WordParsingInfo(
            word = "Melodie",
            translation = "melody",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/meloˈdiː/",
            contextNotes = "Feminine singular. Melodic sound stream."
        )
        "gitarre" -> WordParsingInfo(
            word = "Gitarre",
            translation = "guitar",
            partOfSpeech = "Noun (feminine)",
            phonetic = "/ɡiˈtaʁə/",
            contextNotes = "Feminine musical instrument."
        )
        "leben" -> WordParsingInfo(
            word = "Leben",
            translation = "life / existence",
            partOfSpeech = "Noun (neuter)",
            phonetic = "/ˈleːbn̩/",
            contextNotes = "Neuter singular noun derived from the verb 'leben' (to live)."
        )
        "friedlich" -> WordParsingInfo(
            word = "friedlich",
            translation = "peaceful",
            partOfSpeech = "Adjective / Adverb",
            phonetic = "/ˈfʁiːtlɪç/",
            contextNotes = "Formed from 'Friede' (peace) + adjective suffix '-lich'."
        )
        "vollkommen" -> WordParsingInfo(
            word = "vollkommen",
            translation = "complete / perfect",
            partOfSpeech = "Adjective / Adverb",
            phonetic = "/ˈfɔlkɔmən/",
            contextNotes = "Literally 'fully come'. Represents total satisfaction or absolute completeness."
        )
        else -> null
    }
}

// Standard flow row since FlowRow exists in ExperimentalLayoutApi
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRow(
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    modifier: Modifier = Modifier,
    content: @Composable FlowRowScope.() -> Unit
) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = verticalArrangement,
        content = content
    )
}

