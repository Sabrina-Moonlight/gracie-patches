package app.template.patches.themezy

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import app.template.patches.shared.cert.extractApkCertificatePatch
import app.template.patches.shared.firebase.spoofFirebaseCertHashPatch
import app.template.patches.shared.installer.spoofInstallSourcePatch
import app.template.patches.shared.signature.spoofSignatureVerificationPatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private val THEMEZY = Compatibility(
    name = "Themezy",
    packageName = "ai.starvia.theme.widget.icon.customize",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x7C4DFF,
    targets = listOf(AppTarget(version = "1.0.0", versionCode = 1)),
)

// Unique names — must not clash with any leftover DisablePairipPatch in the same package.

private object ThemezyPairipInitializeLicenseCheck : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "V",
    parameters = listOf(),
)

private object ThemezyPairipBindToLicensingService : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "bindToLicensingService",
    accessFlags = listOf(AccessFlags.PRIVATE),
    returnType = "V",
    parameters = listOf("Z"),
    strings = listOf("Connecting to the main licensing service..."),
)

private object ThemezyPairipCheckLicense : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

private object ThemezyDownloadRecordInit : Fingerprint(
    definingClass = "Log1;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Lav2;", "Z", "J"),
)

private object ThemezyIconRowUiInit : Fingerprint(
    definingClass = "Lki2;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    parameters = listOf("Lxh2;", "Lkq;", "Z"),
)

private object ThemezyDownloadRecordIsUnlockedLambda : Fingerprint(
    definingClass = "Lx70;",
    name = "invoke",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/Object;"),
    custom = { method, _ ->
        method.implementation?.instructions?.any { insn ->
            insn is ReferenceInstruction &&
                (insn.reference as? FieldReference)?.let {
                    it.definingClass == "Log1;" && it.name == "c" && it.type == "Z"
                } == true
        } == true
    },
)

private object ThemezyAdsRemoteDefaults : Fingerprint(
    definingClass = "Ljv4;",
    accessFlags = listOf(AccessFlags.STATIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    parameters = listOf(),
    strings = listOf("in_app_ads_enabled", "in_app_inter_enabled", "in_app_rewarded"),
)

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium",
    description = "Unlocks icons, widgets and wallpapers. Hides ads.",
    default = true,
) {
    compatibleWith(THEMEZY)

    dependsOn(
        extractApkCertificatePatch,
        spoofFirebaseCertHashPatch,
        spoofInstallSourcePatch,
        spoofSignatureVerificationPatch,
    )

    execute {
        runCatching { ThemezyPairipInitializeLicenseCheck.method.returnEarly() }
        runCatching { ThemezyPairipBindToLicensingService.method.returnEarly() }
        runCatching { ThemezyPairipCheckLicense.method.returnEarly() }

        ThemezyDownloadRecordInit.method.apply {
            val insns = implementation!!.instructions
            for (index in insns.indices.reversed()) {
                val insn = insns[index]
                if (insn.opcode == Opcode.IPUT_BOOLEAN &&
                    insn is ReferenceInstruction &&
                    (insn.reference as? FieldReference)?.let {
                        it.definingClass == "Log1;" && it.name == "c"
                    } == true
                ) {
                    val src = (insn as TwoRegisterInstruction).registerA
                    addInstructions(index, "const/4 v$src, 0x1")
                }
            }
        }

        ThemezyIconRowUiInit.method.apply {
            val insns = implementation!!.instructions
            for (index in insns.indices.reversed()) {
                val insn = insns[index]
                if (insn.opcode == Opcode.IPUT_BOOLEAN &&
                    insn is ReferenceInstruction &&
                    (insn.reference as? FieldReference)?.let {
                        it.definingClass == "Lki2;" && it.name == "c"
                    } == true
                ) {
                    val src = (insn as TwoRegisterInstruction).registerA
                    addInstructions(index, "const/4 v$src, 0x1")
                }
            }
        }

        runCatching {
            ThemezyDownloadRecordIsUnlockedLambda.method.apply {
                implementation!!.instructions.forEachIndexed { index, insn ->
                    if (insn.opcode == Opcode.IGET_BOOLEAN &&
                        insn is ReferenceInstruction &&
                        (insn.reference as? FieldReference)?.let {
                            it.definingClass == "Log1;" && it.name == "c"
                        } == true
                    ) {
                        val dest = (insn as TwoRegisterInstruction).registerA
                        replaceInstruction(index, "const/4 v$dest, 0x1")
                    }
                }
            }
        }

        ThemezyAdsRemoteDefaults.method.apply {
            val instructions = implementation!!.instructions
            var flipped = 0
            instructions.forEachIndexed { index, insn ->
                if (flipped >= 12) return@forEachIndexed
                if (insn.opcode == Opcode.SGET_OBJECT &&
                    insn is ReferenceInstruction &&
                    (insn.reference as? FieldReference)?.let {
                        it.definingClass == "Ljava/lang/Boolean;" && it.name == "TRUE"
                    } == true
                ) {
                    val window = instructions.drop(index).take(12)
                    val mentionsAds = window.any { w ->
                        w is ReferenceInstruction &&
                            (w.reference as? StringReference)?.string?.let { s ->
                                s.startsWith("in_app_") && (
                                    s.contains("ads_enabled") ||
                                        s.contains("inter_enabled") ||
                                        s.contains("banner") ||
                                        s.contains("app_open_enabled") ||
                                        s.contains("pip_enabled") ||
                                        s.contains("rewarded") ||
                                        s.contains("native")
                                    )
                            } == true
                    }
                    if (mentionsAds) {
                        val reg = (insn as OneRegisterInstruction).registerA
                        replaceInstruction(
                            index,
                            "sget-object v$reg, Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;",
                        )
                        flipped++
                    }
                }
            }
        }
    }
}
