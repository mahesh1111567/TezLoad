package com.tezload.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tezload.app.downloader.Formatters
import com.tezload.app.ui.MainViewModel
import com.tezload.app.ui.theme.BgDark
import com.tezload.app.ui.theme.BrandCyan
import com.tezload.app.ui.theme.BrandEmerald
import com.tezload.app.ui.theme.BrandOrange
import com.tezload.app.ui.theme.SurfaceDark
import com.tezload.app.ui.theme.TextSecondary

@Composable
fun SnifferScreen(viewModel: MainViewModel) {
    val links by viewModel.sniffedLinks.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 8.dp)
    ) {
        Surface(color = SurfaceDark) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Smart Link Sniffer",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Browser mein auto-detected MP4, MKV, ZIP & APK links",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (links.isNotEmpty()) {
                    TextButton(onClick = { viewModel.mediaSniffer.clearAll() }) {
                        Text("Clear", color = BrandOrange)
                    }
                }
            }
        }

        if (links.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Radar,
                        contentDescription = null,
                        tint = BrandCyan,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Abhi Koi Link Detect Nahi Hua",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Browser tab mein koi bhi video ya download page kholein — TezLoad automatically direct links yahan capture kar lega.",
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
                items(links, key = { it.id }) { link ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = link.category.labelHinglish,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandCyan,
                                    fontWeight = FontWeight.Bold
                                )
                                if (link.qualityTag != null) {
                                    Text(
                                        text = link.qualityTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandOrange,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (link.fileSizeBytes > 0L) {
                                    Text(
                                        text = Formatters.formatBytes(link.fileSizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = link.fileName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = link.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { viewModel.probeSniffedLinkSize(link) }) {
                                    Icon(Icons.Default.Info, contentDescription = "Size Check", tint = TextSecondary)
                                }
                                IconButton(onClick = { viewModel.copyToClipboard("Link", link.url) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = TextSecondary)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = {
                                        viewModel.openDownloadDialog(
                                            url = link.url,
                                            suggestedName = link.fileName,
                                            mimeType = link.mimeType,
                                            knownSize = link.fileSizeBytes,
                                            referer = link.referer,
                                            cookie = link.cookie,
                                            userAgent = link.userAgent
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandCyan,
                                        contentColor = BgDark
                                    )
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
