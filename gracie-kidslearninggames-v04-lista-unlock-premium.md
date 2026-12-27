# gracie-kidslearninggames-v04-lista-unlock-premium

## Pedidos
- *Pedido:* (1) verificar que los patches sirvan en Android antiguo / “v7”; (2) quitar de la vista los hexágonos de anuncios (no solo que no hagan nada).
- *Resultado final:* candados ocultos; hexágonos Ad sin acción (y si el menú los instancia igual, al menos no abren tienda/otra app). Aclaración de Android.
- *Estado:* hecho (nativo reforzado). Hexágonos Ad pueden seguir dibujados (vienen del layout/GameOrders en escena); se anulan ClickOnAd + GoToKidsColoring + GoToKidsGames2.

## Proyecto
- App: com.joongly.kids.learning.games 1.29 vc26
- **minSdkVersion = 32 (Android 12)**. No es un tema del patch: el APK oficial no instala en Android 7/8/9/10/11 sin bajar minSdk a mano (otro trabajo).
- Los parches IL2CPP son del binario arm64, independientes de la versión de Android *siempre que la app pueda ejecutarse*.

## Hecho
- ZIP: `gracie-kidslearninggames-v04-feat-unlock-premium.zip`
- Sobre v03:
  - `SetUnlocked` fuerza estado true (oculta LockObject de verdad)
  - RET `GoToKidsColoring` + `GoToKidsGames2` (destinos de los hex Ad)
  - RET `ClickOnAd` (ya en v03)
  - Resto de gates v02/v03

## Pendiente
- Ella: subir v04, APKS completo, desinstalar, instalar, borrar datos
- Si los hex Ad **siguen visibles** (solo dibujo): habría que filtrar GameOrders / prefabs en BuildMainView (offsets más frágiles); reportar y hacemos v05
- Si la tablet es Android < 12: la app stock no instala; decir versión exacta de Android

## Hallazgos
- Android “v7” ≠ patch version. App exige API 32+
- Hex Ad = cross-promo a `com.joongly.kids.coloring` y `com.kakadoo.kids.learning...` (market:// en strings)

## Verificación
- Offsets en libil2cpp.so de paneer
- minSdk leído del manifest del app.zip

## Para retomar
- v05 solo si Ad hexes siguen en pantalla tras v04
