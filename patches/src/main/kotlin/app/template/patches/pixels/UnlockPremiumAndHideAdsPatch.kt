package app.template.patches.pixels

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
 * Pixels (com.tribalfs.pixels) 4.42 (vc 321).
 *
 * Premium unlocks: unlimited custom resolutions, resolution shortcuts,
 * Tasker/Automate integration, QS tile, remove ads.
 *
 * Gate is Play Billing purchase state (PairIP + heavy R8). Strategy:
 *  1. Purchase.getPurchaseState() → 1 (PURCHASED)
 *  2. Purchase.isAcknowledged() → true
 *  3. Inject synthetic purchases into onQueryPurchasesResponse list
 *  4. No-op MobileAds.initialize / AdView load paths that leave black boxes
 *  5. BannerAddPreference.bind → no-op (no banner container load)
 *  6. PairIP license checks skipped via shared depends (if present)
 *
 * Does not require arm64 split for these DEX hooks.
 */
private val PIXELS = Compatibility(
    name = "Pixels",
    packageName = "com.tribalfs.pixels",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x3F51B5,
    targets = listOf(
        AppTarget(version = "4.42", versionCode = 321),
        AppTarget(version = null),
    ),
)

private const val HELPER =
    "Lapp/template/extension/shared/PixelsUnlockHelper;"

private object PurchaseStateFingerprint : Fingerprint(
    definingClass = "Lcom/android/billingclient/api/Purchase;",
    name = "getPurchaseState",
    returnType = "I",
    parameters = emptyList(),
    accessFlags = listOf(AccessFlags.PUBLIC),
)

private object PurchaseAcknowledgedFingerprint : Fingerprint(
    definingClass = "Lcom/android/billingclient/api/Purchase;",
    name = "isAcknowledged",
    returnType = "Z",
    parameters = emptyList(),
    accessFlags = listOf(AccessFlags.PUBLIC),
)

/**
 * BillingClient query path that delivers List&lt;Purchase&gt; to the app.
 * Signature varies by Billing library version; match by defining class + name.
 */
private object QueryPurchasesResponseFingerprint : Fingerprint(
    definingClass = "Lcom/android/billingclient/api/PurchasesResponseListener;",
    name = "onQueryPurchasesResponse",
    returnType = "V",
    parameters = listOf(
        "Lcom/android/billingclient/api/BillingResult;",
        "Ljava/util/List;",
    ),
)

private object MobileAdsInitializeFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/ads/MobileAds;",
    name = "initialize",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
)

private object BannerAddPreferenceBindFingerprint : Fingerprint(
    definingClass = "Lcom/tribalfs/pixels/ui/prefs/BannerAddPreference;",
    name = "r",
    returnType = "V",
    parameters = listOf("Lp2/a0;"),
)

@Suppress("unused")
val unlockPremiumAndHideAdsPatch = bytecodePatch(
    name = "Unlock premium and hide ads",
    description = "Forces Play Billing purchases to look owned, skips ad init, and avoids banner placeholders.",
    default = true,
) {
    compatibleWith(PIXELS)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    extendWith("extensions/extension.mpe")

    execute {
        // Billing ownership
        runCatching { PurchaseStateFingerprint.method.returnEarly(1) }
        runCatching { PurchaseAcknowledgedFingerprint.method.returnEarly(true) }
        runCatching {
            QueryPurchasesResponseFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p2 }, $HELPER->withSyntheticPurchases(Ljava/util/List;)Ljava/util/List;
                    move-result-object p2
                """.trimIndent(),
            )
        }

        // Ads: skip GMA init (no network ad fill → less chance of black boxes)
        runCatching { MobileAdsInitializeFingerprint.method.returnEarly() }

        // Banner preference: do not attach ad into preference layout
        runCatching { BannerAddPreferenceBindFingerprint.method.returnEarly() }
    }
}
