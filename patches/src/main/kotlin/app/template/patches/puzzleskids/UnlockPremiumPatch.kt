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
 * Puzzles Kids 500024 — unlock full version + ad-free.
 *
 * v06: targeted native only (okish/Bonfire style). No full-SO LDRB scan
 * (that caused SIGSEGV on UnityMain). Three unique GameData field-load
 * sites become MOV Wt,#1. Plus billing + PlayerPrefs helper.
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

/** One verified write: original bytes must match exactly once. */
private data class Anchor(
    val label: String,
    val fileOffset: Long,
    val verifyHex: String,
    val replaceHex: String,
)

// LDRB Wt,[Xn,#0x16/#0x17] sites that appear as isFullVersion/isAdFree pairs
// (unique 12-byte windows in this build). MOVZ Wt,#1 keeps the same Wt.
private val ANCHORS = listOf(
    // isFullVersion load (Wt=11) then cmp
    Anchor(
        label = "GameData.isFullVersion load A",
        fileOffset = 0x106a280L,
        verifyHex = "2b594039",
        replaceHex = "2b008052", // movz w11, #1
    ),
    Anchor(
        label = "GameData.isAdFree load A",
        fileOffset = 0x106a294L,
        verifyHex = "2b5d4039",
        replaceHex = "2b008052", // movz w11, #1
    ),
    Anchor(
        label = "GameData.isFullVersion load B",
        fileOffset = 0x106db90L,
        verifyHex = "6d594039",
        replaceHex = "6d008052", // movz w13, #1
    ),
    Anchor(
        label = "GameData.isAdFree load B",
        fileOffset = 0x106dba4L,
        verifyHex = "6d5d4039",
        replaceHex = "6d008052", // movz w13, #1
    ),
    Anchor(
        label = "GameData.isFullVersion load C",
        fileOffset = 0x1114b60L,
        verifyHex = "09594039",
        replaceHex = "29008052", // movz w9, #1
    ),
    Anchor(
        label = "GameData.isAdFree load C",
        fileOffset = 0x1114b68L,
        verifyHex = "085d4039",
        replaceHex = "08008052", // movz w8, #1
    ),
)

private fun hexToBytes(hex: String): ByteArray {
    val h = hex.replace(" ", "").lowercase()
    require(h.length % 2 == 0)
    return ByteArray(h.length / 2) { i ->
        h.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
}

private fun applyAnchors(raf: RandomAccessFile, logger: Logger) {
    val size = raf.length()
    for (a in ANCHORS) {
        val verify = hexToBytes(a.verifyHex)
        val replace = hexToBytes(a.replaceHex)
        require(replace.size == verify.size) { "${a.label}: size mismatch" }
        if (a.fileOffset + verify.size > size) {
            throw PatchException("${a.label}: offset past EOF")
        }
        raf.seek(a.fileOffset)
        val got = ByteArray(verify.size)
        raf.readFully(got)
        if (!got.contentEquals(verify)) {
            throw PatchException(
                "${a.label}: expected ${a.verifyHex} at 0x${a.fileOffset.toString(16)}, " +
                    "got ${got.joinToString("") { "%02x".format(it) }} — wrong APK build?",
            )
        }
        raf.seek(a.fileOffset)
        raf.write(replace)
        logger.info("patched ${a.label} @ 0x${a.fileOffset.toString(16)}")
    }
}

private val unlockIl2CppNativeInternalPatch = rawResourcePatch {
    execute {
        val logger = Logger.getLogger("puzzleskids.il2cpp")
        val target = get(LIB, true)
        if (!target.exists()) {
            throw PatchException(
                "$LIB missing. Use full APKS (base + arm64), not base.apk alone.",
            )
        }
        RandomAccessFile(target, "rw").use { raf ->
            applyAnchors(raf, logger)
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
    description = "Unlocks levels and removes ads by forcing full-version and ad-free flags.",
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
