# Puzzle For Children — unlock all levels (v01)

Package: `com.tappyhappy.puzzleforchildren`  
App name: Puzzle For Children  
Gate: `Lcom/tappyhappy/puzzleforchildren/k;->l(Landroid/content/Context;)Z`  
Prefs key: `"purchase"` (boolean)

## Root cause
- Free tier: only enum `Ld0/i` / `Ld0/x` entries with field `c == true` (first 4 multi-piece packs).
- Purchased: `k.l()` true → `k.b()` / `k.c()` return **all** enum values.
- IAP (Amazon + Play Billing) sets prefs via `k.p(Context, true, Date)`.

## Patch
Force `k.l()` to always return true.

### Morphe (preferred)
- File: `patches/src/main/kotlin/app/template/patches/puzzleforchildren/UnlockPremiumPatch.kt`
- Fingerprint: definingClass `Lcom/tappyhappy/puzzleforchildren/k;`, name `l`, strings `["purchase"]`
- Action: `returnEarly(true)`
- dependsOn: cert / firebase cert hash / install source / signature spoof

### Manual apktool (quick test)
```bash
apktool d base.apk -o out
# edit out/smali/com/tappyhappy/puzzleforchildren/k.smali
# replace method l body with:
#   const/4 v0, 0x1
#   return v0
apktool b out -o base-patched.apk
zipalign -p -f 4 base-patched.apk base-aligned.apk
apksigner sign --ks your.keystore base-aligned.apk
```
Snippet: `smali_snippets/puzzleforchildren/k_l_return_true.smali`

## Verify
1. Clear app data or install clean.
2. Open app — all puzzle packs (multi_piece1…15 and related) available, no lock / purchase dialog for levels.
3. Optional log: no more purchase-gated set size.

## Notes
- Pure DEX; no IL2CPP / arm64 split required for this gate.
- PairIP not observed on this build.
- `AppTarget(version = null)` for nearby builds; re-fingerprint if method name obfuscates.
