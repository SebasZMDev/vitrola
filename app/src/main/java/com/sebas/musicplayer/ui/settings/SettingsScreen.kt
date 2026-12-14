package com.sebas.musicplayer.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.sebas.musicplayer.ui.components.ZmSignature
import com.sebas.musicplayer.data.settings.LabelSize
import com.sebas.musicplayer.data.settings.PlayerBackground
import com.sebas.musicplayer.data.settings.PlayerLook
import com.sebas.musicplayer.data.settings.PlayerStyle
import com.sebas.musicplayer.data.settings.VinylColor
import com.sebas.musicplayer.ui.nowplaying.PlayerScene
import com.sebas.musicplayer.ui.nowplaying.isScene
import com.sebas.musicplayer.ui.components.SongArtwork
import com.sebas.musicplayer.ui.nowplaying.DiscView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import com.sebas.musicplayer.playback.gain.LevelingState
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sebas.musicplayer.data.library.MusicFolder
import com.sebas.musicplayer.data.settings.SettingsState
import com.sebas.musicplayer.data.settings.ThemeMode

private val durationOptions = listOf(
    0 to "Sin mínimo",
    15 to "15 s",
    30 to "30 s",
    60 to "1 min",
    120 to "2 min",
)

@Composable
fun SettingsRoute(onBack: () -> Unit, onOpenDuplicates: () -> Unit = {}) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val leveling by viewModel.leveling.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val toast: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportBackup(uri, toast)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importBackup(uri, toast)
    }
    val lyricsFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setLyricsFolder(uri)
    }
    SettingsScreen(
        state = state,
        folders = folders,
        versionName = viewModel.versionName,
        onPickLyricsFolder = { lyricsFolderLauncher.launch(null) },
        onClearLyricsFolder = { viewModel.setLyricsFolder(null) },
        onOpenDuplicates = onOpenDuplicates,
        onExportBackup = {
            val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            exportLauncher.launch("vitrola-respaldo-$day.json")
        },
        onImportBackup = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
        onBack = onBack,
        onThemeMode = viewModel::setThemeMode,
        onOpenPlayerOnTap = viewModel::setOpenPlayerOnTap,
        onPlayerStyle = viewModel::setPlayerStyle,
        onPlayerBackground = viewModel::setPlayerBackground,
        onLook = viewModel::updateLook,
        onExcludeWhatsApp = viewModel::setExcludeWhatsApp,
        onMinDuration = viewModel::setMinDurationSec,
        onFolderExcluded = viewModel::setFolderExcluded,
        leveling = leveling,
        onStartLeveling = viewModel::startLeveling,
        onCancelLeveling = viewModel::cancelLeveling,
        onRemoveLeveling = viewModel::removeLeveling,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    state: SettingsState,
    folders: List<MusicFolder>?,
    versionName: String,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onOpenPlayerOnTap: (Boolean) -> Unit,
    onPlayerStyle: (PlayerStyle) -> Unit,
    onPlayerBackground: (PlayerBackground) -> Unit,
    onLook: ((PlayerLook) -> PlayerLook) -> Unit,
    onExcludeWhatsApp: (Boolean) -> Unit,
    onMinDuration: (Int) -> Unit,
    onFolderExcluded: (String, Boolean) -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
    onPickLyricsFolder: () -> Unit = {},
    onClearLyricsFolder: () -> Unit = {},
    leveling: LevelingState = LevelingState.Idle,
    onStartLeveling: () -> Unit = {},
    onCancelLeveling: () -> Unit = {},
    onRemoveLeveling: () -> Unit = {},
) {
    var foldersOpen by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configuración") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item { SectionTitle("Apariencia", Icons.Filled.Palette, first = true) }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text("Tema", style = MaterialTheme.typography.bodyLarge)
                    ChipRow {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.themeMode == mode,
                                onClick = { onThemeMode(mode) },
                                label = {
                                    Text(
                                        when (mode) {
                                            ThemeMode.SYSTEM -> "Del sistema"
                                            ThemeMode.LIGHT -> "Claro"
                                            ThemeMode.DARK -> "Oscuro"
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }

            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text("Estilo del reproductor", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Cómo se ve la carátula mientras suena la música.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PlayerStyle.entries.forEach { style ->
                            PlayerStyleCard(style, selected = state.playerStyle == style, onClick = { onPlayerStyle(style) })
                        }
                    }
                }
            }
            if (state.playerStyle == PlayerStyle.VINYL || state.playerStyle == PlayerStyle.TURNTABLE) {
                item { VinylOptions(state.playerStyle, state.look, onLook) }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Fondo del reproductor", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "El negro puro solo se aplica con el tema oscuro (ahorra batería en pantallas OLED).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ChipRow {
                        PlayerBackground.entries.forEach { bg ->
                            FilterChip(
                                selected = state.playerBackground == bg,
                                onClick = { onPlayerBackground(bg) },
                                label = {
                                    Text(
                                        when (bg) {
                                            PlayerBackground.GLOW -> "Color de la carátula"
                                            PlayerBackground.BLUR -> "Carátula borrosa"
                                            PlayerBackground.OLED -> "Negro puro"
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
            item { SectionTitle("Reproducción", Icons.Filled.PlayCircleOutline) }
            item {
                SwitchRow(
                    title = "Abrir el reproductor al tocar una canción",
                    subtitle = "Si lo apagas, la canción suena y el reproductor sigue abajo en miniatura.",
                    checked = state.openPlayerOnTap,
                    onChange = onOpenPlayerOnTap,
                )
            }

            item { SectionTitle("Volumen", Icons.AutoMirrored.Filled.VolumeUp) }
            item {
                LevelingBlock(
                    leveling = leveling,
                    leveled = state.levelTargetDb != null,
                    onStart = onStartLeveling,
                    onCancel = onCancelLeveling,
                    onRemove = onRemoveLeveling,
                )
            }

            item { SectionTitle("Biblioteca", Icons.Filled.LibraryMusic) }
            item {
                SwitchRow(
                    title = "Excluir audios de WhatsApp",
                    subtitle = "Notas de voz y audios recibidos.",
                    checked = state.excludeWhatsApp,
                    onChange = onExcludeWhatsApp,
                )
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Duración mínima", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Los audios más cortos no aparecen (tonos, alertas).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ChipRow {
                        durationOptions.forEach { (seconds, label) ->
                            FilterChip(
                                selected = state.minDurationSec == seconds,
                                onClick = { onMinDuration(seconds) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            item {
                FoldersHeader(count = folders?.size, expanded = foldersOpen, onToggle = { foldersOpen = !foldersOpen })
            }
            if (foldersOpen) when {
                folders == null -> item {
                    Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator()
                    }
                }
                folders.isEmpty() -> item {
                    Text(
                        "No se encontraron carpetas con música.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
                else -> items(folders, key = { it.path }) { folder ->
                    FolderRow(folder, state, onFolderExcluded)
                }
            }

            item { SubTitle("Letras") }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Elige la carpeta donde están tus archivos .lrc. Busco uno con el mismo nombre que la canción " +
                            "(o «Artista - Título.lrc») y la letra se sigue en el reproductor al ritmo de la música.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val chosen = state.lyricsTreeUri?.let { android.net.Uri.parse(it).lastPathSegment?.substringAfterLast(':') }
                    if (chosen != null) {
                        Text("Carpeta: $chosen", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onPickLyricsFolder, modifier = Modifier.weight(1f)) {
                            Text(if (chosen == null) "Elegir carpeta" else "Cambiar")
                        }
                        if (chosen != null) {
                            OutlinedButton(onClick = onClearLyricsFolder, modifier = Modifier.weight(1f)) { Text("Quitar") }
                        }
                    }
                }
            }

            item { SubTitle("Limpieza") }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Encuentra canciones repetidas (mismo título y artista, duración casi igual) y elimina las sobrantes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onOpenDuplicates, modifier = Modifier.fillMaxWidth()) { Text("Buscar duplicadas") }
                }
            }

            item { SectionTitle("Respaldo", Icons.Filled.CloudUpload) }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Guarda tus playlists, favoritas, historial y metadatos editados en un archivo, " +
                            "y recupéralos si cambias de teléfono o reinstalas. Importar solo suma, no borra nada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) { Text("Exportar") }
                        OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) { Text("Importar") }
                    }
                }
            }

            item { CloudBackupSection() }

            item { SectionTitle("Acerca de", Icons.Filled.Info) }
            item {
                Text(
                    "Versión $versionName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            item { ZmSignature(Modifier.padding(top = 24.dp, bottom = 32.dp)) }
        }
    }
}

@Composable
private fun FolderRow(folder: MusicFolder, state: SettingsState, onFolderExcluded: (String, Boolean) -> Unit) {
    val ownExcluded = folder.path in state.excludedFolders
    val excluded = state.isFolderExcluded(folder.path)
    // Excluida por una carpeta superior: su interruptor no se puede cambiar desde aquí.
    val byParent = excluded && !ownExcluded
    val name = folder.path.trimEnd('/').substringAfterLast('/').ifEmpty { folder.path }
    val count = if (folder.songCount == 1) "1 canción" else "${folder.songCount} canciones"
    SwitchRow(
        title = name,
        subtitle = if (byParent) "Oculta por una carpeta superior" else "${folder.path} · $count",
        checked = !excluded,
        enabled = !byParent,
        onChange = { included -> onFolderExcluded(folder.path, !included) },
    )
}

/** Vista previa de un estilo de reproductor; el elegido lleva un borde del color de acento. */
@Composable
private fun PlayerStyleCard(style: PlayerStyle, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    Column(
        modifier = Modifier
            .width(108.dp)
            .clip(shape)
            .border(2.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            style == PlayerStyle.COVER -> SongArtwork(artworkUri = null, modifier = Modifier.size(84.dp), cornerRadius = 12.dp)
            style.isScene() -> PlayerScene(
                style = style,
                artworkUri = null,
                isPlaying = false,
                progress = 0.35f,
                look = PlayerLook(),
                modifier = Modifier.size(width = 92.dp, height = 84.dp),
            )
            else -> DiscView(style = style, artworkUri = null, rotation = { 0f }, modifier = Modifier.size(84.dp))
        }
        Text(
            when (style) {
                PlayerStyle.COVER -> "Carátula"
                PlayerStyle.VINYL -> "Vinilo clásico"
                PlayerStyle.CD -> "CD"
                PlayerStyle.TURNTABLE -> "Tocadiscos"
                PlayerStyle.CASSETTE -> "Cassette"
                PlayerStyle.RADIO -> "Radio"
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** Opciones del vinilo: aparecen solo con el estilo que las usa. */
@Composable
private fun VinylOptions(style: PlayerStyle, look: PlayerLook, onLook: ((PlayerLook) -> PlayerLook) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Color del vinilo", style = MaterialTheme.typography.bodyLarge)
        ChipRow {
            VinylColor.entries.forEach { c ->
                FilterChip(
                    selected = look.vinylColor == c,
                    onClick = { onLook { it.copy(vinylColor = c) } },
                    label = {
                        Text(
                            when (c) {
                                VinylColor.BLACK -> "Negro"
                                VinylColor.RED -> "Rojo"
                                VinylColor.BLUE -> "Azul"
                                VinylColor.COVER -> "De la carátula"
                            },
                        )
                    },
                )
            }
        }
        Text("Etiqueta", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
        ChipRow {
            LabelSize.entries.forEach { size ->
                FilterChip(
                    selected = look.labelSize == size,
                    onClick = { onLook { it.copy(labelSize = size) } },
                    label = { Text(when (size) { LabelSize.SMALL -> "Pequeña"; LabelSize.MEDIUM -> "Media"; LabelSize.LARGE -> "Grande" }) },
                )
            }
        }
        Text("Velocidad", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
        ChipRow {
            FilterChip(selected = !look.fast45, onClick = { onLook { it.copy(fast45 = false) } }, label = { Text("33 rpm") })
            FilterChip(selected = look.fast45, onClick = { onLook { it.copy(fast45 = true) } }, label = { Text("45 rpm") })
        }
    }
    SwitchRow("Surcos", "Los anillos finos del disco.", look.grooves, { v -> onLook { it.copy(grooves = v) } })
    SwitchRow("Reflejo de luz", "El brillo fijo que hace notar el giro.", look.sheen, { v -> onLook { it.copy(sheen = v) } })
    if (style == PlayerStyle.VINYL) {
        SwitchRow("Funda con la carátula", "El disco asoma por un lado de su funda.", look.sleeve, { v -> onLook { it.copy(sleeve = v) } })
    }
}

/** Título de un bloque: separador arriba (menos el primero), ícono y nombre en el color de acento. */
@Composable
internal fun SectionTitle(text: String, icon: ImageVector? = null, first: Boolean = false) {
    Column {
        if (!first) HorizontalDivider(Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Subtítulo dentro de un bloque (por ejemplo "Letras" dentro de Biblioteca). */
@Composable
private fun SubTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp),
    )
}

/** Cabecera plegable de las carpetas: la lista larga solo se ve si se abre. */
@Composable
private fun FoldersHeader(count: Int?, expanded: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (count == null) "Carpetas" else "Carpetas ($count)",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Cerrar carpetas" else "Abrir carpetas",
            )
        }
        Text(
            "Apaga una carpeta para ocultar su música. También se ocultan sus subcarpetas.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

internal fun leveledLabel(count: Int) = if (count == 1) "1 canción nivelada" else "$count canciones niveladas"

internal fun unmeasuredLabel(count: Int) = if (count == 1) "1 no se pudo medir" else "$count no se pudieron medir"

/** "Nivelar toda la biblioteca": botón, progreso y resultado. */
@Composable
private fun LevelingBlock(
    leveling: LevelingState,
    leveled: Boolean,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Ajusta cada canción a un volumen parecido. No modifica los archivos. Puede tardar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (leveling is LevelingState.Running) {
            if (leveling.total == 0) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(
                    progress = { leveling.done.toFloat() / leveling.total },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("${leveling.done} de ${leveling.total}", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(onClick = onCancel) { Text("Cancelar") }
        } else {
            OutlinedButton(onClick = onStart) { Text("Nivelar toda la biblioteca") }
        }
        when (leveling) {
            is LevelingState.Done -> {
                Text(leveledLabel(leveling.leveled), style = MaterialTheme.typography.bodyMedium)
                if (leveling.failed > 0) {
                    Text(unmeasuredLabel(leveling.failed), style = MaterialTheme.typography.bodyMedium)
                }
            }
            LevelingState.Failed -> Text(
                "No se pudo nivelar",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            else -> Unit
        }
        if (leveled && leveling !is LevelingState.Running) {
            TextButton(onClick = onRemove) { Text("Quitar nivelado") }
        }
    }
}
