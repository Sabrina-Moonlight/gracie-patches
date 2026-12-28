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
 * Puzzles Kids v03 — offsets from Il2CppDumper on build 500024 (arm64).
 * GameData.isFullVersion @ 0x16, isAdFree @ 0x17
 */
private val PUZZLES_KIDS = Compatibility(
    name = "Puzzles Kids",
    packageName = "com.gamesforkids.animals.puzzles.jigsaw",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x4CAF50,
    targets = listOf(AppTarget(version = null)),
)

private const val LIB = "lib/arm64-v8a/libil2cpp.so"
private const val HELPER =
    "Lapp/template/extension/shared/PuzzlesKidsUnlockHelper;"

private val RET = hexBytes("c0 03 5f d6")
private val RETURN_TRUE = hexBytes("20 00 80 52 c0 03 5f d6")
private val MOV_W8_1 = hexBytes("28 00 80 52")
private val MOV_W0_1 = hexBytes("20 00 80 52")
private val MOV_W9_1 = hexBytes("29 00 80 52")

private val SCAN = listOf(
    hexBytes("08 59 40 39") to MOV_W8_1,
    hexBytes("00 58 40 39") to MOV_W0_1,
    hexBytes("00 59 40 39") to MOV_W0_1,
    hexBytes("08 58 40 39") to MOV_W8_1,
    hexBytes("09 59 40 39") to MOV_W9_1,
    hexBytes("68 5a 40 39") to MOV_W8_1,
    hexBytes("60 5a 40 39") to MOV_W0_1,
    hexBytes("28 59 40 39") to MOV_W8_1,
    hexBytes("20 58 40 39") to MOV_W0_1,
    hexBytes("20 59 40 39") to MOV_W0_1,
    hexBytes("28 58 40 39") to MOV_W8_1,
)

private data class Gate(val label: String, val offset: Long, val repl: ByteArray = RET)

private val GATES = listOf(
    Gate("CloudBurst.LockedClick", 0x10f72f4),
    Gate("TouchColorChange.LockedClick", 0x112b9fc),
    Gate("TouchScript.LockedClick", 0x112c348),
    Gate("TouchSound.LockedClick", 0x112c594),
    Gate("TouchSoundAnimals.LockedClick", 0x112c840),
    Gate("GameManager.ShowInterstitial", 0x10f9ec0),
    Gate("GameManager.ShowBanner", 0x10fa8ec),
    Gate("GameManager.ShowUnityAd", 0x1106744),
    Gate("GameManager.ShowUnityBanner", 0x11066a4),
    Gate("AdmobIntegration.ShowBanner", 0x10f49c4),
    Gate("AdmobIntegration.Showinterstitial", 0x10f487c),
    Gate("GameManager.InAppFullVersionClick", 0x1105dc4),
    Gate("GameManager.InAppRemoveAdsClick", 0x1105d14),
    Gate("IapCanvas.BuyFullVersion", 0x10cd788),
    Gate("SceneManagerHome.ShowIAPCanvas", 0x11193a4),
    Gate("RateAndReviewManager.ShowIngameReview", 0x10f1160),
    Gate("RateAndReviewManager.ShowIngameReviewPopup", 0x10f12bc),
    Gate("RateAndReviewManager.OnEnable", 0x10f11c4),
    Gate("RateUsStarClick.Start", 0x1116c3c),
    Gate("RateUsStarClick.OnEnable", 0x1116c90),
    Gate("RateUsStarClick.ShowStars", 0x1116d4c),
    Gate("SceneManagerHome.ShowRateButton", 0x1118c8c),
    Gate("SceneManagerHome.ShowRateUsCanvas", 0x1118f44),
    Gate("SettingPop.RateUs", 0x111c344),
    Gate("RateUsPopupUIController.Awake", 0x10f0d2c),
    Gate("RateUsPopupUIController.OnPreLoadRateUsPage", 0x10f0edc),
    Gate("SceneManagerHome.ShowMoreAppsPanel", 0x1118b08),
    Gate("SceneManagerHome.ShowMoreAppsCanvas", 0x111161c),
    Gate("SceneManagerHome.MoreAppsButtonClick", 0x11191fc),
    Gate("MoreAppsCanvas.Start", 0x10d1390),
    Gate("MoreApps.MoreAppsController.Awake", 0x1143bd8),
    Gate("MoreApps.MoreAppsController.Start", 0x1143cd0),
    Gate("MoreApps.MoreAppsController.EnableDisablePanel", 0x1143c54),
    Gate("MoreApps.MoreAppsController.LoadData", 0x1143eec),
    Gate("MoreApps.MoreAppsView.SpawnLogo", 0x114468c),
    Gate("MoreApps.MoreAppsView.EnableScrollView", 0x1144ca8),
    Gate("SettingPop.MoreApps", 0x111c238),
    Gate("AdInHouse.ShowInHouseAdCanvas", 0x10f2fe4),
    Gate("AdInHouse.LoadAd", 0x10f2ed8),
    Gate("AdInHouseCanvas.Start", 0x10f3914),
    Gate("SceneManagerHome.ShowInhouseAds", 0x11193f8),
    Gate("SceneManagerHome.DownloadInhouseAd", 0x11195bc),
    Gate("InHouseAds.InHouseAdsManager.LoadInhouseAds", 0x1145284),
    Gate("InHouseAds.InHouseAdsManager.ShowInhouseAds", 0x11454fc),
    Gate("InHouseAds.InHouseAdsManager.InstantiateAdsCanvas", 0x1145688),
    Gate("InHouseAds.InHouseAdsUIController.Start", 0x1145e18),
    Gate("InHouseAds.InHouseAdsUIController.ShowData", 0x1145840),
    Gate("GooglePurchase.IsPurchased", 0x21cb810, RETURN_TRUE),
    Gate("Product.get_hasReceipt", 0x2196ac4, RETURN_TRUE),
    Gate("PurchaserIAP.IsInitialized", 0x11125cc, RETURN_TRUE),
)

private fun hexBytes(pattern: String): ByteArray =
    pattern.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .map { it.toInt(16).toByte() }.toByteArray()

private fun scanReplace(raf: RandomAccessFile, start: Long, end: Long, needle: ByteArray, repl: ByteArray): Int {
    var pos = start
    var hits = 0
    val fileLen = raf.length()
    val bufSize = 0x10000
    val buf = ByteArray(bufSize + needle.size)
    while (pos < end && pos < fileLen) {
        raf.seek(pos)
        val read = raf.read(buf)
        if (read < needle.size) break
        var i = 0
        while (i <= read - needle.size) {
            var match = true
            for (k in needle.indices) {
                if (buf[i + k] != needle[k]) { match = false; break }
            }
            if (match) {
                val abs = pos + i
                if (abs in start until end) {
                    raf.seek(abs)
                    raf.write(repl)
                    hits++
                }
                i += needle.size
            } else i++
        }
        pos += (read - needle.size + 1).toLong().coerceAtLeast(1)
    }
    return hits
}

private val unlockIl2CppNativeInternalPatch = rawResourcePatch {
    execute {
        val logger = Logger.getLogger("puzzleskids.il2cpp")
        val target = get(LIB, true)
        if (!target.exists()) {
            throw PatchException("$LIB missing — patch full APKS (base + arm64), not base alone")
        }
        RandomAccessFile(target, "rw").use { raf ->
            val start = 0x0c00000L
            val end = 0x1300000L
            var total = 0
            val seen = mutableSetOf<String>()
            for ((needle, repl) in SCAN) {
                val key = needle.joinToString("") { "%02x".format(it) }
                if (!seen.add(key)) continue
                val hits = scanReplace(raf, start, end, needle, repl)
                if (hits > 0) logger.info("scan $key: $hits")
                total += hits
            }
            if (total < 1) {
                total += scanReplace(raf, 0L, raf.length(), SCAN[0].first, SCAN[0].second)
            }
            logger.info("isFullVersion/isAdFree LDRB sites patched: $total")
            if (total < 1) throw PatchException("No isFullVersion LDRB sites found")

            for (g in GATES) {
                if (g.offset + g.repl.size > raf.length()) {
                    logger.warning("${g.label} past EOF, skip")
                    continue
                }
                raf.seek(g.offset)
                raf.write(g.repl)
                logger.info("gate ${g.label} @ 0x${g.offset.toString(16)}")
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
    description = "v03 dump 500024: unlock levels/coloring, kill ads/MoreApps/InHouse/RateUs, synthetic IAP.",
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
        runCatching { PurchaseGetPurchaseStateFingerprint.method.returnEarly(1) }
        runCatching { PurchaseIsAcknowledgedFingerprint.method.returnEarly(true) }
        UnityPlayerActivityOnCreateFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, $HELPER->activate(Landroid/content/Context;)V
            """.trimIndent(),
        )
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
