package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.container.ActiveSessionInfo
import com.example.container.ContainerCallbacks
import com.example.container.WebViewContainerPool
import com.example.data.model.WebAppEntity
import com.example.data.security.UrlValidator
import com.example.ui.components.AppIconTile

@Composable
fun WebAppContainerScreen(
    app: WebAppEntity,
    sessionInfo: ActiveSessionInfo?,
    containerPool: WebViewContainerPool,
    blockPopups: Boolean,
    globalLockToDomain: Boolean,
    onMinimize: () -> Unit,
    onCloseSession: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onClearAppCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showOverflowMenu by remember { mutableStateOf(false) }
    var blockedPrompt by remember { mutableStateOf<Pair<String, String>?>(null) }
    var downloadPromptUrl by remember { mutableStateOf<String?>(null) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pendingFileCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        pendingFileCallback = null
    }

    val effectiveLockToDomain = app.lockToDomain || globalLockToDomain

    val callbacks = remember(app.id) {
        object : ContainerCallbacks {
            override fun onExternalSchemeRequested(uri: Uri) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                }
            }

            override fun onBlockedLink(url: String, reason: String) {
                blockedPrompt = url to reason
            }

            override fun onDownloadRequested(url: String) {
                downloadPromptUrl = url
            }

            override fun onOpenFileChooser(
                callback: ValueCallback<Array<Uri>>,
                acceptTypes: Array<String>
            ) {
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = callback
                val normalizedTypes = acceptTypes
                    .flatMap { it.split(",") }
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .ifEmpty { listOf("*/*") }
                    .toTypedArray()
                try {
                    filePickerLauncher.launch(normalizedTypes)
                } catch (_: Exception) {
                    callback.onReceiveValue(null)
                    pendingFileCallback = null
                }
            }

            override fun onShowFullscreenView(
                view: View,
                callback: WebChromeClient.CustomViewCallback
            ) {
                fullscreenView = view
                fullscreenCallback = callback
            }

            override fun onHideFullscreenView() {
                fullscreenCallback?.onCustomViewHidden()
                fullscreenCallback = null
                fullscreenView = null
            }
        }
    }

    DisposableEffect(app.id) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            fullscreenCallback?.onCustomViewHidden()
            fullscreenCallback = null
            fullscreenView = null
            containerPool.detachCallback(app.id)
        }
    }

    BackHandler {
        when {
            fullscreenView != null -> {
                fullscreenCallback?.onCustomViewHidden()
                fullscreenCallback = null
                fullscreenView = null
            }
            containerPool.goBack(app.id) -> Unit
            else -> onMinimize()
        }
    }

    // Blocked external link confirmation dialog
    blockedPrompt?.let { (url, reason) ->
        val safeExternal = remember(url) {
            try {
                UrlValidator.isSafeWebNavigation(Uri.parse(url))
            } catch (_: Exception) {
                false
            }
        }
        AlertDialog(
            onDismissRequest = { blockedPrompt = null },
            title = { Text("Link externo interceptado") },
            text = {
                Text("$reason\n\n$url")
            },
            confirmButton = {
                if (safeExternal) {
                    Button(
                        onClick = {
                            blockedPrompt = null
                            openExternally(context, url)
                        }
                    ) {
                        Text("Abrir fora")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { blockedPrompt = null }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    // Download confirmation dialog (zero-permission safe handoff)
    downloadPromptUrl?.let { dlUrl ->
        AlertDialog(
            onDismissRequest = { downloadPromptUrl = null },
            title = { Text("Baixar arquivo?") },
            text = {
                Text("Deseja abrir este download seguro no navegador do sistema?\n\n${UrlValidator.extractDomain(dlUrl)}")
            },
            confirmButton = {
                Button(
                    onClick = {
                        downloadPromptUrl = null
                        openExternally(context, dlUrl)
                    }
                ) {
                    Text("Baixar")
                }
            },
            dismissButton = {
                TextButton(onClick = { downloadPromptUrl = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact OS-style Container Top Bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier.testTag("container_minimize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = stringResource(R.string.cd_minimize),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        AppIconTile(
                            name = app.name,
                            domain = app.domain,
                            accentColorHex = app.accentColorHex,
                            size = 30.dp,
                            cornerRadius = 9.dp
                        )

                        Spacer(Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sessionInfo?.pageTitle?.takeIf { it.isNotBlank() } ?: app.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (sessionInfo?.isSecure != false) {
                                        Icons.Rounded.Lock
                                    } else {
                                        Icons.Rounded.Warning
                                    },
                                    contentDescription = if (sessionInfo?.isSecure != false) {
                                        stringResource(R.string.cd_secure_connection)
                                    } else {
                                        stringResource(R.string.cd_insecure_connection)
                                    },
                                    tint = if (sessionInfo?.isSecure != false) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = UrlValidator.extractDomain(sessionInfo?.currentUrl ?: app.url)
                                        .ifBlank { app.domain },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { containerPool.reload(app.id) },
                            modifier = Modifier.testTag("container_reload_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_reload),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("container_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_more_options),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (app.desktopMode) "Usar modo móvel" else "Usar modo desktop") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (app.desktopMode) Icons.Rounded.Smartphone else Icons.Rounded.DesktopWindows,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onToggleDesktopMode()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (app.isPinned) "Remover dos favoritos" else "Fixar nos favoritos") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (app.isPinned) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onTogglePin()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Compartilhar link") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        val shareUrl = containerPool.getCurrentUrl(app.id) ?: app.url
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            putExtra(Intent.EXTRA_TEXT, shareUrl)
                                            type = "text/plain"
                                        }
                                        context.startActivity(
                                            Intent.createChooser(sendIntent, "Compartilhar link")
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Abrir no navegador externo") },
                                    leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        openExternally(context, containerPool.getCurrentUrl(app.id) ?: app.url)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Limpar cache deste app") },
                                    leadingIcon = { Icon(Icons.Rounded.CleaningServices, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onClearAppCache()
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Encerrar app",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onCloseSession()
                                    }
                                )
                            }
                        }
                    }

                    if (sessionInfo?.isLoading == true) {
                        val progress = (sessionInfo.progress / 100f).coerceIn(0.05f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            // Embedded WebView Host
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            ) {
                AndroidView(
                    factory = { ctx ->
                        val host = FrameLayout(ctx)
                        val webView = containerPool.getOrCreateWebView(
                            app = app,
                            initialDesktopMode = app.desktopMode,
                            blockPopups = blockPopups,
                            lockToDomain = effectiveLockToDomain,
                            callbacks = callbacks
                        )
                        (webView.parent as? ViewGroup)?.removeView(webView)
                        host.addView(
                            webView,
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        host
                    },
                    update = { host ->
                        val webView = containerPool.getOrCreateWebView(
                            app = app,
                            initialDesktopMode = app.desktopMode,
                            blockPopups = blockPopups,
                            lockToDomain = effectiveLockToDomain,
                            callbacks = callbacks
                        )
                        if (webView.parent !== host) {
                            (webView.parent as? ViewGroup)?.removeView(webView)
                            host.removeAllViews()
                            host.addView(
                                webView,
                                ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Graceful Error Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = sessionInfo?.hasError == true,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Sem conexão com ${app.name}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = sessionInfo?.errorMessage
                                ?: "Verifique sua internet ou tente abrir novamente.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { containerPool.reload(app.id) }) {
                                Text(stringResource(R.string.action_retry))
                            }
                            TextButton(onClick = onMinimize) {
                                Text("Voltar ao Hub")
                            }
                        }
                    }
                }
            }

            // Slim Bottom Navigation Dock for Container
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (!containerPool.goBack(app.id)) {
                                    onMinimize()
                                }
                            },
                            modifier = Modifier.testTag("container_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(
                            onClick = { containerPool.goForward(app.id) },
                            enabled = sessionInfo?.canGoForward == true,
                            modifier = Modifier.testTag("container_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(R.string.cd_forward),
                                tint = if (sessionInfo?.canGoForward == true) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        }

                        IconButton(
                            onClick = onToggleDesktopMode,
                            modifier = Modifier.testTag("container_desktop_button")
                        ) {
                            Icon(
                                imageVector = if (app.desktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.Smartphone,
                                contentDescription = "Alternar modo móvel/desktop",
                                tint = if (app.desktopMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier.testTag("container_hub_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = stringResource(R.string.cd_minimize),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen Video Layer
        fullscreenView?.let { customView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = {
                        (customView.parent as? ViewGroup)?.removeView(customView)
                        customView
                    },
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = {
                        fullscreenCallback?.onCustomViewHidden()
                        fullscreenCallback = null
                        fullscreenView = null
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FullscreenExit,
                        contentDescription = "Sair da tela cheia",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

private fun openExternally(context: android.content.Context, url: String) {
    try {
        val uri = Uri.parse(url)
        if (UrlValidator.isSafeWebNavigation(uri) || UrlValidator.isAllowedExternalScheme(uri)) {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    } catch (_: Exception) {
    }
}
