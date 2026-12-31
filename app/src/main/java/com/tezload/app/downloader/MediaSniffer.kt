package com.tezload.app.downloader

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

class MediaSniffer {

    private val _sniffedLinks = MutableStateFlow<List<SniffedLink>>(emptyList())
    val sniffedLinks: StateFlow<List<SniffedLink>> = _sniffedLinks.asStateFlow()

    private val mediaExtensions = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "flv", "m4v", "ts", "m3u8",
        "mp3", "m4a", "flac", "aac", "ogg", "opus",
        "zip", "rar", "7z", "tar", "gz", "iso",
        "apk", "xapk", "pdf", "epub", "srt"
    )

    private val ignoredSubstrings = listOf(
        ".js", ".css", ".png", ".jpg", ".jpeg", ".gif", ".svg", ".webp", ".woff", ".woff2", ".ico",
        "favicon", "analytics", "doubleclick", "googlesyndication"
    )

    fun inspectUrl(
        url: String,
        sourcePageUrl: String,
        cookie: String?,
        userAgent: String?
    ) {
        if (!url.startsWith("http", ignoreCase = true)) return
        val lower = url.lowercase()
        if (ignoredSubstrings.any { lower.contains(it) }) return

        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        val pathExt = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val hasMediaHint = pathExt in mediaExtensions ||
            lower.contains("mime=video") ||
            lower.contains("mime=audio") ||
            lower.contains("response-content-disposition") ||
            lower.contains("/download/") ||
            lower.contains("dl=1")

        if (!hasMediaHint) return

        val fileName = SmartCategorizer.inferFileName(url)
        val mime = guessMime(pathExt)
        val category = SmartCategorizer.categorize(fileName, mime)
        val quality = extractQualityTag(url + " " + fileName)

        addOrUpdateLink(
            SniffedLink(
                url = url,
                fileName = fileName,
                category = category,
                mimeType = mime,
                sourcePageUrl = sourcePageUrl,
                referer = sourcePageUrl,
                cookie = cookie,
                userAgent = userAgent,
                qualityTag = quality
            )
        )
    }

    fun ingestDomScanJson(
        jsonRaw: String,
        sourcePageUrl: String,
        cookie: String?,
        userAgent: String?
    ) {
        runCatching {
            val arr = JSONArray(jsonRaw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val url = obj.optString("url")
                if (!url.startsWith("http")) continue
                val label = obj.optString("label")
                val rawName = SmartCategorizer.inferFileName(url)
                val fileName = if (rawName.startsWith("tezload_") && label.isNotBlank()) {
                    SmartCategorizer.sanitizeFileName(label)
                } else {
                    rawName
                }
                val ext = fileName.substringAfterLast('.', "").lowercase()
                val mime = guessMime(ext)
                val category = SmartCategorizer.categorize(fileName, mime)
                val quality = extractQualityTag("$label $url $fileName")

                addOrUpdateLink(
                    SniffedLink(
                        url = url,
                        fileName = fileName,
                        category = category,
                        mimeType = mime,
                        sourcePageUrl = sourcePageUrl,
                        referer = sourcePageUrl,
                        cookie = cookie,
                        userAgent = userAgent,
                        qualityTag = quality
                    )
                )
            }
        }
    }

    fun updateLinkSize(url: String, sizeBytes: Long) {
        _sniffedLinks.value = _sniffedLinks.value.map {
            if (it.url == url) it.copy(fileSizeBytes = sizeBytes) else it
        }
    }

    fun clearAll() {
        _sniffedLinks.value = emptyList()
    }

    private fun addOrUpdateLink(link: SniffedLink) {
        val current = _sniffedLinks.value
        if (current.any { it.url == link.url }) return
        _sniffedLinks.value = (listOf(link) + current).take(120)
    }

    private fun extractQualityTag(text: String): String? {
        val regex = Regex("""\b(2160p|4K|1080p|720p|480p|360p|HEVC|x265|x264|10bit)\b""", RegexOption.IGNORE_CASE)
        return regex.find(text)?.value?.uppercase()
    }

    private fun guessMime(ext: String): String = when (ext) {
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "apk" -> "application/vnd.android.package-archive"
        "zip" -> "application/zip"
        "rar" -> "application/vnd.rar"
        "7z" -> "application/x-7z-compressed"
        "pdf" -> "application/pdf"
        else -> "application/octet-stream"
    }

    companion object {
        val DOM_SCAN_JS: String = """
            (function() {
                var results = [];
                var seen = {};
                function pushUrl(u, lbl) {
                    if (!u || seen[u] || !u.startsWith('http')) return;
                    seen[u] = true;
                    results.push({ url: u, label: (lbl || '').trim().slice(0, 80) });
                }
                document.querySelectorAll('video, video source, audio, audio source').forEach(function(el) {
                    pushUrl(el.currentSrc || el.src, document.title);
                });
                document.querySelectorAll('a[href]').forEach(function(a) {
                    var href = a.href || '';
                    var text = (a.innerText || a.getAttribute('download') || '').trim();
                    if (/\.(mp4|mkv|webm|avi|mov|mp3|m4a|zip|rar|7z|apk|pdf|iso)(\?|$)/i.test(href) ||
                        /download|1080p|720p|480p|hevc|direct|mirror|gdrive|fast/i.test(text + ' ' + href)) {
                        pushUrl(href, text || document.title);
                    }
                });
                return JSON.stringify(results.slice(0, 40));
            })();
        """.trimIndent()
    }
}
