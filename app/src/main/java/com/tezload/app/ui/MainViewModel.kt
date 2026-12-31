package com.tezload.app.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tezload.app.TezLoadApp
import com.tezload.app.data.SettingsState
import com.tezload.app.data.ShieldLevel
import com.tezload.app.data.ShieldStats
import com.tezload.app.downloader.DownloadTask
import com.tezload.app.downloader.SmartCategorizer
import com.tezload.app.downloader.SniffedLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(val titleHinglish: String) {
    BROWSER("Browser"),
    DOWNLOADS("Downloads"),
    SNIFFER("Sniffer"),
    SHIELD("Shield"),
    SETTINGS("Settings")
}

data class PendingDownloadDialog(
    val url: String,
    val suggestedFileName: String,
    val mimeType: String,
    val knownSizeBytes: Long = -1L,
    val supportsRange: Boolean? = null,
    val isProbing: Boolean = true,
    val referer: String? = null,
    val cookie: String? = null,
    val userAgent: String? = null
)

data class BrowserUiState(
    val currentUrl: String = "",
    val pageTitle: String = "TezLoad Home",
    val isLoading: Boolean = false,
    val loadProgress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val pageBlockedCount: Int = 0,
    val lastBlockedPopupUrl: String? = null,
    val showHome: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TezLoadApp
    val settings = app.settings
    val adBlockEngine = app.adBlockEngine
    val downloadEngine = app.downloadEngine
    val mediaSniffer = app.mediaSniffer

    val settingsState: StateFlow<SettingsState> = settings.state
    val shieldStats: StateFlow<ShieldStats> = settings.shieldStats
    val downloadTasks: StateFlow<List<DownloadTask>> = downloadEngine.tasks
    val sniffedLinks: StateFlow<List<SniffedLink>> = mediaSniffer.sniffedLinks

    private val _selectedTab = MutableStateFlow(AppTab.BROWSER)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _browserState = MutableStateFlow(BrowserUiState())
    val browserState: StateFlow<BrowserUiState> = _browserState.asStateFlow()

    private val _pendingDialog = MutableStateFlow<PendingDownloadDialog?>(null)
    val pendingDialog: StateFlow<PendingDownloadDialog?> = _pendingDialog.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun updateBrowserState(transform: (BrowserUiState) -> BrowserUiState) {
        _browserState.value = transform(_browserState.value)
    }

    fun openUrlInBrowser(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val resolved = when {
            trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${Uri.encode(trimmed)}"
        }
        _browserState.value = _browserState.value.copy(
            currentUrl = resolved,
            showHome = false,
            pageBlockedCount = 0,
            lastBlockedPopupUrl = null
        )
        _selectedTab.value = AppTab.BROWSER
    }

    fun goHome() {
        _browserState.value = BrowserUiState(showHome = true)
    }

    fun dismissBlockedPopupBanner() {
        _browserState.value = _browserState.value.copy(lastBlockedPopupUrl = null)
    }

    fun openDownloadDialog(
        url: String,
        suggestedName: String? = null,
        mimeType: String? = null,
        knownSize: Long = -1L,
        referer: String? = null,
        cookie: String? = null,
        userAgent: String? = null
    ) {
        val initialName = suggestedName?.takeIf { it.isNotBlank() }
            ?: SmartCategorizer.inferFileName(url, null, mimeType)

        _pendingDialog.value = PendingDownloadDialog(
            url = url,
            suggestedFileName = initialName,
            mimeType = mimeType ?: "application/octet-stream",
            knownSizeBytes = knownSize,
            isProbing = true,
            referer = referer,
            cookie = cookie,
            userAgent = userAgent
        )

        viewModelScope.launch {
            val probe = withContext(Dispatchers.IO) {
                downloadEngine.probeUrl(url, referer, cookie, userAgent)
            }
            val current = _pendingDialog.value
            if (current != null && current.url == url) {
                _pendingDialog.value = current.copy(
                    suggestedFileName = if (suggestedName.isNullOrBlank() && probe != null) probe.fileName else current.suggestedFileName,
                    mimeType = probe?.mimeType ?: current.mimeType,
                    knownSizeBytes = if (probe != null && probe.totalBytes > 0L) probe.totalBytes else current.knownSizeBytes,
                    supportsRange = probe?.supportsRange,
                    isProbing = false
                )
            }
        }
    }

    fun dismissDownloadDialog() {
        _pendingDialog.value = null
    }

    fun confirmDownload(
        dialog: PendingDownloadDialog,
        finalFileName: String,
        threadCount: Int,
        startImmediately: Boolean
    ) {
        downloadEngine.enqueueDownload(
            url = dialog.url,
            customFileName = finalFileName,
            threadCount = threadCount,
            mimeType = dialog.mimeType,
            knownSizeBytes = dialog.knownSizeBytes,
            referer = dialog.referer,
            cookie = dialog.cookie,
            userAgent = dialog.userAgent,
            startImmediately = startImmediately
        )
        _pendingDialog.value = null
        showToast(
            if (startImmediately) "Download shuru ho gaya (${threadCount}x threads)!"
            else "Download queue mein add ho gaya!"
        )
    }

    fun probeSniffedLinkSize(link: SniffedLink) {
        viewModelScope.launch {
            val probe = withContext(Dispatchers.IO) {
                downloadEngine.probeUrl(link.url, link.referer, link.cookie, link.userAgent)
            }
            if (probe != null && probe.totalBytes > 0L) {
                mediaSniffer.updateLinkSize(link.url, probe.totalBytes)
            } else {
                showToast("Server ne file size nahi bataya")
            }
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        showToast("Link copy ho gaya!")
    }

    fun openDownloadedFile(task: DownloadTask) {
        val uriStr = task.contentUri
        if (uriStr.isNullOrBlank()) {
            showToast("File abhi merge nahi hui hai")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(uriStr), task.mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            app.startActivity(intent)
        }.onFailure {
            showToast("Is file type ko kholne ke liye koi app nahi mila (/sdcard/Download/TezLoad/${task.category.folderName})")
        }
    }

    fun shareDownloadedFile(task: DownloadTask) {
        val uriStr = task.contentUri ?: return
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = task.mimeType
                putExtra(Intent.EXTRA_STREAM, Uri.parse(uriStr))
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "File Share Karein").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(chooser)
        }.onFailure {
            showToast("File share karne mein dikkat aayi")
        }
    }

    fun setShieldLevel(level: ShieldLevel) {
        settings.setShieldLevel(level)
        showToast("Shield mode: ${level.labelHinglish}")
    }
}
