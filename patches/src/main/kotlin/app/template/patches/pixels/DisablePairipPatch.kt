package app.template.patches.pixels

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.returnEarly
import org.w3c.dom.Element

private val PIXELS = Compatibility(
    name = "Pixels",
    packageName = "com.tribalfs.pixels",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x673AB7,
    targets = listOf(
        AppTarget(version = "4.40", versionCode = 315, minSdk = 32),
        AppTarget(version = null),
    ),
)

private const val LICENSE_CLIENT = "Lcom/pairip/licensecheck/LicenseClient;"
private const val REAL_APP = "com.tribalfs.pixels.PixelsApp"

private object InitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
)

private object CheckLicenseFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

private object ProcessResponseFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "processResponse",
    returnType = "V",
    parameters = listOf("I", "Landroid/os/Bundle;"),
)

private object HandleErrorFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "handleError",
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/LicenseCheckException;"),
)

private object StartPaywallActivityFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "startPaywallActivity",
    returnType = "V",
)

/** Schedules System.exit after ~30s — force-close after open. */
private object ScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "scheduleAppShutdown",
    returnType = "V",
    parameters = emptyList(),
)

private object ScheduleRepeatedLicenseCheckFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "scheduleRepeatedLicenseCheck",
    returnType = "V",
)

private object StartErrorDialogActivityFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "startErrorDialogActivity",
    returnType = "V",
    parameters = emptyList(),
)

private object BindToLicensingServiceFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "bindToLicensingService",
    returnType = "V",
)

private object InitiateFreshLicensingServiceConnectionFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "initiateFreshLicensingServiceConnection",
    returnType = "V",
)

private object IsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
)

private object PerformLocalInstallerCheckFingerprint : Fingerprint(
    definingClass = LICENSE_CLIENT,
    name = "performLocalInstallerCheck",
    returnType = "Z",
)

/**
 * Manifest: PairIP uses com.pairip.application.Application.
 * attachBaseContext runs license checks before app code → crash after resign.
 * Restore PixelsApp, remove LicenseActivity + CHECK_LICENSE.
 * From Morphe pairIPManifestPatch + Gracie KeyImport restore pattern.
 */
private val pairipManifestPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { doc ->
            val app = doc.getElementsByTagName("application").item(0) as? Element
            if (app != null) {
                val current = app.getAttribute("android:name")
                if (current.contains("pairip") || current.isBlank()) {
                    app.setAttribute("android:name", REAL_APP)
                }
            }

            val activities = doc.getElementsByTagName("activity")
            for (i in activities.length - 1 downTo 0) {
                val el = activities.item(i) as? Element ?: continue
                if (el.getAttribute("android:name").contains("LicenseActivity")) {
                    el.parentNode?.removeChild(el)
                }
            }

            val permissions = doc.getElementsByTagName("uses-permission")
            for (i in permissions.length - 1 downTo 0) {
                val el = permissions.item(i) as? Element ?: continue
                if (el.getAttribute("android:name").contains("CHECK_LICENSE")) {
                    el.parentNode?.removeChild(el)
                }
            }
        }
    }
}

/**
 * Full PairIP license kill for Pixels (this build has no VMRunner/SignatureCheck).
 * Matches Gracie removePairipProtectionPatch + Morphe killPairIpFull license path.
 */
internal val disablePairipPatch = bytecodePatch {
    compatibleWith(PIXELS)

    dependsOn(pairipManifestPatch)

    execute {
        // Never start license check from Application.attachBaseContext.
        runCatching { InitializeLicenseCheckFingerprint.method.returnEarly() }
        runCatching { CheckLicenseFingerprint.method.returnEarly() }

        // Do not talk to Play licensing / schedule retries.
        runCatching { BindToLicensingServiceFingerprint.method.returnEarly() }
        runCatching { InitiateFreshLicensingServiceConnectionFingerprint.method.returnEarly() }
        runCatching { ScheduleRepeatedLicenseCheckFingerprint.method.returnEarly() }

        // Response / error paths that open paywall or error UI then shut down.
        runCatching { ProcessResponseFingerprint.method.returnEarly() }
        runCatching { HandleErrorFingerprint.method.returnEarly() }
        runCatching { StartPaywallActivityFingerprint.method.returnEarly() }
        runCatching { StartErrorDialogActivityFingerprint.method.returnEarly() }

        // Critical: blocks delayed System.exit(0).
        runCatching { ScheduleAppShutdownFingerprint.method.returnEarly() }

        // Treat local check as already passed.
        runCatching {
            IsLocalCheckPassedFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """.trimIndent(),
            )
        }
        runCatching {
            PerformLocalInstallerCheckFingerprint.method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """.trimIndent(),
            )
        }
    }
}
