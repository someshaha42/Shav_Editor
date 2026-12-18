package com.example.service

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.ClipType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max

data class ValidatedMediaInfo(
    val uri: String,
    val displayName: String,
    val clipType: ClipType,
    val durationUs: Long,
    val width: Int,
    val height: Int,
    val hasAudio: Boolean,
    val waveformSamples: List<Float>
)

class MediaValidationService(private val context: Context) {

    fun isUriAccessible(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    suspend fun validateAndInspect(uri: Uri, preferredType: ClipType? = null): ValidatedMediaInfo? =
        withContext(Dispatchers.IO) {
            val mimeType = context.contentResolver.getType(uri).orEmpty()
            val displayName = queryDisplayName(uri) ?: "Media"

            val detectedType = when {
                mimeType.startsWith("video/") -> ClipType.VIDEO
                mimeType.startsWith("audio/") -> ClipType.AUDIO
                mimeType.startsWith("image/") -> ClipType.IMAGE
                preferredType != null -> preferredType
                else -> {
                    val lower = displayName.lowercase()
                    when {
                        lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".mkv") || lower.endsWith(".webm") -> ClipType.VIDEO
                        lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".m4a") || lower.endsWith(".aac") -> ClipType.AUDIO
                        else -> ClipType.IMAGE
                    }
                }
            }

            when (detectedType) {
                ClipType.IMAGE -> inspectImage(uri, displayName)
                ClipType.VIDEO -> inspectVideo(uri, displayName)
                ClipType.AUDIO -> inspectAudio(uri, displayName)
                else -> null
            }
        }

    private fun inspectImage(uri: Uri, displayName: String): ValidatedMediaInfo? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull() ?: return null
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        return ValidatedMediaInfo(
            uri = uri.toString(),
            displayName = displayName,
            clipType = ClipType.IMAGE,
            durationUs = 4_500_000L,
            width = opts.outWidth,
            height = opts.outHeight,
            hasAudio = false,
            waveformSamples = emptyList()
        )
    }

    private fun inspectVideo(uri: Uri, displayName: String): ValidatedMediaInfo? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            if (durationMs <= 0L || width <= 0 || height <= 0) return null
            val waveform = if (hasAudio) extractWaveformSamples(uri, 48) else emptyList()
            ValidatedMediaInfo(
                uri = uri.toString(),
                displayName = displayName,
                clipType = ClipType.VIDEO,
                durationUs = durationMs * 1000L,
                width = width,
                height = height,
                hasAudio = hasAudio,
                waveformSamples = waveform
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun inspectAudio(uri: Uri, displayName: String): ValidatedMediaInfo? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (durationMs <= 0L) return null
            val waveform = extractWaveformSamples(uri, 64)
            ValidatedMediaInfo(
                uri = uri.toString(),
                displayName = displayName,
                clipType = ClipType.AUDIO,
                durationUs = durationMs * 1000L,
                width = 0,
                height = 0,
                hasAudio = true,
                waveformSamples = waveform
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun extractWaveformSamples(uri: Uri, bucketCount: Int): List<Float> {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var durationUs = 1L
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
                    } else 1L
                    break
                }
            }
            if (audioTrackIndex < 0) return List(bucketCount) { 0.35f }
            extractor.selectTrack(audioTrackIndex)

            val peaks = FloatArray(bucketCount) { 0.15f }
            val stepUs = (durationUs / bucketCount).coerceAtLeast(10_000L)
            val buffer = ByteBuffer.allocate(4096)

            for (bucket in 0 until bucketCount) {
                extractor.seekTo(bucket * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                buffer.clear()
                val read = extractor.readSampleData(buffer, 0)
                if (read > 1) {
                    var maxVal = 0
                    var i = 0
                    while (i + 1 < read && i < 512) {
                        val sample = ((buffer.get(i + 1).toInt() shl 8) or (buffer.get(i).toInt() and 0xFF)).toShort().toInt()
                        maxVal = max(maxVal, abs(sample))
                        i += 2
                    }
                    peaks[bucket] = (maxVal / 32768f).coerceIn(0.12f, 1f)
                }
            }
            peaks.toList()
        } catch (_: Throwable) {
            List(bucketCount) { 0.35f }
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }
}
