package com.example.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.example.ui.theme.DesignSystemTheme
import com.example.util.DisplayTitle
import com.example.viewmodel.ReaderViewModel
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onScrollStateChanged: (Boolean) -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToDiscover: () -> Unit = {},
    readViewMode: String = "side-by-side_feed",
    onReadViewModeChange: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // The reading screen moves to the dark base of the new design language
    // first: dark surfaces, no strokes on the cards, depth instead of outlines,
    // and the focused card raised. The rest of the app follows in the
    // main-screen stage, so the reader is not restyled twice.
    DesignSystemTheme(darkTheme = true) {
        ReaderScreenContent(
            viewModel = viewModel,
            onScrollStateChanged = onScrollStateChanged,
            onNavigateToLibrary = onNavigateToLibrary,
            onNavigateToDiscover = onNavigateToDiscover,
            readViewMode = readViewMode,
            onReadViewModeChange = onReadViewModeChange,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderScreenContent(
    viewModel: ReaderViewModel,
    onScrollStateChanged: (Boolean) -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToDiscover: () -> Unit = {},
    readViewMode: String = "side-by-side_feed",
    onReadViewModeChange: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sentences by viewModel.sentences.collectAsState()
    val activeStory by viewModel.activeStory.collectAsState()
    // Scroll state is rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position when switching tabs and coming back.
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    // One scroll-derived focus source for the whole list, shared by every card.
    val focusSource = rememberCardFocusSource(listState)
    val context = LocalContext.current

    val fontSizeScale by viewModel.fontSizeScale.collectAsState()

    var showImportDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    // Word-parser popup state, reported by BilingualFeedComponent: hide the
    // floating action buttons while the popup sheet is open so they cannot
    // cover it (they sit at the same bottom edge of the screen).
    var isWordPopupOpen by remember { mutableStateOf(false) }

    // Hoisted item-independent callbacks: stable across recompositions, so a
    // classic-mode card only recomposes when its own sentence changes.
    // (Per-item callbacks — onMarkStopped, onToggleSaved, onAnalyze,
    // onRevealTranslation — stay inline; they capture per-item state.)
    val copyMessage = remember(context) { { message: String -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() } }
    val speakText = remember(viewModel) { { txt: String -> viewModel.speakText(txt) } }

    // Emit scroll updates to notify parent container to slide-hide/show floating navigation dock
    val isScrolling = listState.isScrollInProgress
    LaunchedEffect(isScrolling) {
        onScrollStateChanged(isScrolling)
    }

    // Auto-scroll to bookmarked position or top when active story changes
    LaunchedEffect(activeStory?.id, sentences.size) {
        activeStory?.let { story ->
            if (sentences.isNotEmpty()) {
                val targetIdx = if (story.lastReadIndex > 0 && story.lastReadIndex < sentences.size) {
                    delay(150)
                    story.lastReadIndex
                } else {
                    0
                }
                listState.scrollToItem(targetIdx)
            }
        }
    }

    // Listen to parsing results to show feedback toasts
    LaunchedEffect(key1 = viewModel) {
        viewModel.importResult.collect { result ->
            when (result) {
                is ReaderViewModel.ImportResult.Success -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                }
                is ReaderViewModel.ImportResult.Error -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // The June build's dark base, from the design system spec.
            .background(Color(0xFF0E0E11))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Full-screen reading: the Bilingual Feed / Single Cards
            // toggle moved to the top-bar menu (MainActivity). This view is
            // just the reading content. readViewMode is hoisted to MainActivity.
            if (readViewMode == "side-by-side_feed") {
                BilingualFeedComponent(
                    viewModel = viewModel,
                    onScrollStateChanged = onScrollStateChanged,
                    onWordPopupOpenChanged = { isWordPopupOpen = it },
                    onNavigateToDiscover = onNavigateToDiscover,
                    modifier = Modifier.weight(1f)
                )
            } else {
                if (activeStory == null) {
                    // If no active story is selected, explain beautifully and link to the Library
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LibraryBooks,
                                contentDescription = "Go to Library",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No story selected",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Go to the Library screen to select a story or create a group category to manage your learning materials.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 320.dp)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = onNavigateToLibrary,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Library Tab")
                            }
                        }
                    }
                } else if (sentences.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Book,
                            contentDescription = "Empty Story Reader",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = DisplayTitle.clean(activeStory?.title).ifBlank { "Empty Story" },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "This story has no sentences imported yet. Type/paste aligned paragraphs, or load a text file directly mapping original to translations.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 320.dp)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showImportDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Import Alignments")
                            }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    LazyColumn(
                        state = listState,
                        // Same paging as the feed reader: one card per swipe, landing
                        // on the focus line, with the band above it masked.
                        userScrollEnabled = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(rememberOneCardPager(listState)),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = ReaderFocusLine, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        itemsIndexed(
                            items = sentences,
                            key = { _, item -> item.id },
                            contentType = { _, _ -> "sentence" }
                        ) { index, sentence ->
                            val isStoppedHere = activeStory?.lastReadIndex == index
                            // Focus drives both the scale/alpha effect and the
                            // depth: the focused card is the raised one.
                            val cardFocus = rememberCardFocusFraction(focusSource, index)
                            SentenceItemView(
                                sentence = sentence,
                                index = index,
                                isStoppedHere = isStoppedHere,
                                onMarkStopped = {
                                    activeStory?.let { story ->
                                        viewModel.updateStoryProgress(story.id, index)
                                    }
                                },
                                onToggleSaved = { viewModel.toggleSavedDirect(sentence) },
                                onCopy = copyMessage,
                                // No stroke on the reader cards: the card is a filled
                                // surface with a soft shadow, and the shadow grows as
                                // the card takes focus.
                                flatCard = true,
                                focusFraction = cardFocus,
                                modifier = Modifier
                                    .centerFocusEffect(focusSource, index)
                                    .shadow(
                                        elevation = 2.dp + 8.dp * cardFocus,
                                        shape = RoundedCornerShape(20.dp),
                                        clip = false
                                    ),
                                fontSizeScale = fontSizeScale,
                                alwaysShowTranslation = false,
                                translationLanguage = activeStory?.translationLanguage.orEmpty(),
                                originalLanguage = activeStory?.language.orEmpty(),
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

        // Circular Minimal FAB to open Import / Paste Dialog
        if (activeStory != null && !isWordPopupOpen) {
            FloatingActionButton(
                onClick = { showImportDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 32.dp, end = 24.dp)
                    .size(64.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PostAdd,
                    contentDescription = "Post / Paste Bilingual Text",
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Circular Secondary FAB to clear current story's context
        if (sentences.isNotEmpty() && !isWordPopupOpen) {
            FloatingActionButton(
                onClick = { showClearDialog = true },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 32.dp, start = 24.dp)
                    .size(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = "Clear story sentences",
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }

    // Custom Import Overlay Sheet/Dialog supporting both text paste and `.txt` file selector
    if (showImportDialog) {
        ModalBottomSheet(onDismissRequest = { showImportDialog = false }) {
                var textInput by remember { mutableStateOf("") }
                var appendInsteadOfReplace by remember { mutableStateOf(false) }

                // Text File Picker Launcher
                val filePickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri ->
                    uri?.let {
                        val contentResolver = context.contentResolver
                        try {
                            contentResolver.openInputStream(uri)?.use { inputStream ->
                                val txt = inputStream.bufferedReader().use { reader -> reader.readText() }
                                textInput = txt
                                Toast.makeText(context, "Bilingual file parsed successfully!", Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) {
                            Toast.makeText(context, "File load failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Import to: ${DisplayTitle.clean(activeStory?.title)}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = "Instructions: Input sentences. Each line represents one translation pair divided by the '|' pipe character.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))

                    // Formatting Helper Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Original sentence | Translation\nЯ живу в Москве. | I live in Moscow.",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("Paste bilingual alignments here, or import a text file below...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyLarge
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Text File Attachment Selector Panel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable {
                                filePickerLauncher.launch("text/plain")
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Attachment,
                            contentDescription = "Attach File",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Load from a (.txt) file",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Append vs Replace
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = appendInsteadOfReplace,
                            onCheckedChange = { appendInsteadOfReplace = it },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Append to current story",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Add to existing lines instead of overwriting",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showImportDialog = false },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.importText(textInput, append = appendInsteadOfReplace)
                                showImportDialog = false
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Import")
                        }
                    }
                }
        }
    }

    // Delete All Confirmation Dialog
    if (showClearDialog) {
        ModalBottomSheet(onDismissRequest = { showClearDialog = false }) {
            Column(Modifier.padding(24.dp)) {
                Text("Clear Current Story?")
                Spacer(modifier = Modifier.height(8.dp))
                Text("Are you sure you want to permanently clear all sentences for '${DisplayTitle.clean(activeStory?.title)}'? Saved starred reviews inside this story will be deleted.")
                Spacer(modifier = Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { showClearDialog = false },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            viewModel.clearActiveStorySentences()
                            showClearDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Clear")
                    }
                }
            }
        }
    }
}
