# Puzzles Kids v06

## Por qué v04/v05 no desbloqueaban dibujos
El escaneo solo buscaba `LDRB W8,[X8,#0x16]` (`08 59 40 39`).
En este binario **isFullVersion/isAdFree** se leen con **otros registros**:
`08 5d 40 39`, `29 59 40 39`, `88 5a 40 39`, etc. → **0 hits** del patrón viejo → candados intactos.

## v06
- Escanea **todos** los encodings reales del dump (imm 0x16 y 0x17, varios Rt/Rn)
- Cada LDRB se reemplaza por `MOV Wt,#1` del mismo registro
- Offsets de archivo correctos (VA−0x4000)
- `PurchaserIAP.IsAlreadyGranted` → true
- Product id `full_version` / `full_version_playpass` en helper
- Byte-safe para Kotlin CI

## Aplicar
APKS limpio, base+arm64, v06 solo, clear data.
