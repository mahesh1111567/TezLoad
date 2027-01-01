package com.tezload.app.downloader

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import androidx.core.content.FileProvider
import com.tezload.app.data.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class ProbeResult(
    val finalUrl: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val supportsRange: Boolean
)

class MultiThreadDownloadEngine(
    private val context: Context,
    private val settings: AppSettings,
    private val database: DownloadDatabase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateMutex = Mutex()
    private val activeJobs = HashMap<String, Job>()
    private val autoRefreshed = HashSet<String>()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .addNetworkInterceptor { chain ->
            // Redirect ke baad bhi WebView ke fresh cookies attach karein (signed/auth CDN links ke liye)
            val req = chain.request()
            val liveCookie = runCatching {
                CookieManager.getInstance().getCookie(req.url.toString())
            }.getOrNull()
            val merged = mergeCookies(req.header("Cookie"), liveCookie)
            if (merged != null) {
                chain.proceed(req.newBuilder().header("Cookie", merged).build())
            } else {
                chain.proceed(req)
            }
        }
        .build()

    private class ExpiredLinkException : IOException("Link expire ho gaya (HTTP 403)")

    private fun mergeCookies(vararg sources: String?): String? {
        val pairs = LinkedHashMap<String, String>()
        sources.filterNotNull().forEach { raw ->
            raw.split(';').forEach { part ->
                val trimmed = part.trim()
                if (trimmed.isEmpty()) return@forEach
                val eq = trimmed.indexOf('=')
                if (eq > 0) pairs[trimmed.substring(0, eq).trim()] = trimmed.substring(eq + 1).trim()
            }
        }
        return if (pairs.isEmpty()) null else pairs.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    init {
        scope.launch {
            _tasks.value = database.loadAll()
        }
    }

    suspend fun probeUrl(
        url: String,
        referer: String? = null,
        cookie: String? = null,
        userAgent: String? = null
    ): ProbeResult? {
        return runCatching {
            val headReq = buildRequest(url, referer, cookie, userAgent).head().build()
            client.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val finalUrl = resp.request.url.toString()
                    val disposition = resp.header("Content-Disposition")
                    val mime = resp.header("Content-Type")?.substringBefore(';')?.trim()
                        ?: "application/octet-stream"
                    val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    val acceptRanges = resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                    if (len > 0L || acceptRanges) {
                        return@runCatching ProbeResult(
                            finalUrl = finalUrl,
                            fileName = SmartCategorizer.inferFileName(finalUrl, disposition, mime),
                            mimeType = mime,
                            totalBytes = len,
                            supportsRange = acceptRanges
                        )
                    }
                }
            }

            // Fallback: GET with Range: bytes=0-0 (works when server rejects HEAD)
            val rangeReq = buildRequest(url, referer, cookie, userAgent)
                .get()
                .header("Range", "bytes=0-0")
                .build()
            client.newCall(rangeReq).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                val disposition = resp.header("Content-Disposition")
                val mime = resp.header("Content-Type")?.substringBefore(';')?.trim()
                    ?: "application/octet-stream"
                val contentRange = resp.header("Content-Range")
                val parsedTotal = parseTotalFromContentRange(contentRange)
                    ?: resp.header("Content-Length")?.toLongOrNull()
                    ?: -1L
                val supportsRange = resp.code == 206 ||
                    resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true

                ProbeResult(
                    finalUrl = finalUrl,
                    fileName = SmartCategorizer.inferFileName(finalUrl, disposition, mime),
                    mimeType = mime,
                    totalBytes = parsedTotal,
                    supportsRange = supportsRange
                )
            }
        }.getOrNull()
    }

    fun enqueueDownload(
        url: String,
        customFileName: String? = null,
        threadCount: Int = settings.state.value.defaultThreads,
        mimeType: String? = null,
        knownSizeBytes: Long = -1L,
        referer: String? = null,
        cookie: String? = null,
        userAgent: String? = null,
        startImmediately: Boolean = true
    ): DownloadTask {
        val rawName = customFileName?.takeIf { it.isNotBlank() }
            ?: SmartCategorizer.inferFileName(url, null, mimeType)
        val cleanName = SmartCategorizer.sanitizeFileName(rawName, mimeType)
        val resolvedMime = mimeType ?: "application/octet-stream"
        val category = SmartCategorizer.categorize(cleanName, resolvedMime)

        val task = DownloadTask(
            url = url,
            finalUrl = url,
            fileName = cleanName,
            mimeType = resolvedMime,
            category = category,
            savePathDisplay = "/sdcard/Download/TezLoad/${category.folderName}/$cleanName",
            totalBytes = knownSizeBytes,
            threadCount = threadCount.coerceIn(1, 16),
            status = if (startImmediately) DownloadStatus.QUEUED else DownloadStatus.PAUSED,
            referer = referer,
            cookie = cookie,
            userAgent = userAgent
        )

        scope.launch {
            stateMutex.withLock {
                val updated = listOf(task) + _tasks.value
                _tasks.value = updated
                database.upsert(task)
            }
            if (startImmediately) {
                DownloadForegroundService.startOrUpdate(context)
                scheduleQueue()
            }
        }
        return task
    }

    fun pauseDownload(taskId: String) {
        scope.launch {
            activeJobs[taskId]?.cancel()
            activeJobs.remove(taskId)
            updateTask(taskId) { current ->
                if (current.status == DownloadStatus.COMPLETED) current
                else current.copy(
                    status = DownloadStatus.PAUSED,
                    speedBytesPerSec = 0L,
                    etaSeconds = -1L
                )
            }
            scheduleQueue()
        }
    }

    fun pauseAll() {
        scope.launch {
            activeJobs.values.forEach { it.cancel() }
            activeJobs.clear()
            stateMutex.withLock {
                val updated = _tasks.value.map { task ->
                    if (task.status == DownloadStatus.DOWNLOADING ||
                        task.status == DownloadStatus.CONNECTING ||
                        task.status == DownloadStatus.QUEUED
                    ) {
                        val paused = task.copy(
                            status = DownloadStatus.PAUSED,
                            speedBytesPerSec = 0L,
                            etaSeconds = -1L
                        )
                        database.upsert(paused)
                        paused
                    } else task
                }
                _tasks.value = updated
            }
        }
    }

    fun resumeDownload(taskId: String) {
        scope.launch {
            autoRefreshed.remove(taskId)
            val current = _tasks.value.firstOrNull { it.id == taskId }
            val wasExpired = current?.errorMessage?.contains("403") == true
            val refreshed = if (wasExpired) refreshExpiredLink(taskId, force = true) else false
            if (!refreshed) {
                updateTask(taskId) { task ->
                    if (task.status == DownloadStatus.COMPLETED) task
                    else task.copy(
                        status = DownloadStatus.QUEUED,
                        errorMessage = null
                    )
                }
            }
            DownloadForegroundService.startOrUpdate(context)
            scheduleQueue()
        }
    }

    fun removeDownload(taskId: String, deleteParts: Boolean = true) {
        scope.launch {
            activeJobs[taskId]?.cancel()
            activeJobs.remove(taskId)
            if (deleteParts) {
                stagingDir(taskId).deleteRecursively()
            }
            stateMutex.withLock {
                _tasks.value = _tasks.value.filterNot { it.id == taskId }
                database.delete(taskId)
            }
            scheduleQueue()
        }
    }

    private fun scheduleQueue() {
        scope.launch {
            val maxConcurrent = settings.state.value.maxConcurrentDownloads
            val toLaunch = stateMutex.withLock {
                val runningCount = _tasks.value.count {
                    it.status == DownloadStatus.CONNECTING ||
                        it.status == DownloadStatus.DOWNLOADING ||
                        it.status == DownloadStatus.MERGING
                }
                val slots = (maxConcurrent - runningCount).coerceAtLeast(0)
                if (slots == 0) emptyList()
                else _tasks.value
                    .filter { it.status == DownloadStatus.QUEUED && !activeJobs.containsKey(it.id) }
                    .takeLast(slots)
                    .reversed()
            }

            toLaunch.forEach { task ->
                val job = scope.launch {
                    runDownloadTask(task.id)
                }
                activeJobs[task.id] = job
            }
        }
    }

    private suspend fun refreshExpiredLink(taskId: String, force: Boolean = false): Boolean {
        if (!force && !autoRefreshed.add(taskId)) return false
        val task = _tasks.value.firstOrNull { it.id == taskId } ?: return false

        // Original (pre-redirect) URL dobara probe karein taaki naya signed/expiring token mile
        val candidates = listOf(task.url, task.finalUrl).distinct()
        for (candidate in candidates) {
            val freshProbe = probeUrl(
                url = candidate,
                referer = task.referer,
                cookie = task.cookie,
                userAgent = task.userAgent
            ) ?: continue

            val freshCookie = mergeCookies(
                task.cookie,
                runCatching { CookieManager.getInstance().getCookie(freshProbe.finalUrl) }.getOrNull()
            )
            val newFinalUrl = freshProbe.finalUrl

            // purane signed token ke parts naye token ke saath match nahi karte, isliye reset
            stagingDir(taskId).deleteRecursively()
            updateTask(taskId) {
                it.copy(
                    finalUrl = newFinalUrl,
                    totalBytes = if (freshProbe.totalBytes > 0L) freshProbe.totalBytes else it.totalBytes,
                    downloadedBytes = 0L,
                    supportsRange = freshProbe.supportsRange,
                    cookie = freshCookie ?: it.cookie,
                    segments = emptyList(),
                    errorMessage = null,
                    status = DownloadStatus.QUEUED
                )
            }
            return true
        }
        return false
    }

    private suspend fun runDownloadTask(taskId: String) {
        try {
            val initialTask = _tasks.value.firstOrNull { it.id == taskId } ?: return

            if (settings.state.value.wifiOnly && !isOnWifiOrEthernet()) {
                updateTask(taskId) {
                    it.copy(
                        status = DownloadStatus.PAUSED,
                        errorMessage = "Wi-Fi Only mode chalu hai — Wi-Fi connect karein",
                        speedBytesPerSec = 0L
                    )
                }
                return
            }

            updateTask(taskId) {
                it.copy(status = DownloadStatus.CONNECTING, errorMessage = null)
            }

            var probe = probeUrl(
                url = initialTask.finalUrl,
                referer = initialTask.referer,
                cookie = initialTask.cookie,
                userAgent = initialTask.userAgent
            )
            // Purana signed finalUrl expire ho gaya ho to original URL se fresh redirect nikalayein
            if (probe == null && initialTask.url != initialTask.finalUrl) {
                probe = probeUrl(
                    url = initialTask.url,
                    referer = initialTask.referer,
                    cookie = initialTask.cookie,
                    userAgent = initialTask.userAgent
                )
            }

            val resolvedUrl = probe?.finalUrl ?: initialTask.finalUrl
            val resolvedTotal = if (initialTask.totalBytes > 0L) initialTask.totalBytes else (probe?.totalBytes ?: -1L)
            val supportsRange = probe?.supportsRange ?: initialTask.supportsRange
            val resolvedMime = if (initialTask.mimeType == "application/octet-stream" && probe != null) {
                probe.mimeType
            } else {
                initialTask.mimeType
            }
            val resolvedName = if (initialTask.fileName.startsWith("tezload_") && probe != null) {
                probe.fileName
            } else {
                initialTask.fileName
            }
            val category = SmartCategorizer.categorize(resolvedName, resolvedMime)

            val canMultiThread = supportsRange && resolvedTotal > 512L * 1024L && initialTask.threadCount > 1
            val effectiveThreads = if (canMultiThread) initialTask.threadCount else 1

            val segments = buildOrRestoreSegments(
                taskId = taskId,
                existing = initialTask.segments,
                totalBytes = resolvedTotal,
                threadCount = effectiveThreads
            )

            val currentTask = updateTask(taskId) {
                it.copy(
                    finalUrl = resolvedUrl,
                    fileName = resolvedName,
                    mimeType = resolvedMime,
                    category = category,
                    savePathDisplay = "/sdcard/Download/TezLoad/${category.folderName}/$resolvedName",
                    totalBytes = resolvedTotal,
                    supportsRange = canMultiThread,
                    threadCount = effectiveThreads,
                    segments = segments,
                    status = DownloadStatus.DOWNLOADING
                )
            } ?: return

            if (canMultiThread && segments.size > 1) {
                downloadMultiThreaded(currentTask)
            } else {
                downloadSingleStream(currentTask)
            }

            // Merge & write to /sdcard/Download/TezLoad/<Category>
            updateTask(taskId) {
                it.copy(
                    status = DownloadStatus.MERGING,
                    speedBytesPerSec = 0L,
                    etaSeconds = 0L
                )
            }

            val savedUri = mergeAndSaveToDownloads(
                taskId = taskId,
                fileName = resolvedName,
                mimeType = resolvedMime,
                category = category,
                segmentCount = if (canMultiThread) segments.size else 1
            )

            stagingDir(taskId).deleteRecursively()

            val finalBytes = if (resolvedTotal > 0L) resolvedTotal else {
                _tasks.value.firstOrNull { it.id == taskId }?.downloadedBytes ?: 0L
            }

            updateTask(taskId) {
                it.copy(
                    status = DownloadStatus.COMPLETED,
                    downloadedBytes = finalBytes,
                    totalBytes = if (it.totalBytes > 0L) it.totalBytes else finalBytes,
                    contentUri = savedUri.toString(),
                    speedBytesPerSec = 0L,
                    etaSeconds = 0L,
                    segments = it.segments.map { seg -> seg.copy(completed = true, downloadedBytes = seg.totalBytes) }
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: ExpiredLinkException) {
            val refreshed = refreshExpiredLink(taskId)
            if (!refreshed) {
                updateTask(taskId) {
                    it.copy(
                        status = DownloadStatus.FAILED,
                        speedBytesPerSec = 0L,
                        etaSeconds = -1L,
                        errorMessage = "Access Denied (403) — Link expire ho gaya. Browser mein page refresh karke fresh link se dobara download karein"
                    )
                }
            }
        } catch (e: Exception) {
            updateTask(taskId) {
                it.copy(
                    status = DownloadStatus.FAILED,
                    speedBytesPerSec = 0L,
                    etaSeconds = -1L,
                    errorMessage = friendlyError(e)
                )
            }
        } finally {
            activeJobs.remove(taskId)
            scheduleQueue()
        }
    }

    private suspend fun downloadMultiThreaded(task: DownloadTask) = coroutineScope {
        val dir = stagingDir(task.id).apply { mkdirs() }
        val segCounters = Array(task.segments.size) { idx ->
            val partFile = File(dir, "part.$idx")
            val onDisk = if (partFile.exists()) partFile.length() else 0L
            AtomicLong(onDisk.coerceAtMost(task.segments[idx].totalBytes))
        }

        val tickerJob = launchProgressTicker(task.id, task.totalBytes, task.segments, segCounters)

        try {
            val jobs = task.segments.map { seg ->
                async(Dispatchers.IO) {
                    val partFile = File(dir, "part.${seg.index}")
                    val already = if (partFile.exists()) partFile.length() else 0L
                    if (already >= seg.totalBytes) {
                        segCounters[seg.index].set(seg.totalBytes)
                        return@async
                    }

                    val startOffset = seg.startByte + already
                    val req = buildRequest(task.finalUrl, task.referer, task.cookie, task.userAgent)
                        .get()
                        .header("Range", "bytes=$startOffset-${seg.endByte}")
                        .build()

                    client.newCall(req).execute().use { resp ->
                        if (resp.code == 403) throw ExpiredLinkException()
                        if (resp.code != 206 && !(resp.code == 200 && startOffset == 0L)) {
                            throw IOException("Server ne segment range reject kiya (HTTP ${resp.code})")
                        }
                        val body = resp.body ?: throw IOException("Empty response body")
                        body.byteStream().use { input ->
                            FileOutputStream(partFile, already > 0L).use { output ->
                                val buffer = ByteArray(32 * 1024)
                                var remaining = seg.totalBytes - already
                                while (isActive && remaining > 0L) {
                                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                                    val read = input.read(buffer, 0, toRead)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    remaining -= read
                                    segCounters[seg.index].addAndGet(read.toLong())
                                }
                            }
                        }
                    }
                }
            }
            jobs.awaitAll()
        } finally {
            tickerJob.cancel()
        }
    }

    private suspend fun downloadSingleStream(task: DownloadTask) = coroutineScope {
        val dir = stagingDir(task.id).apply { mkdirs() }
        val partFile = File(dir, "part.0")
        val existing = if (task.supportsRange && partFile.exists()) partFile.length() else 0L
        val counter = Array(1) { AtomicLong(existing) }
        val segList = listOf(
            SegmentState(
                index = 0,
                startByte = 0L,
                endByte = (task.totalBytes - 1L).coerceAtLeast(0L),
                downloadedBytes = existing
            )
        )

        val tickerJob = launchProgressTicker(task.id, task.totalBytes, segList, counter)

        try {
            val reqBuilder = buildRequest(task.finalUrl, task.referer, task.cookie, task.userAgent).get()
            if (task.supportsRange && existing > 0L) {
                reqBuilder.header("Range", "bytes=$existing-")
            } else if (partFile.exists() && !task.supportsRange) {
                partFile.delete()
                counter[0].set(0L)
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 403) throw ExpiredLinkException()
                if (!resp.isSuccessful) {
                    throw IOException("HTTP Error ${resp.code}: ${resp.message}")
                }
                val append = resp.code == 206 && existing > 0L
                val body = resp.body ?: throw IOException("Empty response body")
                body.byteStream().use { input ->
                    FileOutputStream(partFile, append).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            counter[0].addAndGet(read.toLong())
                        }
                    }
                }
            }
        } finally {
            tickerJob.cancel()
        }
    }

    private fun CoroutineScope.launchProgressTicker(
        taskId: String,
        totalBytes: Long,
        baseSegments: List<SegmentState>,
        counters: Array<AtomicLong>
    ): Job = launch {
        var lastBytes = counters.sumOf { it.get() }
        var lastTime = System.currentTimeMillis()
        var emaSpeed = 0.0
        var tickCount = 0

        while (isActive) {
            delay(450L)
            val now = System.currentTimeMillis()
            val currentBytes = counters.sumOf { it.get() }
            val dtSec = ((now - lastTime).coerceAtLeast(1L)) / 1000.0
            val instantSpeed = ((currentBytes - lastBytes).coerceAtLeast(0L)) / dtSec
            emaSpeed = if (emaSpeed == 0.0) instantSpeed else (0.35 * instantSpeed + 0.65 * emaSpeed)

            val speedLong = emaSpeed.toLong()
            val eta = if (totalBytes > 0L && speedLong > 0L) {
                ((totalBytes - currentBytes).coerceAtLeast(0L)) / speedLong
            } else -1L

            val updatedSegments = baseSegments.mapIndexed { idx, seg ->
                val done = counters.getOrNull(idx)?.get() ?: seg.downloadedBytes
                seg.copy(
                    downloadedBytes = done,
                    completed = totalBytes > 0L && done >= seg.totalBytes
                )
            }

            tickCount++
            val persistNow = (tickCount % 4 == 0)
            updateTask(taskId, persist = persistNow) {
                it.copy(
                    downloadedBytes = currentBytes,
                    speedBytesPerSec = speedLong,
                    etaSeconds = eta,
                    segments = updatedSegments
                )
            }

            lastBytes = currentBytes
            lastTime = now
        }
    }

    private fun mergeAndSaveToDownloads(
        taskId: String,
        fileName: String,
        mimeType: String,
        category: DownloadCategory,
        segmentCount: Int
    ): Uri {
        val dir = stagingDir(taskId)
        val buffer = ByteArray(64 * 1024)

        fun copyParts(out: OutputStream) {
            for (i in 0 until segmentCount) {
                val part = File(dir, "part.$i")
                if (!part.exists()) continue
                FileInputStream(part).use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                    }
                }
            }
            out.flush()
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/TezLoad/${category.folderName}"
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("MediaStore mein file create nahi ho payi")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    copyParts(out)
                } ?: throw IOException("Output stream khul nahi paya")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = File(downloadsDir, "TezLoad/${category.folderName}").apply { mkdirs() }
            val outFile = uniqueFile(targetDir, fileName)
            FileOutputStream(outFile).use { out ->
                copyParts(out)
            }
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf(mimeType), null)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }
    }

    private fun buildOrRestoreSegments(
        taskId: String,
        existing: List<SegmentState>,
        totalBytes: Long,
        threadCount: Int
    ): List<SegmentState> {
        val dir = stagingDir(taskId)
        if (existing.isNotEmpty() && existing.size == threadCount && totalBytes > 0L) {
            return existing.map { seg ->
                val part = File(dir, "part.${seg.index}")
                val onDisk = if (part.exists()) part.length().coerceAtMost(seg.totalBytes) else 0L
                seg.copy(downloadedBytes = onDisk, completed = onDisk >= seg.totalBytes)
            }
        }

        if (totalBytes <= 0L || threadCount <= 1) {
            val part = File(dir, "part.0")
            val onDisk = if (part.exists()) part.length() else 0L
            return listOf(
                SegmentState(
                    index = 0,
                    startByte = 0L,
                    endByte = (totalBytes - 1L).coerceAtLeast(0L),
                    downloadedBytes = onDisk
                )
            )
        }

        dir.deleteRecursively()
        val chunkSize = totalBytes / threadCount
        return List(threadCount) { idx ->
            val start = idx * chunkSize
            val end = if (idx == threadCount - 1) totalBytes - 1L else ((idx + 1) * chunkSize - 1L)
            SegmentState(index = idx, startByte = start, endByte = end)
        }
    }

    private fun buildRequest(
        url: String,
        referer: String?,
        cookie: String?,
        userAgent: String?
    ): Request.Builder {
        val liveCookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
        val mergedCookie = mergeCookies(cookie, liveCookie)
        val effectiveReferer = referer?.takeIf { it.isNotBlank() }
            ?: runCatching {
                val parsed = java.net.URI(url)
                if (parsed.host != null) "${parsed.scheme}://${parsed.host}/" else null
            }.getOrNull()
        return Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                userAgent ?: "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9,hi;q=0.8")
            .apply {
                if (!effectiveReferer.isNullOrBlank()) header("Referer", effectiveReferer)
                if (!mergedCookie.isNullOrBlank()) header("Cookie", mergedCookie)
            }
    }

    private suspend fun updateTask(
        taskId: String,
        persist: Boolean = true,
        transform: (DownloadTask) -> DownloadTask
    ): DownloadTask? = stateMutex.withLock {
        var result: DownloadTask? = null
        val updated = _tasks.value.map { task ->
            if (task.id == taskId) {
                transform(task).also {
                    result = it
                    if (persist) database.upsert(it)
                }
            } else task
        }
        _tasks.value = updated
        result
    }

    private fun stagingDir(taskId: String): File = File(context.filesDir, "dl_parts/$taskId")

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var count = 1
        while (candidate.exists()) {
            val nextName = if (ext.isNotEmpty()) "$base ($count).$ext" else "$base ($count)"
            candidate = File(dir, nextName)
            count++
        }
        return candidate
    }

    private fun parseTotalFromContentRange(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val slash = header.substringAfter('/', "").trim()
        return slash.toLongOrNull()
    }

    private fun isOnWifiOrEthernet(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun friendlyError(e: Exception): String {
        val msg = e.message ?: "Network error"
        return when {
            msg.contains("403") -> "Access Denied (403) — Link expire ho gaya. Browser mein page refresh karke fresh link se dobara download karein"
            msg.contains("404") -> "File server par nahi mili (404)"
            msg.contains("timeout", ignoreCase = true) -> "Connection timeout — Dubara try karein"
            msg.contains("Unable to resolve host", ignoreCase = true) -> "Internet connection check karein"
            else -> msg
        }
    }
}
