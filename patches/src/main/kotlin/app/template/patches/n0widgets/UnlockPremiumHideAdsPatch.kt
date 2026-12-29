package app.template.patches.n0widgets

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.firebase.spoofFirebaseCertHashPatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch

private val N0_WIDGETS = Compatibility(
    name = "N0 Widgets",
    packageName = "com.n0white.n0widgets",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x2196F3,
    targets = listOf(AppTarget(version = "3.4.1")),
)

// --- Premium (AppSettingsRepository) ---
// Confirmed smali classes3 version 3.4.1 / versionCode 125:
// isPremiumSync()Z reads SharedPreferences "premium_prefs" / "is_premium".
// isPremium Flow (map$34) also calls isPremiumSync() — one hard patch covers both.

/** isPremiumSync()Z — sync gate used by UI and by isPremium Flow map$34. */
private object N0WidgetsIsPremiumSyncFingerprint : Fingerprint(
    definingClass = "Lcom/n0white/n0widgets/data/AppSettingsRepository;",
    name = "isPremiumSync",
    returnType = "Z",
    parameters = emptyList(),
    strings = listOf("premium_prefs", "is_premium"),
)

// --- PairIP (LicenseClient) — soft-fail each; Application is PairIP ---
// Confirmed: public static checkLicense(Context)V, public initializeLicenseCheck()V,
// private scheduleAppShutdown()V, private bindToLicensingService(Z)V, etc.

private object N0WidgetsPairipCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("Cannot check license with null context."),
)

private object N0WidgetsPairipInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
)

private object N0WidgetsPairipScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = emptyList(),
)

private object N0WidgetsPairipBindToLicensingServiceFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "bindToLicensingService",
    returnType = "V",
    parameters = listOf("Z"),
    strings = listOf("Connecting to the main licensing service..."),
)

private object N0WidgetsPairipHandleErrorFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "handleError",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/LicenseCheckException;"),
)

private object N0WidgetsPairipProcessResponseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "processResponse",
    returnType = "V",
    parameters = listOf("I", "Landroid/os/Bundle;"),
)

private object N0WidgetsPairipStartPaywallActivityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "startPaywallActivity",
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;"),
)

private object N0WidgetsPairipStartErrorDialogActivityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "startErrorDialogActivity",
    returnType = "V",
    parameters = emptyList(),
)

private object N0WidgetsPairipIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
)

private object N0WidgetsPairipInitiateFreshConnectionFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initiateFreshLicensingServiceConnection",
    returnType = "V",
    parameters = listOf("Z"),
)

@Suppress("unused")
val unlockPremiumHideAdsPatch = bytecodePatch(
    name = "Unlock premium and hide ads",
    description = "Unlocks premium, removes ads, and bypasses PairIP license checks.",
    default = true,
) {
    compatibleWith(N0_WIDGETS)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // PairIP — soft-fail (methods confirmed on this build)
        runCatching { N0WidgetsPairipCheckLicenseFingerprint.method.returnEarly() }
        runCatching { N0WidgetsPairipInitializeLicenseCheckFingerprint.method.returnEarly() }
        runCatching { N0WidgetsPairipScheduleAppShutdownFingerprint.method.returnEarly() }
        runCatching { N0WidgetsPairipBindToLicensingServiceFingerprint.method.returnEarly() }
        runCatching { N0WidgetsPairipHandleErrorFingerprint.method.returnEarly() }
        runCatching { N0WidgetsPairipProcessResponseFingerprint.method.returnEarly() }
        runCatching { N0WidgetsPairipStartPaywallActivityFingerprint.method.returnEarly() }
        runCatching { N0WidgetsPairipStartErrorDialogActivityFingerprint.method.returnEarly() }
        runCatching { N0WidgetsPairipInitiateFreshConnectionFingerprint.method.returnEarly() }
        runCatching {
            N0WidgetsPairipIsLocalCheckPassedFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """,
            )
        }

        // Premium — hard: isPremiumSync always true (also feeds isPremium Flow via map$34)
        N0WidgetsIsPremiumSyncFingerprint.method.returnEarly(true)
    }
}
