package com.example.service

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.provider.MediaStore
import com.example.data.model.LocalAudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

class AudioExtractorService(private val context: Context) {

    suspend fun extractAudioFromVideo(
        videoUri: Uri,
        outputName: String
    ): LocalAudioTrack? = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "extracted_audio").apply { mkdirs() }
        val safeName = outputName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "extracted" }
        val outFile = File(dir, "${safeName}_${System.currentTimeMillis()}.m4a")

        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(context, videoUri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return@withContext null

            extractor.selectTrack(audioTrackIndex)
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxerTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val buffer = ByteBuffer.allocate(256 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()
            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime
                bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(muxerTrack, buffer, bufferInfo)
                extractor.advance()
            }
            muxer.stop()

            val durationMs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION) / 1000L
            } else 1000L

            LocalAudioTrack(
                id = outFile.name,
                title = "${safeName}_audio",
                artist = "Extracted Audio",
                uri = Uri.fromFile(outFile).toString(),
                durationMs = durationMs,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                sizeBytes = outFile.length()
            )
        } catch (_: Throwable) {
            outFile.delete()
            null
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    suspend fun loadSavedLocalAudio(favoriteIds: Set<String>): List<LocalAudioTrack> =
        withContext(Dispatchers.IO) {
            val result = mutableListOf<LocalAudioTrack>()
            val extractedDir = File(context.filesDir, "extracted_audio")
            val recordingsDir = File(context.filesDir, "recordings")

            listOf(extractedDir, recordingsDir).forEach { dir ->
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && file.length() > 0L) {
                        val uri = Uri.fromFile(file)
                        val info = MediaValidationService(context).let {
                            runCatching {
                                val r = android.media.MediaMetadataRetriever()
                                r.setDataSource(file.absolutePath)
                                val dur = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 1000L
                                r.release()
                                dur
                            }.getOrDefault(1000L)
                        }
                        result.add(
                            LocalAudioTrack(
                                id = file.name,
                                title = file.nameWithoutExtension,
                                artist = if (dir == recordingsDir) "Voiceover" else "Extracted Audio",
                                uri = uri.toString(),
                                durationMs = info,
                                dateAddedSec = file.lastModified() / 1000L,
                                sizeBytes = file.length(),
                                isFavorite = file.name in favoriteIds
                            )
                        )
                    }
                }
            }

            // Query MediaStore audio accessible to the app if permitted by OS
            runCatching {
                val projection = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.SIZE
                )
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    "${MediaStore.Audio.Media.DURATION} > 500",
                    null,
                    "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    var count = 0
                    while (cursor.moveToNext() && count < 60) {
                        val id = cursor.getLong(idCol)
                        val contentUri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString())
                        val trackId = "ms_$id"
                        result.add(
                            LocalAudioTrack(
                                id = trackId,
                                title = cursor.getString(nameCol) ?: "Audio",
                                artist = cursor.getString(artistCol)?.takeIf { it != "<unknown>" } ?: "Local Audio",
                                uri = contentUri.toString(),
                                durationMs = cursor.getLong(durCol),
                                dateAddedSec = cursor.getLong(dateCol),
                                sizeBytes = cursor.getLong(sizeCol),
                                isFavorite = trackId in favoriteIds
                            )
                        )
                        count++
                    }
                }
            }

            result.sortedByDescending { it.dateAddedSec }
        }
}
