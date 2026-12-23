package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.security.UrlValidator
import com.example.ui.theme.ActiveDotColor

@Composable
fun AppIconTile(
    name: String,
    domain: String,
    accentColorHex: Long,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    cornerRadius: Dp = 18.dp,
    isActiveSession: Boolean = false
) {
    val accentColor = Color(accentColorHex)
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    val activeDotCd = stringResource(R.string.cd_active_session_dot)
    val context = LocalContext.current

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.22f),
                            accentColor.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = accentColor.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(cornerRadius)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (domain.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(UrlValidator.faviconUrl(domain))
                        .crossfade(true)
                        .build(),
                    contentDescription = name,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(size * 0.18f)
                        .clip(RoundedCornerShape(cornerRadius * 0.5f)),
                    contentScale = ContentScale.Fit,
                    loading = {
                        MonogramFallback(initial = initial, color = accentColor, tileSize = size)
                    },
                    error = {
                        MonogramFallback(initial = initial, color = accentColor, tileSize = size)
                    }
                )
            } else {
                MonogramFallback(initial = initial, color = accentColor, tileSize = size)
            }
        }

        if (isActiveSession) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(ActiveDotColor)
                    .semantics { contentDescription = activeDotCd }
            )
        }
    }
}

@Composable
private fun MonogramFallback(
    initial: String,
    color: Color,
    tileSize: Dp
) {
    val fontSize = (tileSize.value * 0.36f).sp
    Text(
        text = initial,
        color = color,
        fontSize = fontSize,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleLarge
    )
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format("%.2f GB", gb)
}

fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0L) return "Agora"
    val diffSec = ((System.currentTimeMillis() - timestamp) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Agora"
        diffSec < 3600L -> "${diffSec / 60L} min atrás"
        diffSec < 86400L -> "${diffSec / 3600L} h atrás"
        else -> "${diffSec / 86400L} d atrás"
    }
}
