package com.tezload.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tezload.app.data.ShieldLevel
import com.tezload.app.ui.MainViewModel
import com.tezload.app.ui.theme.BrandCyan
import com.tezload.app.ui.theme.BrandEmerald
import com.tezload.app.ui.theme.BrandOrange
import com.tezload.app.ui.theme.SurfaceDark
import com.tezload.app.ui.theme.SurfaceVariantDark
import com.tezload.app.ui.theme.TextSecondary

@Composable
fun ShieldScreen(viewModel: MainViewModel) {
    val settingsState by viewModel.settingsState.collectAsState()
    val stats by viewModel.shieldStats.collectAsState()
    val browserState by viewModel.browserState.collectAsState()

    var customDomainInput by remember { mutableStateOf("") }
    val currentHost = remember(browserState.currentUrl) {
        runCatching { Uri.parse(browserState.currentUrl).host?.removePrefix("www.") }.getOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Shield, contentDescription = null, tint = BrandOrange)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "TezLoad Brave-Style Shield",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ads, Popups, Trackers & Faltu Redirects Blocker",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Stats Grid Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatColumn("Ads Blocked", stats.totalAdsBlocked.toString(), BrandOrange)
                    StatColumn("Popups Blocked", stats.totalPopupsBlocked.toString(), BrandCyan)
                    StatColumn("Trackers", stats.totalTrackersBlocked.toString(), BrandEmerald)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Andaza Data Bachat: ${String.format("%.1f MB", stats.estimatedDataSavedMb)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { viewModel.settings.resetShieldStats() }) {
                        Text("Stats Reset", color = TextSecondary)
                    }
                }
            }
        }

        // Current Site Whitelist Quick Toggle
        if (!currentHost.isNullOrBlank()) {
            val isWhitelisted = viewModel.adBlockEngine.isHostWhitelisted(currentHost)
            Surface(
                color = SurfaceDark,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Current Site: $currentHost",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isWhitelisted) "Is site par Shield band hai (Whitelisted)" else "Is site par Shield active hai",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isWhitelisted) BrandOrange else BrandEmerald
                        )
                    }
                    OutlinedButton(onClick = { viewModel.settings.toggleWhitelist(currentHost) }) {
                        Text(if (isWhitelisted) "Shield Chalu" else "Whitelist")
                    }
                }
            }
        }

        // Protection Level
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Protection Level",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                ShieldLevel.entries.forEach { level ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setShieldLevel(level) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settingsState.shieldLevel == level,
                            onClick = { viewModel.setShieldLevel(level) },
                            colors = RadioButtonDefaults.colors(selectedColor = BrandOrange)
                        )
                        Text(
                            text = level.labelHinglish,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        // Shield Feature Toggles
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShieldSwitchRow(
                    title = "Popup & New-Tab Redirect Blocker",
                    subtitle = "Bina click kiye khulne wale ad tabs aur redirects roke",
                    checked = settingsState.blockPopups,
                    onCheckedChange = { viewModel.settings.setBlockPopups(it) }
                )
                ShieldSwitchRow(
                    title = "Cosmetic Ad & Overlay Hider",
                    subtitle = "Page ke banner ads aur transparent clickjacking boxes chhupaye",
                    checked = settingsState.cosmeticFiltering,
                    onCheckedChange = { viewModel.settings.setCosmeticFiltering(it) }
                )
            }
        }

        // Custom Domain Blocklist
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Custom Ad Domain Blocklist",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customDomainInput,
                        onValueChange = { customDomainInput = it },
                        placeholder = { Text("example-ads.com") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (customDomainInput.isNotBlank()) {
                                viewModel.settings.addCustomBlockedHost(customDomainInput)
                                customDomainInput = ""
                                viewModel.showToast("Domain blocklist mein add ho gaya!")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add")
                    }
                }

                settingsState.customBlockedHosts.forEach { host ->
                    Surface(
                        color = SurfaceVariantDark,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = host, style = MaterialTheme.typography.bodyMedium)
                            IconButton(onClick = { viewModel.settings.removeCustomBlockedHost(host) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun ShieldSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = BrandOrange)
        )
    }
}
