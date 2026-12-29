package com.instantdocs.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionsTest {
    @Test
    fun grantedAlwaysResolvesToGranted() {
        assertEquals(
            PermissionStatus.Granted,
            resolvePermissionStatus(granted = true, shouldShowRationale = false, hasRequestedBefore = false),
        )
        assertEquals(
            PermissionStatus.Granted,
            resolvePermissionStatus(
                granted = true,
                limited = true,
                shouldShowRationale = true,
                hasRequestedBefore = true,
            ),
        )
    }

    @Test
    fun limitedResolvesToLimitedWhenNotFullyGranted() {
        assertEquals(
            PermissionStatus.Limited,
            resolvePermissionStatus(
                granted = false,
                limited = true,
                shouldShowRationale = false,
                hasRequestedBefore = true,
            ),
        )
    }

    @Test
    fun deniedFirstTimeCanRequest() {
        assertEquals(
            PermissionStatus.CanRequest,
            resolvePermissionStatus(granted = false, shouldShowRationale = false, hasRequestedBefore = false),
        )
    }

    @Test
    fun deniedOnceWithRationaleCanStillRequest() {
        assertEquals(
            PermissionStatus.CanRequest,
            resolvePermissionStatus(granted = false, shouldShowRationale = true, hasRequestedBefore = true),
        )
    }

    @Test
    fun deniedWithoutRationaleAfterRequestIsPermanentlyDenied() {
        assertEquals(
            PermissionStatus.PermanentlyDenied,
            resolvePermissionStatus(granted = false, shouldShowRationale = false, hasRequestedBefore = true),
        )
    }
}
