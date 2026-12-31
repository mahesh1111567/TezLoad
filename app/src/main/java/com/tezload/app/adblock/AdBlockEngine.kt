package com.tezload.app.adblock

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import com.tezload.app.data.AppSettings
import com.tezload.app.data.ShieldLevel
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

enum class BlockResult {
    ALLOWED,
    BLOCKED_AD,
    BLOCKED_TRACKER,
    BLOCKED_POPUP_DOMAIN
}

class AdBlockEngine(
    context: Context,
    private val settings: AppSettings
) {
    private val adDomains = HashSet<String>(512)
    private val popupDomains = HashSet<String>(256)
    private val keywordRules = ArrayList<String>(128)
    private val temporaryAllowedUrls = ConcurrentHashMap.newKeySet<String>()

    init {
        loadBuiltInRules(context)
    }

    private fun loadBuiltInRules(context: Context) {
        runCatching {
            context.assets.open("adblock_rules.txt").bufferedReader().useLines { lines ->
                lines.forEach { raw ->
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    when {
                        line.startsWith("||") -> adDomains.add(line.removePrefix("||").lowercase())
                        line.startsWith("pp:") -> popupDomains.add(line.removePrefix("pp:").lowercase())
                        line.startsWith("kw:") -> keywordRules.add(line.removePrefix("kw:").lowercase())
                    }
                }
            }
        }
    }

    fun allowUrlOnce(url: String) {
        temporaryAllowedUrls.add(url)
    }

    fun isHostWhitelisted(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val normalized = host.lowercase().removePrefix("www.")
        val whitelist = settings.state.value.whitelistedHosts
        return matchesDomainSet(normalized, whitelist)
    }

    fun evaluateSubresource(url: String, currentPageHost: String?): BlockResult {
        val state = settings.state.value
        if (state.shieldLevel == ShieldLevel.OFF) return BlockResult.ALLOWED
        if (isHostWhitelisted(currentPageHost)) return BlockResult.ALLOWED

        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return BlockResult.ALLOWED
        val host = uri.host?.lowercase() ?: return BlockResult.ALLOWED
        val lowerUrl = url.lowercase()

        if (matchesDomainSet(host, state.customBlockedHosts)) {
            settings.recordAdBlocked()
            return BlockResult.BLOCKED_AD
        }

        if (matchesDomainSet(host, popupDomains)) {
            settings.recordPopupBlocked()
            return BlockResult.BLOCKED_POPUP_DOMAIN
        }

        if (matchesDomainSet(host, adDomains)) {
            if (isTrackerHost(host)) settings.recordTrackerBlocked() else settings.recordAdBlocked()
            return if (isTrackerHost(host)) BlockResult.BLOCKED_TRACKER else BlockResult.BLOCKED_AD
        }

        if (state.shieldLevel == ShieldLevel.STRICT) {
            val isSameOrigin = currentPageHost != null &&
                host.removePrefix("www.") == currentPageHost.lowercase().removePrefix("www.")
            if (!isSameOrigin && keywordRules.any { lowerUrl.contains(it) }) {
                settings.recordAdBlocked()
                return BlockResult.BLOCKED_AD
            }
        }

        return BlockResult.ALLOWED
    }

    fun shouldBlockNavigation(
        targetUrl: String,
        currentPageHost: String?,
        isRedirect: Boolean,
        hasUserGesture: Boolean
    ): Boolean {
        if (temporaryAllowedUrls.remove(targetUrl)) return false

        val state = settings.state.value
        if (state.shieldLevel == ShieldLevel.OFF || !state.blockPopups) return false
        if (isHostWhitelisted(currentPageHost)) return false

        val uri = runCatching { Uri.parse(targetUrl) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false

        // Block intent:// or market:// ad hijacks when not explicitly tapped as a normal link
        if (scheme != "http" && scheme != "https") {
            if (!hasUserGesture || scheme == "intent" || scheme == "market") {
                settings.recordPopupBlocked()
                return true
            }
            return false
        }

        val targetHost = uri.host?.lowercase() ?: return false

        if (matchesDomainSet(targetHost, popupDomains) ||
            matchesDomainSet(targetHost, state.customBlockedHosts) ||
            matchesDomainSet(targetHost, adDomains)
        ) {
            settings.recordPopupBlocked()
            return true
        }

        val currentClean = currentPageHost?.lowercase()?.removePrefix("www.")
        val targetClean = targetHost.removePrefix("www.")

        // Block unrequested cross-domain redirects/popups triggered without user gesture
        if (currentClean != null && targetClean != currentClean && !hasUserGesture && isRedirect) {
            settings.recordPopupBlocked()
            return true
        }

        // In Strict mode, block suspicious script-triggered cross-host navigation
        if (state.shieldLevel == ShieldLevel.STRICT &&
            currentClean != null &&
            targetClean != currentClean &&
            !hasUserGesture
        ) {
            settings.recordPopupBlocked()
            return true
        }

        return false
    }

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    fun buildCosmeticAndAntiPopupScript(): String {
        val state = settings.state.value
        if (state.shieldLevel == ShieldLevel.OFF) return ""

        val blockPopupsJs = if (state.blockPopups) {
            """
            (function() {
                if (window.__tezloadAntiPopup) return;
                window.__tezloadAntiPopup = true;
                var origOpen = window.open;
                window.open = function(url, name, specs) {
                    if (window.TezLoadBridge && url) {
                        window.TezLoadBridge.onPopupBlocked(String(url));
                    }
                    return null;
                };
            })();
            """.trimIndent()
        } else ""

        val cosmeticJs = if (state.cosmeticFiltering) {
            """
            (function() {
                if (window.__tezloadCosmetic) return;
                window.__tezloadCosmetic = true;
                var style = document.createElement('style');
                style.id = 'tezload-adblock-style';
                style.textContent = [
                    'ins.adsbygoogle',
                    '[id*="google_ads"]',
                    '[id*="ad-banner"]',
                    '[class*="ad-banner"]',
                    '[class*="popunder"]',
                    'iframe[src*="doubleclick"]',
                    'iframe[src*="googlesyndication"]',
                    'iframe[src*="adsterra"]',
                    'iframe[src*="propeller"]',
                    'iframe[src*="exoclick"]',
                    '.sticky-ad, .floating-ad, .ad-overlay, #ad-overlay'
                ].join(',') + '{ display:none !important; visibility:hidden !important; pointer-events:none !important; }';
                (document.head || document.documentElement).appendChild(style);

                function cleanOverlays() {
                    try {
                        var divs = document.querySelectorAll('div, section, aside');
                        for (var i = 0; i < divs.length; i++) {
                            var el = divs[i];
                            var st = window.getComputedStyle(el);
                            if ((st.position === 'fixed' || st.position === 'absolute') &&
                                parseInt(st.zIndex || '0', 10) >= 99999 &&
                                el.offsetWidth >= window.innerWidth * 0.85 &&
                                el.offsetHeight >= window.innerHeight * 0.85 &&
                                el.innerText.trim().length < 40 &&
                                !el.querySelector('video, input, form')) {
                                el.style.display = 'none';
                            }
                        }
                    } catch (e) {}
                }
                cleanOverlays();
                new MutationObserver(cleanOverlays).observe(document.documentElement, { childList: true, subtree: true });
            })();
            """.trimIndent()
        } else ""

        return "$blockPopupsJs\n$cosmeticJs"
    }

    private fun isTrackerHost(host: String): Boolean =
        host.contains("analytics") ||
            host.contains("telemetry") ||
            host.contains("hotjar") ||
            host.contains("clarity") ||
            host.contains("scorecard") ||
            host.contains("mixpanel") ||
            host.contains("sentry") ||
            host.contains("appsflyer") ||
            host.contains("adjust") ||
            host.contains("segment")

    private fun matchesDomainSet(host: String, domainSet: Set<String>): Boolean {
        if (domainSet.isEmpty()) return false
        var current = host
        while (current.isNotEmpty()) {
            if (domainSet.contains(current)) return true
            val dotIdx = current.indexOf('.')
            if (dotIdx == -1) break
            current = current.substring(dotIdx + 1)
        }
        return false
    }
}
