package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "web_apps",
    indices = [Index(value = ["url"], unique = true)]
)
data class WebAppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val url: String,
    val domain: String,
    val category: String = AppCategory.OTHER.name,
    val accentColorHex: Long = AppCategory.OTHER.colorHex,
    val isPinned: Boolean = false,
    val desktopMode: Boolean = false,
    val lockToDomain: Boolean = false,
    val lastOpenedAt: Long = 0L,
    val openCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val description: String = ""
)

@Entity(tableName = "hub_preferences")
data class HubPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val keepAppsAlive: Boolean = true,
    val blockPopups: Boolean = true,
    val defaultDesktopMode: Boolean = false,
    val lockExternalLinks: Boolean = false,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val initializedCatalog: Boolean = false
)
