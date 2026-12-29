package com.instantdocs.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.instantdocs.app.Categories
import com.instantdocs.app.OnboardingData
import com.instantdocs.app.OnboardingStep
import com.instantdocs.app.PermissionStatus
import com.instantdocs.app.nextOnboardingStep
import com.instantdocs.app.previousOnboardingStep
import com.instantdocs.app.rememberAppPermissionsController
import com.instantdocs.app.ui.components.AppleCategoryBadge
import com.instantdocs.app.ui.components.AppleHairlineDivider
import com.instantdocs.app.ui.components.AppleInlineBanner
import com.instantdocs.app.ui.components.AppleInsetGroupedSection
import com.instantdocs.app.ui.components.AppleListRow
import com.instantdocs.app.ui.components.AppleNavBackButton
import com.instantdocs.app.ui.components.AppleNavTextButton
import com.instantdocs.app.ui.components.ApplePrimaryButton
import com.instantdocs.app.ui.components.AppleSecondaryButton
import com.instantdocs.app.ui.components.AppleSheetContainer
import com.instantdocs.app.ui.components.AppleToggle
import com.instantdocs.app.ui.icons.AppleSymbols
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleRadii
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme

private val INPUT_OPTIONS =
    listOf(
        "scan" to ("Scan with Camera" to "Capture physical IDs, slips, and receipts"),
        "upload" to ("Import Photos & PDFs" to "Pick existing files from your device"),
        "both" to ("Both Equally" to "Switch freely between camera and files"),
    )

@Composable
fun OnboardingSheet(
    initialData: OnboardingData,
    onComplete: (preferredCategories: Set<String>, preferredInput: String, startTour: Boolean) -> Unit,
    onSkip: () -> Unit,
    initialStep: OnboardingStep = OnboardingStep.Welcome,
) {
    var step by remember { mutableStateOf(initialStep) }
    var selectedCategories by remember { mutableStateOf(initialData.preferredCategories) }
    var preferredInput by remember { mutableStateOf(initialData.preferredInput) }
    var permissionDeniedHint by remember { mutableStateOf(false) }
    var autoPromptedPermissions by remember { mutableStateOf(false) }
    var wantTour by remember { mutableStateOf(true) }

    val permissions =
        rememberAppPermissionsController(
            onCameraResult = { granted, _ ->
                if (!granted) permissionDeniedHint = true
            },
            onFilesResult = { granted, _ ->
                if (!granted) permissionDeniedHint = true
            },
            onReturnedFromSettings = { cameraGranted, filesGranted ->
                if (cameraGranted && filesGranted) permissionDeniedHint = false
            },
        )

    LaunchedEffect(permissions.isCameraGranted, permissions.isFilesGranted) {
        if (permissions.isCameraGranted && permissions.isFilesGranted) {
            permissionDeniedHint = false
        }
    }

    LaunchedEffect(step) {
        if (
            step == OnboardingStep.SurveySetup &&
            !autoPromptedPermissions &&
            (
                permissions.cameraStatus == PermissionStatus.CanRequest ||
                    permissions.filesStatus == PermissionStatus.CanRequest
            )
        ) {
            autoPromptedPermissions = true
            permissions.requestAllMissing()
        }
    }

    BackHandler {
        if (step == OnboardingStep.Welcome) {
            onSkip()
        } else {
            step = previousOnboardingStep(step)
        }
    }

    OnboardingSheetContent(
        step = step,
        selectedCategories = selectedCategories,
        preferredInput = preferredInput,
        cameraGranted = permissions.isCameraGranted,
        cameraDeniedHint = permissionDeniedHint && (!permissions.isCameraGranted || !permissions.isFilesGranted),
        filesGranted = permissions.isFilesGranted,
        filesLimited = permissions.isFilesLimited,
        wantTour = wantTour,
        onToggleCategory = { cat ->
            selectedCategories =
                if (cat in selectedCategories) {
                    selectedCategories - cat
                } else {
                    selectedCategories + cat
                }
        },
        onSelectInput = { preferredInput = it },
        onToggleCamera = { enable ->
            if (enable) {
                permissions.requestCamera()
            } else {
                permissions.openSettings()
            }
        },
        onToggleFiles = { enable ->
            if (enable) {
                permissions.requestFiles()
            } else {
                permissions.openSettings()
            }
        },
        onOpenSettings = { permissions.openSettings() },
        onToggleTour = { wantTour = it },
        onBack = { step = previousOnboardingStep(step) },
        onNext = {
            if (step == OnboardingStep.SurveySetup) {
                onComplete(selectedCategories, preferredInput, wantTour)
            } else {
                step = nextOnboardingStep(step)
            }
        },
        onSkip = onSkip,
    )
}

@Composable
fun OnboardingSheetContent(
    step: OnboardingStep,
    selectedCategories: Set<String>,
    preferredInput: String,
    cameraGranted: Boolean,
    cameraDeniedHint: Boolean,
    wantTour: Boolean,
    onToggleCategory: (String) -> Unit,
    onSelectInput: (String) -> Unit,
    onToggleCamera: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTour: (Boolean) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    filesGranted: Boolean = false,
    filesLimited: Boolean = false,
    onToggleFiles: (Boolean) -> Unit = {},
) {
    val reduceMotion = AppleTheme.reduceMotion
    val isWelcome = step == OnboardingStep.Welcome

    AppleSheetContainer(
        title = if (isWelcome) "" else "Personalize",
        modifier = modifier.fillMaxHeight(0.92f),
        onDismiss = onSkip,
        leadingContent = {
            if (!isWelcome) {
                AppleNavBackButton(label = "Back", onClick = onBack)
            }
        },
        trailingContent = {
            AppleNavTextButton(label = "Skip", onClick = onSkip)
        },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .navigationBarsPadding(),
        ) {
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    if (reduceMotion) {
                        fadeIn(tween(AppleMotion.REDUCED_FADE_MS)) togetherWith
                            fadeOut(tween(AppleMotion.REDUCED_FADE_MS))
                    } else {
                        val dir = if (forward) 1 else -1
                        (
                            slideInHorizontally(AppleMotion.standardSpring()) { it * dir / 2 } +
                                fadeIn(tween(180))
                        ) togetherWith (
                            slideOutHorizontally(AppleMotion.standardSpring()) { -it * dir / 3 } +
                                fadeOut(tween(140))
                        )
                    }
                },
                label = "onboardingStepTransition",
            ) { current ->
                when (current) {
                    OnboardingStep.Welcome -> WelcomeStepBody()
                    OnboardingStep.SurveyCategories ->
                        SurveyCategoriesBody(
                            selectedCategories = selectedCategories,
                            onToggleCategory = onToggleCategory,
                        )
                    OnboardingStep.SurveyInput ->
                        SurveyInputBody(
                            preferredInput = preferredInput,
                            onSelectInput = onSelectInput,
                        )
                    OnboardingStep.SurveySetup ->
                        SurveySetupBody(
                            cameraGranted = cameraGranted,
                            filesGranted = filesGranted,
                            filesLimited = filesLimited,
                            cameraDeniedHint = cameraDeniedHint,
                            wantTour = wantTour,
                            onToggleCamera = onToggleCamera,
                            onToggleFiles = onToggleFiles,
                            onOpenSettings = onOpenSettings,
                            onToggleTour = onToggleTour,
                        )
                }
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleSpacing.screenMargin)
                        .padding(top = 12.dp, bottom = if (isWelcome) 8.dp else 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val primaryLabel =
                    when {
                        step == OnboardingStep.SurveySetup && wantTour -> "Start Tour"
                        step == OnboardingStep.SurveySetup -> "Get Started"
                        else -> "Continue"
                    }
                ApplePrimaryButton(label = primaryLabel, onClick = onNext)
                if (isWelcome) {
                    Spacer(Modifier.height(4.dp))
                    AppleNavTextButton(label = "Skip", onClick = onSkip)
                }
            }
        }
    }
}

@Composable
private fun WelcomeStepBody() {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val title =
        buildAnnotatedString {
            append("Welcome to\n")
            withStyle(SpanStyle(color = colors.label)) {
                append("Instant ")
            }
            withStyle(SpanStyle(color = colors.accent)) {
                append("Docs")
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = typography.largeTitle,
            color = colors.label,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text =
                "Keep your IDs, certificates, contracts, and receipts " +
                    "organized, searchable, and ready to share offline.",
            style = typography.body,
            color = colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(36.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            WelcomeValueRow(
                icon = AppleSymbols.Scanner,
                title = "Scan or Import Instantly",
                description = "Capture with the camera or import photos and PDFs from your device.",
            )
            WelcomeValueRow(
                icon = AppleSymbols.MagnifyingGlass,
                title = "Search Everything Offline",
                description = "On-device OCR reads your files so plain wording finds them in seconds.",
            )
            WelcomeValueRow(
                icon = AppleSymbols.Share,
                title = "View & Share in One Tap",
                description =
                    "Open any file full screen, share clean copies anytime, " +
                        "and keep originals private offline.",
            )
        }
    }
}

@Composable
private fun WelcomeValueRow(
    @DrawableRes icon: Int,
    title: String,
    description: String,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        AppleCategoryBadge(
            category = title,
            size = 40.dp,
            iconOverride = icon,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = typography.headline,
                color = colors.label,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = typography.subheadline,
                color = colors.secondaryLabel,
            )
        }
    }
}

@Composable
private fun SurveyStepHeader(
    stepNumber: Int,
    totalSteps: Int,
    title: String,
    description: String,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val fraction = (stepNumber.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = AppleSpacing.screenMargin)
                .padding(top = 18.dp, bottom = 20.dp),
    ) {
        Text(
            text = "Step $stepNumber of $totalSteps",
            style = typography.footnote,
            color = colors.secondaryLabel,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(AppleRadii.pill)
                    .background(colors.tertiarySystemFill),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(2.dp)
                        .clip(AppleRadii.pill)
                        .background(colors.accent),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = typography.title2,
            color = colors.label,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = description,
            style = typography.subheadline,
            color = colors.secondaryLabel,
        )
    }
}

@Composable
private fun SurveyCategoriesBody(
    selectedCategories: Set<String>,
    onToggleCategory: (String) -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
    ) {
        SurveyStepHeader(
            stepNumber = 1,
            totalSteps = 3,
            title = "What do you store most?",
            description = "Pick any categories you keep handy. You can change this anytime.",
        )

        AppleInsetGroupedSection(
            header = "Categories",
            footer = "Everything stays indexed privately on this device.",
        ) {
            Categories.ALL.forEachIndexed { index, cat ->
                val isSelected = cat in selectedCategories
                AppleListRow(
                    onClick = { onToggleCategory(cat) },
                    verticalPadding = 12.dp,
                    leading = { AppleCategoryBadge(category = cat, size = 30.dp) },
                    trailing = {
                        if (isSelected) {
                            Icon(
                                painter = painterResource(AppleSymbols.Checkmark),
                                contentDescription = "Selected",
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    modifier = Modifier.semantics { selected = isSelected },
                ) {
                    Text(
                        text = cat,
                        style = typography.body,
                        color = colors.label,
                    )
                }
                if (index < Categories.ALL.lastIndex) {
                    AppleHairlineDivider(startIndent = 58.dp)
                }
            }
        }
    }
}

@Composable
private fun SurveyInputBody(
    preferredInput: String,
    onSelectInput: (String) -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
    ) {
        SurveyStepHeader(
            stepNumber = 2,
            totalSteps = 3,
            title = "How do you usually add files?",
            description = "Choose the workflow you reach for most often.",
        )

        AppleInsetGroupedSection(header = "Preferred Method") {
            INPUT_OPTIONS.forEachIndexed { index, (id, pair) ->
                val (label, subtitle) = pair
                val isSelected = preferredInput == id
                val icon =
                    when (id) {
                        "scan" -> AppleSymbols.Scanner
                        "upload" -> AppleSymbols.DocumentUpload
                        else -> AppleSymbols.DocText
                    }
                AppleListRow(
                    onClick = { onSelectInput(id) },
                    verticalPadding = 12.dp,
                    leading = { AppleCategoryBadge(category = label, size = 30.dp, iconOverride = icon) },
                    trailing = {
                        if (isSelected) {
                            Icon(
                                painter = painterResource(AppleSymbols.Checkmark),
                                contentDescription = "Selected",
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    modifier = Modifier.semantics { selected = isSelected },
                ) {
                    Text(text = label, style = typography.body, color = colors.label)
                    Spacer(Modifier.height(2.dp))
                    Text(text = subtitle, style = typography.footnote, color = colors.secondaryLabel)
                }
                if (index < INPUT_OPTIONS.lastIndex) {
                    AppleHairlineDivider(startIndent = 58.dp)
                }
            }
        }
    }
}

@Composable
private fun SurveySetupBody(
    cameraGranted: Boolean,
    filesGranted: Boolean,
    filesLimited: Boolean,
    cameraDeniedHint: Boolean,
    wantTour: Boolean,
    onToggleCamera: (Boolean) -> Unit,
    onToggleFiles: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTour: (Boolean) -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
    ) {
        SurveyStepHeader(
            stepNumber = 3,
            totalSteps = 3,
            title = "Permissions & quick tour",
            description = "Allow camera and photo access so scanning and importing work smoothly.",
        )

        AppleInsetGroupedSection(
            header = "Permissions",
            footer = "Files stay private on this device. You can manage access anytime in Settings.",
        ) {
            AppleListRow(
                onClick = { onToggleCamera(!cameraGranted) },
                verticalPadding = 10.dp,
                leading = {
                    AppleCategoryBadge(category = "Camera", size = 30.dp, iconOverride = AppleSymbols.Camera)
                },
                trailing = {
                    AppleToggle(
                        checked = cameraGranted,
                        onCheckedChange = onToggleCamera,
                        contentDescription = "Camera access",
                    )
                },
            ) {
                Text(text = "Camera Access", style = typography.body, color = colors.label)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (cameraGranted) "Allowed" else "Scan physical documents and receipts",
                    style = typography.footnote,
                    color = colors.secondaryLabel,
                )
            }
            AppleHairlineDivider(startIndent = 58.dp)
            AppleListRow(
                onClick = { onToggleFiles(!filesGranted) },
                verticalPadding = 10.dp,
                leading = {
                    AppleCategoryBadge(category = "Files", size = 30.dp, iconOverride = AppleSymbols.PhotoOnRectangle)
                },
                trailing = {
                    AppleToggle(
                        checked = filesGranted,
                        onCheckedChange = onToggleFiles,
                        contentDescription = "Photos and files access",
                    )
                },
            ) {
                Text(text = "Photos & Files Access", style = typography.body, color = colors.label)
                Spacer(Modifier.height(2.dp))
                Text(
                    text =
                        when {
                            filesLimited -> "Selected Photos"
                            filesGranted -> "Allowed"
                            else -> "Import images and files from your device"
                        },
                    style = typography.footnote,
                    color = colors.secondaryLabel,
                )
            }
        }

        if (cameraDeniedHint && (!cameraGranted || !filesGranted)) {
            Spacer(Modifier.height(12.dp))
            AppleInlineBanner(
                text = "One or more permissions are off. Open Settings to enable them anytime.",
                icon = AppleSymbols.ExclamationTriangle,
                isError = true,
                modifier = Modifier.padding(horizontal = AppleSpacing.screenMargin),
            )
            Spacer(Modifier.height(10.dp))
            AppleSecondaryButton(
                label = "Open Settings",
                onClick = onOpenSettings,
                modifier = Modifier.padding(horizontal = AppleSpacing.screenMargin),
            )
        }

        Spacer(Modifier.height(AppleSpacing.sectionGap))

        AppleInsetGroupedSection(
            header = "App Tour",
            footer = "Four brief tips anchored right on the library screen. You can replay them from Settings.",
        ) {
            AppleListRow(
                onClick = { onToggleTour(!wantTour) },
                verticalPadding = 10.dp,
                leading = {
                    AppleCategoryBadge(category = "Tour", size = 30.dp, iconOverride = AppleSymbols.InfoCircle)
                },
                trailing = {
                    AppleToggle(
                        checked = wantTour,
                        onCheckedChange = onToggleTour,
                        contentDescription = "Show interactive tour",
                    )
                },
            ) {
                Text(text = "Show Interactive Tour", style = typography.body, color = colors.label)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Highlight key controls after finishing",
                    style = typography.footnote,
                    color = colors.secondaryLabel,
                )
            }
        }
    }
}
