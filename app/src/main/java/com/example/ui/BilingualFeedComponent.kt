package com.example.ui

import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.example.R
import com.example.model.SentenceCard
import com.example.model.Story
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

// Translation shown in the word sheet. A tapped word is translated with the
// app's own free translation endpoint, the same one article sentences use, so
// the sheet never sits on an untranslated placeholder. No AI here.
sealed interface WordTranslationState {
    object Idle : WordTranslationState
    object Loading : WordTranslationState
    data class Done(val text: String) : WordTranslationState
    object Failed : WordTranslationState
}

// Word breakdown structure
data class WordParsingInfo(
    val word: String,
    val translation: String,
    val partOfSpeech: String,
    val phonetic: String,
    val contextNotes: String
)

// The design system applies to this screen only, so each screen can move over
// on its own turn. The word panel is drawn inside this theme, so it keeps the
// surface it was verified with.
@Composable
fun BilingualFeedComponent(
    viewModel: ReaderViewModel,
    onScrollStateChanged: (Boolean) -> Unit,
    onWordPopupOpenChanged: (Boolean) -> Unit = {},
    onNavigateToDiscover: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    DesignSystemTheme(darkTheme = LocalIsDarkTheme.current) {
        BilingualFeedComponentContent(
            viewModel = viewModel,
            onScrollStateChanged = onScrollStateChanged,
            onWordPopupOpenChanged = onWordPopupOpenChanged,
            onNavigateToDiscover = onNavigateToDiscover,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun BilingualFeedComponentContent(
    viewModel: ReaderViewModel,
    onScrollStateChanged: (Boolean) -> Unit,
    onWordPopupOpenChanged: (Boolean) -> Unit = {},
    onNavigateToDiscover: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val stories by viewModel.allStories.collectAsStateWithLifecycle()
    val activeStory by viewModel.activeStory.collectAsStateWithLifecycle()
    val activeStoryId by viewModel.activeStoryId.collectAsStateWithLifecycle()
    val sentences by viewModel.sentences.collectAsStateWithLifecycle()
    val fontSizeScale by viewModel.fontSizeScale.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Fallback if no story is selected yet, select the first available
    LaunchedEffect(activeStoryId, stories) {
        if (activeStoryId == null && stories.isNotEmpty()) {
            viewModel.selectStory(stories.first())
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
    // The sheet opens at once and the translation fills in behind it. Demo
    // words keep their written translation and skip the network call.
    var wordTranslation by remember { mutableStateOf<WordTranslationState>(WordTranslationState.Idle) }
    val wordScope = rememberCoroutineScope()
    val selectWord = remember(viewModel, context) {
        { word: String ->
            val known = getParserInfo(word)
            selectedWordInfo = known ?: WordParsingInfo(
                word = word,
                translation = "",
                partOfSpeech = "Word",
                phonetic = "/${word.lowercase()}/",
                contextNotes = ""
            )
            if (known != null) {
                wordTranslation = WordTranslationState.Done(known.translation)
            } else {
                wordTranslation = WordTranslationState.Loading
                wordScope.launch {
                    val translated = try {
                        com.example.api.WikipediaReaderService.translateElement(
                            context,
                            viewModel.profileTargetIso(),
                            viewModel.profileNativeIso(),
                            com.example.model.WikiElement(
                                id = "word_sheet",
                                type = com.example.model.WikiElementType.PARAGRAPH,
                                originalText = word
                            )
                        )
                    } catch (e: Exception) {
                        ""
                    }
                    wordTranslation = if (translated.isBlank()) {
                        WordTranslationState.Failed
                    } else {
                        WordTranslationState.Done(translated)
                    }
                }
            }
            Unit
        }
    }

    // Tell the host (ReaderScreen) when the word popup opens/closes so it can
    // hide the floating action buttons that would otherwise cover the sheet.
    LaunchedEffect(selectedWordInfo) {
        onWordPopupOpenChanged(selectedWordInfo != null)
    }

    // Scroll state is rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position when switching tabs and coming back.
    val feedListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    // Reset transient selection and scroll feed when switching stories
    LaunchedEffect(activeStoryId) {
        selectedWordInfo = null
        val targetScroll = activeStory?.lastReadIndex?.takeIf { it > 0 && it < sentences.size } ?: 0
        feedListState.scrollToItem(targetScroll)
    }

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
            // Full-screen reading: the search bar and the story
            // carousel live on Discover now (back arrow / menu). This view
            // is just the reading feed, filling the screen. (Revision: the
            // 'BILINGUAL READING FEED' label is removed too, so the first
            // card starts immediately under the title row.)
            // The main tap-to-expand reading feed content
            if (activeStory != null) {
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

                    val focusSource = rememberCardFocusSource(feedListState)

                    // Single-column tap-to-expand bilingual cards
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        LazyColumn(
                            state = feedListState,
                            // One card per swipe, and the card that lands stays on
                            // the focus line instead of wherever the drag stopped.
                            userScrollEnabled = false,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(rememberOneCardPager(feedListState))
                                .testTag("sentences_bilingual_feed"),
                            // The first card starts on the focus line, so nothing is
                            // ever parked above it under the header.
                            contentPadding = PaddingValues(top = ReaderFocusLine, bottom = 140.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            itemsIndexed(
                                items = sentences,
                                key = { _, sent -> sent.id },
                                contentType = { _, _ -> "sentence" }
                            ) { index, sentence ->
                                val isStoppedHere = activeStory?.lastReadIndex == index
                                val cardFocus = rememberCardFocusFraction(focusSource, index)
                                SentenceItemView(
                                    sentence = sentence,
                                    index = index,
                                    flatCard = true,
                                    focusFraction = cardFocus,
                                    modifier = Modifier
                                        .centerFocusEffect(focusSource, index)
                                        .shadow(
                                            elevation = 2.dp + 8.dp * cardFocus,
                                            shape = RoundedCornerShape(20.dp),
                                            clip = false
                                        ),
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
                        // Masks the band above the focus line: the card that just left
                        // must not be readable, cut off, under the reader header.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(ReaderFocusLine)
                                .background(
                                    Brush.verticalGradient(
                                        0f to MaterialTheme.colorScheme.background,
                                        0.9f to MaterialTheme.colorScheme.background,
                                        1f to MaterialTheme.colorScheme.background.copy(alpha = 0f)
                                    )
                                )
                        )
                    }
                }
            }
        }

        // Expanded Interactive Word Parser HUD Panel (stock ModalBottomSheet)
        selectedWordInfo?.let { parseDetails ->
            ModalBottomSheet(onDismissRequest = { selectedWordInfo = null }) {
                WordParserHudOverlay(
                    parseDetails = parseDetails,
                    translation = wordTranslation,
                    onSpeak = { viewModel.speakText(parseDetails.word) },
                    onDismiss = { selectedWordInfo = null }
                )
            }
        }
    }
}

@Composable
fun WordParserHudOverlay(
    parseDetails: WordParsingInfo,
    translation: WordTranslationState = WordTranslationState.Idle,
    onSpeak: () -> Unit,
    onDismiss: () -> Unit,
    onAnalyze: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 480.dp)
            .verticalScroll(rememberScrollState())
            // The sheet already sits inside the system navigation-bar inset;
            // this is the extra gap so the last row never reads as flush with
            // the gesture bar.
            .padding(
                start = 16.dp,
                top = 8.dp,
                end = 16.dp,
                bottom = 32.dp
            )
    ) {
        Spacer(modifier = Modifier.height(8.dp))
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
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textDirection = TextDirection.Content
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = parseDetails.phonetic,
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = parseDetails.partOfSpeech.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onSpeak,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                            .size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Speak Tapped Word",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (onAnalyze != null) {
                        IconButton(
                            onClick = onAnalyze,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surface, CircleShape)
                                .size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "AI Analyze with Gemini",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss Parser",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.Translate,
                    contentDescription = "Translation Symbol",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                when (translation) {
                    is WordTranslationState.Done -> Text(
                        text = translation.text,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    WordTranslationState.Loading -> Text(
                        text = "Translating...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WordTranslationState.Failed -> Text(
                        text = "Translation unavailable - check connection",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    WordTranslationState.Idle -> Text(
                        text = parseDetails.translation,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (parseDetails.contextNotes.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp)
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
