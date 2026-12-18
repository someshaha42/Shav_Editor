package com.example.ui.editor

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.BlendModeOption
import com.example.data.model.CanvasBackgroundSpec
import com.example.data.model.CanvasBackgroundType
import com.example.data.model.ClipType
import com.example.data.model.ColorClipMode
import com.example.data.model.PerspectiveTransform
import com.example.data.model.TextAlignOption
import com.example.data.model.TextCaseMode
import com.example.data.model.TimelineClip
import com.example.data.model.VideoProject
import com.example.data.timeline.TimelineEngine
import com.example.service.AssetDiscoveryService
import com.example.service.ThumbnailService
import com.example.ui.theme.LocalShavColors
import com.example.viewmodel.EditorToolPanel
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun PreviewCanvas(
    project: VideoProject,
    selectedClipId: String?,
    isPlaying: Boolean,
    isFullscreen: Boolean,
    activeToolPanel: EditorToolPanel,
    onToggleFullscreen: () -> Unit,
    onSelectClip: (String) -> Unit,
    onRelinkClip: (String) -> Unit,
    onUpdateClipTransform: (clipId: String, offsetX: Float, offsetY: Float, scale: Float, rotationDeg: Float) -> Unit,
    onUpdatePerspective: (PerspectiveTransform) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val shavColors = LocalShavColors.current

    // Section 20: Screen-On ONLY during active foreground video preview playback
    DisposableEffect(isPlaying) {
        val window = (context as? Activity)?.window
        if (isPlaying) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val activeClips = remember(project.clips, project.playheadUs, project.tracks) {
        TimelineEngine.activeClipsAt(project, project.playheadUs)
    }

    val activeVideoClip = remember(activeClips) {
        activeClips.lastOrNull { it.type == ClipType.VIDEO && !it.sourceMissing && !it.sourceUri.isNullOrBlank() }
    }

    val exoPlayer = remember {
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttrs, true)
            .setSeekParameters(SeekParameters.EXACT)
            .build()
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    LaunchedEffect(activeVideoClip?.id, activeVideoClip?.sourceUri) {
        val uriStr = activeVideoClip?.sourceUri
        if (uriStr != null) {
            val currentTag = exoPlayer.currentMediaItem?.mediaId
            if (currentTag != activeVideoClip.id) {
                val item = MediaItem.Builder()
                    .setMediaId(activeVideoClip.id)
                    .setUri(Uri.parse(uriStr))
                    .build()
                exoPlayer.setMediaItem(item)
                exoPlayer.prepare()
            }
        } else {
            exoPlayer.pause()
            exoPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(activeVideoClip?.id, project.playheadUs, isPlaying, project.masterVolume, activeVideoClip?.volume, activeVideoClip?.speed) {
        val clip = activeVideoClip ?: return@LaunchedEffect
        exoPlayer.volume = (project.masterVolume * clip.volume).coerceIn(0f, 1f)
        exoPlayer.setPlaybackSpeed(clip.speed.coerceIn(0.25f, 5f))
        val targetPosMs = (((project.playheadUs - clip.startTimeUs).toFloat() * clip.speed).toLong() + clip.sourceTrimStartUs)
            .coerceAtLeast(0L) / 1000L
        if (!isPlaying || abs(exoPlayer.currentPosition - targetPosMs) > 220L) {
            exoPlayer.seekTo(targetPosMs)
        }
        exoPlayer.playWhenReady = isPlaying
    }

    var isShowingCenterSnapX by remember { mutableStateOf(false) }
    var isShowingCenterSnapY by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        contentAlignment = Alignment.Center
    ) {
        val targetRatio = project.aspectRatio.asFloat().coerceIn(0.35f, 2.4f)
        val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 1f
        val viewportModifier = if (containerRatio > targetRatio) {
            Modifier.fillMaxHeight().aspectRatio(targetRatio)
        } else {
            Modifier.fillMaxWidth().aspectRatio(targetRatio)
        }

        Box(
            modifier = viewportModifier
                .clip(RoundedCornerShape(10.dp))
                .clipToBounds()
                .graphicsLayer {
                    scaleX = project.canvasZoom
                    scaleY = project.canvasZoom
                }
        ) {
            CanvasBackgroundLayer(spec = project.backgroundSpec)

            activeClips.forEach { clip ->
                if (clip.type == ClipType.AUDIO) return@forEach
                val interp = TimelineEngine.interpolateClipVisuals(clip, project.playheadUs)
                val isSelected = clip.id == selectedClipId

                val composeBlend = mapBlendMode(clip.blendMode)
                val invertMatrix = if (clip.blendInvert) {
                    ColorFilter.colorMatrix(
                        ColorMatrix(
                            floatArrayOf(
                                -1f, 0f, 0f, 0f, 255f,
                                0f, -1f, 0f, 0f, 255f,
                                0f, 0f, -1f, 0f, 255f,
                                0f, 0f, 0f, 1f, 0f
                            )
                        )
                    )
                } else null

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = interp.opacity.coerceIn(0f, 1f)
                            scaleX = interp.scale * (if (clip.flipHorizontal) -1f else 1f)
                            scaleY = interp.scale * (if (clip.flipVertical) -1f else 1f)
                            rotationZ = interp.rotationDeg
                            translationX = interp.offsetX * 260f
                            translationY = interp.offsetY * 260f
                        }
                        .pointerInput(clip.id, activeToolPanel) {
                            if (activeToolPanel == EditorToolPanel.PERSPECTIVE && isSelected) return@pointerInput
                            detectTransformGestures { _, pan, zoom, rotation ->
                                onSelectClip(clip.id)
                                val nextX = (clip.offsetX + pan.x / 260f).let { x ->
                                    if (project.snapEnabled && abs(x) < 0.04f) {
                                        if (!isShowingCenterSnapX) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isShowingCenterSnapX = true
                                        0f
                                    } else {
                                        isShowingCenterSnapX = false
                                        x
                                    }
                                }
                                val nextY = (clip.offsetY + pan.y / 260f).let { y ->
                                    if (project.snapEnabled && abs(y) < 0.04f) {
                                        if (!isShowingCenterSnapY) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isShowingCenterSnapY = true
                                        0f
                                    } else {
                                        isShowingCenterSnapY = false
                                        y
                                    }
                                }
                                onUpdateClipTransform(
                                    clip.id,
                                    nextX,
                                    nextY,
                                    clip.scale * zoom,
                                    clip.rotationDeg + rotation
                                )
                            }
                        }
                ) {
                    if (clip.blendSilhouetteBg) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(clip.blendSilhouetteColorArgb))
                        )
                    }

                    when {
                        clip.sourceMissing -> {
                            Surface(
                                onClick = { onRelinkClip(clip.id) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.timeline_missing_media),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        }

                        clip.type == ClipType.VIDEO && clip.id == activeVideoClip?.id -> {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        player = exoPlayer
                                    }
                                },
                                update = { view ->
                                    if (view.player !== exoPlayer) {
                                        view.player = exoPlayer
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        clip.type == ClipType.VIDEO || clip.type == ClipType.IMAGE -> {
                            val bmp by produceState<Bitmap?>(initialValue = null, clip.sourceUri, clip.type, project.playheadUs / 500_000L) {
                                value = when {
                                    clip.sourceUri == null -> null
                                    clip.type == ClipType.IMAGE -> ThumbnailService.getImageThumbnail(context, clip.sourceUri, 1080)
                                    else -> ThumbnailService.getVideoFrameThumbnail(
                                        context,
                                        clip.sourceUri,
                                        (project.playheadUs - clip.startTimeUs + clip.sourceTrimStartUs).coerceAtLeast(0L),
                                        640,
                                        640
                                    )
                                }
                            }
                            bmp?.let { bitmap ->
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = clip.label,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = invertMatrix,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        clip.type == ClipType.COLOR -> {
                            val colorSpec = clip.colorClip
                            if (colorSpec != null) {
                                val bgModifier = if (colorSpec.mode == ColorClipMode.GRADIENT) {
                                    Modifier.background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(colorSpec.primaryColorArgb),
                                                Color(colorSpec.secondaryColorArgb)
                                            )
                                        )
                                    )
                                } else {
                                    Modifier.background(Color(colorSpec.primaryColorArgb))
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(colorSpec.opacity)
                                        .then(bgModifier)
                                )
                            }
                        }

                        clip.type == ClipType.TEXT -> {
                            val spec = clip.textOverlay
                            if (spec != null) {
                                val formattedText = when (spec.caseMode) {
                                    TextCaseMode.UPPER -> spec.text.uppercase()
                                    TextCaseMode.LOWER -> spec.text.lowercase()
                                    TextCaseMode.TITLE -> spec.text
                                }
                                val customTypeface = remember(spec.fontAssetPath) {
                                    spec.fontAssetPath?.let { AssetDiscoveryService(context).loadTypefaceFromAssetOrFile(it) }
                                }
                                val fontFamily = when {
                                    customTypeface != null -> FontFamily(customTypeface)
                                    spec.fontName == "Serif" -> FontFamily.Serif
                                    spec.fontName == "Monospace" -> FontFamily.Monospace
                                    else -> FontFamily.SansSerif
                                }
                                val align = when (spec.alignment) {
                                    TextAlignOption.LEFT -> TextAlign.Start
                                    TextAlignOption.CENTER -> TextAlign.Center
                                    TextAlignOption.RIGHT -> TextAlign.End
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    1.5.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(8.dp)
                                                )
                                            } else Modifier
                                        )
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = formattedText,
                                        color = Color(spec.colorArgb),
                                        fontFamily = fontFamily,
                                        fontSize = spec.fontSizeSp.sp,
                                        fontStyle = if (spec.isItalic) FontStyle.Italic else FontStyle.Normal,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = if (spec.isUnderline) TextDecoration.Underline else TextDecoration.None,
                                        textAlign = align,
                                        lineHeight = (spec.fontSizeSp * spec.lineSpacing).sp,
                                        letterSpacing = spec.letterSpacing.sp
                                    )
                                }
                            }
                        }
                    }

                    // Selected layer outline & corner handles (page_007.jpg)
                    if (isSelected && activeToolPanel != EditorToolPanel.PERSPECTIVE && clip.type != ClipType.TEXT) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                        )
                    }
                }
            }

            // Alignment snap guides (page_007.jpg)
            if (isShowingCenterSnapX || isShowingCenterSnapY) {
                val guideColor = shavColors.snapGuideRed
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    if (isShowingCenterSnapX) {
                        drawLine(
                            color = guideColor,
                            start = Offset(size.width / 2f, 0f),
                            end = Offset(size.width / 2f, size.height),
                            strokeWidth = 2f,
                            pathEffect = dash
                        )
                    }
                    if (isShowingCenterSnapY) {
                        drawLine(
                            color = guideColor,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 2f,
                            pathEffect = dash
                        )
                    }
                }
            }

            // Interactive Corner-Pin Perspective Overlay (page_026.jpg)
            val selectedClip = activeClips.firstOrNull { it.id == selectedClipId }
            if (activeToolPanel == EditorToolPanel.PERSPECTIVE && selectedClip != null) {
                PerspectiveCornerPinOverlay(
                    perspective = selectedClip.perspective,
                    onUpdate = onUpdatePerspective
                )
            }

            // Fullscreen Toggle Button (page_001, page_009)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            ) {
                IconButton(onClick = onToggleFullscreen) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = stringResource(R.string.editor_fullscreen_cd),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun CanvasBackgroundLayer(spec: CanvasBackgroundSpec) {
    val c1 = MaterialTheme.colorScheme.surfaceContainerLow
    val c2 = MaterialTheme.colorScheme.surfaceContainerHigh
    when (spec.type) {
        CanvasBackgroundType.NONE -> {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = 14.dp.toPx()
                val cols = (size.width / cell).toInt() + 1
                val rows = (size.height / cell).toInt() + 1
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) c1 else c2,
                            topLeft = Offset(c * cell, r * cell),
                            size = androidx.compose.ui.geometry.Size(cell, cell)
                        )
                    }
                }
            }
        }
        CanvasBackgroundType.COLOR -> {
            Box(modifier = Modifier.fillMaxSize().background(Color(spec.primaryColorArgb)))
        }
        CanvasBackgroundType.GRADIENT -> {
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.linearGradient(
                        listOf(Color(spec.primaryColorArgb), Color(spec.secondaryColorArgb))
                    )
                )
            )
        }
        CanvasBackgroundType.BLUR -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                        )
                    )
                    .blur((spec.blurLevel.coerceIn(1, 5) * 6).dp)
            )
        }
        CanvasBackgroundType.PATTERN -> {
            val accent = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            val base = MaterialTheme.colorScheme.surfaceContainer
            Canvas(modifier = Modifier.fillMaxSize().background(base)) {
                val step = 22.dp.toPx()
                when (spec.patternIndex % 3) {
                    0 -> { // Dots
                        var y = step / 2
                        while (y < size.height) {
                            var x = step / 2
                            while (x < size.width) {
                                drawCircle(accent, radius = 3.dp.toPx(), center = Offset(x, y))
                                x += step
                            }
                            y += step
                        }
                    }
                    1 -> { // Diagonal stripes
                        var x = -size.height
                        while (x < size.width + size.height) {
                            drawLine(accent, Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 4.dp.toPx())
                            x += step
                        }
                    }
                    else -> { // Grid
                        var x = 0f
                        while (x < size.width) {
                            drawLine(accent, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5.dp.toPx())
                            x += step
                        }
                        var y = 0f
                        while (y < size.height) {
                            drawLine(accent, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx())
                            y += step
                        }
                    }
                }
            }
        }
        CanvasBackgroundType.IMAGE, CanvasBackgroundType.TEXTURE -> {
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.linearGradient(
                        listOf(Color(spec.primaryColorArgb), Color(spec.secondaryColorArgb))
                    )
                )
            )
        }
    }
}

@Composable
private fun PerspectiveCornerPinOverlay(
    perspective: PerspectiveTransform,
    onUpdate: (PerspectiveTransform) -> Unit
) {
    val lineColor = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val tl = Offset(perspective.topLeftX * size.width, perspective.topLeftY * size.height)
            val tr = Offset(perspective.topRightX * size.width, perspective.topRightY * size.height)
            val bl = Offset(perspective.bottomLeftX * size.width, perspective.bottomLeftY * size.height)
            val br = Offset(perspective.bottomRightX * size.width, perspective.bottomRightY * size.height)

            drawLine(lineColor, tl, tr, 3f)
            drawLine(lineColor, tr, br, 3f)
            drawLine(lineColor, br, bl, 3f)
            drawLine(lineColor, bl, tl, 3f)

            for (i in 1..2) {
                val f = i / 3f
                drawLine(lineColor.copy(alpha = 0.45f), Offset.lerp(tl, bl, f), Offset.lerp(tr, br, f), 1.5f)
                drawLine(lineColor.copy(alpha = 0.45f), Offset.lerp(tl, tr, f), Offset.lerp(bl, br, f), 1.5f)
            }
        }

        val handles = listOf(
            Triple(0, perspective.topLeftX, perspective.topLeftY),
            Triple(1, perspective.topRightX, perspective.topRightY),
            Triple(2, perspective.bottomLeftX, perspective.bottomLeftY),
            Triple(3, perspective.bottomRightX, perspective.bottomRightY)
        )

        handles.forEach { (idx, nx, ny) ->
            Box(
                modifier = Modifier
                    .offset { IntOffset((nx * w - 24).roundToInt(), (ny * h - 24).roundToInt()) }
                    .size(48.dp)
                    .pointerInput(idx, perspective) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val dx = drag.x / w
                            val dy = drag.y / h
                            val next = when (idx) {
                                0 -> perspective.copy(
                                    enabled = true,
                                    topLeftX = (perspective.topLeftX + dx).coerceIn(0f, 0.9f),
                                    topLeftY = (perspective.topLeftY + dy).coerceIn(0f, 0.9f)
                                )
                                1 -> perspective.copy(
                                    enabled = true,
                                    topRightX = (perspective.topRightX + dx).coerceIn(0.1f, 1f),
                                    topRightY = (perspective.topRightY + dy).coerceIn(0f, 0.9f)
                                )
                                2 -> perspective.copy(
                                    enabled = true,
                                    bottomLeftX = (perspective.bottomLeftX + dx).coerceIn(0f, 0.9f),
                                    bottomLeftY = (perspective.bottomLeftY + dy).coerceIn(0.1f, 1f)
                                )
                                else -> perspective.copy(
                                    enabled = true,
                                    bottomRightX = (perspective.bottomRightX + dx).coerceIn(0.1f, 1f),
                                    bottomRightY = (perspective.bottomRightY + dy).coerceIn(0.1f, 1f)
                                )
                            }
                            onUpdate(next)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.dp, lineColor, CircleShape)
                )
            }
        }
    }
}

private fun Offset.Companion.lerp(start: Offset, stop: Offset, fraction: Float): Offset {
    return Offset(start.x + (stop.x - start.x) * fraction, start.y + (stop.y - start.y) * fraction)
}

private fun mapBlendMode(option: BlendModeOption): BlendMode = when (option) {
    BlendModeOption.NORMAL -> BlendMode.SrcOver
    BlendModeOption.LIGHTEN -> BlendMode.Lighten
    BlendModeOption.SCREEN -> BlendMode.Screen
    BlendModeOption.DODGE -> BlendMode.ColorDodge
    BlendModeOption.DARKEN -> BlendMode.Darken
    BlendModeOption.MULTIPLY -> BlendMode.Multiply
    BlendModeOption.OVERLAY -> BlendMode.Overlay
    BlendModeOption.HARD -> BlendMode.Hardlight
    BlendModeOption.ISOLATE -> BlendMode.Plus
    BlendModeOption.CONTRAST -> BlendMode.Softlight
    BlendModeOption.DIVIDE -> BlendMode.Difference
}
