package com.example.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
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
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.example.viewmodel.ReaderViewModel
import com.example.ui.theme.DesignTokens
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onScrollStateChanged: (Boolean) -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToDiscover: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sentences by viewModel.sentences.collectAsState()
    val activeStory by viewModel.activeStory.collectAsState()
    // Scroll state is rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position when switching tabs and coming back.
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val context = LocalContext.current

    val fontSizeScale by viewModel.fontSizeScale.collectAsState()
    val isGlassy = com.example.ui.theme.LocalAppThemeStyle.current == "glassy"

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

    var readViewMode by remember { mutableStateOf("side-by-side_feed") }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Elegant Visual Header Tabs for Switching Reading Modes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = DesignTokens.Space8)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(DesignTokens.CornerMedium))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tab 1: Side-by-Side Scrolling Feed
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = DesignTokens.MinTouchTarget)
                        .clip(RoundedCornerShape(DesignTokens.CornerSmall))
                        .background(if (readViewMode == "side-by-side_feed") MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { readViewMode = "side-by-side_feed" }
                        .padding(vertical = DesignTokens.Space8),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ViewStream,
                            contentDescription = "Bilingual Feed Mode",
                            tint = if (readViewMode == "side-by-side_feed") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(DesignTokens.Space8))
                        Text(
                            text = "Bilingual Feed",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (readViewMode == "side-by-side_feed") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Tab 2: Standard Focused Cards Loop
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = DesignTokens.MinTouchTarget)
                        .clip(RoundedCornerShape(DesignTokens.CornerSmall))
                        .background(if (readViewMode == "classic") MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { readViewMode = "classic" }
                        .padding(vertical = DesignTokens.Space8),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ViewAgenda,
                            contentDescription = "Focused Cards Mode",
                            tint = if (readViewMode == "classic") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(DesignTokens.Space8))
                        Text(
                            text = "Single Cards",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (readViewMode == "classic") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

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
                            modifier = Modifier.padding(DesignTokens.Space24)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LibraryBooks,
                                contentDescription = "Go to Library",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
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
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 320.dp)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = onNavigateToLibrary,
                                modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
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
                        modifier = Modifier.padding(DesignTokens.Space24)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Book,
                            contentDescription = "Empty Story Reader",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = activeStory?.title ?: "Empty Story",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "This story has no sentences imported yet. Type/paste aligned paragraphs, or load a text file directly mapping original to translations.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 320.dp)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { showImportDialog = true },
                                modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Import Alignments")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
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
                            modifier = Modifier.centerFocusEffect(index, listState),
                            fontSizeScale = fontSizeScale,
                            alwaysShowTranslation = false,
                            translationLanguage = activeStory?.translationLanguage.orEmpty(),
                            originalLanguage = activeStory?.language.orEmpty(),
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
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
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
        Dialog(onDismissRequest = { showImportDialog = false }) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .widthIn(max = 450.dp)
                    .heightIn(max = 560.dp)
            ) {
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
                        text = "Import to: ${activeStory?.title}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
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
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(DesignTokens.Space12)
                    ) {
                        Text(
                            text = "Original sentence | Translation\nЯ живу в Москве. | I live in Moscow.",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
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
                        shape = MaterialTheme.shapes.medium,
                        textStyle = MaterialTheme.typography.bodyMedium
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Text File Attachment Selector Panel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = DesignTokens.MinTouchTarget)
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

                    Spacer(modifier = Modifier.height(12.dp))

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
                        Spacer(modifier = Modifier.width(DesignTokens.Space8))
                        Column {
                            Text(
                                text = "Append to current story",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Add to existing lines instead of overwriting",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor),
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
                            modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
                        ) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.importText(textInput, append = appendInsteadOfReplace)
                                showImportDialog = false
                            },
                            modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
                        ) {
                            Text("Import")
                        }
                    }
                }
            }
        }
    }

    // Delete All Confirmation Dialog
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Current Story?") },
            text = { Text("Are you sure you want to permanently clear all sentences for '${activeStory?.title}'? Saved starred reviews inside this story will be deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearActiveStorySentences()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearDialog = false },
                    modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
                ) {
                    Text("Cancel")
                }
            }
        )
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
