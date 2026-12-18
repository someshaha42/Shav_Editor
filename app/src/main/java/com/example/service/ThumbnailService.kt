package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ThumbnailService {

    private val maxCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 10L).toInt().coerceIn(4096, 24576)

    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun trimCaches(clearAll: Boolean) {
        if (clearAll) {
            bitmapCache.evictAll()
        } else {
            bitmapCache.trimToSize(bitmapCache.maxSize() / 2)
        }
    }

    suspend fun getVideoFrameThumbnail(
        context: Context,
        uriString: String,
        timeUs: Long,
        targetWidth: Int = 140,
        targetHeight: Int = 96
    ): Bitmap? = withContext(Dispatchers.IO) {
        val bucketUs = (timeUs / 500_000L) * 500_000L
        val key = "${uriString}_$bucketUs"
        bitmapCache.get(key)?.let { return@withContext it }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(uriString))
            val raw = retriever.getScaledFrameAtTime(
                bucketUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                targetWidth,
                targetHeight
            ) ?: retriever.getFrameAtTime(bucketUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (raw != null) {
                val scaled = if (raw.width > targetWidth * 2) {
                    Bitmap.createScaledBitmap(raw, targetWidth, targetHeight, true).also {
                        if (it !== raw) raw.recycle()
                    }
                } else raw
                bitmapCache.put(key, scaled)
                scaled
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun getImageThumbnail(
        context: Context,
        uriString: String,
        targetSize: Int = 240
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = "img_${uriString}_$targetSize"
        bitmapCache.get(key)?.let { return@withContext it }

        runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > targetSize * 2 && bounds.outHeight / sampleSize > targetSize * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
            if (bmp != null) {
                bitmapCache.put(key, bmp)
            }
            bmp
        }.getOrNull()
    }
}
