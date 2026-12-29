package app.template.patches.oswidget

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.firebase.spoofFirebaseCertHashPatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private val OS_WIDGET = Compatibility(
    name = "OS Widget",
    packageName = "com.oswidget.app",
    apkFileType = ApkFileType.APK,
    appIconColor = 0x2196F3,
    targets = listOf(AppTarget(version = "1.1.11")),
)

private const val OS_WIDGET_APP = "Lcom/oswidget/app/OSWidgetApp;"
private const val PAIRIP_APP = "Lcom/pairip/application/Application;"
private const val SIGNATURE_HOOK = "Lapp/template/extension/extension/SignatureHookApp;"
private const val ANDROID_APP = "Landroid/app/Application;"

/**
 * PairIP license entry — no-op so the real Application chain can start.
 */
private object PairipCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

/**
 * Spoof signature redirects OSWidgetApp.super → SignatureHookApp but leaves
 * <init> / onCreate / onConfigurationChanged still calling Application.
 * That half-built Application chain mis-maps touch X (clicks land to the left).
 * Rewrite those invokes to SignatureHookApp after the shared signature patch runs.
 */
@Suppress("unused")
val oSWidgetUnlockPatch = bytecodePatch(
    name = "OS Widget unlock and touch fix",
    description = "Corrige el desfase de toques, quita el bloqueo PairIP y desactiva la init de anuncios.",
    default = true,
) {
    compatibleWith(OS_WIDGET)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        fixOsWidgetAppHierarchy()
        fixPairipApplicationSuper()

        runCatching { PairipCheckLicenseFingerprint.method.returnEarly() }

        // MobileAds.initialize → return early (no ad SDK boot)
        runCatching {
            mutableClassDefBy("Lcom/google/android/gms/ads/MobileAds;")
                .methods
                .filter { it.name == "initialize" }
                .forEach { it.returnEarly() }
        }
    }
}

private fun fixOsWidgetAppHierarchy() {
    val clazz = runCatching { mutableClassDefBy(OS_WIDGET_APP) }.getOrNull() ?: return

    if (clazz.superclass != SIGNATURE_HOOK) {
        clazz.setSuperClass(SIGNATURE_HOOK)
    }

    clazz.methods.forEach { method ->
        when {
            method.name == "<init>" && method.parameterTypes.isEmpty() ->
                rewriteDirectInit(method, ANDROID_APP, SIGNATURE_HOOK)

            method.name == "onCreate" && method.parameterTypes.isEmpty() ->
                rewriteInvokeSuper(method, ANDROID_APP, SIGNATURE_HOOK)

            method.name == "onConfigurationChanged" ->
                rewriteInvokeSuper(method, ANDROID_APP, SIGNATURE_HOOK)
        }
    }
}

private fun fixPairipApplicationSuper() {
    val clazz = runCatching { mutableClassDefBy(PAIRIP_APP) }.getOrNull() ?: return
    clazz.methods
        .filter { it.name == "attachBaseContext" }
        .forEach { method ->
            // PairIP often self-supers attachBaseContext; point to real parent.
            rewriteInvokeSuper(method, PAIRIP_APP, OS_WIDGET_APP)
        }
}

private fun rewriteDirectInit(method: MutableMethod, fromType: String, toType: String) {
    val impl = method.implementation ?: return
    impl.instructions.forEachIndexed { index, instruction ->
        if (instruction.opcode != Opcode.INVOKE_DIRECT) return@forEachIndexed
        val ref = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            ?: return@forEachIndexed
        if (ref.definingClass == fromType && ref.name == "<init>") {
            method.replaceInstruction(index, "invoke-direct {p0}, $toType-><init>()V")
        }
    }
}

private fun rewriteInvokeSuper(method: MutableMethod, fromType: String, toType: String) {
    val impl = method.implementation ?: return
    impl.instructions.forEachIndexed { index, instruction ->
        if (instruction.opcode != Opcode.INVOKE_SUPER) return@forEachIndexed
        val ref = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            ?: return@forEachIndexed
        if (ref.definingClass != fromType) return@forEachIndexed

        val params = ref.parameterTypes.joinToString("")
        val regs = buildString {
            append("p0")
            var p = 1
            ref.parameterTypes.forEach { type ->
                append(", p$p")
                p += if (type == "J" || type == "D") 2 else 1
            }
        }
        method.replaceInstruction(
            index,
            "invoke-super {$regs}, $toType->${ref.name}($params)${ref.returnType}",
        )
    }
}
