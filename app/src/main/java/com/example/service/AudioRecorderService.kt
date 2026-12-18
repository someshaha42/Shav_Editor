package com.example.service

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File

class AudioRecorderService(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentFile: File? = null

    fun startRecording(fileNamePrefix: String = "Voiceover"): File? {
        stopRecording()
        val dir = File(context.filesDir, "recordings").apply { mkdirs() }
        val file = File(dir, "${fileNamePrefix}_${System.currentTimeMillis()}.m4a")
        currentFile = file

        return try {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            file
        } catch (_: Throwable) {
            runCatching { recorder?.release() }
            recorder = null
            file.delete()
            currentFile = null
            null
        }
    }

    fun sampleNormalizedAmplitude(): Float {
        val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        return (amp / 32767f).coerceIn(0.08f, 1f)
    }

    fun stopRecording(): File? {
        val rec = recorder ?: return currentFile
        recorder = null
        return try {
            rec.stop()
            rec.release()
            currentFile
        } catch (_: Throwable) {
            runCatching { rec.release() }
            currentFile?.delete()
            currentFile = null
            null
        }
    }

    fun togglePreview(file: File, onComplete: () -> Unit): Boolean {
        val existing = player
        if (existing != null) {
            runCatching {
                if (existing.isPlaying) {
                    existing.pause()
                    return false
                } else {
                    existing.start()
                    return true
                }
            }
        }
        return try {
            val mp = MediaPlayer().apply {
                setDataSource(context, Uri.fromFile(file))
                prepare()
                setOnCompletionListener {
                    onComplete()
                }
                start()
            }
            player = mp
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun stopPreview() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
    }

    fun releaseAll() {
        stopRecording()
        stopPreview()
    }
}
