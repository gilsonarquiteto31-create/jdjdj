package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.data.model.WebAppEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppOptionsSheet(
    app: WebAppEntity,
    isActiveSession: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleDesktop: () -> Unit,
    onClearCache: () -> Unit,
    onEdit: () -> Unit,
    onCloseSession: () -> Unit,
    onRemove: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                AppIconTile(
                    name = app.name,
                    domain = app.domain,
                    accentColorHex = app.accentColorHex,
                    size = 52.dp,
                    cornerRadius = 16.dp,
                    isActiveSession = isActiveSession
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = app.domain,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            OptionSheetRow(
                icon = Icons.Rounded.OpenInNew,
                label = if (isActiveSession) "Voltar ao app aberto" else "Abrir no gerenciador",
                onClick = {
                    onDismiss()
                    onOpen()
                }
            )
            OptionSheetRow(
                icon = Icons.Rounded.PushPin,
                label = if (app.isPinned) "Desafixar dos favoritos" else "Fixar nos favoritos",
                onClick = {
                    onDismiss()
                    onTogglePin()
                }
            )
            OptionSheetRow(
                icon = if (app.desktopMode) Icons.Rounded.Smartphone else Icons.Rounded.DesktopWindows,
                label = if (app.desktopMode) "Usar modo móvel" else "Usar modo desktop",
                onClick = {
                    onDismiss()
                    onToggleDesktop()
                }
            )
            OptionSheetRow(
                icon = Icons.Rounded.CleaningServices,
                label = "Limpar cache deste app",
                onClick = {
                    onDismiss()
                    onClearCache()
                }
            )
            OptionSheetRow(
                icon = Icons.Rounded.Edit,
                label = "Editar nome, URL ou ícone",
                onClick = {
                    onDismiss()
                    onEdit()
                }
            )

            if (isActiveSession) {
                OptionSheetRow(
                    icon = Icons.Rounded.Close,
                    label = "Encerrar sessão aberta",
                    onClick = {
                        onDismiss()
                        onCloseSession()
                    }
                )
            }

            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(4.dp))

            OptionSheetRow(
                icon = Icons.Rounded.DeleteOutline,
                label = "Remover do gerenciador",
                tint = MaterialTheme.colorScheme.error,
                onClick = {
                    onDismiss()
                    onRemove()
                }
            )
        }
    }
}

@Composable
private fun OptionSheetRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint
        )
    }
}
