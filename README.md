# Gracie's Patches

Patches for apps I like. Use with [Morphe](https://github.com/MorpheApp).

<!-- PATCHES_START -->
> **[v1.3.0](https://github.com/Sabrina-Moonlight/gracie-patches/releases/tag/v1.3.0)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`main`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**19 patches** across **15 apps**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Aesthetic Widgets**](PATCHES.md#aesthetic-widgets-comremiwidget) | 1 | `85.1.4` | [`com.remi.widget`](https://play.google.com/store/apps/details?id=com.remi.widget) |
| 2 | [**Fun For Toddlers**](PATCHES.md#fun-for-toddlers-comtappyhappyfunfortoddlers) | 1 | `1.15` | [`com.tappyhappy.funfortoddlers`](https://play.google.com/store/apps/details?id=com.tappyhappy.funfortoddlers) |
| 3 | [**Glass Widgets**](PATCHES.md#glass-widgets-comjndappglasswidgets) | 1 | `1.0.2` | [`com.jndapp.glass.widgets`](https://play.google.com/store/apps/details?id=com.jndapp.glass.widgets) |
| 4 | [**Glassix: Glass Widgets &amp; Theme**](PATCHES.md#glassix-glass-widgets--theme-comsabanglassyglasswidgetsthemes) | 1 | `1.0.3` | [`com.saban.glassy.glasswidgets.themes`](https://play.google.com/store/apps/details?id=com.saban.glassy.glasswidgets.themes) |
| 5 | [**Hamster Escape**](PATCHES.md#hamster-escape-ggsundayhamsterescape) | 1 | — | [`gg.sunday.hamsterescape`](https://play.google.com/store/apps/details?id=gg.sunday.hamsterescape) |
| 6 | [**Kids doctor games**](PATCHES.md#kids-doctor-games-combimibookidsdoctorgames) | 1 | `1.12` | [`com.bimiboo.kids.doctor.games`](https://play.google.com/store/apps/details?id=com.bimiboo.kids.doctor.games) |
| 7 | [**Kids Learning Games**](PATCHES.md#kids-learning-games-comjoonglykidslearninggames) | 1 | `1.29` | [`com.joongly.kids.learning.games`](https://play.google.com/store/apps/details?id=com.joongly.kids.learning.games) |
| 8 | [**Minimal Widgets**](PATCHES.md#minimal-widgets-comjndappminimalwidgets) | 1 | `2.2.11` | [`com.jndapp.minimal.widgets`](https://play.google.com/store/apps/details?id=com.jndapp.minimal.widgets) |
| 9 | [**Orientation Control**](PATCHES.md#orientation-control-netmm2dandroidorientationfaker) | 1 | `7.10.3` | [`net.mm2d.android.orientationfaker`](https://play.google.com/store/apps/details?id=net.mm2d.android.orientationfaker) |
| 10 | [**Puzzle For Children**](PATCHES.md#puzzle-for-children-comtappyhappypuzzleforchildren) | 1 | — | [`com.tappyhappy.puzzleforchildren`](https://play.google.com/store/apps/details?id=com.tappyhappy.puzzleforchildren) |
| 11 | [**Puzzles Kids**](PATCHES.md#puzzles-kids-comgamesforkidsanimalspuzzlesjigsaw) | 1 | — | [`com.gamesforkids.animals.puzzles.jigsaw`](https://play.google.com/store/apps/details?id=com.gamesforkids.animals.puzzles.jigsaw) |
| 12 | [**Quetta Browser**](PATCHES.md#quetta-browser-netquettabrowser) | 2 | `2.2.7` | [`net.quetta.browser`](https://play.google.com/store/apps/details?id=net.quetta.browser) |
| 13 | [**Quick Settings**](PATCHES.md#quick-settings-itsimonesestitontiles) | 1 | `12.0.3-17888438` | [`it.simonesestito.ntiles`](https://play.google.com/store/apps/details?id=it.simonesestito.ntiles) |
| 14 | [**Screen Recording App**](PATCHES.md#screen-recording-app-detwokitscreenrecordingapp) | 1 | `1.11` | [`de.twokit.screen.recording.app`](https://play.google.com/store/apps/details?id=de.twokit.screen.recording.app) |
| 15 | [**Themezy**](PATCHES.md#themezy-aistarviathemewidgeticoncustomize) | 1 | `1.0.0` | [`ai.starvia.theme.widget.icon.customize`](https://play.google.com/store/apps/details?id=ai.starvia.theme.widget.icon.customize) |
| 16 | [**Universal**](PATCHES.md#universal) | 3 | — | — |
<!-- PATCHES_END -->


## Reportar un cierre / crash (universal)

Si una app parcheada se cierra al abrir, no hace falta Termux ni adb. Usa la terminal de **Shizuku Next** (opción *Shizuku*).

**1. Nombre interno de la app**
```
pm list packages -3
```

**2. Tipo de cierre**
```
dumpsys activity exit-info NOMBRE.DEL.PAQUETE > /sdcard/Download/cierre.txt
```
`APP CRASH(EXCEPTION)` = error interno de la app.

**3. Detalle del error**
```
dumpsys dropbox --print data_app_crash > /sdcard/Download/detalle.txt
```

**4. Qué enviar**
En `detalle.txt` busca `Process:` con el nombre del paquete y las líneas `Caused by:`.
Adjunta `cierre.txt` y `detalle.txt` (o pega el bloque del `Caused by`).

Cuando termines, borra esos archivos de Descargas: pueden tener datos personales.
