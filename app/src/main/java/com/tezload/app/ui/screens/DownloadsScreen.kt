package com.tezload.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tezload.app.downloader.DownloadCategory
import com.tezload.app.downloader.DownloadStatus
import com.tezload.app.downloader.DownloadTask
import com.tezload.app.downloader.Formatters
import com.tezload.app.downloader.SegmentState
import com.tezload.app.ui.MainViewModel
import com.tezload.app.ui.components.DirectUrlInputDialog
import com.tezload.app.ui.theme.BgDark
import com.tezload.app.ui.theme.BrandAmber
import com.tezload.app.ui.theme.BrandCyan
import com.tezload.app.ui.theme.BrandEmerald
import com.tezload.app.ui.theme.BrandOrange
import com.tezload.app.ui.theme.BrandRed
import com.tezload.app.ui.theme.SurfaceDark
import com.tezload.app.ui.theme.SurfaceVariantDark
import com.tezload.app.ui.theme.TextPrimary
import com.tezload.app.ui.theme.TextSecondary

private enum class StatusFilter(val label: String) {
    ALL("Sabhi"),
    ACTIVE("Chalu"),
    PAUSED("Ruke Hue"),
    COMPLETED("Poore")
}

@Composable
fun DownloadsScreen(viewModel: MainViewModel) {
    val tasks by viewModel.downloadTasks.collectAsState()
    var statusFilter by remember { mutableStateOf(StatusFilter.ALL) }
    var categoryFilter by remember { mutableStateOf<DownloadCategory?>(null) }
    var showAddUrlDialog by remember { mutableStateOf(false) }

    val filtered = remember(tasks, statusFilter, categoryFilter) {
        tasks.filter { task ->
            val statusOk = when (statusFilter) {
                StatusFilter.ALL -> true
                StatusFilter.ACTIVE -> task.status == DownloadStatus.DOWNLOADING ||
                    task.status == DownloadStatus.CONNECTING ||
                    task.status == DownloadStatus.QUEUED ||
                    task.status == DownloadStatus.MERGING
                StatusFilter.PAUSED -> task.status == DownloadStatus.PAUSED || task.status == DownloadStatus.FAILED
                StatusFilter.COMPLETED -> task.status == DownloadStatus.COMPLETED
            }
            val catOk = categoryFilter == null || task.category == categoryFilter
            statusOk && catOk
        }
    }

    val activeSpeed = tasks.sumOf { it.speedBytesPerSec }
    val activeCount = tasks.count {
        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.CONNECTING
    }

    Scaffold(
        containerColor = BgDark,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddUrlDialog = true },
                containerColor = BrandCyan,
                contentColor = BgDark
            ) {
                Icon(Icons.Default.Add, contentDescription = "Naya URL Download")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header
            Surface(color = SurfaceDark) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "IDM Download Manager",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (activeCount > 0) {
                                    "$activeCount active • Total speed: ${Formatters.formatSpeed(activeSpeed)}"
                                } else {
                                    "Save folder: /sdcard/Download/TezLoad"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (activeCount > 0) BrandCyan else TextSecondary
                            )
                        }

                        if (activeCount > 0) {
                            TextButton(onClick = { viewModel.downloadEngine.pauseAll() }) {
                                Text("Sab Roko", color = BrandOrange, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Status filter chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = statusFilter == filter,
                                onClick = { statusFilter = filter },
                                label = { Text(filter.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = BrandCyan
                                )
                            )
                        }
                    }

                    // Category filter chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = categoryFilter == null,
                            onClick = { categoryFilter = null },
                            label = { Text("All Folders") }
                        )
                        DownloadCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = categoryFilter == cat,
                                onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                                label = { Text(cat.labelHinglish) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Koi Download Nahi Hai",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Browser mein koi file kholein ya '+' button dabakar direct URL paste karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            onPause = { viewModel.downloadEngine.pauseDownload(task.id) },
                            onResume = { viewModel.downloadEngine.resumeDownload(task.id) },
                            onOpen = { viewModel.openDownloadedFile(task) },
                            onShare = { viewModel.shareDownloadedFile(task) },
                            onDelete = { viewModel.downloadEngine.removeDownload(task.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddUrlDialog) {
        DirectUrlInputDialog(
            onDismiss = { showAddUrlDialog = false },
            onSubmitUrl = { url ->
                showAddUrlDialog = false
                viewModel.openDownloadDialog(url = url)
            }
        )
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (task.status) {
        DownloadStatus.DOWNLOADING, DownloadStatus.CONNECTING -> BrandCyan
        DownloadStatus.MERGING -> BrandAmber
        DownloadStatus.COMPLETED -> BrandEmerald
        DownloadStatus.FAILED -> BrandRed
        DownloadStatus.PAUSED, DownloadStatus.QUEUED -> TextSecondary
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = SurfaceVariantDark,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon(task.category),
                            contentDescription = null,
                            tint = BrandCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = task.status.labelHinglish,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "• ${task.category.folderName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        if (task.threadCount > 1 && task.supportsRange) {
                            Text(
                                text = "• ${task.threadCount}x Boost",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandOrange,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main progress bar
            if (task.status == DownloadStatus.CONNECTING || task.status == DownloadStatus.MERGING ||
                (task.status == DownloadStatus.DOWNLOADING && task.totalBytes <= 0L)
            ) {
                LinearProgressIndicator(
                    color = statusColor,
                    trackColor = SurfaceVariantDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            } else {
                LinearProgressIndicator(
                    progress = { task.progress },
                    color = statusColor,
                    trackColor = SurfaceVariantDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }

            // IDM-style per-segment visual graph when multi-threaded
            if (task.segments.size > 1 && task.status != DownloadStatus.COMPLETED) {
                Spacer(modifier = Modifier.height(6.dp))
                SegmentBarGraph(segments = task.segments)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pct = (task.progress * 100).toInt()
                val sizeInfo = if (task.totalBytes > 0L) {
                    "${Formatters.formatBytes(task.downloadedBytes)} / ${Formatters.formatBytes(task.totalBytes)} ($pct%)"
                } else {
                    Formatters.formatBytes(task.downloadedBytes)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sizeInfo,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    if (task.status == DownloadStatus.DOWNLOADING) {
                        Text(
                            text = "${Formatters.formatSpeed(task.speedBytesPerSec)} • Bacha samay: ${Formatters.formatEta(task.etaSeconds)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandCyan
                        )
                    } else if (!task.errorMessage.isNullOrBlank()) {
                        Text(
                            text = task.errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandRed,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (task.status) {
                        DownloadStatus.DOWNLOADING,
                        DownloadStatus.CONNECTING,
                        DownloadStatus.QUEUED -> {
                            IconButton(onClick = onPause) {
                                Icon(Icons.Default.Pause, contentDescription = "Pause", tint = BrandAmber)
                            }
                        }
                        DownloadStatus.PAUSED -> {
                            IconButton(onClick = onResume) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = BrandCyan)
                            }
                        }
                        DownloadStatus.FAILED -> {
                            IconButton(onClick = onResume) {
                                Icon(Icons.Default.Refresh, contentDescription = "Retry", tint = BrandOrange)
                            }
                        }
                        DownloadStatus.COMPLETED -> {
                            IconButton(onClick = onOpen) {
                                Icon(Icons.Default.OpenInNew, contentDescription = "Open", tint = BrandEmerald)
                            }
                            IconButton(onClick = onShare) {
                                Icon(Icons.Default.Share, contentDescription = "Share", tint = TextPrimary)
                            }
                        }
                        DownloadStatus.MERGING -> Unit
                    }

                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentBarGraph(segments: List<SegmentState>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        segments.forEach { seg ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(SurfaceVariantDark)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(seg.progress)
                        .fillMaxHeight()
                        .background(if (seg.completed) BrandEmerald else BrandOrange)
                )
            }
        }
    }
}

private fun categoryIcon(category: DownloadCategory): ImageVector = when (category) {
    DownloadCategory.MOVIES_VIDEOS -> Icons.Default.Movie
    DownloadCategory.MUSIC_AUDIO -> Icons.Default.MusicNote
    DownloadCategory.APKS_APPS -> Icons.Default.Android
    DownloadCategory.ARCHIVES_ZIP -> Icons.Default.FolderZip
    DownloadCategory.DOCUMENTS -> Icons.Default.Description
    DownloadCategory.OTHERS -> Icons.Default.InsertDriveFile
}
