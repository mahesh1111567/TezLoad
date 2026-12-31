package com.tezload.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.tezload.app.downloader.DownloadStatus
import com.tezload.app.ui.AppTab
import com.tezload.app.ui.MainViewModel
import com.tezload.app.ui.components.SmartDownloadDialog
import com.tezload.app.ui.screens.BrowserScreen
import com.tezload.app.ui.screens.DownloadsScreen
import com.tezload.app.ui.screens.SettingsScreen
import com.tezload.app.ui.screens.ShieldScreen
import com.tezload.app.ui.screens.SnifferScreen
import com.tezload.app.ui.theme.BgDark
import com.tezload.app.ui.theme.BrandCyan
import com.tezload.app.ui.theme.BrandOrange
import com.tezload.app.ui.theme.SurfaceDark
import com.tezload.app.ui.theme.TezLoadTheme
import com.tezload.app.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notificationPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Optional runtime notification permission */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestRuntimePermissions()
        handleIncomingIntent(intent)

        setContent {
            TezLoadTheme {
                val selectedTab by viewModel.selectedTab.collectAsState()
                val tasks by viewModel.downloadTasks.collectAsState()
                val sniffed by viewModel.sniffedLinks.collectAsState()
                val settingsState by viewModel.settingsState.collectAsState()
                val pendingDialog by viewModel.pendingDialog.collectAsState()
                val toastMessage by viewModel.toastMessage.collectAsState()

                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(toastMessage) {
                    val msg = toastMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearToast()
                }

                val activeDownloadsCount = tasks.count {
                    it.status == DownloadStatus.DOWNLOADING ||
                        it.status == DownloadStatus.CONNECTING ||
                        it.status == DownloadStatus.QUEUED
                }

                Scaffold(
                    containerColor = BgDark,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        NavigationBar(containerColor = SurfaceDark) {
                            AppTab.entries.forEach { tab ->
                                val icon = when (tab) {
                                    AppTab.BROWSER -> Icons.Default.Public
                                    AppTab.DOWNLOADS -> Icons.Default.Download
                                    AppTab.SNIFFER -> Icons.Default.Radar
                                    AppTab.SHIELD -> Icons.Default.Shield
                                    AppTab.SETTINGS -> Icons.Default.Settings
                                }

                                val badgeCount = when (tab) {
                                    AppTab.DOWNLOADS -> activeDownloadsCount
                                    AppTab.SNIFFER -> sniffed.size
                                    else -> 0
                                }

                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        if (badgeCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = BrandOrange) {
                                                        Text(badgeCount.toString())
                                                    }
                                                }
                                            ) {
                                                Icon(icon, contentDescription = tab.titleHinglish)
                                            }
                                        } else {
                                            Icon(icon, contentDescription = tab.titleHinglish)
                                        }
                                    },
                                    label = { Text(tab.titleHinglish) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = BrandCyan,
                                        selectedTextColor = BrandCyan,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary,
                                        indicatorColor = BrandCyan.copy(alpha = 0.14f)
                                    )
                                )
                            }
                        }
                    }
                ) { paddingValues ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        when (selectedTab) {
                            AppTab.BROWSER -> BrowserScreen(viewModel)
                            AppTab.DOWNLOADS -> DownloadsScreen(viewModel)
                            AppTab.SNIFFER -> SnifferScreen(viewModel)
                            AppTab.SHIELD -> ShieldScreen(viewModel)
                            AppTab.SETTINGS -> SettingsScreen(viewModel)
                        }
                    }
                }

                pendingDialog?.let { dialog ->
                    SmartDownloadDialog(
                        dialog = dialog,
                        defaultThreads = settingsState.defaultThreads,
                        onDismiss = { viewModel.dismissDownloadDialog() },
                        onConfirm = { fileName, threads, startNow ->
                            viewModel.confirmDownload(dialog, fileName, threads, startNow)
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.dataString ?: return
        if (data.startsWith("http://", true) || data.startsWith("https://", true)) {
            viewModel.openUrlInBrowser(data)
        }
    }

    private fun requestRuntimePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
