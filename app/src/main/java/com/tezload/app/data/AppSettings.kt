package com.tezload.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class ShieldLevel(val labelHinglish: String) {
    STRICT("Strict (Sabse Zyada Protection)"),
    STANDARD("Standard (Balanced)"),
    OFF("Band (Off)")
}

data class BookmarkItem(
    val title: String,
    val url: String
)

data class ShieldStats(
    val totalAdsBlocked: Long = 0L,
    val totalPopupsBlocked: Long = 0L,
    val totalTrackersBlocked: Long = 0L
) {
    val totalBlocked: Long get() = totalAdsBlocked + totalPopupsBlocked + totalTrackersBlocked
    val estimatedDataSavedMb: Double get() = totalBlocked * 0.18
}

data class SettingsState(
    val defaultThreads: Int = 8,
    val maxConcurrentDownloads: Int = 2,
    val wifiOnly: Boolean = false,
    val shieldLevel: ShieldLevel = ShieldLevel.STRICT,
    val blockPopups: Boolean = true,
    val cosmeticFiltering: Boolean = true,
    val desktopMode: Boolean = false,
    val whitelistedHosts: Set<String> = emptySet(),
    val customBlockedHosts: Set<String> = emptySet(),
    val bookmarks: List<BookmarkItem> = defaultBookmarks()
)

private fun defaultBookmarks(): List<BookmarkItem> = listOf(
    BookmarkItem("DuckDuckGo Search", "https://duckduckgo.com"),
    BookmarkItem("Google", "https://www.google.com"),
    BookmarkItem("Archive.org Videos", "https://archive.org/details/movies"),
    BookmarkItem("Sample Test Videos", "https://samplelib.com/sample-mp4.html"),
    BookmarkItem("GitHub Releases", "https://github.com")
)

class AppSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("tezload_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    private val _shieldStats = MutableStateFlow(loadStats())
    val shieldStats: StateFlow<ShieldStats> = _shieldStats.asStateFlow()

    private fun loadState(): SettingsState {
        val levelName = prefs.getString(KEY_SHIELD_LEVEL, ShieldLevel.STRICT.name)
        val level = runCatching { ShieldLevel.valueOf(levelName ?: ShieldLevel.STRICT.name) }
            .getOrDefault(ShieldLevel.STRICT)

        return SettingsState(
            defaultThreads = prefs.getInt(KEY_DEFAULT_THREADS, 8).coerceIn(1, 16),
            maxConcurrentDownloads = prefs.getInt(KEY_MAX_CONCURRENT, 2).coerceIn(1, 5),
            wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, false),
            shieldLevel = level,
            blockPopups = prefs.getBoolean(KEY_BLOCK_POPUPS, true),
            cosmeticFiltering = prefs.getBoolean(KEY_COSMETIC_FILTER, true),
            desktopMode = prefs.getBoolean(KEY_DESKTOP_MODE, false),
            whitelistedHosts = prefs.getStringSet(KEY_WHITELIST, emptySet())?.toSet() ?: emptySet(),
            customBlockedHosts = prefs.getStringSet(KEY_CUSTOM_BLOCK, emptySet())?.toSet() ?: emptySet(),
            bookmarks = loadBookmarks()
        )
    }

    private fun loadStats(): ShieldStats = ShieldStats(
        totalAdsBlocked = prefs.getLong(KEY_ADS_BLOCKED, 0L),
        totalPopupsBlocked = prefs.getLong(KEY_POPUPS_BLOCKED, 0L),
        totalTrackersBlocked = prefs.getLong(KEY_TRACKERS_BLOCKED, 0L)
    )

    private fun loadBookmarks(): List<BookmarkItem> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return defaultBookmarks()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(BookmarkItem(obj.getString("title"), obj.getString("url")))
                }
            }.ifEmpty { defaultBookmarks() }
        }.getOrDefault(defaultBookmarks())
    }

    fun setDefaultThreads(threads: Int) {
        val clamped = threads.coerceIn(1, 16)
        prefs.edit().putInt(KEY_DEFAULT_THREADS, clamped).apply()
        _state.value = _state.value.copy(defaultThreads = clamped)
    }

    fun setMaxConcurrentDownloads(count: Int) {
        val clamped = count.coerceIn(1, 5)
        prefs.edit().putInt(KEY_MAX_CONCURRENT, clamped).apply()
        _state.value = _state.value.copy(maxConcurrentDownloads = clamped)
    }

    fun setWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
        _state.value = _state.value.copy(wifiOnly = enabled)
    }

    fun setShieldLevel(level: ShieldLevel) {
        prefs.edit().putString(KEY_SHIELD_LEVEL, level.name).apply()
        _state.value = _state.value.copy(shieldLevel = level)
    }

    fun setBlockPopups(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_POPUPS, enabled).apply()
        _state.value = _state.value.copy(blockPopups = enabled)
    }

    fun setCosmeticFiltering(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_COSMETIC_FILTER, enabled).apply()
        _state.value = _state.value.copy(cosmeticFiltering = enabled)
    }

    fun setDesktopMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DESKTOP_MODE, enabled).apply()
        _state.value = _state.value.copy(desktopMode = enabled)
    }

    fun toggleWhitelist(host: String) {
        val clean = host.lowercase().removePrefix("www.")
        if (clean.isBlank()) return
        val updated = _state.value.whitelistedHosts.toMutableSet()
        if (!updated.add(clean)) updated.remove(clean)
        prefs.edit().putStringSet(KEY_WHITELIST, updated).apply()
        _state.value = _state.value.copy(whitelistedHosts = updated)
    }

    fun addCustomBlockedHost(host: String) {
        val clean = host.trim().lowercase().removePrefix("https://").removePrefix("http://")
            .substringBefore("/").removePrefix("www.")
        if (clean.isBlank()) return
        val updated = _state.value.customBlockedHosts.toMutableSet().apply { add(clean) }
        prefs.edit().putStringSet(KEY_CUSTOM_BLOCK, updated).apply()
        _state.value = _state.value.copy(customBlockedHosts = updated)
    }

    fun removeCustomBlockedHost(host: String) {
        val updated = _state.value.customBlockedHosts.toMutableSet().apply { remove(host) }
        prefs.edit().putStringSet(KEY_CUSTOM_BLOCK, updated).apply()
        _state.value = _state.value.copy(customBlockedHosts = updated)
    }

    fun addBookmark(title: String, url: String) {
        if (url.isBlank()) return
        val cleanTitle = title.ifBlank { url }
        val updated = (_state.value.bookmarks.filterNot { it.url == url } + BookmarkItem(cleanTitle, url))
        saveBookmarks(updated)
    }

    fun removeBookmark(url: String) {
        val updated = _state.value.bookmarks.filterNot { it.url == url }
        saveBookmarks(updated)
    }

    private fun saveBookmarks(list: List<BookmarkItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("title", it.title)
                put("url", it.url)
            })
        }
        prefs.edit().putString(KEY_BOOKMARKS, arr.toString()).apply()
        _state.value = _state.value.copy(bookmarks = list)
    }

    @Synchronized
    fun recordAdBlocked() {
        val next = _shieldStats.value.totalAdsBlocked + 1
        prefs.edit().putLong(KEY_ADS_BLOCKED, next).apply()
        _shieldStats.value = _shieldStats.value.copy(totalAdsBlocked = next)
    }

    @Synchronized
    fun recordTrackerBlocked() {
        val next = _shieldStats.value.totalTrackersBlocked + 1
        prefs.edit().putLong(KEY_TRACKERS_BLOCKED, next).apply()
        _shieldStats.value = _shieldStats.value.copy(totalTrackersBlocked = next)
    }

    @Synchronized
    fun recordPopupBlocked() {
        val next = _shieldStats.value.totalPopupsBlocked + 1
        prefs.edit().putLong(KEY_POPUPS_BLOCKED, next).apply()
        _shieldStats.value = _shieldStats.value.copy(totalPopupsBlocked = next)
    }

    @Synchronized
    fun resetShieldStats() {
        prefs.edit()
            .putLong(KEY_ADS_BLOCKED, 0L)
            .putLong(KEY_TRACKERS_BLOCKED, 0L)
            .putLong(KEY_POPUPS_BLOCKED, 0L)
            .apply()
        _shieldStats.value = ShieldStats()
    }

    companion object {
        private const val KEY_DEFAULT_THREADS = "default_threads"
        private const val KEY_MAX_CONCURRENT = "max_concurrent"
        private const val KEY_WIFI_ONLY = "wifi_only"
        private const val KEY_SHIELD_LEVEL = "shield_level"
        private const val KEY_BLOCK_POPUPS = "block_popups"
        private const val KEY_COSMETIC_FILTER = "cosmetic_filter"
        private const val KEY_DESKTOP_MODE = "desktop_mode"
        private const val KEY_WHITELIST = "whitelist_hosts"
        private const val KEY_CUSTOM_BLOCK = "custom_blocked_hosts"
        private const val KEY_BOOKMARKS = "bookmarks_json"
        private const val KEY_ADS_BLOCKED = "ads_blocked"
        private const val KEY_TRACKERS_BLOCKED = "trackers_blocked"
        private const val KEY_POPUPS_BLOCKED = "popups_blocked"
    }
}
