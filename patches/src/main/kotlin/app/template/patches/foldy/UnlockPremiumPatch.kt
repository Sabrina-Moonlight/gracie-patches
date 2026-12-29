package app.template.patches.foldy

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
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
 * Foldy — app.foldy.widgets — 1.0.11 (12)
 *
 * v11: register fix — only temporary registers (t0..). No hardcoded vN in injects.
 * Synthetic IAP: wipe Lgy.d body then inject foldy_pro PlatformPurchase list.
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

private object FoldyQueryPurchasesSuccessFingerprint : Fingerprint(
    definingClass = "Lgy;",
    name = "d",
    returnType = "V",
    parameters = listOf("Lt7;", "Ljava/util/List;"),
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium and remove ads",
    description = "Unlocks Foldy Pro via pro.json cold-start, settings.json merge, synthetic foldy_pro IAP ownership, full PairIP kill, and MobileAds init block.",
) {
    compatibleWith(FOLDY)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // A. settings.json merge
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
                const-string t0, "pro"
                const/4 t1, 0x1
                invoke-virtual {v$reg, t0, t1}, Lorg/json/JSONObject;->put(Ljava/lang/String;Z)Lorg/json/JSONObject;
                move-result-object v$reg
                """.trimIndent(),
            )
        }

        // B. Cold-start pro.json + settings.json (t-registers only)
        FoldyCheckLicenseFingerprint.method.addInstructions(
            0,
            """
            if-nez p0, :done
            invoke-virtual {p0}, Landroid/content/Context;->getFilesDir()Ljava/io/File;
            move-result-object t0
            new-instance t1, Ljava/io/File;
            const-string t2, "foldy"
            invoke-direct {t1, t0, t2}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            invoke-virtual {t1}, Ljava/io/File;->mkdirs()Z
            new-instance t3, Ljava/io/File;
            const-string t2, "pro.json"
            invoke-direct {t3, t1, t2}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            const-string t2, "{\"active\":true,\"productId\":\"foldy_pro\",\"purchaseDate\":\"2020-01-01T00:00:00.000Z\"}"
            invoke-static {t3, t2}, Lkt;->p(Ljava/io/File;Ljava/lang/String;)V
            new-instance t3, Ljava/io/File;
            const-string t2, "pro.json"
            invoke-direct {t3, t0, t2}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            const-string t2, "{\"active\":true,\"productId\":\"foldy_pro\",\"purchaseDate\":\"2020-01-01T00:00:00.000Z\"}"
            invoke-static {t3, t2}, Lkt;->p(Ljava/io/File;Ljava/lang/String;)V
            new-instance t3, Ljava/io/File;
            const-string t2, "settings.json"
            invoke-direct {t3, t1, t2}, Ljava/io/File;-><init>(Ljava/io/File;Ljava/lang/String;)V
            const-string t2, "{\"pro\":true}"
            invoke-static {t3, t2}, Lkt;->p(Ljava/io/File;Ljava/lang/String;)V
            :done
            return-void
            """.trimIndent(),
        )

        // C. PairIP full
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
                const/4 t0, 0x1
                return t0
                """.trimIndent(),
            )
        }

        // D. Ads
        runCatching { FoldyMobileAdsInitializeFingerprint.method.returnEarly() }

        // E. Synthetic IAP — wipe Lgy.d then inject with t-registers only.
        // t* makes TemporaryRegisters add free locals (fixes "Not enough free registers").
        val gy = FoldyQueryPurchasesSuccessFingerprint.method
        gy.removeInstructions(gy.instructions.count())
        gy.addInstructions(
            0,
            """
            new-instance t0, Ljava/util/ArrayList;
            invoke-direct {t0}, Ljava/util/ArrayList;-><init>()V
            const-string t1, "foldy_pro"
            invoke-virtual {t0, t1}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z
            new-instance t2, Lorg/json/JSONObject;
            invoke-direct {t2}, Lorg/json/JSONObject;-><init>()V
            const-string t3, "productId"
            invoke-virtual {t2, t3, t1}, Lorg/json/JSONObject;->put(Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
            invoke-virtual {t2}, Lorg/json/JSONObject;->toString()Ljava/lang/String;
            move-result-object t3
            new-instance t4, Ly20;
            const-string t5, "GPA.FOLDY-PRO-1"
            const-string t6, "app.foldy.widgets"
            const-wide t7, 0x17d78400L
            const-string t9, "foldy-pro-token"
            const-string t10, "sig"
            move-object t11, t0
            const/4 t12, 0x0
            move-object t13, t3
            const-string t14, ""
            const/4 t15, 0x1
            const-wide/16 t16, 0x1
            sget-object t18, Lb30;->m:Lb30;
            const/4 t19, 0x0
            const/4 t20, 0x0
            invoke-direct/range {t4 .. t20}, Ly20;-><init>(Ljava/lang/String;Ljava/lang/String;JLjava/lang/String;Ljava/lang/String;Ljava/util/List;ZLjava/lang/String;Ljava/lang/String;ZJLb30;Lx10;Lp20;)V
            new-instance t0, Ljava/util/ArrayList;
            invoke-direct {t0}, Ljava/util/ArrayList;-><init>()V
            invoke-virtual {t0, t4}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z
            new-instance t1, Le20;
            sget-object t2, Ld20;->n:Ld20;
            const-string t3, ""
            const-wide/16 t7, 0x0
            invoke-direct {t1, t2, t3, t7, t8}, Le20;-><init>(Ld20;Ljava/lang/String;J)V
            new-instance t2, Lc30;
            invoke-direct {t2, t1, t0}, Lc30;-><init>(Le20;Ljava/util/List;)V
            iget-object t0, p0, Lgy;->a:Liy;
            invoke-static {t2, t0}, Lb70;->a(Ljava/lang/Object;Ljava/lang/Object;)V
            return-void
            """.trimIndent(),
        )
    }
}
