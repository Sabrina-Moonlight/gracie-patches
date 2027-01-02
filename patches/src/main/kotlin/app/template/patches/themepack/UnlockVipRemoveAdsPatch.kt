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

private val THEMEPACK = Compatibility(
    name = "ThemePack Icon Changer",
    packageName = "com.iconchanger.widget.theme.shortcut",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x7C4DFF,
    targets = listOf(AppTarget(version = "1.0.0.4458")),
)

private const val REAL_APP = "Lcom/iconchanger/shortcut/ShortCutApplication;"
private const val SL = "Lcom/pairip/StartupLauncher;"
private const val VM = "Lcom/pairip/VMRunner;"
private const val SIG = "Lcom/pairip/SignatureCheck;"
private const val LIC = "Lcom/pairip/licensecheck/LicenseClient;"
private const val STATE = "Lcom/pairip/licensecheck/LicenseClient\$LicenseCheckState;"
private const val PAIRIP_APP = "Lcom/pairip/application/Application;"

private const val FIREBASE_APP_ID = "1:691727027987:android:3f7d58f58d49ebb16e94e6"
private const val FIREBASE_API_KEY = "AIzaSyA3vZfLbJw5QpBBWodx409XI0TNDyygk4U"
private const val FIREBASE_SENDER = "691727027987"
private const val FIREBASE_PROJECT = "icon-changer-studio"
private const val FIREBASE_BUCKET = "icon-changer-studio.appspot.com"

// --- fingerprints (this APK only) ---

private object ShortCutAppClinitFingerprint : Fingerprint(
    definingClass = REAL_APP,
    name = "<clinit>",
    returnType = "V",
    parameters = emptyList(),
)

private object StartupLauncherLaunchFingerprint : Fingerprint(
    definingClass = SL,
    name = "launch",
    isStatic = true,
    returnType = "V",
    parameters = emptyList(),
)

private object VmRunnerClinitFingerprint : Fingerprint(
    definingClass = VM,
    name = "<clinit>",
    returnType = "V",
    parameters = emptyList(),
)

private object VmRunnerInvokeFingerprint : Fingerprint(
    definingClass = VM,
    name = "invoke",
    isStatic = true,
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/String;", "[Ljava/lang/Object;"),
)

private object SignatureVerifyFingerprint : Fingerprint(
    definingClass = SIG,
    name = "verifyIntegrity",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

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

private object FirebaseInitProviderOnCreateFingerprint : Fingerprint(
    definingClass = "Lcom/google/firebase/provider/FirebaseInitProvider;",
    name = "onCreate",
    returnType = "Z",
    parameters = emptyList(),
)

private object OlaexShowRewarded1 : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAds;",
    name = "showRewardedAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
)

private object OlaexShowRewarded2 : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAds;",
    name = "showRewardedAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
)

private object OlaexManagerShowAd1 : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAdManager;",
    name = "showAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
)

private object OlaexManagerShowAd2 : Fingerprint(
    definingClass = "Lbiz/olaex/mobileads/OlaexRewardedAdManager;",
    name = "showAd",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
)

private object MobileAdsInit1 : Fingerprint(
    definingClass = "Lcom/google/android/gms/ads/MobileAds;",
    name = "initialize",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

private object MobileAdsInit2 : Fingerprint(
    definingClass = "Lcom/google/android/gms/ads/MobileAds;",
    name = "initialize",
    isStatic = true,
    returnType = "V",
    parameters = listOf(
        "Landroid/content/Context;",
        "Lcom/google/android/gms/ads/initialization/OnInitializationCompleteListener;",
    ),
)

/** Delete native PairIP runtime from every ABI. */
private val deletePairipNativePatch = rawResourcePatch(
    name = "ThemePack delete PairIP native",
    description = "Deletes libpairipcore.so under lib/*.",
) {
    compatibleWith(THEMEPACK)
    execute {
        val libRoot = get("lib")
        if (!libRoot.exists() || !libRoot.isDirectory) return@execute
        libRoot.listFiles()?.filter { it.isDirectory }?.forEach { abi ->
            abi.resolve("libpairipcore.so").takeIf { it.exists() }?.delete()
        }
    }
}

/**
 * Manifest + strings:
 * - application = ShortCutApplication (not pairip wrapper)
 * - remove LicenseActivity, CHECK_LICENSE, FirebaseInitProvider
 * - force firebase string resources (stock values of this APK)
 */
private val manifestAndStringsPatch = resourcePatch(
    name = "ThemePack manifest and firebase strings",
    description = "ShortCutApplication, strip PairIP license UI and FirebaseInitProvider, force google_app_id.",
) {
    compatibleWith(THEMEPACK)
    execute {
        document("AndroidManifest.xml").use { doc ->
            val app = doc.getElementsByTagName("application").item(0) as? org.w3c.dom.Element
            app?.setAttribute("android:name", "com.iconchanger.shortcut.ShortCutApplication")

            fun removeNodes(tag: String, pred: (String) -> Boolean) {
                val nodes = doc.getElementsByTagName(tag)
                for (i in nodes.length - 1 downTo 0) {
                    val el = nodes.item(i) as? org.w3c.dom.Element ?: continue
                    if (pred(el.getAttribute("android:name"))) {
                        el.parentNode?.removeChild(el)
                    }
                }
            }
            removeNodes("activity") { it.contains("LicenseActivity") }
            removeNodes("uses-permission") { it.contains("CHECK_LICENSE") }
            removeNodes("provider") { name ->
                name.contains("FirebaseInitProvider") ||
                    name.contains("LicenseContentProvider") ||
                    name.contains("pairip", ignoreCase = true)
            }
        }

        document("res/values/strings.xml").use { doc ->
            fun setString(name: String, value: String) {
                val nodes = doc.getElementsByTagName("string")
                var found = false
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as? org.w3c.dom.Element ?: continue
                    if (el.getAttribute("name") == name) {
                        while (el.firstChild != null) el.removeChild(el.firstChild)
                        el.appendChild(doc.createTextNode(value))
                        found = true
                        break
                    }
                }
                if (!found) {
                    val el = doc.createElement("string")
                    el.setAttribute("name", name)
                    el.appendChild(doc.createTextNode(value))
                    doc.documentElement.appendChild(el)
                }
            }
            setString("google_app_id", FIREBASE_APP_ID)
            setString("google_api_key", FIREBASE_API_KEY)
            setString("gcm_defaultSenderId", FIREBASE_SENDER)
            setString("project_id", FIREBASE_PROJECT)
            setString("google_storage_bucket", FIREBASE_BUCKET)
        }
    }
}

private fun BytecodePatchContext.killPairIpHard() {
    // MANDATORY — do not swallow failures. These are the crash chain:
    // ShortCutApplication.<clinit> → StartupLauncher.launch → VMRunner.invoke → loadLibrary("pairipcore")
    ShortCutAppClinitFingerprint.method.returnEarly()
    StartupLauncherLaunchFingerprint.method.returnEarly()
    VmRunnerClinitFingerprint.method.returnEarly()
    VmRunnerInvokeFingerprint.method.addInstructions(
        0,
        """
            const/4 v0, 0x0
            return-object v0
        """.trimIndent(),
    )
    SignatureVerifyFingerprint.method.returnEarly()

    // License client: treat as OK, never shut down
    mutableClassDefByOrNull(LIC)?.methods?.firstOrNull {
        it.name == "checkLicense" && it.parameterTypes.size == 1
    }?.returnEarly()

    mutableClassDefByOrNull(LIC)?.methods?.firstOrNull { it.name == "initializeLicenseCheck" }
        ?.addInstructions(
            0,
            """
                sget-object v0, $STATE->LOCAL_CHECK_OK:$STATE
                sput-object v0, $LIC->licenseCheckState:$STATE
                return-void
            """.trimIndent(),
        )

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
        ?.addInstructions(0, "const/4 v0, 0x1\nreturn v0")
    mutableClassDefByOrNull(LIC)?.methods?.firstOrNull { it.name == "isLocalCheckPassed" }
        ?.addInstructions(0, "const/4 v0, 0x1\nreturn v0")

    // PairIP Application.attachBaseContext if still referenced
    mutableClassDefByOrNull(PAIRIP_APP)?.methods?.firstOrNull { it.name == "attachBaseContext" }
        ?.addInstructions(
            0,
            """
                invoke-super {p0, p1}, $REAL_APP->attachBaseContext(Landroid/content/Context;)V
                return-void
            """.trimIndent(),
        )

    mutableClassDefByOrNull("Lcom/pairip/licensecheck/LicenseActivity;")?.methods?.forEach { m ->
        when (m.name) {
            "onCreate", "onStart", "showPaywallAndCloseApp", "showErrorDialog" ->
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
}

@Suppress("unused")
val unlockVipRemoveAdsPatch = bytecodePatch(
    name = "Unlock VIP and remove ads",
    description = "ThemePack: blocks PairIP at ShortCutApplication clinit (no StartupLauncher/" +
        "VMRunner/loadLibrary), deletes libpairipcore.so, removes FirebaseInitProvider, " +
        "forces google_app_id, unlocks VIP, removes ads. Local entitlement only.",
) {
    compatibleWith(THEMEPACK)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
        manifestAndStringsPatch,
        deletePairipNativePatch,
    )

    execute {
        // 1) PairIP — mandatory, no runCatching on the crash chain
        killPairIpHard()

        // 2) Firebase — provider removed from manifest; also neuter onCreate if present
        runCatching {
            FirebaseInitProviderOnCreateFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """.trimIndent(),
            )
        }

        // 3) VIP
        ThemepackVipGateFingerprint.method.returnEarly(true)
        runCatching { ThemepackLockIsLockFingerprint.method.returnEarly(false) }

        // 4) Ads
        runCatching { OlaexShowRewarded1.method.returnEarly() }
        runCatching { OlaexShowRewarded2.method.returnEarly() }
        runCatching { OlaexManagerShowAd1.method.returnEarly() }
        runCatching { OlaexManagerShowAd2.method.returnEarly() }
        runCatching { MobileAdsInit1.method.returnEarly() }
        runCatching { MobileAdsInit2.method.returnEarly() }
    }
}
