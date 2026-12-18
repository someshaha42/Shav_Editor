package com.example.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.Crop
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.ShavApplication
import com.example.data.model.ClipType
import com.example.data.model.ExportConfig
import com.example.data.model.ExportMode
import com.example.data.model.ExportPhase
import com.example.data.model.ExportProgressState
import com.example.data.model.TimelineClip
import com.example.data.model.VideoProject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean

object ExportCoordinator {
    const val ACTION_PAUSE_RESUME = "com.example.ACTION_EXPORT_PAUSE_RESUME"
    const val ACTION_CANCEL = "com.example.ACTION_EXPORT_CANCEL"

    private val _state = MutableStateFlow(ExportProgressState())
    val state: StateFlow<ExportProgressState> = _state.asStateFlow()

    val isPaused = AtomicBoolean(false)
    val isCancelled = AtomicBoolean(false)

    private var activeWorkId: java.util.UUID? = null

    fun startExport(context: Context, project: VideoProject, config: ExportConfig) {
        isPaused.set(false)
        isCancelled.set(false)
        _state.value = ExportProgressState(
            phase = ExportPhase.EXPORTING,
            progressPercent = 0,
            estimatedSecondsRemaining = (project.totalDurationUs / 1_000_000L).toInt().coerceAtLeast(3)
        )

        val json = Json { encodeDefaults = true }
        val inputData = Data.Builder()
            .putString(ExportWorker.KEY_PROJECT_JSON, json.encodeToString(project))
            .putString(ExportWorker.KEY_CONFIG_JSON, json.encodeToString(config))
            .build()

        val request = OneTimeWorkRequestBuilder<ExportWorker>()
            .setInputData(inputData)
            .build()

        activeWorkId = request.id
        WorkManager.getInstance(context)
            .enqueueUniqueWork("shav_export_work", ExistingWorkPolicy.REPLACE, request)
    }

    fun togglePause(reason: String? = null) {
        val next = !isPaused.get()
        isPaused.set(next)
        _state.value = _state.value.copy(
            phase = if (next) ExportPhase.PAUSED else ExportPhase.EXPORTING,
            pauseReason = if (next) reason else null
        )
    }

    fun forcePause(reason: String) {
        isPaused.set(true)
        _state.value = _state.value.copy(
            phase = ExportPhase.PAUSED,
            pauseReason = reason
        )
    }

    fun cancelExport(context: Context) {
        isCancelled.set(true)
        isPaused.set(false)
        activeWorkId?.let { WorkManager.getInstance(context).cancelWorkById(it) }
        _state.value = ExportProgressState(phase = ExportPhase.CANCELLED)
    }

    fun updateState(transform: (ExportProgressState) -> ExportProgressState) {
        _state.value = transform(_state.value)
    }

    fun resetState() {
        isPaused.set(false)
        isCancelled.set(false)
        _state.value = ExportProgressState(phase = ExportPhase.IDLE)
    }

    fun hasSufficientStorage(context: Context, requiredBytes: Long): Boolean {
        val stat = StatFs(context.cacheDir.absolutePath)
        return stat.availableBytes > (requiredBytes + 50L * 1024L * 1024L)
    }

    fun availableStorageBytes(context: Context): Long {
        return StatFs(context.cacheDir.absolutePath).availableBytes
    }
}

class ExportActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ExportCoordinator.ACTION_PAUSE_RESUME -> ExportCoordinator.togglePause()
            ExportCoordinator.ACTION_CANCEL -> ExportCoordinator.cancelExport(context)
        }
    }
}

class ExportWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun doWork(): Result {
        val projectJson = inputData.getString(KEY_PROJECT_JSON) ?: return Result.failure()
        val configJson = inputData.getString(KEY_CONFIG_JSON) ?: return Result.failure()

        val project = runCatching { json.decodeFromString<VideoProject>(projectJson) }.getOrNull()
            ?: return Result.failure()
        val config = runCatching { json.decodeFromString<ExportConfig>(configJson) }.getOrNull()
            ?: return Result.failure()

        val estimatedBytes = project.estimatedSizeMb.toLong() * 1024L * 1024L
        if (!ExportCoordinator.hasSufficientStorage(applicationContext, estimatedBytes)) {
            val msg = applicationContext.getString(R.string.export_low_storage)
            ExportCoordinator.updateState { it.copy(phase = ExportPhase.FAILED, errorMessage = msg) }
            return Result.failure()
        }

        setForeground(createForegroundInfo(0, paused = false))

        val powerManager = applicationContext.getSystemService(PowerManager::class.java)
        val thermalListener = PowerManager.OnThermalStatusChangedListener { status ->
            if (status >= PowerManager.THERMAL_STATUS_SEVERE && !ExportCoordinator.isPaused.get()) {
                ExportCoordinator.forcePause(
                    applicationContext.getString(R.string.export_thermal_paused)
                )
            }
        }
        powerManager?.addThermalStatusListener(thermalListener)

        val exportDir = File(applicationContext.cacheDir, "exports").apply { mkdirs() }
        val tempFile = File(
            exportDir,
            when (config.mode) {
                ExportMode.AUDIO_ONLY -> "export_${System.currentTimeMillis()}.m4a"
                ExportMode.FRAME_PNG -> "frame_${System.currentTimeMillis()}.png"
                ExportMode.VIDEO -> "export_${System.currentTimeMillis()}.mp4"
            }
        )

        return try {
            if (config.mode == ExportMode.FRAME_PNG) {
                val savedUri = exportCurrentFramePng(project, tempFile)
                if (savedUri != null) {
                    ExportCoordinator.updateState {
                        it.copy(
                            phase = ExportPhase.COMPLETED,
                            progressPercent = 100,
                            outputUri = savedUri.toString(),
                            outputDisplayName = tempFile.name,
                            outputSummary = "PNG Frame Saved"
                        )
                    }
                    notifyCompletionIfBackground(tempFile.name)
                    Result.success()
                } else {
                    ExportCoordinator.updateState {
                        it.copy(phase = ExportPhase.FAILED, errorMessage = "Unable to capture frame")
                    }
                    Result.failure()
                }
            } else {
                val success = runMedia3Export(project, config, tempFile)
                if (ExportCoordinator.isCancelled.get() || isStopped) {
                    tempFile.delete()
                    Result.failure()
                } else if (success && tempFile.exists() && tempFile.length() > 0L) {
                    val mediaStoreUri = commitToMediaStoreAtomic(
                        tempFile = tempFile,
                        project = project,
                        config = config
                    )
                    if (mediaStoreUri != null) {
                        val sizeMb = String.format("%.1f MB", tempFile.length() / (1024.0 * 1024.0))
                        val displayName = "${project.name.ifBlank { "Shav_Export" }}.${if (config.mode == ExportMode.AUDIO_ONLY) "m4a" else "mp4"}"
                        val summary = "$displayName • $sizeMb • ${config.resolution.label} @ ${config.frameRate}fps"
                        ExportCoordinator.updateState {
                            it.copy(
                                phase = ExportPhase.COMPLETED,
                                progressPercent = 100,
                                outputUri = mediaStoreUri.toString(),
                                outputDisplayName = displayName,
                                outputSummary = summary
                            )
                        }
                        notifyCompletionIfBackground(displayName)
                        Result.success()
                    } else {
                        ExportCoordinator.updateState {
                            it.copy(phase = ExportPhase.FAILED, errorMessage = "Failed to save to MediaStore")
                        }
                        Result.failure()
                    }
                } else {
                    Result.failure()
                }
            }
        } finally {
            powerManager?.removeThermalStatusListener(thermalListener)
            tempFile.delete()
            exportDir.listFiles()?.forEach { it.delete() }
        }
    }

    private suspend fun runMedia3Export(
        project: VideoProject,
        config: ExportConfig,
        outputFile: File
    ): Boolean {
        val visualClips = project.clips.filter {
            (it.type == ClipType.VIDEO || it.type == ClipType.IMAGE) && !it.sourceUri.isNullOrBlank()
        }.sortedBy { it.startTimeUs }
        val audioClips = project.clips.filter {
            it.type == ClipType.AUDIO && !it.sourceUri.isNullOrBlank()
        }.sortedBy { it.startTimeUs }

        if (visualClips.isEmpty() && audioClips.isEmpty()) {
            ExportCoordinator.updateState {
                it.copy(phase = ExportPhase.FAILED, errorMessage = "Add at least one video, image, or audio clip to export.")
            }
            return false
        }

        val (outW, outH) = config.resolution.dimensionsFor(project.aspectRatio)
        val mainLooper = Looper.getMainLooper()
        val deferred = CompletableDeferred<Boolean>()
        var transformerRef: Transformer? = null

        withContext(Dispatchers.Main) {
            val builder = Transformer.Builder(applicationContext)
                .setLooper(mainLooper)

            if (config.mode == ExportMode.AUDIO_ONLY) {
                builder.setAudioMimeType(MimeTypes.AUDIO_AAC)
            } else {
                builder.setVideoMimeType(MimeTypes.VIDEO_H264)
                builder.setAudioMimeType(MimeTypes.AUDIO_AAC)
            }

            builder.addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (!deferred.isCompleted) deferred.complete(true)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    ExportCoordinator.updateState {
                        it.copy(
                            phase = ExportPhase.FAILED,
                            errorMessage = exportException.localizedMessage ?: "Export failed"
                        )
                    }
                    if (!deferred.isCompleted) deferred.complete(false)
                }
            })

            val transformer = builder.build()
            transformerRef = transformer

            val sequences = mutableListOf<EditedMediaItemSequence>()

            if (config.mode != ExportMode.AUDIO_ONLY && visualClips.isNotEmpty()) {
                val editedVisuals = visualClips.map { clip ->
                    buildEditedVisualItem(clip, outW, outH, config.frameRate)
                }
                sequences.add(EditedMediaItemSequence(editedVisuals))
            }

            if (audioClips.isNotEmpty()) {
                val editedAudio = audioClips.map { clip -> buildEditedAudioItem(clip) }
                sequences.add(EditedMediaItemSequence(editedAudio))
            } else if (config.mode == ExportMode.AUDIO_ONLY && visualClips.isNotEmpty()) {
                val editedFromVideo = visualClips.map { clip -> buildEditedAudioItem(clip) }
                sequences.add(EditedMediaItemSequence(editedFromVideo))
            }

            val composition = Composition.Builder(sequences).build()
            transformer.start(composition, outputFile.absolutePath)
        }

        val progressHolder = ProgressHolder()
        while (!deferred.isCompleted) {
            if (ExportCoordinator.isCancelled.get() || isStopped) {
                withContext(Dispatchers.Main) { transformerRef?.cancel() }
                if (!deferred.isCompleted) deferred.complete(false)
                break
            }

            // Battery critical auto-pause check (<= 5% and unplugged)
            if (isBatteryCriticallyLow() && !ExportCoordinator.isPaused.get()) {
                ExportCoordinator.forcePause(
                    applicationContext.getString(R.string.export_thermal_paused)
                )
            }

            val paused = ExportCoordinator.isPaused.get()
            var progressPct = ExportCoordinator.state.value.progressPercent
            if (!paused) {
                withContext(Dispatchers.Main) {
                    val state = transformerRef?.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        progressPct = progressHolder.progress.coerceIn(0, 99)
                    }
                }
                val totalSec = (project.totalDurationUs / 1_000_000L).toInt().coerceAtLeast(1)
                val remainingSec = ((100 - progressPct) / 100f * totalSec).toInt().coerceAtLeast(1)
                ExportCoordinator.updateState {
                    it.copy(
                        phase = ExportPhase.EXPORTING,
                        progressPercent = progressPct,
                        estimatedSecondsRemaining = remainingSec
                    )
                }
            }
            updateBackgroundNotification(progressPct, paused)
            delay(300L)
        }

        return deferred.await()
    }

    private fun buildEditedVisualItem(
        clip: TimelineClip,
        outW: Int,
        outH: Int,
        frameRate: Int
    ): EditedMediaItem {
        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(clip.sourceUri))
        if (clip.type == ClipType.IMAGE) {
            mediaItemBuilder.setImageDurationMs((clip.durationUs / 1000L).coerceAtLeast(500L))
        } else {
            val endMs = ((clip.sourceTrimStartUs + (clip.durationUs * clip.speed).toLong()) / 1000L)
                .coerceAtLeast(200L)
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs((clip.sourceTrimStartUs / 1000L).coerceAtLeast(0L))
                    .setEndPositionMs(endMs)
                    .build()
            )
        }

        val videoEffects = mutableListOf<Effect>()
        if (clip.crop.enabled) {
            videoEffects.add(
                Crop(
                    (clip.crop.left * 2f - 1f).coerceIn(-1f, 0.9f),
                    (clip.crop.right * 2f - 1f).coerceIn(-0.9f, 1f),
                    (1f - clip.crop.bottom * 2f).coerceIn(-1f, 0.9f),
                    (1f - clip.crop.top * 2f).coerceIn(-0.9f, 1f)
                )
            )
        }
        val scaleX = (if (clip.flipHorizontal) -1f else 1f) * clip.scale
        val scaleY = (if (clip.flipVertical) -1f else 1f) * clip.scale
        if (scaleX != 1f || scaleY != 1f || clip.rotationDeg != 0f) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setScale(scaleX, scaleY)
                    .setRotationDegrees(clip.rotationDeg)
                    .build()
            )
        }
        videoEffects.add(Presentation.createForWidthAndHeight(outW, outH, Presentation.LAYOUT_SCALE_TO_FIT))

        val audioProcessors = mutableListOf<AudioProcessor>()
        if (clip.speed != 1f) {
            val sonic = SonicAudioProcessor().apply {
                setSpeed(clip.speed.coerceIn(0.25f, 5f))
                if (!clip.keepPitch) {
                    setPitch((1f + clip.pitchSemitones / 12f).coerceIn(0.5f, 2f))
                }
            }
            audioProcessors.add(sonic)
        }

        return EditedMediaItem.Builder(mediaItemBuilder.build())
            .setFrameRate(frameRate)
            .setRemoveAudio(clip.volume <= 0.01f)
            .setEffects(Effects(audioProcessors, videoEffects))
            .build()
    }

    private fun buildEditedAudioItem(clip: TimelineClip): EditedMediaItem {
        val endMs = ((clip.sourceTrimStartUs + (clip.durationUs * clip.speed).toLong()) / 1000L)
            .coerceAtLeast(200L)
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(clip.sourceUri))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs((clip.sourceTrimStartUs / 1000L).coerceAtLeast(0L))
                    .setEndPositionMs(endMs)
                    .build()
            )
            .build()
        val audioProcessors = mutableListOf<AudioProcessor>()
        if (clip.speed != 1f) {
            audioProcessors.add(SonicAudioProcessor().apply { setSpeed(clip.speed.coerceIn(0.25f, 5f)) })
        }
        return EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(audioProcessors, emptyList()))
            .build()
    }

    private suspend fun exportCurrentFramePng(project: VideoProject, tempFile: File): Uri? =
        withContext(Dispatchers.IO) {
            val targetClip = project.clips.firstOrNull {
                (it.type == ClipType.VIDEO || it.type == ClipType.IMAGE) &&
                    !it.sourceUri.isNullOrBlank() &&
                    project.playheadUs in it.startTimeUs..it.endTimeUs
            } ?: project.clips.firstOrNull {
                (it.type == ClipType.VIDEO || it.type == ClipType.IMAGE) && !it.sourceUri.isNullOrBlank()
            } ?: return@withContext null

            val bmp: Bitmap = if (targetClip.type == ClipType.IMAGE) {
                ThumbnailService.getImageThumbnail(applicationContext, targetClip.sourceUri!!, 1080)
                    ?: return@withContext null
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(applicationContext, Uri.parse(targetClip.sourceUri))
                    val localUs = (project.playheadUs - targetClip.startTimeUs + targetClip.sourceTrimStartUs)
                        .coerceAtLeast(0L)
                    retriever.getFrameAtTime(localUs, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: retriever.getFrameAtTime(0L)
                } finally {
                    runCatching { retriever.release() }
                } ?: return@withContext null
            }

            tempFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

            val resolver = applicationContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "${project.name.ifBlank { "Shav_Frame" }}_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Shav Editor")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
            return@withContext try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(tempFile).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (_: Throwable) {
                resolver.delete(uri, null, null)
                null
            }
        }

    private suspend fun commitToMediaStoreAtomic(
        tempFile: File,
        project: VideoProject,
        config: ExportConfig
    ): Uri? = withContext(Dispatchers.IO) {
        val resolver = applicationContext.contentResolver
        val isAudio = config.mode == ExportMode.AUDIO_ONLY
        val safeName = project.name.ifBlank { "Shav_Export" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val ext = if (isAudio) "m4a" else "mp4"
        val collection = if (isAudio) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val relPath = if (isAudio) "${Environment.DIRECTORY_MUSIC}/Shav Editor" else "${Environment.DIRECTORY_MOVIES}/Shav Editor"

        val values = ContentValues().apply {
            if (isAudio) {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "${safeName}_${System.currentTimeMillis()}.$ext")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, relPath)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            } else {
                put(MediaStore.Video.Media.DISPLAY_NAME, "${safeName}_${System.currentTimeMillis()}.$ext")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, relPath)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val itemUri = resolver.insert(collection, values) ?: return@withContext null
        try {
            resolver.openOutputStream(itemUri)?.use { out ->
                FileInputStream(tempFile).use { input -> input.copyTo(out) }
            }
            values.clear()
            if (isAudio) values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            else values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri
        } catch (_: Throwable) {
            resolver.delete(itemUri, null, null)
            null
        }
    }

    private fun isBatteryCriticallyLow(): Boolean {
        val intent = applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return false
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val pct = (level * 100f) / scale
        return !plugged && level >= 0 && pct <= 5f
    }

    private fun isForeground(): Boolean {
        return (applicationContext as? ShavApplication)?.isAppInForeground?.value ?: true
    }

    private fun updateBackgroundNotification(progress: Int, paused: Boolean) {
        val nm = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        if (isForeground()) {
            nm.cancel(NOTIFICATION_ID)
        } else {
            nm.notify(NOTIFICATION_ID, buildProgressNotification(progress, paused))
        }
    }

    private fun notifyCompletionIfBackground(displayName: String) {
        val nm = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIFICATION_ID)
        if (!isForeground()) {
            val openIntent = PendingIntent.getActivity(
                applicationContext, 0,
                Intent(applicationContext, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notif = NotificationCompat.Builder(applicationContext, ShavApplication.EXPORT_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(applicationContext.getString(R.string.export_saved_gallery))
                .setContentText(displayName)
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .build()
            nm.notify(NOTIFICATION_COMPLETE_ID, notif)
        }
    }

    private fun createForegroundInfo(progress: Int, paused: Boolean): ForegroundInfo {
        val notification = buildProgressNotification(progress, paused)
        return ForegroundInfo(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
        )
    }

    private fun buildProgressNotification(progress: Int, paused: Boolean): android.app.Notification {
        val openIntent = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pauseResumeIntent = PendingIntent.getBroadcast(
            applicationContext, 1,
            Intent(applicationContext, ExportActionReceiver::class.java).setAction(ExportCoordinator.ACTION_PAUSE_RESUME),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val cancelIntent = PendingIntent.getBroadcast(
            applicationContext, 2,
            Intent(applicationContext, ExportActionReceiver::class.java).setAction(ExportCoordinator.ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = if (paused) {
            applicationContext.getString(R.string.export_paused)
        } else {
            applicationContext.getString(R.string.export_in_progress)
        }
        val pauseLabel = if (paused) {
            applicationContext.getString(R.string.export_resume)
        } else {
            applicationContext.getString(R.string.export_pause)
        }

        return NotificationCompat.Builder(applicationContext, ShavApplication.EXPORT_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("$progress%")
            .setProgress(100, progress, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, pauseLabel, pauseResumeIntent)
            .addAction(0, applicationContext.getString(R.string.export_cancel), cancelIntent)
            .build()
    }

    companion object {
        const val KEY_PROJECT_JSON = "project_json"
        const val KEY_CONFIG_JSON = "config_json"
        const val NOTIFICATION_ID = 4101
        const val NOTIFICATION_COMPLETE_ID = 4102
    }
}
