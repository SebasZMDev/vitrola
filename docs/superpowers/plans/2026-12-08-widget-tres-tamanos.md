# Widget en tres tamaños y selector — Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Widget con diseño chico, mediano y grande, y un botón ♫ que abre un selector flotante.

**Architecture:** Un layout por tamaño con los mismos ids; `PlayerWidget.build` los llena. El selector es una activity translúcida en Compose que usa el `PlayerController` de la app.

**Tech Stack:** RemoteViews, Compose, JUnit4.

**Spec:** `docs/superpowers/specs/2026-12-08-widget-tres-tamanos-design.md`

## Global Constraints
- minSdk 26, sin dependencias nuevas. Rutas relativas a `app/src/main/`.
- Textos: "¿Qué ponemos?", "Favoritas", "Todo en aleatorio", "Sigue · …".
- La actualización de solo progreso sigue siendo parcial (sin portada).
- Bitmaps del widget pequeños (viajan por binder): portada de máximo 300 px.
- Tests: `./gradlew testZmDebugUnitTest`. No usar `gradlew --stop` ni reiniciar el emulador sin avisar.

## Review Focus
- Sin música cargada (recién reiniciado el teléfono): los tres tamaños se ven bien y ♫ funciona.
- Widget redimensionado en Android 8–11: cambia de diseño.
- Playlist con canciones borradas del teléfono: se saltan; si no queda ninguna, no aparece.
- Elegir en el selector con el servicio apagado: empieza a sonar aunque la ventana se cierre.
- Letra del sistema grande: la franja no corta los controles.

---

### Task 1: Tres diseños
**Files:** Create `res/layout/widget_player_small.xml`, `res/layout/widget_player_large.xml`, `java/com/sebas/musicplayer/widget/WidgetSize.kt`, `res/drawable/ic_widget_list.xml`; Modify `res/layout/widget_player.xml` (mediano), `widget/PlayerWidget.kt`, `res/xml/widget_player_info.xml`; Test `app/src/test/java/com/sebas/musicplayer/widget/WidgetSizeTest.kt`.

**Interfaces — Produces:** `enum class WidgetSize { SMALL, MEDIUM, LARGE }`, `fun widgetSizeFor(heightDp: Int): WidgetSize`.

- [ ] **Step 1:** test que falla: `widgetSizeFor(0) == MEDIUM` (el sistema aún no informa), `60 → SMALL`, `109 → SMALL`, `110 → MEDIUM`, `229 → MEDIUM`, `230 → LARGE`.
- [ ] **Step 2:** correr; esperado: no compila.
- [ ] **Step 3:** implementar `widgetSizeFor`.
- [ ] **Step 4:** layouts. Los tres usan los ids actuales más `widget_list` (♫); un layout puede omitir ids (RemoteViews ignora las acciones sobre ids ausentes). Chico: portada, título, artista, prev/play/next, ♫. Mediano: quita cabecera y "Sigue", favorita junto al título, portada, barra y controles con ♫. Grande: cabecera, `sleeveArt` centrada ocupando el alto libre, título, artista, barra, favorita + controles + ♫, "Sigue · …". Textos de una línea.
- [ ] **Step 5:** `PlayerWidget`: API 31+ `RemoteViews(mapOf(SizeF(180f,40f) to chico, SizeF(220f,110f) to mediano, SizeF(220f,230f) to grande))`; antes, por widget id, con `OPTION_APPWIDGET_MAX_HEIGHT` en vertical y `onAppWidgetOptionsChanged` → `update(force = true)`. La actualización parcial usa el layout que corresponda a cada id (en 31+, el mismo mapa solo con progreso). `info.xml`: `minResizeHeight="40dp"`, `minResizeWidth="180dp"`; tamaño inicial 4x2 sin cambios.
- [ ] **Step 6:** tests y `assembleZmDebug`; commit `feat: widget en tres tamaños`.

### Task 2: Selector de playlist
**Files:** Create `java/com/sebas/musicplayer/widget/PickerActivity.kt`, `widget/PickerEntries.kt`; Modify `playback/PlayerController.kt`, `playback/MediaControllerPlayerController.kt`, `widget/PlayerWidget.kt`, `AndroidManifest.xml`, `res/values/themes.xml`; Test `app/src/test/java/com/sebas/musicplayer/widget/PickerEntriesTest.kt`.

**Interfaces — Produces:**
```kotlin
data class PickerEntry(val kind: Kind, val name: String, val songs: List<Song>, val coverPath: String? = null) { enum class Kind { FAVORITES, PLAYLIST, SHUFFLE_ALL } }
fun pickerEntries(all: List<Song>, favoriteIds: List<Long>, playlists: List<Pair<Playlist, List<Long>>>): List<PickerEntry>
fun PlayerController.playList(songs: List<Song>, shuffle: Boolean)   // miembro de la interfaz
```
`playList`: en orden → aleatorio apagado y repetición OFF, desde el índice 0. Aleatorio → aleatorio + repetir todo (el "mix" de la app), desde un índice al azar. Todo en un solo `withController`.

- [ ] **Step 1:** tests que fallan: orden Favoritas, playlists, aleatorio; ids que ya no existen se omiten conservando el orden; lista sin canciones no aparece; biblioteca vacía → lista vacía.
- [ ] **Step 2:** correr; esperado: no compila.
- [ ] **Step 3:** implementar `pickerEntries` y `playList`.
- [ ] **Step 4:** `PickerActivity` (`ComponentActivity`, tema translúcido, `excludeFromRecents`, `taskAffinity=""`, `exported=false`): diálogo "¿Qué ponemos?" con cada entrada (portada propia o primera carátula, nombre, cantidad); tocar → `playList` y `finish()`; fuera → `finish()`. Sin permiso de audio → abre `MainActivity` y `finish()`. Biblioteca vacía → "No hay música". `widget_list` en `build` lleva un `PendingIntent.getActivity` (requestCode 2).
- [ ] **Step 5:** tests, `assembleZmDebug assembleStoreDebug`; commit `feat: selector de playlist desde el widget`.
- [ ] **Step 6:** en emulador (pedir turno): los tres tamaños, selector con la app cerrada, y de paso las portadas pendientes.
