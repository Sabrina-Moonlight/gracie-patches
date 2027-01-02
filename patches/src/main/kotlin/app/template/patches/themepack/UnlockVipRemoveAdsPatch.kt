package app.template.patches.themepack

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

private val THEMEPACK = Compatibility(
    name = "ThemePack Icon Changer",
    packageName = "com.iconchanger.widget.theme.shortcut",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x7C4DFF,
    targets = listOf(AppTarget(version = "1.0.0.4458")),
)

// --- VIP core: Lbr/f;->a()Z ---

private object ThemepackVipGateFingerprint : Fingerprint(
    definingClass = "Lbr/f;",
    name = "a",
    isStatic = true,
    returnType = "Z",
    parameters = emptyList(),
)

// --- PairIP LicenseClient ---

private const val LICENSE_CLIENT = "Lcom/pairip/licensecheck/LicenseClient;"

private object ThemepackPairipCheckLicenseFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "checkLicense",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("Cannot check license with null context."),
)

private object ThemepackPairipInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
)

private object ThemepackPairipScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = emptyList(),
)

private object ThemepackPairipIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "isLocalCheckPassed",
    isStatic = true,
    returnType = "Z",
    parameters = emptyList(),
)

private object ThemepackPairipBindToLicensingServiceFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "bindToLicensingService",
    returnType = "V",
    parameters = listOf("Z"),
)

private object ThemepackPairipProcessResponseFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "processResponse",
    returnType = "V",
    parameters = listOf("I", "Landroid/os/Bundle;"),
)

private object ThemepackPairipHandleErrorFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "handleError",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/LicenseCheckException;"),
)

private object ThemepackPairipStartPaywallFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "startPaywallActivity",
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;"),
)

private object ThemepackPairipStartErrorDialogFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "startErrorDialogActivity",
    returnType = "V",
    parameters = emptyList(),
)

/** Blocks any LicenseActivity launch (paywall / error dialog). */
private object ThemepackPairipStartLicenseActivityFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "startLicenseActivity",
    returnType = "V",
    parameters = listOf("Landroid/content/Intent;"),
    strings = listOf("Failed to start license activity: "),
)

/**
 * Local installer check: PairIP requires InstallSourceInfo installer == com.android.vending.
 * SpoofInstallSource is best-effort; force true so license path never treats sideload as fail.
 */
private object ThemepackPairipPerformLocalInstallerCheckFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "performLocalInstallerCheck",
    returnType = "Z",
    parameters = emptyList(),
    strings = listOf("Local install check failed due to wrong installer."),
)

private object ThemepackPairipInitiateFreshConnectionFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "initiateFreshLicensingServiceConnection",
    returnType = "V",
    parameters = listOf("Z"),
)

// --- PairIP SignatureCheck ---

private object ThemepackSignatureVerifyIntegrityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    name = "verifyIntegrity",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("Signature check ok"),
)

private object ThemepackSignatureVerifyMatchesFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    name = "verifySignatureMatches",
    isStatic = true,
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;"),
)

// --- LicenseActivity: if it still opens, finish immediately ---

private object ThemepackLicenseActivityOnStartFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseActivity;",
    name = "onStart",
    returnType = "V",
    parameters = emptyList(),
    strings = listOf("Couldn't process license activity correctly."),
)

private object ThemepackLicenseActivityShowPaywallFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseActivity;",
    name = "showPaywallAndCloseApp",
    returnType = "V",
    parameters = emptyList(),
    strings = listOf("paywallintent"),
)

private object ThemepackLicenseActivityShowErrorFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseActivity;",
    name = "showErrorDialog",
    returnType = "V",
    parameters = emptyList(),
)

// --- Ads ---

private object ThemepackOlaexShowRewarded1Fingerprint : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAds;",
    name = "showRewardedAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
)

private object ThemepackOlaexShowRewarded2Fingerprint : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAds;",
    name = "showRewardedAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
)

private object ThemepackOlaexManagerShowAd1Fingerprint : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAdManager;",
    name = "showAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
)

private object ThemepackOlaexManagerShowAd2Fingerprint : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAdManager;",
    name = "showAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
)

private object ThemepackMobileAdsInit1Fingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/ads/MobileAds;",
    name = "initialize",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

private object ThemepackMobileAdsInit2Fingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/ads/MobileAds;",
    name = "initialize",
    isStatic = true,
    returnType = "V",
    parameters = listOf(
        "Landroid/content/Context;",
        "Lcom/google/android/gms/ads/initialization/OnInitializationCompleteListener;",
    ),
)

private object ThemepackLockIsLockFingerprint : Fingerprint(
    definingClass = "Lcom/iconchanger/shortcut/common/model/Lock;",
    name = "isLock",
    returnType = "Z",
    parameters = emptyList(),
)

@Suppress("unused")
val unlockVipRemoveAdsPatch = bytecodePatch(
    name = "Unlock VIP and remove ads",
    description = "Unlocks ThemePack VIP, bypasses PairIP (license, local installer check, " +
        "signature, LicenseActivity paywall), spoofs Play install source, blocks Olaex/MobileAds. " +
        "Local entitlement only.",
) {
    compatibleWith(THEMEPACK)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // VIP: always entitled
        ThemepackVipGateFingerprint.method.returnEarly(true)

        runCatching { ThemepackLockIsLockFingerprint.method.returnEarly(false) }

        // PairIP — hard kill of license path + paywall UI
        if (classDefByOrNull(LICENSE_CLIENT) != null) {
            ThemepackPairipCheckLicenseFingerprint.method.returnEarly()
            runCatching { ThemepackPairipInitializeLicenseCheckFingerprint.method.returnEarly() }
            runCatching { ThemepackPairipScheduleAppShutdownFingerprint.method.returnEarly() }
            runCatching { ThemepackPairipBindToLicensingServiceFingerprint.method.returnEarly() }
            runCatching { ThemepackPairipProcessResponseFingerprint.method.returnEarly() }
            runCatching { ThemepackPairipHandleErrorFingerprint.method.returnEarly() }
            runCatching { ThemepackPairipStartPaywallFingerprint.method.returnEarly() }
            runCatching { ThemepackPairipStartErrorDialogFingerprint.method.returnEarly() }
            runCatching { ThemepackPairipStartLicenseActivityFingerprint.method.returnEarly() }
            runCatching { ThemepackPairipInitiateFreshConnectionFingerprint.method.returnEarly() }
            runCatching {
                ThemepackPairipIsLocalCheckPassedFingerprint.method.addInstructions(
                    0,
                    """
                        const/4 v0, 0x1
                        return v0
                    """,
                )
            }
            // Critical: local installer check must pass even if InstallSource spoof misses a path
            runCatching {
                ThemepackPairipPerformLocalInstallerCheckFingerprint.method.addInstructions(
                    0,
                    """
                        const/4 v0, 0x1
                        return v0
                    """,
                )
            }
        }

        runCatching { ThemepackSignatureVerifyIntegrityFingerprint.method.returnEarly() }
        runCatching {
            ThemepackSignatureVerifyMatchesFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """,
            )
        }

        // If LicenseActivity still starts, finish immediately (no Play paywall)
        runCatching {
            ThemepackLicenseActivityOnStartFingerprint.method.addInstructions(
                0,
                """
                    invoke-virtual {p0}, Lcom/pairip/licensecheck/LicenseActivity;->finish()V
                    return-void
                """,
            )
        }
        runCatching { ThemepackLicenseActivityShowPaywallFingerprint.method.returnEarly() }
        runCatching { ThemepackLicenseActivityShowErrorFingerprint.method.returnEarly() }

        // Ads
        runCatching { ThemepackOlaexShowRewarded1Fingerprint.method.returnEarly() }
        runCatching { ThemepackOlaexShowRewarded2Fingerprint.method.returnEarly() }
        runCatching { ThemepackOlaexManagerShowAd1Fingerprint.method.returnEarly() }
        runCatching { ThemepackOlaexManagerShowAd2Fingerprint.method.returnEarly() }
        runCatching { ThemepackMobileAdsInit1Fingerprint.method.returnEarly() }
        runCatching { ThemepackMobileAdsInit2Fingerprint.method.returnEarly() }
    }
}
