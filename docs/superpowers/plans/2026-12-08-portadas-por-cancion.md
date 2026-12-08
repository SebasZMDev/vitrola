# Portadas propias por canción — Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Elegir una imagen de la galería como portada de una o varias canciones, y poder quitarla.

**Architecture:** Tabla Room `song_covers` y archivos en `filesDir/song_covers`. `OverridingSongRepository` sustituye `Song.artworkUri` por la portada propia, así listas, reproductor, cola, notificación y widget la heredan sin cambios.

**Tech Stack:** Kotlin, Compose, Room, JUnit4 + mockk.

**Spec:** `docs/superpowers/specs/2026-12-08-portadas-por-cancion-design.md`

## Global Constraints
- Imagen: cuadrada, 600x600 JPEG, con `CoverImage.saveSquareJpeg`.
- No se escribe en los archivos de audio ni se tocan el respaldo ni `song_overrides`.
- Textos de UI exactos: "Cambiar portada", "Quitar portada", "No se pudo leer la imagen".
- Sin dependencias nuevas. Base: `app/src/main/java/com/sebas/musicplayer/` (abajo, rutas relativas a ella).
- Tests: `./gradlew testZmDebugUnitTest`. No usar `gradlew --stop` ni reiniciar el emulador sin avisar.

## Review Focus
- Archivo de portada que ya no existe (datos restaurados por Android): se ve la carátula original.
- Imagen ilegible: no cambia nada y no queda archivo a medias.
- La misma canción dos veces en la selección (playlist): se procesa una vez.
- Canción eliminada del teléfono: su portada se limpia.
- Canción en cola que no es la actual: también se actualiza.

---

### Task 1: Guardado de portadas

**Files:**
- Create: `data/library/SongCoverEntity.kt` (entidad + `SongCoverDao`), `data/library/SongCoverRepository.kt`
- Modify: `data/playlist/db/MusicDatabase.kt` (versión 8, `MIGRATION_7_8`), `app/schemas/.../8.json` (lo genera KSP)
- Test: `app/src/test/java/com/sebas/musicplayer/data/library/SongCoverRepositoryTest.kt`

**Interfaces — Produces:**
```kotlin
@Entity(tableName = "song_covers") data class SongCoverEntity(@PrimaryKey val songId: Long, val path: String)
@Dao interface SongCoverDao { suspend fun getAll(): List<SongCoverEntity>; suspend fun upsertAll(items: List<SongCoverEntity>); suspend fun deleteByIds(ids: List<Long>) }

class SongCoverRepository(
    private val dao: SongCoverDao,
    private val dir: File,
    private val writer: (source: Uri, target: File) -> Boolean,
) {
    suspend fun paths(): Map<Long, String>          // solo archivos que existen
    suspend fun setCover(songIds: List<Long>, source: Uri): Boolean
    suspend fun removeCovers(songIds: List<Long>)
}
```
`setCover` y `removeCovers` corren en `Dispatchers.IO`. Un archivo nuevo (`UUID.jpg`) por llamada, compartido por los ids; los archivos anteriores se borran solo si ninguna fila los usa. Partir las listas de ids en bloques de 900 para `deleteByIds` (límite de SQLite).

- [ ] **Step 1: Tests que fallan** (DAO falso en memoria, `TemporaryFolder`, `writer` que crea el archivo):
  - `una portada se comparte entre las elegidas`: `setCover(listOf(1,2,1), uri)` → `true`, `paths().keys == {1,2}`, un solo archivo en `dir`.
  - `si la imagen no se lee no cambia nada`: con portada previa en 1, `writer` que escribe y devuelve `false` → `false`, misma ruta, un solo archivo.
  - `el archivo viejo se borra solo cuando nadie lo usa`: portada A en 1 y 2; B en 1 → 2 archivos; `removeCovers(listOf(2))` → 1 archivo.
  - `un archivo perdido no cuenta`: borrar el archivo → `paths()` vacío.
- [ ] **Step 2:** correr tests; esperado: no compila.
- [ ] **Step 3:** implementar. Migración: `CREATE TABLE IF NOT EXISTS song_covers (songId INTEGER NOT NULL, path TEXT NOT NULL, PRIMARY KEY(songId))`, añadir `abstract fun songCoverDao()` y registrar la migración.
- [ ] **Step 4:** tests en verde; comprobar que el SQL de `8.json` coincide con el de la migración.
- [ ] **Step 5:** commit `feat: guardado de portadas por canción`.

### Task 2: La portada propia reemplaza la carátula

**Files:**
- Modify: `data/library/OverridingSongRepository.kt`, `di/AppContainer.kt`
- Test: `app/src/test/java/com/sebas/musicplayer/data/library/OverridingSongRepositoryTest.kt`

**Interfaces — Consumes:** `SongCoverRepository.paths()`.
**Produces:** `OverridingSongRepository(delegate, dao, covers: suspend () -> Map<Long, Uri> = { emptyMap() })`; `AppContainer.songCovers: SongCoverRepository`.

- [ ] **Step 1: Tests que fallan:**
  - `la portada propia sustituye la caratula`: `covers = { mapOf(1L to propia) }` → canción 1 con `artworkUri == propia`, canción 2 intacta. Sin ninguna fila en `song_overrides` (el `return` temprano actual no debe saltársela).
  - `restaurar originales no quita la portada`: tras `clearEdits(listOf(1))`, sigue `propia`.
- [ ] **Step 2:** correr; esperado: falla.
- [ ] **Step 3:** implementar. En `AppContainer`: `dir = File(filesDir, "song_covers")` (crearlo), `writer` con `CoverImage.saveSquareJpeg`, `covers = { songCovers.paths().mapValues { Uri.fromFile(File(it.value)) } }`.
- [ ] **Step 4:** tests en verde.
- [ ] **Step 5:** commit `feat: mostrar la portada propia en toda la app`.

### Task 3: Menús y actualización en vivo

**Files:**
- Create: `ui/components/SongCoverActions.kt`
- Modify: `ui/components/SongMenuButton.kt`, `ui/components/SongSelection.kt`

**Interfaces — Consumes:** `AppContainer.songCovers`, `songEditor.getSongs(false)`, `songEdits`, `PlayerController.updateSongInfo`, `songDeletions`.

- `SongCoverViewModel(covers, editor, edits, player)` con `val withCover: StateFlow<Set<Long>>`, `fun load()`, `fun set(ids: List<Long>, source: Uri, onError: () -> Unit)`, `fun remove(ids: List<Long>)`, y `Factory`. Tras cambiar: `edits.emit(Unit)` y `updateSongInfo` para **cada** canción afectada que esté en `player.state.value.queue` (no solo la actual).
- Selector: `rememberLauncherForActivityResult(PickVisualMedia())` con `ImageOnly`. Registrarlo **fuera** del menú desplegable (que se destruye al cerrarse) y guardar los ids pendientes con `rememberSaveable` (`LongArray`).
- ⋮ de canción: "Cambiar portada" bajo "Editar"; "Quitar portada" solo si la canción tiene una.
- Selección múltiple: los mismos dos ítems; "Quitar portada" si alguna marcada tiene. La selección se limpia al elegir imagen, no al cancelar.
- Si `setCover` devuelve `false`: Toast "No se pudo leer la imagen".
- Limpieza de eliminadas: en `AppContainer`, recoger `songDeletions` y llamar `songCovers.removeCovers(ids)`.

- [ ] **Step 1:** implementar.
- [ ] **Step 2:** `./gradlew testZmDebugUnitTest assembleZmDebug assembleStoreDebug`; esperado: BUILD SUCCESSFUL.
- [ ] **Step 3:** en emulador (pedir turno): poner portada a la canción que suena y a una en cola, borrar la imagen de la galería, cerrar y abrir la app. Se ve en lista, reproductor, cola, notificación y widget; "Quitar portada" devuelve la original; borrar la canción deja `song_covers` sin su archivo.
- [ ] **Step 4:** commit `feat: cambiar y quitar portada desde los menús`.
