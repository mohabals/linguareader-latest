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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.lab.LabLargeTitle
import com.example.ui.lab.LabSheet
import com.example.ui.lab.LabSpacing
import com.example.ui.lab.LabType
import com.example.ui.lab.labColors
import com.example.ui.lab.LabRadius
import com.example.viewmodel.ReaderViewModel
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

@OptIn(ExperimentalMaterial3Api::class)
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
    val sentences by viewModel.sentences.collectAsState()
    val activeStory by viewModel.activeStory.collectAsState()
    // Scroll state is rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position when switching tabs and coming back.
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val context = LocalContext.current

    val fontSizeScale by viewModel.fontSizeScale.collectAsState()
    val colors = labColors()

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
                // LabLargeTitle is item 0, so sentence N sits at position N+1.
                listState.scrollToItem(if (targetIdx > 0) targetIdx + 1 else 0)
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
            .background(colors.background)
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
                            modifier = Modifier.padding(LabSpacing.s24)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LibraryBooks,
                                contentDescription = "Go to Library",
                                tint = colors.tertiaryLabel,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(LabSpacing.s16))
                            Text(
                                text = "No story selected",
                                style = LabType.title2,
                                color = colors.label
                            )
                            Spacer(modifier = Modifier.height(LabSpacing.s8))
                            Text(
                                text = "Go to the Library screen to select a story or create a group category to manage your learning materials.",
                                style = LabType.body,
                                color = colors.secondaryLabel,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 320.dp)
                            )
                            Spacer(modifier = Modifier.height(LabSpacing.s24))
                            Button(
                                onClick = onNavigateToLibrary,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.systemBlue, contentColor = androidx.compose.ui.graphics.Color.White),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(LabSpacing.s8))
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
                        modifier = Modifier.padding(LabSpacing.s24)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Book,
                            contentDescription = "Empty Story Reader",
                            tint = colors.tertiaryLabel,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(LabSpacing.s16))
                        Text(
                            text = activeStory?.title ?: "Empty Story",
                            style = LabType.title2,
                            color = colors.label
                        )
                        Spacer(modifier = Modifier.height(LabSpacing.s8))
                        Text(
                            text = "This story has no sentences imported yet. Type/paste aligned paragraphs, or load a text file directly mapping original to translations.",
                            style = LabType.body,
                            color = colors.secondaryLabel,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 320.dp)
                        )
                        Spacer(modifier = Modifier.height(LabSpacing.s24))

                        Row(horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8)) {
                            Button(
                                onClick = { showImportDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.systemBlue, contentColor = androidx.compose.ui.graphics.Color.White),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(LabSpacing.s8))
                                Text("Import Alignments")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 0.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item(contentType = "title") {
                        LabLargeTitle(text = activeStory?.title ?: "Reading")
                    }
                    itemsIndexed(
                        items = sentences,
                        key = { _, item -> item.id },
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
                            onToggleSaved = { viewModel.toggleSavedDirect(sentence) },
                            onCopy = copyMessage,
                            modifier = Modifier.padding(horizontal = LabSpacing.s16),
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
            }
            }
        }

        // Circular Minimal FAB to open Import / Paste Dialog
        if (activeStory != null && !isWordPopupOpen) {
            FloatingActionButton(
                onClick = { showImportDialog = true },
                containerColor = colors.systemBlue,
                contentColor = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = LabSpacing.s32, end = LabSpacing.s24)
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
                containerColor = colors.card,
                contentColor = colors.secondaryLabel,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = LabSpacing.s32, start = LabSpacing.s24)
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
        LabSheet(onDismissRequest = { showImportDialog = false }) {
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
                ) {
                    Text(
                        text = "Import to: ${activeStory?.title}",
                        style = LabType.title2,
                        color = colors.label
                    )
                    Spacer(modifier = Modifier.height(LabSpacing.s8))

                    Text(
                        text = "Instructions: Input sentences. Each line represents one translation pair divided by the '|' pipe character.",
                        style = LabType.subheadline,
                        color = colors.secondaryLabel
                    )

                    Spacer(modifier = Modifier.height(LabSpacing.s8))

                    // Formatting Helper Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LabRadius.s12))
                            .background(colors.fill)
                            .padding(LabSpacing.s16)
                    ) {
                        Text(
                            text = "Original sentence | Translation\n\u042f \u0436\u0438\u0432\u0443 \u0432 \u041c\u043e\u0441\u043a\u0432\u0435. | I live in Moscow.",
                            style = LabType.caption1.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = colors.systemBlue
                        )
                    }

                    Spacer(modifier = Modifier.height(LabSpacing.s16))

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("Paste bilingual alignments here, or import a text file below...", style = LabType.body, color = colors.tertiaryLabel) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        shape = RoundedCornerShape(LabRadius.s12),
                        textStyle = LabType.body,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.systemBlue,
                            unfocusedBorderColor = colors.separator,
                            focusedTextColor = colors.label,
                            unfocusedTextColor = colors.label,
                            cursorColor = colors.systemBlue
                        )
                    )

                    Spacer(modifier = Modifier.height(LabSpacing.s8))

                    // Text File Attachment Selector Panel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(LabRadius.s12))
                            .background(colors.fill)
                            .clickable {
                                filePickerLauncher.launch("text/plain")
                            }
                            .padding(LabSpacing.s16),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Attachment,
                            contentDescription = "Attach File",
                            tint = colors.systemBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(LabSpacing.s8))
                        Text(
                            text = "Load from a (.txt) file",
                            style = LabType.callout.copy(fontWeight = FontWeight.Bold),
                            color = colors.systemBlue
                        )
                    }

                    Spacer(modifier = Modifier.height(LabSpacing.s8))

                    // Append vs Replace
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = appendInsteadOfReplace,
                            onCheckedChange = { appendInsteadOfReplace = it },
                            colors = CheckboxDefaults.colors(checkedColor = colors.systemBlue)
                        )
                        Spacer(modifier = Modifier.width(LabSpacing.s8))
                        Column {
                            Text(
                                text = "Append to current story",
                                style = LabType.callout.copy(fontWeight = FontWeight.Medium),
                                color = colors.label
                            )
                            Text(
                                text = "Add to existing lines instead of overwriting",
                                style = LabType.caption1,
                                color = colors.secondaryLabel
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(LabSpacing.s24))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showImportDialog = false },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", color = colors.systemBlue)
                        }
                        Spacer(modifier = Modifier.width(LabSpacing.s8))
                        Button(
                            onClick = {
                                viewModel.importText(textInput, append = appendInsteadOfReplace)
                                showImportDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.systemBlue, contentColor = androidx.compose.ui.graphics.Color.White),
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
        LabSheet(onDismissRequest = { showClearDialog = false }) {
            Column {
                Text("Clear Current Story?", style = LabType.title2, color = colors.label)
                Spacer(modifier = Modifier.height(LabSpacing.s8))
                Text(
                    "Are you sure you want to permanently clear all sentences for '${activeStory?.title}'? Saved starred reviews inside this story will be deleted.",
                    style = LabType.body,
                    color = colors.secondaryLabel
                )
                Spacer(modifier = Modifier.height(LabSpacing.s16))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { showClearDialog = false },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", color = colors.systemBlue)
                    }
                    Spacer(modifier = Modifier.width(LabSpacing.s8))
                    Button(
                        onClick = {
                            viewModel.clearActiveStorySentences()
                            showClearDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.systemRed, contentColor = androidx.compose.ui.graphics.Color.White),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Clear")
                    }
                }
            }
        }
    }
}
