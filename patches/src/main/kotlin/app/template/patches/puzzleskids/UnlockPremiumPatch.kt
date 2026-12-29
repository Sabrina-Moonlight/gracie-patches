package app.template.patches.puzzleskids

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.firebase.spoofFirebaseCertHashPatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch
import java.io.RandomAccessFile
import java.util.logging.Logger

/**
 * Puzzles Kids 500024 — unlock levels + hide ads / Rate Us / More Apps / in-house.
 *
 * Core unlock: every LDRB of GameData.isFullVersion (imm #0x16) and isAdFree (#0x17)
 * becomes MOV Wt,#1. Plus RET on LockedClick/CheckLock and ad/promo entry points.
 * Offsets from Il2CppDumper of this build (CodeRegistration 0x24cdd08).
 */
private val PUZZLES_KIDS = Compatibility(
    name = "Puzzles Kids",
    packageName = "com.gamesforkids.animals.puzzles.jigsaw",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x4CAF50,
    targets = listOf(AppTarget(version = "500024")),
)

private const val LIB = "lib/arm64-v8a/libil2cpp.so"
private const val HELPER =
    "Lapp/template/extension/shared/PuzzlesKidsUnlockHelper;"

private val RET = hexBytes("c0 03 5f d6")
private val RETURN_TRUE = hexBytes("20 00 80 52 c0 03 5f d6")

private data class Il2CppGate(
    val label: String,
    val offset: Long,
    val replacement: ByteArray,
)

private val IL2CPP_GATES = listOf(
    // --- Level locks (always open) ---
    Il2CppGate("CloudBurst.LockedClick", 0x10f72f4, RET),
    Il2CppGate("TouchColorChange.LockedClick", 0x112b9fc, RET),
    Il2CppGate("TouchScript.LockedClick", 0x112c348, RET),
    Il2CppGate("TouchSound.LockedClick", 0x112c594, RET),
    Il2CppGate("TouchSoundAnimals.LockedClick", 0x112c840, RET),
    Il2CppGate("AnimalPuzzleGameManager.CheckLock", 0x11414a0, RET),
    // --- Force IAP complete path / hide shop pressure ---
    Il2CppGate("GameManager.IAPFullVersionComplete", 0x110614c, RET),
    Il2CppGate("GameManager.InAppFullVersionClick", 0x1105dc4, RET),
    Il2CppGate("GameManager.ShowIAPCanvas", 0x1105a58, RET),
    Il2CppGate("SceneManagerHome.ShowIAPCanvas", 0x11193a4, RET),
    Il2CppGate("IapCanvas.BuyFullVersion", 0x10cd788, RET),
    Il2CppGate("PurchaserIAP.BuyFullVersion", 0x1112b10, RET),
    Il2CppGate("UnlockIAP.Start", 0x112d3c8, RET),
    Il2CppGate("UnlockIAP.DesignIAP", 0x112d3e8, RET),
    // --- Ads ---
    Il2CppGate("GameManager.ShowInterstitial", 0x10f9ec0, RET),
    Il2CppGate("GameManager.ShowBanner", 0x10fa8ec, RET),
    Il2CppGate("GameManager.RequestInterstitial", 0x10f5348, RET),
    Il2CppGate("GameManager.ShowUnityBanner", 0x11066a4, RET),
    Il2CppGate("GameManager.ShowUnityAd", 0x1106744, RET),
    Il2CppGate("AdmobIntegration.ShowBanner", 0x10f49c4, RET),
    // --- Rate Us ---
    Il2CppGate("RateAndReviewManager.ShowIngameReview", 0x10f1160, RET),
    Il2CppGate("RateAndReviewManager.ShowIngameReviewPopup", 0x10f12bc, RET),
    Il2CppGate("RateAndReviewManager.OnEnable", 0x10f11c4, RET),
    Il2CppGate("RateUsStarClick.Start", 0x1116c3c, RET),
    Il2CppGate("RateUsStarClick.OnEnable", 0x1116c90, RET),
    Il2CppGate("RateUsStarClick.ShowStars", 0x1116d4c, RET),
    Il2CppGate("SceneManagerHome.ShowRateUsCanvas", 0x1118f44, RET),
    Il2CppGate("SettingPop.RateUs", 0x111c344, RET),
    // --- More Apps / promo ---
    Il2CppGate("SceneManagerHome.ShowMoreAppsPanel", 0x1118b08, RET),
    Il2CppGate("SceneManagerHome.ShowMoreAppsCanvas", 0x111161c, RET),
    Il2CppGate("SceneManagerHome.MoreAppsButtonClick", 0x11191fc, RET),
    Il2CppGate("SceneManagerHome.ShowInhouseAds", 0x11193f8, RET),
    Il2CppGate("MoreAppsCanvas.Start", 0x10d1390, RET),
    Il2CppGate("MoreAppsController.Awake", 0x1143bd8, RET),
    Il2CppGate("MoreAppsController.Start", 0x1143cd0, RET),
    Il2CppGate("MoreAppsController.EnableDisablePanel", 0x1143c54, RET),
    Il2CppGate("MoreAppsController.LoadData", 0x1143eec, RET),
    Il2CppGate("MoreAppsView.SpawnLogo", 0x114468c, RET),
    Il2CppGate("MoreAppsView.EnableScrollView", 0x1144ca8, RET),
    // --- In-house ads ---
    Il2CppGate("AdInHouse.ShowInHouseAdCanvas", 0x10f2fe4, RET),
    Il2CppGate("AdInHouse.LoadAd", 0x10f2ed8, RET),
    Il2CppGate("AdInHouseCanvas.Start", 0x10f3914, RET),
    Il2CppGate("InHouseAdsManager.LoadInhouseAds", 0x1145284, RET),
    Il2CppGate("InHouseAdsManager.ShowInhouseAds", 0x11454fc, RET),
    Il2CppGate("InHouseAdsManager.InstantiateAdsCanvas", 0x1145688, RET),
    Il2CppGate("InHouseAdsUIController.Start", 0x1145e18, RET),
    Il2CppGate("InHouseAdsUIController.ShowData", 0x1145840, RET),
    // --- IAP ownership getters ---
    Il2CppGate("GooglePurchase.IsPurchased", 0x21cb810, RETURN_TRUE),
    Il2CppGate("Product.get_hasReceipt", 0x2196ac4, RETURN_TRUE),
    Il2CppGate("PurchaserIAP.IsInitialized", 0x11125cc, RETURN_TRUE),
    // --- Sticker / full version offer ---
    Il2CppGate("StickerHost.get_HasFullVersion", 0x11516a4, RETURN_TRUE),
    Il2CppGate("StickerHost.ShowFullVersionOffer", 0x1151750, RET),
)

private fun hexBytes(pattern: String): ByteArray =
    pattern.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .map { it.toInt(16).toByte() }.toByteArray()

/**
 * Replace every LDRB Wt,[Xn,#0x16|#0x17] in the game text range with MOV Wt,#1
 * so isFullVersion / isAdFree always read as true regardless of save data.
 */
private fun patchFieldLoads(raf: RandomAccessFile, logger: Logger) {
    val start = 0x0e00000L
    val end = minOf(0x1800000L, raf.length())
    var hits16 = 0
    var hits17 = 0
    val word = ByteArray(4)
    var pos = start
    while (pos + 3 < end) {
        raf.seek(pos)
        if (raf.read(word) != 4) break
        val b0 = word[0].toInt() and 0xff
        val b1 = word[1].toInt() and 0xff
        val b2 = word[2].toInt() and 0xff
        val b3 = word[3].toInt() and 0xff
        val w = b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        // LDRB (unsigned imm): 0b0011100101 << 22 | imm12 | Rn | Rt
        if ((w and -4194304) == 0x39400000) { // 0xFFC00000 as signed bits
            val imm = (w ushr 10) and 0xfff
            if (imm == 0x16 || imm == 0x17) {
                val rt = w and 31
                val mov = 0x52800020 or rt // MOVZ Wt, #1
                word[0] = (mov and 0xff).toByte()
                word[1] = ((mov ushr 8) and 0xff).toByte()
                word[2] = ((mov ushr 16) and 0xff).toByte()
                word[3] = ((mov ushr 24) and 0xff).toByte()
                raf.seek(pos)
                raf.write(word)
                if (imm == 0x16) hits16++ else hits17++
            }
        }
        pos += 4
    }
    logger.info("isFullVersion loads patched: $hits16, isAdFree loads patched: $hits17")
    if (hits16 < 1) {
        throw PatchException("No isFullVersion LDRB sites found in libil2cpp.so")
    }
}

private val unlockIl2CppNativeInternalPatch = rawResourcePatch {
    execute {
        val logger = Logger.getLogger("puzzleskids.il2cpp")
        val target = get(LIB, true)
        if (!target.exists()) {
            throw PatchException(
                "$LIB missing. Patch the full APKS (base + arm64), not base.apk alone.",
            )
        }
        RandomAccessFile(target, "rw").use { raf ->
            patchFieldLoads(raf, logger)
            for (gate in IL2CPP_GATES) {
                if (gate.offset + gate.replacement.size > raf.length()) {
                    throw PatchException("${gate.label}: offset past EOF")
                }
                raf.seek(gate.offset)
                raf.write(gate.replacement)
                logger.info("patched ${gate.label} @ 0x${gate.offset.toString(16)}")
            }
        }
    }
}

private object QueryPurchasesResponseFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "V",
    parameters = listOf("L", "Ljava/util/List;"),
    name = "onQueryPurchasesResponse",
)

private object PurchaseGetPurchaseStateFingerprint : Fingerprint(
    definingClass = "Lcom/android/billingclient/api/Purchase;",
    name = "getPurchaseState",
    returnType = "I",
    parameters = emptyList(),
    accessFlags = listOf(AccessFlags.PUBLIC),
)

private object PurchaseIsAcknowledgedFingerprint : Fingerprint(
    definingClass = "Lcom/android/billingclient/api/Purchase;",
    name = "isAcknowledged",
    returnType = "Z",
    parameters = emptyList(),
    accessFlags = listOf(AccessFlags.PUBLIC),
)

private object UnityPlayerActivityOnCreateFingerprint : Fingerprint(
    definingClass = "Lcom/unity3d/player/UnityPlayerActivity;",
    name = "onCreate",
    returnType = "V",
    parameters = listOf("Landroid/os/Bundle;"),
)

private object UnityPlayerActivityOnResumeFingerprint : Fingerprint(
    definingClass = "Lcom/unity3d/player/UnityPlayerActivity;",
    name = "onResume",
    returnType = "V",
    parameters = emptyList(),
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium",
    description = "Unlocks levels, hides ads, Rate Us, More Apps and in-house promos.",
    default = true,
) {
    compatibleWith(PUZZLES_KIDS)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
        unlockIl2CppNativeInternalPatch,
    )

    extendWith("extensions/extension.mpe")

    execute {
        runCatching {
            QueryPurchasesResponseFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p2 }, $HELPER->withSyntheticPurchases(Ljava/util/List;)Ljava/util/List;
                    move-result-object p2
                """.trimIndent(),
            )
        }
        runCatching {
            PurchaseGetPurchaseStateFingerprint.method.returnEarly(1)
        }
        runCatching {
            PurchaseIsAcknowledgedFingerprint.method.returnEarly(true)
        }
        runCatching {
            UnityPlayerActivityOnCreateFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $HELPER->activate(Landroid/content/Context;)V
                """.trimIndent(),
            )
        }
        runCatching {
            UnityPlayerActivityOnResumeFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $HELPER->activate(Landroid/content/Context;)V
                """.trimIndent(),
            )
        }
    }
}
