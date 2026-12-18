package com.example.service

import android.content.Context
import android.graphics.Typeface
import com.example.data.model.DiscoveredAsset
import java.io.File

/**
 * Crash-safe dynamic asset/model scanner using AssetManager.
 * Safely detects and ignores lightweight text placeholders in assets/models/.
 */
class AssetDiscoveryService(private val context: Context) {

    fun discoverAssets(folder: String): List<DiscoveredAsset> {
        val names = runCatching { context.assets.list(folder)?.toList().orEmpty() }.getOrDefault(emptyList())
        return names.mapNotNull { fileName ->
            if (fileName.endsWith(".txt", ignoreCase = true)) return@mapNotNull null
            val path = "$folder/$fileName"
            val size = runCatching {
                context.assets.open(path).use { input ->
                    val buffer = ByteArray(16384)
                    var total = 0L
                    var read = input.read(buffer)
                    while (read > 0) {
                        total += read
                        read = input.read(buffer)
                    }
                    total
                }
            }.getOrDefault(0L)

            val isValidBinary = when (folder) {
                "models" -> isRealModelBinary(path, size)
                else -> size > 256L
            }
            DiscoveredAsset(
                name = fileName.substringBeforeLast('.'),
                assetPath = path,
                sizeBytes = size,
                isValidBinary = isValidBinary
            )
        }
    }

    private fun isRealModelBinary(path: String, sizeBytes: Long): Boolean {
        if (sizeBytes < 8192L) return false
        return runCatching {
            context.assets.open(path).use { input ->
                val header = ByteArray(64)
                val count = input.read(header)
                if (count <= 0) return@use false
                val textPrefix = String(header, 0, count)
                !textPrefix.trimStart().startsWith("#")
            }
        }.getOrDefault(false)
    }

    fun loadTypefaceFromAssetOrFile(pathOrName: String): Typeface? {
        return runCatching {
            when {
                pathOrName.startsWith("/") && File(pathOrName).exists() ->
                    Typeface.createFromFile(pathOrName)
                pathOrName.startsWith("fonts/") ->
                    Typeface.createFromAsset(context.assets, pathOrName)
                else -> null
            }
        }.getOrNull()
    }
}
