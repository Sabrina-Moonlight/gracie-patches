package app.template.patches.hermitcrab

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly

/**
 * Hermit Crab — com.chimbori.hermitcrab
 * versionName 32.1.2, versionCode 320102, minSdk 32.
 *
 * 1) Lyv3.a()Z → true (features entitled).
 * 2) Lxv3.a(String,Activity,Ljs) → no purchase UI.
 * 3) Skip processProductDetails catalog apply (Liq1.g / f) so Play price
 *    strings are not written onto product rows (settings $ buttons).
 * 4) Soft-skip PremiumInfoCard upgrade promo paths.
 *
 * Local entitlement only. No ads / PairIP.
 */

private val HERMIT_CRAB = Compatibility(
    name = "Hermit Crab",
    packageName = "com.chimbori.hermitcrab",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x4CAF50,
    targets = listOf(
        AppTarget(version = "32.1.2", versionCode = 320102, minSdk = 32),
        AppTarget(version = null),
    ),
)

private object HermitPurchaseStatusIsEntitledFingerprint : Fingerprint(
    definingClass = "Lyv3;",
    name = "a",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = false,
)

private object HermitPurchaseManagerLaunchFingerprint : Fingerprint(
    definingClass = "Lxv3;",
    name = "a",
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "Landroid/app/Activity;",
        "Ljs;",
    ),
)

/** Applies Play ProductDetails (incl. price) onto catalog products. */
private object HermitProcessProductDetailsFingerprint : Fingerprint(
    definingClass = "Liq1;",
    name = "g",
    returnType = "V",
    parameters = listOf(
        "Ljava/util/ArrayList;",
        "Liv;",
        "Lo23;",
    ),
    strings = listOf("processProductDetails", "GooglePlayBilling"),
)

/** Single-product processProductDetails helper that writes price fields. */
private object HermitProcessProductDetailsSingleFingerprint : Fingerprint(
    definingClass = "Liq1;",
    name = "f",
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "Lun4;",
        "Ljava/lang/String;",
    ),
    strings = listOf("processProductDetails"),
)

private object HermitPremiumInfoCardFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    strings = listOf(
        "Upgrade to Premium",
        "PremiumInfoCard",
        "introCardPremium",
        "Card: Paid Premium",
    ),
)

private object HermitPremiumInfoCardAltFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    strings = listOf(
        "PremiumInfoCard",
        "Card: Paid Premium",
        "InfoCard",
    ),
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium",
    description = "Unlocks Hermit Crab premium, blocks purchase flow, skips Play price catalog apply so settings do not keep $ buttons, and soft-skips upgrade cards. Local entitlement only.",
    default = true,
) {
    compatibleWith(HERMIT_CRAB)

    execute {
        HermitPurchaseStatusIsEntitledFingerprint.method.returnEarly(true)
        HermitPurchaseManagerLaunchFingerprint.method.returnEarly()

        // Do not apply Play ProductDetails prices onto feature rows
        HermitProcessProductDetailsFingerprint.method.returnEarly()
        runCatching { HermitProcessProductDetailsSingleFingerprint.method.returnEarly() }

        runCatching { HermitPremiumInfoCardFingerprint.method.returnEarly(null) }
        runCatching { HermitPremiumInfoCardAltFingerprint.method.returnEarly(null) }
    }
}
