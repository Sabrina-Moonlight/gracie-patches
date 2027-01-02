package app.template.patches.magicwidgets

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.returnEarly
import org.w3c.dom.Element

/**
 * Magic Widgets — com.photowidgets.magicwidgets
 * versionName 1.2.7.1, versionCode 100272, minSdk 21.
 *
 * VIP gate (GP path): Lzj/c;->e()Z reads SharedPreferences "mw_sub" key "v_s"
 * when isGP is true. Returning true unlocks VIP widgets/templates/images and
 * drives com.ads.base.d.e so the ad stack skips load/show for VIP users.
 *
 * Ads: com.ads.base / AppLovin MAX, AdMob, Pangle, Unity, InMobi, Vungle.
 * Central free-ad flag is Lcom/ads/base/d;->e:Z (set from e() in Application/splash).
 *
 * UI: hide floating "Claim coins" entry (R.id.magic_coins_entry) — free-coin
 * redeem path is redundant once VIP is forced.
 *
 * No PairIP. No Flutter. GP path only.
 * Server-side purchase restore may still re-check; local entitlement is forced.
 */

private val MAGIC_WIDGETS = Compatibility(
    name = "Magic Widgets",
    packageName = "com.photowidgets.magicwidgets",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x7C4DFF,
    targets = listOf(
        AppTarget(version = "1.2.7.1", versionCode = 100272, minSdk = 21),
        AppTarget(version = null),
    ),
)

/**
 * User VIP / premium status for GP builds.
 * Smali: Lzj/c; public static final e()Z — string "v_s" on SharedPreferences getBoolean.
 */
private object MagicWidgetsIsVipFingerprint : Fingerprint(
    definingClass = "Lzj/c;",
    name = "e",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = true,
    strings = listOf("v_s"),
    custom = { method, classDef ->
        classDef.type == "Lzj/c;" && method.name == "e" && method.returnType == "Z"
    },
)

/**
 * Ad factory / API entry: documents VIP branch path.
 * Smali: Lw2/d; public static a(Context, Lcom/ads/base/h;)Lcom/ads/base/c;
 */
private object MagicWidgetsAdApiVipBranchFingerprint : Fingerprint(
    definingClass = "Lw2/d;",
    name = "a",
    returnType = "Lcom/ads/base/c;",
    parameters = listOf(
        "Landroid/content/Context;",
        "Lcom/ads/base/h;",
    ),
    isStatic = true,
    strings = listOf("adapi-aplv-sw"),
)

/** Hide Claim coins floating entry in main layouts. */
private val hideClaimCoinsEntryPatch = resourcePatch {
    execute {
        val layouts = listOf(
            "res/layout/mw_activity_main.xml",
            "res/layout-v22/mw_activity_main.xml",
        )
        for (path in layouts) {
            try {
                document(path).use { doc ->
                    val nodes = doc.getElementsByTagName("*")
                    for (i in 0 until nodes.length) {
                        val el = nodes.item(i) as? Element ?: continue
                        val id = el.getAttribute("android:id").ifEmpty {
                            el.getAttributeNS("http://schemas.android.com/apk/res/android", "id")
                        }
                        if (id == "@id/magic_coins_entry" || id == "@+id/magic_coins_entry") {
                            el.setAttribute("android:visibility", "gone")
                        }
                    }
                }
            } catch (_: Exception) {
                // layout-v22 may be absent on some builds
            }
        }
    }
}

@Suppress("unused")
val unlockVipRemoveAdsPatch = bytecodePatch(
    name = "Unlock VIP and remove ads",
    description = "Forces local VIP entitlement (GP prefs path) so premium widgets unlock and the ad stack treats the user as VIP (no load/show). Hides the Claim coins floating entry. Does not simulate Play purchases; server restore may still validate.",
    default = true,
) {
    compatibleWith(MAGIC_WIDGETS)
    dependsOn(hideClaimCoinsEntryPatch)

    execute {
        // VIP gate: all content locks + drives ads free flag
        MagicWidgetsIsVipFingerprint.method.returnEarly(true)

        // Resolve ad-api fingerprint so Morphe reports match; behavior covered by VIP gate
        MagicWidgetsAdApiVipBranchFingerprint.method
    }
}
