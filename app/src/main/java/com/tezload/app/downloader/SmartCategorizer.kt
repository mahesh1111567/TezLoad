package com.tezload.app.downloader

import android.net.Uri
import android.webkit.MimeTypeMap
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object SmartCategorizer {

    private val videoExts = setOf("mp4", "mkv", "avi", "mov", "webm", "flv", "ts", "m4v", "3gp", "m3u8")
    private val audioExts = setOf("mp3", "m4a", "flac", "wav", "aac", "ogg", "opus", "wma")
    private val apkExts = setOf("apk", "xapk", "apkm", "apks")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso")
    private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub", "srt", "ass")

    fun categorize(fileName: String, mimeType: String?): DownloadCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = mimeType?.lowercase().orEmpty()

        return when {
            ext in videoExts || mime.startsWith("video/") -> DownloadCategory.MOVIES_VIDEOS
            ext in audioExts || mime.startsWith("audio/") -> DownloadCategory.MUSIC_AUDIO
            ext in apkExts || mime == "application/vnd.android.package-archive" -> DownloadCategory.APKS_APPS
            ext in archiveExts || mime.contains("zip") || mime.contains("rar") || mime.contains("7z") ->
                DownloadCategory.ARCHIVES_ZIP
            ext in docExts || mime.startsWith("text/") || mime == "application/pdf" -> DownloadCategory.DOCUMENTS
            else -> DownloadCategory.OTHERS
        }
    }

    fun inferFileName(
        url: String,
        contentDisposition: String? = null,
        mimeType: String? = null
    ): String {
        val fromDisposition = parseContentDisposition(contentDisposition)
        if (!fromDisposition.isNullOrBlank()) {
            return sanitizeFileName(fromDisposition, mimeType)
        }

        val uri = runCatching { Uri.parse(url) }.getOrNull()
        val queryName = uri?.getQueryParameter("filename")
            ?: uri?.getQueryParameter("file")
            ?: uri?.getQueryParameter("name")
            ?: uri?.getQueryParameter("title")

        if (!queryName.isNullOrBlank()) {
            return sanitizeFileName(queryName, mimeType)
        }

        val lastSegment = uri?.lastPathSegment.orEmpty()
        if (lastSegment.isNotBlank()) {
            return sanitizeFileName(lastSegment, mimeType)
        }

        return sanitizeFileName("tezload_${System.currentTimeMillis()}", mimeType)
    }

    fun parseContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val utf8Match = Regex("""filename\*=UTF-8''([^;]+)""", RegexOption.IGNORE_CASE).find(header)
        if (utf8Match != null) {
            return runCatching {
                URLDecoder.decode(utf8Match.groupValues[1].trim(), StandardCharsets.UTF_8.name())
            }.getOrNull()
        }
        val plainMatch = Regex("""filename="?([^";]+)"?""", RegexOption.IGNORE_CASE).find(header)
        return plainMatch?.groupValues?.getOrNull(1)?.trim()
    }

    fun sanitizeFileName(raw: String, mimeType: String? = null): String {
        val decoded = runCatching {
            URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
        }.getOrDefault(raw)

        var cleaned = decoded
            .replace(Regex("""[\\/:*?"<>|\r\n]+"""), "_")
            .trim()
            .take(160)

        if (cleaned.isBlank() || cleaned == "_") {
            cleaned = "file_${System.currentTimeMillis()}"
        }

        if (!cleaned.contains('.') && !mimeType.isNullOrBlank()) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType.substringBefore(';').trim())
            if (!ext.isNullOrBlank()) {
                cleaned = "$cleaned.$ext"
            }
        }
        return cleaned
    }
}
