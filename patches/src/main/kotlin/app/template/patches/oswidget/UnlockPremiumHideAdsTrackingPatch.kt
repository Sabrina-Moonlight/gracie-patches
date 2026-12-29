package app.template.patches.oswidget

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

private val OS_WIDGET = Compatibility(
    name = "OS Widget",
    packageName = "com.oswidget.app",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x2196F3,
    targets = listOf(AppTarget(version = "1.1.11")),
)

/**
 * o29.f()Z — reads SharedPreferences "oswidget_entitlement" key "premium".
 * Confirmed smali Lo29; string "premium" + getBoolean. Returning true unlocks
 * premium widgets and gates that consult entitlement.
 */
private object OsWidgetIsPremiumFingerprint : Fingerprint(
    definingClass = "Lo29;",
    name = "f",
    returnType = "Z",
    parameters = listOf(),
    strings = listOf("premium"),
)

/**
 * ez3.b()Lcc0; — starts RewardedAd load (ad unit ca-app-pub-.../1351221947).
 * Early return null stops rewarded load; callers must handle null.
 * Confirmed via string "Rewarded not loaded" / load path in same class tree.
 */
private object OsWidgetRewardedLoadFingerprint : Fingerprint(
    definingClass = "Lez3;",
    name = "b",
    returnType = "Lcc0;",
    parameters = listOf(),
)

/**
 * vw6.h(Context, String, String, Bundle)V — reflective Firebase/AppMeasurement
 * logEventInternal. Early return drops analytics events.
 */
private object OsWidgetFirebaseLogEventFingerprint : Fingerprint(
    definingClass = "Lvw6;",
    name = "h",
    returnType = "V",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Landroid/os/Bundle;",
    ),
)

/** PairIP LicenseClient.checkLicense(Context)V — entry from attachBaseContext. */
private object OsWidgetPairipCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("Cannot check license with null context."),
)

/** PairIP LicenseClient.initializeLicenseCheck()V. */
private object OsWidgetPairipInitLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = listOf(),
)

/** PairIP delayed System.exit path. */
private object OsWidgetPairipScheduleShutdownFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = listOf(),
)

@Suppress("unused")
val unlockPremiumHideAdsTrackingPatch = bytecodePatch(
    name = "Unlock premium, hide ads, disable tracking",
    description = "Unlocks premium, hides ads, and turns off analytics tracking.",
    default = true,
) {
    compatibleWith(OS_WIDGET)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // Premium entitlement always on
        OsWidgetIsPremiumFingerprint.method.returnEarly(true)

        // Stop rewarded ad network load but still return a real cc0
        // so callers (t4) never NPE on null. Confirmed: t4 does cc0VarB.F(this).
        runCatching {
            OsWidgetRewardedLoadFingerprint.method.addInstructions(
                0,
                """
                    invoke-static {}, Lu38;->a()Lcc0;
                    move-result-object v0
                    return-object v0
                """,
            )
        }

        // Firebase / AppMeasurement logEvent path off
        runCatching {
            OsWidgetFirebaseLogEventFingerprint.method.returnEarly()
        }

        // PairIP license + delayed exit
        OsWidgetPairipCheckLicenseFingerprint.method.returnEarly()
        runCatching { OsWidgetPairipInitLicenseFingerprint.method.returnEarly() }
        runCatching { OsWidgetPairipScheduleShutdownFingerprint.method.returnEarly() }
    }
}
