package com.example.data.timeline

import com.example.data.model.ClipType
import com.example.data.model.CubicBezierCurve
import com.example.data.model.KeyframePoint
import com.example.data.model.LayerGroup
import com.example.data.model.TimelineClip
import com.example.data.model.TimelineTrack
import com.example.data.model.TrackType
import com.example.data.model.VideoProject
import java.util.UUID
import kotlin.math.abs

/**
 * Pure OS-independent timeline math and immutable state transitions.
 * All timestamps are stored in exact microseconds (Long).
 */
object TimelineEngine {

    const val MIN_CLIP_DURATION_US: Long = 200_000L // 0.2s
    const val SNAP_THRESHOLD_US: Long = 120_000L

    fun formatTimecode(micros: Long): String {
        val totalSeconds = (micros.coerceAtLeast(0L) / 1_000_000L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d".format(minutes, seconds)
    }

    fun formatPreciseTimecode(micros: Long): String {
        val clamped = micros.coerceAtLeast(0L)
        val totalSeconds = clamped / 1_000_000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val tenths = (clamped % 1_000_000L) / 100_000L
        return "%d:%02d.%d".format(minutes, seconds, tenths)
    }

    fun addClip(
        project: VideoProject,
        clip: TimelineClip,
        targetTrackType: TrackType
    ): Pair<VideoProject, String> {
        val tracks = project.tracks.toMutableList()
        var targetTrack = tracks.firstOrNull { it.type == targetTrackType && !it.isLocked }
        if (targetTrack == null) {
            targetTrack = TimelineTrack(
                id = "track_${UUID.randomUUID().toString().take(8)}",
                type = targetTrackType,
                label = targetTrackType.name.lowercase().replaceFirstChar { it.uppercase() },
                orderIndex = tracks.size
            )
            tracks.add(targetTrack)
        }

        val trackClips = project.clips.filter { it.trackId == targetTrack.id }
        val startTime = if (targetTrackType == TrackType.VIDEO_MAIN) {
            trackClips.maxOfOrNull { it.endTimeUs } ?: 0L
        } else {
            val playhead = project.playheadUs.coerceAtLeast(0L)
            val collides = trackClips.any { playhead < it.endTimeUs && playhead + clip.durationUs > it.startTimeUs }
            if (collides) trackClips.maxOfOrNull { it.endTimeUs } ?: playhead else playhead
        }

        val newClip = clip.copy(
            id = if (clip.id.isBlank()) "clip_${UUID.randomUUID().toString().take(8)}" else clip.id,
            trackId = targetTrack.id,
            startTimeUs = startTime
        )

        val updated = project.copy(
            tracks = tracks,
            clips = project.clips + newClip,
            updatedAtMs = System.currentTimeMillis()
        )
        return updated to newClip.id
    }

    fun splitClipAtPlayhead(project: VideoProject, clipId: String): VideoProject {
        val clip = project.clips.firstOrNull { it.id == clipId } ?: return project
        val track = project.tracks.firstOrNull { it.id == clip.trackId }
        if (track?.isLocked == true) return project

        val splitUs = project.playheadUs
        if (splitUs <= clip.startTimeUs + MIN_CLIP_DURATION_US ||
            splitUs >= clip.endTimeUs - MIN_CLIP_DURATION_US
        ) {
            return project
        }

        val firstDurationUs = splitUs - clip.startTimeUs
        val secondDurationUs = clip.durationUs - firstDurationUs
        val sourceAdvanceUs = (firstDurationUs * clip.speed).toLong()

        val firstHalf = clip.copy(
            durationUs = firstDurationUs,
            keyframes = clip.keyframes.filter { it.timeOffsetUs <= firstDurationUs }
        )
        val secondHalf = clip.copy(
            id = "clip_${UUID.randomUUID().toString().take(8)}",
            startTimeUs = splitUs,
            durationUs = secondDurationUs,
            sourceTrimStartUs = clip.sourceTrimStartUs + sourceAdvanceUs,
            keyframes = clip.keyframes
                .filter { it.timeOffsetUs > firstDurationUs }
                .map { it.copy(timeOffsetUs = it.timeOffsetUs - firstDurationUs) }
        )

        val updatedClips = project.clips.flatMap {
            if (it.id == clipId) listOf(firstHalf, secondHalf) else listOf(it)
        }
        return project.copy(clips = updatedClips, updatedAtMs = System.currentTimeMillis())
    }

    fun duplicateClip(project: VideoProject, clipId: String): Pair<VideoProject, String?> {
        val clip = project.clips.firstOrNull { it.id == clipId } ?: return project to null
        val trackClips = project.clips.filter { it.trackId == clip.trackId }
        val newStart = (trackClips.maxOfOrNull { it.endTimeUs } ?: clip.endTimeUs)
        val newId = "clip_${UUID.randomUUID().toString().take(8)}"
        val duplicated = clip.copy(
            id = newId,
            label = "${clip.label} (Copy)",
            startTimeUs = newStart
        )
        return project.copy(
            clips = project.clips + duplicated,
            updatedAtMs = System.currentTimeMillis()
        ) to newId
    }

    fun deleteClip(project: VideoProject, clipId: String): VideoProject {
        val clip = project.clips.firstOrNull { it.id == clipId } ?: return project
        val track = project.tracks.firstOrNull { it.id == clip.trackId }
        if (track?.isLocked == true) return project

        return project.copy(
            clips = project.clips.filterNot { it.id == clipId },
            groups = project.groups.mapNotNull { group ->
                val remaining = group.clipIds.filterNot { it == clipId }
                if (remaining.size < 2) null else group.copy(clipIds = remaining)
            },
            updatedAtMs = System.currentTimeMillis()
        )
    }

    fun trimClipStart(project: VideoProject, clipId: String, deltaUs: Long): VideoProject {
        val clip = project.clips.firstOrNull { it.id == clipId } ?: return project
        val track = project.tracks.firstOrNull { it.id == clip.trackId }
        if (track?.isLocked == true) return project

        val maxStartShift = clip.durationUs - MIN_CLIP_DURATION_US
        val minStartShift = -clip.startTimeUs.coerceAtMost(clip.sourceTrimStartUs)
        val clampedDelta = deltaUs.coerceIn(minStartShift, maxStartShift)

        val updatedClip = clip.copy(
            startTimeUs = (clip.startTimeUs + clampedDelta).coerceAtLeast(0L),
            durationUs = (clip.durationUs - clampedDelta).coerceAtLeast(MIN_CLIP_DURATION_US),
            sourceTrimStartUs = (clip.sourceTrimStartUs + (clampedDelta * clip.speed).toLong()).coerceAtLeast(0L)
        )
        return replaceClipModel(project, updatedClip)
    }

    fun trimClipEnd(project: VideoProject, clipId: String, deltaUs: Long): VideoProject {
        val clip = project.clips.firstOrNull { it.id == clipId } ?: return project
        val track = project.tracks.firstOrNull { it.id == clip.trackId }
        if (track?.isLocked == true) return project

        val maxDuration = if (clip.type == ClipType.VIDEO || clip.type == ClipType.AUDIO) {
            ((clip.sourceTotalDurationUs - clip.sourceTrimStartUs) / clip.speed.coerceAtLeast(0.1f)).toLong()
                .coerceAtLeast(MIN_CLIP_DURATION_US)
        } else {
            600_000_000L // 10 min max for images/text/color
        }

        val newDuration = (clip.durationUs + deltaUs).coerceIn(MIN_CLIP_DURATION_US, maxDuration)
        return replaceClipModel(project, clip.copy(durationUs = newDuration))
    }

    fun moveClipTime(project: VideoProject, clipId: String, deltaUs: Long): VideoProject {
        val clip = project.clips.firstOrNull { it.id == clipId } ?: return project
        val track = project.tracks.firstOrNull { it.id == clip.trackId }
        if (track?.isLocked == true) return project

        var targetStart = (clip.startTimeUs + deltaUs).coerceAtLeast(0L)
        if (project.snapEnabled) {
            val snapCandidates = buildList {
                add(0L)
                add(project.playheadUs)
                project.clips.filter { it.id != clipId }.forEach {
                    add(it.startTimeUs)
                    add(it.endTimeUs)
                }
            }
            val nearestStart = snapCandidates.minByOrNull { abs(it - targetStart) }
            if (nearestStart != null && abs(nearestStart - targetStart) <= SNAP_THRESHOLD_US) {
                targetStart = nearestStart
            }
        }
        return replaceClipModel(project, clip.copy(startTimeUs = targetStart))
    }

    fun moveClipToTrack(project: VideoProject, clipId: String, targetTrackId: String): VideoProject {
        val clip = project.clips.firstOrNull { it.id == clipId } ?: return project
        val targetTrack = project.tracks.firstOrNull { it.id == targetTrackId } ?: return project
        if (targetTrack.isLocked) return project
        return replaceClipModel(project, clip.copy(trackId = targetTrackId))
    }

    fun toggleTrackLock(project: VideoProject, trackId: String): VideoProject {
        return project.copy(
            tracks = project.tracks.map {
                if (it.id == trackId) it.copy(isLocked = !it.isLocked) else it
            }
        )
    }

    fun addOrUpdateKeyframe(project: VideoProject, clipId: String): VideoProject {
        val clip = project.clips.firstOrNull { it.id == clipId } ?: return project
        val offsetUs = (project.playheadUs - clip.startTimeUs).coerceIn(0L, clip.durationUs)
        val existing = clip.keyframes.indexOfFirst { abs(it.timeOffsetUs - offsetUs) < 80_000L }
        val point = KeyframePoint(
            id = "kf_${UUID.randomUUID().toString().take(8)}",
            timeOffsetUs = offsetUs,
            scale = clip.scale,
            offsetX = clip.offsetX,
            offsetY = clip.offsetY,
            rotationDeg = clip.rotationDeg,
            opacity = clip.opacity
        )
        val updatedKeyframes = if (existing >= 0) {
            clip.keyframes.toMutableList().apply { set(existing, point) }
        } else {
            (clip.keyframes + point).sortedBy { it.timeOffsetUs }
        }
        return replaceClipModel(project, clip.copy(keyframes = updatedKeyframes))
    }

    fun mergeClipsToGroup(
        project: VideoProject,
        clipIds: List<String>,
        maskingEnabled: Boolean
    ): VideoProject {
        if (clipIds.size < 2) return project
        val groupId = "grp_${UUID.randomUUID().toString().take(8)}"
        val newGroup = LayerGroup(
            id = groupId,
            name = "Group ${project.groups.size + 1}",
            clipIds = clipIds,
            maskingEnabled = maskingEnabled
        )
        val updatedClips = project.clips.map {
            if (it.id in clipIds) it.copy(groupId = groupId) else it
        }
        return project.copy(
            clips = updatedClips,
            groups = project.groups + newGroup,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    fun reorderTrackOrder(project: VideoProject, trackId: String, moveUp: Boolean): VideoProject {
        val sorted = project.tracks.sortedBy { it.orderIndex }.toMutableList()
        val index = sorted.indexOfFirst { it.id == trackId }
        if (index < 0) return project
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in sorted.indices) return project
        val item = sorted.removeAt(index)
        sorted.add(targetIndex, item)
        return project.copy(
            tracks = sorted.mapIndexed { idx, track -> track.copy(orderIndex = idx) },
            updatedAtMs = System.currentTimeMillis()
        )
    }

    fun replaceClipModel(project: VideoProject, updatedClip: TimelineClip): VideoProject {
        return project.copy(
            clips = project.clips.map { if (it.id == updatedClip.id) updatedClip else it },
            updatedAtMs = System.currentTimeMillis()
        )
    }

    /**
     * Evaluates a 1D cubic bezier curve y(t) for easing/speed curve visualization and interpolation.
     */
    fun evaluateCubicBezier(curve: CubicBezierCurve, tInput: Float): Float {
        val t = tInput.coerceIn(0f, 1f)
        val u = 1f - t
        val y = 3f * u * u * t * curve.p1y +
            3f * u * t * t * curve.p2y +
            t * t * t
        return y.coerceIn(0f, 1f)
    }

    fun activeClipsAt(project: VideoProject, timeUs: Long): List<TimelineClip> {
        val trackOrderMap = project.tracks.associate { it.id to it.orderIndex }
        return project.clips
            .filter { timeUs in it.startTimeUs..it.endTimeUs }
            .sortedByDescending { trackOrderMap[it.trackId] ?: 0 }
    }

    fun interpolateClipVisuals(clip: TimelineClip, projectTimeUs: Long): KeyframePoint {
        if (clip.keyframes.isEmpty()) {
            return KeyframePoint(
                id = "static",
                timeOffsetUs = 0L,
                scale = clip.scale,
                offsetX = clip.offsetX,
                offsetY = clip.offsetY,
                rotationDeg = clip.rotationDeg,
                opacity = if (clip.opacityEnabled) clip.opacity else 1f
            )
        }
        val localUs = (projectTimeUs - clip.startTimeUs).coerceIn(0L, clip.durationUs)
        val sorted = clip.keyframes.sortedBy { it.timeOffsetUs }
        val prev = sorted.lastOrNull { it.timeOffsetUs <= localUs } ?: sorted.first()
        val next = sorted.firstOrNull { it.timeOffsetUs > localUs } ?: sorted.last()
        if (prev.id == next.id || next.timeOffsetUs == prev.timeOffsetUs) return prev

        val rawT = (localUs - prev.timeOffsetUs).toFloat() / (next.timeOffsetUs - prev.timeOffsetUs).toFloat()
        val easedT = evaluateCubicBezier(clip.speedCurve, rawT)
        fun lerp(a: Float, b: Float) = a + (b - a) * easedT

        return KeyframePoint(
            id = "interp",
            timeOffsetUs = localUs,
            scale = lerp(prev.scale, next.scale),
            offsetX = lerp(prev.offsetX, next.offsetX),
            offsetY = lerp(prev.offsetY, next.offsetY),
            rotationDeg = lerp(prev.rotationDeg, next.rotationDeg),
            opacity = lerp(prev.opacity, next.opacity)
        )
    }
}
