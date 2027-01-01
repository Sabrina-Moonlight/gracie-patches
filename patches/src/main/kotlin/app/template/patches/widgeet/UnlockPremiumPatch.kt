package app.template.patches.widgeet

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly

private val WIDGEET = Compatibility(
    name = "Widgeet",
    packageName = "art.widgeet.android",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x6C5CE7,
    targets = listOf(AppTarget(version = "1.1.4.3")),
)

// --- Premium: MyEntitlementInfo isActive (app bean) ---

/**
 * Lf19 primary constructor — p2 = isActive.
 * Confirmed smali 1.1.4.3 / vc 91 (MyEntitlementInfo).
 */
private object WidgeetMyEntitlementInfoCtorFingerprint : Fingerprint(
    definingClass = "Lf19;",
    name = "<init>",
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "Z",
        "Z",
        "J",
        "J",
        "Ljava/lang/Long;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Z",
        "Ljava/lang/Long;",
        "Ljava/lang/Long;",
        "J",
        "Ljava/lang/String;",
    ),
    custom = { method, classDef ->
        classDef.type == "Lf19;" &&
            method.name == "<init>" &&
            method.parameterTypes.size == 13 &&
            method.parameterTypes.getOrNull(1) == "Z"
    },
)

/**
 * Lzre;->b(La73)Ljava/lang/Object;
 * Looks up entitlement id "unlock_all" and returns Boolean(isActive).
 */
private object WidgeetUnlockAllActiveFingerprint : Fingerprint(
    definingClass = "Lzre;",
    name = "b",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("La73;"),
    strings = listOf("unlock_all"),
)

// --- Premium: RevenueCat EntitlementInfo isActive ---

/**
 * Ltx4 constructor — p2 = isActive (field Y).
 */
private object WidgeetRcEntitlementInfoCtorFingerprint : Fingerprint(
    definingClass = "Ltx4;",
    name = "<init>",
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "Z",
        "Z",
        "Lf6a;",
        "Ljava/util/Date;",
        "Ljava/util/Date;",
        "Ljava/util/Date;",
        "Lnzc;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Z",
        "Ljava/util/Date;",
        "Ljava/util/Date;",
        "Lrp9;",
        "Lorg/json/JSONObject;",
        "Lwne;",
    ),
    custom = { method, classDef ->
        classDef.type == "Ltx4;" &&
            method.name == "<init>" &&
            method.parameterTypes.size == 16 &&
            method.parameterTypes.getOrNull(1) == "Z"
    },
)

// --- Widget catalog VIP flags ---

/**
 * Lyxd constructor — p3 = isVip (field c). Force false so catalog widgets are not VIP-gated.
 */
private object WidgeetWidgetStyleVipCtorFingerprint : Fingerprint(
    definingClass = "Lyxd;",
    name = "<init>",
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "I",
        "Z",
        "Luwd;",
        "F",
        "I",
    ),
    custom = { method, classDef ->
        classDef.type == "Lyxd;" &&
            method.name == "<init>" &&
            method.parameterTypes.size == 6 &&
            method.parameterTypes.getOrNull(2) == "Z"
    },
)

/**
 * Lnvd;->a(Lovd;)Z — isVipRequired for tip-calc widget. True = needs VIP. Force false.
 */
private object WidgeetTipCalcVipRequiredFingerprint : Fingerprint(
    definingClass = "Lnvd;",
    name = "a",
    isStatic = true,
    returnType = "Z",
    parameters = listOf("Lovd;"),
    strings = listOf("16a5fc0f"),
)

// --- Ads ---

/** MobileAds.a(Context, callback) — AdMob initialize. */
private object WidgeetMobileAdsInitFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/ads/MobileAds;",
    name = "a",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;", "Lka;"),
)

// --- Trackers ---

/** AnalyticsInitializer.b(Context) — startup analytics. */
private object WidgeetAnalyticsInitFingerprint : Fingerprint(
    definingClass = "Lcom/leaves/analytics/AnalyticsInitializer;",
    name = "b",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Landroid/content/Context;"),
)

val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium and remove ads",
    description = "Unlocks premium (RevenueCat unlock_all / MyEntitlementInfo isActive, widget VIP flags) and disables AdMob init and analytics startup.",
) {
    compatibleWith(WIDGEET)

    execute {
        // 1) MyEntitlementInfo.isActive always true
        WidgeetMyEntitlementInfoCtorFingerprint.method.addInstructions(
            0,
            """
                const/4 p2, 0x1
            """,
        )

        // 2) unlock_all active query always Boolean.TRUE
        WidgeetUnlockAllActiveFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                invoke-static {v0}, Ljava/lang/Boolean;->valueOf(Z)Ljava/lang/Boolean;
                move-result-object v0
                return-object v0
            """,
        )

        // 3) RC EntitlementInfo.isActive always true
        runCatching {
            WidgeetRcEntitlementInfoCtorFingerprint.method.addInstructions(
                0,
                """
                    const/4 p2, 0x1
                """,
            )
        }

        // 4) Widget style catalog isVip always false (no VIP gate on styles)
        runCatching {
            WidgeetWidgetStyleVipCtorFingerprint.method.addInstructions(
                0,
                """
                    const/4 p3, 0x0
                """,
            )
        }

        // 5) Tip-calc isVipRequired always false
        runCatching {
            WidgeetTipCalcVipRequiredFingerprint.method.returnEarly(false)
        }

        // 6) AdMob initialize nop
        runCatching { WidgeetMobileAdsInitFingerprint.method.returnEarly() }

        // 7) Analytics startup nop
        runCatching {
            WidgeetAnalyticsInitFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x0
                    return-object v0
                """,
            )
        }
    }
}
