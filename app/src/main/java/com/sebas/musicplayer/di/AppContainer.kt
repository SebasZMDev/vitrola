package com.sebas.musicplayer.di

import android.content.Context
import android.net.Uri
import com.sebas.musicplayer.data.library.SongCoverRepository
import com.sebas.musicplayer.data.playlist.CoverImage
import java.io.File
import com.sebas.musicplayer.data.backup.BackupManager
import com.sebas.musicplayer.data.library.CachingSongRepository
import com.sebas.musicplayer.data.library.FolderRepository
import com.sebas.musicplayer.data.library.MediaStoreFolderRepository
import com.sebas.musicplayer.data.library.MediaStoreSongRepository
import com.sebas.musicplayer.data.library.OverridingSongRepository
import com.sebas.musicplayer.data.playlist.db.MusicDatabase
import com.sebas.musicplayer.data.library.SongRepository
import com.sebas.musicplayer.data.playlist.PlaylistRepository
import com.sebas.musicplayer.data.playlist.RoomPlaylistRepository
import com.sebas.musicplayer.data.settings.AppSettings
import com.sebas.musicplayer.playback.MediaControllerPlayerController
import com.sebas.musicplayer.playback.PlayerController
import com.sebas.musicplayer.playback.effects.AudioEffects
import com.sebas.musicplayer.playback.effects.EqualizerAudioEffects
import com.sebas.musicplayer.playback.sleep.SleepTimer
import com.sebas.musicplayer.playback.sleep.SleepTimerController
import com.sebas.musicplayer.data.stats.SongStatsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val PLAY_COUNT_AFTER_MS = 20_000L

/**
 * Inyección de dependencias manual. Único lugar donde se eligen las implementaciones.
 * Si el proyecto crece, se reemplaza por Hilt sin tocar la UI.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val tracking = java.util.concurrent.atomic.AtomicBoolean()

    val settings: AppSettings by lazy { AppSettings(appContext) }

    /** Para tareas que deben terminar aunque se salga de la pantalla. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Repositorio completo: MediaStore + caché + metadatos corregidos por el usuario. */
    private val overridingRepository: OverridingSongRepository by lazy {
        val resolver = appContext.contentResolver
        OverridingSongRepository(
            delegate = CachingSongRepository(
                delegate = MediaStoreSongRepository(resolver, settings),
                contentResolver = resolver,
                settingsVersion = { settings.current.libraryVersion },
            ),
            dao = MusicDatabase.get(appContext).songOverrideDao(),
            covers = { songCovers.paths().mapValues { Uri.fromFile(File(it.value)) } },
        )
    }

    /** Portadas elegidas por el usuario, copiadas a la data de la app. */
    val songCovers: SongCoverRepository by lazy {
        SongCoverRepository(MusicDatabase.get(appContext).songCoverDao(), File(appContext.filesDir, "song_covers")) { source, target ->
            CoverImage.saveSquareJpeg(appContext.contentResolver, source, target)
        }
    }

    val songRepository: SongRepository get() = overridingRepository

    /** Edición de metadatos (artista, álbum, título) sin tocar los archivos. */
    val songEditor: OverridingSongRepository get() = overridingRepository

    /** Avisa que se cambiaron metadatos; las listas abiertas se recargan. */
    val songEdits = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    /** Exportar e importar playlists, favoritas, historial y metadatos editados. */
    val backupManager: BackupManager by lazy {
        val db = MusicDatabase.get(appContext)
        BackupManager(overridingRepository, db.songOverrideDao(), db.songStatsDao(), playlistRepository, songGains)
    }

    /** Letras .lrc desde la carpeta elegida en Configuración. */
    val lyricsRepository: com.sebas.musicplayer.data.lyrics.LyricsRepository by lazy {
        com.sebas.musicplayer.data.lyrics.LyricsRepository(appContext, settings)
    }

    /** Favoritas e historial de reproducción. */
    val statsRepository: SongStatsRepository by lazy {
        SongStatsRepository(MusicDatabase.get(appContext).songStatsDao())
    }

    /**
     * Cuenta una reproducción cuando una canción lleva 20 s como actual (saltarla antes no cuenta).
     * La llaman la pantalla y el servicio de reproducción, no el arranque del proceso: así una tarea
     * en segundo plano no despierta el reproductor. Solo la primera llamada hace algo.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun startPlayTracking() {
        if (!tracking.compareAndSet(false, true)) return
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            playerController.state
                // En pausa no cuenta: el reloj de 20 s vuelve a empezar al reanudar.
                .map { state -> state.currentSong?.id?.takeIf { state.isPlaying } }
                .distinctUntilChanged()
                .collectLatest { id ->
                    if (id != null) {
                        delay(PLAY_COUNT_AFTER_MS)
                        statsRepository.recordPlay(id)
                    }
                }
        }
    }

    /** Ids de canciones eliminadas del teléfono; las listas abiertas las quitan al instante. */
    val songDeletions = MutableSharedFlow<Set<Long>>(extraBufferCapacity = 8)

    init {
        // Una canción eliminada no debe dejar su portada ocupando espacio.
        appScope.launch { songDeletions.collect { songCovers.removeCovers(it.toList()) } }
    }

    val folderRepository: FolderRepository by lazy { MediaStoreFolderRepository(appContext.contentResolver) }

    val playerController: PlayerController by lazy {
        MediaControllerPlayerController(appContext)
    }

    /** Volumen propio de cada canción (subir o bajar una que suena distinta a las demás). */
    val songGains: com.sebas.musicplayer.playback.gain.SongGainRepository by lazy {
        com.sebas.musicplayer.playback.gain.SongGainRepository(
            MusicDatabase.get(appContext).songGainDao(),
            measure = com.sebas.musicplayer.playback.gain.LoudnessAnalyzer(appContext)::measure,
            targetDb = { settings.current.levelTargetDb ?: com.sebas.musicplayer.playback.gain.GainMath.TARGET_DB },
        )
    }

    /** Picos por trozo de cada canción (los usa el reproductor para bajar los picos). */
    val peakStore: com.sebas.musicplayer.playback.gain.PeakCurveStore by lazy {
        com.sebas.musicplayer.playback.gain.PeakCurveStore(File(appContext.filesDir, "peaks"))
    }

    /** Estado de "proteger de picos": una sola instancia, para que un análisis en curso sobreviva a la pantalla. */
    val peakProtection: com.sebas.musicplayer.ui.nowplaying.SongPeakProtection by lazy {
        com.sebas.musicplayer.ui.nowplaying.SongPeakProtection(peakStore, appScope)
    }

    /** "Nivelar toda la biblioteca". Una sola instancia: sigue aunque se salga de Configuración. */
    val libraryLeveler: com.sebas.musicplayer.playback.gain.LibraryLeveler by lazy {
        com.sebas.musicplayer.playback.gain.LibraryLeveler(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            songs = { songRepository.getSongs() },
            measure = { songGains.measureCached(it.id, it.uri) },
            manualIds = { songGains.getAll().filterNot { it.isAuto }.mapTo(HashSet()) { it.songId } },
            apply = { plan ->
                songGains.applyAuto(plan)
                settings.setLevelTarget(plan.targetDb)
            },
        )
    }

    val sleepTimer: SleepTimer by lazy { SleepTimerController() }

    val audioEffects: AudioEffects by lazy { EqualizerAudioEffects(appContext) }

    val playlistRepository: PlaylistRepository by lazy {
        RoomPlaylistRepository(appContext)
    }
}
