package com.instantdocs.app.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.instantdocs.app.PermissionStatus
import com.instantdocs.app.rememberAppPermissionsController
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
    val permissions = rememberAppPermissionsController()

    BackHandler(onBack = onDismiss)

    SettingsSheetContent(
        cameraGranted = permissions.isCameraGranted,
        cameraPermanentlyDenied = permissions.cameraStatus == PermissionStatus.PermanentlyDenied,
        onCameraClick = {
            if (permissions.isCameraGranted) {
                permissions.openSettings()
            } else {
                permissions.requestCamera()
            }
        },
        filesGranted = permissions.isFilesGranted,
        filesLimited = permissions.isFilesLimited,
        filesPermanentlyDenied = permissions.filesStatus == PermissionStatus.PermanentlyDenied,
        onFilesClick = {
            if (permissions.isFilesGranted) {
                permissions.openSettings()
            } else {
                permissions.requestFiles()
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
    cameraPermanentlyDenied: Boolean = false,
    filesGranted: Boolean = false,
    filesLimited: Boolean = false,
    filesPermanentlyDenied: Boolean = false,
    onFilesClick: () -> Unit = {},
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
                            text =
                                when {
                                    cameraGranted -> "Allowed"
                                    cameraPermanentlyDenied -> "Open Settings"
                                    else -> "Not Allowed"
                                },
                            style = typography.subheadline,
                            color = colors.secondaryLabel,
                        )
                    },
                ) {
                    Text(text = "Camera Access", style = typography.body, color = colors.label)
                }
                AppleHairlineDivider(startIndent = 58.dp)
                AppleListRow(
                    onClick = onFilesClick,
                    showChevron = true,
                    verticalPadding = 12.dp,
                    leading = {
                        AppleCategoryBadge(
                            category = "Files",
                            size = 30.dp,
                            iconOverride = AppleSymbols.PhotoOnRectangle,
                        )
                    },
                    trailing = {
                        Text(
                            text =
                                when {
                                    filesLimited -> "Selected Photos"
                                    filesGranted -> "Allowed"
                                    filesPermanentlyDenied -> "Open Settings"
                                    else -> "Not Allowed"
                                },
                            style = typography.subheadline,
                            color = colors.secondaryLabel,
                        )
                    },
                ) {
                    Text(text = "Photos & Files Access", style = typography.body, color = colors.label)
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
