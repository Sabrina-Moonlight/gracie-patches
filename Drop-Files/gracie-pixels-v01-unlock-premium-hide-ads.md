# Pixels — unlock premium + hide ads (v01)

Package: `com.tribalfs.pixels`  
Version: 4.42 (versionCode 321)  
App: Pixels (resolution changer by tribalfs)

## What premium does (from strings)
- Unlimited custom resolutions (free is capped)
- Remove ads
- Resolution launcher / home shortcuts
- Tasker / Automate / Routine integration
- Quick settings toggle extras

## Strategy
App is R8-obfuscated + PairIP Application wrapper. Stable hooks:

| Target | Action |
|---|---|
| `Purchase.getPurchaseState()` | return `1` (PURCHASED) |
| `Purchase.isAcknowledged()` | return `true` |
| `PurchasesResponseListener.onQueryPurchasesResponse` | inject synthetic purchases via `PixelsUnlockHelper` |
| `MobileAds.initialize(Context)` | return-void (no ad SDK start) |
| `BannerAddPreference.r(...)` | return-void (no banner attach → no empty black box) |

Also dependsOn cert / firebase / install source / signature spoof (standard).

## Files
- `patches/.../pixels/UnlockPremiumAndHideAdsPatch.kt`
- `extensions/.../PixelsUnlockHelper.java`
- `smali_snippets/pixels/*.smali` for manual apktool tests

## Manual apktool (minimal)
```bash
apktool d base.apk -o out
# 1) Purchase.smali → getPurchaseState / isAcknowledged as in snippets
# 2) MobileAds.smali → initialize return-void
# 3) BannerAddPreference.smali → method r return-void
apktool b out -o base-patched.apk
zipalign + apksigner
```
PairIP: if clone/install fails or app exits after ~30s, also apply shared PairIP remove patches from this repo.

## Verify
1. Clean install / clear data.
2. Premium features: save more than free custom-resolution limit, shortcuts, Tasker entry.
3. UI: no banner black rectangle in settings preference screen; no interstitial on main flow if gated by purchase.
4. Optional logcat: no MobileAds init spam.

## Notes / limits
- Product IDs in helper are a best-effort list; ownership is mainly `purchaseState` + `acknowledged`.
- If a local DataStore/Room flag still gates UI after this, next step is dump that boolean after a real purchase on a throwaway build and force it true.
- Unity/Mintegral mediation classes remain in APK but should not fill if GMA init is skipped and premium path is taken.
- `AppTarget(4.42 / 321)` + `version = null` for nearby builds.
