# gracie-kidslearninggames-v05-lista-unlock-premium

## Pedidos
- *Pedido:* seguir tras v02 estable; quitar candados visuales sin romper el menú (v03/v04 dejaron huecos blancos); ads si se puede sin romper.
- *Resultado final:* jugable como v02; candados ocultos vía SetUnlocked real; clic en Ad no hace nada. Si UI se rompe otra vez → volver a v02.
- *Estado:* hecho (enfoque distinto a v03/v04).

## Proyecto
- com.joongly.kids.learning.games 1.29 vc26, APKS, arm64 IL2CPP
- minSdk 32 (Android 12+); no relacionado con “tablet”

## Hecho
- ZIP: `gracie-kidslearninggames-v05-feat-unlock-premium.zip`
- **No** repite el error de v03: no parchea LDRB isUnlocked (eso saltaba el código que oculta LockObject).
- v05:
  - Gates acceso = v02
  - NOP del CBNZ en Update → siempre pasa por la ruta que llama SetUnlocked
  - SetUnlocked fuerza state=true → LockObject.SetActive(false) con la lógica original
  - ClickOnAd → RET (hex Ad pueden verse; no abren)
- DEX helper igual

## Pendiente
- Ella: desinstalar, v05, APKS completo, instalar, borrar datos
- Si menú se ve mal otra vez: volver a v02 y avisar
- Si candados siguen pero se juega bien: reportar (habrá otro sitio que activa LockObject)

## Hallazgos
- v03 forzaba lecturas isUnlocked=1 → CBNZ iba al epílogo y **nunca** ejecutaba SetActive(false) del candado
- Por eso candados visibles + huecos

## Verificación
- Flujo Update/SetUnlocked/SetActive mapeado en el .so
- Offsets v02 reutilizados

## Para retomar
- Estable conocido: v02
- v05 = v02 + hide candado por ruta correcta + Ad click no-op
