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
 * Unlock premium: force purchase-status gate (Lyv3.a) to true so features
 * (backup, content blocker, printing, remove tracking, sandbox, user agent,
 * userscripts) treat the user as entitled. Soft-disable telemetry upload.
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
    ),
)

/**
 * Enum purchase status: a() returns true for PURCHASED (n) and ELIGIBLE (o).
 * Forcing true unlocks all feature gates that call this.
 */
private object HermitPurchaseStatusIsEntitledFingerprint : Fingerprint(
    definingClass = "Lyv3;",
    name = "a",
    returnType = "Z",
    parameters = emptyList(),
    isStatic = false,
)

/**
 * Telemetry UploadWorker (CoroutineWorker) — mute upload entry points.
 */
private object HermitTelemetryUploadCFingerprint : Fingerprint(
    definingClass = "Lcore/telemetry/UploadWorker;",
    name = "c",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljo0;"),
)

private object HermitTelemetryUploadDFingerprint : Fingerprint(
    definingClass = "Lcore/telemetry/UploadWorker;",
    name = "d",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljo0;"),
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium",
    description = "Unlocks Hermit Crab premium features by forcing the local purchase-status gate. Disables telemetry upload. No ads or PairIP in this build. Local entitlement only.",
    default = true,
) {
    compatibleWith(HERMIT_CRAB)

    execute {
        // Core: any feature that checks Lyv3.a() sees entitled
        HermitPurchaseStatusIsEntitledFingerprint.method.returnEarly(true)

        // Telemetry soft-off (do not crash Worker contract; best-effort)
        runCatching { HermitTelemetryUploadCFingerprint.method.returnEarly(null) }
        runCatching { HermitTelemetryUploadDFingerprint.method.returnEarly(null) }
    }
}
