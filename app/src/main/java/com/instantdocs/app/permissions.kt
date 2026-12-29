package com.instantdocs.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private const val PREFS_NAME = "instant_docs_prefs"
private const val KEY_CAMERA_REQUESTED = "camera_permission_requested"

enum class CameraPermissionStatus {
    Granted,
    CanRequest,
    PermanentlyDenied,
}

fun resolveCameraPermissionStatus(
    granted: Boolean,
    shouldShowRationale: Boolean,
    hasRequestedBefore: Boolean,
): CameraPermissionStatus =
    when {
        granted -> CameraPermissionStatus.Granted
        shouldShowRationale -> CameraPermissionStatus.CanRequest
        hasRequestedBefore -> CameraPermissionStatus.PermanentlyDenied
        else -> CameraPermissionStatus.CanRequest
    }

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED

fun hasRequestedCameraPermission(context: Context): Boolean =
    context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_CAMERA_REQUESTED, false)

fun markCameraPermissionRequested(context: Context) {
    context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_CAMERA_REQUESTED, true)
        .apply()
}

fun cameraPermissionStatus(context: Context): CameraPermissionStatus {
    val granted = hasCameraPermission(context)
    val shouldShowRationale =
        context.findActivity()?.let { activity ->
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        } ?: false
    return resolveCameraPermissionStatus(
        granted = granted,
        shouldShowRationale = shouldShowRationale,
        hasRequestedBefore = hasRequestedCameraPermission(context),
    )
}

fun appSettingsIntent(context: Context): Intent =
    Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    )

fun openAppSettings(context: Context) {
    runCatching {
        val intent =
            appSettingsIntent(context).apply {
                if (context.findActivity() == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        context.startActivity(intent)
    }
}

@Stable
class CameraPermissionController(
    val status: CameraPermissionStatus,
    val requestOrOpenSettings: () -> Unit,
    val openSettings: () -> Unit,
    val refresh: () -> Unit,
) {
    val isGranted: Boolean
        get() = status == CameraPermissionStatus.Granted
}

@Composable
fun rememberCameraPermissionController(
    onPermissionResult: (granted: Boolean, status: CameraPermissionStatus) -> Unit = { _, _ -> },
    onReturnedFromSettings: (granted: Boolean) -> Unit = {},
): CameraPermissionController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf(cameraPermissionStatus(context)) }
    var awaitingSettingsReturn by remember { mutableStateOf(false) }

    val latestOnPermissionResult by rememberUpdatedState(onPermissionResult)
    val latestOnReturnedFromSettings by rememberUpdatedState(onReturnedFromSettings)

    fun refreshStatus(): CameraPermissionStatus {
        val latest = cameraPermissionStatus(context)
        status = latest
        return latest
    }

    fun handleSettingsReturn() {
        val latest = refreshStatus()
        if (awaitingSettingsReturn) {
            awaitingSettingsReturn = false
            latestOnReturnedFromSettings(latest == CameraPermissionStatus.Granted)
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    handleSettingsReturn()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            handleSettingsReturn()
        }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val latestStatus = cameraPermissionStatus(context)
            val grantedNow = granted || latestStatus == CameraPermissionStatus.Granted
            val resolved = if (grantedNow) CameraPermissionStatus.Granted else latestStatus
            status = resolved
            latestOnPermissionResult(grantedNow, resolved)
        }

    val openSettings: () -> Unit = {
        awaitingSettingsReturn = true
        val launched =
            runCatching {
                settingsLauncher.launch(appSettingsIntent(context))
            }.isSuccess
        if (!launched) {
            openAppSettings(context)
        }
    }

    val requestOrOpenSettings: () -> Unit = {
        when (refreshStatus()) {
            CameraPermissionStatus.Granted ->
                latestOnPermissionResult(true, CameraPermissionStatus.Granted)
            CameraPermissionStatus.CanRequest -> {
                markCameraPermissionRequested(context)
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
            CameraPermissionStatus.PermanentlyDenied -> openSettings()
        }
    }

    return remember(status, context) {
        CameraPermissionController(
            status = status,
            requestOrOpenSettings = requestOrOpenSettings,
            openSettings = openSettings,
            refresh = { refreshStatus() },
        )
    }
}
