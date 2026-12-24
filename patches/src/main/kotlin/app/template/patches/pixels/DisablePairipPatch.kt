package app.template.patches.pixels

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags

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

/** PairIP entry after Application attaches the base context. */
private object InitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "V",
    parameters = listOf(),
)

/** Main licensing service bind path. */
private object ConnectMainLicensingServiceFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    returnType = "V",
    parameters = listOf(),
    strings = listOf("Connecting to the main licensing service..."),
)

/** Background licensing service bind path. */
private object ConnectBackgroundLicensingServiceFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    returnType = "V",
    parameters = listOf(),
    strings = listOf("Connecting to the background licensing service..."),
)

private object CheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    returnType = "V",
    parameters = listOf(),
)

private object CheckLicenseInternalFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicenseInternal",
    returnType = "V",
)

private object ScheduleRepeatedLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "scheduleRepeatedLicenseCheck",
    returnType = "V",
)

private object StartLicenseActivityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "startLicenseActivity",
    returnType = "V",
)

internal val disablePairipPatch = bytecodePatch {
    compatibleWith(PIXELS)

    execute {
        InitializeLicenseCheckFingerprint.method.returnEarly()
        runCatching { ConnectMainLicensingServiceFingerprint.method.returnEarly() }
        runCatching { ConnectBackgroundLicensingServiceFingerprint.method.returnEarly() }
        runCatching { CheckLicenseFingerprint.method.returnEarly() }
        runCatching { CheckLicenseInternalFingerprint.method.returnEarly() }
        runCatching { ScheduleRepeatedLicenseCheckFingerprint.method.returnEarly() }
        runCatching { StartLicenseActivityFingerprint.method.returnEarly() }
    }
}
