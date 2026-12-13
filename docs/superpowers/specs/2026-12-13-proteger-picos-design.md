# Proteger de picos (por canción) — diseño corto

## Para qué
Sebas escucha música experimental (Leyland Kirby) en el bus con el volumen medio o alto. Algunas canciones tienen picos muy fuertes y no quiere dañarse el oído. El volumen propio por canción ya existe, pero baja todo parejo y deja las partes suaves inaudibles.

## Objetivos
- Que los picos de una canción concreta no pasen de un techo, sin tocar las partes suaves.
- Se analiza una vez y se guarda, como el nivelador. Al reproducir solo se aplica.
- No modifica el archivo de música.

## No objetivos
- No es para toda la biblioteca (no hay botón de "proteger todo").
- No es un compresor ni un limitador en tiempo real.
- No recodifica ni reescribe archivos.

## Enfoques considerados
1. **Curva de ganancia precalculada por canción** (elegido). Se analiza offline con el decodificador que ya usa `LoudnessAnalyzer`; se guarda una ganancia por trozo de ~100 ms; al reproducir se aplica según la posición. Sin retraso, sin tocar el archivo.
2. Limitador en tiempo real con anticipación. Más simple de guardar (nada), pero añade retraso y se recalcula siempre. Descartado: Sebas pidió algo "como el nivelador".
3. Recodificar el archivo. Destructivo, con pérdida de calidad y permisos de escritura. Descartado.

Decisión de Sebas: "decide tú". Elegí el 1.

## Diseño (mis decisiones, a corregir)
- **Activación:** botón "Proteger de picos" en `SongVolumeSheet`, por canción, con opción de quitarlo. Muestra progreso mientras analiza.
- **Techo:** fijo, −12 dBFS de pico, para esta primera versión. Un control ajustable queda para después si hace falta.
- **Análisis:** reutiliza la decodificación de `LoudnessAnalyzer`. Por cada trozo calcula el pico y la bajada necesaria para quedar bajo el techo. Suaviza la curva (ataque rápido, soltado ~150 ms) para que no suene a cortes.
- **Guardado:** la curva se guarda por id de canción (Room, en `MusicDatabase`, o un archivo binario pequeño si la base no conviene). Lo decide quien construya.
- **Reproducción:** un `AudioProcessor` nuevo, después de `GainAudioProcessor`, que lee la curva según la posición actual (se debe comportar bien al saltar en la canción). Sin curva, no hace nada.
- **Con el volumen propio:** la curva se calcula sobre el archivo original y se aplica después de la ganancia propia; el techo se compara con el nivel ya ajustado, así que si Sebas cambia el volumen propio no hay que re-analizar.
- **Tamaño:** pequeño-mediano; rama nueva desde `main` o `feat/pendientes`, con pruebas unitarias para el cálculo de la curva (como `GainMathTest`).

## Queda para quien construya
Formato exacto de almacenamiento, cómo se sincroniza la posición con el procesador, y probarlo con una canción real de Leyland Kirby en el emulador (avisar turno).
