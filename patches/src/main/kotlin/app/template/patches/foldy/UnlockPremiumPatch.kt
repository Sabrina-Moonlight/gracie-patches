package app.template.patches.foldy

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * Foldy — app.foldy.widgets
 * Confirmed: versionName 1.0.11, versionCode 12, minSdk 32.
 * Stack: Flutter + native widgets, PairIP license, AdMob via google_mobile_ads,
 * local pro flag in settings.json (Lcr.n).
 */
private val FOLDY = Compatibility(
    name = "Foldy",
    packageName = "app.foldy.widgets",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x5C6BC0,
    targets = listOf(
        AppTarget(version = "1.0.11", versionCode = 12, minSdk = 32),
    ),
)

// ── Premium source: Lcr.n(Context) → settings.json JSONObject ───────────────

/**
 * Public static Lcr.n(Landroid/content/Context;)Lorg/json/JSONObject;
 * Strings: "settings.json". All UI gates use optBoolean("pro") on this object.
 * .locals 2 + 1 param → registers v0, v1, p0 available.
 */
private object FoldySettingsJsonFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Lorg/json/JSONObject;",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("settings.json"),
    customFingerprint = { method, classDef ->
        classDef.type == "Lcr;" && method.name == "n"
    },
)

// ── PairIP license ───────────────────────────────────────────────────────────

/** LicenseClient.checkLicense(Context) — entry from Application. */
private object FoldyCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf("Cannot check license with null context."),
)

/** LicenseClient.initializeLicenseCheck() — instance entry. */
private object FoldyInitLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = listOf(),
)

/** private bindToLicensingService(Z). */
private object FoldyBindLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "bindToLicensingService",
    accessFlags = listOf(AccessFlags.PRIVATE),
    returnType = "V",
    parameters = listOf("Z"),
    strings = listOf("Connecting to the main licensing service..."),
)

/** private startPaywallActivity(PendingIntent) — blocks paywall + exit. */
private object FoldyStartPaywallFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "startPaywallActivity",
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;"),
)

// ── Optional Billing ownership (soft) ────────────────────────────────────────

private object FoldyPurchaseStateFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf(),
    customFingerprint = { method, classDef ->
        classDef.type == "Lcom/android/billingclient/api/Purchase;" &&
            method.name == "getPurchaseState"
    },
)

private object FoldyPurchaseAckFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf(),
    customFingerprint = { method, classDef ->
        classDef.type == "Lcom/android/billingclient/api/Purchase;" &&
            method.name == "isAcknowledged"
    },
)

// ── Ads load soft-nops (strings confirmed in DEX) ────────────────────────────

private object FoldyBaseAdViewLoadAdFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Lcom/google/android/gms/ads/AdRequest;"),
    strings = listOf("BaseAdView.loadAd"),
)

private object FoldyAdManagerLoadAdFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("AdManagerAdView.loadAd"),
)

/**
 * Single Morphe patch for Foldy:
 * unlocks pro (settings.json), disables PairIP license/paywall,
 * soft-blocks ad loads, spoofs installer/certificate via shared.
 */
@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium and remove ads",
    description = "Unlocks premium, removes ads, and disables PairIP license checks.",
    default = true,
) {
    compatibleWith(FOLDY)

    dependsOn(
        extractApkCertificatePatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        // ── A. Pro flag: always return JSONObject with pro=true ──────────────
        // Uses p0 as temp boolean so .locals 2 is enough (v0, v1, p0).
        FoldySettingsJsonFingerprint.method.addInstructions(
            0,
            """
            new-instance v0, Lorg/json/JSONObject;
            invoke-direct {v0}, Lorg/json/JSONObject;-><init>()V
            const-string v1, "pro"
            const/4 p0, 0x1
            invoke-virtual {v0, v1, p0}, Lorg/json/JSONObject;->put(Ljava/lang/String;Z)Lorg/json/JSONObject;
            move-result-object v0
            return-object v0
            """.trimIndent(),
        )

        // ── B. PairIP license / paywall ──────────────────────────────────────
        FoldyCheckLicenseFingerprint.method.returnEarly()
        runCatching { FoldyInitLicenseFingerprint.method.returnEarly() }
        runCatching { FoldyBindLicenseFingerprint.method.returnEarly() }
        runCatching { FoldyStartPaywallFingerprint.method.returnEarly() }

        // ── C. Billing ownership (if Purchase class present) ─────────────────
        runCatching {
            FoldyPurchaseStateFingerprint.method.addInstructions(
                0,
                """
                const/4 v0, 0x1
                return v0
                """.trimIndent(),
            )
        }
        runCatching {
            FoldyPurchaseAckFingerprint.method.addInstructions(
                0,
                """
                const/4 v0, 0x1
                return v0
                """.trimIndent(),
            )
        }

        // ── D. Ads: nop load paths when matched ──────────────────────────────
        runCatching { FoldyBaseAdViewLoadAdFingerprint.method.returnEarly() }
        runCatching { FoldyAdManagerLoadAdFingerprint.method.returnEarly() }
    }
}
