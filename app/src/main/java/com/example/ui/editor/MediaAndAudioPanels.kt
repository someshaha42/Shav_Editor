package com.example.ui.editor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AudioFxSettings
import com.example.data.model.ClipType
import com.example.data.model.ColorClipMode
import com.example.data.model.ColorClipSpec
import com.example.data.model.DiscoveredAsset
import com.example.data.model.EqualizerSettings
import com.example.data.model.ExportConfig
import com.example.data.model.ExportMode
import com.example.data.model.ExportPhase
import com.example.data.model.ExportProgressState
import com.example.data.model.LocalAudioTrack
import com.example.data.model.ResolutionOption
import com.example.data.model.TextAlignOption
import com.example.data.model.TextCaseMode
import com.example.data.model.TextOverlaySpec
import com.example.data.model.TimelineClip
import com.example.data.model.VideoProject
import com.example.service.AudioRecorderService
import com.example.ui.components.RulerTickSlider
import com.example.ui.components.ShavPillToggle
import com.example.ui.theme.LocalShavColors
import com.example.ui.theme.StudioSwatchPalette
import com.example.viewmodel.AudioSortOrder
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt

@Composable
fun TextEditorPanel(
    clip: TimelineClip,
    discoveredFonts: List<DiscoveredAsset>,
    importedFontPaths: List<String>,
    recentFonts: List<String>,
    onUpdateText: (TextOverlaySpec, String) -> Unit,
    onImportFontUri: (Uri) -> Unit,
    onRecordRecentFont: (String) -> Unit,
    onClose: () -> Unit
) {
    val spec = clip.textOverlay ?: TextOverlaySpec(text = clip.label)
    var subTab by remember { mutableStateOf("Style") }
    var fontTab by remember { mutableStateOf("ALL") }

    val fontLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportFontUri(uri)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = subTab == "Style", onClick = { subTab = "Style" }, label = { Text(stringResource(R.string.text_edit_title)) })
                    FilterChip(selected = subTab == "Font", onClick = { subTab = "Font" }, label = { Text(stringResource(R.string.text_font)) })
                    FilterChip(selected = subTab == "Color", onClick = { subTab = "Color" }, label = { Text(stringResource(R.string.text_color)) })
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.common_apply_cd))
                }
            }

            when (subTab) {
                "Style" -> {
                    OutlinedTextField(
                        value = spec.text,
                        onValueChange = { onUpdateText(spec.copy(text = it), it.ifBlank { "Text" }) },
                        placeholder = { Text(stringResource(R.string.text_placeholder)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onUpdateText(spec.copy(isItalic = !spec.isItalic), clip.label) }) {
                            Icon(Icons.Rounded.FormatItalic, contentDescription = null, tint = if (spec.isItalic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = { onUpdateText(spec.copy(isUnderline = !spec.isUnderline), clip.label) }) {
                            Icon(Icons.Rounded.FormatUnderlined, contentDescription = null, tint = if (spec.isUnderline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                        FilterChip(selected = spec.caseMode == TextCaseMode.UPPER, onClick = { onUpdateText(spec.copy(caseMode = TextCaseMode.UPPER), clip.label) }, label = { Text("AA") })
                        FilterChip(selected = spec.caseMode == TextCaseMode.TITLE, onClick = { onUpdateText(spec.copy(caseMode = TextCaseMode.TITLE), clip.label) }, label = { Text("Aa") })
                        FilterChip(selected = spec.caseMode == TextCaseMode.LOWER, onClick = { onUpdateText(spec.copy(caseMode = TextCaseMode.LOWER), clip.label) }, label = { Text("aa") })
                        IconButton(onClick = { onUpdateText(spec.copy(alignment = TextAlignOption.LEFT), clip.label) }) {
                            Icon(Icons.Rounded.FormatAlignLeft, contentDescription = null)
                        }
                        IconButton(onClick = { onUpdateText(spec.copy(alignment = TextAlignOption.CENTER), clip.label) }) {
                            Icon(Icons.Rounded.FormatAlignCenter, contentDescription = null)
                        }
                        IconButton(onClick = { onUpdateText(spec.copy(alignment = TextAlignOption.RIGHT), clip.label) }) {
                            Icon(Icons.Rounded.FormatAlignRight, contentDescription = null)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Size", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(60.dp))
                        Slider(
                            value = spec.fontSizeSp,
                            onValueChange = { onUpdateText(spec.copy(fontSizeSp = it), clip.label) },
                            valueRange = 14f..72f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${spec.fontSizeSp.roundToInt()}", modifier = Modifier.width(30.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Spacing", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(60.dp))
                        Slider(
                            value = spec.letterSpacing,
                            onValueChange = { onUpdateText(spec.copy(letterSpacing = it), clip.label) },
                            valueRange = -2f..12f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${spec.letterSpacing.roundToInt()}", modifier = Modifier.width(30.dp))
                    }
                }

                "Font" -> {
                    val allSystem = listOf("SansSerif" to null, "Serif" to null, "Monospace" to null) +
                        discoveredFonts.map { it.name to it.assetPath } +
                        importedFontPaths.map { File(it).nameWithoutExtension to it }

                    val displayed = when (fontTab) {
                        "RECENT" -> allSystem.filter { it.first in recentFonts }
                        "MY" -> importedFontPaths.map { File(it).nameWithoutExtension to it }
                        else -> allSystem
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).height(130.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            displayed.forEach { (name, path) ->
                                val selected = spec.fontName == name
                                Surface(
                                    onClick = {
                                        onRecordRecentFont(name)
                                        onUpdateText(spec.copy(fontName = name, fontAssetPath = path), clip.label)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(name, style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = fontTab == "RECENT",
                                onClick = { fontTab = if (fontTab == "RECENT") "ALL" else "RECENT" },
                                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.text_recent)) }
                            )
                            OutlinedButton(onClick = { fontLauncher.launch(arrayOf("*/*")) }) {
                                Text(stringResource(R.string.text_import_font))
                            }
                            FilterChip(
                                selected = fontTab == "MY",
                                onClick = { fontTab = if (fontTab == "MY") "ALL" else "MY" },
                                leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.text_my_fonts)) }
                            )
                        }
                    }
                }

                "Color" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioSwatchPalette.forEach { swatch ->
                            val argb = (swatch.value shr 32).toLong()
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        if (spec.colorArgb == argb) 2.5.dp else 1.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape
                                    )
                                    .clickable { onUpdateText(spec.copy(colorArgb = argb), clip.label) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ColorGeneratorPanel(
    onImportColor: (ColorClipSpec) -> Unit,
    onClose: () -> Unit
) {
    var mode by remember { mutableStateOf(ColorClipMode.SOLID) }
    var primaryArgb by remember { mutableStateOf(0xFFFF3B30L) }
    var secondaryArgb by remember { mutableStateOf(0xFF007AFFL) }
    var opacity by remember { mutableStateOf(0.72f) }
    var hue by remember { mutableStateOf(4f) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.color_title), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_cancel_cd))
                }
            }

            // Color Preview Box
            val hex = String.format("#%06X", (0xFFFFFF and primaryArgb.toInt()))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (mode == ColorClipMode.GRADIENT) {
                            Modifier.background(Brush.linearGradient(listOf(Color(primaryArgb), Color(secondaryArgb))))
                        } else {
                            Modifier.background(Color(primaryArgb))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                    Text(hex, color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioSwatchPalette.forEach { swatch ->
                    val argb = (swatch.value shr 32).toLong()
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                if (primaryArgb == argb) 2.5.dp else 1.dp,
                                MaterialTheme.colorScheme.onSurface,
                                CircleShape
                            )
                            .clickable { primaryArgb = argb }
                    )
                }
            }

            Slider(
                value = hue,
                onValueChange = { h ->
                    hue = h
                    val c = Color.hsv(h, 0.85f, 0.95f)
                    primaryArgb = (c.value shr 32).toLong()
                },
                valueRange = 0f..360f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ColorClipMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val opacityLabel = stringResource(R.string.opacity_title)
            RulerTickSlider(
                value = opacity * 100f,
                valueRange = 0f..100f,
                onValueChange = { opacity = (it / 100f).coerceIn(0f, 1f) },
                labelFormatter = { "$opacityLabel: ${it.roundToInt()}%" }
            )

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = { onImportColor(ColorClipSpec(mode, primaryArgb, secondaryArgb, opacity)) },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(stringResource(R.string.color_import))
            }
        }
    }
}

@Composable
fun MusicImportPanel(
    tracks: List<LocalAudioTrack>,
    projectVideoClips: List<TimelineClip>,
    onToggleFavorite: (String) -> Unit,
    onAddTrack: (LocalAudioTrack) -> Unit,
    onImportAudioFileUri: (Uri) -> Unit,
    onExtractFromVideos: (List<TimelineClip>) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var favoriteOnly by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(AudioSortOrder.NEWEST) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showExtractView by remember { mutableStateOf(false) }
    var selectedVideoIds by remember { mutableStateOf(emptySet<String>()) }
    var previewingId by remember { mutableStateOf<String?>(null) }

    val mediaPlayer = remember { MediaPlayer() }
    DisposableEffect(Unit) {
        onDispose { runCatching { mediaPlayer.release() } }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportAudioFileUri(uri)
    }

    val filtered = remember(tracks, search, favoriteOnly, sortOrder) {
        val base = tracks.filter { t ->
            (!favoriteOnly || t.isFavorite) &&
                (search.isBlank() || t.title.contains(search, ignoreCase = true) || t.artist.contains(search, ignoreCase = true))
        }
        when (sortOrder) {
            AudioSortOrder.NEWEST -> base.sortedByDescending { it.dateAddedSec }
            AudioSortOrder.OLDEST -> base.sortedBy { it.dateAddedSec }
            AudioSortOrder.NAME -> base.sortedBy { it.title.lowercase() }
            AudioSortOrder.DURATION -> base.sortedByDescending { it.durationMs }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp).height(340.dp)) {
            if (!showExtractView) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(stringResource(R.string.music_search_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(onClick = { showExtractView = true }) {
                        Text(stringResource(R.string.music_extract))
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_cancel_cd))
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = favoriteOnly,
                        onClick = { favoriteOnly = !favoriteOnly },
                        leadingIcon = {
                            Icon(
                                if (favoriteOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.music_favorite)) }
                    )
                    Box {
                        FilterChip(
                            selected = false,
                            onClick = { showSortMenu = true },
                            label = {
                                Text(
                                    when (sortOrder) {
                                        AudioSortOrder.NEWEST -> stringResource(R.string.music_sort_newest)
                                        AudioSortOrder.OLDEST -> stringResource(R.string.music_sort_oldest)
                                        AudioSortOrder.NAME -> stringResource(R.string.music_sort_name)
                                        AudioSortOrder.DURATION -> stringResource(R.string.music_sort_duration)
                                    }
                                )
                            }
                        )
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            AudioSortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.name) },
                                    onClick = {
                                        sortOrder = order
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedButton(onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) }) {
                        Text(stringResource(R.string.music_from_file))
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.music_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.id }) { track ->
                            val isExpanded = previewingId == track.id
                            Surface(
                                onClick = {
                                    if (isExpanded) {
                                        runCatching { mediaPlayer.pause() }
                                        previewingId = null
                                    } else {
                                        previewingId = track.id
                                        runCatching {
                                            mediaPlayer.reset()
                                            mediaPlayer.setDataSource(context, Uri.parse(track.uri))
                                            mediaPlayer.prepare()
                                            mediaPlayer.start()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Audiotrack, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                                            Text("${track.artist} • ${track.durationMs / 1000}s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { onToggleFavorite(track.id) }) {
                                            Icon(
                                                if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = stringResource(R.string.music_favorite)
                                            )
                                        }
                                    }
                                    AnimatedVisibility(visible = isExpanded) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            Button(onClick = {
                                                runCatching { mediaPlayer.stop() }
                                                onAddTrack(track)
                                            }) {
                                                Text(stringResource(R.string.music_add_to_timeline))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showExtractView = false }) {
                        Text(stringResource(R.string.common_cancel_cd))
                    }
                    Text(stringResource(R.string.music_extract_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.width(48.dp))
                }
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(projectVideoClips, key = { it.id }) { clip ->
                        val selected = clip.id in selectedVideoIds
                        Surface(
                            onClick = {
                                selectedVideoIds = if (selected) selectedVideoIds - clip.id else selectedVideoIds + clip.id
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(clip.label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            }
                        }
                    }
                }
                Button(
                    enabled = selectedVideoIds.isNotEmpty(),
                    onClick = {
                        onExtractFromVideos(projectVideoClips.filter { it.id in selectedVideoIds })
                        showExtractView = false
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.music_extract_button, selectedVideoIds.size))
                }
            }
        }
    }
}

@Composable
fun RecordVoicePanel(
    recorderService: AudioRecorderService,
    onApplyRecording: (File) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPermission = granted
    }

    var useCountdown by remember { mutableStateOf(true) }
    var countdownSec by remember { mutableStateOf(0) }
    var isRecording by remember { mutableStateOf(false) }
    var recordedFile by remember { mutableStateOf<File?>(null) }
    var isReviewPlaying by remember { mutableStateOf(false) }
    var elapsedTenths by remember { mutableStateOf(0) }
    var amplitudes by remember { mutableStateOf<List<Float>>(emptyList()) }

    DisposableEffect(Unit) {
        onDispose { recorderService.stopPreview() }
    }

    LaunchedEffect(countdownSec) {
        if (countdownSec > 0) {
            delay(1000L)
            if (countdownSec == 1) {
                countdownSec = 0
                val file = recorderService.startRecording()
                if (file != null) {
                    recordedFile = file
                    isRecording = true
                    elapsedTenths = 0
                    amplitudes = emptyList()
                }
            } else {
                countdownSec -= 1
            }
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(100L)
            elapsedTenths += 1
            amplitudes = (amplitudes + recorderService.sampleNormalizedAmplitude()).takeLast(48)
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    recorderService.releaseAll()
                    onClose()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_cancel_cd))
                }
                Text(
                    text = if (isRecording) "${stringResource(R.string.record_rec_label)} 00:${(elapsedTenths / 10).toString().padStart(2, '0')}.${elapsedTenths % 10}"
                    else stringResource(R.string.record_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    enabled = recordedFile != null && !isRecording,
                    onClick = {
                        recordedFile?.let { file ->
                            recorderService.stopPreview()
                            onApplyRecording(file)
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.record_apply_cd))
                }
            }

            if (!hasMicPermission) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.record_permission_required), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }) {
                    Text(stringResource(R.string.record_grant_permission))
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                if (countdownSec > 0) {
                    Text(
                        text = "$countdownSec",
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        IconButton(onClick = { useCountdown = !useCountdown }) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = stringResource(R.string.record_timer_cd),
                                tint = if (useCountdown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            onClick = {
                                if (isRecording) {
                                    recorderService.stopRecording()
                                    isRecording = false
                                } else if (recordedFile == null) {
                                    if (useCountdown) {
                                        countdownSec = 3
                                    } else {
                                        val file = recorderService.startRecording()
                                        if (file != null) {
                                            recordedFile = file
                                            isRecording = true
                                            elapsedTenths = 0
                                            amplitudes = emptyList()
                                        }
                                    }
                                } else {
                                    recordedFile?.let { file ->
                                        isReviewPlaying = recorderService.togglePreview(file) {
                                            isReviewPlaying = false
                                        }
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        isRecording -> Icons.Rounded.Stop
                                        recordedFile != null && isReviewPlaying -> Icons.Rounded.Pause
                                        recordedFile != null -> Icons.Rounded.PlayArrow
                                        else -> Icons.Rounded.Mic
                                    },
                                    contentDescription = stringResource(R.string.record_title),
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        if (recordedFile != null && !isRecording) {
                            IconButton(onClick = {
                                recorderService.stopPreview()
                                recordedFile?.delete()
                                recordedFile = null
                                amplitudes = emptyList()
                                elapsedTenths = 0
                            }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.common_reset))
                            }
                        }
                    }
                }

                if (amplitudes.isNotEmpty()) {
                    val barColor = MaterialTheme.colorScheme.error
                    Canvas(modifier = Modifier.fillMaxWidth().height(40.dp).padding(top = 8.dp)) {
                        val step = size.width / amplitudes.size.coerceAtLeast(1)
                        amplitudes.forEachIndexed { idx, amp ->
                            val h = size.height * amp
                            val x = idx * step + step * 0.5f
                            drawLine(barColor, Offset(x, (size.height - h) / 2f), Offset(x, (size.height + h) / 2f), strokeWidth = 4f)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EqualizerPanel(
    eq: EqualizerSettings,
    onUpdate: (EqualizerSettings) -> Unit,
    onClose: () -> Unit
) {
    val shavColors = LocalShavColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            PanelHeaderRow(
                title = stringResource(R.string.eq_title),
                enabled = eq.enabled,
                onToggleEnabled = { onUpdate(eq.copy(enabled = it)) },
                onReset = { onUpdate(EqualizerSettings()) },
                onApply = onClose
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EqualizerSettings.FREQUENCY_LABELS.forEachIndexed { idx, freq ->
                    val db = eq.bandsDb.getOrElse(idx) { 0f }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(42.dp)) {
                        Text("${db.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = shavColors.eqPurple)
                        Slider(
                            value = db,
                            onValueChange = { v ->
                                val next = eq.bandsDb.toMutableList().apply { set(idx, v) }
                                onUpdate(eq.copy(enabled = true, bandsDb = next))
                            },
                            valueRange = -12f..12f,
                            modifier = Modifier.height(92.dp)
                        )
                        Text(freq, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun AudioFxPanel(
    fx: AudioFxSettings,
    onUpdate: (AudioFxSettings) -> Unit,
    onClose: () -> Unit
) {
    val shavColors = LocalShavColors.current
    var expandedCard by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .height(300.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PanelHeaderRow(
                title = stringResource(R.string.fx_title),
                enabled = true,
                onToggleEnabled = {},
                onReset = { onUpdate(AudioFxSettings()) },
                onApply = onClose
            )

            FxEffectCard(
                title = stringResource(R.string.fx_noise_gate),
                enabled = fx.noiseGate.enabled,
                expanded = expandedCard == "ng",
                accent = shavColors.fxAccentEmerald,
                onExpandToggle = { expandedCard = if (expandedCard == "ng") null else "ng" },
                onEnableToggle = { onUpdate(fx.copy(noiseGate = fx.noiseGate.copy(enabled = it))) }
            ) {
                FxSliderRow("Mix", fx.noiseGate.mix, 0f..100f, "%") { onUpdate(fx.copy(noiseGate = fx.noiseGate.copy(mix = it))) }
                FxSliderRow("Threshold", fx.noiseGate.thresholdDb, -90f..0f, "dB") { onUpdate(fx.copy(noiseGate = fx.noiseGate.copy(thresholdDb = it))) }
                FxSliderRow("Attack", fx.noiseGate.attackMs, 1f..100f, "ms") { onUpdate(fx.copy(noiseGate = fx.noiseGate.copy(attackMs = it))) }
                FxSliderRow("Hold", fx.noiseGate.holdMs, 0f..500f, "ms") { onUpdate(fx.copy(noiseGate = fx.noiseGate.copy(holdMs = it))) }
                FxSliderRow("Release", fx.noiseGate.releaseMs, 10f..1000f, "ms") { onUpdate(fx.copy(noiseGate = fx.noiseGate.copy(releaseMs = it))) }
            }

            FxEffectCard(
                title = stringResource(R.string.fx_low_pass),
                enabled = fx.lowPass.enabled,
                expanded = expandedCard == "lp",
                accent = shavColors.fxAccentEmerald,
                onExpandToggle = { expandedCard = if (expandedCard == "lp") null else "lp" },
                onEnableToggle = { onUpdate(fx.copy(lowPass = fx.lowPass.copy(enabled = it))) }
            ) {
                FxSliderRow("Mix", fx.lowPass.mix, 0f..100f, "%") { onUpdate(fx.copy(lowPass = fx.lowPass.copy(mix = it))) }
                FxSliderRow("Cutoff", fx.lowPass.cutoffHz, 200f..16000f, "Hz") { onUpdate(fx.copy(lowPass = fx.lowPass.copy(cutoffHz = it))) }
                FxSliderRow("Resonance", fx.lowPass.resonance, 0.1f..4f, "") { onUpdate(fx.copy(lowPass = fx.lowPass.copy(resonance = it))) }
            }

            FxEffectCard(
                title = stringResource(R.string.fx_high_pass),
                enabled = fx.highPass.enabled,
                expanded = expandedCard == "hp",
                accent = shavColors.fxAccentEmerald,
                onExpandToggle = { expandedCard = if (expandedCard == "hp") null else "hp" },
                onEnableToggle = { onUpdate(fx.copy(highPass = fx.highPass.copy(enabled = it))) }
            ) {
                FxSliderRow("Mix", fx.highPass.mix, 0f..100f, "%") { onUpdate(fx.copy(highPass = fx.highPass.copy(mix = it))) }
                FxSliderRow("Cutoff", fx.highPass.cutoffHz, 20f..4000f, "Hz") { onUpdate(fx.copy(highPass = fx.highPass.copy(cutoffHz = it))) }
                FxSliderRow("Resonance", fx.highPass.resonance, 0.1f..4f, "") { onUpdate(fx.copy(highPass = fx.highPass.copy(resonance = it))) }
            }

            FxEffectCard(
                title = stringResource(R.string.fx_reverb),
                enabled = fx.reverb.enabled,
                expanded = expandedCard == "rv",
                accent = shavColors.fxAccentEmerald,
                onExpandToggle = { expandedCard = if (expandedCard == "rv") null else "rv" },
                onEnableToggle = { onUpdate(fx.copy(reverb = fx.reverb.copy(enabled = it))) }
            ) {
                FxSliderRow("Mix", fx.reverb.mix, 0f..100f, "%") { onUpdate(fx.copy(reverb = fx.reverb.copy(mix = it))) }
                FxSliderRow("Room Size", fx.reverb.roomSize, 0f..100f, "%") { onUpdate(fx.copy(reverb = fx.reverb.copy(roomSize = it))) }
                FxSliderRow("Decay", fx.reverb.decaySec, 0.2f..6f, "s") { onUpdate(fx.copy(reverb = fx.reverb.copy(decaySec = it))) }
            }

            FxEffectCard(
                title = stringResource(R.string.fx_echo),
                enabled = fx.echo.enabled,
                expanded = expandedCard == "ec",
                accent = shavColors.fxAccentEmerald,
                onExpandToggle = { expandedCard = if (expandedCard == "ec") null else "ec" },
                onEnableToggle = { onUpdate(fx.copy(echo = fx.echo.copy(enabled = it))) }
            ) {
                FxSliderRow("Mix", fx.echo.mix, 0f..100f, "%") { onUpdate(fx.copy(echo = fx.echo.copy(mix = it))) }
                FxSliderRow("Time", fx.echo.timeMs, 30f..1000f, "ms") { onUpdate(fx.copy(echo = fx.echo.copy(timeMs = it))) }
                FxSliderRow("Feedback", fx.echo.feedback, 0f..95f, "%") { onUpdate(fx.copy(echo = fx.echo.copy(feedback = it))) }
            }

            FxEffectCard(
                title = stringResource(R.string.fx_hall),
                enabled = fx.hall.enabled,
                expanded = expandedCard == "hl",
                accent = shavColors.fxAccentEmerald,
                onExpandToggle = { expandedCard = if (expandedCard == "hl") null else "hl" },
                onEnableToggle = { onUpdate(fx.copy(hall = fx.hall.copy(enabled = it))) }
            ) {
                FxSliderRow("Echo", fx.hall.echo, 0f..100f, "") { onUpdate(fx.copy(hall = fx.hall.copy(echo = it))) }
                FxSliderRow("Reverb", fx.hall.reverberation, 0f..100f, "") { onUpdate(fx.copy(hall = fx.hall.copy(reverberation = it))) }
            }
        }
    }
}

@Composable
private fun FxEffectCard(
    title: String,
    enabled: Boolean,
    expanded: Boolean,
    accent: Color,
    onExpandToggle: () -> Unit,
    onEnableToggle: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                if (enabled) 1.5.dp else 0.dp,
                if (enabled) accent else Color.Transparent,
                RoundedCornerShape(14.dp)
            )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onExpandToggle),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium)
                }
                ShavPillToggle(checked = enabled, onCheckedChange = onEnableToggle)
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun FxSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    onValueChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(72.dp))
        Slider(value = value, onValueChange = onValueChange, valueRange = range, modifier = Modifier.weight(1f))
        Text("${String.format("%.1f", value)}$unit", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(56.dp))
    }
}

@Composable
fun ExportSheetContent(
    project: VideoProject,
    exportState: ExportProgressState,
    freeBytes: Long,
    onStartExport: (ExportConfig) -> Unit,
    onPauseResume: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var resolution by remember { mutableStateOf(project.resolution) }
    var frameRate by remember { mutableStateOf(project.frameRate) }
    var qualityFraction by remember { mutableStateOf(0.65f) }
    var exportMode by remember { mutableStateOf(ExportMode.VIDEO) }

    val config = ExportConfig(project.id, resolution, frameRate, qualityFraction, exportMode)
    val freeGb = freeBytes / (1024.0 * 1024.0 * 1024.0)
    val estimatedMb = ((project.totalDurationUs / 1_000_000.0).coerceAtLeast(1.0) * config.bitrateMbps / 8.0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (exportState.phase) {
            ExportPhase.EXPORTING, ExportPhase.PAUSED -> {
                Text(
                    text = if (exportState.phase == ExportPhase.PAUSED) stringResource(R.string.export_paused)
                    else stringResource(R.string.export_in_progress),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(18.dp))
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(120.dp)) {
                    CircularProgressIndicator(
                        progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
                        strokeWidth = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = "${exportState.progressPercent}%",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "${resolution.label} • ${frameRate}fps • ~${exportState.estimatedSecondsRemaining}s",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                exportState.pauseReason?.let { reason ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onPauseResume, modifier = Modifier.weight(1f)) {
                        Text(stringResource(if (exportState.phase == ExportPhase.PAUSED) R.string.export_resume else R.string.export_pause))
                    }
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.export_cancel))
                    }
                }
            }

            ExportPhase.COMPLETED -> {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = LocalShavColors.current.fxAccentEmerald,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(stringResource(R.string.export_saved_gallery), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = exportState.outputSummary.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            exportState.outputUri?.let { uriStr ->
                                val mime = if (exportMode == ExportMode.AUDIO_ONLY) "audio/*" else if (exportMode == ExportMode.FRAME_PNG) "image/png" else "video/mp4"
                                val playIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(uriStr), mime)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(playIntent) }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.export_play))
                    }
                    OutlinedButton(
                        onClick = {
                            exportState.outputUri?.let { uriStr ->
                                val mime = if (exportMode == ExportMode.AUDIO_ONLY) "audio/*" else if (exportMode == ExportMode.FRAME_PNG) "image/png" else "video/mp4"
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = mime
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(uriStr))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(Intent.createChooser(shareIntent, null)) }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.export_share))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text(stringResource(R.string.common_done))
                }
            }

            else -> {
                Text(stringResource(R.string.export_save_title), style = MaterialTheme.typography.titleLarge)
                if (exportState.phase == ExportPhase.FAILED && !exportState.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(exportState.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.project_resolution), style = MaterialTheme.typography.labelLarge)
                        listOf(ResolutionOption.UHD_4K, ResolutionOption.FHD_1080P, ResolutionOption.HD_720P).forEach { res ->
                            val selected = resolution == res
                            Surface(
                                onClick = { resolution = res },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(res.label, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.project_frame_rate), style = MaterialTheme.typography.labelLarge)
                        listOf(60, 50, 30).forEach { fps ->
                            val selected = frameRate == fps
                            Surface(
                                onClick = { frameRate = fps },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("$fps", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.export_low), style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = qualityFraction,
                        onValueChange = { qualityFraction = it },
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    Text(stringResource(R.string.export_high), style = MaterialTheme.typography.labelMedium)
                }

                Text(
                    text = stringResource(R.string.export_bitrate_format, config.bitrateMbps),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(
                        R.string.export_estimate_format,
                        "${estimatedMb.roundToInt()} MB",
                        String.format("%.2f GB", freeGb)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    onClick = { exportMode = if (exportMode == ExportMode.AUDIO_ONLY) ExportMode.VIDEO else ExportMode.AUDIO_ONLY },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                        RadioButton(
                            selected = exportMode == ExportMode.AUDIO_ONLY,
                            onClick = { exportMode = if (exportMode == ExportMode.AUDIO_ONLY) ExportMode.VIDEO else ExportMode.AUDIO_ONLY }
                        )
                        Column {
                            Text(stringResource(R.string.export_audio_only), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.export_audio_only_desc), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    onClick = { exportMode = if (exportMode == ExportMode.FRAME_PNG) ExportMode.VIDEO else ExportMode.FRAME_PNG },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                        RadioButton(
                            selected = exportMode == ExportMode.FRAME_PNG,
                            onClick = { exportMode = if (exportMode == ExportMode.FRAME_PNG) ExportMode.VIDEO else ExportMode.FRAME_PNG }
                        )
                        Text(stringResource(R.string.export_frame_png), style = MaterialTheme.typography.titleMedium)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { onStartExport(config) },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text(
                        text = when (exportMode) {
                            ExportMode.AUDIO_ONLY -> stringResource(R.string.export_save_audio)
                            ExportMode.FRAME_PNG -> stringResource(R.string.export_save_frame)
                            ExportMode.VIDEO -> stringResource(R.string.export_save_video)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
