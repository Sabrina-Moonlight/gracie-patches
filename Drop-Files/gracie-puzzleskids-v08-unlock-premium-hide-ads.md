# Puzzles Kids v08 — minimal (anti white-screen)

## Cambios respecto a v06/v07
- **Sin** escaneo global LDRB (corrompía otros campos → pantalla blanca)
- **Sin** RET de Awake/OnEnable/Start
- Solo **8 sitios exactos** isFullVersion/isAdFree (bytes verificados en tu lib)
- RET solo show/click (ads, IAP UI, locks, more apps, rate show)
- Helper solo `putInt` en playerprefs (no reescribe el XML entero)
- Solo `onCreate` para activate

## Aplicar
APKS limpio 500024, base+arm64, solo v08, clear data.
