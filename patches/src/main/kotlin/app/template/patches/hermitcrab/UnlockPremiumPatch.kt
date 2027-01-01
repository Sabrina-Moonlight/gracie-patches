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
 * v6 (reviewed safe):
 * 1) Lyv3.a()Z → true — features entitled (primary unlock).
 * 2) Lxv3.a(String,Activity,Ljs) → no purchase launch.
 * 3) Liq1.g / f processProductDetails → skip so Play prices not applied to rows.
 * 4) PremiumInfoCard paths → soft skip (promo cards).
 *
 * Does NOT nop Lcm.a: that method is the "not entitled → show Premium Features
 * list" fallback used from Lite Apps / Print / Backup / etc. With (1) true the
 * app takes the entitled branch and never needs cm.a for those features.
 * Nopping cm.a risked silent no-op if any cold path still called it (e.g. d0).
 *
 * Local entitlement only. No ads / PairIP in this build.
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
    description = "Unlocks Hermit Crab premium features, blocks purchase flow, and skips Play price catalog apply. Does not touch the Premium Features fallback screen path so Lite Apps and other features keep working. Local entitlement only.",
    default = true,
) {
    compatibleWith(HERMIT_CRAB)

    execute {
        // Primary unlock: every product status reports entitled
        HermitPurchaseStatusIsEntitledFingerprint.method.returnEarly(true)

        // Block billing launch UI
        HermitPurchaseManagerLaunchFingerprint.method.returnEarly()

        // Do not write Play ProductDetails prices onto feature rows
        HermitProcessProductDetailsFingerprint.method.returnEarly()
        runCatching { HermitProcessProductDetailsSingleFingerprint.method.returnEarly() }

        // Soft-skip upgrade promo cards only (string fingerprints may miss)
        runCatching { HermitPremiumInfoCardFingerprint.method.returnEarly(null) }
        runCatching { HermitPremiumInfoCardAltFingerprint.method.returnEarly(null) }
    }
}
