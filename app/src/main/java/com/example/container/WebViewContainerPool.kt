package com.example.container

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.WebAppEntity
import com.example.data.security.UrlValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveSessionInfo(
    val appId: Long,
    val appName: String,
    val domain: String,
    val rootUrl: String,
    val currentUrl: String,
    val pageTitle: String,
    val accentColorHex: Long,
    val progress: Int,
    val isLoading: Boolean,
    val isSecure: Boolean,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val desktopMode: Boolean,
    val hasError: Boolean,
    val errorMessage: String?,
    val lastActiveAt: Long
)

interface ContainerCallbacks {
    fun onExternalSchemeRequested(uri: Uri)
    fun onBlockedLink(url: String, reason: String)
    fun onDownloadRequested(url: String)
    fun onOpenFileChooser(callback: ValueCallback<Array<Uri>>, acceptTypes: Array<String>)
    fun onShowFullscreenView(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onHideFullscreenView()
}

class WebViewContainerPool(
    private val context: Context,
    private val maxSessions: Int = 6
) {
    private val mobileUserAgentSuffix = " NuvemHub/1.0"
    private val desktopUserAgent =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private class ManagedContainer(
        val app: WebAppEntity,
        val webView: WebView,
        var defaultUserAgent: String,
        var desktopMode: Boolean,
        var blockPopups: Boolean,
        var lockToDomain: Boolean,
        var lastUsedAt: Long
    )

    private val containers = LinkedHashMap<Long, ManagedContainer>()
    private val callbacksMap = mutableMapOf<Long, ContainerCallbacks?>()

    private val _sessions = MutableStateFlow<List<ActiveSessionInfo>>(emptyList())
    val sessions: StateFlow<List<ActiveSessionInfo>> = _sessions.asStateFlow()

    fun getOrCreateWebView(
        app: WebAppEntity,
        initialDesktopMode: Boolean,
        blockPopups: Boolean,
        lockToDomain: Boolean,
        callbacks: ContainerCallbacks
    ): WebView {
        callbacksMap[app.id] = callbacks
        val existing = containers[app.id]
        if (existing != null) {
            existing.lastUsedAt = System.currentTimeMillis()
            existing.blockPopups = blockPopups
            existing.lockToDomain = lockToDomain
            if (existing.desktopMode != initialDesktopMode) {
                applyDesktopMode(existing, initialDesktopMode, reload = true)
            }
            emitSessions()
            return existing.webView
        }

        evictIfNeeded()

        val webView = WebView(context.applicationContext)
        val defaultUa = webView.settings.userAgentString + mobileUserAgentSuffix
        val managed = ManagedContainer(
            app = app,
            webView = webView,
            defaultUserAgent = defaultUa,
            desktopMode = initialDesktopMode,
            blockPopups = blockPopups,
            lockToDomain = lockToDomain,
            lastUsedAt = System.currentTimeMillis()
        )

        configureSecurityAndSettings(managed)
        containers[app.id] = managed

        updateSession(app.id) {
            ActiveSessionInfo(
                appId = app.id,
                appName = app.name,
                domain = app.domain,
                rootUrl = app.url,
                currentUrl = app.url,
                pageTitle = app.name,
                accentColorHex = app.accentColorHex,
                progress = 5,
                isLoading = true,
                isSecure = app.url.startsWith("https://"),
                canGoBack = false,
                canGoForward = false,
                desktopMode = initialDesktopMode,
                hasError = false,
                errorMessage = null,
                lastActiveAt = System.currentTimeMillis()
            )
        }

        webView.loadUrl(app.url)
        return webView
    }

    fun detachCallback(appId: Long) {
        callbacksMap[appId] = null
        val view = containers[appId]?.webView ?: return
        (view.parent as? ViewGroup)?.removeView(view)
    }

    fun setDesktopMode(appId: Long, desktop: Boolean) {
        val managed = containers[appId] ?: return
        applyDesktopMode(managed, desktop, reload = true)
        updateSession(appId) { it.copy(desktopMode = desktop) }
    }

    fun reload(appId: Long) {
        val managed = containers[appId] ?: return
        updateSession(appId) { it.copy(hasError = false, errorMessage = null, isLoading = true, progress = 10) }
        managed.webView.reload()
    }

    fun goBack(appId: Long): Boolean {
        val managed = containers[appId] ?: return false
        return if (managed.webView.canGoBack()) {
            managed.webView.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(appId: Long) {
        val managed = containers[appId] ?: return
        if (managed.webView.canGoForward()) {
            managed.webView.goForward()
        }
    }

    fun clearAppCacheAndReload(appId: Long) {
        val managed = containers[appId] ?: return
        managed.webView.clearCache(true)
        managed.webView.clearHistory()
        managed.webView.loadUrl(managed.app.url)
    }

    fun clearAllCachesInMemory() {
        containers.values.forEach { it.webView.clearCache(true) }
    }

    fun closeSession(appId: Long) {
        callbacksMap.remove(appId)
        val removed = containers.remove(appId)
        if (removed != null) {
            destroyWebView(removed.webView)
        }
        _sessions.value = _sessions.value.filterNot { it.appId == appId }
    }

    fun closeAllSessions() {
        callbacksMap.clear()
        containers.values.forEach { destroyWebView(it.webView) }
        containers.clear()
        _sessions.value = emptyList()
    }

    fun getCurrentUrl(appId: Long): String? =
        containers[appId]?.webView?.url ?: _sessions.value.firstOrNull { it.appId == appId }?.currentUrl

    fun destroyAll() {
        closeAllSessions()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureSecurityAndSettings(managed: ManagedContainer) {
        val webView = managed.webView
        val settings = webView.settings

        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        @Suppress("DEPRECATION")
        settings.allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        settings.allowUniversalAccessFromFileURLs = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(true)
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.mediaPlaybackRequiresUserGesture = false
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.userAgentString = if (managed.desktopMode) desktopUserAgent else managed.defaultUserAgent

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, false)

        webView.setDownloadListener { url, _, _, _, _ ->
            if (url.isNullOrBlank()) return@setDownloadListener
            val uri = try {
                Uri.parse(url)
            } catch (_: Exception) {
                return@setDownloadListener
            }
            if (UrlValidator.isSafeWebNavigation(uri)) {
                callbacksMap[managed.app.id]?.onDownloadRequested(url)
            } else {
                callbacksMap[managed.app.id]?.onBlockedLink(
                    url,
                    "Download bloqueado: apenas links seguros (HTTPS) são permitidos."
                )
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return true
                val scheme = uri.scheme?.lowercase().orEmpty()

                if (UrlValidator.isAllowedExternalScheme(uri)) {
                    callbacksMap[managed.app.id]?.onExternalSchemeRequested(uri)
                    return true
                }

                if (scheme == "http") {
                    val upgraded = uri.buildUpon().scheme("https").build()
                    if (UrlValidator.isSafeWebNavigation(upgraded)) {
                        view?.loadUrl(upgraded.toString())
                    } else {
                        callbacksMap[managed.app.id]?.onBlockedLink(
                            uri.toString(),
                            "Endereço bloqueado por segurança."
                        )
                    }
                    return true
                }

                if (!UrlValidator.isSafeWebNavigation(uri)) {
                    callbacksMap[managed.app.id]?.onBlockedLink(
                        uri.toString(),
                        "Link externo ou inseguro bloqueado."
                    )
                    return true
                }

                if (managed.lockToDomain && request.isForMainFrame &&
                    !UrlValidator.isSameOrSubdomain(uri, managed.app.domain)
                ) {
                    callbacksMap[managed.app.id]?.onBlockedLink(
                        uri.toString(),
                        "Link fora de ${managed.app.domain}. Você pode abri-lo no navegador externo."
                    )
                    return true
                }

                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                val current = url ?: managed.app.url
                updateSession(managed.app.id) {
                    it.copy(
                        currentUrl = current,
                        isSecure = current.startsWith("https://"),
                        isLoading = true,
                        hasError = false,
                        errorMessage = null,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true,
                        lastActiveAt = System.currentTimeMillis()
                    )
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val current = url ?: managed.app.url
                CookieManager.getInstance().flush()
                updateSession(managed.app.id) {
                    it.copy(
                        currentUrl = current,
                        pageTitle = view?.title?.takeIf { t -> t.isNotBlank() } ?: managed.app.name,
                        isSecure = current.startsWith("https://"),
                        isLoading = false,
                        progress = 100,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true,
                        lastActiveAt = System.currentTimeMillis()
                    )
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    updateSession(managed.app.id) {
                        it.copy(
                            isLoading = false,
                            hasError = true,
                            errorMessage = error?.description?.toString()
                                ?: "Não foi possível carregar este aplicativo web."
                        )
                    }
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                updateSession(managed.app.id) {
                    it.copy(
                        progress = newProgress,
                        isLoading = newProgress < 100,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true
                    )
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    updateSession(managed.app.id) {
                        it.copy(pageTitle = title)
                    }
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                if (managed.blockPopups) {
                    return false
                }
                val hitResult = view?.hitTestResult
                val targetUrl = hitResult?.extra
                if (!targetUrl.isNullOrBlank()) {
                    val uri = Uri.parse(targetUrl)
                    if (UrlValidator.isSafeWebNavigation(uri)) {
                        view.loadUrl(targetUrl)
                    }
                }
                return false
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                val acceptTypes = fileChooserParams?.acceptTypes ?: arrayOf("*/*")
                val cb = callbacksMap[managed.app.id]
                if (cb != null) {
                    cb.onOpenFileChooser(filePathCallback, acceptTypes)
                    return true
                }
                filePathCallback.onReceiveValue(null)
                return false
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    callbacksMap[managed.app.id]?.onShowFullscreenView(view, callback)
                }
            }

            override fun onHideCustomView() {
                callbacksMap[managed.app.id]?.onHideFullscreenView()
            }
        }
    }

    private fun applyDesktopMode(managed: ManagedContainer, desktop: Boolean, reload: Boolean) {
        managed.desktopMode = desktop
        managed.webView.settings.userAgentString =
            if (desktop) desktopUserAgent else managed.defaultUserAgent
        if (reload) {
            managed.webView.reload()
        }
    }

    private fun evictIfNeeded() {
        while (containers.size >= maxSessions) {
            val oldest = containers.entries.minByOrNull { it.value.lastUsedAt } ?: break
            closeSession(oldest.key)
        }
    }

    private fun destroyWebView(webView: WebView) {
        try {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.webChromeClient = null
            webView.removeAllViews()
            webView.destroy()
        } catch (_: Exception) {
        }
    }

    private fun updateSession(appId: Long, transform: (ActiveSessionInfo) -> ActiveSessionInfo) {
        val currentList = _sessions.value
        val existing = currentList.firstOrNull { it.appId == appId }
        val updated = if (existing != null) {
            currentList.map { if (it.appId == appId) transform(it) else it }
        } else {
            val managed = containers[appId] ?: return
            val seed = ActiveSessionInfo(
                appId = appId,
                appName = managed.app.name,
                domain = managed.app.domain,
                rootUrl = managed.app.url,
                currentUrl = managed.app.url,
                pageTitle = managed.app.name,
                accentColorHex = managed.app.accentColorHex,
                progress = 0,
                isLoading = true,
                isSecure = managed.app.url.startsWith("https://"),
                canGoBack = false,
                canGoForward = false,
                desktopMode = managed.desktopMode,
                hasError = false,
                errorMessage = null,
                lastActiveAt = System.currentTimeMillis()
            )
            listOf(transform(seed)) + currentList
        }
        _sessions.value = updated.sortedByDescending { it.lastActiveAt }
    }

    private fun emitSessions() {
        _sessions.value = _sessions.value.sortedByDescending { session ->
            containers[session.appId]?.lastUsedAt ?: session.lastActiveAt
        }
    }
}
