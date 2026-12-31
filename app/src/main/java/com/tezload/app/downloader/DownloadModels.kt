package com.tezload.app.downloader

import java.util.Locale
import java.util.UUID

enum class DownloadStatus(val labelHinglish: String) {
    QUEUED("Line Mein (Queued)"),
    CONNECTING("Connect Ho Raha Hai..."),
    DOWNLOADING("Download Ho Raha Hai"),
    PAUSED("Ruka Hua (Paused)"),
    MERGING("Parts Jod Rahe Hain..."),
    COMPLETED("Poora Ho Gaya"),
    FAILED("Fail Ho Gaya")
}

enum class DownloadCategory(val folderName: String, val labelHinglish: String) {
    MOVIES_VIDEOS("Movies_Videos", "Movies & Videos"),
    MUSIC_AUDIO("Music_Audio", "Music & Audio"),
    APKS_APPS("APKs_Apps", "APKs & Apps"),
    ARCHIVES_ZIP("Archives_Zip", "ZIP / RAR"),
    DOCUMENTS("Documents", "Documents"),
    OTHERS("Others", "Others")
}

data class SegmentState(
    val index: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedBytes: Long = 0L,
    val completed: Boolean = false
) {
    val totalBytes: Long get() = (endByte - startByte + 1L).coerceAtLeast(1L)
    val progress: Float get() = (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

data class DownloadTask(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val finalUrl: String = url,
    val fileName: String,
    val mimeType: String = "application/octet-stream",
    val category: DownloadCategory = DownloadCategory.OTHERS,
    val savePathDisplay: String = "",
    val contentUri: String? = null,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = -1L,
    val threadCount: Int = 8,
    val supportsRange: Boolean = false,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val referer: String? = null,
    val cookie: String? = null,
    val userAgent: String? = null,
    val segments: List<SegmentState> = emptyList(),
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else if (status == DownloadStatus.COMPLETED) {
            1f
        } else {
            0f
        }
}

data class SniffedLink(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val fileName: String,
    val category: DownloadCategory,
    val mimeType: String,
    val sourcePageUrl: String,
    val referer: String?,
    val cookie: String?,
    val userAgent: String?,
    val qualityTag: String? = null,
    val fileSizeBytes: Long = -1L,
    val detectedAt: Long = System.currentTimeMillis()
)

object Formatters {
    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown size"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 KB/s"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(seconds: Long): String {
        if (seconds < 0L) return "--"
        if (seconds < 60L) return "${seconds}s"
        val mins = seconds / 60L
        val remSecs = seconds % 60L
        if (mins < 60L) return "${mins}m ${remSecs}s"
        val hrs = mins / 60L
        val remMins = mins % 60L
        return "${hrs}h ${remMins}m"
    }
}
