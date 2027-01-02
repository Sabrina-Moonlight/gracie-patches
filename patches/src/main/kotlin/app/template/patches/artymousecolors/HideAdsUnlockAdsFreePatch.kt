package app.template.patches.artymousecolors

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.inputStreamFromBundledResource
import java.util.logging.Logger

/**
 * Arty Mouse Colors (com.taptaptales.artymousecolors) vc 81 — v2
 *
 * Corona SDK (libcorona.so) + IronSource / SuperAwesome / Kidoz + Firebase Analytics.
 * Same family as Play and Learn with Kitty.
 *
 * Ads (external SDK): show/load returnEarly(0); isLoaded pushBoolean(false)+return 1.
 * Ads (internal / cross-promo UI e.g. Strawberry Shortcake ADVERTISING popup):
 *   blank MoreApps/shop/free-ads art + same-length resource.car module path renames
 *   so crossselling / crosspromotion / adsmanager modules fail require and UI is not created.
 */

private val ARTY_MOUSE_COLORS = Compatibility(
    name = "Arty Mouse Colors",
    packageName = "com.taptaptales.artymousecolors",
    apkFileType = ApkFileType.APK,
    appIconColor = 0xFF9800,
    targets = listOf(
        AppTarget(version = "81", versionCode = 81),
        AppTarget(version = null),
    ),
)

private object IronSourceShowFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    strings = listOf("rewardedVideo", "offerwall", "position"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/ironSource/LuaLoader\$show;" && method.name == "invoke"
    },
)

private object IronSourceLoadFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    strings = listOf("tablet", "placement"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/ironSource/LuaLoader\$load;" && method.name == "invoke"
    },
)

private object IronSourceIsLoadedFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    strings = listOf("rewardedVideo", "offerwall", "interstitial"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/ironSource/LuaLoader\$isLoaded;" && method.name == "invoke"
    },
)

private object SuperAwesomeShowFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    strings = listOf("superawesome"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/superawesome/LuaLoader\$Show;" && method.name == "invoke"
    },
)

private object SuperAwesomeLoadFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/superawesome/LuaLoader\$Load;" && method.name == "invoke"
    },
)

private object SuperAwesomeIsLoadedFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/superawesome/LuaLoader\$IsLoaded;" && method.name == "invoke"
    },
)

private object KidozShowFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/kidoz/LuaLoader\$Show;" && method.name == "invoke"
    },
)

private object KidozLoadFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/kidoz/LuaLoader\$Load;" && method.name == "invoke"
    },
)

private object KidozIsLoadedFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/kidoz/LuaLoader\$IsLoaded;" && method.name == "invoke"
    },
)

private object FirebaseLogEventFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    custom = { method, classDef ->
        classDef.type == "Lplugin/firebaseAnalytics/LuaLoader\$logEvent;" && method.name == "invoke"
    },
)

/** Blank 1x1-style PNGs bundled under resources/artymousecolors. */
private val UI_ASSET_REPLACEMENTS = listOf(
    "assets/resource/common/freeadsbutton.png" to "freeadsbutton.png",
    "assets/resource/common/moreappsframe.png" to "moreappsframe.png",
    "assets/resource/common/moreappsmask.png" to "moreappsmask.png",
    "assets/resource/common/shopbutton.png" to "shopbutton.png",
    "assets/resource/marketingpopups/moreappbg.png" to "moreappbg.png",
    "assets/resource/parentsarea/moreappsbutton.png" to "moreappsbutton.png",
    "assets/resource/parentsarea/moreappsbutton_tap.png" to "moreappsbutton_tap.png",
)

/**
 * Same-length renames so Corona require of promo / cross-sell / ads modules fails.
 * Covers the Strawberry Shortcake-style crosspromotion popup (ADVERTISING).
 */
private val CAR_MODULE_RENAMES = listOf(
    "core.libs.crossselling.moreappsbutton" to "core.libs.crossselling.xoreappsbutton",
    "core.libs.crossselling.moreappspopup" to "core.libs.crossselling.xoreappspopup",
    "core.libs.crossselling.storebutton" to "core.libs.crossselling.xtorebutton",
    "core.libs.crossselling.crosspromotionbanner" to "core.libs.crossselling.xrosspromotionbanner",
    "core.libs.crossselling.singleappbannermanager" to "core.libs.crossselling.xingleappbannermanager",
    "core.libs.crossselling.singlebannerpopup" to "core.libs.crossselling.xinglebannerpopup",
    "core.ads.adsfreebutton" to "core.ads.xdsfreebutton",
    "core.ads.adsmanager" to "core.ads.xdsmanager",
    "core.ads.adsmanager_complete" to "core.ads.xdsmanager_complete",
    "core.ads.crosspromotion" to "core.ads.xrosspromotion",
    "core.ads.oemmanager" to "core.ads.xemmanager",
    "scenes.lib.singlebannerpopup" to "scenes.lib.xinglebannerpopup",
)

private fun ByteArray.indexOfSlice(needle: ByteArray, from: Int = 0): Int {
    outer@ for (i in from..size - needle.size) {
        for (j in needle.indices) {
            if (this[i + j] != needle[j]) continue@outer
        }
        return i
    }
    return -1
}

private fun pushFalseAndReturn1(): String = """
    |const/4 v0, 0x0
    |invoke-virtual {p1, v0}, Lcom/naef/jnlua/LuaState;->pushBoolean(Z)V
    |const/4 v0, 0x1
    |return v0
""".trimMargin()

private val hidePromoUiAndCarPatch = rawResourcePatch(
    name = "Hide promo UI and break cross-sell modules",
    description = "Blanks MoreApps/shop art and renames crosspromotion/adsmanager paths in resource.car so internal ADVERTISING popups are not created.",
) {
    compatibleWith(ARTY_MOUSE_COLORS)

    execute {
        val log = Logger.getLogger("artymousecolors")

        for ((apkPath, resourceName) in UI_ASSET_REPLACEMENTS) {
            val stream = inputStreamFromBundledResource("artymousecolors", resourceName)
                ?: throw PatchException("missing bundled resource artymousecolors/$resourceName")
            val target = get(apkPath, true)
            stream.use { input -> target.outputStream().use { out -> input.copyTo(out) } }
            log.info("blanked $apkPath")
        }

        val car = get("assets/resource.car", true)
        if (!car.exists()) {
            throw PatchException("assets/resource.car missing")
        }

        val bytes = car.readBytes()
        var changed = 0
        for ((old, new) in CAR_MODULE_RENAMES) {
            require(old.length == new.length) { "length mismatch: $old -> $new" }
            val oldB = old.toByteArray(Charsets.ISO_8859_1)
            val newB = new.toByteArray(Charsets.ISO_8859_1)
            var idx = 0
            var n = 0
            while (true) {
                val at = bytes.indexOfSlice(oldB, idx)
                if (at < 0) break
                for (k in newB.indices) bytes[at + k] = newB[k]
                n++
                idx = at + oldB.size
            }
            if (n > 0) {
                log.info("resource.car: $old ($n)")
                changed += n
            } else {
                log.warning("resource.car: no hit $old")
            }
        }
        if (changed == 0) {
            throw PatchException("resource.car: zero module path replacements")
        }
        car.writeBytes(bytes)
        log.info("resource.car replacements: $changed")
    }
}

@Suppress("unused")
val hideAdsUnlockAdsFreePatch = bytecodePatch(
    name = "Hide ads and unlock ads-free",
    description = "Blocks IronSource, SuperAwesome and Kidoz ads; blanks MoreApps and shop button art; renames crossselling, crosspromotion and adsmanager paths in resource.car so internal ADVERTISING / promo UI is not created.",
    default = true,
) {
    compatibleWith(ARTY_MOUSE_COLORS)
    dependsOn(hidePromoUiAndCarPatch)

    execute {
        IronSourceShowFingerprint.method.returnEarly(0)
        IronSourceLoadFingerprint.method.returnEarly(0)
        IronSourceIsLoadedFingerprint.method.addInstructions(0, pushFalseAndReturn1())

        runCatching {
            SuperAwesomeShowFingerprint.method.returnEarly(0)
            SuperAwesomeLoadFingerprint.method.returnEarly(0)
            SuperAwesomeIsLoadedFingerprint.method.addInstructions(0, pushFalseAndReturn1())
        }
        runCatching {
            KidozShowFingerprint.method.returnEarly(0)
            KidozLoadFingerprint.method.returnEarly(0)
            KidozIsLoadedFingerprint.method.addInstructions(0, pushFalseAndReturn1())
        }
        runCatching {
            FirebaseLogEventFingerprint.method.returnEarly(0)
        }
    }
}
