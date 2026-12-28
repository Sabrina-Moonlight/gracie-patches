# Puzzles Kids v04 — crash fix

**Root cause of crash after pig intro:** v03 used Il2CppDumper **VA** as **file offset**. On this ELF, code is at `VA - 0x4000`. Writes landed 0x4000 bytes past real methods → corrupted unrelated code → crash after splash.

**v04:** all gates use verified **file offsets** (prologues checked). Skip already-RET stubs. Prologue sanity check before write.

Apply on **clean** full APKS (not the crashed v03 build). Clear data. Same key all splits.
