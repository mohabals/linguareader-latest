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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SentenceCard
import com.example.util.LanguageUtils
import androidx.compose.ui.draw.shadow
import com.example.ui.theme.DsElevation
import com.example.ui.theme.DsShapes
import com.example.ui.theme.DsSizes
import com.example.ui.theme.DsSpacing
import com.example.ui.theme.DsType
import com.example.ui.theme.rememberDsPalette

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
    val ds = rememberDsPalette()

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

    // Opaque only (DS): the card is ds.surfaceElevated in both states;
    // expanded is distinguished by the accent border below.
    val containerColor = ds.surfaceElevated

    val borderStroke = if (isExpanded) {
        BorderStroke(DsShapes.BorderWidth, ds.accent)
    } else {
        BorderStroke(DsShapes.BorderWidth, ds.border)
    }

    Card(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            isExpanded = !isExpanded
        },
        // DS PR 7: shared subtle elevation (4dp, black 14%) on the old
        // word-chip card. Layout, chips, splitting and behaviour unchanged;
        // the Card's own elevation stays at the default (0). Border stays 1dp.
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = DsElevation.Subtle,
                clip = false,
                shape = RoundedCornerShape(DsShapes.CardSmall),
                ambientColor = DsElevation.SubtleShadow,
                spotColor = DsElevation.SubtleShadow
            )
            .testTag("sentence_card_$index")
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(DsShapes.CardSmall),
        border = borderStroke
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = DsSpacing.Medium, vertical = DsSpacing.Medium)
                .fillMaxWidth()
        ) {
            // Top Header: Card index, stopped-here badge, quick star & expand chevron
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = DsSpacing.Small),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    Text(
                        text = "CARD #${index + 1}",
                        style = DsType.Caption.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = DsType.Caption.fontSize,
                            letterSpacing = 1.2.sp,
                            color = ds.accent
                        )
                    )

                    if (isStoppedHere) {
                        Surface(
                            color = ds.surfaceElevated,
                            shape = RoundedCornerShape(DsShapes.ButtonSmall)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = DsSpacing.Small, vertical = DsSpacing.XSmall)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Stopped Here",
                                    tint = ds.success,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Last stopped here",
                                    style = DsType.Caption.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = ds.success,
                                        fontSize = DsType.Caption.fontSize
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
                                .size(DsSizes.MinTouchTarget)
                                .scale(scaleFactor)
                                .testTag("save_sentence_button_$index")
                        ) {
                            Icon(
                                imageVector = if (sentence.isSaved) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (sentence.isSaved) "Remove from saved" else "Save sentence",
                                tint = if (sentence.isSaved) {
                                    ds.accent
                                } else {
                                    ds.secondary
                                },
                                modifier = Modifier.size(DsSizes.IconSmall)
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
                        modifier = Modifier.size(DsSizes.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse translation" else "Expand translation",
                            tint = ds.secondary,
                            modifier = Modifier.size(DsSizes.IconSmall)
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
                        horizontalArrangement = Arrangement.spacedBy(DsSpacing.XSmall),
                        verticalArrangement = Arrangement.spacedBy(DsSpacing.XSmall),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        words.forEach { word ->
                            val cleanWord = word.replace("[.,!?;:|()\"“”؟،]".toRegex(), "").trim()
                            val chipTarget = cleanWord.ifEmpty { word }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(DsShapes.ButtonSmall))
                                    // Grey pill on the white card (ds.surface); the
                                    // expanded state is carried by the accent text,
                                    // not by a tinted background (opaque only).
                                    .background(ds.surface)
                                    .clickable(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onWordSelected(chipTarget)
                                        },
                                        role = Role.Button
                                    )
                                    .padding(horizontal = DsSpacing.Small, vertical = DsSpacing.XSmall)
                            ) {
                                Text(
                                    text = word,
                                    style = DsType.Headline.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = (16 * fontSizeScale).sp,
                                        lineHeight = (22 * fontSizeScale).sp,
                                        textDirection = if (isRtlOriginal) TextDirection.Rtl else TextDirection.Ltr
                                    ),
                                    color = if (isExpanded) ds.accent else ds.primary
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = sentence.originalText,
                        style = DsType.Title2.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (16 * fontSizeScale).sp,
                            lineHeight = (24 * fontSizeScale).sp,
                            textAlign = if (isRtlOriginal) TextAlign.End else TextAlign.Start,
                            textDirection = if (isRtlOriginal) TextDirection.Rtl else TextDirection.Ltr
                        ),
                        color = if (isExpanded) ds.accent else ds.primary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Optional inline translation if explicitly enabled by caller
            if (alwaysShowTranslation && !isExpanded) {
                Spacer(modifier = Modifier.height(DsSpacing.Small))
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isRtlTranslated) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = sentence.translatedText,
                        style = DsType.BodySmall.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = (15 * fontSizeScale).sp,
                            lineHeight = (22 * fontSizeScale).sp,
                            textAlign = if (isRtlTranslated) TextAlign.End else TextAlign.Start,
                            textDirection = if (isRtlTranslated) TextDirection.Rtl else TextDirection.Ltr
                        ),
                        color = ds.secondary,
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
                    Spacer(modifier = Modifier.height(DsSpacing.Small))

                    HorizontalDivider(
                        color = ds.border,
                        thickness = 1.dp
                    )

                    Spacer(modifier = Modifier.height(DsSpacing.Small))

                    Text(
                        text = translationHeader,
                        style = DsType.Caption.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = DsType.Caption.fontSize,
                            letterSpacing = 1.sp,
                            textAlign = if (isRtlTranslated) TextAlign.End else TextAlign.Start
                        ),
                        color = ds.accent,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(DsSpacing.Small))

                    if (sentence.translatedText.isNotBlank()) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (isRtlTranslated) LayoutDirection.Rtl else LayoutDirection.Ltr
                        ) {
                            Text(
                                text = sentence.translatedText,
                                style = DsType.BodySmall.copy(
                                    fontWeight = FontWeight.Normal,
                                    fontSize = (DsType.BodySmall.fontSize.value * fontSizeScale).sp,
                                    lineHeight = (DsType.BodySmall.lineHeight.value * fontSizeScale).sp,
                                    textAlign = if (isRtlTranslated) TextAlign.End else TextAlign.Start,
                                    textDirection = if (isRtlTranslated) TextDirection.Rtl else TextDirection.Ltr
                                ),
                                color = ds.secondary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else if (isTranslationLoading) {
                        Text(
                            text = "Translating...",
                            style = DsType.Footnote,
                            color = ds.secondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (translationUnavailable || sentence.translatedText.isBlank()) {
                        Text(
                            text = "translation unavailable",
                            style = DsType.Footnote,
                            color = ds.secondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(DsSpacing.Small))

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
                                    tint = ds.accent,
                                    modifier = Modifier.size(DsSizes.IconSmall)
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
                                    tint = ds.accent,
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
                                    tint = ds.accent,
                                    modifier = Modifier.size(DsSizes.IconSmall)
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
                                    tint = if (isStoppedHere) ds.success else ds.secondary,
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
                                tint = ds.secondary,
                                modifier = Modifier.size(DsSizes.IconSmall)
                            )
                        }
                    }
                }
            }
        }
    }
}


