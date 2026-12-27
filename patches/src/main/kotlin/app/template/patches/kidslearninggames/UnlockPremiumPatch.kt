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
 * Kids Learning Games 1.29 (vc 26) — v05.
 *
 * Base = v02 (levels playable, UI intact).
 *
 * v03/v04 broke the menu by forcing isUnlocked *loads* to 1, which made Update
 * take the "already unlocked" epilogue and skip LockObject.SetActive(false).
 * Locks stayed visible and layout holes appeared.
 *
 * v05 approach (safe):
 * 1. Same v02 access gates (ClickOnLockedItem, GoToPremium, CheckFullVersion,
 *    SecretUnlockAll, IsPurchased).
 * 2. In GameMenuItem.Update locked-path: force SetUnlocked(true) call
 *    (already MOV W1,#1 at 0x165c204 before BL SetUnlocked) — ensure that
 *    branch always runs by making the isUnlocked check fall through once
 *    via NOP of the early CBNZ only when we also write the field... 
 *    Simpler: only patch SetUnlocked entry to ignore arg and use true, so
 *    whenever the game calls SetUnlocked (any reason) locks hide correctly.
 * 3. Ad: RET ClickOnAd only (no GoTo* / no load patches) — icons may remain
 *    but do nothing; does not touch layout.
 *
 * Does NOT patch isUnlocked LDRB sites (that was the v03 break).
 * Does NOT patch isTimerLocked loads.
 *
 * Requires full APKS (base + arm64).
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
/** MOV W20, #1 — SetUnlocked uses W20 as state after copy from arg */
private val MOV_W20_1 = hexBytes("34 00 80 52")
/**
 * At Update 0x165c1d4: CBNZ W8, unlocked_epilogue.
 * Replace with NOP so we always enter the path that can call SetUnlocked(true)
 * which properly hides LockObject. Combined with SetUnlocked force-true.
 */
private val NOP = hexBytes("1f 20 03 d5")

private data class Il2CppGate(
    val label: String,
    val offset: Long,
    val replacement: ByteArray,
)

private val IL2CPP_GATES = listOf(
    // Access (v02)
    Il2CppGate("UIController.ClickOnLockedItem", 0x1667db0, RET),
    Il2CppGate("UIController.GoToPremium", 0x1667e9c, RET),
    Il2CppGate("UIController.CheckFullVersion", 0x16641c8, RET),
    Il2CppGate("UIController.SecretUnlockAll", 0x16683d0, RET),
    Il2CppGate("GooglePurchase.IsPurchased", 0x2c9df30, RETURN_TRUE),
    // Ads: click only (no layout surgery)
    Il2CppGate("UIController.ClickOnAd", 0x1667b18, RET),
    // Hide lock icons properly: always take Update path that calls SetUnlocked,
    // and force SetUnlocked state=true so LockObject.SetActive(false) runs.
    Il2CppGate("GameMenuItem.Update.skipUnlockEpilogue", 0x165c1d4, NOP),
    Il2CppGate("GameMenuItem.SetUnlocked.forceTrue", 0x165c3d4, MOV_W20_1),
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
    description = "Unlocks levels; hides lock icons via SetUnlocked; Ad clicks no-op. UI-safe vs v03/v04.",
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
