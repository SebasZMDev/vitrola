package com.sebas.musicplayer.widget

import com.sebas.musicplayer.domain.model.Playlist
import com.sebas.musicplayer.domain.model.Song

/** Una opción del selector del widget. */
data class PickerEntry(val kind: Kind, val name: String, val songs: List<Song>, val coverPath: String? = null) {
    enum class Kind { FAVORITES, PLAYLIST, SHUFFLE_ALL }
}

/** Favoritas, playlists y "Todo en aleatorio". Los ids que ya no existen se saltan; las listas vacías no salen. */
fun pickerEntries(all: List<Song>, favoriteIds: List<Long>, playlists: List<Pair<Playlist, List<Long>>>): List<PickerEntry> {
    val byId = all.associateBy { it.id }
    fun resolve(ids: List<Long>) = ids.mapNotNull { byId[it] }
    return buildList {
        add(PickerEntry(PickerEntry.Kind.FAVORITES, "Favoritas", resolve(favoriteIds)))
        playlists.forEach { (p, ids) -> add(PickerEntry(PickerEntry.Kind.PLAYLIST, p.name, resolve(ids), p.coverPath)) }
        add(PickerEntry(PickerEntry.Kind.SHUFFLE_ALL, "Todo en aleatorio", all))
    }.filter { it.songs.isNotEmpty() }
}
