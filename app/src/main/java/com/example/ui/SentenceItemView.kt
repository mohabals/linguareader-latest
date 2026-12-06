package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SentenceCard
import com.example.ui.lab.LabSpacing
import com.example.ui.lab.LabSpring
import com.example.ui.lab.LabType
import com.example.ui.lab.labColors
import com.example.ui.lab.LabRadius
import com.example.ui.lab.labTouchTarget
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
    selectedWord: String? = null
) {
    var isExpanded by remember(sentence.id) { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val colors = labColors()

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

    // Quick scale for the save star: a snappy lab spring pop when toggling,
    // with the haptic already fired in the star's onClick.
    val scaleFactor by animateFloatAsState(
        targetValue = if (sentence.isSaved) 1.2f else 1.0f,
        animationSpec = LabSpring.snappy<Float>(),
        label = "star_scale"
    )

    // Opaque only: the card is the lab card surface in both states;
    // expanded is distinguished by the systemBlue border below.
    val containerColor = colors.card

    // De-emphasis: hierarchy comes from the page background versus card
    // contrast, not from outlines. The unselected card has no border; only
    // the expanded (selected) card shows the blue selection border.
    val borderStroke = if (isExpanded) {
        BorderStroke(1.dp, colors.systemBlue)
    } else {
        null
    }

    Card(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            isExpanded = !isExpanded
        },
        // Stock M3 Card: default elevation. Layout, chips, splitting and
        // behaviour unchanged; no decorative border on the unselected card.
        modifier = modifier
            .fillMaxWidth()
            .testTag("sentence_card_$index")
            .animateContentSize(
                animationSpec = LabSpring.content<IntSize>()
            ),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(LabRadius.s16),
        border = borderStroke
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s16)
                .fillMaxWidth()
        ) {
            // Top Header: Card index, stopped-here badge, quick star & expand chevron
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = LabSpacing.s8),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                ) {
                    Text(
                        text = "CARD #${index + 1}",
                        style = LabType.caption1.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = colors.systemBlue
                        )
                    )

                    if (isStoppedHere) {
                        Surface(
                            color = colors.fill,
                            shape = RoundedCornerShape(LabRadius.s12)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = LabSpacing.s8, vertical = LabSpacing.s4)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Stopped Here",
                                    tint = colors.systemBlue,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(LabSpacing.s4))
                                Text(
                                    text = "Last stopped here",
                                    style = LabType.caption1.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = colors.systemBlue
                                    )
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (showBookmarkStar) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleSaved()
                            },
                            modifier = Modifier
                                .size(48.dp).labTouchTarget()
                                .scale(scaleFactor)
                                .testTag("save_sentence_button_$index")
                        ) {
                            Icon(
                                imageVector = if (sentence.isSaved) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (sentence.isSaved) "Remove from saved" else "Save sentence",
                                tint = if (sentence.isSaved) {
                                    colors.systemBlue
                                } else {
                                    colors.tertiaryLabel
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Expand chevron is a 48dp button (same as the star); it
                    // toggles the translation, exactly like tapping the card.
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier.size(48.dp).labTouchTarget()
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse translation" else "Expand translation",
                            tint = colors.tertiaryLabel,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Original Text (Language being learned - only text visible when collapsed)
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isRtlOriginal) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                if (onWordSelected != null) {
                    val words = remember(sentence.originalText) {
                        sentence.originalText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                        verticalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        words.forEach { word ->
                            val cleanWord = word.replace("[.,!?;:|()\"“”؟،]".toRegex(), "").trim()
                            val chipTarget = cleanWord.ifEmpty { word }
                            // The 48dp hit area is the outer Box; the drawn
                            // pill stays compact inside it. Expanding the hit
                            // area must not enlarge the visual chip, or a
                            // sentence reads as a grid of tiles instead of
                            // flowing text. The 8dp FlowRow gaps stay, and
                            // the touch region may overlap them.
                            Box(
                                modifier = Modifier
                                    .labTouchTarget()
                                    .clickable(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onWordSelected(chipTarget)
                                        },
                                        role = Role.Button
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(LabRadius.s12))
                                        // Grey pill on the card (lab fill); the
                                        // expanded state is carried by the accent text,
                                        // not by a tinted background (opaque only).
                                        .background(colors.fill)
                                        .padding(horizontal = LabSpacing.s8, vertical = LabSpacing.s4)
                                ) {
                                    Text(
                                        text = word,
                                        style = LabType.headline.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = (16 * fontSizeScale).sp,
                                            lineHeight = (22 * fontSizeScale).sp,
                                            textDirection = if (isRtlOriginal) TextDirection.Rtl else TextDirection.Ltr
                                        ),
                                        color = if (isExpanded) colors.systemBlue else colors.label
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = sentence.originalText,
                        style = LabType.headline.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (16 * fontSizeScale).sp,
                            lineHeight = (24 * fontSizeScale).sp,
                            textAlign = if (isRtlOriginal) TextAlign.End else TextAlign.Start,
                            textDirection = if (isRtlOriginal) TextDirection.Rtl else TextDirection.Ltr
                        ),
                        color = if (isExpanded) colors.systemBlue else colors.label,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Optional inline translation if explicitly enabled by caller
            if (alwaysShowTranslation && !isExpanded) {
                Spacer(modifier = Modifier.height(LabSpacing.s8))
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isRtlTranslated) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = sentence.translatedText,
                        style = LabType.subheadline.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = (15 * fontSizeScale).sp,
                            lineHeight = (22 * fontSizeScale).sp,
                            textAlign = if (isRtlTranslated) TextAlign.End else TextAlign.Start,
                            textDirection = if (isRtlTranslated) TextDirection.Rtl else TextDirection.Ltr
                        ),
                        color = colors.secondaryLabel,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Animated Translation Reveal inside the same card
            // Fade + slight slide on a lab spring.
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(animationSpec = LabSpring.content<Float>()) + slideInVertically(animationSpec = LabSpring.content<IntOffset>()) { it / 4 },
                exit = fadeOut(animationSpec = LabSpring.content<Float>()) + slideOutVertically(animationSpec = LabSpring.content<IntOffset>()) { it / 4 }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Spacer(modifier = Modifier.height(LabSpacing.s8))

                    HorizontalDivider(
                        color = colors.separator,
                        thickness = 1.dp
                    )

                    Spacer(modifier = Modifier.height(LabSpacing.s8))

                    Text(
                        text = translationHeader,
                        style = LabType.caption1.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            textAlign = if (isRtlTranslated) TextAlign.End else TextAlign.Start
                        ),
                        color = colors.systemBlue,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(LabSpacing.s8))

                    if (sentence.translatedText.isNotBlank()) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (isRtlTranslated) LayoutDirection.Rtl else LayoutDirection.Ltr
                        ) {
                            Text(
                                text = sentence.translatedText,
                                style = LabType.body.copy(
                                    fontWeight = FontWeight.Normal,
                                    fontSize = (LabType.body.fontSize.value * fontSizeScale).sp,
                                    lineHeight = (LabType.body.lineHeight.value * fontSizeScale).sp,
                                    textAlign = if (isRtlTranslated) TextAlign.End else TextAlign.Start,
                                    textDirection = if (isRtlTranslated) TextDirection.Rtl else TextDirection.Ltr
                                ),
                                color = colors.secondaryLabel,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else if (isTranslationLoading) {
                        Text(
                            text = "Translating...",
                            style = LabType.footnote,
                            color = colors.secondaryLabel,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (translationUnavailable || sentence.translatedText.isBlank()) {
                        Text(
                            text = "translation unavailable",
                            style = LabType.footnote,
                            color = colors.secondaryLabel,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(LabSpacing.s8))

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
                                modifier = Modifier.size(48.dp).labTouchTarget()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "Analyze Sentence with Gemini AI",
                                    tint = colors.systemBlue,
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
                                modifier = Modifier.size(48.dp).labTouchTarget()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = "Play Pronunciation Audio",
                                    tint = colors.systemBlue,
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
                                modifier = Modifier.size(48.dp).labTouchTarget()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = "Google Translate",
                                    tint = colors.systemBlue,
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
                                modifier = Modifier.size(48.dp).labTouchTarget()
                            ) {
                                Icon(
                                    imageVector = if (isStoppedHere) Icons.Default.CheckCircle else Icons.Default.Check,
                                    contentDescription = if (isStoppedHere) "This is the stopping point" else "Mark as stopped here",
                                    tint = if (isStoppedHere) colors.systemBlue else colors.tertiaryLabel,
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
                            modifier = Modifier.size(48.dp).labTouchTarget()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy sentence",
                                tint = colors.tertiaryLabel,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}


