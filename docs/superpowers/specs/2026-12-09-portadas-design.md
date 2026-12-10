# Portadas: widget nítido y "usar la de otra canción"

## Intención
Dos detalles que Sebas encontró al usar la 1.0.0.

## Cambios
1. **Widget grande borroso:** la funda se dibujaba a 300 px (y la carga podía bajar a 250). En el tamaño
   grande se dibuja a 600 px; chico y mediano siguen en 300.
2. **Portada de otra canción:** "Cambiar portada" pregunta "De la galería" / "De otra canción"
   (buscador con las canciones que tienen carátula). Sirve para una o varias canciones. Se copia la
   imagen del momento; no quedan enlazadas. Sin cambios en la base de datos.

## Fuera
Enlazar portadas, mejorar carátulas que ya son pequeñas en el archivo.

## Enfoques
- Copiar la imagen (elegido): reutiliza `SongCoverRepository.setCover`.
- Enlazar canciones: cambiarían juntas, pero pide esquema nuevo y no compensa.
