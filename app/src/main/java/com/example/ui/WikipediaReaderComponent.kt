package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.text.HtmlCompat
import coil.compose.AsyncImage
import com.example.model.WikiElement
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
    val textSizeMultiplier by viewModel.wikiReaderTextSizeMultiplier.collectAsState()
    val layoutMode by viewModel.wikiReaderLayoutMode.collectAsState()
    val isWikiLoading by viewModel.isWikiLoading.collectAsState()
    val wikiMsg by viewModel.wikiMessage.collectAsState()
    
    val listState = rememberLazyListState()
    val context = LocalContext.current
    var isConfigOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Original: ${article.lang.uppercase()} • Target: ${article.targetLang.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("wiki_reader_close")) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Close Reader")
                    }
                },
                actions = {
                    // Caching Indicator status
                    val isOffline = wikiMsg?.contains("offline", ignoreCase = true) == true
                    val isCompleted = progress >= 0.98f
                    
                    if (isOffline) {
                        IconButton(onClick = { }) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = "Offline Cache Copy",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    } else if (isCompleted) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = "Cached",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cached Copy", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        // Translation progress ticker
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(24.dp).padding(end = 8.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.5.dp
                        )
                    }

                    // Reader Settings Button
                    IconButton(onClick = { isConfigOpen = !isConfigOpen }) {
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
                
                // Real-time animation configuration card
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
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Reader Display Customization",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Text resizing multiplier Row slider
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.TextFields, contentDescription = null, sizeMultiplier = 0.8f)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Font Size: ${(textSizeMultiplier * 100).toInt()}%",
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
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Layout mode selections
                            Text("Bilingual Display Alignment Mode", style = MaterialTheme.typography.labelSmall)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "bilingual" to "Bilingual Aligned",
                                    "original" to "Source Only",
                                    "translation" to "Translated Only"
                                ).forEach { (mode, label) ->
                                    val active = layoutMode == mode
                                    ElevatedFilterChip(
                                        selected = active,
                                        onClick = { viewModel.wikiReaderLayoutMode.value = mode },
                                        label = { Text(label, style = MaterialTheme.typography.bodySmall) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (isWikiLoading && article.elements.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(wikiMsg ?: "Loading content...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        contentPadding = PaddingValues(bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Spacer(modifier = Modifier.height(12.dp))
                            // Progressive translate loading ticker bar
                            if (progress < 0.98f) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "Applying live AI translations progressively (${(progress * 100).toInt()}%)...",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        items(article.elements, key = { it.id }) { element ->
                            WikiElementRow(
                                element = element,
                                sourceLang = article.lang,
                                targetLang = article.targetLang,
                                mult = textSizeMultiplier,
                                mode = layoutMode,
                                onLinkClick = { pageTitle ->
                                    // Clicking inline link re-requests page fetching inside our current model!
                                    viewModel.selectAndTranslateWikipediaArticle(
                                        lang = article.lang,
                                        targetLang = article.targetLang,
                                        title = pageTitle
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun isRtlTextOrLang(text: String, langCode: String = ""): Boolean {
    val iso = if (langCode.isNotBlank()) LanguageUtils.toIsoCode(langCode) else ""
    return iso == "ar" || iso == "he" || text.any { it in '\u0600'..'\u06FF' || it in '\u0590'..'\u05FF' }
}

@Composable
fun WikiElementRow(
    element: WikiElement,
    sourceLang: String,
    targetLang: String,
    mult: Float,
    mode: String,
    onLinkClick: (String) -> Unit
) {
    val highlightStyle = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f))
        .padding(8.dp)

    val isOriginalRtl = remember(element.originalText, sourceLang) {
        isRtlTextOrLang(element.originalText, sourceLang)
    }
    val isTranslatedRtl = remember(element.translatedText, targetLang) {
        isRtlTextOrLang(element.translatedText, targetLang)
    }

    when (element.type) {
        WikiElementType.HEADING -> {
            val hType = element.metaValue.lowercase()
            val style = when (hType) {
                "h2", "h1" -> MaterialTheme.typography.titleLarge.copy(
                    fontSize = (22 * mult).sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                "h3" -> MaterialTheme.typography.titleMedium.copy(
                    fontSize = (18 * mult).sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                else -> MaterialTheme.typography.titleSmall.copy(
                    fontSize = (16 * mult).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            
            Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                if (mode == "bilingual" && element.translatedText.isNotEmpty()) {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (isOriginalRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            text = element.originalText,
                            style = style.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                textAlign = if (isOriginalRtl) TextAlign.Right else TextAlign.Start,
                                textDirection = if (isOriginalRtl) TextDirection.Rtl else TextDirection.Content
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (isTranslatedRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            text = element.translatedText,
                            style = style.copy(
                                textAlign = if (isTranslatedRtl) TextAlign.Right else TextAlign.Start,
                                textDirection = if (isTranslatedRtl) TextDirection.Rtl else TextDirection.Content
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else if (mode == "translation" && element.translatedText.isNotEmpty()) {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (isTranslatedRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            text = element.translatedText,
                            style = style.copy(
                                textAlign = if (isTranslatedRtl) TextAlign.Right else TextAlign.Start,
                                textDirection = if (isTranslatedRtl) TextDirection.Rtl else TextDirection.Content
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (isOriginalRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            text = element.originalText,
                            style = style.copy(
                                textAlign = if (isOriginalRtl) TextAlign.Right else TextAlign.Start,
                                textDirection = if (isOriginalRtl) TextDirection.Rtl else TextDirection.Content
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 6.dp),
                    thickness = 1.dp
                )
            }
        }

        WikiElementType.PARAGRAPH -> {
            WikiParagraphView(
                element = element,
                isOriginalRtl = isOriginalRtl,
                isTranslatedRtl = isTranslatedRtl,
                mult = mult,
                mode = mode,
                onLinkClick = onLinkClick,
                modifier = highlightStyle
            )
        }

        WikiElementType.LIST_ITEM -> {
            val useRtlListRow = when (mode) {
                "translation" -> if (element.translatedText.isNotEmpty()) isTranslatedRtl else isOriginalRtl
                else -> isOriginalRtl
            }
            CompositionLocalProvider(
                LocalLayoutDirection provides if (useRtlListRow) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(start = 12.dp)) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = (16 * mult).sp),
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        WikiParagraphView(
                            element = element,
                            isOriginalRtl = isOriginalRtl,
                            isTranslatedRtl = isTranslatedRtl,
                            mult = mult,
                            mode = mode,
                            onLinkClick = onLinkClick,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        WikiElementType.TABLE_GRID -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp))
                    .border(
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(12.dp)
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "FactSheet / Parameter Matrix",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    val tableText = if (mode == "bilingual" || mode == "translation") {
                        element.translatedText.ifEmpty { element.originalText }
                    } else {
                        element.originalText
                    }
                    val tableRtl = if (mode == "bilingual" || mode == "translation") {
                        if (element.translatedText.isNotEmpty()) isTranslatedRtl else isOriginalRtl
                    } else {
                        isOriginalRtl
                    }
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (tableRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            text = tableText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = (12 * mult).sp,
                            style = LocalTextStyle.current.copy(
                                textAlign = if (tableRtl) TextAlign.Right else TextAlign.Start,
                                textDirection = if (tableRtl) TextDirection.Rtl else TextDirection.Content
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        WikiElementType.IMAGE_CAPTION -> {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    AsyncImage(
                        model = element.metaValue,
                        contentDescription = "Wikipedia Article Media",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    )
                    
                    if (element.originalText.isNotEmpty()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            // Dual translation for image captions
                            if (mode == "bilingual" && element.translatedText.isNotEmpty()) {
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides if (isOriginalRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                ) {
                                    Text(
                                        text = element.originalText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            textAlign = if (isOriginalRtl) TextAlign.Right else TextAlign.Start,
                                            textDirection = if (isOriginalRtl) TextDirection.Rtl else TextDirection.Content
                                        ),
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides if (isTranslatedRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                ) {
                                    Text(
                                        text = element.translatedText,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            textAlign = if (isTranslatedRtl) TextAlign.Right else TextAlign.Start,
                                            textDirection = if (isTranslatedRtl) TextDirection.Rtl else TextDirection.Content
                                        ),
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            } else if (mode == "translation" && element.translatedText.isNotEmpty()) {
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides if (isTranslatedRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                ) {
                                    Text(
                                        text = element.translatedText,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            textAlign = if (isTranslatedRtl) TextAlign.Right else TextAlign.Start,
                                            textDirection = if (isTranslatedRtl) TextDirection.Rtl else TextDirection.Content
                                        ),
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            } else {
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides if (isOriginalRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                ) {
                                    Text(
                                        text = element.originalText,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            textAlign = if (isOriginalRtl) TextAlign.Right else TextAlign.Start,
                                            textDirection = if (isOriginalRtl) TextDirection.Rtl else TextDirection.Content
                                        ),
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        else -> {}
    }
}

@Composable
fun WikiParagraphView(
    element: WikiElement,
    isOriginalRtl: Boolean,
    isTranslatedRtl: Boolean,
    mult: Float,
    mode: String,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sizeSp = (15.5 * mult).sp
    val originalTextAnnotated = remember(element.originalText) {
        parseHtmlWithLinks(element.originalText)
    }
    val translatedTextAnnotated = remember(element.translatedText) {
        parseHtmlWithLinks(element.translatedText)
    }

    Column(modifier = modifier) {
        if (mode == "bilingual" && element.translatedText.isNotEmpty()) {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isOriginalRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                ClickableText(
                    text = originalTextAnnotated,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = sizeSp,
                        lineHeight = (22 * mult).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        textAlign = if (isOriginalRtl) TextAlign.Right else TextAlign.Start,
                        textDirection = if (isOriginalRtl) TextDirection.Rtl else TextDirection.Content
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { offset ->
                        originalTextAnnotated.getStringAnnotations("LINK", offset, offset)
                            .firstOrNull()?.let { annotation ->
                                onLinkClick(annotation.item)
                            }
                    }
                )
            }
            
            Spacer(modifier = Modifier.height(4.dp))
            
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isTranslatedRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                ClickableText(
                    text = translatedTextAnnotated,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = sizeSp,
                        lineHeight = (22 * mult).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = if (isTranslatedRtl) TextAlign.Right else TextAlign.Start,
                        textDirection = if (isTranslatedRtl) TextDirection.Rtl else TextDirection.Content
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { offset ->
                        translatedTextAnnotated.getStringAnnotations("LINK", offset, offset)
                            .firstOrNull()?.let { annotation ->
                                onLinkClick(annotation.item)
                            }
                    }
                )
            }
        } else if (mode == "translation" && element.translatedText.isNotEmpty()) {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isTranslatedRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                ClickableText(
                    text = translatedTextAnnotated,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = sizeSp,
                        lineHeight = (22 * mult).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = if (isTranslatedRtl) TextAlign.Right else TextAlign.Start,
                        textDirection = if (isTranslatedRtl) TextDirection.Rtl else TextDirection.Content
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { offset ->
                        translatedTextAnnotated.getStringAnnotations("LINK", offset, offset)
                            .firstOrNull()?.let { annotation ->
                                onLinkClick(annotation.item)
                            }
                    }
                )
            }
        } else {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isOriginalRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                ClickableText(
                    text = originalTextAnnotated,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = sizeSp,
                        lineHeight = (22 * mult).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = if (isOriginalRtl) TextAlign.Right else TextAlign.Start,
                        textDirection = if (isOriginalRtl) TextDirection.Rtl else TextDirection.Content
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { offset ->
                        originalTextAnnotated.getStringAnnotations("LINK", offset, offset)
                            .firstOrNull()?.let { annotation ->
                                onLinkClick(annotation.item)
                            }
                    }
                )
            }
        }
    }
}

// Intercepts HTML links and translates them into styled clickable tokens
private fun parseHtmlWithLinks(htmlStr: String): androidx.compose.ui.text.AnnotatedString {
    val cleanHtml = htmlStr.replace(Regex("<a[^>]*href=\"/wiki/([^\\\"]+)\"[^>]*>([^<]+)</a>")) { matchResult ->
        val pageTitle = matchResult.groups[1]?.value?.replace("_", " ") ?: ""
        val linkText = matchResult.groups[2]?.value ?: pageTitle
        // Embed a custom tag indicating custom link token
        "<link_tag title=\"$pageTitle\">$linkText</link_tag>"
    }
    
    val spanned = HtmlCompat.fromHtml(cleanHtml, HtmlCompat.FROM_HTML_MODE_LEGACY)
    val out = buildAnnotatedString {
        val spStr = spanned.toString()
        append(spStr)
        
        // Loop standard HTML formatting elements
        // Also look for customized tags
        var index = 0
        while (index < cleanHtml.length) {
            val linkStart = cleanHtml.indexOf("<link_tag title=\"", index)
            if (linkStart == -1) break
            
            val valueStart = linkStart + "<link_tag title=\"".length
            val valueEnd = cleanHtml.indexOf("\">", valueStart)
            if (valueEnd == -1) break
            
            val title = cleanHtml.substring(valueStart, valueEnd)
            val contentStart = valueEnd + "\">".length
            val contentEnd = cleanHtml.indexOf("</link_tag>", contentStart)
            if (contentEnd == -1) break
            
            val linkText = cleanHtml.substring(contentStart, contentEnd)
            
            // Find corresponding indices in plain text spanned
            val pTextStart = spStr.indexOf(linkText)
            if (pTextStart != -1) {
                addStyle(
                    style = SpanStyle(
                        color = Color(0xFF0056C6),
                        fontWeight = FontWeight.Bold,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                    ),
                    start = pTextStart,
                    end = pTextStart + linkText.length
                )
                addStringAnnotation(
                    tag = "LINK",
                    annotation = title,
                    start = pTextStart,
                    end = pTextStart + linkText.length
                )
            }
            index = contentEnd + "</link_tag>".length
        }
    }
    return out
}

@Composable
fun Icon(imageVector: androidx.compose.ui.graphics.vector.ImageVector, contentDescription: String?, sizeMultiplier: Float) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = Modifier.size((24 * sizeMultiplier).dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
