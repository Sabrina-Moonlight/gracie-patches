package app.template.patches.wigebox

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
 * Widgets Hub - Capsule (capsule.wigebox.widgets)
 * Confirmed APK: versionName 1.0.3, versionCode 103, minSdk 32.
 * Native Compose + BillingClient. PairIP Application wraps DdApp.
 * Premium = Monetize.getPremium + LicenseGate.isValid + Billing SKU premium_unlock.
 * Fingerprints matched against smali of this build only.
 */
private val WIGEBOX = Compatibility(
    name = "Widgets Hub - Capsule",
    packageName = "capsule.wigebox.widgets",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x7C4DFF,
    targets = listOf(
        AppTarget(version = "1.0.3", versionCode = 103, minSdk = 32),
    ),
)

// --- Premium / license (smali confirmed this build) ---

/** Monetize.getPremium()Z — Compose state gate used by locked() and UI. */
private object WigeboxGetPremiumFingerprint : Fingerprint(
    definingClass = "Lcom/droiddecor/widgets/data/Monetize;",
    name = "getPremium",
    returnType = "Z",
    parameters = emptyList(),
)

/** Monetize.locked(String)Z — content lock when !premium. Force unlocked. */
private object WigeboxLockedFingerprint : Fingerprint(
    definingClass = "Lcom/droiddecor/widgets/data/Monetize;",
    name = "locked",
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;"),
)

/**
 * Monetize.setPremiumFromPlay(Context, Z, String)V
 * Force owned=true (p2) so prefs play_owned + recompute set premium.
 * Args: p0=this, p1=Context, p2=boolean, p3=orderId. .locals 2.
 */
private object WigeboxSetPremiumFromPlayFingerprint : Fingerprint(
    definingClass = "Lcom/droiddecor/widgets/data/Monetize;",
    name = "setPremiumFromPlay",
    returnType = "V",
    parameters = listOf(
        "Landroid/content/Context;",
        "Z",
        "Ljava/lang/String;",
    ),
    strings = listOf("play_owned", "play_checked", "play_order"),
)

/** LicenseGate.isValid(Context)Z — LVL / piracy gate (prefs dd_license state). */
private object WigeboxLicenseIsValidFingerprint : Fingerprint(
    definingClass = "Lcom/droiddecor/widgets/license/LicenseGate;",
    name = "isValid",
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
)

/** Monetize.getOpenPremium()Z — paywall open flag; keep false so UI does not push buy. */
private object WigeboxGetOpenPremiumFingerprint : Fingerprint(
    definingClass = "Lcom/droiddecor/widgets/data/Monetize;",
    name = "getOpenPremium",
    returnType = "Z",
    parameters = emptyList(),
)

// --- PairIP (LicenseClient) — soft-fail each; soft-fail each ---

private object WigeboxPairipCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

private object WigeboxPairipInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
)

private object WigeboxPairipScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = emptyList(),
)

private object WigeboxPairipIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
)

private object WigeboxPairipBindToLicensingServiceFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "bindToLicensingService",
    returnType = "V",
    parameters = listOf("Z"),
)

private object WigeboxPairipHandleErrorFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "handleError",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/LicenseCheckException;"),
)

private object WigeboxPairipStartPaywallActivityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "startPaywallActivity",
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;"),
)

private object WigeboxPairipProcessResponseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "processResponse",
    returnType = "V",
    parameters = listOf("I", "Landroid/os/Bundle;"),
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium",
    description = "Unlocks premium (Monetize + LicenseGate + Billing ownership path), bypasses PairIP, and keeps the paywall from forcing purchase.",
    default = true,
) {
    compatibleWith(WIGEBOX)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // PairIP — all soft-fail (present on this build; do not hard-fail Morphe match)
        runCatching { WigeboxPairipCheckLicenseFingerprint.method.returnEarly() }
        runCatching { WigeboxPairipInitializeLicenseCheckFingerprint.method.returnEarly() }
        runCatching { WigeboxPairipScheduleAppShutdownFingerprint.method.returnEarly() }
        runCatching {
            WigeboxPairipIsLocalCheckPassedFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """,
            )
        }
        runCatching { WigeboxPairipBindToLicensingServiceFingerprint.method.returnEarly() }
        runCatching { WigeboxPairipHandleErrorFingerprint.method.returnEarly() }
        runCatching { WigeboxPairipStartPaywallActivityFingerprint.method.returnEarly() }
        runCatching { WigeboxPairipProcessResponseFingerprint.method.returnEarly() }

        // Premium gates (hard — classes confirmed in this APK)
        WigeboxGetPremiumFingerprint.method.returnEarly(true)
        WigeboxLockedFingerprint.method.returnEarly(false)
        WigeboxLicenseIsValidFingerprint.method.returnEarly(true)
        runCatching { WigeboxGetOpenPremiumFingerprint.method.returnEarly(false) }

        // Billing path: force owned=true (p2) whenever setPremiumFromPlay runs; original body continues
        runCatching {
            WigeboxSetPremiumFromPlayFingerprint.method.addInstructions(
                0,
                """
                    const/4 p2, 0x1
                """,
            )
        }
    }
}
