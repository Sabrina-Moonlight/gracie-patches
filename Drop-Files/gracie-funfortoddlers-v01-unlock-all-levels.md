# Fun For Toddlers — unlock all levels (v01)

Package: `com.tappyhappy.funfortoddlers`  
Version: 1.15 (versionCode 15)  
App name: Fun For Toddlers  

Gate: `Lcom/tappyhappy/funfortoddlers/i0;->k(Landroid/content/Context;)Z`  
Prefs key: `"purchase"` (boolean)

## Root cause
- Free tier: only `Lcom/tappyhappy/funfortoddlers/u0;` enum entries with field `c == true`.
- Purchased: `i0.k()` true → `i0.b()` returns **all** `u0` values.
- IAP (Amazon + Play Billing) sets prefs via `i0.q(Context, true, Date)`.

Same tappyhappy pattern as Puzzle For Children (`k.l` / `"purchase"`).

## Patch
Force `i0.k()` to always return true.

### Morphe (preferred)
- File: `patches/src/main/kotlin/app/template/patches/funfortoddlers/UnlockPremiumPatch.kt`
- Fingerprint: definingClass `Lcom/tappyhappy/funfortoddlers/i0;`, name `k`, strings `["purchase"]`
- Action: `returnEarly(true)`
- dependsOn: cert / firebase cert hash / install source / signature spoof

### Manual apktool (quick test)
```bash
apktool d base.apk -o out
# edit out/smali/com/tappyhappy/funfortoddlers/i0.smali
# replace method k body with:
#   const/4 v0, 0x1
#   return v0
apktool b out -o base-patched.apk
zipalign -p -f 4 base-patched.apk base-aligned.apk
apksigner sign --ks your.keystore base-aligned.apk
```
Snippet: `smali_snippets/funfortoddlers/i0_k_return_true.smali`

## Verify
1. Clear app data or install clean.
2. Open app — all content packs available, no lock / purchase dialog for levels.
3. Optional: confirm `i0.b()` set size equals full `u0.values()`.

## Notes
- Pure DEX; no IL2CPP / arm64 split required for this gate.
- `AppTarget(version = "1.15", versionCode = 15)` plus `version = null` for nearby builds.
- Re-fingerprint if method name obfuscates on a different build.
