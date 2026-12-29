package com.instantdocs.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private const val PREFS_NAME = "instant_docs_prefs"
private const val KEY_CAMERA_REQUESTED = "camera_permission_requested"
private const val KEY_FILES_REQUESTED = "files_permission_requested"

enum class PermissionStatus {
    Granted,
    Limited,
    CanRequest,
    PermanentlyDenied,
}

fun resolvePermissionStatus(
    granted: Boolean,
    limited: Boolean = false,
    shouldShowRationale: Boolean,
    hasRequestedBefore: Boolean,
): PermissionStatus =
    when {
        granted -> PermissionStatus.Granted
        limited -> PermissionStatus.Limited
        shouldShowRationale -> PermissionStatus.CanRequest
        hasRequestedBefore -> PermissionStatus.PermanentlyDenied
        else -> PermissionStatus.CanRequest
    }

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

fun fileMediaPermissions(): Array<String> =
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        else ->
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED

fun hasFullFileMediaPermission(context: Context): Boolean {
    val perm =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
}

fun hasLimitedFileMediaPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
    if (hasFullFileMediaPermission(context)) return false
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    ) == PackageManager.PERMISSION_GRANTED
}

fun hasAnyFileMediaPermission(context: Context): Boolean =
    hasFullFileMediaPermission(context) || hasLimitedFileMediaPermission(context)

private fun hasRequestedFlag(
    context: Context,
    key: String,
): Boolean =
    context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(key, false)

private fun markRequestedFlag(
    context: Context,
    key: String,
) {
    context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(key, true)
        .apply()
}

fun hasRequestedCameraPermission(context: Context): Boolean = hasRequestedFlag(context, KEY_CAMERA_REQUESTED)

fun markCameraPermissionRequested(context: Context) = markRequestedFlag(context, KEY_CAMERA_REQUESTED)

fun hasRequestedFilesPermission(context: Context): Boolean = hasRequestedFlag(context, KEY_FILES_REQUESTED)

fun markFilesPermissionRequested(context: Context) = markRequestedFlag(context, KEY_FILES_REQUESTED)

private fun shouldShowAnyRationale(
    context: Context,
    permissions: Array<String>,
): Boolean {
    val activity = context.findActivity() ?: return false
    return permissions.any { perm ->
        ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
    }
}

fun cameraPermissionStatus(context: Context): PermissionStatus =
    resolvePermissionStatus(
        granted = hasCameraPermission(context),
        shouldShowRationale = shouldShowAnyRationale(context, arrayOf(Manifest.permission.CAMERA)),
        hasRequestedBefore = hasRequestedCameraPermission(context),
    )

fun fileMediaPermissionStatus(context: Context): PermissionStatus =
    resolvePermissionStatus(
        granted = hasFullFileMediaPermission(context),
        limited = hasLimitedFileMediaPermission(context),
        shouldShowRationale = shouldShowAnyRationale(context, fileMediaPermissions()),
        hasRequestedBefore = hasRequestedFilesPermission(context),
    )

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
class AppPermissionsController internal constructor(
    private val context: Context,
    private val cameraState: MutableState<PermissionStatus>,
    private val filesState: MutableState<PermissionStatus>,
    private val launchCameraRequest: () -> Unit,
    private val launchFilesRequest: () -> Unit,
    private val launchMultipleRequest: (Array<String>) -> Unit,
    private val launchSettings: () -> Unit,
    private val notifyCameraImmediate: (Boolean, PermissionStatus) -> Unit,
    private val notifyFilesImmediate: (Boolean, PermissionStatus) -> Unit,
) {
    val cameraStatus: PermissionStatus
        get() = cameraState.value

    val filesStatus: PermissionStatus
        get() = filesState.value

    val isCameraGranted: Boolean
        get() = cameraState.value == PermissionStatus.Granted

    val isFilesGranted: Boolean
        get() =
            filesState.value == PermissionStatus.Granted ||
                filesState.value == PermissionStatus.Limited

    val isFilesLimited: Boolean
        get() = filesState.value == PermissionStatus.Limited

    fun refreshCamera(): PermissionStatus {
        val latest = cameraPermissionStatus(context)
        cameraState.value = latest
        return latest
    }

    fun refreshFiles(): PermissionStatus {
        val latest = fileMediaPermissionStatus(context)
        filesState.value = latest
        return latest
    }

    fun refreshAll() {
        refreshCamera()
        refreshFiles()
    }

    fun requestCamera() {
        when (val current = refreshCamera()) {
            PermissionStatus.Granted -> notifyCameraImmediate(true, current)
            PermissionStatus.CanRequest -> {
                markCameraPermissionRequested(context)
                launchCameraRequest()
            }
            PermissionStatus.Limited,
            PermissionStatus.PermanentlyDenied,
            -> openSettings()
        }
    }

    fun requestFiles() {
        when (val current = refreshFiles()) {
            PermissionStatus.Granted,
            PermissionStatus.Limited,
            -> notifyFilesImmediate(true, current)
            PermissionStatus.CanRequest -> {
                markFilesPermissionRequested(context)
                launchFilesRequest()
            }
            PermissionStatus.PermanentlyDenied -> openSettings()
        }
    }

    fun requestAllMissing() {
        val toRequest = mutableListOf<String>()
        if (refreshCamera() == PermissionStatus.CanRequest) {
            markCameraPermissionRequested(context)
            toRequest.add(Manifest.permission.CAMERA)
        }
        if (refreshFiles() == PermissionStatus.CanRequest) {
            markFilesPermissionRequested(context)
            toRequest.addAll(fileMediaPermissions())
        }
        if (toRequest.isNotEmpty()) {
            launchMultipleRequest(toRequest.toTypedArray())
        }
    }

    fun openSettings() {
        launchSettings()
    }
}

@Composable
fun rememberAppPermissionsController(
    onCameraResult: (granted: Boolean, status: PermissionStatus) -> Unit = { _, _ -> },
    onFilesResult: (granted: Boolean, status: PermissionStatus) -> Unit = { _, _ -> },
    onReturnedFromSettings: (cameraGranted: Boolean, filesGranted: Boolean) -> Unit = { _, _ -> },
): AppPermissionsController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val windowInfo = LocalWindowInfo.current

    val cameraState = remember(context) { mutableStateOf(cameraPermissionStatus(context)) }
    val filesState = remember(context) { mutableStateOf(fileMediaPermissionStatus(context)) }
    val awaitingSettingsReturn = remember(context) { mutableStateOf(false) }

    val latestOnCameraResult by rememberUpdatedState(onCameraResult)
    val latestOnFilesResult by rememberUpdatedState(onFilesResult)
    val latestOnReturnedFromSettings by rememberUpdatedState(onReturnedFromSettings)

    fun refreshBoth() {
        cameraState.value = cameraPermissionStatus(context)
        filesState.value = fileMediaPermissionStatus(context)
    }

    fun handleSettingsReturn() {
        refreshBoth()
        if (awaitingSettingsReturn.value) {
            awaitingSettingsReturn.value = false
            val camOk = cameraState.value == PermissionStatus.Granted
            val filesOk =
                filesState.value == PermissionStatus.Granted ||
                    filesState.value == PermissionStatus.Limited
            latestOnReturnedFromSettings(camOk, filesOk)
        }
    }

    val settingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            handleSettingsReturn()
        }

    val cameraLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val grantedNow = granted || hasCameraPermission(context)
            val resolved =
                if (grantedNow) {
                    PermissionStatus.Granted
                } else {
                    cameraPermissionStatus(context)
                }
            cameraState.value = resolved
            latestOnCameraResult(grantedNow, resolved)
        }

    val multiLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val cameraRequested = Manifest.permission.CAMERA in results
            val filePerms = fileMediaPermissions()
            val filesRequested = filePerms.any { it in results }

            val cameraGrantedNow =
                results[Manifest.permission.CAMERA] == true || hasCameraPermission(context)
            val resolvedCamera =
                if (cameraGrantedNow) {
                    PermissionStatus.Granted
                } else {
                    cameraPermissionStatus(context)
                }
            cameraState.value = resolvedCamera

            val fullMediaGranted =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    results[Manifest.permission.READ_MEDIA_IMAGES] == true ||
                        hasFullFileMediaPermission(context)
                } else {
                    results[Manifest.permission.READ_EXTERNAL_STORAGE] == true ||
                        hasFullFileMediaPermission(context)
                }
            val limitedMediaGranted =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    !fullMediaGranted &&
                        (
                            results[Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED] == true ||
                                hasLimitedFileMediaPermission(context)
                        )
                } else {
                    false
                }
            val resolvedFiles =
                when {
                    fullMediaGranted -> PermissionStatus.Granted
                    limitedMediaGranted -> PermissionStatus.Limited
                    else -> fileMediaPermissionStatus(context)
                }
            filesState.value = resolvedFiles

            if (cameraRequested) {
                latestOnCameraResult(cameraGrantedNow, resolvedCamera)
            }
            if (filesRequested) {
                latestOnFilesResult(fullMediaGranted || limitedMediaGranted, resolvedFiles)
            }
        }

    val controller =
        remember(context) {
            AppPermissionsController(
                context = context,
                cameraState = cameraState,
                filesState = filesState,
                launchCameraRequest = {
                    cameraLauncher.launch(Manifest.permission.CAMERA)
                },
                launchFilesRequest = {
                    multiLauncher.launch(fileMediaPermissions())
                },
                launchMultipleRequest = { perms ->
                    multiLauncher.launch(perms)
                },
                launchSettings = {
                    awaitingSettingsReturn.value = true
                    val launched =
                        runCatching {
                            settingsLauncher.launch(appSettingsIntent(context))
                        }.isSuccess
                    if (!launched) {
                        openAppSettings(context)
                    }
                },
                notifyCameraImmediate = { granted, status ->
                    latestOnCameraResult(granted, status)
                },
                notifyFilesImmediate = { granted, status ->
                    latestOnFilesResult(granted, status)
                },
            )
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

    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            controller.refreshAll()
        }
    }

    return controller
}
