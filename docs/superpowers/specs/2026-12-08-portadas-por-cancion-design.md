# Portadas propias por canción

**Para qué:** Sebas descarga una imagen, la elige en Vitrola y luego puede borrarla de la galería.

## Qué hace
- En el ⋮ de una canción y en el menú de selección múltiple: **Cambiar portada** (galería).
- Si alguna de las elegidas ya tiene portada propia: **Quitar portada** (vuelve la original).
- La imagen se recorta a cuadrado, 600x600 JPEG (`CoverImage`, ya existe) y se guarda en la data de la app.
- La portada propia se ve donde hoy se ve la carátula: listas, reproductor, cola, notificación y widget.
  La canción que está sonando se actualiza sin tener que reiniciarla.

## Fuera de alcance
- Escribir la imagen dentro del archivo de audio.
- Ocultar la carátula original sin poner otra.
- Incluir portadas en el respaldo (JSON). Si se desinstala la app o se cambia de celular, se pierden.

## Enfoques
1. **Tabla propia `song_covers` (songId, ruta). Elegido.** Requiere migración de Room, pero
   "Restaurar originales" y la importación de respaldos no pueden borrar portadas por accidente.
2. Columna nueva en `song_overrides`: menos código, pero esas dos operaciones reemplazan la fila
   entera y se llevarían la portada.
3. Escribir en el archivo de audio: sobreviviría a reinstalar, pero modifica la música y pide permisos.

## Detalles
- Varias canciones elegidas juntas comparten un archivo; se borra cuando ninguna lo usa.
- Cada cambio crea un archivo con nombre nuevo, para que las cachés de imagen y color no muestren la anterior.
- Si la imagen no se puede leer, se avisa y no cambia nada.
- En álbumes, artistas y géneros rige la regla actual (la primera carátula que encuentre).
