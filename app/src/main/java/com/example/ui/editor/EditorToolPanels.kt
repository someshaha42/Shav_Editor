package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlignHorizontalLeft
import androidx.compose.material.icons.rounded.AlignHorizontalRight
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BlendModeOption
import com.example.data.model.CanvasBackgroundSpec
import com.example.data.model.CanvasBackgroundType
import com.example.data.model.CropTransform
import com.example.data.model.CubicBezierCurve
import com.example.data.model.DiscoveredAsset
import com.example.data.model.EasingPreset
import com.example.data.model.EraserMaskData
import com.example.data.model.EraserStroke
import com.example.data.model.NormalizedPoint
import com.example.data.model.PerspectivePreset
import com.example.data.model.PerspectiveTransform
import com.example.data.model.TimelineClip
import com.example.data.model.TrackType
import com.example.data.model.VideoProject
import com.example.ui.components.RulerTickSlider
import com.example.ui.components.ShavPillToggle
import com.example.ui.theme.LocalShavColors
import com.example.ui.theme.StudioSwatchPalette
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun CanvasZoomPanel(
    project: VideoProject,
    selectedClip: TimelineClip?,
    onAlignLeft: () -> Unit,
    onAlignRight: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onResetZoom: () -> Unit,
    onToggleSnap: (Boolean) -> Unit,
    onZoomChange: (Float) -> Unit,
    onClose: () -> Unit
) {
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
                SmallActionLabel(Icons.Rounded.AlignHorizontalLeft, stringResource(R.string.zoom_align_left), onAlignLeft)
                SmallActionLabel(Icons.Rounded.AlignHorizontalRight, stringResource(R.string.zoom_align_right), onAlignRight)
                SmallActionLabel(Icons.Rounded.Flip, stringResource(R.string.zoom_flip_horizontal), onFlipH)
                SmallActionLabel(Icons.Rounded.Flip, stringResource(R.string.zoom_flip_vertical), onFlipV)
                IconButton(onClick = onResetZoom) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.zoom_reset_cd))
                }
                ShavPillToggle(checked = project.snapEnabled, onCheckedChange = onToggleSnap)
            }
            Spacer(modifier = Modifier.height(6.dp))
            RulerTickSlider(
                value = (project.canvasZoom * 100f).coerceIn(40f, 200f),
                valueRange = 40f..200f,
                onValueChange = { onZoomChange(it / 100f) },
                labelFormatter = { "${it.roundToInt()}%" },
                stepLabels = listOf("40", "70", "100", "140", "200")
            )
            if (selectedClip != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClose) {
                        Text(stringResource(R.string.common_done))
                    }
                }
            }
        }
    }
}

@Composable
fun VolumePanel(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            IconButton(onClick = { onVolumeChange(if (volume > 0f) 0f else 0.75f) }) {
                Icon(
                    imageVector = if (volume <= 0.01f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.editor_volume_cd)
                )
            }
            Slider(
                value = volume,
                onValueChange = onVolumeChange,
                valueRange = 0f..1f,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            Text(
                text = "${(volume * 100).roundToInt()}%",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.width(48.dp)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_cancel_cd))
            }
        }
    }
}

@Composable
fun GroupMaskingPanel(
    project: VideoProject,
    multiSelectedIds: Set<String>,
    onToggleClipSelection: (String) -> Unit,
    onMergeToGroup: (Boolean) -> Unit,
    onReorderTrack: (String, Boolean) -> Unit,
    onClose: () -> Unit
) {
    var maskingEnabled by remember { mutableStateOf(true) }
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
                Text(stringResource(R.string.group_masking_title), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ShavPillToggle(checked = maskingEnabled, onCheckedChange = { maskingEnabled = it })
                    IconButton(onClick = {
                        onMergeToGroup(maskingEnabled)
                        onClose()
                    }) {
                        Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.common_apply_cd))
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { onMergeToGroup(maskingEnabled) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.weight(1f).height(56.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.group_merge), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Surface(
                    onClick = {
                        project.tracks.firstOrNull()?.let { onReorderTrack(it.id, true) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.weight(1f).height(56.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.group_object_above), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Surface(
                    onClick = {
                        project.tracks.firstOrNull()?.let { onReorderTrack(it.id, false) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.weight(1f).height(56.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.group_object_below), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                project.clips.forEachIndexed { idx, clip ->
                    FilterChip(
                        selected = clip.id in multiSelectedIds,
                        onClick = { onToggleClipSelection(clip.id) },
                        label = { Text(stringResource(R.string.group_layer_format, idx + 1)) }
                    )
                }
            }
        }
    }
}

@Composable
fun AddLayerMenuPanel(
    onPickMainMedia: (mimeFilter: String) -> Unit,
    onPickPipMedia: (mimeFilter: String) -> Unit,
    onAddColorLayer: (TrackType) -> Unit,
    onOpenMusicImport: () -> Unit,
    onOpenVoiceRecord: () -> Unit,
    onAddTextLayer: () -> Unit,
    onClose: () -> Unit
) {
    var expandedCategory by remember { mutableStateOf("Main") }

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
                Text(stringResource(R.string.add_layer_cd), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_cancel_cd))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AddMenuCategoryRow(Icons.Rounded.Movie, stringResource(R.string.add_main), expandedCategory == "Main") {
                        expandedCategory = "Main"
                    }
                    AddMenuCategoryRow(Icons.Rounded.PictureInPictureAlt, stringResource(R.string.add_pip), expandedCategory == "PIP") {
                        expandedCategory = "PIP"
                    }
                    AddMenuCategoryRow(Icons.Rounded.Audiotrack, stringResource(R.string.add_sound), expandedCategory == "Sound") {
                        expandedCategory = "Sound"
                    }
                    AddMenuCategoryRow(Icons.Rounded.TextFields, stringResource(R.string.add_text), false) {
                        onAddTextLayer()
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (expandedCategory) {
                        "Main" -> {
                            AddMenuSubRow(Icons.Rounded.Layers, stringResource(R.string.add_all)) { onPickMainMedia("*/*") }
                            AddMenuSubRow(Icons.Rounded.Movie, stringResource(R.string.add_video)) { onPickMainMedia("video/*") }
                            AddMenuSubRow(Icons.Rounded.Image, stringResource(R.string.add_image)) { onPickMainMedia("image/*") }
                            AddMenuSubRow(Icons.Rounded.Palette, stringResource(R.string.add_color)) { onAddColorLayer(TrackType.VIDEO_MAIN) }
                        }
                        "PIP" -> {
                            AddMenuSubRow(Icons.Rounded.Layers, stringResource(R.string.add_all)) { onPickPipMedia("*/*") }
                            AddMenuSubRow(Icons.Rounded.Movie, stringResource(R.string.add_video)) { onPickPipMedia("video/*") }
                            AddMenuSubRow(Icons.Rounded.Image, stringResource(R.string.add_image)) { onPickPipMedia("image/*") }
                            AddMenuSubRow(Icons.Rounded.Palette, stringResource(R.string.add_color)) { onAddColorLayer(TrackType.IMAGE_PIP) }
                        }
                        "Sound" -> {
                            AddMenuSubRow(Icons.Rounded.Audiotrack, stringResource(R.string.add_audio)) { onOpenMusicImport() }
                            AddMenuSubRow(Icons.Rounded.Mic, stringResource(R.string.add_record)) { onOpenVoiceRecord() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddMenuCategoryRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun AddMenuSubRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun OpacityPanel(
    clip: TimelineClip,
    onUpdate: (opacity: Float, enabled: Boolean) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            PanelHeaderRow(
                title = stringResource(R.string.opacity_title),
                enabled = clip.opacityEnabled,
                onToggleEnabled = { onUpdate(clip.opacity, it) },
                onReset = { onUpdate(1f, true) },
                onApply = onClose
            )
            RulerTickSlider(
                value = clip.opacity * 100f,
                valueRange = 0f..100f,
                onValueChange = { onUpdate((it / 100f).coerceIn(0f, 1f), true) },
                labelFormatter = { "${it.roundToInt()}%" },
                stepLabels = listOf("0", "25", "50", "75", "100")
            )
        }
    }
}

@Composable
fun SpeedAndCurvePanel(
    clip: TimelineClip,
    initialCurveMode: Boolean,
    onUpdateClip: (TimelineClip) -> Unit,
    onClose: () -> Unit
) {
    var showGraph by remember(initialCurveMode) { mutableStateOf(initialCurveMode || clip.useSpeedCurve) }
    var showPresetMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            PanelHeaderRow(
                title = if (showGraph) stringResource(R.string.action_curve) else stringResource(R.string.speed_title),
                enabled = true,
                onToggleEnabled = {},
                onReset = {
                    onUpdateClip(
                        clip.copy(
                            speed = 1f,
                            keepPitch = true,
                            pitchSemitones = 0f,
                            useSpeedCurve = false,
                            speedCurve = CubicBezierCurve()
                        )
                    )
                },
                onApply = onClose
            )

            if (!showGraph) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.speed_keep_pitch), style = MaterialTheme.typography.titleMedium)
                    ShavPillToggle(
                        checked = clip.keepPitch,
                        onCheckedChange = { onUpdateClip(clip.copy(keepPitch = it)) }
                    )
                }

                if (!clip.keepPitch) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.speed_pitch), modifier = Modifier.width(64.dp))
                        Slider(
                            value = clip.pitchSemitones,
                            onValueChange = { onUpdateClip(clip.copy(pitchSemitones = it)) },
                            valueRange = -12f..12f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${clip.pitchSemitones.roundToInt()}st", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            showGraph = false
                            onUpdateClip(clip.copy(useSpeedCurve = false))
                        }
                    ) {
                        RadioButton(selected = !showGraph, onClick = { showGraph = false })
                        Text(stringResource(R.string.speed_mode_speed))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            showGraph = true
                            onUpdateClip(clip.copy(useSpeedCurve = true))
                        }
                    ) {
                        RadioButton(selected = showGraph, onClick = {
                            showGraph = true
                            onUpdateClip(clip.copy(useSpeedCurve = true))
                        })
                        Text(stringResource(R.string.speed_mode_graph))
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${String.format("%.1fx", clip.speed)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(48.dp))
                    Slider(
                        value = clip.speed,
                        onValueChange = { onUpdateClip(clip.copy(speed = it)) },
                        valueRange = 0.25f..5f,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                // Interactive Cubic Bezier Curve Graph (page_010.jpg & page_027.jpg)
                CubicBezierCurveEditor(
                    curve = clip.speedCurve,
                    onCurveChange = { next ->
                        onUpdateClip(clip.copy(useSpeedCurve = true, speedCurve = next))
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showGraph = false }) {
                        Text(stringResource(R.string.speed_mode_speed))
                    }
                    Box {
                        Surface(
                            onClick = { showPresetMenu = true },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = clip.speedCurve.preset.label,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showPresetMenu,
                            onDismissRequest = { showPresetMenu = false }
                        ) {
                            EasingPreset.entries.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.label) },
                                    onClick = {
                                        onUpdateClip(
                                            clip.copy(
                                                useSpeedCurve = true,
                                                speedCurve = CubicBezierCurve.fromPreset(preset)
                                            )
                                        )
                                        showPresetMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CubicBezierCurveEditor(
    curve: CubicBezierCurve,
    onCurveChange: (CubicBezierCurve) -> Unit
) {
    val shavColors = LocalShavColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val handleGuideColor = MaterialTheme.colorScheme.error
    val curveColor = shavColors.curveLineGreen

    var activeHandle by remember { mutableStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, gridColor, RoundedCornerShape(14.dp))
            .pointerInput(curve) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val p1 = Offset(curve.p1x * size.width, (1f - curve.p1y) * size.height)
                        val p2 = Offset(curve.p2x * size.width, (1f - curve.p2y) * size.height)
                        val d1 = hypot(offset.x - p1.x, offset.y - p1.y)
                        val d2 = hypot(offset.x - p2.x, offset.y - p2.y)
                        activeHandle = if (d1 <= d2) 1 else 2
                    }
                ) { change, _ ->
                    change.consume()
                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                    val ny = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                    val next = if (activeHandle == 1) {
                        curve.copy(p1x = nx, p1y = ny, preset = EasingPreset.CUSTOM)
                    } else {
                        curve.copy(p2x = nx, p2y = ny, preset = EasingPreset.CUSTOM)
                    }
                    onCurveChange(next)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            for (i in 1..3) {
                val x = size.width * (i / 4f)
                val y = size.height * (i / 4f)
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
            }
            val start = Offset(0f, size.height)
            val end = Offset(size.width, 0f)
            val c1 = Offset(curve.p1x * size.width, (1f - curve.p1y) * size.height)
            val c2 = Offset(curve.p2x * size.width, (1f - curve.p2y) * size.height)

            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            drawLine(handleGuideColor.copy(alpha = 0.7f), start, c1, 2f, pathEffect = dash)
            drawLine(handleGuideColor.copy(alpha = 0.7f), end, c2, 2f, pathEffect = dash)

            val path = Path().apply {
                moveTo(start.x, start.y)
                cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
            }
            drawPath(path, color = curveColor, style = Stroke(width = 5f, cap = StrokeCap.Round))

            drawCircle(curveColor, radius = 8.dp.toPx(), center = start)
            drawCircle(curveColor, radius = 8.dp.toPx(), center = end)
            drawCircle(Color.White, radius = 10.dp.toPx(), center = c1)
            drawCircle(handleGuideColor, radius = 10.dp.toPx(), center = c1, style = Stroke(3f))
            drawCircle(Color.White, radius = 10.dp.toPx(), center = c2)
            drawCircle(handleGuideColor, radius = 10.dp.toPx(), center = c2, style = Stroke(3f))
        }
    }
}

@Composable
fun PerspectivePanel(
    perspective: PerspectiveTransform,
    onUpdate: (PerspectiveTransform) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            PanelHeaderRow(
                title = stringResource(R.string.perspective_title),
                enabled = perspective.enabled,
                onToggleEnabled = { onUpdate(perspective.copy(enabled = it)) },
                onReset = { onUpdate(PerspectiveTransform.fromPreset(PerspectivePreset.NORMAL)) },
                onApply = onClose
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    PerspectivePreset.NORMAL,
                    PerspectivePreset.VERTICAL,
                    PerspectivePreset.HORIZONTAL,
                    PerspectivePreset.RIGHT,
                    PerspectivePreset.LEFT
                ).forEach { preset ->
                    val selected = perspective.preset == preset
                    Surface(
                        onClick = { onUpdate(PerspectiveTransform.fromPreset(preset)) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(preset.label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CanvasBackgroundPanel(
    spec: CanvasBackgroundSpec,
    discoveredBackgrounds: List<DiscoveredAsset>,
    onUpdate: (CanvasBackgroundSpec) -> Unit,
    onPickImage: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState())
        ) {
            PanelHeaderRow(
                title = stringResource(R.string.canvas_bg_title),
                enabled = spec.type != CanvasBackgroundType.NONE,
                onToggleEnabled = { enabled ->
                    if (!enabled) onUpdate(CanvasBackgroundSpec(type = CanvasBackgroundType.NONE))
                },
                onReset = { onUpdate(CanvasBackgroundSpec(type = CanvasBackgroundType.NONE)) },
                onApply = onClose
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = { onUpdate(CanvasBackgroundSpec(type = CanvasBackgroundType.NONE)) }) {
                    Icon(Icons.Rounded.Block, contentDescription = null)
                }
                IconButton(onClick = onPickImage) {
                    Icon(Icons.Rounded.Image, contentDescription = null)
                }
                for (level in 1..5) {
                    FilterChip(
                        selected = spec.type == CanvasBackgroundType.BLUR && spec.blurLevel == level,
                        onClick = { onUpdate(CanvasBackgroundSpec(type = CanvasBackgroundType.BLUR, blurLevel = level)) },
                        leadingIcon = { Icon(Icons.Rounded.BlurOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("${level * 20}%") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(stringResource(R.string.canvas_bg_color), style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioSwatchPalette.forEach { swatch ->
                    val argb = (swatch.value shr 32).toLong()
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(swatch)
                            .border(
                                if (spec.type == CanvasBackgroundType.COLOR && spec.primaryColorArgb == argb) 2.5.dp else 1.dp,
                                MaterialTheme.colorScheme.onSurface,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                onUpdate(CanvasBackgroundSpec(type = CanvasBackgroundType.COLOR, primaryColorArgb = argb))
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(stringResource(R.string.canvas_bg_gradient), style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            val gradients = listOf(
                0xFF6366F1L to 0xFFEC4899L,
                0xFF06B6D4L to 0xFF3B82F6L,
                0xFFF59E0BL to 0xFFEF4444L,
                0xFF10B981L to 0xFF0EA5E9L,
                0xFF1E293BL to 0xFF0F172AL
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                gradients.forEach { (c1, c2) ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(Color(c1), Color(c2))))
                            .clickable {
                                onUpdate(
                                    CanvasBackgroundSpec(
                                        type = CanvasBackgroundType.GRADIENT,
                                        primaryColorArgb = c1,
                                        secondaryColorArgb = c2
                                    )
                                )
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(stringResource(R.string.canvas_bg_pattern), style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Dots", "Stripes", "Grid").forEachIndexed { idx, name ->
                    FilterChip(
                        selected = spec.type == CanvasBackgroundType.PATTERN && spec.patternIndex == idx,
                        onClick = { onUpdate(CanvasBackgroundSpec(type = CanvasBackgroundType.PATTERN, patternIndex = idx)) },
                        label = { Text(name) }
                    )
                }
            }

            if (discoveredBackgrounds.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(stringResource(R.string.canvas_bg_texture), style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    discoveredBackgrounds.forEach { asset ->
                        FilterChip(
                            selected = spec.assetName == asset.name,
                            onClick = {
                                onUpdate(CanvasBackgroundSpec(type = CanvasBackgroundType.TEXTURE, assetName = asset.name))
                            },
                            label = { Text(asset.name) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BlendModePanel(
    clip: TimelineClip,
    onUpdate: (TimelineClip) -> Unit,
    onClose: () -> Unit
) {
    val modes = listOf(
        BlendModeOption.LIGHTEN,
        BlendModeOption.SCREEN,
        BlendModeOption.DODGE,
        BlendModeOption.DARKEN,
        BlendModeOption.MULTIPLY,
        BlendModeOption.OVERLAY,
        BlendModeOption.HARD,
        BlendModeOption.ISOLATE,
        BlendModeOption.CONTRAST,
        BlendModeOption.DIVIDE
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            PanelHeaderRow(
                title = stringResource(R.string.blend_title),
                enabled = clip.blendMode != BlendModeOption.NORMAL || clip.blendInvert || clip.blendSilhouetteBg,
                onToggleEnabled = { enabled ->
                    if (!enabled) {
                        onUpdate(clip.copy(blendMode = BlendModeOption.NORMAL, blendInvert = false, blendSilhouetteBg = false))
                    }
                },
                onReset = {
                    onUpdate(clip.copy(blendMode = BlendModeOption.NORMAL, blendInvert = false, blendSilhouetteBg = false, opacity = 1f))
                },
                onApply = onClose
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.blend_invert), style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.width(6.dp))
                    ShavPillToggle(
                        checked = clip.blendInvert,
                        onCheckedChange = { onUpdate(clip.copy(blendInvert = it)) }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.blend_background), style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.width(6.dp))
                    ShavPillToggle(
                        checked = clip.blendSilhouetteBg,
                        onCheckedChange = { onUpdate(clip.copy(blendSilhouetteBg = it)) }
                    )
                }
            }

            if (clip.blendSilhouetteBg) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioSwatchPalette.forEach { color ->
                        val argb = (color.value shr 32).toLong()
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    if (clip.blendSilhouetteColorArgb == argb) 2.5.dp else 1.dp,
                                    MaterialTheme.colorScheme.onSurface,
                                    CircleShape
                                )
                                .clickable { onUpdate(clip.copy(blendSilhouetteColorArgb = argb)) }
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.opacity_title), style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = clip.opacity,
                    onValueChange = { onUpdate(clip.copy(opacity = it, opacityEnabled = true)) },
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Text("${(clip.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.height(116.dp)
            ) {
                items(modes) { mode ->
                    val selected = clip.blendMode == mode
                    Surface(
                        onClick = { onUpdate(clip.copy(blendMode = mode)) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.height(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CropAndEraserPanel(
    clip: TimelineClip,
    initialEraserMode: Boolean,
    onUpdateClip: (TimelineClip) -> Unit,
    onDirectSaveFrame: () -> Unit,
    onClose: () -> Unit
) {
    var eraserMode by remember(initialEraserMode) { mutableStateOf(initialEraserMode) }
    var brushSize by remember { mutableStateOf(68f) }
    var brushOpacity by remember { mutableStateOf(100f) }
    var brushHardness by remember { mutableStateOf(53f) }
    var isRestoreBrush by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (!eraserMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onUpdateClip(clip.copy(crop = CropTransform())) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.common_reset))
                    }
                    TextButton(onClick = { eraserMode = true }) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.tool_eraser))
                    }
                    Text(stringResource(R.string.crop_title), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onDirectSaveFrame) {
                        Icon(Icons.Rounded.SaveAlt, contentDescription = stringResource(R.string.crop_direct_save))
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.common_apply_cd))
                    }
                }

                val ratios = listOf("Free", "9:16", "16:9", "1:1", "4:5", "2:3")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ratios.forEach { label ->
                        val selected = clip.crop.aspectLabel == label
                        Surface(
                            onClick = {
                                val nextCrop = when (label) {
                                    "1:1" -> clip.crop.copy(enabled = true, aspectLabel = label, left = 0.1f, top = 0.1f, right = 0.9f, bottom = 0.9f)
                                    "16:9" -> clip.crop.copy(enabled = true, aspectLabel = label, left = 0.02f, top = 0.22f, right = 0.98f, bottom = 0.78f)
                                    "9:16" -> clip.crop.copy(enabled = true, aspectLabel = label, left = 0.22f, top = 0.02f, right = 0.78f, bottom = 0.98f)
                                    "4:5" -> clip.crop.copy(enabled = true, aspectLabel = label, left = 0.14f, top = 0.06f, right = 0.86f, bottom = 0.94f)
                                    else -> clip.crop.copy(enabled = label != "Free", aspectLabel = label)
                                }
                                onUpdateClip(clip.copy(crop = nextCrop))
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = clip.crop.innerMaskHide,
                        onClick = { onUpdateClip(clip.copy(crop = clip.crop.copy(innerMaskHide = !clip.crop.innerMaskHide))) },
                        label = { Text(stringResource(R.string.crop_inner)) }
                    )
                    FilterChip(
                        selected = clip.crop.outerMaskHide,
                        onClick = { onUpdateClip(clip.copy(crop = clip.crop.copy(outerMaskHide = !clip.crop.outerMaskHide))) },
                        label = { Text(stringResource(R.string.crop_outer)) }
                    )
                    ShavPillToggle(
                        checked = clip.crop.enabled,
                        onCheckedChange = { onUpdateClip(clip.copy(crop = clip.crop.copy(enabled = it))) }
                    )
                }

                val featherLabel = stringResource(R.string.crop_feather)
                RulerTickSlider(
                    value = clip.crop.feather,
                    valueRange = -20f..20f,
                    onValueChange = { onUpdateClip(clip.copy(crop = clip.crop.copy(feather = it, enabled = true))) },
                    labelFormatter = { "$featherLabel: ${it.roundToInt()}" },
                    stepLabels = listOf("-20", "-10", "0", "10", "20")
                )
            } else {
                // Eraser & Masking Brush Tool (page_028.jpg)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { eraserMode = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_cancel_cd))
                    }
                    IconButton(onClick = {
                        val strokes = clip.eraserMask.strokes
                        if (strokes.isNotEmpty()) {
                            onUpdateClip(clip.copy(eraserMask = clip.eraserMask.copy(strokes = strokes.dropLast(1))))
                        }
                    }) {
                        Icon(Icons.Rounded.Undo, contentDescription = stringResource(R.string.editor_undo_cd))
                    }
                    Text(stringResource(R.string.eraser_title), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.common_apply_cd))
                    }
                }

                // Interactive Mask Drawing Pad
                var activePoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .pointerInput(brushSize, brushOpacity, brushHardness, isRestoreBrush, clip.eraserMask) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    activePoints = listOf(NormalizedPoint(start.x / size.width, start.y / size.height))
                                },
                                onDragEnd = {
                                    if (activePoints.isNotEmpty()) {
                                        val stroke = EraserStroke(
                                            points = activePoints,
                                            size = brushSize,
                                            opacity = brushOpacity,
                                            hardness = brushHardness,
                                            isRestore = isRestoreBrush
                                        )
                                        onUpdateClip(
                                            clip.copy(
                                                eraserMask = clip.eraserMask.copy(
                                                    enabled = true,
                                                    strokes = clip.eraserMask.strokes + stroke
                                                )
                                            )
                                        )
                                    }
                                    activePoints = emptyList()
                                }
                            ) { change, _ ->
                                change.consume()
                                activePoints = activePoints + NormalizedPoint(
                                    (change.position.x / size.width).coerceIn(0f, 1f),
                                    (change.position.y / size.height).coerceIn(0f, 1f)
                                )
                            }
                        }
                ) {
                    val eraseColor = MaterialTheme.colorScheme.tertiary
                    val restoreColor = MaterialTheme.colorScheme.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val allStrokes = clip.eraserMask.strokes + if (activePoints.isNotEmpty()) {
                            listOf(EraserStroke(activePoints, brushSize, brushOpacity, brushHardness, isRestoreBrush))
                        } else emptyList()

                        allStrokes.forEach { stroke ->
                            if (stroke.points.size >= 2) {
                                val path = Path().apply {
                                    moveTo(stroke.points.first().x * size.width, stroke.points.first().y * size.height)
                                    stroke.points.drop(1).forEach { pt ->
                                        lineTo(pt.x * size.width, pt.y * size.height)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = (if (stroke.isRestore) restoreColor else eraseColor).copy(alpha = (stroke.opacity / 100f).coerceIn(0.15f, 1f)),
                                    style = Stroke(width = (stroke.size * 0.4f).coerceIn(6f, 48f), cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                MaskSliderRow(stringResource(R.string.eraser_size), brushSize, 10f..120f) { brushSize = it }
                MaskSliderRow(stringResource(R.string.opacity_title), brushOpacity, 10f..100f) { brushOpacity = it }
                MaskSliderRow(stringResource(R.string.eraser_hardness), brushHardness, 0f..100f) { brushHardness = it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FilterChip(
                        selected = isRestoreBrush,
                        onClick = { isRestoreBrush = true },
                        label = { Text(stringResource(R.string.eraser_restore)) }
                    )
                    FilterChip(
                        selected = !isRestoreBrush,
                        onClick = { isRestoreBrush = false },
                        label = { Text(stringResource(R.string.eraser_erase)) }
                    )
                    FilterChip(
                        selected = clip.eraserMask.inverted,
                        onClick = {
                            onUpdateClip(
                                clip.copy(
                                    eraserMask = clip.eraserMask.copy(
                                        enabled = true,
                                        inverted = !clip.eraserMask.inverted
                                    )
                                )
                            )
                        },
                        label = { Text(stringResource(R.string.eraser_invert)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MaskSliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(68.dp))
        Slider(value = value, onValueChange = onValueChange, valueRange = range, modifier = Modifier.weight(1f))
        Text("${value.roundToInt()}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(34.dp))
    }
}

@Composable
fun PanelHeaderRow(
    title: String,
    enabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onReset) {
            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.common_reset))
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onApply) {
                Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.common_apply_cd))
            }
            ShavPillToggle(checked = enabled, onCheckedChange = onToggleEnabled)
        }
    }
}

@Composable
private fun SmallActionLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
