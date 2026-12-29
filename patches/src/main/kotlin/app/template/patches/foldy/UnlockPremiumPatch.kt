package app.template.patches.foldy

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.addFreeRegisters
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

/**
 * Foldy — app.foldy.widgets
 * versionName 1.0.11, versionCode 12, minSdk 32.
 *
 * Full client unlock in one patch (v9):
 * - Flutter ProRecord: filesDir/foldy/pro.json + filesDir/pro.json cold-start
 * - Native AppSettings: Lcr.n merge put("pro",true); cold-start settings.json
 * - PairIP: checkLicense body + full LicenseClient kill + isLocalCheckPassed
 * - Ads: MobileAds.initialize nop
 * - Shared: cert + installer + signature spoof
 *
 * Product id: foldy_pro
 * ProRecord shape from libapp.so: active + productId (+ optional purchaseDate)
 */
private val FOLDY = Compatibility(
    name = "Foldy",
    packageName = "app.foldy.widgets",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x5C6BC0,
    targets = listOf(
        AppTarget(version = "1.0.11", versionCode = 12, minSdk = 32),
    ),
)

private const val LICENSE = "Lcom/pairip/licensecheck/LicenseClient;"

private object FoldySettingsJsonFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Lorg/json/JSONObject;",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("settings.json"),
    custom = { method, classDef ->
        classDef.type == "Lcr;" && method.name == "n"
    },
)

private object FoldyCheckLicenseFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "checkLicense",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("Cannot check license with null context."),
)

private object FoldyInitLicenseFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
)

private object FoldyBindLicenseFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "bindToLicensingService",
    returnType = "V",
)

private object FoldyStartPaywallFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "startPaywallActivity",
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;"),
)

private object FoldyProcessResponseFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "processResponse",
    returnType = "V",
)

private object FoldyHandleErrorFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "handleError",
    returnType = "V",
)

private object FoldyScheduleShutdownFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "scheduleAppShutdown",
    returnType = "V",
)

private object FoldyStartErrorDialogFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "startErrorDialogActivity",
    returnType = "V",
)

private object FoldyInitiateFreshFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "initiateFreshLicensingServiceConnection",
    returnType = "V",
)

private object FoldyScheduleRepeatedFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "scheduleRepeatedLicenseCheck",
    returnType = "V",
)

private object FoldyIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = LICENSE,
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
)

private object FoldyMobileAdsInitializeFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/ads/MobileAds;",
    name = "initialize",
    returnType = "V",
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium and remove ads",
    description = "Unlocks Foldy Pro (foldy/pro.json + root pro.json + settings.json merge), fully disables PairIP license and shutdown, and blocks MobileAds initialize.",
) {
    compatibleWith(FOLDY)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // A. Native settings.json — merge put("pro", true) on every RETURN_OBJECT
        val settingsMethod = FoldySettingsJsonFingerprint.method
        val returnIndices = settingsMethod.instructions.withIndex()
            .filter { it.value.opcode == Opcode.RETURN_OBJECT }
            .map { it.index }
            .reversed()
        for (i in returnIndices) {
            val insn = settingsMethod.instructions.elementAtOrNull(i) ?: continue
            if (insn !is OneRegisterInstruction) continue
            val reg = insn.registerA
            settingsMethod.addInstructions(
                i,
                """
                const-string v1, "pro"
                const/4 v0, 0x1
                invoke-virtual {v$reg, v1, v0}, Lorg/json/JSONObject;->put(Ljava/lang/String;Z)Lorg/json/JSONObject;
                move-result-object v$reg
                """.trimIndent(),
            )
        }

        // B. Cold start in checkLicense (called from Application.attachBaseContext).
        // Original .locals 2 → expand +4 free registers before inject.
        // Writes:
        //   filesDir/foldy/pro.json
        //   filesDir/pro.json
        //   filesDir/foldy/settings.json  (minimal; read path still merges)
        val (checkLicense, _) = FoldyCheckLicenseFingerprint.method.addFreeRegisters(4)
        checkLicense.addInstructions(
            0,
            """
            if-nez p0, :done
            invoke-virtual {p0}, Landroid/content/Context;->getFilesDir()Ljava/io/File;
            move-result-object v0
            new-instance v1, Ljava/io/File;
            const-string v2, "foldy"
            invoke-direct {v1, v0, v2}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            invoke-virtual {v1}, Ljava/io/File;->mkdirs()Z
            new-instance v3, Ljava/io/File;
            const-string v2, "pro.json"
            invoke-direct {v3, v1, v2}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            const-string v2, "{\"active\":true,\"productId\":\"foldy_pro\",\"purchaseDate\":\"2020-01-01T00:00:00.000Z\"}"
            invoke-static {v3, v2}, Lkt;->p(Ljava/io/File;Ljava/lang/String;)V
            new-instance v3, Ljava/io/File;
            const-string v2, "pro.json"
            invoke-direct {v3, v0, v2}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            const-string v2, "{\"active\":true,\"productId\":\"foldy_pro\",\"purchaseDate\":\"2020-01-01T00:00:00.000Z\"}"
            invoke-static {v3, v2}, Lkt;->p(Ljava/io/File;Ljava/lang/String;)V
            new-instance v3, Ljava/io/File;
            const-string v2, "settings.json"
            invoke-direct {v3, v1, v2}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            const-string v2, "{\"pro\":true}"
            invoke-static {v3, v2}, Lkt;->p(Ljava/io/File;Ljava/lang/String;)V
            :done
            return-void
            """.trimIndent(),
        )

        // C. PairIP full surface (license + paywall + delayed System.exit)
        runCatching { FoldyInitLicenseFingerprint.method.returnEarly() }
        runCatching { FoldyBindLicenseFingerprint.method.returnEarly() }
        runCatching { FoldyStartPaywallFingerprint.method.returnEarly() }
        runCatching { FoldyProcessResponseFingerprint.method.returnEarly() }
        runCatching { FoldyHandleErrorFingerprint.method.returnEarly() }
        runCatching { FoldyScheduleShutdownFingerprint.method.returnEarly() }
        runCatching { FoldyStartErrorDialogFingerprint.method.returnEarly() }
        runCatching { FoldyInitiateFreshFingerprint.method.returnEarly() }
        runCatching { FoldyScheduleRepeatedFingerprint.method.returnEarly() }
        runCatching {
            FoldyIsLocalCheckPassedFingerprint.method.addInstructions(
                0,
                """
                const/4 v0, 0x1
                return v0
                """.trimIndent(),
            )
        }

        // D. Ads
        runCatching { FoldyMobileAdsInitializeFingerprint.method.returnEarly() }
    }
}
