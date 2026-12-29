package app.template.patches.orientationcontrol

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.firebase.spoofFirebaseCertHashPatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch

private val ORIENTATION_CONTROL = Compatibility(
    name = "Orientation Control",
    packageName = "net.mm2d.android.orientationfaker",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x2196F3,
    targets = listOf(AppTarget(version = "7.11.2")),
)

/**
 * f6.a() — reads PREF_KEY_CAN_REQUEST_ADS_BOOLEAN.
 * Only this method is public final Z() with that string (m() is V and also has the string).
 */
private object OrientationCanRequestAdsFingerprint : Fingerprint(
    definingClass = "Lf6;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    strings = listOf("PREF_KEY_CAN_REQUEST_ADS_BOOLEAN"),
)

/**
 * f6.j(Context, I, String, m6) — public static (not final). Builds AdBanner.
 * Unique static method returning Lm5; with this signature in Lf6.
 * Use isStatic (not accessFlags) per kit docs.
 */
private object OrientationMakeAdBannerFingerprint : Fingerprint(
    definingClass = "Lf6;",
    name = "j",
    isStatic = true,
    returnType = "Lm5;",
    parameters = listOf(
        "Landroid/content/Context;",
        "I",
        "Ljava/lang/String;",
        "Lm6;",
    ),
)

/**
 * FirebaseAnalytics.a(String, Bundle) — only public final a with this signature.
 */
private object OrientationFirebaseLogEventFingerprint : Fingerprint(
    definingClass = "Lcom/google/firebase/analytics/FirebaseAnalytics;",
    name = "a",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Landroid/os/Bundle;"),
)

@Suppress("unused")
val disableAdsAndTrackingPatch = bytecodePatch(
    name = "Hide ads and disable tracking",
    description = "Hides ads and turns off analytics tracking.",
    default = true,
) {
    compatibleWith(ORIENTATION_CONTROL)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        OrientationCanRequestAdsFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """,
        )

        OrientationMakeAdBannerFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return-object v0
            """,
        )

        OrientationFirebaseLogEventFingerprint.method.returnEarly()
    }
}
