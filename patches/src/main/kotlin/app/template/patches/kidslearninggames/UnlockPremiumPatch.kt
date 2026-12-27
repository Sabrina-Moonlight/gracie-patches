package app.template.patches.kidslearninggames

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.firebase.spoofFirebaseCertHashPatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch

/**
 * Kids Learning Games (com.joongly.kids.learning.games) 1.29 (vc 26).
 *
 * Unity + IL2CPP + Play Billing. Metadata shows:
 *   CheckFullVersion, SecretUnlockAll, SecretUnlockMethod, SetUnlocked,
 *   ClickOnLockedItem, IsPurchased, got_full_version, isUnlocked.
 *
 * This patch is DEX-only:
 * - Purchase.getPurchaseState → PURCHASED (1)
 * - Purchase.isAcknowledged → true
 * - onQueryPurchasesResponse → inject synthetic purchases
 * - UnityPlayerActivity.onCreate / onResume → write PlayerPrefs flags
 *
 * Native IL2CPP gates need libil2cpp.so (arm64 split) + Il2CppDumper offsets.
 * Without the split, levels may still lock if the game never re-reads billing.
 * Deliver arm64 APKS for a follow-up native patch.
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

private const val HELPER =
    "Lapp/template/extension/shared/KidsLearningGamesUnlockHelper;"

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
    description = "Unlocks premium levels via billing spoof + PlayerPrefs (DEX). Native gates need arm64 libil2cpp.",
    default = true,
) {
    compatibleWith(KIDS_LEARNING_GAMES)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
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
