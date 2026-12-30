package app.template.patches.widgetwand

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
 * WidgetWand — com.mazzestudios.widgetwand
 * versionName 1.0.0, versionCode 21, minSdk 26.
 *
 * Layers:
 * - Pro gate u7.b.d(Context)Z always true
 * - Cold-start: checkLicense writes device_prefs.pro_active=true then returns
 * - PairIP paths disabled + isLocalCheckPassed true
 * - Spoof install source, signature, cert (dependsOn)
 * No ads layer in this build.
 */

private val WIDGETWAND = Compatibility(
    name = "WidgetWand",
    packageName = "com.mazzestudios.widgetwand",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x7C4DFF,
    targets = listOf(
        AppTarget(version = "1.0.0", versionCode = 21, minSdk = 26),
    ),
)

private const val LICENSE = "Lcom/pairip/licensecheck/LicenseClient;"

private object WidgetWandProGateFingerprint : Fingerprint(
    definingClass = "Lu7/b;",
    name = "d",
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("pro_active"),
    isStatic = true,
)

private object WidgetWandCheckLicenseFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("Cannot check license with null context."),
    isStatic = true,
)

private object WidgetWandInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "initializeLicenseCheck",
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "V",
    parameters = emptyList(),
)

private object WidgetWandBindToLicensingServiceFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "bindToLicensingService",
    accessFlags = listOf(AccessFlags.PRIVATE),
    returnType = "V",
    parameters = listOf("Z"),
)

private object WidgetWandProcessResponseFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "processResponse",
    returnType = "V",
    parameters = listOf("I", "Landroid/os/Bundle;"),
)

private object WidgetWandHandleErrorFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "handleError",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/LicenseCheckException;"),
)

private object WidgetWandStartPaywallFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "startPaywallActivity",
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;"),
)

private object WidgetWandStartErrorDialogFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "startErrorDialogActivity",
    returnType = "V",
    parameters = emptyList(),
)

private object WidgetWandInitiateFreshFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "initiateFreshLicensingServiceConnection",
    returnType = "V",
    parameters = listOf("Z"),
)

private object WidgetWandScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = emptyList(),
)

private object WidgetWandScheduleRepeatedLicenseCheckFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "scheduleRepeatedLicenseCheck",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/RepeatedCheckMetadata;"),
)

private object WidgetWandIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium and disable PairIP",
    description = "Unlocks Pro (local pro_active and Pro gate), disables PairIP license checks, and spoofs install source and signature.",
    default = true,
) {
    compatibleWith(WIDGETWAND)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        val proGate = WidgetWandProGateFingerprint.methodOrNull
            ?: error("WidgetWand Pro gate u7.b.d not found")
        proGate.addInstructions(
            0,
            """
                const/4 t0, 0x1
                return t0
            """.trimIndent(),
        )

        WidgetWandCheckLicenseFingerprint.method.addInstructions(
            0,
            """
                if-nez p0, :ww_done
                invoke-virtual {p0}, Landroid/content/Context;->getApplicationContext()Landroid/content/Context;
                move-result-object t0
                if-nez t0, :ww_ctx
                move-object t0, p0
                :ww_ctx
                const-string t1, "device_prefs"
                const/4 t2, 0x0
                invoke-virtual {t0, t1, t2}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
                move-result-object t0
                invoke-interface {t0}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences${'$'}Editor;
                move-result-object t0
                const-string t1, "pro_active"
                const/4 t2, 0x1
                invoke-interface {t0, t1, t2}, Landroid/content/SharedPreferences${'$'}Editor;->putBoolean(Ljava/lang/String;Z)Landroid/content/SharedPreferences${'$'}Editor;
                move-result-object t0
                invoke-interface {t0}, Landroid/content/SharedPreferences${'$'}Editor;->apply()V
                :ww_done
                return-void
            """.trimIndent(),
        )

        runCatching { WidgetWandInitializeLicenseCheckFingerprint.method.returnEarly() }
        runCatching { WidgetWandBindToLicensingServiceFingerprint.method.returnEarly() }
        runCatching { WidgetWandProcessResponseFingerprint.method.returnEarly() }
        runCatching { WidgetWandHandleErrorFingerprint.method.returnEarly() }
        runCatching { WidgetWandStartPaywallFingerprint.method.returnEarly() }
        runCatching { WidgetWandStartErrorDialogFingerprint.method.returnEarly() }
        runCatching { WidgetWandInitiateFreshFingerprint.method.returnEarly() }
        runCatching { WidgetWandScheduleAppShutdownFingerprint.method.returnEarly() }
        runCatching { WidgetWandScheduleRepeatedLicenseCheckFingerprint.method.returnEarly() }
        runCatching {
            WidgetWandIsLocalCheckPassedFingerprint.method.addInstructions(
                0,
                """
                    const/4 t0, 0x1
                    return t0
                """.trimIndent(),
            )
        }
    }
}
