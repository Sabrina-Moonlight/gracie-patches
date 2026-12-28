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

private val THEMEZY = Compatibility(
    name = "Themezy",
    packageName = "ai.starvia.theme.widget.icon.customize",
    apkFileType = ApkFileType.APKS_REQUIRED,
    appIconColor = 0x7C4DFF,
    targets = listOf(AppTarget(version = "1.0.0", versionCode = 1)),
)

// ── PairIP (LicenseClient in this build) ──────────────────────

private object InitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "V",
    parameters = listOf(),
)

/** Private bind path; real log string in this APK. */
private object BindToLicensingServiceFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "bindToLicensingService",
    accessFlags = listOf(AccessFlags.PRIVATE),
    returnType = "V",
    parameters = listOf("Z"),
    strings = listOf("Connecting to the main licensing service..."),
)

private object CheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

// ── DownloadRecord(itemId, type, isUnlocked, timestamp) ───────

private object DownloadRecordInitFingerprint : Fingerprint(
    definingClass = "Log1;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Lav2;", "Z", "J"),
)

// ── IconRowUi(icon, app, unlocked) ────────────────────────────

private object IconRowUiInitFingerprint : Fingerprint(
    definingClass = "Lki2;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    parameters = listOf("Lxh2;", "Lkq;", "Z"),
)

// ── Lambda that reads DownloadRecord.isUnlocked for the UI ────

private object DownloadRecordIsUnlockedLambdaFingerprint : Fingerprint(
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

// ── Remote-config defaults (in_app_ads_enabled, …) ────────────

private object AdsRemoteDefaultsFingerprint : Fingerprint(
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
        // PairIP — folded into this patch, not listed separately
        runCatching { InitializeLicenseCheckFingerprint.method.returnEarly() }
        runCatching { BindToLicensingServiceFingerprint.method.returnEarly() }
        runCatching { CheckLicenseFingerprint.method.returnEarly() }

        // DownloadRecord constructor: always store isUnlocked = true
        DownloadRecordInitFingerprint.method.apply {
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

        // IconRowUi constructor: always store unlocked = true
        IconRowUiInitFingerprint.method.apply {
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

        // Lambda returning DownloadRecord.isUnlocked → always true
        runCatching {
            DownloadRecordIsUnlockedLambdaFingerprint.method.apply {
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

        // Remote config defaults: flip Boolean.TRUE → FALSE for in_app_* ad flags
        AdsRemoteDefaultsFingerprint.method.apply {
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
                            (w.reference as? com.android.tools.smali.dexlib2.iface.reference.StringReference)
                                ?.string?.let { s ->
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
