package app.template.patches.pixels

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags

// Shared with UnlockPremiumAndHideAdsPatch (same package).
internal val PIXELS_COMPAT = Compatibility(
    name = "Pixels",
    packageName = "com.tribalfs.pixels",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x3F51B5,
    targets = listOf(
        AppTarget(version = "4.42", versionCode = 321),
        AppTarget(version = null),
    ),
)

/**
 * PairIP on Pixels:
 * - Manifest Application = com.pairip.application.Application
 * - attachBaseContext → LicenseClient.checkLicense(Context)
 * - On sideload / non-Play install source, license fails → startErrorDialog /
 *   startPaywall → scheduleAppShutdown (System.exit after 30s) or immediate close.
 *
 * This is intentional anti-tamper, not a random crash. Neutralize the whole path.
 */
private const val LICENSE_CLIENT = "Lcom/pairip/licensecheck/LicenseClient;"

private object CheckLicenseFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
)

private object InitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
    accessFlags = listOf(AccessFlags.PUBLIC),
)

private object ScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = emptyList(),
)

private object HandleErrorFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "handleError",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/LicenseCheckException;"),
)

private object ProcessResponseFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "processResponse",
    returnType = "V",
    parameters = listOf("I", "Landroid/os/Bundle;"),
)

private object StartPaywallActivityFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "startPaywallActivity",
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;"),
)

private object StartErrorDialogActivityFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "startErrorDialogActivity",
    returnType = "V",
    parameters = emptyList(),
)

private object BindToLicensingServiceFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "bindToLicensingService",
    returnType = "V",
    parameters = listOf("Z"),
)

private object InitiateFreshLicensingServiceConnectionFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "initiateFreshLicensingServiceConnection",
    returnType = "V",
    parameters = listOf("Z"),
)

private object ScheduleRepeatedLicenseCheckFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "scheduleRepeatedLicenseCheck",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/RepeatedCheckMetadata;"),
)

private object IsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.STATIC),
)

private object SignatureVerifyIntegrityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    name = "verifyIntegrity",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

private object StartupLauncherFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/StartupLauncher;",
    name = "launch",
    isStatic = true,
    returnType = "V",
    parameters = emptyList(),
)

/**
 * Must run before premium/ads patches so the process is not killed on open.
 */
internal val disablePairipPatch = bytecodePatch(
    name = "Disable PairIP license shutdown",
    description = "Stops PairIP checkLicense and the delayed System.exit that closes the app after sideload.",
    default = true,
) {
    compatibleWith(PIXELS_COMPAT)

    execute {
        // Entry from Application.attachBaseContext — primary cause of open-then-close
        runCatching { CheckLicenseFingerprint.method.returnEarly() }
        runCatching { InitializeLicenseCheckFingerprint.method.returnEarly() }

        // Do not bind / retry Play licensing
        runCatching { BindToLicensingServiceFingerprint.method.returnEarly() }
        runCatching { InitiateFreshLicensingServiceConnectionFingerprint.method.returnEarly() }
        runCatching { ScheduleRepeatedLicenseCheckFingerprint.method.returnEarly() }

        // Error / paywall UI that also schedules shutdown
        runCatching { HandleErrorFingerprint.method.returnEarly() }
        runCatching { ProcessResponseFingerprint.method.returnEarly() }
        runCatching { StartPaywallActivityFingerprint.method.returnEarly() }
        runCatching { StartErrorDialogActivityFingerprint.method.returnEarly() }

        // Critical: blocks 0x7530 ms delayed System.exit(0)
        runCatching { ScheduleAppShutdownFingerprint.method.returnEarly() }

        // Local gate used by other paths
        runCatching { IsLocalCheckPassedFingerprint.method.returnEarly(true) }

        // Optional integrity / startup launcher if present on this build
        runCatching { SignatureVerifyIntegrityFingerprint.method.returnEarly() }
        runCatching { StartupLauncherFingerprint.method.returnEarly() }
    }
}
