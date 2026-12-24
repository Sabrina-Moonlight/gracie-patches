package app.template.patches.pixels

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.template.patches.shared.killPairIpFull
import app.template.patches.shared.pairIPManifestPatch

/**
 * Pixels PairIP disable — Doom / Morphe common solutions:
 *
 * 1. pairIPManifestPatch(PixelsApp)
 *    - android:name was com.pairip.application.Application
 *    - attachBaseContext runs license checks before app code → force-close after resign
 *    - also removes LicenseActivity + CHECK_LICENSE
 *
 * 2. killPairIpFull(...)
 *    - LOCAL_CHECK_OK on initializeLicenseCheck
 *    - performLocalInstallerCheck → true  (sideload/resign fails "com.android.vending" check)
 *    - processResponse / startPaywallActivity / ResponseValidator
 *    - VMRunner / SignatureCheck / StartupLauncher if present (safe no-op if missing)
 *    - repeatedCheckEnabled = false
 *
 * 3. Extra no-ops for methods that killPairIpFull does not always cover on this build:
 *    scheduleAppShutdown (System.exit delay), checkLicense, handleError, startErrorDialogActivity
 */
private val PIXELS = Compatibility(
    name = "Pixels",
    packageName = "com.tribalfs.pixels",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x673AB7,
    targets = listOf(
        AppTarget(version = "4.40", versionCode = 315, minSdk = 32),
        AppTarget(version = null),
    ),
)

private const val LIC = "Lcom/pairip/licensecheck/LicenseClient;"

internal val disablePairipPatch = bytecodePatch {
    compatibleWith(PIXELS)

    dependsOn(
        pairIPManifestPatch("com.tribalfs.pixels.PixelsApp"),
    )

    execute {
        killPairIpFull(
            // force-close / paywall paths seen on Pixels 4.40
            LIC to "scheduleAppShutdown",
            LIC to "checkLicense",
            LIC to "checkLicenseInternal",
            LIC to "handleError",
            LIC to "startErrorDialogActivity",
            LIC to "bindToLicensingService",
            LIC to "initiateFreshLicensingServiceConnection",
            LIC to "scheduleRepeatedLicenseCheck",
        )
    }
}
