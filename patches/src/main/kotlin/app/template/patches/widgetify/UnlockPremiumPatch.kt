package app.template.patches.widgetify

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
 * Widgetify — com.mayone.widgetify
 * versionName 1.1.9, versionCode 34, minSdk 32.
 *
 * Unlock VIP (UserSession.isVip / prefs is_vip), disable ads (AdsConfig.canShowAds),
 * bypass PairIP license checks and delayed shutdown, spoof installer/signature.
 *
 * Local VIP + ad gate only. Server-validated features may still be limited.
 */

private val WIDGETIFY = Compatibility(
    name = "Widgetify",
    packageName = "com.mayone.widgetify",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x7E57C2,
    targets = listOf(
        AppTarget(version = "1.1.9", versionCode = 34, minSdk = 32),
    ),
)

private const val LICENSE_CLIENT = "Lcom/pairip/licensecheck/LicenseClient;"
private const val USER_SESSION = "Lcom/mayone/widgetify/data/UserSession;"
private const val ADS_CONFIG = "Lcom/mayone/widgetify/data/ads/AdsConfig;"

// --- VIP ---

private object WidgetifyIsVipFingerprint : Fingerprint(
    definingClass = USER_SESSION,
    name = "isVip",
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("widgetify_user_prefs", "is_vip"),
)

// --- Ads ---

private object WidgetifyCanShowAdsFingerprint : Fingerprint(
    definingClass = ADS_CONFIG,
    name = "canShowAds",
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("context"),
)

private object WidgetifyGetEnableAllAdsFingerprint : Fingerprint(
    definingClass = ADS_CONFIG,
    name = "getEnableAllAds",
    returnType = "Z",
    parameters = emptyList(),
)

private object WidgetifyGetEnableBannerAdFingerprint : Fingerprint(
    definingClass = ADS_CONFIG,
    name = "getEnableBannerAd",
    returnType = "Z",
    parameters = emptyList(),
)

private object WidgetifyGetEnableInterstitialAdFingerprint : Fingerprint(
    definingClass = ADS_CONFIG,
    name = "getEnableInterstitialAd",
    returnType = "Z",
    parameters = emptyList(),
)

private object WidgetifyGetEnableAppOpenAdFingerprint : Fingerprint(
    definingClass = ADS_CONFIG,
    name = "getEnableAppOpenAd",
    returnType = "Z",
    parameters = emptyList(),
)

private object WidgetifyGetEnableRewardedAdFingerprint : Fingerprint(
    definingClass = ADS_CONFIG,
    name = "getEnableRewardedAd",
    returnType = "Z",
    parameters = emptyList(),
)

private object WidgetifyGetEnableNativeAdFingerprint : Fingerprint(
    definingClass = ADS_CONFIG,
    name = "getEnableNativeAd",
    returnType = "Z",
    parameters = emptyList(),
)

// --- PairIP ---

private object WidgetifyPairipCheckLicenseFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    isStatic = true,
    strings = listOf("Cannot check license with null context."),
)

private object WidgetifyPairipInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
)

private object WidgetifyPairipScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = emptyList(),
)

private object WidgetifyPairipIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = true,
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock VIP and remove ads",
    description = "Unlocks Widgetify VIP (local is_vip), blocks ads via canShowAds, " +
        "and bypasses PairIP license checks. Local entitlement only.",
) {
    compatibleWith(WIDGETIFY)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // VIP: always true
        WidgetifyIsVipFingerprint.method.returnEarly(true)

        // Ads: never show
        WidgetifyCanShowAdsFingerprint.method.returnEarly(false)
        runCatching { WidgetifyGetEnableAllAdsFingerprint.method.returnEarly(false) }
        runCatching { WidgetifyGetEnableBannerAdFingerprint.method.returnEarly(false) }
        runCatching { WidgetifyGetEnableInterstitialAdFingerprint.method.returnEarly(false) }
        runCatching { WidgetifyGetEnableAppOpenAdFingerprint.method.returnEarly(false) }
        runCatching { WidgetifyGetEnableRewardedAdFingerprint.method.returnEarly(false) }
        runCatching { WidgetifyGetEnableNativeAdFingerprint.method.returnEarly(false) }

        // PairIP
        if (classDefByOrNull(LICENSE_CLIENT) != null) {
            WidgetifyPairipCheckLicenseFingerprint.method.returnEarly()
            runCatching { WidgetifyPairipInitializeLicenseCheckFingerprint.method.returnEarly() }
            runCatching { WidgetifyPairipScheduleAppShutdownFingerprint.method.returnEarly() }
            runCatching {
                WidgetifyPairipIsLocalCheckPassedFingerprint.method.addInstructions(
                    0,
                    """
                        const/4 v0, 0x1
                        return v0
                    """,
                )
            }
        }
    }
}
