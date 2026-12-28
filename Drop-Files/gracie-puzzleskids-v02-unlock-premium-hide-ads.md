# Puzzles Kids v02 — unlock + ads (fix)

Package: `com.gamesforkids.animals.puzzles.jigsaw`  
**Must patch full APKS** (base + arm64). If only base was patched, native locks/ads stay.

## What failed in v01 (matches your screenshots)
- Coloring pages still locked (candados)
- Tap locked activity → Full Version paywall
- Bottom More Apps AD strip still visible
- In-house / menu ads still present

## v02 changes
1. **Wider isFullVersion scan** on `libil2cpp.so` (0x0c00000–0x1800000) + more LDRB register variants (W0/W8/W9, X0/X8/X19)
2. Full-file fallback scan if hits < 3
3. Same RET gates for LockedClick / ads / MoreApps / AdInHouse / RateUs / IAP helpers
4. Helper: more product IDs + coloring unlock prefs; writes on Create **and** Resume
5. Gate offsets past EOF are skipped (warn) instead of hard-fail so partial dumps still apply

## Apply
1. Full APKS into Morphe with this patch  
2. Sign all splits same key  
3. `adb install-multiple`  
4. **Clear app data** (PlayerPrefs must be rewritten)

## If still locked
Dump is a **different binary** than the offsets were taken from. Need:
- `split_config.arm64_v8a.apk` or extracted `libil2cpp.so` + `global-metadata.dat`
- Il2CppDumper → refresh `IL2CPP_GATES` method RVAs for IsFullVersion / ShowMoreApps / OpenShop / LockedClick / AdInHouse

Without matching native offsets, DEX-only billing helper cannot clear Unity UI locks.
