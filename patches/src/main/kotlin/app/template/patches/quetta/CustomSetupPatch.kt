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
 * Quetta Browser — Custom setup (hardened)
 *
 * Force paths (not only missing-key defaults):
 * - ChromiumAPIImpl.N() → false (auto-hide off always)
 * - cp.a() → always REFRESH
 * - SharedPreferencesManager.readBoolean: IsMvtVisible → false
 * - PrefService b/c/d: suggest off, password off, download prompt off,
 *   cookie third-party block, webrtc hide local IP
 * - TemplateUrlService.templateUrlServiceLoaded → w("brave")
 * - va6.e list arrival → enable Brave / AdGuard URL Tracking /
 *   Quetta Android / Bypass Paywalls (skip YouTube titles)
 */
private val QUETTA_BROWSER = Compatibility(
    packageName = "net.quetta.browser",
    name = "Quetta Browser",
    description = "Chromium-based browser published by Quetta Networks Limited.",
    apkFileType = ApkFileType.APKS_REQUIRED,
    targets = listOf(AppTarget(version = "2.2.7", versionCode = 1560295)),
)

private val chromiumApiAutoHideFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/settings/ChromiumAPIImpl;",
    name = "N",
    returnType = "Z",
    parameters = listOf(),
    strings = listOf("Cloak.CustomizeAddressBar.BottomToolbarAutoHide"),
)

private val addressBarDefaultFingerprint = Fingerprint(
    definingClass = "Lcp;",
    name = "a",
    returnType = "Lap;",
    parameters = listOf(),
    strings = listOf("cloak_customize_address_bar_default_level"),
)

private val sharedPrefsReadBoolFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/base/shared_preferences/SharedPreferencesManager;",
    name = "readBoolean",
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;", "Z"),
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
    description = "Home limpia, barra refresh, privacidad, Brave y filtros útiles activos.",
    default = true,
) {
    compatibleWith(QUETTA_BROWSER)

    execute {
        // 1) Auto-hide always OFF — force ChromiumAPIImpl.N() return false
        chromiumApiAutoHideFingerprint.method.addInstructions(
            0,
            """
            const/4 v0, 0x0
            return v0
            """,
        )

        // 2) Address bar shortcut always REFRESH — short-circuit cp.a()
        addressBarDefaultFingerprint.method.addInstructions(
            0,
            """
            sget-object v0, Lap;->REFRESH:Lap;
            iput-object v0, p0, Lcp;->b:Lap;
            return-object v0
            """,
        )

        // 3) Most-visited strip hidden — force IsMvtVisible reads to false
        sharedPrefsReadBoolFingerprint.method.addInstructions(
            0,
            """
            const-string v0, "Chrome.NtpCustomization.IsMvtVisible"
            invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :pass_mvt
            const/4 v0, 0x0
            return v0
            :pass_mvt
            nop
            """,
        )

        // 4) PrefService bool forces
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

        // 5) Brave search when engines load
        templateUrlServiceLoadedFingerprint.method.addInstructions(
            0,
            """
            const-string v0, "brave"
            invoke-virtual {p0, v0}, Lorg/chromium/components/search_engines/TemplateUrlService;->w(Ljava/lang/String;)V
            """,
        )

        // 6) Enable target filters when catalog arrives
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
            if-nez v4, :try_d
            goto :have_title
            :try_d
            iget-object v4, v3, Lvtm;->d:Ljava/lang/String;
            if-nez v4, :next
            :have_title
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
