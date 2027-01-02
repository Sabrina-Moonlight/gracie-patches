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
 * Force Lifetime plan in PremiumState, entitlement gates true, PairIP off.
 * Settings shows Lifetime; PRO widgets unlock.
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

// --- Premium gates ---

private object WidgetHubIsPremiumFingerprint : Fingerprint(
    definingClass = "Le7/f;",
    name = "a",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = true,
)

private object WidgetHubPremiumStateHasPlanFingerprint : Fingerprint(
    definingClass = "Le7/h;",
    name = "a",
    returnType = "Z",
    parameters = emptyList(),
)

private object WidgetHubIsLapsedFingerprint : Fingerprint(
    definingClass = "Le7/f;",
    name = "d",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = true,
)

private object WidgetHubWidgetLockedFingerprint : Fingerprint(
    definingClass = "Le7/f;",
    name = "b",
    returnType = "Z",
    parameters = listOf("I"),
    isStatic = true,
)

/**
 * e7.h.<init>(g, Z, Z, Z) — force plan = LIFETIME (e7.g.h).
 */
private object WidgetHubPremiumStateCtorFingerprint : Fingerprint(
    definingClass = "Le7/h;",
    name = "<init>",
    returnType = "V",
    parameters = listOf("Le7/g;", "Z", "Z", "Z"),
    strings = listOf("plan"),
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
    description = "Forces Lifetime premium state and entitlement gates, disables PairIP license checks and delayed shutdown. PRO widgets unlock; Settings shows Lifetime.",
    default = true,
) {
    compatibleWith(WIDGETHUB)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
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

        WidgetHubIsPremiumFingerprint.method.returnEarly(true)
        WidgetHubPremiumStateHasPlanFingerprint.method.returnEarly(true)
        WidgetHubIsLapsedFingerprint.method.returnEarly(false)
        WidgetHubWidgetLockedFingerprint.method.returnEarly(false)

        // Force plan = LIFETIME so Settings is not "Free"
        WidgetHubPremiumStateCtorFingerprint.method.addInstructions(
            0,
            """
                sget-object p1, Le7/g;->h:Le7/g;
                const/4 p2, 0x1
                const/4 p3, 0x0
                const/4 p4, 0x1
            """,
        )
    }
}
