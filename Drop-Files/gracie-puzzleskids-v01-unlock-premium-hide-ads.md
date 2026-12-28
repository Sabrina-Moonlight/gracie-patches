# Puzzles Kids — unlock all levels + kill ads / in-house promo

Package: `com.gamesforkids.animals.puzzles.jigsaw`  
Requires: **full APKS** (base + `split_config.arm64_v8a`) — native patches need `lib/arm64-v8a/libil2cpp.so`.

## Screenshot popup ("Try our new Game !!")
In-house cross-promo. Gated by IL2CPP RET on:

- `AdInHouse.ShowInHouseAdCanvas` / `LoadAd`
- `AdInHouseCanvas.Start`
- `InHouseAdsManager.LoadInhouseAds` / `ShowInhouseAds` / `InstantiateAdsCanvas`
- `InHouseAdsUIController.Start` / `ShowData`
- `SceneManagerHome.ShowInhouseAds` / `DownloadInhouseAd`

Also More Apps / Rate Us / interstitial / banner / Unity ad entry points.

## Levels / premium
- Scan-patch `GameData.isFullVersion` LDRB → MOV W8,#1 in code range so `MenuLoad.RemoveLocks` clears locks
- RET on `*.LockedClick` handlers
- Billing: `Purchase` state/ack + synthetic products via `PuzzlesKidsUnlockHelper`
- PlayerPrefs keys: isFullVersion, isAdFree, remove_ads, …

## Apply
Morphe on full APKS. Sign base + arm64 with same key. `adb install-multiple`. Clear app data once.

Offsets are build-specific; if lib differs, re-dump Il2CppDumper and update `IL2CPP_GATES` / search range.
