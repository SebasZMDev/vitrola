# Nivelar en paralelo Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Que "nivelar la biblioteca" mida varias canciones a la vez en vez de una por una, sin cambiar el resultado.

**Architecture:** `LibraryLeveler.run` (hoy un `forEachIndexed` secuencial) pasa a medir hasta 4 canciones a la vez con un límite de concurrencia; el progreso, la cancelación y el plan final se comportan igual.

**Tech Stack:** Kotlin coroutines, JUnit (`./gradlew testZmDebugUnitTest`).

**Spec:** conversación del 2026-12-13 (sin documento): medir en paralelo, 4 a la vez, sin cambiar qué se mide ni el resultado.

## Global Constraints

- Concurrencia máxima: 4 (`LibraryLeveler.PARALLELISM = 4`).
- El resultado (`planLevel`, ganancias, `Done(leveled, failed)`) no cambia respecto al secuencial.
- `cancel()` sigue deteniendo la medición sin aplicar nada; las tareas de medición en curso se cancelan.
- Un fallo de una canción (excepción o `null`) cuenta como `failed` y no detiene a las demás.

## Review Focus

- Cancelar a mitad: ninguna medición queda corriendo ni se aplica un plan parcial.
- Una canción que lanza excepción mientras otras miden: las demás terminan y se cuenta 1 fallo.
- Lista vacía y lista de 1 canción: no se cuelga.
- El progreso `Running(done, total)` nunca decrece ni supera `total`.

---

### Task 1: Medir en paralelo

**Files:**
- Modify: `app/src/main/java/com/sebas/musicplayer/playback/gain/LibraryLeveler.kt:102-135`
- Test: `app/src/test/java/com/sebas/musicplayer/playback/gain/LibraryLevelerTest.kt`

**Interfaces:**
- Produces: `LibraryLeveler.PARALLELISM = 4` (en un `companion object`, `const val`). La firma pública del constructor y de `start/cancel/remove` no cambia.

- [ ] **Step 1: Write the failing tests** en `LibraryLevelerTest` (mismo estilo de las pruebas existentes):
  - `measures_up_to_four_at_once`: `measure` que incrementa un contador de activos, guarda el máximo visto, espera (`delay`) y decrementa; con 10 canciones el máximo es exactamente 4.
  - `one_failure_does_not_stop_the_others`: la canción 3 lanza excepción → `Done(leveled = n-1, failed = 1)`.
  - `progress_never_exceeds_total_and_ends_at_total`: recoger los `Running` emitidos; `done` no decrece y el último es `total`.
  - `cancel_stops_pending_measurements`: cancelar tras empezar; ninguna medición nueva arranca después y el estado es `Idle`.
  Mantener pasando las pruebas existentes (`LibraryLevelerTest`, `LevelingLabelsTest`).
- [ ] **Step 2:** `./gradlew testZmDebugUnitTest --tests "*LibraryLevelerTest"` → los nuevos FALLAN (el máximo concurrente sería 1).
- [ ] **Step 3: Implement** en `run`: medir con `coroutineScope { list.map { async { semaphore.withPermit { ... } } }.awaitAll() }` usando `Semaphore(PARALLELISM)`; contador de progreso atómico (`AtomicInteger`) que publica `Running(n, total)`; cada tarea llama `currentCoroutineContext().ensureActive()` antes de medir; las excepciones que no son de cancelación se convierten en `null` (fallo) igual que hoy. Los resultados se juntan en un `ConcurrentHashMap` o se recogen del `awaitAll`. El resto de `run` (`planLevel`, bloque `synchronized`, `apply`, `publish`) queda igual.
- [ ] **Step 4:** `./gradlew testZmDebugUnitTest` → PASS (toda la suite).
- [ ] **Step 5: Commit** `feat: nivelar la biblioteca midiendo 4 canciones a la vez`
