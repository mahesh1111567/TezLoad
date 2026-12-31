package com.tezload.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tezload.app.downloader.Formatters
import com.tezload.app.downloader.SmartCategorizer
import com.tezload.app.ui.PendingDownloadDialog
import com.tezload.app.ui.theme.BrandCyan
import com.tezload.app.ui.theme.BrandEmerald
import com.tezload.app.ui.theme.BrandOrange
import com.tezload.app.ui.theme.SurfaceVariantDark
import com.tezload.app.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun SmartDownloadDialog(
    dialog: PendingDownloadDialog,
    defaultThreads: Int,
    onDismiss: () -> Unit,
    onConfirm: (fileName: String, threads: Int, startNow: Boolean) -> Unit
) {
    var fileName by remember(dialog.url) { mutableStateOf(dialog.suggestedFileName) }
    var threadSlider by remember(dialog.url) { mutableFloatStateOf(defaultThreads.toFloat()) }

    LaunchedEffect(dialog.suggestedFileName) {
        if (dialog.suggestedFileName.isNotBlank() && fileName.startsWith("tezload_")) {
            fileName = dialog.suggestedFileName
        }
    }

    val category = remember(fileName, dialog.mimeType) {
        SmartCategorizer.categorize(fileName, dialog.mimeType)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "IDM Smart Download",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "File details check karke download shuru karein",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File ka Naam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = SurfaceVariantDark,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Size: ${Formatters.formatBytes(dialog.knownSizeBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandCyan
                            )
                            if (dialog.isProbing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = BrandCyan
                                )
                                Text(
                                    text = "Check ho raha hai...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Text(
                            text = "Folder: /Download/TezLoad/${category.folderName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val rangeText = when (dialog.supportsRange) {
                            true -> "Resume & Multi-Thread: Supported (Fast!)"
                            false -> "Resume: Server support nahi karta (1x stream)"
                            null -> "Server capabilities check ho rahi hain..."
                        }
                        Text(
                            text = rangeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dialog.supportsRange == true) BrandEmerald else TextSecondary
                        )
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Speed Threads (IDM Boost)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${threadSlider.roundToInt()}x",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = BrandOrange
                        )
                    }
                    Slider(
                        value = threadSlider,
                        onValueChange = { threadSlider = it },
                        valueRange = 1f..16f,
                        steps = 14,
                        colors = SliderDefaults.colors(
                            thumbColor = BrandOrange,
                            activeTrackColor = BrandOrange
                        )
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onConfirm(fileName, threadSlider.roundToInt(), false) }
                ) {
                    Text("Queue")
                }
                Button(
                    onClick = { onConfirm(fileName, threadSlider.roundToInt(), true) },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandCyan)
                ) {
                    Text("Download", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DirectUrlInputDialog(
    onDismiss: () -> Unit,
    onSubmitUrl: (String) -> Unit
) {
    var urlInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Direct URL Download", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    text = "Koi bhi direct MP4, MKV, ZIP, APK link yahan paste karein:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("https://...") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = urlInput.trim()
                    if (trimmed.startsWith("http", ignoreCase = true)) {
                        onSubmitUrl(trimmed)
                    }
                },
                enabled = urlInput.trim().startsWith("http", ignoreCase = true)
            ) {
                Text("Aage Badhein")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Band Karein")
            }
        }
    )
}
