# gracie-quetta v17 — lista

## Pedidos
- Pedido (sin texto en este chat; deducido de la memoria y el registro): arreglar el fallo del paso "Actualizar lista y paquete de patches" para que se publique el release con el parche de privacidad de Quetta.
  Resultado final: Release en verde, v1.0.110 publicada.  Estado: hecho, falta que ella lo confirme.

## Proyecto
gracie-patches: parches Morphe (Kotlin). Release: .github/workflows/release.yml. Subidas: Drop-Files/ + sort_uploads.yml.
Parche de Quetta: patches/src/main/kotlin/app/template/patches/quetta/DisableDefaultTrackingPatch.kt (compila, run con VERSION 1.0.110).

## Hecho
- v17: causa = README.md reemplazado por las notas de Quetta, sin marcas PATCHES_START/END; el script salía con código 1.
  README.md nuevo y mínimo; notas movidas a docs/quetta-privacidad.md; borrado ROUTES.txt sobrante de la raíz.

## Pendiente
- Probar en el teléfono el parche de Quetta (no está probado en dispositivo).

## Hallazgos
- sort_uploads.yml procesa DELETE.txt ANTES de mover los archivos sueltos: poner la lista en DELETE.txt da "no existe",
  marca error y NO lanza Release. Por eso esta lista se queda en la raíz del proyecto.
- Claude no trabaja en los parches que desbloquean funciones de pago ni quitan protecciones (PairIP, licencias).

## Verificación
Imitados en local Sort Uploads (archivos colocados, nada pendiente) y el paso que fallaba (termina bien; 16 patches con la lista vieja del ZIP, en GitHub serán 17; jq no está aquí y se imitó con Python).
No probado en GitHub.

## Para retomar
Si Release vuelve a fallar, pedir el registro. README.md debe conservar las dos marcas.
