package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppCategory(
    val label: String,
    val icon: ImageVector,
    val colorHex: Long
) {
    SOCIAL("Social", Icons.Rounded.Forum, 0xFF2D5BFF),
    VIDEO("Mídia", Icons.Rounded.PlayCircle, 0xFFE53935),
    WORK("Trabalho", Icons.Rounded.Work, 0xFF00897B),
    NEWS("Notícias", Icons.Rounded.Newspaper, 0xFF5E35B1),
    SHOPPING("Compras", Icons.Rounded.ShoppingBag, 0xFFF4511E),
    FINANCE("Finanças", Icons.Rounded.AttachMoney, 0xFF2E7D32),
    TOOLS("Ferramentas", Icons.Rounded.Build, 0xFF0277BD),
    GAMES("Jogos", Icons.Rounded.SportsEsports, 0xFFD81B60),
    OTHER("Outros", Icons.Rounded.Apps, 0xFF546E7A);

    companion object {
        fun fromName(name: String): AppCategory =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Escuro");

    companion object {
        fun fromName(name: String): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}
