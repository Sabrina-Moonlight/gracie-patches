# Gracie Patches — build fix

## Changes
- fix build: plugin `software.morphe.patches` 2.3.1 → `app.morphe.patches` 2.1.2 (coords correctos + registry MorpheApp)
- fix build: settings con GitHub Packages (GPR_KEY / GITHUB_TOKEN) para resolver el plugin y la librería
- fix build: libs.versions.toml con `app.morphe:morphe-patches-library` (no io.github.morpheapp)
- fix build: patches/build.gradle.kts fuerza `buildAndroid` antes del MPP

## Si Actions no encuentra el plugin
En el repo: Settings → Secrets → Actions → secret `GPR_KEY` = PAT con permiso `read:packages` al registry de MorpheApp.
El workflow ya pasa `GITHUB_TOKEN`; si falla, añade `GPR_KEY` y en el step de compile:
`GPR_KEY: ${{ secrets.GPR_KEY }}`
