package com.tezload.app.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.tezload.app.adblock.BlockResult
import com.tezload.app.data.BookmarkItem
import com.tezload.app.data.ShieldLevel
import com.tezload.app.downloader.Formatters
import com.tezload.app.downloader.MediaSniffer
import com.tezload.app.downloader.SniffedLink
import com.tezload.app.ui.MainViewModel
import com.tezload.app.ui.theme.BgDark
import com.tezload.app.ui.theme.BrandCyan
import com.tezload.app.ui.theme.BrandEmerald
import com.tezload.app.ui.theme.BrandOrange
import com.tezload.app.ui.theme.SurfaceDark
import com.tezload.app.ui.theme.SurfaceVariantDark
import com.tezload.app.ui.theme.TextPrimary
import com.tezload.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(viewModel: MainViewModel) {
    val browserState by viewModel.browserState.collectAsState()
    val settingsState by viewModel.settingsState.collectAsState()
    val shieldStats by viewModel.shieldStats.collectAsState()
    val sniffedLinks by viewModel.sniffedLinks.collectAsState()

    var addressInput by remember(browserState.currentUrl) {
        mutableStateOf(browserState.currentUrl)
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showSnifferSheet by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    BackHandler(enabled = !browserState.showHome) {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            viewModel.goHome()
        }
    }

    LaunchedEffect(settingsState.desktopMode) {
        webViewRef?.let { wv ->
            wv.settings.userAgentString = if (settingsState.desktopMode) {
                DESKTOP_UA
            } else {
                MOBILE_UA
            }
            if (!browserState.showHome) wv.reload()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        // Top Omnibox + Brave Shield Bar
        Surface(color = SurfaceDark, tonalElevation = 4.dp) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.goHome() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Home, contentDescription = "Home", tint = TextPrimary)
                    }

                    // Address input pill
                    Surface(
                        color = SurfaceVariantDark,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = addressInput,
                                onValueChange = { addressInput = it },
                                singleLine = true,
                                textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp),
                                cursorBrush = SolidColor(BrandCyan),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        focusManager.clearFocus()
                                        viewModel.openUrlInBrowser(addressInput)
                                    }
                                ),
                                decorationBox = { inner ->
                                    if (addressInput.isEmpty()) {
                                        Text(
                                            text = "URL daalein ya search karein...",
                                            color = TextSecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                    }
                                    inner()
                                },
                                modifier = Modifier.weight(1f)
                            )

                            if (addressInput.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = TextSecondary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { addressInput = "" }
                                )
                            }
                        }
                    }

                    // Brave-style Shield button with blocked count
                    IconButton(
                        onClick = { viewModel.selectTab(com.tezload.app.ui.AppTab.SHIELD) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        BadgedBox(
                            badge = {
                                if (browserState.pageBlockedCount > 0) {
                                    Badge(containerColor = BrandOrange) {
                                        Text(
                                            text = browserState.pageBlockedCount.toString(),
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Ad Shield",
                                tint = if (settingsState.shieldLevel == ShieldLevel.OFF) TextSecondary else BrandOrange
                            )
                        }
                    }

                    if (!browserState.showHome) {
                        IconButton(
                            onClick = {
                                val wv = webViewRef ?: return@IconButton
                                if (browserState.isLoading) wv.stopLoading() else wv.reload()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (browserState.isLoading) Icons.Default.Close else Icons.Default.Refresh,
                                contentDescription = "Reload",
                                tint = TextPrimary
                            )
                        }
                    }
                }

                // Secondary quick navigation bar when browsing
                if (!browserState.showHome) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row {
                            IconButton(
                                onClick = { webViewRef?.goBack() },
                                enabled = browserState.canGoBack,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = if (browserState.canGoBack) TextPrimary else TextSecondary.copy(alpha = 0.4f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { webViewRef?.goForward() },
                                enabled = browserState.canGoForward,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Forward",
                                    tint = if (browserState.canGoForward) TextPrimary else TextSecondary.copy(alpha = 0.4f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    viewModel.settings.setDesktopMode(!settingsState.desktopMode)
                                    viewModel.showToast(
                                        if (!settingsState.desktopMode) "Desktop Mode ON" else "Mobile Mode ON"
                                    )
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.DesktopWindows,
                                    contentDescription = "Desktop Mode",
                                    tint = if (settingsState.desktopMode) BrandCyan else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (browserState.currentUrl.isNotBlank()) {
                                        viewModel.settings.addBookmark(browserState.pageTitle, browserState.currentUrl)
                                        viewModel.showToast("Bookmark save ho gaya!")
                                    }
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    val wv = webViewRef ?: return@IconButton
                                    val pageUrl = wv.url ?: browserState.currentUrl
                                    val cookie = CookieManager.getInstance().getCookie(pageUrl)
                                    val ua = wv.settings.userAgentString
                                    wv.evaluateJavascript(MediaSniffer.DOM_SCAN_JS) { json ->
                                        if (!json.isNullOrBlank() && json != "null") {
                                            val unescaped = unwrapJsString(json)
                                            viewModel.mediaSniffer.ingestDomScanJson(unescaped, pageUrl, cookie, ua)
                                        }
                                        showSnifferSheet = true
                                    }
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Radar,
                                    contentDescription = "Scan Page Links",
                                    tint = BrandCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (browserState.isLoading) {
                        LinearProgressIndicator(
                            progress = { (browserState.loadProgress / 100f).coerceIn(0.05f, 1f) },
                            color = BrandCyan,
                            trackColor = SurfaceVariantDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    }
                }
            }
        }

        // Main Browser Viewport
        Box(modifier = Modifier.weight(1f)) {
            if (browserState.showHome) {
                BrowserHomePage(
                    bookmarks = settingsState.bookmarks,
                    totalBlocked = shieldStats.totalBlocked,
                    dataSavedMb = shieldStats.estimatedDataSavedMb,
                    onSearchOrUrl = { viewModel.openUrlInBrowser(it) },
                    onBookmarkClick = { viewModel.openUrlInBrowser(it.url) }
                )
            } else {
                TezLoadWebView(
                    urlToLoad = browserState.currentUrl,
                    desktopMode = settingsState.desktopMode,
                    viewModel = viewModel,
                    onWebViewReady = { webViewRef = it }
                )
            }

            // Blocked Popup / Redirect Banner
            val blockedPopup = browserState.lastBlockedPopupUrl
            if (blockedPopup != null && !browserState.showHome) {
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(12.dp),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(10.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = null,
                            tint = BrandOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Popup / Redirect Roka Gaya",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = blockedPopup,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = {
                                viewModel.adBlockEngine.allowUrlOnce(blockedPopup)
                                viewModel.dismissBlockedPopupBanner()
                                viewModel.openUrlInBrowser(blockedPopup)
                            }
                        ) {
                            Text("Kholo", color = BrandCyan, fontSize = 12.sp)
                        }
                        IconButton(
                            onClick = { viewModel.dismissBlockedPopupBanner() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Floating Sniffed Media Pill
            if (sniffedLinks.isNotEmpty() && !browserState.showHome) {
                ExtendedFloatingActionButton(
                    onClick = { showSnifferSheet = true },
                    containerColor = BrandOrange,
                    contentColor = TextPrimary,
                    icon = { Icon(Icons.Default.Download, contentDescription = null) },
                    text = { Text("${sniffedLinks.size} Links Mile", fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                )
            }
        }
    }

    if (showSnifferSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSnifferSheet = false },
            containerColor = SurfaceDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Page Par Mile Download Links (${sniffedLinks.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { viewModel.mediaSniffer.clearAll() }) {
                        Text("Saaf Karein", color = BrandOrange)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (sniffedLinks.isEmpty()) {
                    Text(
                        text = "Abhi koi direct video/file link nahi mila. Page par play button ya download page khol kar dobara scan dabayein.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(sniffedLinks, key = { it.id }) { link ->
                            SniffedLinkRow(
                                link = link,
                                onDownload = {
                                    showSnifferSheet = false
                                    viewModel.openDownloadDialog(
                                        url = link.url,
                                        suggestedName = link.fileName,
                                        mimeType = link.mimeType,
                                        knownSize = link.fileSizeBytes,
                                        referer = link.referer,
                                        cookie = link.cookie,
                                        userAgent = link.userAgent
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SniffedLinkRow(
    link: SniffedLink,
    onDownload: () -> Unit
) {
    Surface(
        color = SurfaceVariantDark,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = link.category.labelHinglish,
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandCyan,
                        fontWeight = FontWeight.Bold
                    )
                    if (link.qualityTag != null) {
                        Text(
                            text = "• ${link.qualityTag}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandOrange,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (link.fileSizeBytes > 0L) {
                        Text(
                            text = "• ${Formatters.formatBytes(link.fileSizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandEmerald
                        )
                    }
                }
                Text(
                    text = link.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = link.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onDownload,
                colors = ButtonDefaults.buttonColors(containerColor = BrandCyan),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun BrowserHomePage(
    bookmarks: List<BookmarkItem>,
    totalBlocked: Long,
    dataSavedMb: Double,
    onSearchOrUrl: (String) -> Unit,
    onBookmarkClick: (BookmarkItem) -> Unit
) {
    var query by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        Column(modifier = Modifier.padding(top = 8.dp)) {
            Text(
                text = "TezLoad Smart Browser",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary
            )
            Text(
                text = "Brave-style Ad/Popup Shield + 16x IDM Fast Downloader",
                style = MaterialTheme.typography.bodySmall,
                color = BrandCyan
            )
        }

        // Shield Stats Banner
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "$totalBlocked",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandOrange
                    )
                    Text(
                        text = "Ads & Popups Block Kiye",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = String.format("%.1f MB", dataSavedMb),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = BrandEmerald
                    )
                    Text(
                        text = "Data Bachaya Gaya",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        // Big Search Box
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Website URL ya kuch bhi search karein...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = BrandCyan) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onSearchOrUrl(query) }),
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Quick Bookmarks",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(bookmarks) { item ->
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onBookmarkClick(item) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(SurfaceVariantDark),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Public,
                                contentDescription = null,
                                tint = BrandCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.url.removePrefix("https://").removePrefix("http://"),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun TezLoadWebView(
    urlToLoad: String,
    desktopMode: Boolean,
    viewModel: MainViewModel,
    onWebViewReady: (WebView) -> Unit
) {
    val lastLoadedRef = remember { mutableStateOf("") }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    setSupportMultipleWindows(true)
                    javaScriptCanOpenWindowsAutomatically = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    builtInZoomControls = true
                    displayZoomControls = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    userAgentString = if (desktopMode) DESKTOP_UA else MOBILE_UA
                }

                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onPopupBlocked(blockedUrl: String) {
                            viewModel.settings.recordPopupBlocked()
                            post {
                                viewModel.updateBrowserState {
                                    it.copy(
                                        pageBlockedCount = it.pageBlockedCount + 1,
                                        lastBlockedPopupUrl = blockedUrl
                                    )
                                }
                            }
                        }
                    },
                    "TezLoadBridge"
                )

                setDownloadListener { dlUrl, userAgent, contentDisposition, mimetype, contentLength ->
                    val cookie = CookieManager.getInstance().getCookie(dlUrl)
                    val referer = url ?: urlToLoad
                    val suggested = com.tezload.app.downloader.SmartCategorizer.inferFileName(
                        dlUrl,
                        contentDisposition,
                        mimetype
                    )
                    viewModel.openDownloadDialog(
                        url = dlUrl,
                        suggestedName = suggested,
                        mimeType = mimetype,
                        knownSize = contentLength,
                        referer = referer,
                        cookie = cookie,
                        userAgent = userAgent
                    )
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString() ?: return null
                        val pageHost = runCatching { Uri.parse(viewModel.browserState.value.currentUrl).host }.getOrNull()

                        if (request.isForMainFrame) return null

                        val blockResult = viewModel.adBlockEngine.evaluateSubresource(reqUrl, pageHost)
                        if (blockResult != BlockResult.ALLOWED) {
                            post {
                                viewModel.updateBrowserState {
                                    it.copy(pageBlockedCount = it.pageBlockedCount + 1)
                                }
                            }
                            return viewModel.adBlockEngine.emptyResponse()
                        }

                        // Passively sniff media & archive URLs
                        val cookie = CookieManager.getInstance().getCookie(reqUrl)
                        viewModel.mediaSniffer.inspectUrl(
                            url = reqUrl,
                            sourcePageUrl = viewModel.browserState.value.currentUrl,
                            cookie = cookie,
                            userAgent = if (desktopMode) DESKTOP_UA else MOBILE_UA
                        )
                        return null
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val target = request?.url?.toString() ?: return false
                        val currentHost = runCatching { Uri.parse(view?.url ?: "").host }.getOrNull()
                        val blocked = viewModel.adBlockEngine.shouldBlockNavigation(
                            targetUrl = target,
                            currentPageHost = currentHost,
                            isRedirect = request.isRedirect,
                            hasUserGesture = request.hasGesture()
                        )
                        if (blocked) {
                            post {
                                viewModel.updateBrowserState {
                                    it.copy(
                                        pageBlockedCount = it.pageBlockedCount + 1,
                                        lastBlockedPopupUrl = target
                                    )
                                }
                            }
                            return true
                        }
                        return false
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        viewModel.updateBrowserState {
                            it.copy(
                                currentUrl = url ?: it.currentUrl,
                                isLoading = true,
                                canGoBack = view?.canGoBack() == true,
                                canGoForward = view?.canGoForward() == true
                            )
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        val script = viewModel.adBlockEngine.buildCosmeticAndAntiPopupScript()
                        if (script.isNotBlank()) {
                            view?.evaluateJavascript(script, null)
                        }
                        if (url != null) {
                            val cookie = CookieManager.getInstance().getCookie(url)
                            val ua = view?.settings?.userAgentString
                            view?.evaluateJavascript(MediaSniffer.DOM_SCAN_JS) { json ->
                                if (!json.isNullOrBlank() && json != "null") {
                                    viewModel.mediaSniffer.ingestDomScanJson(
                                        unwrapJsString(json),
                                        url,
                                        cookie,
                                        ua
                                    )
                                }
                            }
                        }
                        viewModel.updateBrowserState {
                            it.copy(
                                currentUrl = url ?: it.currentUrl,
                                pageTitle = view?.title ?: it.pageTitle,
                                isLoading = false,
                                canGoBack = view?.canGoBack() == true,
                                canGoForward = view?.canGoForward() == true
                            )
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        viewModel.updateBrowserState {
                            it.copy(loadProgress = newProgress)
                        }
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) {
                            viewModel.updateBrowserState { it.copy(pageTitle = title) }
                        }
                    }

                    // Intercept target="_blank" / popup windows
                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message?
                    ): Boolean {
                        val hitTest = view?.hitTestResult
                        val hitUrl = hitTest?.extra
                        val currentHost = runCatching { Uri.parse(view?.url ?: "").host }.getOrNull()

                        if (hitUrl != null && !viewModel.adBlockEngine.shouldBlockNavigation(
                                targetUrl = hitUrl,
                                currentPageHost = currentHost,
                                isRedirect = false,
                                hasUserGesture = isUserGesture
                            )
                        ) {
                            view?.loadUrl(hitUrl)
                        } else {
                            viewModel.settings.recordPopupBlocked()
                            viewModel.updateBrowserState {
                                it.copy(
                                    pageBlockedCount = it.pageBlockedCount + 1,
                                    lastBlockedPopupUrl = hitUrl ?: "Popup tab roka gaya"
                                )
                            }
                        }
                        return false
                    }
                }

                onWebViewReady(this)
                if (urlToLoad.isNotBlank()) {
                    lastLoadedRef.value = urlToLoad
                    loadUrl(urlToLoad)
                }
            }
        },
        update = { wv ->
            if (urlToLoad.isNotBlank() && urlToLoad != lastLoadedRef.value && urlToLoad != wv.url) {
                lastLoadedRef.value = urlToLoad
                wv.loadUrl(urlToLoad)
            }
        }
    )
}

private fun unwrapJsString(raw: String): String {
    if (raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
        return raw.substring(1, raw.length - 1)
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }
    return raw
}

private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
