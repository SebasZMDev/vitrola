package com.sebas.musicplayer.data.library

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/** Portada elegida por el usuario para una canción. Aparte de las correcciones: restaurar o importar no la borran. */
@Entity(tableName = "song_covers")
data class SongCoverEntity(@PrimaryKey val songId: Long, val path: String)

@Dao
interface SongCoverDao {
    @Query("SELECT * FROM song_covers")
    suspend fun getAll(): List<SongCoverEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SongCoverEntity>)

    @Query("DELETE FROM song_covers WHERE songId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
