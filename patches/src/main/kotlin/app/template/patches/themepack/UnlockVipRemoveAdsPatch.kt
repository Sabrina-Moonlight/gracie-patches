package app.template.patches.themepack

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private val THEMEPACK = Compatibility(
    name = "ThemePack Icon Changer",
    packageName = "com.iconchanger.widget.theme.shortcut",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x7C4DFF,
    targets = listOf(AppTarget(version = "1.0.0.4458")),
)

private const val LIC = "Lcom/pairip/licensecheck/LicenseClient;"
private const val STATE = "Lcom/pairip/licensecheck/LicenseClient\$LicenseCheckState;"
private const val SIG = "Lcom/pairip/SignatureCheck;"
private const val VM = "Lcom/pairip/VMRunner;"
private const val SL = "Lcom/pairip/StartupLauncher;"
private const val PAIRIP_APP = "Lcom/pairip/application/Application;"
private const val REAL_APP = "Lcom/iconchanger/shortcut/ShortCutApplication;"
private const val PROVIDER = "Lcom/pairip/licensecheck/LicenseContentProvider;"

// --- VIP ---
private object ThemepackVipGateFingerprint : Fingerprint(
    definingClass = "Lbr/f;",
    name = "a",
    isStatic = true,
    returnType = "Z",
    parameters = emptyList(),
)

private object ThemepackLockIsLockFingerprint : Fingerprint(
    definingClass = "Lcom/iconchanger/shortcut/common/model/Lock;",
    name = "isLock",
    returnType = "Z",
    parameters = emptyList(),
)

// Ads
private object ThemepackOlaexShowRewarded1Fingerprint : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAds;",
    name = "showRewardedAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
)

private object ThemepackOlaexShowRewarded2Fingerprint : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAds;",
    name = "showRewardedAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
)

private object ThemepackOlaexManagerShowAd1Fingerprint : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAdManager;",
    name = "showAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
)

private object ThemepackOlaexManagerShowAd2Fingerprint : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAdManager;",
    name = "showAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
)

private object ThemepackMobileAdsInit1Fingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/ads/MobileAds;",
    name = "initialize",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

private object ThemepackMobileAdsInit2Fingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/ads/MobileAds;",
    name = "initialize",
    isStatic = true,
    returnType = "V",
    parameters = listOf(
        "Landroid/content/Context;",
        "Lcom/google/android/gms/ads/initialization/OnInitializationCompleteListener;",
    ),
)

/**
 * Delete libpairipcore.so from every ABI so even a missed loadLibrary path
 * cannot SIGSEGV inside PairIP native.
 */
private val themepackDeletePairipNativePatch = rawResourcePatch(
    name = "ThemePack delete PairIP native",
    description = "Removes libpairipcore.so from lib/* so native PairIP cannot run.",
) {
    compatibleWith(THEMEPACK)
    execute {
        val libRoot = get("lib")
        if (!libRoot.exists() || !libRoot.isDirectory) return@execute
        libRoot.listFiles()?.filter { it.isDirectory }?.forEach { abiDir ->
            val so = abiDir.resolve("libpairipcore.so")
            if (so.exists()) {
                so.delete()
            }
        }
    }
}

/** Manifest: Application → real class, drop LicenseActivity + CHECK_LICENSE. */
private val themepackPairIpManifestPatch = resourcePatch(
    name = "ThemePack PairIP manifest",
    description = "Replaces PairIP Application with ShortCutApplication, removes LicenseActivity.",
) {
    compatibleWith(THEMEPACK)
    execute {
        document("AndroidManifest.xml").use { doc ->
            val app = doc.getElementsByTagName("application").item(0) as? org.w3c.dom.Element
            app?.setAttribute("android:name", "com.iconchanger.shortcut.ShortCutApplication")

            val activities = doc.getElementsByTagName("activity")
            for (i in activities.length - 1 downTo 0) {
                val el = activities.item(i) as? org.w3c.dom.Element ?: continue
                if (el.getAttribute("android:name").contains("LicenseActivity")) {
                    el.parentNode.removeChild(el)
                }
            }

            val permissions = doc.getElementsByTagName("uses-permission")
            for (i in permissions.length - 1 downTo 0) {
                val el = permissions.item(i) as? org.w3c.dom.Element ?: continue
                if (el.getAttribute("android:name").contains("CHECK_LICENSE")) {
                    el.parentNode.removeChild(el)
                }
            }

            // Drop PairIP LicenseContentProvider if present (avoids early native paths)
            val providers = doc.getElementsByTagName("provider")
            for (i in providers.length - 1 downTo 0) {
                val el = providers.item(i) as? org.w3c.dom.Element ?: continue
                val name = el.getAttribute("android:name")
                if (name.contains("pairip") || name.contains("LicenseContentProvider")) {
                    el.parentNode.removeChild(el)
                }
            }
        }
    }
}

private fun BytecodePatchContext.killThemePackPairIp() {
    // CRITICAL: VMRunner.<clinit> must not System.loadLibrary("pairipcore")
    // returnEarly alone can leave residual body depending on util; force empty body.
    mutableClassDefByOrNull(VM)?.methods?.firstOrNull { it.name == "<clinit>" }
        ?.apply {
            addInstructions(
                0,
                """
                    return-void
                """.trimIndent(),
            )
        }
    mutableClassDefByOrNull(VM)?.methods?.firstOrNull { it.name == "invoke" }
        ?.apply {
            addInstructions(
                0,
                """
                    const/4 v0, 0x0
                    return-object v0
                """.trimIndent(),
            )
        }
    // setContext / executeVM entry points used before invoke
    mutableClassDefByOrNull(VM)?.methods?.filter {
        it.name == "setContext" || it.name == "executeVM" || it.name == "tryOpen" ||
            it.name == "readByteCode" || it.name == "create"
    }?.forEach { m ->
        runCatching {
            when (m.returnType) {
                "V" -> m.returnEarly()
                "Z" -> m.addInstructions(0, "const/4 v0, 0x0\nreturn v0")
                "Ljava/lang/Object;" -> m.addInstructions(0, "const/4 v0, 0x0\nreturn-object v0")
                else -> m.returnEarly()
            }
        }
    }

    mutableClassDefByOrNull(SIG)?.methods?.firstOrNull { it.name == "verifyIntegrity" }
        ?.apply { returnEarly() }
    mutableClassDefByOrNull(SIG)?.methods?.firstOrNull { it.name == "verifySignatureMatches" }
        ?.apply {
            addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """.trimIndent(),
            )
        }
    mutableClassDefByOrNull(SL)?.methods?.firstOrNull { it.name == "launch" }
        ?.apply { returnEarly() }

    // PairIP Application.attachBaseContext → only real super (no VM/Signature/License)
    mutableClassDefByOrNull(PAIRIP_APP)?.methods?.firstOrNull { it.name == "attachBaseContext" }
        ?.apply {
            addInstructions(
                0,
                """
                    invoke-super {p0, p1}, $REAL_APP->attachBaseContext(Landroid/content/Context;)V
                    return-void
                """.trimIndent(),
            )
        }

    mutableClassDefByOrNull(PROVIDER)?.methods?.firstOrNull { it.name == "onCreate" }
        ?.apply {
            addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """.trimIndent(),
            )
        }

    mutableClassDefByOrNull(LIC)?.methods?.firstOrNull {
        it.name == "checkLicense" && it.parameterTypes.size == 1
    }?.apply { returnEarly() }

    mutableClassDefByOrNull(LIC)?.methods?.firstOrNull { it.name == "initializeLicenseCheck" }
        ?.apply {
            addInstructions(
                0,
                """
                    sget-object v0, $STATE->LOCAL_CHECK_OK:$STATE
                    sput-object v0, $LIC->licenseCheckState:$STATE
                    return-void
                """.trimIndent(),
            )
        }

    listOf(
        "bindToLicensingService",
        "initiateFreshLicensingServiceConnection",
        "processResponse",
        "handleError",
        "startPaywallActivity",
        "startErrorDialogActivity",
        "startLicenseActivity",
        "scheduleAppShutdown",
        "scheduleRepeatedLicenseCheck",
        "connectToLicensingService",
    ).forEach { name ->
        mutableClassDefByOrNull(LIC)?.methods?.filter { it.name == name }?.forEach {
            runCatching { it.returnEarly() }
        }
    }

    mutableClassDefByOrNull(LIC)?.methods?.firstOrNull { it.name == "performLocalInstallerCheck" }
        ?.apply {
            addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """.trimIndent(),
            )
        }
    mutableClassDefByOrNull(LIC)?.methods?.firstOrNull { it.name == "isLocalCheckPassed" }
        ?.apply {
            addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """.trimIndent(),
            )
        }

    mutableClassDefByOrNull("Lcom/pairip/licensecheck/LicenseActivity;")?.methods?.forEach { m ->
        when (m.name) {
            "onStart", "showPaywallAndCloseApp", "showErrorDialog", "onCreate" ->
                runCatching {
                    m.addInstructions(
                        0,
                        """
                            invoke-virtual {p0}, Lcom/pairip/licensecheck/LicenseActivity;->finish()V
                            return-void
                        """.trimIndent(),
                    )
                }
        }
    }

    // Neutralize external callers of VMRunner.invoke (non-pairip packages)
    classDefForEach { classDef ->
        if (classDef.type.startsWith("Lcom/pairip/")) return@classDefForEach
        val callers = classDef.methods.filter { method ->
            method.implementation?.instructions?.any { insn ->
                insn.opcode.name.startsWith("INVOKE") &&
                    (insn as? ReferenceInstruction)?.reference.let { ref ->
                        ref is MethodReference &&
                            ref.definingClass == VM &&
                            ref.name == "invoke"
                    }
            } == true
        }
        if (callers.isEmpty()) return@classDefForEach
        val mutableClass = mutableClassDefByOrNull(classDef.type) ?: return@classDefForEach
        for (method in callers) {
            mutableClass.methods.firstOrNull {
                it.name == method.name && it.returnType == method.returnType
            }?.returnEarly()
        }
    }
}

@Suppress("unused")
val unlockVipRemoveAdsPatch = bytecodePatch(
    name = "Unlock VIP and remove ads",
    description = "Unlocks ThemePack VIP; kills PairIP (empty VMRunner clinit, no loadLibrary, " +
        "delete libpairipcore.so, Application→ShortCutApplication, LicenseClient OK); " +
        "spoofs Play install; blocks Olaex/MobileAds. Local entitlement only.",
) {
    compatibleWith(THEMEPACK)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
        themepackPairIpManifestPatch,
        themepackDeletePairipNativePatch,
    )

    execute {
        ThemepackVipGateFingerprint.method.returnEarly(true)
        runCatching { ThemepackLockIsLockFingerprint.method.returnEarly(false) }

        killThemePackPairIp()

        runCatching { ThemepackOlaexShowRewarded1Fingerprint.method.returnEarly() }
        runCatching { ThemepackOlaexShowRewarded2Fingerprint.method.returnEarly() }
        runCatching { ThemepackOlaexManagerShowAd1Fingerprint.method.returnEarly() }
        runCatching { ThemepackOlaexManagerShowAd2Fingerprint.method.returnEarly() }
        runCatching { ThemepackMobileAdsInit1Fingerprint.method.returnEarly() }
        runCatching { ThemepackMobileAdsInit2Fingerprint.method.returnEarly() }
    }
}
