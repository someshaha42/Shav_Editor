package com.example.ui.editor

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AspectRatioOption
import com.example.data.model.CanvasBackgroundSpec
import com.example.data.model.CanvasBackgroundType
import com.example.data.model.ClipType
import com.example.data.model.ExportMode
import com.example.data.model.ExportProgressState
import com.example.data.model.TimelineClip
import com.example.data.model.TrackType
import com.example.data.model.VideoProject
import com.example.data.timeline.TimelineEngine
import com.example.ui.components.EditorToolButton
import com.example.viewmodel.EditorToolPanel
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.EditorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    state: EditorUiState,
    exportState: ExportProgressState,
    widthSizeClass: WindowWidthSizeClass,
    viewModel: EditorViewModel,
    onNavigateBack: () -> Unit
) {
    val project = state.project ?: return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showExitDialog by remember { mutableStateOf(false) }
    var showAspectMenu by remember { mutableStateOf(false) }
    var pendingRelinkClipId by remember { mutableStateOf<String?>(null) }
    var isReplaceMode by remember { mutableStateOf(false) }

    // Notifications permission launcher for Android 13+ background exports
    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Export runs cleanly either way */ }

    // Android Photo Picker for Video / Image / All
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val relinkId = pendingRelinkClipId
            pendingRelinkClipId = null
            if (isReplaceMode && relinkId != null) {
                isReplaceMode = false
                viewModel.importMediaUris(listOf(uris.first()), relinkClipId = relinkId)
            } else {
                viewModel.importMediaUris(uris, targetTrackType = state.pendingAddTargetTrack, relinkClipId = relinkId)
            }
        }
    }

    val singleImageBgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.updateProjectSettings {
                it.copy(
                    backgroundSpec = CanvasBackgroundSpec(
                        type = CanvasBackgroundType.IMAGE,
                        imageUri = uri.toString()
                    )
                )
            }
        }
    }

    // Native refresh-rate (60Hz / 120Hz / 144Hz) frame-paced playback clock
    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (state.isPlaying) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaUs = (frameNanos - lastNanos) / 1000L
                    val current = viewModel.editorState.value.project ?: return@withFrameNanos
                    val nextUs = current.playheadUs + deltaUs
                    if (nextUs >= current.totalDurationUs) {
                        viewModel.seekPlayheadUs(0L)
                        viewModel.setPlaying(false)
                    } else {
                        viewModel.seekPlayheadUs(nextUs)
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler {
        when {
            state.isFullscreenPreview -> viewModel.toggleFullscreenPreview()
            state.activeToolPanel != EditorToolPanel.NONE -> viewModel.setToolPanel(EditorToolPanel.NONE)
            else -> showExitDialog = true
        }
    }

    fun launchMediaPicker(mimeFilter: String, targetTrack: TrackType, relinkId: String? = null, replace: Boolean = false) {
        pendingRelinkClipId = relinkId
        isReplaceMode = replace
        viewModel.setPendingAddTargetTargetSafe(targetTrack)
        val type = when {
            mimeFilter.startsWith("video/") -> ActivityResultContracts.PickVisualMedia.VideoOnly
            mimeFilter.startsWith("image/") -> ActivityResultContracts.PickVisualMedia.ImageOnly
            else -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
        }
        photoPickerLauncher.launch(PickVisualMediaRequest(type))
    }

    val selectedClip = state.selectedClip
    val isWideLayout = widthSizeClass != WindowWidthSizeClass.Compact

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            if (!state.isFullscreenPreview) {
                EditorTopBar(
                    project = project,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    activePanel = state.activeToolPanel,
                    showAspectMenu = showAspectMenu,
                    onBack = { showExitDialog = true },
                    onToggleZoom = { viewModel.setToolPanel(EditorToolPanel.CANVAS_ZOOM) },
                    onToggleVolume = { viewModel.setToolPanel(EditorToolPanel.VOLUME) },
                    onToggleAspectMenu = { showAspectMenu = !showAspectMenu },
                    onSelectAspectRatio = { ratio ->
                        showAspectMenu = false
                        viewModel.updateProjectSettings { it.copy(aspectRatio = ratio) }
                    },
                    onToggleGroup = { viewModel.setToolPanel(EditorToolPanel.GROUP_MASKING) },
                    onUndo = { viewModel.undo() },
                    onRedo = { viewModel.redo() },
                    onOpenExport = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        viewModel.setToolPanel(EditorToolPanel.EXPORT)
                    }
                )
            }

            if (isWideLayout && !state.isFullscreenPreview) {
                // Tablet / Landscape Split Layout (page_001, page_002, page_003)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    PreviewCanvas(
                        project = project,
                        selectedClipId = state.selectedClipId,
                        isPlaying = state.isPlaying,
                        isFullscreen = state.isFullscreenPreview,
                        activeToolPanel = state.activeToolPanel,
                        onToggleFullscreen = { viewModel.toggleFullscreenPreview() },
                        onSelectClip = { viewModel.selectClip(it) },
                        onRelinkClip = { clipId -> launchMediaPicker("*/*", TrackType.VIDEO_MAIN, relinkId = clipId) },
                        onUpdateClipTransform = { id, ox, oy, sc, rot ->
                            viewModel.updateClipTransformFromGesture(id, ox, oy, sc, rot)
                        },
                        onUpdatePerspective = { persp ->
                            viewModel.updateSelectedClip(recordUndo = false) { it.copy(perspective = persp) }
                        },
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .padding(8.dp)
                    )

                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                    ) {
                        QuickClipActionStrip(
                            selectedClip = selectedClip,
                            isPlaying = state.isPlaying,
                            onDuplicate = { viewModel.duplicateSelectedClip() },
                            onFlipH = { viewModel.flipSelectedClip(true) },
                            onFlipV = { viewModel.flipSelectedClip(false) },
                            onDelete = { viewModel.deleteSelectedClip() },
                            onTogglePlay = { viewModel.togglePlayPause() },
                            onSplit = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.splitSelectedClip()
                            },
                            onKeyframe = { viewModel.addKeyframeOnSelectedClip() },
                            onCurve = { viewModel.setToolPanel(EditorToolPanel.CURVE) }
                        )

                        ActiveToolOverlaySlot(
                            state = state,
                            project = project,
                            selectedClip = selectedClip,
                            viewModel = viewModel,
                            onPickMedia = { mime, track, relinkId, replace ->
                                launchMediaPicker(mime, track, relinkId, replace)
                            },
                            onPickBgImage = {
                                singleImageBgLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )

                        TimelineWorkspace(
                            project = project,
                            selectedClipId = state.selectedClipId,
                            pxPerSec = state.timelineZoomPxPerSec,
                            onPxPerSecChange = { viewModel.setTimelineZoom(it) },
                            onSeekUs = { viewModel.seekPlayheadUs(it) },
                            onSelectClip = { viewModel.selectClip(it) },
                            onRelinkClip = { clipId -> launchMediaPicker("*/*", TrackType.VIDEO_MAIN, relinkId = clipId) },
                            onOpenAddMenu = { viewModel.setToolPanel(EditorToolPanel.ADD_MENU) },
                            onToggleTrackLock = { viewModel.toggleTrackLock(it) },
                            onTrimClip = { id, isStart, deltaUs -> viewModel.trimClip(id, isStart, deltaUs) },
                            onMoveClipHorizontally = { id, deltaUs -> viewModel.moveClipHorizontally(id, deltaUs) },
                            onOpenAudioTool = { panel -> viewModel.setToolPanel(panel) },
                            onExtractAudioForClip = { clip -> viewModel.extractAudioFromVideoClips(listOf(clip)) },
                            modifier = Modifier.weight(1f)
                        )

                        BottomToolStrip(
                            selectedClip = selectedClip,
                            activePanel = state.activeToolPanel,
                            onReplace = {
                                selectedClip?.let { launchMediaPicker("*/*", TrackType.VIDEO_MAIN, relinkId = it.id, replace = true) }
                            },
                            onSelectPanel = { viewModel.setToolPanel(it) }
                        )
                    }
                }
            } else {
                // Portrait Adaptive Layout (page_018, page_029)
                PreviewCanvas(
                    project = project,
                    selectedClipId = state.selectedClipId,
                    isPlaying = state.isPlaying,
                    isFullscreen = state.isFullscreenPreview,
                    activeToolPanel = state.activeToolPanel,
                    onToggleFullscreen = { viewModel.toggleFullscreenPreview() },
                    onSelectClip = { viewModel.selectClip(it) },
                    onRelinkClip = { clipId -> launchMediaPicker("*/*", TrackType.VIDEO_MAIN, relinkId = clipId) },
                    onUpdateClipTransform = { id, ox, oy, sc, rot ->
                        viewModel.updateClipTransformFromGesture(id, ox, oy, sc, rot)
                    },
                    onUpdatePerspective = { persp ->
                        viewModel.updateSelectedClip(recordUndo = false) { it.copy(perspective = persp) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (state.isFullscreenPreview) 1f else 0.44f)
                )

                if (!state.isFullscreenPreview) {
                    QuickClipActionStrip(
                        selectedClip = selectedClip,
                        isPlaying = state.isPlaying,
                        onDuplicate = { viewModel.duplicateSelectedClip() },
                        onFlipH = { viewModel.flipSelectedClip(true) },
                        onFlipV = { viewModel.flipSelectedClip(false) },
                        onDelete = { viewModel.deleteSelectedClip() },
                        onTogglePlay = { viewModel.togglePlayPause() },
                        onSplit = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.splitSelectedClip()
                        },
                        onKeyframe = { viewModel.addKeyframeOnSelectedClip() },
                        onCurve = { viewModel.setToolPanel(EditorToolPanel.CURVE) }
                    )

                    ActiveToolOverlaySlot(
                        state = state,
                        project = project,
                        selectedClip = selectedClip,
                        viewModel = viewModel,
                        onPickMedia = { mime, track, relinkId, replace ->
                            launchMediaPicker(mime, track, relinkId, replace)
                        },
                        onPickBgImage = {
                            singleImageBgLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )

                    TimelineWorkspace(
                        project = project,
                        selectedClipId = state.selectedClipId,
                        pxPerSec = state.timelineZoomPxPerSec,
                        onPxPerSecChange = { viewModel.setTimelineZoom(it) },
                        onSeekUs = { viewModel.seekPlayheadUs(it) },
                        onSelectClip = { viewModel.selectClip(it) },
                        onRelinkClip = { clipId -> launchMediaPicker("*/*", TrackType.VIDEO_MAIN, relinkId = clipId) },
                        onOpenAddMenu = { viewModel.setToolPanel(EditorToolPanel.ADD_MENU) },
                        onToggleTrackLock = { viewModel.toggleTrackLock(it) },
                        onTrimClip = { id, isStart, deltaUs -> viewModel.trimClip(id, isStart, deltaUs) },
                        onMoveClipHorizontally = { id, deltaUs -> viewModel.moveClipHorizontally(id, deltaUs) },
                        onOpenAudioTool = { panel -> viewModel.setToolPanel(panel) },
                        onExtractAudioForClip = { clip -> viewModel.extractAudioFromVideoClips(listOf(clip)) },
                        modifier = Modifier.weight(0.42f)
                    )

                    BottomToolStrip(
                        selectedClip = selectedClip,
                        activePanel = state.activeToolPanel,
                        onReplace = {
                            selectedClip?.let { launchMediaPicker("*/*", TrackType.VIDEO_MAIN, relinkId = it.id, replace = true) }
                        },
                        onSelectPanel = { viewModel.setToolPanel(it) }
                    )
                }
            }
        }
    }

    if (state.activeToolPanel == EditorToolPanel.EXPORT) {
        ModalBottomSheet(
            onDismissRequest = {
                viewModel.resetExportState()
                viewModel.setToolPanel(EditorToolPanel.NONE)
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            ExportSheetContent(
                project = project,
                exportState = exportState,
                freeBytes = viewModel.availableStorageBytes(),
                onStartExport = { cfg -> viewModel.startExport(cfg) },
                onPauseResume = { viewModel.pauseOrResumeExport() },
                onCancel = { viewModel.cancelExport() },
                onDone = {
                    viewModel.resetExportState()
                    viewModel.setToolPanel(EditorToolPanel.NONE)
                }
            )
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(stringResource(R.string.editor_exit_title)) },
            text = { Text(stringResource(R.string.editor_exit_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    onNavigateBack()
                }) {
                    Text(stringResource(R.string.editor_exit_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text(stringResource(R.string.editor_exit_cancel))
                }
            }
        )
    }
}

private fun EditorViewModel.setPendingAddTargetTargetSafe(trackType: TrackType) {
    setPendingAddTargetTrack(trackType)
}

@Composable
private fun EditorTopBar(
    project: VideoProject,
    canUndo: Boolean,
    canRedo: Boolean,
    activePanel: EditorToolPanel,
    showAspectMenu: Boolean,
    onBack: () -> Unit,
    onToggleZoom: () -> Unit,
    onToggleVolume: () -> Unit,
    onToggleAspectMenu: () -> Unit,
    onSelectAspectRatio: (AspectRatioOption) -> Unit,
    onToggleGroup: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenExport: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.editor_back_cd))
        }

        IconButton(onClick = onToggleZoom) {
            Icon(
                Icons.Rounded.ZoomIn,
                contentDescription = stringResource(R.string.editor_zoom_cd),
                tint = if (activePanel == EditorToolPanel.CANVAS_ZOOM) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }

        IconButton(onClick = onToggleVolume) {
            Icon(
                Icons.Rounded.VolumeUp,
                contentDescription = stringResource(R.string.editor_volume_cd),
                tint = if (activePanel == EditorToolPanel.VOLUME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }

        Box {
            Surface(
                onClick = onToggleAspectMenu,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.height(40.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    Text(project.aspectRatio.label, style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.Rounded.ExpandMore, contentDescription = stringResource(R.string.editor_aspect_cd), modifier = Modifier.size(16.dp))
                }
            }
            DropdownMenu(expanded = showAspectMenu, onDismissRequest = onToggleAspectMenu) {
                AspectRatioOption.entries.forEach { ratio ->
                    DropdownMenuItem(
                        text = { Text(ratio.label) },
                        onClick = { onSelectAspectRatio(ratio) }
                    )
                }
            }
        }

        IconButton(onClick = onToggleGroup) {
            Icon(
                Icons.Rounded.Link,
                contentDescription = stringResource(R.string.editor_group),
                tint = if (activePanel == EditorToolPanel.GROUP_MASKING) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }

        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.editor_undo_cd))
        }

        IconButton(onClick = onRedo, enabled = canRedo) {
            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = stringResource(R.string.editor_redo_cd))
        }

        Surface(
            onClick = onOpenExport,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("editor_export_button")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.editor_export_cd), modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun QuickClipActionStrip(
    selectedClip: TimelineClip?,
    isPlaying: Boolean,
    onDuplicate: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onDelete: () -> Unit,
    onTogglePlay: () -> Unit,
    onSplit: () -> Unit,
    onKeyframe: () -> Unit,
    onCurve: () -> Unit
) {
    val hasClip = selectedClip != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        EditorToolButton(Icons.Rounded.ContentCopy, stringResource(R.string.action_duplicate), enabled = hasClip, onClick = onDuplicate)
        EditorToolButton(Icons.Rounded.Flip, stringResource(R.string.action_flip_h), enabled = hasClip, onClick = onFlipH)
        EditorToolButton(Icons.Rounded.Flip, stringResource(R.string.action_flip_v), enabled = hasClip, onClick = onFlipV)
        EditorToolButton(Icons.Rounded.Delete, stringResource(R.string.action_delete), enabled = hasClip, onClick = onDelete)
        EditorToolButton(
            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            label = stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
            selected = isPlaying,
            onClick = onTogglePlay,
            modifier = Modifier.testTag("editor_play_pause_button")
        )
        EditorToolButton(Icons.Rounded.ContentCut, stringResource(R.string.action_split), enabled = hasClip, onClick = onSplit)
        EditorToolButton(Icons.Rounded.Diamond, stringResource(R.string.action_keyframe), enabled = hasClip, onClick = onKeyframe)
        EditorToolButton(Icons.Rounded.Timeline, stringResource(R.string.action_curve), enabled = hasClip, onClick = onCurve)
    }
}

@Composable
private fun BottomToolStrip(
    selectedClip: TimelineClip?,
    activePanel: EditorToolPanel,
    onReplace: () -> Unit,
    onSelectPanel: (EditorToolPanel) -> Unit
) {
    val hasClip = selectedClip != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        EditorToolButton(Icons.Rounded.SwapHoriz, stringResource(R.string.tool_replace), enabled = hasClip, onClick = onReplace)
        if (selectedClip?.type == ClipType.TEXT) {
            EditorToolButton(
                Icons.Rounded.Edit,
                stringResource(R.string.tool_edit_text),
                selected = activePanel == EditorToolPanel.TEXT_EDIT,
                onClick = { onSelectPanel(EditorToolPanel.TEXT_EDIT) }
            )
        }
        EditorToolButton(
            Icons.Rounded.Crop,
            stringResource(R.string.tool_crop),
            selected = activePanel == EditorToolPanel.CROP,
            enabled = hasClip,
            onClick = { onSelectPanel(EditorToolPanel.CROP) }
        )
        EditorToolButton(
            Icons.Rounded.AutoFixHigh,
            stringResource(R.string.tool_eraser),
            selected = activePanel == EditorToolPanel.ERASER,
            enabled = hasClip,
            onClick = { onSelectPanel(EditorToolPanel.ERASER) }
        )
        EditorToolButton(
            Icons.Rounded.Opacity,
            stringResource(R.string.tool_opacity),
            selected = activePanel == EditorToolPanel.OPACITY,
            enabled = hasClip,
            onClick = { onSelectPanel(EditorToolPanel.OPACITY) }
        )
        EditorToolButton(
            Icons.Rounded.Speed,
            stringResource(R.string.tool_speed),
            selected = activePanel == EditorToolPanel.SPEED,
            enabled = hasClip,
            onClick = { onSelectPanel(EditorToolPanel.SPEED) }
        )
        EditorToolButton(
            Icons.Rounded.Wallpaper,
            stringResource(R.string.tool_background),
            selected = activePanel == EditorToolPanel.BACKGROUND,
            onClick = { onSelectPanel(EditorToolPanel.BACKGROUND) }
        )
        EditorToolButton(
            Icons.Rounded.Layers,
            stringResource(R.string.tool_blend),
            selected = activePanel == EditorToolPanel.BLEND,
            enabled = hasClip,
            onClick = { onSelectPanel(EditorToolPanel.BLEND) }
        )
        EditorToolButton(
            Icons.Rounded.Transform,
            stringResource(R.string.tool_perception),
            selected = activePanel == EditorToolPanel.PERSPECTIVE,
            enabled = hasClip,
            onClick = { onSelectPanel(EditorToolPanel.PERSPECTIVE) }
        )
        EditorToolButton(
            Icons.Rounded.Equalizer,
            stringResource(R.string.tool_eq),
            selected = activePanel == EditorToolPanel.EQUALIZER,
            enabled = hasClip,
            onClick = { onSelectPanel(EditorToolPanel.EQUALIZER) }
        )
        EditorToolButton(
            Icons.Rounded.AutoAwesome,
            stringResource(R.string.tool_fx),
            selected = activePanel == EditorToolPanel.AUDIO_FX,
            enabled = hasClip,
            onClick = { onSelectPanel(EditorToolPanel.AUDIO_FX) }
        )
    }
}

@Composable
private fun ActiveToolOverlaySlot(
    state: EditorUiState,
    project: VideoProject,
    selectedClip: TimelineClip?,
    viewModel: EditorViewModel,
    onPickMedia: (mimeFilter: String, track: TrackType, relinkId: String?, replace: Boolean) -> Unit,
    onPickBgImage: () -> Unit
) {
    AnimatedVisibility(visible = state.activeToolPanel != EditorToolPanel.NONE && state.activeToolPanel != EditorToolPanel.EXPORT) {
        when (state.activeToolPanel) {
            EditorToolPanel.CANVAS_ZOOM -> CanvasZoomPanel(
                project = project,
                selectedClip = selectedClip,
                onAlignLeft = {
                    viewModel.updateSelectedClip { it.copy(offsetX = -0.35f) }
                },
                onAlignRight = {
                    viewModel.updateSelectedClip { it.copy(offsetX = 0.35f) }
                },
                onFlipH = { viewModel.flipSelectedClip(true) },
                onFlipV = { viewModel.flipSelectedClip(false) },
                onResetZoom = { viewModel.updateProjectSettings { it.copy(canvasZoom = 1f) } },
                onToggleSnap = { snap -> viewModel.updateProjectSettings(recordUndo = false) { it.copy(snapEnabled = snap) } },
                onZoomChange = { zoom -> viewModel.updateProjectSettings(recordUndo = false) { it.copy(canvasZoom = zoom) } },
                onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
            )

            EditorToolPanel.VOLUME -> VolumePanel(
                volume = selectedClip?.volume ?: project.masterVolume,
                onVolumeChange = { vol ->
                    if (selectedClip != null) {
                        viewModel.updateSelectedClip(recordUndo = false) { it.copy(volume = vol) }
                    } else {
                        viewModel.updateProjectSettings(recordUndo = false) { it.copy(masterVolume = vol) }
                    }
                },
                onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
            )

            EditorToolPanel.GROUP_MASKING -> GroupMaskingPanel(
                project = project,
                multiSelectedIds = state.multiSelectedClipIds,
                onToggleClipSelection = { viewModel.toggleMultiSelectClip(it) },
                onMergeToGroup = { masking -> viewModel.mergeMultiSelectedToGroup(masking) },
                onReorderTrack = { trackId, moveUp ->
                    viewModel.updateProjectSettings { TimelineEngine.reorderTrackOrder(it, trackId, moveUp) }
                },
                onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
            )

            EditorToolPanel.ADD_MENU -> AddLayerMenuPanel(
                onPickMainMedia = { mime -> onPickMedia(mime, TrackType.VIDEO_MAIN, null, false) },
                onPickPipMedia = { mime -> onPickMedia(mime, TrackType.IMAGE_PIP, null, false) },
                onAddColorLayer = { track ->
                    viewModel.setPendingAddTargetTrack(track)
                    viewModel.setToolPanel(EditorToolPanel.COLOR_PICKER)
                },
                onOpenMusicImport = {
                    viewModel.refreshAudioLibrary()
                    viewModel.setToolPanel(EditorToolPanel.MUSIC_IMPORT)
                },
                onOpenVoiceRecord = { viewModel.setToolPanel(EditorToolPanel.RECORD_VOICE) },
                onAddTextLayer = { viewModel.addTextClip() },
                onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
            )

            EditorToolPanel.OPACITY -> selectedClip?.let { clip ->
                OpacityPanel(
                    clip = clip,
                    onUpdate = { opacity, enabled ->
                        viewModel.updateSelectedClip(recordUndo = false) { it.copy(opacity = opacity, opacityEnabled = enabled) }
                    },
                    onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
                )
            }

            EditorToolPanel.SPEED, EditorToolPanel.CURVE -> selectedClip?.let { clip ->
                SpeedAndCurvePanel(
                    clip = clip,
                    initialCurveMode = state.activeToolPanel == EditorToolPanel.CURVE,
                    onUpdateClip = { updated -> viewModel.updateSelectedClip(recordUndo = false) { updated } },
                    onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
                )
            }

            EditorToolPanel.PERSPECTIVE -> selectedClip?.let { clip ->
                PerspectivePanel(
                    perspective = clip.perspective,
                    onUpdate = { persp -> viewModel.updateSelectedClip(recordUndo = false) { it.copy(perspective = persp) } },
                    onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
                )
            }

            EditorToolPanel.BACKGROUND -> CanvasBackgroundPanel(
                spec = project.backgroundSpec,
                discoveredBackgrounds = state.discoveredBackgrounds,
                onUpdate = { spec -> viewModel.updateProjectSettings { it.copy(backgroundSpec = spec) } },
                onPickImage = onPickBgImage,
                onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
            )

            EditorToolPanel.BLEND -> selectedClip?.let { clip ->
                BlendModePanel(
                    clip = clip,
                    onUpdate = { updated -> viewModel.updateSelectedClip(recordUndo = false) { updated } },
                    onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
                )
            }

            EditorToolPanel.CROP, EditorToolPanel.ERASER -> selectedClip?.let { clip ->
                CropAndEraserPanel(
                    clip = clip,
                    initialEraserMode = state.activeToolPanel == EditorToolPanel.ERASER,
                    onUpdateClip = { updated -> viewModel.updateSelectedClip(recordUndo = false) { updated } },
                    onDirectSaveFrame = {
                        viewModel.startExport(
                            com.example.data.model.ExportConfig(
                                projectId = project.id,
                                mode = ExportMode.FRAME_PNG
                            )
                        )
                    },
                    onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
                )
            }

            EditorToolPanel.TEXT_EDIT -> selectedClip?.let { clip ->
                TextEditorPanel(
                    clip = clip,
                    discoveredFonts = state.discoveredFonts,
                    importedFontPaths = state.importedFontPaths,
                    recentFonts = state.recentFonts,
                    onUpdateText = { spec, label ->
                        viewModel.updateSelectedClip(recordUndo = false) { it.copy(textOverlay = spec, label = label) }
                    },
                    onImportFontUri = { uri -> viewModel.importCustomFont(uri) },
                    onRecordRecentFont = { font -> viewModel.recordRecentFont(font) },
                    onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
                )
            }

            EditorToolPanel.COLOR_PICKER -> ColorGeneratorPanel(
                onImportColor = { spec -> viewModel.addColorClip(spec) },
                onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
            )

            EditorToolPanel.MUSIC_IMPORT -> MusicImportPanel(
                tracks = state.localAudioTracks,
                projectVideoClips = project.clips.filter { it.type == ClipType.VIDEO && !it.sourceUri.isNullOrBlank() },
                onToggleFavorite = { viewModel.toggleFavoriteAudio(it) },
                onAddTrack = { viewModel.addAudioTrackToTimeline(it) },
                onImportAudioFileUri = { uri -> viewModel.importMediaUris(listOf(uri), TrackType.AUDIO) },
                onExtractFromVideos = { clips -> viewModel.extractAudioFromVideoClips(clips) },
                onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
            )

            EditorToolPanel.RECORD_VOICE -> RecordVoicePanel(
                recorderService = viewModel.audioRecorder,
                onApplyRecording = { file -> viewModel.addRecordedVoiceover(file) },
                onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
            )

            EditorToolPanel.EQUALIZER -> selectedClip?.let { clip ->
                EqualizerPanel(
                    eq = clip.equalizer,
                    onUpdate = { eq -> viewModel.updateSelectedClip(recordUndo = false) { it.copy(equalizer = eq) } },
                    onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
                )
            }

            EditorToolPanel.AUDIO_FX -> selectedClip?.let { clip ->
                AudioFxPanel(
                    fx = clip.audioFx,
                    onUpdate = { fx -> viewModel.updateSelectedClip(recordUndo = false) { it.copy(audioFx = fx) } },
                    onClose = { viewModel.setToolPanel(EditorToolPanel.NONE) }
                )
            }

            else -> Unit
        }
    }
}
