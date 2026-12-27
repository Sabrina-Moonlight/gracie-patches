# gracie-kidslearninggames-v02-lista-unlock-premium

## Pedidos
- *Pedido:* patch que desbloquee niveles premium; v01 DEX no bastó (candados siguen); llegó kids-arm64-il2cpp.zip con libil2cpp.so.
- *Resultado final:* ZIP v02 con patch nativo IL2CPP + DEX; al parchear APKS completo (base+arm64), instalar limpio y borrar datos, niveles sin candado.
- *Estado:* hecho (offsets verificados en el .so entregado).

## Proyecto
- Gracie Patches (Morphe), `app.template.patches.kidslearninggames`
- App: **Kids Learning Games** `com.joongly.kids.learning.games` 1.29 (vc 26)
- Unity IL2CPP metadata v39, arm64
- APKS obligatorio (native en split arm64)

## Hecho
- ZIP: `gracie-kidslearninggames-v02-feat-unlock-premium.zip`
- Dump Il2CppDumper sobre libil2cpp.so + global-metadata → offsets exactos
- Native (`lib/arm64-v8a/libil2cpp.so`):
  - UIController.ClickOnLockedItem @ 0x1667db0 → RET
  - UIController.GoToPremium @ 0x1667e9c → RET
  - UIController.CheckFullVersion @ 0x16641c8 → RET
  - UIController.SecretUnlockAll @ 0x16683d0 → RET
  - GooglePurchase.IsPurchased @ 0x2c9df30 → MOV W0,#1; RET
- DEX (igual v01 + dependsOn native): Purchase PURCHASED/ack, synthetic purchases, PlayerPrefs via helper
- Helper: `KidsLearningGamesUnlockHelper.java` (sin cambios de lógica)

## Pendiente
- Ella: subir v02, Sort Uploads, parchear **APKS completo** (base + split arm64), desinstalar app anterior, instalar, **borrar datos**, abrir y comprobar candados

## Hallazgos
- `DataController.got_full_version` (0x20) y `GameMenuItem.isUnlocked` (0x28) son campos; CheckFullVersion/SecretUnlockAll los actualizan. RET en ClickOnLockedItem evita abrir tienda al tocar candado.
- GotPurchase **no** se RET (debe escribir flags si Billing responde).
- SetUnlocked no se fuerza a true en entrada (recibe bool); el flujo principal es CheckFullVersion + IsPurchased + no-op ClickOnLockedItem.

## Decisiones
- Solo offsets de este build 1.29; AppTarget null por cercanos
- rawResourcePatch falla si falta libil2cpp.so (mensaje claro: usar APKS completo)

## Verificación
- Prologues leídos en el .so antes de patch (valid stubs)
- Simulación write RET/RETURN_TRUE en memoria OK
- No se compiló el proyecto completo

## Para retomar
- Archivos: `patches/.../kidslearninggames/UnlockPremiumPatch.kt`, helper en extensions
- Si algún nivel sigue bloqueado: logcat + revisar si otro método muestra candado (timer lock isTimerLocked)
