# Proteger de picos Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Por canción, un botón analiza el archivo una vez, guarda el pico de cada ~100 ms, y al reproducir un procesador de audio baja solo los picos que pasen de un techo.

**Architecture:** Se guardan los *picos del archivo* (no la reducción), así cambiar el volumen propio no obliga a re-analizar: al reproducir, la reducción se calcula con `pico + gainDb` contra el techo. `SongAudioRenderer` ya fija el volumen propio en cada trozo de audio; ahora también fija la posición dentro de la canción y la curva. Un `PeakCurveAudioProcessor` va después de `GainAudioProcessor`.

**Tech Stack:** Kotlin, Media3/ExoPlayer (`BaseAudioProcessor`, `MediaCodecAudioRenderer`), `MediaCodec`, Compose. Pruebas con JUnit (`./gradlew testZmDebugUnitTest`).

**Spec:** `docs/superpowers/specs/2026-12-13-proteger-picos-design.md`

## Global Constraints

- Techo fijo: −12 dBFS de pico (`PeakMath.CEILING_DB = -12f`). Trozos de 100 ms (`PeakMath.BLOCK_MS = 100`).
- El archivo de música no se modifica nunca. La curva no se aplica a canciones sin análisis.
- Solo por canción, activado a mano desde `SongVolumeSheet`; sin botón para toda la biblioteca.
- Textos de la app en español, tono corto y directo, como los de `SongVolumeSheet`.
- Rama nueva `feat/proteger-picos` desde la actual. Un commit por tarea. Emulador compartido: avisar turno antes de usarlo, no `gradlew --stop`.

## Review Focus

- Canción en silencio o con muestras en 0: sin picos (−inf) → sin reducción, sin NaN en el audio.
- Canción más corta que un trozo (<100 ms) o curva vacía: no revienta, no hace nada.
- Salto (seek) a mitad de canción: la reducción sale de la posición nueva, no de la cuenta de muestras.
- Cambiar el volumen propio mientras suena: la reducción se recalcula con el nuevo `gainDb` sin re-analizar.
- Archivo que no se puede decodificar o análisis cancelado: estado "Failed", no se guarda curva a medias.
- Mono y estéreo (el pico es el máximo de todos los canales).

---

### Task 1: Matemática de picos (pura)

**Files:**
- Create: `app/src/main/java/com/sebas/musicplayer/playback/gain/PeakMath.kt`
- Test: `app/src/test/java/com/sebas/musicplayer/playback/gain/PeakMathTest.kt`

**Interfaces:**
- Produces:
  - `object PeakMath { const val CEILING_DB = -12f; const val BLOCK_MS = 100 }`
  - `class PeakMeter(sampleRate: Int, channels: Int) { fun add(samples: FloatArray, count: Int); fun result(): FloatArray }` — `result()` = pico en dBFS por trozo (`Float.NEGATIVE_INFINITY` para silencio), incluye el trozo parcial final.
  - `fun PeakMath.reduction(peaksDb: FloatArray, gainDb: Float, ceilingDb: Float = CEILING_DB): FloatArray` — dB a restar (≤ 0) por trozo: `min(0, ceiling − (peak + gain))`, suavizado: cada trozo toma el mínimo de sí mismo y de los 2 siguientes (anticipación ~200 ms) y el anterior (soltado), para que la bajada empiece antes del pico.
  - `fun PeakMath.reductionAt(curve: FloatArray, positionUs: Long): Float` — interpola linealmente entre trozos; fuera de rango usa el extremo; curva vacía → 0f.

- [ ] **Step 1: Write the failing tests** en `PeakMathTest`:
  - `meter_one_block_peak`: 1 canal, 1000 Hz, 100 muestras de 0.5 y una de −1.0 → un resultado ≈ 0 dB (±0.01).
  - `meter_stereo_takes_max_of_channels`: muestras intercaladas L=0.1, R=0.5 → ≈ −6.02 dB.
  - `meter_silence_is_negative_infinity`.
  - `meter_partial_last_block_is_included`.
  - `reduction_is_zero_under_ceiling`: picos −20 dB, gain 0 → todo 0f.
  - `reduction_pulls_peak_down_to_ceiling`: pico −2 dB, gain 0 → el trozo del pico ≈ −10 dB.
  - `reduction_counts_song_gain`: pico −14, gain +6 → queda en −8, 4 dB sobre el techo → ≈ −4.
  - `reduction_starts_before_the_peak`: picos `[-30,-30,-30,-2]` → el trozo 1 y 2 ya < 0.
  - `reduction_at_interpolates` y `reduction_at_empty_curve_is_zero`, `reduction_at_negative_position_uses_first`.
- [ ] **Step 2:** `./gradlew testZmDebugUnitTest --tests "*PeakMathTest"` → FAIL (no compila: falta `PeakMath`).
- [ ] **Step 3: Implement** `PeakMath.kt` con las firmas de Interfaces. `result()` no debe devolver NaN nunca.
- [ ] **Step 4:** mismo comando → PASS.
- [ ] **Step 5: Commit** `git add app/src/main/java/com/sebas/musicplayer/playback/gain/PeakMath.kt app/src/test/java/com/sebas/musicplayer/playback/gain/PeakMathTest.kt && git commit -m "feat: matemática de picos por trozo"`

### Task 2: Guardado de picos

**Files:**
- Create: `app/src/main/java/com/sebas/musicplayer/playback/gain/PeakCurveStore.kt`
- Test: `app/src/test/java/com/sebas/musicplayer/playback/gain/PeakCurveStoreTest.kt`

**Interfaces:**
- Consumes: `PeakMath.reduction`.
- Produces: `class PeakCurveStore(private val dir: File)`:
  - `fun save(songId: Long, peaksDb: FloatArray)` — escribe `dir/<songId>.peaks` (archivo binario: `Int` cantidad + floats big-endian) a un archivo temporal y lo renombra, para no dejarlo a medias.
  - `fun peaks(songId: Long): FloatArray?` — con caché en memoria; null si no existe o está corrupto.
  - `fun has(songId: Long): Boolean`, `fun delete(songId: Long)`.
  - `fun reductionFor(songId: Long, gainDb: Float): FloatArray?` — `PeakMath.reduction` memoizada por `(songId, gainDb)` (solo la última por canción).
  - Seguro de usar desde el hilo de audio y el de la interfaz (`@Synchronized` o `ConcurrentHashMap`).

- [ ] **Step 1: Write the failing tests** (con `TemporaryFolder`): `save_then_peaks_roundtrips` (incluye `Float.NEGATIVE_INFINITY`), `peaks_missing_is_null`, `corrupt_file_is_null_not_crash` (archivo con 3 bytes), `delete_removes_file_and_cache`, `reduction_for_recomputes_when_gain_changes`, `has_reflects_state`.
- [ ] **Step 2:** `./gradlew testZmDebugUnitTest --tests "*PeakCurveStoreTest"` → FAIL.
- [ ] **Step 3: Implement** las firmas de arriba.
- [ ] **Step 4:** PASS.
- [ ] **Step 5: Commit** `feat: guardar los picos de cada canción`

### Task 3: Analizar los picos de una canción

**Files:**
- Modify: `app/src/main/java/com/sebas/musicplayer/playback/gain/LoudnessAnalyzer.kt`

**Interfaces:**
- Consumes: `PeakMeter`.
- Produces: `suspend fun peaks(uri: Uri): FloatArray?` en `LoudnessAnalyzer` (null si no se pudo leer o el decodificador se atascó, igual que `measure`).

- [ ] **Step 1:** Extraer el ciclo de decodificación de `measure` (`LoudnessAnalyzer.kt:19-103`) a una función privada `decode(uri, onSamples: (FloatArray, Int, sampleRate: Int, channels: Int) -> Unit): Boolean` (true si llegó al final). `measure` y `peaks` la usan; el comportamiento de `measure` no cambia (mismo `DecodeGuard`, misma cancelación, mismo `finally` que libera codec y extractor).
- [ ] **Step 2:** `peaks` crea el `PeakMeter` con el formato de salida real (el que ya usa `measure` al recibir `INFO_OUTPUT_FORMAT_CHANGED`) y devuelve `meter.result()`; null si `decode` devuelve false o no hubo muestras.
- [ ] **Step 3:** `./gradlew testZmDebugUnitTest assembleZmDebug` → PASS / BUILD SUCCESSFUL (las pruebas existentes de `gain/` siguen pasando; el analizador no se prueba con unit tests porque usa `MediaCodec`, se comprueba en la Task 6).
- [ ] **Step 4: Commit** `refactor: separar la decodificación del analizador; medir picos`

### Task 4: Aplicar la curva al reproducir

**Files:**
- Create: `app/src/main/java/com/sebas/musicplayer/playback/gain/PeakCurveAudioProcessor.kt`
- Modify: `app/src/main/java/com/sebas/musicplayer/playback/gain/SongAudioRenderer.kt:36-85`
- Modify: `app/src/main/java/com/sebas/musicplayer/playback/PlaybackService.kt:50` (y donde se arma el renderer y la cadena de procesadores)
- Test: `app/src/test/java/com/sebas/musicplayer/playback/gain/PeakCurveAudioProcessorTest.kt`

**Interfaces:**
- Consumes: `PeakMath.reductionAt`, `PeakCurveStore.reductionFor`.
- Produces:
  - `class PeakCurveAudioProcessor : BaseAudioProcessor()` con `@Volatile var curve: FloatArray?` y `@Volatile var positionUs: Long` (posición dentro de la canción del primer fotograma del trozo que entra). Mismos formatos que `GainAudioProcessor` (16 bit y float; otro → `UnhandledAudioFormatException`). Si `curve` es null o vacío, copia sin tocar. Si no, aplica la reducción en dB interpolada **por fotograma** (la posición avanza `1e6 / sampleRate` µs por fotograma), con `GainMath.apply`/`factor` ya existentes.
  - `SongAudioRenderer` recibe además `peakProcessor: PeakCurveAudioProcessor` y `curveOf: (songId: Long, gainDb: Float) -> FloatArray?`. En `processOutputBuffer`, antes de llamar a `super`: `peakProcessor.curve = id?.let { curveOf(it, gain) }` y `peakProcessor.positionUs = bufferPresentationTimeUs - outputStreamOffsetUs`.
  - `PlaybackService` registra el procesador **después** de `gainProcessor` y pasa `curveOf = peakStore::reductionFor`.

- [ ] **Step 1: Write the failing tests** (alimentando el procesador con `ByteBuffer`s a 1000 Hz, mono): `no_curve_passes_audio_unchanged`; `reduction_minus_6db_halves_amplitude` (curva constante −6.02); `position_selects_the_block` (curva `[0, -6, 0]`, `positionUs` dentro del trozo 1 → baja; dentro del 2 → no); `silence_stays_silence`; `unsupported_encoding_throws`.
- [ ] **Step 2:** `./gradlew testZmDebugUnitTest --tests "*PeakCurveAudioProcessorTest"` → FAIL.
- [ ] **Step 3: Implement** el procesador y la modificación del renderer/servicio. Comprobar en el código de Media3 usado (versión del proyecto) que `bufferPresentationTimeUs` incluye `outputStreamOffsetUs`; si no, ajustar la resta y dejarlo anotado con un comentario.
- [ ] **Step 4:** `./gradlew testZmDebugUnitTest assembleZmDebug` → PASS.
- [ ] **Step 5: Commit** `feat: bajar los picos al reproducir con la curva guardada`

### Task 5: Botón en la hoja de volumen

**Files:**
- Modify: `app/src/main/java/com/sebas/musicplayer/ui/nowplaying/SongVolumeSheet.kt:36-111`
- Modify: `app/src/main/java/com/sebas/musicplayer/ui/nowplaying/NowPlayingViewModel.kt`
- Modify: `app/src/main/java/com/sebas/musicplayer/di/AppContainer.kt` (crear el `PeakCurveStore` con `filesDir/peaks`, el mismo para el servicio y el modelo de vista)
- Test: pruebas del modelo de vista siguiendo el patrón de `NowPlayingViewModel` si ya existe uno; si no, probar la lógica de estado en una clase pequeña aparte.

**Interfaces:**
- Consumes: `LoudnessAnalyzer.peaks`, `PeakCurveStore.save/has/delete`.
- Produces: `sealed interface PeaksUi { Off; Working; On; Failed }`; `SongVolumeSheet` recibe `peaks: PeaksUi`, `onProtect: () -> Unit`, `onUnprotect: () -> Unit`.

- [ ] **Step 1: Write the failing tests** del estado: sin curva guardada → `Off`; `onProtect` pasa a `Working` y termina en `On` si `peaks` devuelve datos; en `Failed` si devuelve null o lanza excepción, **sin** guardar nada; `onUnprotect` borra y vuelve a `Off`; al cambiar de canción el estado se recalcula con `has(songId)`.
- [ ] **Step 2:** `./gradlew testZmDebugUnitTest --tests "*NowPlaying*"` → FAIL.
- [ ] **Step 3: Implement.** El análisis corre en `appScope` (sigue si cierran la hoja). En la hoja, debajo de la fila de "Nivelar automático": botón `OutlinedButton` "Proteger de picos" (con spinner y "Analizando…" mientras `Working`; "Quitar protección" cuando `On`). Textos de ayuda: `Off`: "Baja solo los golpes más fuertes de esta canción; lo suave queda igual."; `Working`: "Escuchando la canción entera, tarda unos segundos."; `On`: "Protegida: los picos no pasan de un nivel seguro."; `Failed`: "No pude leer este archivo."
- [ ] **Step 4:** `./gradlew testZmDebugUnitTest assembleZmDebug` → PASS.
- [ ] **Step 5: Commit** `feat: botón proteger de picos en el volumen de la canción`

### Task 6: Prueba en el emulador y cierre

**Files:**
- Modify: `README.md` (una línea en las funciones) si el README lista funciones.

- [ ] **Step 1:** Avisar turno del emulador. Instalar `assembleZmDebug`, cargar una canción de Leyland Kirby con picos fuertes.
- [ ] **Step 2:** Comprobar: sin proteger, suena el pico; pulsar "Proteger de picos" → termina en "Protegida"; el pico baja y las partes suaves no cambian; saltar con la barra a mitad y a justo antes de un pico → sigue protegido; subir el volumen propio +3 dB → los picos siguen sin pasar el techo; "Quitar protección" → vuelve al original; cerrar y reabrir la app → sigue protegida.
- [ ] **Step 3:** Revisar `logcat` filtrando `ZmGain` por errores. Anotar en el commit cualquier ajuste (p. ej. el desfase de posición de la Task 4).
- [ ] **Step 4: Commit** `docs: proteger de picos probado en emulador`
