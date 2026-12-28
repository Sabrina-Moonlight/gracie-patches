# Pixels — unlock premium + hide ads + PairIP crash fix

Package: `com.tribalfs.pixels`  
Version: 4.42 (versionCode 321)

## Crash on open — intentional PairIP, not a random bug

Manifest Application class: `com.pairip.application.Application`

`attachBaseContext` calls:

```
LicenseClient.checkLicense(Context)
```

Sideload / non-Play install → license fails → `startErrorDialogActivity` /
`startPaywallActivity` → **`scheduleAppShutdown`** schedules **System.exit** after
**30000 ms**. Can also close via error UI. Anti-tamper by design.

## Fix

New `DisablePairipPatch.kt` (dependsOn of unlock patch):

- `checkLicense` / `initializeLicenseCheck` → return-void  
- bind / retry / repeated check → return-void  
- handleError / processResponse / startPaywall / startErrorDialog → return-void  
- **`scheduleAppShutdown` → return-void** (blocks delayed exit)  
- `isLocalCheckPassed` → true  
- optional SignatureCheck / StartupLauncher → return-void  

## Premium + ads

- Purchase state / acknowledged forced  
- Synthetic purchases (`PixelsUnlockHelper`)  
- MobileAds.initialize no-op  
- BannerAddPreference bind no-op  

## Manual smali

See `smali_snippets/pixels/LicenseClient_*.smali` plus previous Purchase / MobileAds / Banner snippets.

## Verify

App must stay open past 30 seconds. Then check premium limits and no black banner.
