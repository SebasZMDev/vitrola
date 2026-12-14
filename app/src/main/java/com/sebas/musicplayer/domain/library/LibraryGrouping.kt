package com.sebas.musicplayer.domain.library

import android.net.Uri
import com.sebas.musicplayer.domain.model.Song
import java.text.Normalizer

/**
 * Álbumes y artistas derivados de la lista de canciones (sin consultas extra a MediaStore).
 * CONTRATO compartido: no cambiar sin avisar al orquestador.
 */
data class Album(
    val id: Long,
    val title: String,
    /** Artista principal, o "Varios artistas" si el álbum mezcla varios. */
    val artist: String,
    val artworkUri: Uri?,
    val songs: List<Song>,
) {
    val durationMs: Long get() = songs.sumOf { it.durationMs }
}

data class Artist(
    val name: String,
    val songs: List<Song>,
    val albums: List<Album>,
)

const val VARIOUS_ARTISTS = "Varios artistas"
const val NO_GENRE = "Sin género"
const val NO_ALBUM = "Sin álbum"
const val NO_ARTIST = "Sin artista"

/** Nombres que MediaStore pone cuando no hay dato, más el vacío. */
private val placeholders = setOf("", "<unknown>", "álbum desconocido", "artista desconocido")
private fun String?.missing() = this == null || this.trim().lowercase() in placeholders

private fun albumName(song: Song) = if (song.album.missing()) NO_ALBUM else song.album.trim()
private fun artistName(song: Song) = if (song.artist.missing()) NO_ARTIST else song.artist.trim()

/** Pone primero el grupo "Sin ..." (si existe) y deja el resto en su orden. */
private fun <T> List<T>.pinFirst(isPinned: (T) -> Boolean): List<T> = sortedBy { if (isPinned(it)) 0 else 1 }

/** Clave de agrupación: sin espacios sobrantes ni mayúsculas ("Fallout " y "fallout" son el mismo). */
private fun groupKey(name: String) = name.trim().lowercase()

/** Id estable a partir del nombre (positivo para álbumes, negativo para géneros, así no chocan en la ruta). */
private fun stableId(key: String): Long = key.hashCode().toLong() and 0x7fffffffL

/**
 * Álbumes ordenados por título; canciones en el orden de entrada.
 * Se agrupa por NOMBRE y no por el id de MediaStore: las descargas traen un id distinto por archivo,
 * así que con el id cada canción quedaba como un álbum de una sola canción.
 */
fun groupAlbums(songs: List<Song>): List<Album> =
    songs.groupBy { groupKey(albumName(it)) }
        .map { (key, albumSongs) ->
            val artists = albumSongs.map { artistName(it) }.distinct()
            Album(
                id = stableId(key),
                title = albumName(albumSongs.first()),
                artist = artists.singleOrNull() ?: VARIOUS_ARTISTS,
                artworkUri = albumSongs.firstNotNullOfOrNull { it.artworkUri },
                songs = albumSongs,
            )
        }
        .sortedBy { it.title.lowercase() }
        .pinFirst { it.title == NO_ALBUM }

/** Géneros del más grande al más chico, con "Sin género" primero si hay canciones sin él. Se muestran como un [Album]. */
fun groupGenres(songs: List<Song>): List<Album> =
    songs.groupBy { if (it.genre.missing()) NO_GENRE.lowercase() else groupKey(it.genre!!) }
        .map { (key, genreSongs) ->
            val artists = genreSongs.map { artistName(it) }.distinct()
            Album(
                id = -(stableId(key) + 1),
                title = if (key == NO_GENRE.lowercase()) NO_GENRE else genreSongs.first().genre!!.trim(),
                artist = artists.singleOrNull() ?: "${artists.size} artistas",
                artworkUri = genreSongs.firstNotNullOfOrNull { it.artworkUri },
                songs = genreSongs,
            )
        }
        .sortedByDescending { it.songs.size }
        .pinFirst { it.title == NO_GENRE }

/** Artistas ordenados por nombre, con sus canciones y los álbumes donde aparecen. */
fun groupArtists(songs: List<Song>): List<Artist> =
    songs.groupBy { artistName(it) }
        .map { (name, artistSongs) -> Artist(name = name, songs = artistSongs, albums = groupAlbums(artistSongs)) }
        .sortedBy { it.name.lowercase() }
        .pinFirst { it.name == NO_ARTIST }

/** Para búsquedas: minúsculas y sin tildes ("Canción" -> "cancion"). */
fun String.normalizedForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
