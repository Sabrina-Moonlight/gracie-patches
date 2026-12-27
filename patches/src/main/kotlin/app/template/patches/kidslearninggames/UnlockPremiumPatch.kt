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
 * Kids Learning Games 1.29 (vc 26).
 *
 * minSdk 32 (Android 12+). Native IL2CPP patches are ABI (arm64), not OS-version
 * dependent: same libil2cpp.so works on any Android that can run the app.
 * If the tablet is below API 32 the stock APK cannot install without lowering
 * minSdk (separate chore, not this patch).
 *
 * v02: levels playable.
 * v03: isUnlocked loads forced; ClickOnAd RET (ads still visible as hex tiles).
 * v04:
 *  - SetUnlocked forces state=true (hides LockObject via real method body)
 *  - RET GoToKidsColoring / GoToKidsGames2 (cross-promo targets of Ad hexes)
 *  - RET ClickOnAd, GoToPremium, ClickOnLockedItem, CheckFullVersion, SecretUnlockAll
 *  - isUnlocked / isTimerLocked load patches kept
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
private val MOV_W8_1 = hexBytes("28 00 80 52")
private val MOV_W8_0 = hexBytes("08 00 80 52")
/** MOV W20, #1 — force unlocked state inside SetUnlocked */
private val MOV_W20_1 = hexBytes("34 00 80 52")

private data class Il2CppGate(
    val label: String,
    val offset: Long,
    val replacement: ByteArray,
)

private val IL2CPP_GATES = listOf(
    Il2CppGate("UIController.ClickOnLockedItem", 0x1667db0, RET),
    Il2CppGate("UIController.GoToPremium", 0x1667e9c, RET),
    Il2CppGate("UIController.CheckFullVersion", 0x16641c8, RET),
    Il2CppGate("UIController.SecretUnlockAll", 0x16683d0, RET),
    Il2CppGate("UIController.ClickOnAd", 0x1667b18, RET),
    Il2CppGate("UIController.GoToKidsColoring", 0x1667c7c, RET),
    Il2CppGate("UIController.GoToKidsGames2", 0x1667d3c, RET),
    Il2CppGate("GooglePurchase.IsPurchased", 0x2c9df30, RETURN_TRUE),
    // Force SetUnlocked body to treat state as true (hides LockObject)
    Il2CppGate("GameMenuItem.SetUnlocked.forceState", 0x165c3d4, MOV_W20_1),
)

private val IS_UNLOCKED_LOADS = longArrayOf(
    0x165c1d0,
    0x165c418,
    0x165c454,
    0x165c600,
    0x165ef78,
    0x165fb34,
    0x1664320,
    0x166bae8,
)

private val IS_TIMER_LOCKED_LOADS = longArrayOf(
    0x1656ee0,
    0x165c1d8,
    0x165c490,
    0x165ef98,
    0x166bd04,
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
            for (off in IS_UNLOCKED_LOADS) {
                if (off + 4 > raf.length()) continue
                raf.seek(off)
                raf.write(MOV_W8_1)
                logger.info("isUnlocked load @ 0x${off.toString(16)}")
            }
            for (off in IS_TIMER_LOCKED_LOADS) {
                if (off + 4 > raf.length()) continue
                raf.seek(off)
                raf.write(MOV_W8_0)
                logger.info("isTimerLocked load @ 0x${off.toString(16)}")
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
    description = "Unlocks levels, hides lock icons, disables ad/cross-promo hexes.",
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
