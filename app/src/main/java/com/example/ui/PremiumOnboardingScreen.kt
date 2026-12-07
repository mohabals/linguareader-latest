package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.ui.theme.*

// Custom Onboarding Steps Enumeration
enum class OnboardingStep {
    WELCOME,
    USER_NAME,
    TARGET_LANG,
    NATIVE_LANG,
    INTERESTS,
    JOURNEY_PREVIEW,
    GOAL_SELECTION,
    CREATE_ACCOUNT,
    LOADING,
    FINAL_WELCOME
}

data class OnboardingLanguage(
    val code: String,
    val name: String,
    val flag: String,
    val sampleGreeting: String,
    val sampleTranslation: String
)

val ONBOARDING_LANGUAGES = listOf(OnboardingLanguage("ar","Arabic","🇪🇬","مرحبا","Привет"), OnboardingLanguage("en","English","🇺🇸","Hello","Здравствуйте"), OnboardingLanguage("fr","French","🇫🇷","Bonjour","French translate"), OnboardingLanguage("de","German","🇩🇪","Hallo","German translate"), OnboardingLanguage("ru","Russian","🇷🇺","Привет","مرحبا"), OnboardingLanguage("it","Italian","🇮🇹","Ciao","Italian translate"), OnboardingLanguage("es","Spanish","🇪🇸","Hola","Spanish translate"))
val ALL_INTERESTS = listOf("Sports","History","Science","Astronomy","Technology","Nature","Art","Travel","Food","Health","Music","Movies","Space","Animals","Books","Economy","Culture","Cars")

// The design system applies to this screen only, the same per-screen wrapper
// the other converted screens use.
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun PremiumOnboardingScreen(
    viewModel: ReaderViewModel,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    DesignSystemTheme(darkTheme = LocalIsDarkTheme.current) {
        PremiumOnboardingScreenContent(
            viewModel = viewModel,
            onFinished = onFinished,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun PremiumOnboardingScreenContent(
    viewModel: ReaderViewModel,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentStep by remember { mutableStateOf(OnboardingStep.WELCOME) }
    // Captured inputs
    var userName by remember { mutableStateOf("") }
    var nativeLang by remember { mutableStateOf("") }
    var targetLang by remember { mutableStateOf("") }
    var nativeLangChoice by remember { mutableStateOf<OnboardingLanguage?>(null) }
    var targetLangObj by remember { mutableStateOf<OnboardingLanguage?>(null) }
    var dailyGoalMinutes by remember { mutableStateOf(10) }
    var dailyGoalSentences by remember { mutableStateOf(10) }
    var accountCreatedState by remember { mutableStateOf(false) }
    var selectedInterests by remember { mutableStateOf(setOf<String>()) }

    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Base color pallet
    val isDark = LocalIsDarkTheme.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                if (targetState.ordinal > initialState.ordinal) {
                    slideInHorizontally(animationSpec = spring(stiffness = Spring.StiffnessLow)) { it } + fadeIn() with
                            slideOutHorizontally(animationSpec = spring(stiffness = Spring.StiffnessLow)) { -it } + fadeOut()
                } else {
                    slideInHorizontally(animationSpec = spring(stiffness = Spring.StiffnessLow)) { -it } + fadeIn() with
                            slideOutHorizontally(animationSpec = spring(stiffness = Spring.StiffnessLow)) { it } + fadeOut()
                }
            },
            label = "StepNavigation"
        ) { step ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Indicator Row (Except full immersive loader states)
                if (step != OnboardingStep.LOADING && step != OnboardingStep.WELCOME) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OnboardingStep.values().filter { it != OnboardingStep.LOADING }.forEach { s ->
                            val isActive = s == step
                            val isCompleted = s.ordinal < step.ordinal
                                                    val progressColor = if (isActive) {
                                MaterialTheme.colorScheme.primary
                            } else if (isCompleted) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(progressColor)
                            )
                        }
                    }
                    // The design-system titles are taller than the old ones and
                    // were landing about 6dp under the bars.
                    Spacer(modifier = Modifier.height(12.dp))
                } else {
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Core Step Card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    when (step) {
                        OnboardingStep.WELCOME -> {
                            WelcomeStepView(
                                onContinue = { currentStep = OnboardingStep.USER_NAME }
                            )
                        }
                        OnboardingStep.USER_NAME -> {
                            UserNameStepView(
                                name = userName,
                                onNameChanged = { userName = it },
                                onContinue = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    currentStep = OnboardingStep.TARGET_LANG
                                }
                            )
                        }
                        OnboardingStep.TARGET_LANG -> {
                            LanguagePickerStepView(
                                heading = "What do you want to learn?",
                                subtitle = "We'll create stories and lessons for this language.",
                                languages = ONBOARDING_LANGUAGES,
                                selectedLanguage = targetLangObj,
                                onLanguageSelected = {
                                    targetLangObj = it
                                    targetLang = it.name
                                },
                                onContinue = {
                                    currentStep = OnboardingStep.NATIVE_LANG
                                },
                                summaryLabel = "Target Language"
                            )
                        }
                        OnboardingStep.NATIVE_LANG -> {
                            LanguagePickerStepView(
                                heading = "Translate into",
                                subtitle = "This will be used for translations.",
                                languages = ONBOARDING_LANGUAGES.filter { it.code != targetLangObj?.code },
                                selectedLanguage = nativeLangChoice,
                                onLanguageSelected = {
                                    nativeLangChoice = it
                                    nativeLang = it.name
                                },
                                onContinue = {
                                    currentStep = OnboardingStep.INTERESTS
                                },
                                summaryLabel = "Native Language",
                                exposureTarget = targetLangObj
                            )
                        }
                        OnboardingStep.INTERESTS -> {
                            InterestsStepView(
                                selectedInterests = selectedInterests,
                                onToggle = { interest ->
                                    selectedInterests = if (selectedInterests.contains(interest)) {
                                        selectedInterests - interest
                                    } else {
                                        selectedInterests + interest
                                    }
                                },
                                onContinue = { currentStep = OnboardingStep.JOURNEY_PREVIEW },
                                onSkip = { currentStep = OnboardingStep.JOURNEY_PREVIEW }
                            )
                        }
                        OnboardingStep.JOURNEY_PREVIEW -> {
                            JourneyPreviewStepView(
                                userName = userName,
                                targetLang = targetLang,
                                onContinue = { currentStep = OnboardingStep.GOAL_SELECTION }
                            )
                        }
                        OnboardingStep.GOAL_SELECTION -> {
                            GoalSelectionStepView(
                                recommendedValue = 10,
                                selectedValue = dailyGoalSentences,
                                onGoalSelected = {
                                    dailyGoalSentences = it
                                    dailyGoalMinutes = when (it) {
                                        5 -> 5
                                        10 -> 10
                                        20 -> 20
                                        else -> 10
                                    }
                                },
                                onContinue = { currentStep = OnboardingStep.CREATE_ACCOUNT }
                            )
                        }
                        OnboardingStep.CREATE_ACCOUNT -> {
                            CreateAccountStepView(
                                onContinueAuth = {
                                    accountCreatedState = true
                                    currentStep = OnboardingStep.LOADING
                                }
                            )
                        }
                        OnboardingStep.LOADING -> {
                            LoadingStepView(
                                onFinished = {
                                    currentStep = OnboardingStep.FINAL_WELCOME
                                }
                            )
                        }
                        OnboardingStep.FINAL_WELCOME -> {
                            FinalWelcomeStepView(
                                userName = userName,
                                targetLanguage = targetLang,
                                goalSentences = dailyGoalSentences,
                                onStartReading = {
                                    // Save state completely & update user profile records
                                    val difficulty = when (dailyGoalSentences) {
                                        5 -> "Beginner"
                                        10 -> "Intermediate"
                                        20 -> "Advanced"
                                        else -> "Intermediate"
                                    }
                                    viewModel.completeOnboarding(
                                        name = userName,
                                        nativeLang = nativeLang,
                                        targetLang = targetLang,
                                        goalMultiplier = dailyGoalSentences,
                                        difficulty = difficulty,
                                        interests = selectedInterests.toList()
                                    )
                                    onFinished()
                                }
                            )
                        }
                    }
                }

                // Optional Bottom Navigation Controller back key helper
                if (currentStep != OnboardingStep.WELCOME &&
                    currentStep != OnboardingStep.LOADING &&
                    currentStep != OnboardingStep.FINAL_WELCOME
                ) {
                    TextButton(
                        onClick = {
                            val previousStep = OnboardingStep.values()[currentStep.ordinal - 1]
                            currentStep = previousStep
                        },
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Go Back",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
fun WelcomeStepView(
    onContinue: () -> Unit
) {
    var animateStart by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        animateStart = true
    }

    val titleAlpha by animateFloatAsState(
        targetValue = if (animateStart) 1f else 0f,
        animationSpec = tween(1200, easing = EaseOutCubic),
        label = "TitleAlpha"
    )
    val titleSlideY by animateDpAsState(
        targetValue = if (animateStart) 0.dp else 40.dp,
        animationSpec = tween(1200, easing = EaseOutCubic),
        label = "TitleSlide"
    )
    val buttonScale by animateFloatAsState(
        targetValue = if (animateStart) 1f else 0.8f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "ButtonScale"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer(
                    alpha = titleAlpha,
                    translationY = titleSlideY.value
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Elegant modern icon representation
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Welcome.",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                    fontSize = 28.sp,
                    lineHeight = 32.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Let's build your reading journey.",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 22.sp
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "We'll personalize stories, translations,\nand vocabulary just for you.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Moving abstract beautiful canvas decoration
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .alpha(titleAlpha),
            contentAlignment = Alignment.Center
        ) {
            // Hoisted out of the Canvas draw scope (DrawScope is not a @Composable context).
            val decoCircleColor = MaterialTheme.colorScheme.surfaceContainerHigh
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Solid decorative circle behind the star (stock M3, no gradient).
                drawCircle(
                    color = decoCircleColor,
                    radius = 60.dp.toPx(),
                    center = Offset(size.width / 2f, size.height / 2f)
                )
            }
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.60f),
                modifier = Modifier
                    .size(48.dp)
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .scale(buttonScale),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
        ) {
            Text(
                text = "Get Started",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
fun UserNameStepView(
    name: String,
    onNameChanged: (String) -> Unit,
    onContinue: () -> Unit
) {
    val showGreeting = name.trim().isNotEmpty()

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "What should we call you?",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
            Spacer(modifier = Modifier.height(24.dp))

        // Premium elegant text field block
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            border = BorderStroke(
                width = 1.5.dp,
                color = if (name.isEmpty()) {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                } else {
                    MaterialTheme.colorScheme.primary
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                if (name.isEmpty()) {
                    Text(
                        text = "Your name",
                        style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                    )
                }

                BasicTextField(
                    value = name,
                    onValueChange = onNameChanged,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (name.trim().isNotEmpty()) {
                                onContinue()
                            }
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Live Dynamic Greeting
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            AnimatedVisibility(
                visible = showGreeting,
                enter = fadeIn() + slideInVertically(initialOffsetY = { 20 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { 20 })
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Hello, $name 👋",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onContinue,
            enabled = name.trim().isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            )
        ) {
            Text(
                text = "Continue",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
fun LanguagePickerStepView(
    heading: String,
    subtitle: String,
    languages: List<OnboardingLanguage>,
    selectedLanguage: OnboardingLanguage?,
    onLanguageSelected: (OnboardingLanguage) -> Unit,
    onContinue: () -> Unit,
    summaryLabel: String,
    exposureTarget: OnboardingLanguage? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredLanguages = remember(searchQuery, languages) {
        if (searchQuery.isEmpty()) {
            languages
        } else {
            languages.filter { it.name.contains(searchQuery, ignoreCase = true) }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = heading,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
        )

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search languages...") },
            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )

        // Horizontal Grid or List of Options
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredLanguages, key = { it.code }) { lang ->
                    val isSelected = selectedLanguage?.code == lang.code
                                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.02f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "LangScale"
                    )

                    Surface(
                        onClick = { onLanguageSelected(lang) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                        },
                        border = BorderStroke(
                            width = 1.5.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(scale)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lang.flag,
                                fontSize = 28.sp,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Text(
                                text = lang.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Target language dynamic preview card
        if (selectedLanguage != null && exposureTarget != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${exposureTarget.name} → ${selectedLanguage.name} Live Exposure",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = exposureTarget.sampleGreeting,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = exposureTarget.sampleTranslation,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }
        } else if (selectedLanguage != null) {
            // Native Language quick summary bar
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$summaryLabel: ",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${selectedLanguage.flag} ${selectedLanguage.name}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onContinue,
            enabled = selectedLanguage != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            )
        ) {
            Text(
                text = "Continue",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterestsStepView(
    selectedInterests: Set<String>,
    onToggle: (String) -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "Pick your interests",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Choose at least 3. Your feed shows articles about them.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ALL_INTERESTS.forEach { interest ->
                    FilterChip(
                        selected = selectedInterests.contains(interest),
                        onClick = { onToggle(interest) },
                        label = { Text(interest) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onContinue,
            enabled = selectedInterests.size >= 3,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            )
        ) {
            Text(
                text = "Continue, ${selectedInterests.size} selected",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        TextButton(
            onClick = onSkip,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        ) {
            Text(
                text = "Skip for now",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
fun JourneyPreviewStepView(
    userName: String,
    targetLang: String,
    onContinue: () -> Unit
) {
    var animateCards by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        animateCards = true
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Perfect, $userName.",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Black,
                fontSize = 22.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "You're going to learn $targetLang\nthrough stories, context,\nand daily reading.",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                lineHeight = 24.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
        )

        // Custom Staggered Animation statistics preview boxes
        val items = listOf(
            Triple("Books & Stories", "📚 Hand-curated contextual fables for exposure.", MaterialTheme.colorScheme.primaryContainer),
            Triple("Dynamic Vocabulary", "🧠 Interactive tap definition & spaced memory.", MaterialTheme.colorScheme.secondaryContainer),
            Triple("Continuous Streaks", "🔥 Secure with Streak protection Shields.", MaterialTheme.colorScheme.tertiaryContainer),
            Triple("Adaptive Statistics", "📈 Beautiful contribution grids & milestones.", MaterialTheme.colorScheme.errorContainer)
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items.forEachIndexed { index, (title, desc, color) ->
                val delayTime = index * 180
                var visible by remember { mutableStateOf(false) }
                            LaunchedEffect(animateCards) {
                    delay(delayTime.toLong())
                    visible = true
                }

                AnimatedVisibility(
                    visible = visible,
                    enter = slideInVertically(initialOffsetY = { 40 }) + fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(color),
                                contentAlignment = Alignment.Center
                            ) {
                                // Extract emblem icon
                                val baseStr = title.substringBefore(" ")
                                Text(
                                    text = when (baseStr) {
                                        "Books" -> "📚"
                                        "Dynamic" -> "🧠"
                                        "Continuous" -> "🔥"
                                        "Adaptive" -> "📈"
                                        else -> "✨"
                                    },
                                    fontSize = 20.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text(
                text = "Continue",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
fun GoalSelectionStepView(
    recommendedValue: Int = 10,
    selectedValue: Int,
    onGoalSelected: (Int) -> Unit,
    onContinue: () -> Unit
) {
    val options = listOf(
        Triple(5, "Beginner", "Light commitment to test the waters."),
        Triple(10, "Intermediate (Recommended)", "Build consistent, lasting fluency habits."),
        Triple(20, "Advanced Polyglot", "Deep immersion, high exposure velocity.")
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "How much would you like to read each day?",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                lineHeight = 28.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Determine the target number of foreign sentence cards you wish to unlock daily.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            options.forEach { (count, tier, bio) ->
                val isSelected = selectedValue == count
                val isRecommended = count == recommendedValue
                            Surface(
                    onClick = { onGoalSelected(count) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                    },
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$count Cards",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "·  ~$count Mins",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$tier: $bio",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                                            // Recommended accent highlight indicator
                        if (isRecommended && !isSelected) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.padding(start = 4.dp)
                            ) {
                                Text(
                                    text = " POPULAR ",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        } else if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Active Selection",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text(
                text = "Continue",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
fun CreateAccountStepView(
    onContinueAuth: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.LockOpen,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Secure Your Progress",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Personalization complete! Create an account to unlock your customized library.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Google authentication sign in mimic
            OutlinedButton(
                onClick = onContinueAuth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Continue with Google",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Apple authentication sign in mimic
            OutlinedButton(
                onClick = onContinueAuth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Devices,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Continue with Apple",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Email authentication sign in mimic
            OutlinedButton(
                onClick = onContinueAuth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Continue with Email",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun LoadingStepView(
    onFinished: () -> Unit
) {
    var loadingPercent by remember { mutableStateOf(0f) }
    var captionText by remember { mutableStateOf("Building your library...") }

    LaunchedEffect(Unit) {
        val captions = listOf(
            "Building your library...",
            "Preparing customized stories...",
            "Creating your reading journey...",
            "Almost ready..."
        )
            // Progress ticks
        for (i in 1..100) {
            delay(25)
            loadingPercent = i / 100f
                    // Periodically cycle text captions
            when (i) {
                25 -> captionText = captions[1]
                50 -> captionText = captions[2]
                75 -> captionText = captions[3]
            }
        }
        delay(300)
        onFinished()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(120.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { loadingPercent },
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 6.dp,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = "${(loadingPercent * 100).toInt()}%",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = captionText,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun FinalWelcomeStepView(
    userName: String,
    targetLanguage: String,
    goalSentences: Int,
    onStartReading: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DoneAll,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Welcome, $userName.",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Black),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Your $targetLanguage reading journey begins today.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
        }

        // Display first goal card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "TODAY'S ADAPTIVE GOAL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Read $goalSentences sentence cards",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Build language mastery through daily reading immersion",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onStartReading,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
        ) {
            Text(
                text = "Start Reading",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

// Ease animations helper
val EaseOutCubic: androidx.compose.animation.core.Easing = androidx.compose.animation.core.Easing { fraction ->
    val t = fraction - 1
    t * t * t + 1
}
