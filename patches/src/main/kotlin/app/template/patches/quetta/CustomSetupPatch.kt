package app.template.patches.quetta

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.BuilderInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/**
 * Quetta Browser — Custom setup
 *
 * SharedPreferences: address-bar Refresh, auto-hide off, home shortcuts hidden.
 * PrefService: no search suggestions, no password manager, no download prompt,
 * block third-party cookies, WebRTC hide local IP.
 * Search: select keyword "brave" when TemplateUrlService loads.
 * Filters: when the content-filter list arrives, enable every entry whose title
 * matches Brave / AdGuard URL Tracking / Quetta Android / Bypass Paywall,
 * excluding any YouTube-related titles.
 */
private val QUETTA_BROWSER = Compatibility(
    packageName = "net.quetta.browser",
    name = "Quetta Browser",
    description = "Chromium-based browser published by Quetta Networks Limited.",
    apkFileType = ApkFileType.APKS_REQUIRED,
    targets = listOf(AppTarget(version = "2.2.7", versionCode = 1560295)),
)

private val addressBarDefaultFingerprint = Fingerprint(
    definingClass = "Lcp;",
    name = "a",
    returnType = "Lap;",
    parameters = listOf(),
    strings = listOf("cloak_customize_address_bar_default_level"),
)

private val autoHideBarFingerprint = Fingerprint(
    definingClass = "Lsl4;",
    name = "z",
    returnType = "V",
    parameters = listOf(),
    strings = listOf("Cloak.CustomizeAddressBar.BottomToolbarAutoHide"),
)

private val ntpMvtVisibleFingerprint = Fingerprint(
    definingClass = "Lfzf;",
    strings = listOf("Chrome.NtpCustomization.IsMvtVisible"),
)

private val prefServiceGetBoolFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/components/prefs/PrefService;",
    name = "b",
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;"),
)

private val prefServiceGetIntFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/components/prefs/PrefService;",
    name = "c",
    returnType = "I",
    parameters = listOf("Ljava/lang/String;"),
)

private val prefServiceGetStringFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/components/prefs/PrefService;",
    name = "d",
    returnType = "Ljava/lang/String;",
    parameters = listOf("Ljava/lang/String;"),
)

private val templateUrlServiceLoadedFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/components/search_engines/TemplateUrlService;",
    name = "templateUrlServiceLoaded",
    returnType = "V",
    parameters = listOf(),
)

/**
 * va6.e([Lvtm;)V — case 3 (a == 3) receives the filter catalog list.
 * We inject at method start: if a==3, walk the array and enable Brave non-YouTube.
 */
private val filterListArrivedFingerprint = Fingerprint(
    definingClass = "Lva6;",
    name = "e",
    returnType = "V",
    parameters = listOf("[Lvtm;"),
)

private fun List<BuilderInstruction>.indexOfString(key: String): Int =
    indexOfFirst {
        it.opcode == Opcode.CONST_STRING &&
            ((it as ReferenceInstruction).reference as StringReference).string == key
    }

@Suppress("unused")
val quettaCustomSetupPatch = bytecodePatch(
    name = "Custom setup",
    description = "Cleans home shortcuts, refresh on the address bar, privacy defaults, " +
        "Brave search when available, and turns on Brave, AdGuard URL Tracking, Quetta Android and Bypass Paywalls filters.",
    default = true,
) {
    compatibleWith(QUETTA_BROWSER)

    execute {
        addressBarDefaultFingerprint.method.apply {
            val keyIndex = instructions.indexOfString("cloak_customize_address_bar_default_level")
            if (keyIndex == -1) throw PatchException("address bar key missing in Lcp;->a")
            var found = false
            for (i in keyIndex until (keyIndex + 30).coerceAtMost(instructions.size)) {
                val ins = instructions[i]
                if (ins.opcode != Opcode.SGET_OBJECT) continue
                val ref = (ins as ReferenceInstruction).reference as? FieldReference ?: continue
                if (ref.name == "OPEN_HOMEPAGE" && ref.definingClass == "Lap;") {
                    val reg = (ins as OneRegisterInstruction).registerA
                    replaceInstruction(i, "sget-object v$reg, Lap;->REFRESH:Lap;")
                    found = true
                    break
                }
            }
            if (!found) throw PatchException("OPEN_HOMEPAGE sget not found in Lcp;->a")
        }

        autoHideBarFingerprint.method.apply {
            val keyIndex = instructions.indexOfString("Cloak.CustomizeAddressBar.BottomToolbarAutoHide")
            if (keyIndex == -1) throw PatchException("BottomToolbarAutoHide key missing")
            val constIndex = keyIndex + 1
            if (constIndex >= instructions.size || instructions[constIndex].opcode != Opcode.CONST_4) {
                throw PatchException("const/4 after BottomToolbarAutoHide missing")
            }
            val reg = (instructions[constIndex] as OneRegisterInstruction).registerA
            replaceInstruction(constIndex, "const/4 v$reg, 0x0")
        }

        ntpMvtVisibleFingerprint.method.apply {
            val keyIndex = instructions.indexOfString("Chrome.NtpCustomization.IsMvtVisible")
            if (keyIndex == -1) throw PatchException("IsMvtVisible key missing")
            addInstructions(keyIndex + 1, "const/4 v13, 0x0")
        }

        prefServiceGetBoolFingerprint.method.addInstructions(
            0,
            """
            const-string v0, "search.suggest_enabled"
            invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :check_pwd
            const/4 v0, 0x0
            return v0
            :check_pwd
            const-string v0, "credentials_enable_service"
            invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :check_dl
            const/4 v0, 0x0
            return v0
            :check_dl
            const-string v0, "download.prompt_for_download"
            invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :pass_bool
            const/4 v0, 0x0
            return v0
            :pass_bool
            nop
            """,
        )

        prefServiceGetIntFingerprint.method.addInstructions(
            0,
            """
            const-string v0, "profile.cookie_controls_mode"
            invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :check_dl_android
            const/4 v0, 0x1
            return v0
            :check_dl_android
            const-string v0, "download.prompt_for_download_android"
            invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :pass_int
            const/4 v0, 0x2
            return v0
            :pass_int
            nop
            """,
        )

        prefServiceGetStringFingerprint.method.addInstructions(
            0,
            """
            const-string v0, "webrtc.ip_handling_policy"
            invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :pass_str
            const-string v0, "disable_non_proxied_udp"
            return-object v0
            :pass_str
            nop
            """,
        )

        templateUrlServiceLoadedFingerprint.method.addInstructions(
            0,
            """
            const-string v0, "brave"
            invoke-virtual {p0, v0}, Lorg/chromium/components/search_engines/TemplateUrlService;->w(Ljava/lang/String;)V
            """,
        )

        // When filter catalog arrives (va6.a == 3): enable Brave lists, skip YouTube.
        // vtm.c = title, vtm.f = id (bwp), ContentFilteringFragment.x = ay9
        // ay9.i(bwp, true) enables the list.
        filterListArrivedFingerprint.method.addInstructions(
            0,
            """
            iget-byte v0, p0, Lva6;->a:B
            const/4 v1, 0x3
            if-eq v0, v1, :skip_brave_filters
            if-eqz p1, :skip_brave_filters
            iget-object v0, p0, Lva6;->d:Lorg/chromium/chrome/browser/shields/ContentFilteringFragment;
            if-eqz v0, :skip_brave_filters
            iget-object v0, v0, Lorg/chromium/chrome/browser/shields/ContentFilteringFragment;->x:Lay9;
            if-eqz v0, :skip_brave_filters
            array-length v1, p1
            const/4 v2, 0x0
            :loop
            if-ge v2, v1, :skip_brave_filters
            aget-object v3, p1, v2
            if-eqz v3, :next
            iget-object v4, v3, Lvtm;->c:Ljava/lang/String;
            if-nez v4, :next
            invoke-virtual {v4}, Ljava/lang/String;->toLowerCase()Ljava/lang/String;
            move-result-object v4
            
            const/4 v5, 0x0
            const-string v6, "brave"
            invoke-virtual {v4, v6}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
            move-result v6
            if-eqz v6, :chk_adg
            const/4 v5, 0x1
            :chk_adg
            const-string v6, "adguard url tracking"
            invoke-virtual {v4, v6}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
            move-result v6
            if-eqz v6, :chk_quetta
            const/4 v5, 0x1
            :chk_quetta
            const-string v6, "quetta android"
            invoke-virtual {v4, v6}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
            move-result v6
            if-eqz v6, :chk_paywall
            const/4 v5, 0x1
            :chk_paywall
            const-string v6, "bypass paywall"
            invoke-virtual {v4, v6}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
            move-result v6
            if-eqz v6, :after_match
            const/4 v5, 0x1
            :after_match
            if-eqz v5, :next
            
            const-string v6, "youtube"
            invoke-virtual {v4, v6}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
            move-result v6
            if-nez v6, :next
            const-string v6, "yt "
            invoke-virtual {v4, v6}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
            move-result v6
            if-nez v6, :next
            iget-object v3, v3, Lvtm;->f:Lbwp;
            if-eqz v3, :next
            const/4 v4, 0x1
            invoke-virtual {v0, v3, v4}, Lay9;->i(Lbwp;Z)V
            :next
            add-int/lit8 v2, v2, 0x1
            goto :loop
            :skip_brave_filters
            nop
            """,
        )
    }
}
