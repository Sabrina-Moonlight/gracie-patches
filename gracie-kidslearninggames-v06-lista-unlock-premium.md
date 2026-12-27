# gracie-kidslearninggames-v06-lista-unlock-premium

## Pedidos
- *Pedido:* v05 UI bien pero candados siguen; quitar candados sin romper menú.
- *Resultado final:* niveles jugables + iconos de candado ocultos (CheckFullVersion ejecuta SetUnlocked en cada botón).
- *Estado:* hecho (causa raíz corregida).

## Proyecto
- com.joongly.kids.learning.games 1.29 vc26, APKS arm64

## Hecho
- ZIP: `gracie-kidslearninggames-v06-feat-unlock-premium.zip`
- **Causa:** v02–v05 hacían RET de `CheckFullVersion`. Ese método es el que recorre los hexágonos y llama `SetUnlocked(true)` (oculta LockObject). Al anularlo, se podía jugar (ClickOnLockedItem RET) pero el candado seguía dibujado.
- **v06:**
  - Ya no RET `CheckFullVersion`
  - NOP early-exit en CheckFullVersion (0x16641e4, 0x1664288) para que siempre llegue al bucle SetUnlocked
  - RET ClickOnLockedItem / GoToPremium / ClickOnAd
  - IsPurchased → true
  - Sin patches de LDRB isUnlocked (v03) ni NOP Update (v05)

## Pendiente
- Ella: desinstalar, v06, APKS completo, borrar datos, comprobar candados y menú

## Hallazgos
- GotPurchase llama a CheckFullVersion; el hide real está ahí

## Verificación
- BLs a SetUnlocked en 0x16642e0 / 0x1664328 confirmados dentro de CheckFullVersion

## Para retomar
- Si candados siguen: CheckFullVersion puede no llamarse al abrir menú → forzar llamada desde Start/BuildMainView
- Estable jugable: v02; v06 = v02 + hide por ruta correcta
