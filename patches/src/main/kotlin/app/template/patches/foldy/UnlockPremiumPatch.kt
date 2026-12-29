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
 * Foldy — app.foldy.widgets — 1.0.11 (12)
 *
 * v10: pro.json cold-start + settings merge + PairIP full + ads +
 * synthetic IAP ownership (Lgy.d → always OK + foldy_pro PlatformPurchase).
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
                const-string v1, "pro"
                const/4 v0, 0x1
                invoke-virtual {v$reg, v1, v0}, Lorg/json/JSONObject;->put(Ljava/lang/String;Z)Lorg/json/JSONObject;
                move-result-object v$reg
                """.trimIndent(),
            )
        }

        // B. Cold-start pro.json + settings.json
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
                const/4 v0, 0x1
                return v0
                """.trimIndent(),
            )
        }

        // D. Ads
        runCatching { FoldyMobileAdsInitializeFingerprint.method.returnEarly() }

        // E. Synthetic IAP ownership for queryPurchasesAsync
        // Lgy.d(BillingResult, List) → PlatformPurchase list to Flutter
        // Ly20 ctor: orderId, packageName, purchaseTime, purchaseToken, signature,
        //   products, isAutoRenewing, originalJson, developerPayload, isAcknowledged,
        //   quantity, purchaseState, accountIdentifiers, pendingPurchaseUpdate
        val (gy, _) = FoldyQueryPurchasesSuccessFingerprint.method.addFreeRegisters(20)
        gy.addInstructions(
            0,
            """
            new-instance v0, Ljava/util/ArrayList;
            invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V
            const-string v1, "foldy_pro"
            invoke-virtual {v0, v1}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z
            new-instance v2, Lorg/json/JSONObject;
            invoke-direct {v2}, Lorg/json/JSONObject;-><init>()V
            const-string v3, "productId"
            invoke-virtual {v2, v3, v1}, Lorg/json/JSONObject;->put(Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
            invoke-virtual {v2}, Lorg/json/JSONObject;->toString()Ljava/lang/String;
            move-result-object v3
            new-instance v4, Ly20;
            const-string v5, "GPA.FOLDY-PRO-1"
            const-string v6, "app.foldy.widgets"
            const-wide v7, 0x17d78400L
            const-string v9, "foldy-pro-token"
            const-string v10, "sig"
            move-object v11, v0
            const/4 v12, 0x0
            move-object v13, v3
            const-string v14, ""
            const/4 v15, 0x1
            const-wide/16 v16, 0x1
            sget-object v18, Lb30;->m:Lb30;
            const/16 v19, 0x0
            const/16 v20, 0x0
            invoke-direct/range {v4 .. v20}, Ly20;-><init>(Ljava/lang/String;Ljava/lang/String;JLjava/lang/String;Ljava/lang/String;Ljava/util/List;ZLjava/lang/String;Ljava/lang/String;ZJLb30;Lx10;Lp20;)V
            new-instance v0, Ljava/util/ArrayList;
            invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V
            invoke-virtual {v0, v4}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z
            new-instance v1, Le20;
            sget-object v2, Ld20;->n:Ld20;
            const-string v3, ""
            const-wide/16 v7, 0x0
            invoke-direct {v1, v2, v3, v7, v8}, Le20;-><init>(Ld20;Ljava/lang/String;J)V
            new-instance v2, Lc30;
            invoke-direct {v2, v1, v0}, Lc30;-><init>(Le20;Ljava/util/List;)V
            iget-object v0, p0, Lgy;->a:Liy;
            invoke-static {v2, v0}, Lb70;->a(Ljava/lang/Object;Ljava/lang/Object;)V
            return-void
            """.trimIndent(),
        )
    }
}
