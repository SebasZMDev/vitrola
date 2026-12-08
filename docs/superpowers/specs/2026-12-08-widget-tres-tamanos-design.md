# Widget en tres tamaños y selector de playlist

**Para qué:** hoy un solo diseño se estira: en el mínimo sale aplastado y en el máximo, vacío.
Además, elegir qué escuchar sin entrar a la app.

## Tres diseños según el tamaño
- **Chico (franja):** portada, título, artista, anterior / play / siguiente y ♫.
- **Mediano (4x2):** portada, título, artista, favorita, barra de tiempo, controles y ♫.
- **Grande:** cabecera con la pista, portada protagonista con un vinilo asomando, título, artista,
  barra, favorita, controles, ♫ y "Sigue · …". Colores sacados de la carátula.
- Solo se muestra uno. En Android 12+ elige el sistema; en versiones anteriores, según el tamaño que informa el widget.
- El widget se podrá reducir hasta la franja (una fila).

## Selector (♫)
- Ventana flotante sobre la pantalla de inicio; no abre la app completa. Tocar fuera la cierra.
- Muestra, en orden: Favoritas, tus playlists (con portada y cantidad) y "Todo en aleatorio".
- Al elegir una playlist o Favoritas suena desde el principio, en orden. "Todo en aleatorio" activa el aleatorio.
- Las listas vacías no aparecen. Sin permiso de audio, tocar ♫ abre la app.

## Fuera de alcance
- Lista dentro del widget, buscar canciones desde la ventana, elegir estilo de widget.
- El retraso del volumen al cambiar de canción (se trata aparte).

## Enfoques del selector
1. **Ventana flotante. Elegido:** sirve en los tres tamaños y no añade peso al widget.
2. Lista dentro del widget: un toque menos, pero solo cabe en el grande y cuesta mantenerla al día.

## Cuidado
- La actualización del progreso sigue siendo parcial (sin reenviar la portada), para no gastar batería.
