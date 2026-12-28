# Puzzles Kids v07 — anti-crash

v06 hacía RET de **Awake / OnEnable / Start** de RateUs, MoreApps, AdInHouse, etc.
Unity llama esos métodos al arrancar; RET temprano → NRE → **cierre al abrir**.

v07 solo RET de:
- LockedClick, ShowBanner/Interstitial, ShowIAP, ShowMoreApps, ShowInHouse, ShowRate
- nunca Awake/OnEnable/Start de managers

Sigue: LDRB isFullVersion/isAdFree → MOV #1, IsAlreadyGranted/IsPurchased true, helper prefs.
