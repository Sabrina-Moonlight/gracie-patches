package app.template.patches.shapelywidgets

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
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * Shape Widgets — com.shapely.widgets
 * APK: versionName 1.4.1, versionCode 21, minSdk 32.
 * Native Compose + BillingClient. ProState = Lsb/b0 (isPro = field a).
 * SKU: shapely_pro. PairIP Application + LicenseClient.
 * No display ads (AD_ID only).
 */
private val SHAPELY_WIDGETS = Compatibility(
    name = "Shape Widgets",
    packageName = "com.shapely.widgets",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x7C4DFF,
    targets = listOf(
        AppTarget(version = "1.4.1", versionCode = 21, minSdk = 32),
    ),
)

// --- ProState (Lsb/b0): isPro is constructor p1 / field a ---

/**
 * ProState constructor — force isPro=true on every new instance
 * so cold start and updates stay unlocked.
 */
private object ShapelyProStateCtorFingerprint : Fingerprint(
    definingClass = "Lsb/b0;",
    name = "<init>",
    returnType = "V",
    parameters = listOf(
        "Z",
        "Ljava/lang/String;",
        "Z",
        "Z",
        "Z",
        "Z",
        "Z",
        "Z",
    ),
)

/**
 * ProState.copy (static a) — mask bit 0x1 keeps isPro from original;
 * force true at entry so copy cannot clear pro.
 */
private object ShapelyProStateCopyFingerprint : Fingerprint(
    definingClass = "Lsb/b0;",
    name = "a",
    returnType = "Lsb/b0;",
    parameters = listOf(
        "Lsb/b0;",
        "Z",
        "Ljava/lang/String;",
        "Z",
        "Z",
        "Z",
        "Z",
        "Z",
        "I",
    ),
    isStatic = true,
)

// --- PairIP ---

private object ShapelyPairipCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    isStatic = true,
)

private object ShapelyPairipIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = true,
)

private object ShapelyPairipScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = emptyList(),
)

private object ShapelyPairipStartPaywallActivityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "startPaywallActivity",
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;"),
)

private object ShapelyPairipProcessResponseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "processResponse",
    returnType = "V",
    parameters = listOf("I", "Landroid/os/Bundle;"),
)

private object ShapelyPairipHandleErrorFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "handleError",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/LicenseCheckException;"),
)

private object ShapelyPairipBindToLicensingServiceFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "bindToLicensingService",
    returnType = "V",
    parameters = listOf("Z"),
)

private object ShapelyPairipInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
)

// --- Analytics soft ---

private object ShapelyAppMeasurementLogEventFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/measurement/AppMeasurement;",
    name = "logEventInternal",
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Landroid/os/Bundle;",
    ),
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium",
    description = "Unlocks Shape Widgets Pro (shapely_pro), bypasses PairIP, and soft-disables analytics. No banner ads in this build.",
    default = true,
) {
    compatibleWith(SHAPELY_WIDGETS)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // PairIP — keep app open (same pattern as Glassify)
        runCatching { ShapelyPairipCheckLicenseFingerprint.method.returnEarly() }
        runCatching { ShapelyPairipInitializeLicenseCheckFingerprint.method.returnEarly() }
        runCatching { ShapelyPairipScheduleAppShutdownFingerprint.method.returnEarly() }
        runCatching { ShapelyPairipBindToLicensingServiceFingerprint.method.returnEarly() }
        runCatching { ShapelyPairipHandleErrorFingerprint.method.returnEarly() }
        runCatching { ShapelyPairipStartPaywallActivityFingerprint.method.returnEarly() }
        runCatching { ShapelyPairipProcessResponseFingerprint.method.returnEarly() }
        runCatching {
            ShapelyPairipIsLocalCheckPassedFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """,
            )
        }

        // ProState constructor: p1 = isPro → force true before field store
        ShapelyProStateCtorFingerprint.method.addInstructions(
            0,
            """
                const/4 p1, 0x1
            """,
        )

        // ProState.copy: p1 = isPro argument → force true so updates stay pro
        ShapelyProStateCopyFingerprint.method.addInstructions(
            0,
            """
                const/4 p1, 0x1
            """,
        )

        // Analytics
        runCatching { ShapelyAppMeasurementLogEventFingerprint.method.returnEarly() }
    }
}
