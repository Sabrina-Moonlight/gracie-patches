# Quetta + build fix

## Changes
- fix build: plugin app.morphe.patches 2.1.0 → 2.1.2 (2.1.0 no existe en registry)
- fix build: settings acepta secret GPR_KEY para leer GitHub Packages de MorpheApp
- fix Quetta: sin CloneAppPatch duplicado; Editor smali escapado
- feat Quetta: Custom setup + Disable default tracking forzados

## Si el Actions sigue sin encontrar el plugin
Añade secret GPR_KEY (PAT con read:packages al registry MorpheApp). Ver release.yml.fragment.md
