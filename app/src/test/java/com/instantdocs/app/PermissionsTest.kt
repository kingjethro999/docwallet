package com.instantdocs.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionsTest {
    @Test
    fun grantedAlwaysResolvesToGranted() {
        assertEquals(
            CameraPermissionStatus.Granted,
            resolveCameraPermissionStatus(granted = true, shouldShowRationale = false, hasRequestedBefore = false),
        )
        assertEquals(
            CameraPermissionStatus.Granted,
            resolveCameraPermissionStatus(granted = true, shouldShowRationale = true, hasRequestedBefore = true),
        )
    }

    @Test
    fun deniedFirstTimeCanRequest() {
        assertEquals(
            CameraPermissionStatus.CanRequest,
            resolveCameraPermissionStatus(granted = false, shouldShowRationale = false, hasRequestedBefore = false),
        )
    }

    @Test
    fun deniedOnceWithRationaleCanStillRequest() {
        assertEquals(
            CameraPermissionStatus.CanRequest,
            resolveCameraPermissionStatus(granted = false, shouldShowRationale = true, hasRequestedBefore = true),
        )
    }

    @Test
    fun deniedWithoutRationaleAfterRequestIsPermanentlyDenied() {
        assertEquals(
            CameraPermissionStatus.PermanentlyDenied,
            resolveCameraPermissionStatus(granted = false, shouldShowRationale = false, hasRequestedBefore = true),
        )
    }
}
