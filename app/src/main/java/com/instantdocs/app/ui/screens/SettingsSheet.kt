package com.instantdocs.app.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.instantdocs.app.hasCameraPermission
import com.instantdocs.app.openAppSettings
import com.instantdocs.app.ui.components.AppleCategoryBadge
import com.instantdocs.app.ui.components.AppleHairlineDivider
import com.instantdocs.app.ui.components.AppleInsetGroupedSection
import com.instantdocs.app.ui.components.AppleListRow
import com.instantdocs.app.ui.components.AppleNavTextButton
import com.instantdocs.app.ui.components.AppleSheetContainer
import com.instantdocs.app.ui.icons.AppleSymbols
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme

@Composable
fun SettingsSheet(
    onDismiss: () -> Unit,
    onReplayTour: () -> Unit,
    onReplayOnboarding: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraGranted by remember { mutableStateOf(hasCameraPermission(context)) }
    var deniedOnce by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    cameraGranted = hasCameraPermission(context)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            cameraGranted = granted
            if (!granted) {
                deniedOnce = true
            }
        }

    BackHandler(onBack = onDismiss)

    SettingsSheetContent(
        cameraGranted = cameraGranted,
        onCameraClick = {
            if (cameraGranted || deniedOnce) {
                openAppSettings(context)
            } else {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        },
        onReplayTour = onReplayTour,
        onReplayOnboarding = onReplayOnboarding,
        onDismiss = onDismiss,
    )
}

@Composable
fun SettingsSheetContent(
    cameraGranted: Boolean,
    onCameraClick: () -> Unit,
    onReplayTour: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography

    AppleSheetContainer(
        title = "Settings",
        modifier = modifier,
        onDismiss = onDismiss,
        leadingContent = {},
        trailingContent = {
            AppleNavTextButton(label = "Done", onClick = onDismiss, emphasized = true)
        },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(top = 16.dp, bottom = 24.dp),
        ) {
            AppleInsetGroupedSection(
                header = "Permissions",
                footer = "Documents are stored privately on this device with backups disabled.",
            ) {
                AppleListRow(
                    onClick = onCameraClick,
                    showChevron = true,
                    verticalPadding = 12.dp,
                    leading = {
                        AppleCategoryBadge(category = "Camera", size = 30.dp, iconOverride = AppleSymbols.Camera)
                    },
                    trailing = {
                        Text(
                            text = if (cameraGranted) "Allowed" else "Not Allowed",
                            style = typography.subheadline,
                            color = colors.secondaryLabel,
                        )
                    },
                ) {
                    Text(text = "Camera Access", style = typography.body, color = colors.label)
                }
            }

            Spacer(Modifier.height(AppleSpacing.sectionGap))

            AppleInsetGroupedSection(header = "Walkthrough") {
                AppleListRow(
                    onClick = onReplayTour,
                    showChevron = true,
                    verticalPadding = 12.dp,
                    leading = {
                        AppleCategoryBadge(category = "Tour", size = 30.dp, iconOverride = AppleSymbols.InfoCircle)
                    },
                ) {
                    Text(text = "Replay App Tour", style = typography.body, color = colors.label)
                }
                AppleHairlineDivider(startIndent = 58.dp)
                AppleListRow(
                    onClick = onReplayOnboarding,
                    showChevron = true,
                    verticalPadding = 12.dp,
                    leading = {
                        AppleCategoryBadge(category = "Welcome", size = 30.dp, iconOverride = AppleSymbols.DocText)
                    },
                ) {
                    Text(text = "Show Welcome & Survey", style = typography.body, color = colors.label)
                }
            }

            Spacer(Modifier.height(AppleSpacing.sectionGap))

            AppleInsetGroupedSection(header = "About") {
                AppleListRow(
                    verticalPadding = 12.dp,
                    leading = {
                        AppleCategoryBadge(category = "Instant Docs", size = 30.dp, prominent = true)
                    },
                ) {
                    Text(text = "Instant Docs", style = typography.headline, color = colors.label)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Installed icon: Docs · 100% Offline",
                        style = typography.footnote,
                        color = colors.secondaryLabel,
                    )
                }
            }
        }
    }
}
