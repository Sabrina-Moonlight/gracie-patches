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
 * f6.a() — reads PREF_KEY_CAN_REQUEST_ADS_BOOLEAN (or UMP consent).
 * Returning false stops every ad request path that gates on this flag.
 * String is unique to this method among public Z() methods in the class.
 */
private object CanRequestAdsFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    strings = listOf("PREF_KEY_CAN_REQUEST_ADS_BOOLEAN"),
)

/**
 * f6.j(Context, int, String, m6) — builds AdBanner for every placement
 * (main / design / settings / each_app / diagnostics). Return null so
 * UI states get adBanner=null and draw nothing.
 */
private object MakeAdBannerFingerprint : Fingerprint(
    definingClass = "Lf6;",
    name = "j",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
    returnType = "Lm5;",
    parameters = listOf(
        "Landroid/content/Context;",
        "I",
        "Ljava/lang/String;",
        "Lm6;",
    ),
)

/**
 * FirebaseAnalytics.a(String, Bundle) — app logs banner_ad_request etc.
 * Nop so ad/analytics events never leave the device.
 */
private object FirebaseLogEventFingerprint : Fingerprint(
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
        // Gate: app must not request ads.
        CanRequestAdsFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """,
        )

        // Banner factory: no AdBanner object → empty ad slots in Compose UI.
        MakeAdBannerFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return-object v0
            """,
        )

        // Drop Firebase Analytics logEvent (banner_ad_request and the rest).
        FirebaseLogEventFingerprint.method.returnEarly()
    }
}
