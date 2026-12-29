package app.template.patches.foldy

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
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
 * Pro layers (confirmed):
 * - Native: filesDir/foldy/settings.json key "pro" (Lcr.n)
 * - Flutter: ProRecord via filesDir/foldy/pro.json + IAP foldy_pro
 * - PairIP: LicenseClient from Application.attachBaseContext
 * - Ads: AdMob load paths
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
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("Cannot check license with null context."),
)

private object FoldyInitLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = listOf(),
)

private object FoldyBindLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "bindToLicensingService",
    accessFlags = listOf(AccessFlags.PRIVATE),
    returnType = "V",
    parameters = listOf("Z"),
    strings = listOf("Connecting to the main licensing service..."),
)

private object FoldyStartPaywallFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "startPaywallActivity",
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;"),
)

private object FoldyBaseAdViewLoadAdFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Lcom/google/android/gms/ads/AdRequest;"),
    strings = listOf("BaseAdView.loadAd"),
)

private object FoldyAdManagerLoadAdFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("AdManagerAdView.loadAd"),
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium and remove ads",
    description = "Unlocks premium, removes ads, and disables PairIP license checks.",
    default = true,
) {
    compatibleWith(FOLDY)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // A. settings.json — put pro=true before each return (merge, no wipe)
        val settingsMethod = FoldySettingsJsonFingerprint.method
        val settingsInsns = settingsMethod.instructions
        for (i in settingsInsns.indices.reversed()) {
            val insn = settingsInsns[i]
            if (insn.opcode != Opcode.RETURN_OBJECT) continue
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

        // B. Cold start — write Flutter ProRecord file before engine starts
        // Application.attachBaseContext → checkLicense(Context)
        // filesDir/foldy/pro.json  and  filesDir/pro.json
        // .locals 2 → v0, v1, p0
        FoldyCheckLicenseFingerprint.method.addInstructions(
            0,
            """
            invoke-virtual {p0}, Landroid/content/Context;->getFilesDir()Ljava/io/File;
            move-result-object v0
            new-instance v1, Ljava/io/File;
            const-string p0, "foldy"
            invoke-direct {v1, v0, p0}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            invoke-virtual {v1}, Ljava/io/File;->mkdirs()Z
            new-instance p0, Ljava/io/File;
            const-string v0, "pro.json"
            invoke-direct {p0, v1, v0}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            const-string v0, "{\"active\":true,\"productId\":\"foldy_pro\"}"
            invoke-static {p0, v0}, Lkt;->p(Ljava/io/File;Ljava/lang/String;)V
            invoke-virtual {v1}, Ljava/io/File;->getParentFile()Ljava/io/File;
            move-result-object v0
            if-eqz v0, :done
            new-instance p0, Ljava/io/File;
            const-string v1, "pro.json"
            invoke-direct {p0, v0, v1}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            const-string v0, "{\"active\":true,\"productId\":\"foldy_pro\"}"
            invoke-static {p0, v0}, Lkt;->p(Ljava/io/File;Ljava/lang/String;)V
            :done
            return-void
            """.trimIndent(),
        )

        // C. PairIP
        runCatching { FoldyInitLicenseFingerprint.method.returnEarly() }
        runCatching { FoldyBindLicenseFingerprint.method.returnEarly() }
        runCatching { FoldyStartPaywallFingerprint.method.returnEarly() }

        // D. Ads
        runCatching { FoldyBaseAdViewLoadAdFingerprint.method.returnEarly() }
        runCatching { FoldyAdManagerLoadAdFingerprint.method.returnEarly() }
    }
}
