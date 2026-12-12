package com.example.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.SentenceCard
import com.example.model.WikiElementType
import com.example.model.WikipediaArticle
import com.example.util.LanguageUtils
import com.example.viewmodel.ReaderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WikipediaReaderComponent(
    modifier: Modifier = Modifier,
    viewModel: ReaderViewModel,
    article: WikipediaArticle,
    onClose: () -> Unit
) {
    val progress by viewModel.wikiTranslationProgress.collectAsState()
    val wikiTranslatedCount by viewModel.wikiTranslatedCount.collectAsState()
    val wikiTotalSentences by viewModel.wikiTotalSentences.collectAsState()
    val textSizeMultiplier by viewModel.wikiReaderTextSizeMultiplier.collectAsState()
    val isWikiLoading by viewModel.isWikiLoading.collectAsState()
    val wikiMsg by viewModel.wikiMessage.collectAsState()

    val listState = rememberLazyListState()
    val context = LocalContext.current
    var isConfigOpen by remember { mutableStateOf(false) }
    var selectedWordInfo by remember(article.title, article.lang) {
        mutableStateOf<WordParsingInfo?>(null)
    }

    // Hoisted item-independent callbacks: stable across recompositions, so a
    // Read Live card only recomposes when its own text actually changes.
    // (Per-item callbacks — onMarkStopped, onToggleSaved, onAnalyze — stay
    // inline; they capture per-item state.)
    val copyMessage = remember(context) { { msg: String -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
    val speakText = remember(viewModel) { { txt: String -> viewModel.speakText(txt) } }
    val selectWord = remember {
        { word: String ->
            selectedWordInfo = getParserInfo(word) ?: WordParsingInfo(
                word = word,
                translation = "Tap card to reveal sentence translation",
                partOfSpeech = "Word",
                phonetic = "/${word.lowercase()}/",
                contextNotes = "Tap the speaker icon to hear pronunciation."
            )
        }
    }

    val proseSentences = remember(article.elements) {
        article.elements.filter {
            it.type == WikiElementType.PARAGRAPH && it.originalText.isNotBlank()
        }
    }
    val targetLanguageName = remember(article.targetLang) {
        LanguageUtils.toDisplayName(article.targetLang)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${LanguageUtils.toDisplayName(article.lang)} → $targetLanguageName",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("wiki_reader_close")
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Close Reader")
                    }
                },
                actions = {
                    if (isWikiLoading && progress < 0.99f) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(22.dp)
                                .padding(end = 8.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                    }
                    IconButton(
                        onClick = { isConfigOpen = !isConfigOpen },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Text Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Download / translation progress (feature-progress): only
                // while loading. Before the first sentence arrives there is
                // no total yet, so it is indeterminate ("Downloading...").
                if (isWikiLoading) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (wikiTotalSentences == 0) {
                                "Downloading article..."
                            } else {
                                "Translating $wikiTranslatedCount / $wikiTotalSentences sentences"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (wikiTotalSentences == 0) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                AnimatedVisibility(
                    visible = isConfigOpen,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.TextFields,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Font Size: ${(textSizeMultiplier * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Slider(
                                value = textSizeMultiplier,
                                onValueChange = { viewModel.wikiReaderTextSizeMultiplier.value = it },
                                valueRange = 0.7f..2.0f,
                                modifier = Modifier.width(180.dp)
                            )
                        }
                    }
                }

                if (isWikiLoading && proseSentences.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = wikiMsg ?: "Loading article...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else if (proseSentences.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Article,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No readable sentences found in this article.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // Same paging as the two story readers: one card per swipe, the card
                    // that lands stays on the focus line, and the band above it is masked
                    // so the sentence that just left is a dim sliver instead of a readable
                    // line cut off under the top bar.
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            // One swipe, one card, landing on the focus line, like the two
                            // story readers.
                            userScrollEnabled = false,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(rememberOneCardPager(listState))
                                .testTag("wikipedia_sentence_feed"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = ReaderFocusLine, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            itemsIndexed(
                                items = proseSentences,
                                key = { _, elem -> elem.id },
                                contentType = { _, _ -> "sentence" }
                            ) { index, elem ->
                                val isUnavailable = elem.metaValue == "translation_unavailable"
                                val isLoadingItem = isWikiLoading && elem.translatedText.isBlank() && !isUnavailable
                                val sentenceCard = SentenceCard(
                                    id = index,
                                    storyId = article.pageId.toInt(),
                                    originalText = elem.originalText,
                                    translatedText = elem.translatedText,
                                    isSaved = false,
                                    orderIndex = index,
                                    // Deterministic id: the default cloudId is a fresh random UUID
                                    // on every construction, so without this the card is never
                                    // equal across recompositions and every visible card
                                    // recomposes on each incremental translation arrival.
                                    cloudId = "sent_live_${article.pageId}_$index"
                                )
                                SentenceItemView(
                                    sentence = sentenceCard,
                                    index = index,
                                    isStoppedHere = false,
                                    onMarkStopped = {},
                                    onToggleSaved = {},
                                    onCopy = copyMessage,
                                    fontSizeScale = textSizeMultiplier,
                                    alwaysShowTranslation = false,
                                    translationLanguage = targetLanguageName,
                                    originalLanguage = article.lang,
                                    onWordSelected = selectWord,
                                    selectedWord = selectedWordInfo?.word,
                                    onAnalyze = null,
                                    onSpeak = speakText,
                                    showMarkStoppedButton = false,
                                    showBookmarkStar = false,
                                    showExternalTranslateButton = false,
                                    translationUnavailable = isUnavailable,
                                    isTranslationLoading = isLoadingItem
                                )
                            }
                        }
                        ReaderFocusScrim()
                    }
                }
            }

            AnimatedVisibility(
                visible = selectedWordInfo != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                    .zIndex(10f)
            ) {
                selectedWordInfo?.let { parseDetails ->
                    // The panel has no background of its own: in the Reading tab
                    // the bottom sheet supplies one, but this overlay is drawn
                    // straight over the article, so without a surface here the
                    // card behind it shows through the text. Same token family
                    // as the sheet so both hosts look the same in light and dark.
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 3.dp,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WordParserHudOverlay(
                            parseDetails = parseDetails,
                            onSpeak = { viewModel.speakText(parseDetails.word) },
                            onAnalyze = null,
                            onDismiss = { selectedWordInfo = null }
                        )
                    }
                }
            }
        }
    }
}
