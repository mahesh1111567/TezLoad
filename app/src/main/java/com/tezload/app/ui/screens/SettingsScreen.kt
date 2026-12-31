package com.tezload.app.ui.screens

import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tezload.app.ui.MainViewModel
import com.tezload.app.ui.theme.BrandCyan
import com.tezload.app.ui.theme.BrandOrange
import com.tezload.app.ui.theme.SurfaceDark
import com.tezload.app.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val state by viewModel.settingsState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "TezLoad Settings",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "IDM Speed & Queue Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandCyan
                )

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Default Multi-Thread Connections", fontWeight = FontWeight.Medium)
                        Text("${state.defaultThreads}x", color = BrandOrange, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = state.defaultThreads.toFloat(),
                        onValueChange = { viewModel.settings.setDefaultThreads(it.roundToInt()) },
                        valueRange = 1f..16f,
                        steps = 14,
                        colors = SliderDefaults.colors(thumbColor = BrandOrange, activeTrackColor = BrandOrange)
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ek Saath Chalne Wale Downloads", fontWeight = FontWeight.Medium)
                        Text("${state.maxConcurrentDownloads}", color = BrandCyan, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = state.maxConcurrentDownloads.toFloat(),
                        onValueChange = { viewModel.settings.setMaxConcurrentDownloads(it.roundToInt()) },
                        valueRange = 1f..5f,
                        steps = 3,
                        colors = SliderDefaults.colors(thumbColor = BrandCyan, activeTrackColor = BrandCyan)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sirf Wi-Fi Par Download Karein", fontWeight = FontWeight.Medium)
                        Text(
                            "Mobile data bachane ke liye on rakhein",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.wifiOnly,
                        onCheckedChange = { viewModel.settings.setWifiOnly(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = BrandCyan)
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Storage & Smart Folders",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandCyan
                )
                Text(
                    text = "Saari downloaded files automatic category ke hisab se Phone Downloads mein save hoti hain:\n" +
                        "• /sdcard/Download/TezLoad/Movies_Videos\n" +
                        "• /sdcard/Download/TezLoad/APKs_Apps\n" +
                        "• /sdcard/Download/TezLoad/Archives_Zip\n" +
                        "• /sdcard/Download/TezLoad/Music_Audio\n" +
                        "• /sdcard/Download/TezLoad/Documents",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Browser Privacy & Data",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandCyan
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Desktop Browser Mode", fontWeight = FontWeight.Medium)
                        Text(
                            "Websites ko desktop version mein kholein",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.desktopMode,
                        onCheckedChange = { viewModel.settings.setDesktopMode(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = BrandCyan)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        CookieManager.getInstance().removeAllCookies(null)
                        CookieManager.getInstance().flush()
                        WebStorage.getInstance().deleteAllData()
                        viewModel.showToast("Browser cookies & site data saaf ho gaya!")
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandOrange),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Browser Cookies & Cache Saaf Karein")
                }
            }
        }
    }
}
