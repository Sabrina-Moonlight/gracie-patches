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
 * Corona SDK. Ads: IronSource + SuperAwesome + Kidoz Lua plugins.
 * v3: custom= anchors for inner classes (device miss on v1/v2 string-only match).
 * isLoaded pushes false on Lua stack (required); show/load returnEarly(0).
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

@Suppress("unused")
val hideAdsUnlockAdsFreePatch = bytecodePatch(
    name = "Hide ads and unlock ads-free",
    description = "Blocks IronSource, SuperAwesome and Kidoz show/load, forces isLoaded false on the Lua stack, mutes Firebase ad events. Corona external and mediated ads stop on this build.",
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
