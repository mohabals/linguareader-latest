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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.ReadingTextStyle

// Redesign PR2 — reading card (Claude-reviewed plan, user-approved).
// Collapsed: surfaceContainerLow, 16dp corners, 1dp outlineVariant border,
// 16dp padding, sentence in reading style (20/32) full width, no clamping.
// Action row below the sentence: star (48dp) left, expand chevron (48dp)
// right. The tapped word gets a primaryContainer background while its sheet
// is open. Expanded: animateContentSize, divider, translation in
// bodyLarge/onSurfaceVariant, word chips stay tappable. No fixed heights,
// so 1.3x/2.0x font scales reflow. Content column capped at 640dp on
// tablets (widthIn + the caller's LazyColumn centers it).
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
    isGlassy: Boolean = false,
    onAnalyze: (() -> Unit)? = null,
    onRevealTranslation: () -> Unit = {},
    onSpeak: ((String) -> Unit)? = null,
    showMarkStoppedButton: Boolean = true,
    showBookmarkStar: Boolean = true,
    showExternalTranslateButton: Boolean = true,
    translationUnavailable: Boolean = false,
    isTranslationLoading: Boolean = false,
    selectedWord: String? = null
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

    // Reading style for the sentence: 20/32, scaled by the user's font size.
    val sentenceStyle = ReadingTextStyle.copy(
        fontSize = (DesignTokens.Reading.value * fontSizeScale).sp,
        lineHeight = (DesignTokens.ReadingLineHeight.value * fontSizeScale).sp,
        textDirection = if (isRtlOriginal) TextDirection.Rtl else TextDirection.Ltr
    )

    Card(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            isExpanded = !isExpanded
        },
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = DesignTokens.MaxCardColumnWidth)
            .testTag("sentence_card_$index")
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(DesignTokens.CornerCard),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .padding(DesignTokens.Space16)
                .fillMaxWidth()
        ) {
            // Header: card index + stopped-here badge only. The star and
            // expand chevron live in the action row below the sentence.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = DesignTokens.Space8),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "CARD #${index + 1}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = DesignTokens.LabelFloor,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )

                    if (isStoppedHere) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Stopped Here",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Last stopped here",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontSize = DesignTokens.LabelFloor
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Sentence in reading style, full width, no line clamping.
            // Words are tappable chips (the tap-a-word mechanism); they
            // render as flowing text — transparent background — and only
            // the tapped word carries a primaryContainer background while
            // its sheet is open.
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isRtlOriginal) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                if (onWordSelected != null) {
                    val words = remember(sentence.originalText) {
                        sentence.originalText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space4),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Space4),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        words.forEach { word ->
                            val cleanWord = word.replace("[.,!?;:|()\"“”؟،]".toRegex(), "").trim()
                            val chipTarget = cleanWord.ifEmpty { word }
                            val isSelectedWord = selectedWord != null && chipTarget == selectedWord
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(DesignTokens.CornerChip))
                                    .background(
                                        if (isSelectedWord) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .clickable(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onWordSelected(chipTarget)
                                        },
                                        role = Role.Button
                                    )
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = word,
                                    style = sentenceStyle,
                                    color = if (isSelectedWord) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = sentence.originalText,
                        style = sentenceStyle.copy(
                            textAlign = if (isRtlOriginal) TextAlign.Right else TextAlign.Start
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Action row below the sentence: star (left) + expand chevron
            // (right), both 48dp. Outlined star in onSurfaceVariant; filled
            // tertiary star when saved.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = DesignTokens.Space8),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBookmarkStar) {
                    // Press-scale (Polish PR D): 100ms, graphicsLayer lambda.
                    // Composes with the saved-state scale above it.
                    val starPressSource = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleSaved()
                        },
                        interactionSource = starPressSource,
                        modifier = Modifier
                            .size(48.dp)
                            .scale(scaleFactor)
                            .pressScale(starPressSource)
                            .testTag("save_sentence_button_$index")
                    ) {
                        Icon(
                            imageVector = if (sentence.isSaved) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (sentence.isSaved) "Remove from saved" else "Save sentence",
                            tint = if (sentence.isSaved) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                // Press-scale (Polish PR D): 100ms, graphicsLayer lambda.
                val expandPressSource = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        isExpanded = !isExpanded
                    },
                    interactionSource = expandPressSource,
                    modifier = Modifier
                        .size(48.dp)
                        .pressScale(expandPressSource)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse translation" else "Expand translation",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Optional inline translation if explicitly enabled by caller
            if (alwaysShowTranslation && !isExpanded) {
                Spacer(modifier = Modifier.height(DesignTokens.Space8))
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isRtlTranslated) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = sentence.translatedText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = (15 * fontSizeScale).sp,
                            lineHeight = (22 * fontSizeScale).sp,
                            textAlign = if (isRtlTranslated) TextAlign.Right else TextAlign.Start,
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
                    Spacer(modifier = Modifier.height(DesignTokens.Space12))

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 1.dp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = translationHeader,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = DesignTokens.LabelFloor,
                            letterSpacing = 1.sp,
                            textAlign = if (isRtlTranslated) TextAlign.Right else TextAlign.Start
                        ),
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(DesignTokens.Space8))

                    if (sentence.translatedText.isNotBlank()) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (isRtlTranslated) LayoutDirection.Rtl else LayoutDirection.Ltr
                        ) {
                            Text(
                                text = sentence.translatedText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Normal,
                                    fontSize = (DesignTokens.BodyMedium.value * fontSizeScale).sp,
                                    lineHeight = (DesignTokens.BodyMediumLineHeight.value * fontSizeScale).sp,
                                    textAlign = if (isRtlTranslated) TextAlign.Right else TextAlign.Start,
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

                    Spacer(modifier = Modifier.height(DesignTokens.Space12))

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
                                    tint = if (isStoppedHere) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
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


