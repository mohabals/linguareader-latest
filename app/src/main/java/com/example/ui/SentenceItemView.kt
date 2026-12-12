package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SentenceCard
import com.example.util.LanguageUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentenceItemView(
    sentence: SentenceCard,
    index: Int,
    isStoppedHere: Boolean,
    onMarkStopped: () -> Unit,
    onToggleSaved: () -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    fontSizeScale: Float = 1.0f,
    alwaysShowTranslation: Boolean = false,
    translationLanguage: String = "",
    originalLanguage: String = "",
    onWordSelected: ((String) -> Unit)? = null,
    onAnalyze: (() -> Unit)? = null,
    onRevealTranslation: () -> Unit = {},
    onSpeak: ((String) -> Unit)? = null,
    showMarkStoppedButton: Boolean = true,
    showBookmarkStar: Boolean = true,
    showExternalTranslateButton: Boolean = true,
    translationUnavailable: Boolean = false,
    isTranslationLoading: Boolean = false,
    selectedWord: String? = null,
    // Reader cards read as filled surfaces with depth instead of boxes drawn
    // with a stroke: no border, a container tone that lifts with focus, and the
    // caller supplies the shadow. Every other screen keeps the stroked card.
    flatCard: Boolean = false,
    focusFraction: Float = 0f
) {
    var isExpanded by remember(sentence.id) { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val currentOnReveal = rememberUpdatedState(onRevealTranslation)
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            currentOnReveal.value()
        }
    }

    val isRtlOriginal = remember(originalLanguage) {
        LanguageUtils.isRtlLanguage(originalLanguage)
    }
    val isRtlTranslated = remember(translationLanguage) {
        LanguageUtils.isRtlLanguage(translationLanguage)
    }
    val translationHeader = remember(translationLanguage) {
        val trimmed = translationLanguage.trim()
        if (trimmed.isNotEmpty()) "${trimmed.uppercase()} TRANSLATION" else "TRANSLATION"
    }

    // Quick scale for the save star (Polish PR C): a fast 150ms pop when
    // toggling, with the haptic already fired in the star's onClick.
    val scaleFactor by animateFloatAsState(
        targetValue = if (sentence.isSaved) 1.2f else 1.0f,
        animationSpec = tween(
            durationMillis = 150,
            easing = FastOutSlowInEasing
        ),
        label = "star_scale"
    )

    // Opaque only: the card is surface in both states; expanded is
    // distinguished by the accent border below, except on the flat reader cards
    // where there is no stroke at all and the tone carries the difference.
    val containerColor = when {
        // DUA-READER's reading card: a translucent surface-variant wash, and a
        // tinted primary wash on the card the reader stopped at. No stroke.
        flatCard && isStoppedHere -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
        flatCard -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.surface
    }

    val borderStroke: BorderStroke? = when {
        flatCard -> null
        isExpanded -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Card(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            isExpanded = !isExpanded
        },
        // Stock M3 Card: default elevation. Layout, chips, splitting and
        // behaviour unchanged; border stays 1dp.
        modifier = modifier
            .fillMaxWidth()
            .testTag("sentence_card_$index")
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(16.dp),
        border = borderStroke,
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (flatCard && isStoppedHere) 2.dp else 0.dp
        )
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .fillMaxWidth()
        ) {
            // Top Header: Card index, stopped-here badge, quick star & expand chevron
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (flatCard) {
                        // DUA-READER labels the card "SENTENCE n" in a filled
                        // pill, primary when it is the card the reader stopped at.
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isStoppedHere) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
                            }
                        ) {
                            Text(
                                text = "SENTENCE ${index + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (isStoppedHere) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    } else {
                    Text(
                        text = "CARD #${index + 1}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = MaterialTheme.typography.labelMedium.fontSize,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )

                    if (isStoppedHere) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Stopped Here",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Last stopped here",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = MaterialTheme.typography.labelMedium.fontSize
                                    )
                                )
                            }
                        }
                    }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (flatCard) {
                        // DUA-READER keeps two small state pills on the right of
                        // the label row instead of icons: SAVED and ACTIVE.
                        if (sentence.isSaved) {
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFFFF8E1)) {
                                Text(
                                    text = "SAVED",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFFB300),
                                        fontSize = 9.sp
                                    )
                                )
                            }
                        }
                        if (isStoppedHere) {
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE8F5E9)) {
                                Text(
                                    text = "ACTIVE",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF4CAF50),
                                        fontSize = 9.sp
                                    )
                                )
                            }
                        }
                    }
                    if (showBookmarkStar && !flatCard) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleSaved()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .scale(scaleFactor)
                                .testTag("save_sentence_button_$index")
                        ) {
                            Icon(
                                imageVector = if (sentence.isSaved) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (sentence.isSaved) "Remove from saved" else "Save sentence",
                                tint = if (sentence.isSaved) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Expand chevron is a 48dp button (same as the star); it
                    // toggles the translation, exactly like tapping the card.
                    if (!flatCard) IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse translation" else "Expand translation",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Original Text (Language being learned - only text visible when collapsed)
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isRtlOriginal) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                if (onWordSelected != null && !flatCard) {
                    val words = remember(sentence.originalText) {
                        sentence.originalText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        words.forEach { word ->
                            val cleanWord = word.replace("[.,!?;:|()\"“”؟،]".toRegex(), "").trim()
                            val chipTarget = cleanWord.ifEmpty { word }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    // Grey pill on the card (surfaceContainerLow); the
                                    // expanded state is carried by the accent text,
                                    // not by a tinted background (opaque only).
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .clickable(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onWordSelected(chipTarget)
                                        },
                                        role = Role.Button
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = word,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = (16 * fontSizeScale).sp,
                                        lineHeight = ((if (flatCard) 20f else 22f) * fontSizeScale).sp,
                                        textDirection = if (isRtlOriginal) TextDirection.Rtl else TextDirection.Ltr
                                    ),
                                    color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                } else {
                    // DUA-READER's card is one sentence, centred, with no word
                    // pills. A tap still has to reach the word sheet, so the
                    // tapped character is resolved to the word around it.
                    var textLayout by remember(sentence.originalText) {
                        mutableStateOf<TextLayoutResult?>(null)
                    }
                    val wordTap = if (onWordSelected != null && flatCard) {
                        Modifier.pointerInput(sentence.originalText) {
                            detectTapGestures { position ->
                                val layout = textLayout ?: return@detectTapGestures
                                val word = wordAtOffset(
                                    sentence.originalText,
                                    layout.getOffsetForPosition(position)
                                )
                                if (word.isNotEmpty()) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onWordSelected?.invoke(word)
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                    Text(
                        text = sentence.originalText,
                        onTextLayout = { textLayout = it },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = ((if (flatCard) 20f else 16f) * fontSizeScale).sp,
                            lineHeight = ((if (flatCard) 28f else 24f) * fontSizeScale).sp,
                            textAlign = when {
                                flatCard -> TextAlign.Center
                                isRtlOriginal -> TextAlign.End
                                else -> TextAlign.Start
                            },
                            textDirection = if (isRtlOriginal) TextDirection.Rtl else TextDirection.Ltr
                        ),
                        color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(wordTap)
                    )
                }
            }

            // Optional inline translation if explicitly enabled by caller
            if ((alwaysShowTranslation || flatCard) && !isExpanded) {
                Spacer(modifier = Modifier.height(if (flatCard) 10.dp else 8.dp))
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isRtlTranslated) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = sentence.translatedText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = (15 * fontSizeScale).sp,
                            lineHeight = (22 * fontSizeScale).sp,
                            textAlign = if (isRtlTranslated) TextAlign.End else TextAlign.Start,
                            textDirection = if (isRtlTranslated) TextDirection.Rtl else TextDirection.Ltr
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Animated Translation Reveal inside the same card
            // Fade + slight slide (Polish PR D): 180ms.
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(animationSpec = tween(180)) + slideInVertically(animationSpec = tween(180)) { it / 4 },
                exit = fadeOut(animationSpec = tween(180)) + slideOutVertically(animationSpec = tween(180)) { it / 4 }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 1.dp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = translationHeader,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = MaterialTheme.typography.labelMedium.fontSize,
                            letterSpacing = 1.sp,
                            textAlign = if (isRtlTranslated) TextAlign.End else TextAlign.Start
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (sentence.translatedText.isNotBlank()) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (isRtlTranslated) LayoutDirection.Rtl else LayoutDirection.Ltr
                        ) {
                            Text(
                                text = sentence.translatedText,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Normal,
                                    fontSize = (MaterialTheme.typography.bodyLarge.fontSize.value * fontSizeScale).sp,
                                    lineHeight = (MaterialTheme.typography.bodyLarge.lineHeight.value * fontSizeScale).sp,
                                    textAlign = if (isRtlTranslated) TextAlign.End else TextAlign.Start,
                                    textDirection = if (isRtlTranslated) TextDirection.Rtl else TextDirection.Ltr
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else if (isTranslationLoading) {
                        Text(
                            text = "Translating...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (translationUnavailable || sentence.translatedText.isBlank()) {
                        Text(
                            text = "translation unavailable",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Card action controls (Gemini AI, TTS, Google Translate, Stopped Here, Copy)
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (onAnalyze != null) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onAnalyze()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "Analyze Sentence with Gemini AI",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (onSpeak != null) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSpeak(sentence.originalText)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = "Play Pronunciation Audio",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        if (showExternalTranslateButton) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    try {
                                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_TEXT, sentence.originalText)
                                            `package` = "com.google.android.apps.translate"
                                        }
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        val encodedText = java.net.URLEncoder.encode(sentence.originalText, "UTF-8")
                                        val webIntent = android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("https://translate.google.com/?sl=auto&tl=en&text=$encodedText&op=translate")
                                        )
                                        context.startActivity(webIntent)
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = "Google Translate",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (showMarkStoppedButton) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onMarkStopped()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isStoppedHere) Icons.Default.CheckCircle else Icons.Default.Check,
                                    contentDescription = if (isStoppedHere) "This is the stopping point" else "Mark as stopped here",
                                    tint = if (isStoppedHere) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val textToCopy = if (sentence.translatedText.isNotBlank()) {
                                    "${sentence.originalText}\n${sentence.translatedText}"
                                } else {
                                    sentence.originalText
                                }
                                clipboardManager.setText(AnnotatedString(textToCopy))
                                onCopy("Copied sentence to clipboard!")
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy sentence",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The word around [offset] in [text], or an empty string when the offset lands
 * on whitespace. Edge punctuation is dropped, so the word sheet is asked for
 * the word and not for the comma after it.
 */
private fun wordAtOffset(text: String, offset: Int): String {
    if (text.isEmpty()) return ""
    val index = offset.coerceIn(0, text.length - 1)
    if (text[index].isWhitespace()) return ""
    var start = index
    while (start > 0 && !text[start - 1].isWhitespace()) start--
    var end = index
    while (end < text.length - 1 && !text[end + 1].isWhitespace()) end++
    return text.substring(start, end + 1)
        .trim { it.isWhitespace() || it in ".,!?;:|\"\u201C\u201D\u061F\u060C()[]{}" }
}
