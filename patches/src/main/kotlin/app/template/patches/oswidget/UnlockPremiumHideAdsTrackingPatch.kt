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
 * o29.f()Z — SharedPreferences "oswidget_entitlement" key "premium".
 * Confirmed smali Lo29; string "premium".
 */
private object OsWidgetIsPremiumFingerprint : Fingerprint(
    definingClass = "Lo29;",
    name = "f",
    returnType = "Z",
    parameters = listOf(),
    strings = listOf("premium"),
)

/**
 * ez3.b()Lcc0; — rewarded load. Return empty cc0 without network load.
 */
private object OsWidgetRewardedLoadFingerprint : Fingerprint(
    definingClass = "Lez3;",
    name = "b",
    returnType = "Lcc0;",
    parameters = listOf(),
)

/**
 * vw6.h — reflective AppMeasurement logEventInternal.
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

private object OsWidgetPairipCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("Cannot check license with null context."),
)

private object OsWidgetPairipInitLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = listOf(),
)

private object OsWidgetPairipScheduleShutdownFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = listOf(),
)

/**
 * k98.w(FFF)F — Kotlin coerceIn for floats.
 * Pet screen crashes: max 0.0 < min 1.22e-4 → IllegalArgumentException.
 * Confirmed crash stack + exception string in this method.
 * Replace body: if max < min return min; else normal clamp. Never throws.
 */
private object OsWidgetCoerceFloatFingerprint : Fingerprint(
    definingClass = "Lk98;",
    name = "w",
    isStatic = true,
    returnType = "F",
    parameters = listOf("F", "F", "F"),
    strings = listOf("Cannot coerce value to an empty range: maximum "),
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
        OsWidgetIsPremiumFingerprint.method.returnEarly(true)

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

        runCatching {
            OsWidgetFirebaseLogEventFingerprint.method.returnEarly()
        }

        OsWidgetPairipCheckLicenseFingerprint.method.returnEarly()
        runCatching { OsWidgetPairipInitLicenseFingerprint.method.returnEarly() }
        runCatching { OsWidgetPairipScheduleShutdownFingerprint.method.returnEarly() }

        // Pet (and any UI) coerceIn: never throw on inverted range
        OsWidgetCoerceFloatFingerprint.method.addInstructions(
            0,
            """
                cmpl-float v0, p1, p2
                if-gtz v0, :swap_ok
                return p1
                :swap_ok
                cmpg-float v0, p0, p1
                if-gez v0, :hi
                return p1
                :hi
                cmpl-float v0, p0, p2
                if-lez v0, :mid
                return p2
                :mid
                return p0
            """,
        )
    }
}
