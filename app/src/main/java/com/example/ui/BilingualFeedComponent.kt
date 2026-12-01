package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SentenceCard
import com.example.model.Story
import com.example.model.WordParsingInfo
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.LocalAppThemeStyle
import com.example.ui.theme.PopupWordTextStyle
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

// WordParsingInfo lives in com.example.model (moved there so the ViewModel can
// hold the selected word without depending on the UI package).

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BilingualFeedComponent(
    viewModel: ReaderViewModel,
    onScrollStateChanged: (Boolean) -> Unit,
    onWordPopupOpenChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val stories by viewModel.allStories.collectAsState()
    val activeStory by viewModel.activeStory.collectAsState()
    val activeStoryId by viewModel.activeStoryId.collectAsState()
    val sentences by viewModel.sentences.collectAsState()
    val fontSizeScale by viewModel.fontSizeScale.collectAsState()
    val rawSearchText = remember { mutableStateOf("") }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    // Used to tell a real sheet dismiss apart from a rotation: during a
    // configuration change the old Dialog is disposed and onDismissRequest
    // fires, but the Activity reports isChangingConfigurations == true.
    val activity = context as? android.app.Activity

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

    // Interactive parser selected word details panel state — hoisted in the
    // ViewModel so the word sheet survives rotation (the sheet re-opens from
    // this state). The UI builds the WordParsingInfo and hands it over.
    val selectedWordInfo by viewModel.selectedWordInfo.collectAsState()

    // Hoisted item-independent callbacks: stable across recompositions, so a
    // feed card only recomposes when its own sentence actually changes.
    // (Per-item callbacks — onMarkStopped, onToggleSaved, onAnalyze,
    // onRevealTranslation — stay inline; they capture per-item state.)
    val copyMessage = remember(context) { { message: String -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() } }
    val speakText = remember(viewModel) { { txt: String -> viewModel.speakText(txt) } }
    val selectWord = remember(viewModel) {
        { word: String ->
            viewModel.selectWord(
                getParserInfo(word) ?: WordParsingInfo(
                    word = word,
                    translation = "Searchable token",
                    partOfSpeech = "Lexical Token",
                    phonetic = "/${word.lowercase()}/",
                    contextNotes = "Press the Speaker icon to hear or Gemini analysis to explore grammar."
                )
            )
        }
    }

    // Tell the host (ReaderScreen) when the word popup opens/closes so it can
    // hide the floating action buttons that would otherwise cover the sheet.
    LaunchedEffect(selectedWordInfo) {
        onWordPopupOpenChanged(selectedWordInfo != null)
    }

    val carouselListState = rememberLazyListState()
    val feedListState = rememberLazyListState()

    // Keep carousel scrolled to the active story whenever activeStoryId changes
    LaunchedEffect(activeStoryId, filteredStories) {
        val targetId = activeStoryId ?: return@LaunchedEffect
        val idx = filteredStories.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            carouselListState.animateScrollToItem(idx)
        }
    }

    // Scroll the feed when switching stories. (The word selection is reset
    // in viewModel.selectStory, not here — this effect re-runs on rotation,
    // and clearing the word here would close the sheet.)
    LaunchedEffect(activeStoryId) {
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
                Text(
                    text = "No matching stories found. Add clean alignments or clear filters.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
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
                        key = { it.id }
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
                                .clickable {
                                    viewModel.selectStory(story)
                                    viewModel.clearSelectedWord()
                                }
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
                        Text(
                            text = "No sentences loaded. Tap 'Import Alignments' or add text lines in the main Reader.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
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
                            key = { _, sent -> sent.id }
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

        // Word sheet: a stock M3 ModalBottomSheet (opaque surfaceContainerHigh,
        // drag handle, full height when needed). Dismiss via scrim tap, swipe
        // or back — all route through onDismissRequest. The selected word lives
        // in the ViewModel, so the sheet re-opens after rotation.
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        selectedWordInfo?.let { parseDetails ->
            val savedWords by viewModel.savedWords.collectAsState()
            val isWordSaved = savedWords.any { it.word.equals(parseDetails.word, ignoreCase = true) }
            ModalBottomSheet(
                onDismissRequest = {
                    // During a rotation the old Dialog is disposed and this
                    // fires; isChangingConfigurations is true then, so keep
                    // the word — the sheet re-opens from the ViewModel state.
                    // A real dismiss (scrim, swipe, back) clears it.
                    if (activity?.isChangingConfigurations != true) {
                        viewModel.clearSelectedWord()
                    }
                },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                WordParserSheet(
                    parseDetails = parseDetails,
                    isSaved = isWordSaved,
                    onSpeak = { viewModel.speakText(parseDetails.word) },
                    onSaveWord = {
                        viewModel.toggleSavedWord(parseDetails)
                        copyMessage(
                            if (viewModel.isWordSaved(parseDetails.word)) "Word saved" else "Word removed"
                        )
                    },
                    onCopy = {
                        clipboardManager.setText(
                            AnnotatedString("${parseDetails.word} — ${parseDetails.translation}")
                        )
                        copyMessage("Word copied")
                    }
                )
            }
        }
    }
}

// Word sheet content (shown inside a ModalBottomSheet). Opaque — the sheet
// container is surfaceContainerHigh; no translucent fills anywhere.
// Per the redesign plan: word 28/36 + 48dp speaker, pronunciation bodyMedium,
// part-of-speech chip, translation titleMedium, definition bodyLarge, and a
// bottom row with "Save word" (FilledTonalButton) + Copy. The old AI Analyze
// button is not in the plan's sheet; Gemini analysis is still available from
// a card's Analyze button.
@Composable
fun WordParserSheet(
    parseDetails: WordParsingInfo,
    isSaved: Boolean,
    onSpeak: () -> Unit,
    onSaveWord: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(
                start = DesignTokens.Space16,
                end = DesignTokens.Space16,
                top = DesignTokens.Space8,
                bottom = DesignTokens.Space24
            )
    ) {
        // Header: word + 48dp speaker button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = parseDetails.word,
                style = PopupWordTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onSpeak,
                modifier = Modifier.size(DesignTokens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Default.VolumeUp,
                    contentDescription = "Speak word",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Space4))

        // Pronunciation
        Text(
            text = parseDetails.phonetic,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(DesignTokens.Space8))

        // Part-of-speech chip (static, not a button)
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(DesignTokens.CornerChip)
        ) {
            Box(
                modifier = Modifier.padding(
                    horizontal = DesignTokens.Space12,
                    vertical = DesignTokens.Space8
                )
            ) {
                Text(
                    text = parseDetails.partOfSpeech,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Space12))

        // Translation
        Text(
            text = parseDetails.translation,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(DesignTokens.Space8))

        // Definition / context notes
        Text(
            text = parseDetails.contextNotes,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(DesignTokens.Space16))

        // Bottom row: Save word + Copy
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
        ) {
            FilledTonalButton(
                onClick = onSaveWord,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Default.Check else Icons.Default.BookmarkAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(DesignTokens.Space8))
                Text(text = if (isSaved) "Saved" else "Save word")
            }
            OutlinedButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(DesignTokens.Space8))
                Text(text = "Copy")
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

