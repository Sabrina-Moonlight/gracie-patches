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
 * Puzzles Kids 500024 — unlock levels + hide ads pressure via GameData flags.
 *
 * Safe native patch only: every LDRB of GameData.isFullVersion (imm #0x16) and
 * isAdFree (#0x17) becomes MOV Wt,#1. Fixed offsets into mid-function code were
 * removed (they caused SIGILL / crash on start).
 * Plus billing synthetic purchases + PlayerPrefs force via helper.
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

private fun patchFieldLoads(raf: RandomAccessFile, logger: Logger) {
    // Code section scan window used by this build (arm64 text roughly 0x0e00000–0x1800000)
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
        if ((w and -4194304) == 0x39400000) {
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
            // No mid-function RET gates: previous fixed RVAs were not function entry
            // points and produced illegal instructions / crash on open.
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
    description = "Unlocks levels and removes ads by forcing full version flags.",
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
