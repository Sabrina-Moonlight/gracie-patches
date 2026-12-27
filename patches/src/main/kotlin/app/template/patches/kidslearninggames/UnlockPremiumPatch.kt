package app.template.patches.kidslearninggames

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
 * Kids Learning Games (com.joongly.kids.learning.games) 1.29 (vc 26).
 *
 * Unity IL2CPP (metadata v39) + Play Billing.
 * Dump confirmed:
 *   UIController.CheckFullVersion   @ 0x16641c8
 *   UIController.SecretUnlockAll    @ 0x16683d0
 *   UIController.ClickOnLockedItem  @ 0x1667db0
 *   UIController.GoToPremium        @ 0x1667e9c
 *   UIController.GotPurchase        @ 0x166414c
 *   GameMenuItem.SetUnlocked        @ 0x165c3b4
 *   GooglePurchase.IsPurchased      @ 0x2c9df30
 *   DataController.got_full_version field 0x20 / DataFile 0x10
 *   GameMenuItem.isUnlocked field 0x28
 *
 * Native: RET void gates; IsPurchased → MOV W0,#1; RET.
 * DEX: billing spoof + PlayerPrefs helper.
 *
 * Requires full APKS (base + arm64 split). Patch alone on base fails (no libil2cpp.so).
 */
private val KIDS_LEARNING_GAMES = Compatibility(
    name = "Kids Learning Games",
    packageName = "com.joongly.kids.learning.games",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0xFF9800,
    targets = listOf(
        AppTarget(version = "1.29", versionCode = 26, minSdk = 32),
        AppTarget(version = null),
    ),
)

private const val LIB = "lib/arm64-v8a/libil2cpp.so"
private const val HELPER =
    "Lapp/template/extension/shared/KidsLearningGamesUnlockHelper;"

private val RET = hexBytes("c0 03 5f d6")
private val RETURN_TRUE = hexBytes("20 00 80 52 c0 03 5f d6")

private data class Il2CppGate(
    val label: String,
    val offset: Long,
    val replacement: ByteArray,
)

private val IL2CPP_GATES = listOf(
    // Unlock / lock UI
    Il2CppGate("UIController.ClickOnLockedItem", 0x1667db0, RET),
    Il2CppGate("UIController.GoToPremium", 0x1667e9c, RET),
    // Force full version path
    Il2CppGate("UIController.CheckFullVersion", 0x16641c8, RET),
    Il2CppGate("UIController.SecretUnlockAll", 0x16683d0, RET),
    // Purchase callback still runs (writes flags) — do not RET GotPurchase
    // IAP ownership
    Il2CppGate("GooglePurchase.IsPurchased", 0x2c9df30, RETURN_TRUE),
)

private fun hexBytes(pattern: String): ByteArray =
    pattern.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .map { it.toInt(16).toByte() }.toByteArray()

private val unlockIl2CppNativeInternalPatch = rawResourcePatch {
    execute {
        val logger = Logger.getLogger("kidslearninggames.il2cpp")
        val target = get(LIB, true)
        if (!target.exists()) {
            throw PatchException(
                "$LIB missing. Patch the full APKS (base + arm64), not base.apk alone.",
            )
        }
        RandomAccessFile(target, "rw").use { raf ->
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
    description = "Unlocks premium levels (IL2CPP gates + billing spoof + PlayerPrefs).",
    default = true,
) {
    compatibleWith(KIDS_LEARNING_GAMES)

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
