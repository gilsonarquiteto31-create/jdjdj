package com.example.data.repository

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.example.data.catalog.CatalogEntry
import com.example.data.catalog.WebAppCatalog
import com.example.data.local.WebAppDao
import com.example.data.model.AppCategory
import com.example.data.model.HubPreferencesEntity
import com.example.data.model.ThemeMode
import com.example.data.model.WebAppEntity
import com.example.data.security.UrlValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class HubRepository(
    private val context: Context,
    private val dao: WebAppDao
) {
    val allApps: Flow<List<WebAppEntity>> = dao.observeAll()

    val preferences: Flow<HubPreferencesEntity> = dao.observePreferences().map {
        it ?: HubPreferencesEntity()
    }

    suspend fun ensureStarterAppsLoaded() {
        val currentPrefs = dao.getPreferences() ?: HubPreferencesEntity()
        if (!currentPrefs.initializedCatalog) {
            if (dao.count() == 0) {
                dao.insertAll(WebAppCatalog.starterEntries.map { it.toEntity() })
            }
            dao.savePreferences(currentPrefs.copy(initializedCatalog = true))
        }
    }

    suspend fun addCustomApp(
        name: String,
        normalizedUrl: String,
        domain: String,
        category: AppCategory,
        accentColorHex: Long,
        description: String = ""
    ): Long {
        val existing = dao.getByUrl(normalizedUrl)
        if (existing != null) return existing.id
        return dao.insert(
            WebAppEntity(
                name = name.trim(),
                url = normalizedUrl,
                domain = domain,
                category = category.name,
                accentColorHex = accentColorHex,
                description = description.trim()
            )
        )
    }

    suspend fun addFromCatalog(entry: CatalogEntry): Long {
        val existing = dao.getByUrl(entry.url)
        if (existing != null) return existing.id
        return dao.insert(entry.toEntity())
    }

    suspend fun updateApp(
        app: WebAppEntity,
        name: String,
        normalizedUrl: String,
        category: AppCategory,
        accentColorHex: Long,
        desktopMode: Boolean,
        lockToDomain: Boolean
    ) {
        dao.update(
            app.copy(
                name = name.trim(),
                url = normalizedUrl,
                domain = UrlValidator.extractDomain(normalizedUrl),
                category = category.name,
                accentColorHex = accentColorHex,
                desktopMode = desktopMode,
                lockToDomain = lockToDomain
            )
        )
    }

    suspend fun removeApp(appId: Long) {
        dao.deleteById(appId)
    }

    suspend fun togglePinned(appId: Long, pinned: Boolean) {
        dao.setPinned(appId, pinned)
    }

    suspend fun setDesktopMode(appId: Long, desktopMode: Boolean) {
        dao.setDesktopMode(appId, desktopMode)
    }

    suspend fun recordOpen(appId: Long) {
        dao.recordOpen(appId, System.currentTimeMillis())
    }

    suspend fun updatePreferences(transform: (HubPreferencesEntity) -> HubPreferencesEntity) {
        val current = dao.getPreferences() ?: HubPreferencesEntity()
        dao.savePreferences(transform(current))
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        updatePreferences { it.copy(themeMode = mode.name) }
    }

    suspend fun calculateCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        val cacheDir = context.cacheDir
        val externalCache = context.externalCacheDir
        val webViewDir = File(context.applicationInfo.dataDir, "app_webview")
        directorySize(cacheDir) + directorySize(externalCache) + directorySize(File(webViewDir, "Cache"))
    }

    suspend fun clearCacheOnly(): Long = withContext(Dispatchers.IO) {
        deleteContents(context.cacheDir)
        context.externalCacheDir?.let { deleteContents(it) }
        val webViewCache = File(File(context.applicationInfo.dataDir, "app_webview"), "Cache")
        if (webViewCache.exists()) {
            deleteContents(webViewCache)
        }
        calculateCacheSizeBytes()
    }

    suspend fun clearAllSessionsAndCookies(): Long = withContext(Dispatchers.IO) {
        withContext(Dispatchers.Main) {
            try {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
            } catch (_: Exception) {
            }
        }
        clearCacheOnly()
    }

    private fun directorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var total = 0L
        val children = dir.listFiles() ?: return 0L
        for (child in children) {
            total += directorySize(child)
        }
        return total
    }

    private fun deleteContents(dir: File?) {
        if (dir == null || !dir.exists()) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                deleteContents(child)
            }
            try {
                child.delete()
            } catch (_: Exception) {
            }
        }
    }
}
