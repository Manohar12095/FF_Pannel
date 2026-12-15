package com.dripclient.app.overlay

import com.dripclient.app.data.license.LicenseState
import com.dripclient.app.data.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cold-start rule: the overlay must not see a config before the stored license snapshot has been
 * read, and the crosshair must stay off unless license + functions + the user toggle all agree.
 */
class OverlayBridgeTest {

    private val active = LicenseState.Active(
        keyPrefix = "DRIP-ABCD",
        userLabel = null,
        expiresAtEpochSeconds = null,
        devicesUsed = 1,
        devicesMax = 2,
        lastValidatedAtEpochSeconds = 1_000L,
    )

    @Test
    fun noConfigBeforeLicenseIsLoaded() {
        assertNull(overlayConfigFor(Settings.DEFAULT, active, ready = false))
        assertNull(overlayConfigFor(Settings.DEFAULT, LicenseState.Unlicensed(), ready = false))
    }

    @Test
    fun activeLicenseAllowsOverlayEvenWhenCrosshairIsOff() {
        val config = overlayConfigFor(Settings.DEFAULT, active, ready = true)
        assertNotNull(config)
        assertTrue(config!!.licenseAllowsOverlay)
    }

    @Test
    fun unlicensedStopsTheOverlay() {
        val config = overlayConfigFor(Settings.DEFAULT, LicenseState.Unlicensed(), ready = true)
        assertNotNull(config)
        assertFalse(config!!.licenseAllowsOverlay)
        assertNull(config.crosshair)
    }

    @Test
    fun crosshairNeedsLicenseFunctionsAndToggle() {
        val on = Settings.DEFAULT.copy(enabledFunctions = true, crosshairEnabled = true)
        assertNotNull(overlayConfigFor(on, active, ready = true)?.crosshair)

        assertNull(overlayConfigFor(on.copy(enabledFunctions = false), active, ready = true)?.crosshair)
        assertNull(overlayConfigFor(on.copy(crosshairEnabled = false), active, ready = true)?.crosshair)
        assertNull(overlayConfigFor(on, LicenseState.Unlicensed(), ready = true)?.crosshair)
    }

    @Test
    fun blockedLicenseDoesNotAllowOverlay() {
        val config = overlayConfigFor(Settings.DEFAULT, LicenseState.Blocked("KEY_DISABLED"), ready = true)
        assertNotNull(config)
        assertFalse(config!!.licenseAllowsOverlay)
    }

    @Test
    fun configCarriesClampedSettings() {
        val settings = Settings.DEFAULT.copy(bubbleSizeDp = 999, panelOpacityPercent = 1)
        val config = overlayConfigFor(settings, active, ready = true)!!
        assertTrue(config.bubbleSizeDp in 40..72)
        assertEquals(0.5f, config.panelOpacity, 0.0001f)
    }
}
