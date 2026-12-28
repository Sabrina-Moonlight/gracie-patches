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
 * Puzzles Kids v06 — build 500024.
 * - File offsets = VA - 0x4000
 * - LDRB scan uses ALL encodings found for isFullVersion(#0x16)/isAdFree(#0x17)
 * - IsAlreadyGranted return true so IAP restore path unlocks
 * - Kotlin Byte-safe
 */
private val PUZZLES_KIDS = Compatibility(
    name = "Puzzles Kids",
    packageName = "com.gamesforkids.animals.puzzles.jigsaw",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x4CAF50,
    targets = listOf(AppTarget(version = null)),
)

private const val LIB = "lib/arm64-v8a/libil2cpp.so"
private const val HELPER = "Lapp/template/extension/shared/PuzzlesKidsUnlockHelper;"

private val RET = hexBytes("c0 03 5f d6")
private val RETURN_TRUE = hexBytes("20 00 80 52 c0 03 5f d6")

private data class Scan(val needle: ByteArray, val repl: ByteArray)
private data class Gate(val label: String, val fileOffset: Long, val repl: ByteArray = RET)

private fun hexBytes(pattern: String): ByteArray =
    pattern.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .map { it.toInt(16).toByte() }.toByteArray()

private fun movW(reg: Int): ByteArray {
    // MOVZ Wd, #1
    val insn = 0x52800020 or (reg and 0x1F)
    return byteArrayOf(
        (insn and 0xff).toByte(),
        ((insn shr 8) and 0xff).toByte(),
        ((insn shr 16) and 0xff).toByte(),
        ((insn shr 24) and 0xff).toByte(),
    )
}

private fun buildScans(): List<Scan> {
    val patterns = listOf(
        "69 5e 40 39", "2b 59 40 39", "2b 5d 40 39", "6d 59 40 39", "6d 5d 40 39",
        "08 5d 40 39", "29 59 40 39", "88 5a 40 39", "88 5e 40 39", "68 5e 40 39",
        "14 59 40 39", "08 59 40 39", "00 58 40 39", "00 59 40 39", "08 58 40 39",
        "09 59 40 39", "68 5a 40 39", "60 5a 40 39", "28 59 40 39", "20 58 40 39",
        "20 59 40 39", "28 58 40 39",
    )
    return patterns.map { p ->
        val needle = hexBytes(p)
        val w = ((needle[0].toInt() and 0xff)) or
            ((needle[1].toInt() and 0xff) shl 8) or
            ((needle[2].toInt() and 0xff) shl 16) or
            ((needle[3].toInt() and 0xff) shl 24)
        val rt = w and 0x1F
        Scan(needle, movW(rt))
    }
}

private val GATES = listOf(
    Gate("CloudBurst.LockedClick", 0x10f32f4),
    Gate("TouchColorChange.LockedClick", 0x11279fc),
    Gate("TouchScript.LockedClick", 0x1128348),
    Gate("TouchSound.LockedClick", 0x1128594),
    Gate("TouchSoundAnimals.LockedClick", 0x1128840),
    Gate("GameManager.ShowInterstitial", 0x10f5ec0),
    Gate("GameManager.ShowBanner", 0x10f68ec),
    Gate("GameManager.ShowUnityAd", 0x1102744),
    Gate("GameManager.ShowUnityBanner", 0x11026a4),
    Gate("AdmobIntegration.ShowBanner", 0x10f09c4),
    Gate("AdmobIntegration.Showinterstitial", 0x10f087c),
    Gate("GameManager.InAppFullVersionClick", 0x1101dc4),
    Gate("GameManager.InAppRemoveAdsClick", 0x1101d14),
    Gate("SceneManagerHome.ShowIAPCanvas", 0x11153a4),
    Gate("RateAndReviewManager.ShowIngameReview", 0x10ed160),
    Gate("RateAndReviewManager.ShowIngameReviewPopup", 0x10ed2bc),
    Gate("RateAndReviewManager.OnEnable", 0x10ed1c4),
    Gate("RateUsStarClick.Start", 0x1112c3c),
    Gate("RateUsStarClick.OnEnable", 0x1112c90),
    Gate("RateUsStarClick.ShowStars", 0x1112d4c),
    Gate("SceneManagerHome.ShowRateButton", 0x1114c8c),
    Gate("SceneManagerHome.ShowRateUsCanvas", 0x1114f44),
    Gate("SettingPop.RateUs", 0x1118344),
    Gate("RateUsPopupUIController.Awake", 0x10ecd2c),
    Gate("RateUsPopupUIController.OnPreLoadRateUsPage", 0x10ecedc),
    Gate("SceneManagerHome.ShowMoreAppsPanel", 0x1114b08),
    Gate("SceneManagerHome.ShowMoreAppsCanvas", 0x110d61c),
    Gate("SceneManagerHome.MoreAppsButtonClick", 0x11151fc),
    Gate("MoreAppsCanvas.Start", 0x10cd390),
    Gate("MoreApps.MoreAppsController.Awake", 0x113fbd8),
    Gate("MoreApps.MoreAppsController.Start", 0x113fcd0),
    Gate("MoreApps.MoreAppsController.EnableDisablePanel", 0x113fc54),
    Gate("MoreApps.MoreAppsController.LoadData", 0x113feec),
    Gate("MoreApps.MoreAppsView.SpawnLogo", 0x114068c),
    Gate("MoreApps.MoreAppsView.EnableScrollView", 0x1140ca8),
    Gate("SettingPop.MoreApps", 0x1118238),
    Gate("AdInHouse.ShowInHouseAdCanvas", 0x10eefe4),
    Gate("AdInHouse.LoadAd", 0x10eeed8),
    Gate("AdInHouseCanvas.Start", 0x10ef914),
    Gate("SceneManagerHome.ShowInhouseAds", 0x11153f8),
    Gate("SceneManagerHome.DownloadInhouseAd", 0x11155bc),
    Gate("InHouseAds.InHouseAdsManager.LoadInhouseAds", 0x1141284),
    Gate("InHouseAds.InHouseAdsManager.ShowInhouseAds", 0x11414fc),
    Gate("InHouseAds.InHouseAdsManager.InstantiateAdsCanvas", 0x1141688),
    Gate("InHouseAds.InHouseAdsUIController.Start", 0x1141e18),
    Gate("InHouseAds.InHouseAdsUIController.ShowData", 0x1141840),
    Gate("GooglePurchase.IsPurchased", 0x21c7810, RETURN_TRUE),
    Gate("Product.get_hasReceipt", 0x2192ac4, RETURN_TRUE),
    Gate("PurchaserIAP.IsInitialized", 0x110e5cc, RETURN_TRUE),
    Gate("PurchaserIAP.IsAlreadyGranted", 0x110f4b0, RETURN_TRUE),
)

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
            throw PatchException("$LIB missing — full APKS required")
        }
        RandomAccessFile(target, "rw").use { raf ->
            val start = 0x0c00000L
            val end = 0x1300000L
            var total = 0
            val seen = mutableSetOf<String>()
            for (sc in buildScans()) {
                val key = sc.needle.joinToString("") { "%02x".format(it) }
                if (!seen.add(key)) continue
                val hits = scanReplace(raf, start, end, sc.needle, sc.repl)
                if (hits > 0) logger.info("LDRB $key -> MOV: $hits")
                total += hits
            }
            logger.info("isFullVersion/isAdFree sites patched: $total")
            if (total < 1) throw PatchException("No isFullVersion LDRB sites — wrong lib?")

            val ret = byteArrayOf(0xc0.toByte(), 0x03.toByte(), 0x5f.toByte(), 0xd6.toByte())
            for (g in GATES) {
                if (g.fileOffset + g.repl.size > raf.length()) {
                    logger.warning("${g.label} past EOF, skip")
                    continue
                }
                raf.seek(g.fileOffset)
                val head = ByteArray(4)
                raf.readFully(head)
                val isRet = head.contentEquals(ret)
                val b3 = head[3].toInt() and 0xff
                val looksCode = b3 in listOf(0xa9, 0xd1, 0xd6, 0xaa, 0xb4, 0x94, 0x14, 0xf8, 0xf9, 0xb9, 0x6d) || isRet
                if (!looksCode) {
                    logger.warning("${g.label} bad prolog, skip")
                    continue
                }
                raf.seek(g.fileOffset)
                raf.write(g.repl)
                logger.info("gate ${g.label} @ 0x${g.fileOffset.toString(16)}")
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
    description = "v06: correct LDRB encodings for isFullVersion + file offsets + IsAlreadyGranted",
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
