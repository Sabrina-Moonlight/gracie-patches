package app.template.patches.playandlearnwithkitty

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly

/**
 * Play and Learn with Kitty 13.4 (vc 134) — com.taptaptales.playandlearnwithkitty
 *
 * Corona SDK. Ads: IronSource + SuperAwesome + Kidoz Lua plugins (AdMob/Unity mediated).
 * Product adsfree / buyall in catalog.xml gates in-app no-ads state (Lua in resource.car).
 *
 * Patch: no-op show/load on all ad plugins; isLoaded always pushes false; mute Firebase logEvent.
 */

private val PLAY_AND_LEARN_WITH_KITTY = Compatibility(
    name = "Play and Learn with Kitty",
    packageName = "com.taptaptales.playandlearnwithkitty",
    apkFileType = ApkFileType.APK,
    appIconColor = 0xE91E63,
    targets = listOf(
        AppTarget(version = "13.4", versionCode = 134),
        AppTarget(version = null),
    ),
)

private object IronSourceShowFingerprint : Fingerprint(
    definingClass = "Lplugin/ironSource/LuaLoader\$show;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    strings = listOf("banner"),
)

private object IronSourceLoadFingerprint : Fingerprint(
    definingClass = "Lplugin/ironSource/LuaLoader\$load;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
)

private object IronSourceIsLoadedFingerprint : Fingerprint(
    definingClass = "Lplugin/ironSource/LuaLoader\$isLoaded;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    strings = listOf("banner", "isLoaded"),
)

private object SuperAwesomeShowFingerprint : Fingerprint(
    definingClass = "Lplugin/superawesome/LuaLoader\$Show;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
)

private object SuperAwesomeLoadFingerprint : Fingerprint(
    definingClass = "Lplugin/superawesome/LuaLoader\$Load;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
)

private object SuperAwesomeIsLoadedFingerprint : Fingerprint(
    definingClass = "Lplugin/superawesome/LuaLoader\$IsLoaded;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
    strings = listOf("isLoaded"),
)

private object KidozShowFingerprint : Fingerprint(
    definingClass = "Lplugin/kidoz/LuaLoader\$Show;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
)

private object KidozLoadFingerprint : Fingerprint(
    definingClass = "Lplugin/kidoz/LuaLoader\$Load;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
)

private object KidozIsLoadedFingerprint : Fingerprint(
    definingClass = "Lplugin/kidoz/LuaLoader\$IsLoaded;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
)

private object FirebaseLogEventFingerprint : Fingerprint(
    definingClass = "Lplugin/firebaseAnalytics/LuaLoader\$logEvent;",
    name = "invoke",
    returnType = "I",
    parameters = listOf("Lcom/naef/jnlua/LuaState;"),
)

@Suppress("unused")
val hideAdsUnlockAdsFreePatch = bytecodePatch(
    name = "Hide ads and unlock ads-free",
    description = "Blocks IronSource, SuperAwesome and Kidoz show/load, forces isLoaded false, mutes Firebase ad events. External and mediated ads stop on this build.",
    default = true,
) {
    compatibleWith(PLAY_AND_LEARN_WITH_KITTY)

    execute {
        IronSourceShowFingerprint.method.returnEarly(0)
        IronSourceLoadFingerprint.method.returnEarly(0)
        IronSourceIsLoadedFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                invoke-virtual {p1, v0}, Lcom/naef/jnlua/LuaState;->pushBoolean(Z)V
                const/4 v0, 0x1
                return v0
            """,
        )

        runCatching {
            SuperAwesomeShowFingerprint.method.returnEarly(0)
            SuperAwesomeLoadFingerprint.method.returnEarly(0)
            SuperAwesomeIsLoadedFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x0
                    invoke-virtual {p1, v0}, Lcom/naef/jnlua/LuaState;->pushBoolean(Z)V
                    const/4 v0, 0x1
                    return v0
                """,
            )
        }

        runCatching {
            KidozShowFingerprint.method.returnEarly(0)
            KidozLoadFingerprint.method.returnEarly(0)
            KidozIsLoadedFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x0
                    invoke-virtual {p1, v0}, Lcom/naef/jnlua/LuaState;->pushBoolean(Z)V
                    const/4 v0, 0x1
                    return v0
                """,
            )
        }

        runCatching {
            FirebaseLogEventFingerprint.method.returnEarly(0)
        }
    }
}
