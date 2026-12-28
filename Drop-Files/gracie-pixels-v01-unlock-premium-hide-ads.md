# Pixels — stop close-on-open (PairIP) + premium/ads

## Root cause of immediate close

`LicenseClient$1.run` (static `exitAction`) calls **`System.exit(0)`**.

Triggered when license fails on sideload:
- `createCloseAppIntentOrExitIfAppInBackground` if app not foreground → **immediate** exit
- `scheduleAppShutdown` → exit after 30s
- `LicenseActivity.exitApp` → exit

Also `Application.attachBaseContext` must call **`PixelsApp.attachBaseContext`**, not recursive self-super, and must **not** call `checkLicense`.

## Manual minimum (apktool)

1. `com/pairip/application/Application.smali` → `Application_attachBaseContext.smali`
2. `LicenseClient$1.smali` method `run` → return-void
3. `LicenseClient.checkLicense` → return-void
4. `LicenseClient.scheduleAppShutdown` → return-void
5. `LicenseActivity.exitApp` → return-void

## Morphe

`DisablePairipPatch` + `UnlockPremiumAndHideAdsPatch` (dependsOn disable).

## Verify

Stay open > 30s. No `System.exit` in logcat from LicenseClient.
