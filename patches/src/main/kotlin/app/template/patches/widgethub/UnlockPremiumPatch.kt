package app.template.patches.widgethub

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch

/**
 * WidgetHub — com.yooashu.widgethub
 * versionName 1.5 / versionCode 14 / minSdk 24
 *
 * Unlock premium (LIFETIME path via e7.f / e7.h gates), remove PairIP license checks.
 * No ad SDKs in this build.
 */
private val WIDGETHUB = Compatibility(
    name = "WidgetHub",
    packageName = "com.yooashu.widgethub",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x4CAF50,
    targets = listOf(
        AppTarget(version = "1.5", versionCode = 14, minSdk = 24),
    ),
)

// --- Premium gates (e7 package, confirmed smali 1.5/vc14) ---

/**
 * e7.f.a()Z — main premium entitlement.
 * Returns true when plan != NONE or grace period still active.
 */
private object WidgetHubIsPremiumFingerprint : Fingerprint(
    definingClass = "Le7/f;",
    name = "a",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = true,
)

/**
 * e7.h.a()Z — PremiumState.hasPlan (plan != NONE).
 */
private object WidgetHubPremiumStateHasPlanFingerprint : Fingerprint(
    definingClass = "Le7/h;",
    name = "a",
    returnType = "Z",
    parameters = emptyList(),
)

/**
 * e7.f.d()Z — lapsed / locked after grace. Force false so widgets stay unlocked.
 */
private object WidgetHubIsLapsedFingerprint : Fingerprint(
    definingClass = "Le7/f;",
    name = "d",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = true,
)

/**
 * e7.f.b(I)Z — per-widget lock when lapsed. Force false.
 */
private object WidgetHubWidgetLockedFingerprint : Fingerprint(
    definingClass = "Le7/f;",
    name = "b",
    returnType = "Z",
    parameters = listOf("I"),
    isStatic = true,
)

// --- PairIP ---

private object WidgetHubPairipCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    isStatic = true,
    strings = listOf("Cannot check license with null context."),
)

private object WidgetHubPairipInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
)

private object WidgetHubPairipScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = emptyList(),
)

private object WidgetHubPairipBindToLicensingServiceFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "bindToLicensingService",
    returnType = "V",
    parameters = listOf("Z"),
    strings = listOf("Connecting to the main licensing service..."),
)

private object WidgetHubPairipIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = true,
)

private object WidgetHubPairipProcessResponseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "processResponse",
    returnType = "V",
    parameters = listOf("I", "Landroid/os/Bundle;"),
)

private object WidgetHubPairipHandleErrorFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "handleError",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/LicenseCheckException;"),
)

val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium and remove PairIP",
    description = "Unlocks premium (lifetime entitlement via client gates), disables PairIP license checks and delayed shutdown. No ad SDKs in this build.",
    default = true,
) {
    compatibleWith(WIDGETHUB)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // PairIP — soft-fail each
        runCatching { WidgetHubPairipCheckLicenseFingerprint.method.returnEarly() }
        runCatching { WidgetHubPairipInitializeLicenseCheckFingerprint.method.returnEarly() }
        runCatching { WidgetHubPairipScheduleAppShutdownFingerprint.method.returnEarly() }
        runCatching { WidgetHubPairipBindToLicensingServiceFingerprint.method.returnEarly() }
        runCatching { WidgetHubPairipProcessResponseFingerprint.method.returnEarly() }
        runCatching { WidgetHubPairipHandleErrorFingerprint.method.returnEarly() }
        runCatching {
            WidgetHubPairipIsLocalCheckPassedFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """,
            )
        }

        // Premium entitlement always true
        WidgetHubIsPremiumFingerprint.method.returnEarly(true)
        WidgetHubPremiumStateHasPlanFingerprint.method.returnEarly(true)

        // Lapsed / per-widget lock never active
        WidgetHubIsLapsedFingerprint.method.returnEarly(false)
        WidgetHubWidgetLockedFingerprint.method.returnEarly(false)
    }
}
