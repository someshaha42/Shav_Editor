package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ClipType
import com.example.data.model.TimelineClip
import com.example.data.model.TimelineTrack
import com.example.data.model.TrackType
import com.example.data.model.VideoProject
import com.example.data.timeline.TimelineEngine
import com.example.service.ThumbnailService
import com.example.ui.theme.LocalShavColors
import com.example.viewmodel.EditorToolPanel
import kotlin.math.roundToInt

@Composable
fun TimelineWorkspace(
    project: VideoProject,
    selectedClipId: String?,
    pxPerSec: Float,
    onPxPerSecChange: (Float) -> Unit,
    onSeekUs: (Long) -> Unit,
    onSelectClip: (String) -> Unit,
    onRelinkClip: (String) -> Unit,
    onOpenAddMenu: () -> Unit,
    onToggleTrackLock: (String) -> Unit,
    onTrimClip: (clipId: String, isStart: Boolean, deltaUs: Long) -> Unit,
    onMoveClipHorizontally: (clipId: String, deltaUs: Long) -> Unit,
    onOpenAudioTool: (EditorToolPanel) -> Unit,
    onExtractAudioForClip: (TimelineClip) -> Unit,
    modifier: Modifier = Modifier
) {
    val shavColors = LocalShavColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()
    var showAudioPopoverForClip by remember { mutableStateOf<TimelineClip?>(null) }

    val totalSec = (project.totalDurationUs / 1_000_000f).coerceAtLeast(6f) + 2f
    val timelineWidthDp = (totalSec * pxPerSec).dp
    val leftRailWidth = 74.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // Timecode Pill Row
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = shavColors.playheadCrimson
                    ) {
                        Text(
                            text = TimelineEngine.formatTimecode(project.playheadUs),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "/ ${TimelineEngine.formatTimecode(project.totalDurationUs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Contextual Audio/Video Popup Menu (page_033.jpg & page_036.jpg)
        val audioPopupClip = showAudioPopoverForClip
        if (audioPopupClip != null && audioPopupClip.id == selectedClipId) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    QuickAudioChip(Icons.Rounded.VolumeUp, stringResource(R.string.tool_volume)) {
                        showAudioPopoverForClip = null
                        onOpenAudioTool(EditorToolPanel.VOLUME)
                    }
                    if (audioPopupClip.type == ClipType.VIDEO) {
                        QuickAudioChip(Icons.Rounded.MusicNote, stringResource(R.string.tool_extract_audio)) {
                            showAudioPopoverForClip = null
                            onExtractAudioForClip(audioPopupClip)
                        }
                    }
                    QuickAudioChip(Icons.Rounded.Equalizer, stringResource(R.string.tool_eq)) {
                        showAudioPopoverForClip = null
                        onOpenAudioTool(EditorToolPanel.EQUALIZER)
                    }
                    QuickAudioChip(Icons.Rounded.AutoFixHigh, stringResource(R.string.tool_fx)) {
                        showAudioPopoverForClip = null
                        onOpenAudioTool(EditorToolPanel.AUDIO_FX)
                    }
                }
            }
        }

        // Main Multi-Track Body: Left Rail (+ & Lock icons) + Scrollable Tracks + Playhead
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(pxPerSec) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) {
                            onPxPerSecChange(pxPerSec * zoom)
                        }
                    }
                }
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Fixed Rail: Floating + Button & Track Locks
                Column(
                    modifier = Modifier
                        .width(leftRailWidth)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        onClick = onOpenAddMenu,
                        shape = CircleShape,
                        color = shavColors.playheadCrimson,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("timeline_add_layer_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.add_layer_cd),
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(verticalScroll),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        project.tracks.sortedBy { it.orderIndex }.forEach { track ->
                            TrackLockRailItem(
                                track = track,
                                onToggleLock = { onToggleTrackLock(track.id) }
                            )
                        }
                    }
                }

                // Right Scrollable Ruler + Tracks
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .horizontalScroll(horizontalScroll)
                ) {
                    Column(
                        modifier = Modifier
                            .width(timelineWidthDp)
                            .fillMaxHeight()
                    ) {
                        // Time Ruler (tap or drag to scrub playhead)
                        TimelineRuler(
                            totalSeconds = totalSec.toInt(),
                            pxPerSec = pxPerSec,
                            onSeekUs = onSeekUs,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                        )

                        // Track Lanes
                        if (project.clips.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(16.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = stringResource(R.string.timeline_empty_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(verticalScroll)
                                    .padding(top = 8.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                project.tracks.sortedBy { it.orderIndex }.forEach { track ->
                                    val trackClips = project.clips
                                        .filter { it.trackId == track.id }
                                        .sortedBy { it.startTimeUs }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .background(
                                                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f),
                                                RoundedCornerShape(8.dp)
                                            )
                                    ) {
                                        trackClips.forEach { clip ->
                                            val startPx = with(density) { ((clip.startTimeUs / 1_000_000f) * pxPerSec).dp.toPx() }
                                            val widthDp = ((clip.durationUs / 1_000_000f) * pxPerSec).dp.coerceAtLeast(44.dp)

                                            TimelineClipBlock(
                                                clip = clip,
                                                isSelected = clip.id == selectedClipId,
                                                pxPerSec = pxPerSec,
                                                widthDp = widthDp,
                                                onSelect = {
                                                    onSelectClip(clip.id)
                                                    showAudioPopoverForClip = if (
                                                        (clip.type == ClipType.AUDIO || clip.type == ClipType.VIDEO) &&
                                                        showAudioPopoverForClip?.id != clip.id
                                                    ) clip else null
                                                },
                                                onRelink = { onRelinkClip(clip.id) },
                                                onTrimStart = { deltaUs ->
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onTrimClip(clip.id, true, deltaUs)
                                                },
                                                onTrimEnd = { deltaUs ->
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onTrimClip(clip.id, false, deltaUs)
                                                },
                                                onDragHorizontally = { deltaUs ->
                                                    onMoveClipHorizontally(clip.id, deltaUs)
                                                },
                                                modifier = Modifier
                                                    .offset { IntOffset(startPx.roundToInt(), 0) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Playhead vertical white/crimson needle across all tracks
                    val playheadOffsetPx = with(density) { ((project.playheadUs / 1_000_000f) * pxPerSec).dp.toPx() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(playheadOffsetPx.roundToInt() - 2, 4) }
                            .width(4.dp)
                            .fillMaxHeight()
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Color.White)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAudioChip(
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
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun TrackLockRailItem(
    track: TimelineTrack,
    onToggleLock: () -> Unit
) {
    val shavColors = LocalShavColors.current
    val badgeColor = when (track.type) {
        TrackType.TEXT -> shavColors.trackTextAccent
        TrackType.IMAGE_PIP -> shavColors.trackImageAccent
        TrackType.VIDEO_MAIN -> MaterialTheme.colorScheme.primary
        TrackType.AUDIO -> shavColors.trackAudioAccent
    }
    val icon = when (track.type) {
        TrackType.TEXT -> Icons.Rounded.TextFields
        TrackType.IMAGE_PIP -> Icons.Rounded.Image
        TrackType.VIDEO_MAIN -> Icons.Rounded.Movie
        TrackType.AUDIO -> Icons.Rounded.Audiotrack
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(48.dp)
    ) {
        IconButton(
            onClick = onToggleLock,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (track.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = stringResource(R.string.timeline_lock_track_cd),
                tint = if (track.isLocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(badgeColor.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = track.label,
                tint = badgeColor,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun TimelineRuler(
    totalSeconds: Int,
    pxPerSec: Float,
    onSeekUs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .pointerInput(pxPerSec) {
                detectTapGestures { offset ->
                    val dpX = with(density) { offset.x.toDp().value }
                    val sec = (dpX / pxPerSec).coerceAtLeast(0f)
                    onSeekUs((sec * 1_000_000L).toLong())
                }
            }
            .pointerInput(pxPerSec) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val dpX = with(density) { change.position.x.toDp().value }
                    val sec = (dpX / pxPerSec).coerceAtLeast(0f)
                    onSeekUs((sec * 1_000_000L).toLong())
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val secPx = with(density) { pxPerSec.dp.toPx() }
            for (s in 0..totalSeconds) {
                val x = s * secPx
                drawLine(tickColor, Offset(x, size.height * 0.45f), Offset(x, size.height), 2f)
                val halfX = x + secPx * 0.5f
                drawLine(tickColor.copy(alpha = 0.35f), Offset(halfX, size.height * 0.65f), Offset(halfX, size.height), 1.5f)
            }
        }
        for (s in 0..totalSeconds) {
            Text(
                text = TimelineEngine.formatTimecode(s * 1_000_000L),
                fontSize = 10.sp,
                color = labelColor,
                modifier = Modifier.offset(x = (s * pxPerSec).dp + 2.dp, y = 0.dp)
            )
        }
    }
}

@Composable
private fun TimelineClipBlock(
    clip: TimelineClip,
    isSelected: Boolean,
    pxPerSec: Float,
    widthDp: androidx.compose.ui.unit.Dp,
    onSelect: () -> Unit,
    onRelink: () -> Unit,
    onTrimStart: (Long) -> Unit,
    onTrimEnd: (Long) -> Unit,
    onDragHorizontally: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val shavColors = LocalShavColors.current

    val blockBg = when (clip.type) {
        ClipType.TEXT -> shavColors.trackTextAccent
        ClipType.IMAGE -> shavColors.trackImageAccent
        ClipType.AUDIO -> shavColors.trackAudioAccent
        ClipType.COLOR -> Color(clip.colorClip?.primaryColorArgb ?: 0xFFFF3B30L)
        ClipType.VIDEO -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val borderColor = if (isSelected) shavColors.timelineSelectionGlow else MaterialTheme.colorScheme.outlineVariant

    val thumbBmp by produceState<Bitmap?>(initialValue = null, clip.sourceUri, clip.type) {
        if (clip.sourceUri != null && !clip.sourceMissing) {
            value = when (clip.type) {
                ClipType.VIDEO -> ThumbnailService.getVideoFrameThumbnail(context, clip.sourceUri, clip.sourceTrimStartUs)
                ClipType.IMAGE -> ThumbnailService.getImageThumbnail(context, clip.sourceUri, 120)
                else -> null
            }
        }
    }

    Box(
        modifier = modifier
            .width(widthDp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(blockBg.copy(alpha = if (clip.type == ClipType.VIDEO) 1f else 0.88f))
            .border(if (isSelected) 2.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable {
                if (clip.sourceMissing) onRelink() else onSelect()
            }
            .pointerInput(clip.id, pxPerSec) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val deltaDp = with(density) { dragAmount.x.toDp().value }
                    val deltaUs = ((deltaDp / pxPerSec) * 1_000_000L).toLong()
                    onDragHorizontally(deltaUs)
                }
            }
    ) {
        thumbBmp?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().border(0.dp, Color.Transparent)
            )
        }

        if (clip.type == ClipType.AUDIO && clip.waveformSamples.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp)) {
                val samples = clip.waveformSamples
                val step = size.width / samples.size.coerceAtLeast(1)
                samples.forEachIndexed { idx, amp ->
                    val barH = size.height * amp.coerceIn(0.1f, 1f)
                    val x = idx * step + step * 0.5f
                    drawLine(
                        color = Color.White.copy(alpha = 0.72f),
                        start = Offset(x, (size.height - barH) / 2f),
                        end = Offset(x, (size.height + barH) / 2f),
                        strokeWidth = (step * 0.55f).coerceIn(2f, 6f)
                    )
                }
            }
        }

        // Clip label badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 10.dp)
                .background(
                    Color.Black.copy(alpha = 0.42f),
                    RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            if (clip.sourceMissing) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Color.Red,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            } else if (clip.type == ClipType.COLOR) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = if (clip.sourceMissing) stringResource(R.string.timeline_missing_media) else clip.label,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Selected Trim Handles on Left & Right edges
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(16.dp)
                    .fillMaxHeight()
                    .background(shavColors.timelineSelectionGlow)
                    .pointerInput(clip.id, pxPerSec) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val deltaDp = with(density) { drag.x.toDp().value }
                            onTrimStart(((deltaDp / pxPerSec) * 1_000_000L).toLong())
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.width(2.dp).height(16.dp).background(Color.Black))
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(16.dp)
                    .fillMaxHeight()
                    .background(shavColors.timelineSelectionGlow)
                    .pointerInput(clip.id, pxPerSec) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val deltaDp = with(density) { drag.x.toDp().value }
                            onTrimEnd(((deltaDp / pxPerSec) * 1_000_000L).toLong())
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.width(2.dp).height(16.dp).background(Color.Black))
            }
        }
    }
}
