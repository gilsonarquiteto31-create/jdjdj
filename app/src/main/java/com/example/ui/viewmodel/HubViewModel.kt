package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.container.ActiveSessionInfo
import com.example.container.WebViewContainerPool
import com.example.data.catalog.CatalogEntry
import com.example.data.local.AppDatabase
import com.example.data.model.AppCategory
import com.example.data.model.HubPreferencesEntity
import com.example.data.model.ThemeMode
import com.example.data.model.WebAppEntity
import com.example.data.repository.HubRepository
import com.example.data.security.UrlValidationResult
import com.example.data.security.UrlValidator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HubTab {
    HOME, CATALOG, SESSIONS, SETTINGS
}

enum class AppSortOrder(val label: String) {
    RECENT("Recentes"),
    NAME_ASC("A–Z"),
    MOST_USED("Mais usados")
}

enum class CategoryFilter(val label: String) {
    ALL("Todos"),
    PINNED("Favoritos"),
    SOCIAL("Social"),
    VIDEO("Mídia"),
    WORK("Trabalho"),
    NEWS("Notícias"),
    SHOPPING("Compras"),
    FINANCE("Finanças"),
    TOOLS("Ferramentas"),
    GAMES("Jogos"),
    OTHER("Outros");

    fun matches(app: WebAppEntity): Boolean = when (this) {
        ALL -> true
        PINNED -> app.isPinned
        else -> app.category == this.name
    }
}

class HubViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = HubRepository(application, database.webAppDao())
    val containerPool = WebViewContainerPool(application)

    val allApps: StateFlow<List<WebAppEntity>> = repository.allApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<HubPreferencesEntity> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HubPreferencesEntity())

    val activeSessions: StateFlow<List<ActiveSessionInfo>> = containerPool.sessions

    private val _selectedTab = MutableStateFlow(HubTab.HOME)
    val selectedTab: StateFlow<HubTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(CategoryFilter.ALL)
    val selectedFilter: StateFlow<CategoryFilter> = _selectedFilter.asStateFlow()

    private val _sortOrder = MutableStateFlow(AppSortOrder.RECENT)
    val sortOrder: StateFlow<AppSortOrder> = _sortOrder.asStateFlow()

    private val _runningApp = MutableStateFlow<WebAppEntity?>(null)
    val runningApp: StateFlow<WebAppEntity?> = _runningApp.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _editingApp = MutableStateFlow<WebAppEntity?>(null)
    val editingApp: StateFlow<WebAppEntity?> = _editingApp.asStateFlow()

    private val _showAddSheet = MutableStateFlow(false)
    val showAddSheet: StateFlow<Boolean> = _showAddSheet.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>()
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    val filteredApps: StateFlow<List<WebAppEntity>> = combine(
        allApps,
        _searchQuery,
        _selectedFilter,
        _sortOrder
    ) { apps, query, filter, sort ->
        val normalizedQuery = query.trim().lowercase()
        val matched = apps.filter { app ->
            filter.matches(app) && (
                normalizedQuery.isEmpty() ||
                    app.name.lowercase().contains(normalizedQuery) ||
                    app.domain.lowercase().contains(normalizedQuery)
                )
        }
        when (sort) {
            AppSortOrder.RECENT -> matched.sortedWith(
                compareByDescending<WebAppEntity> { it.isPinned }
                    .thenByDescending { it.lastOpenedAt }
                    .thenBy { it.name.lowercase() }
            )
            AppSortOrder.NAME_ASC -> matched.sortedBy { it.name.lowercase() }
            AppSortOrder.MOST_USED -> matched.sortedWith(
                compareByDescending<WebAppEntity> { it.openCount }
                    .thenByDescending { it.isPinned }
                    .thenBy { it.name.lowercase() }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedApps: StateFlow<List<WebAppEntity>> = combine(allApps, _searchQuery, _selectedFilter) { apps, query, filter ->
        if (query.isNotBlank() || filter != CategoryFilter.ALL) emptyList()
        else apps.filter { it.isPinned }.take(8)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureStarterAppsLoaded()
            refreshCacheSize()
        }
    }

    fun selectTab(tab: HubTab) {
        _selectedTab.value = tab
        if (tab == HubTab.SETTINGS) {
            refreshCacheSize()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: CategoryFilter) {
        _selectedFilter.value = filter
    }

    fun cycleSortOrder() {
        val entries = AppSortOrder.entries
        val nextIndex = (entries.indexOf(_sortOrder.value) + 1) % entries.size
        _sortOrder.value = entries[nextIndex]
    }

    fun openAddSheet() {
        _editingApp.value = null
        _showAddSheet.value = true
    }

    fun openEditSheet(app: WebAppEntity) {
        _editingApp.value = app
        _showAddSheet.value = true
    }

    fun dismissAddEditSheet() {
        _showAddSheet.value = false
        _editingApp.value = null
    }

    fun launchApp(app: WebAppEntity) {
        _runningApp.value = app
        viewModelScope.launch {
            repository.recordOpen(app.id)
        }
    }

    fun minimizeRunningApp() {
        val current = _runningApp.value
        _runningApp.value = null
        if (current != null) {
            if (!preferences.value.keepAppsAlive) {
                containerPool.closeSession(current.id)
            }
            refreshCacheSize()
        }
    }

    fun closeRunningAppCompletely(appId: Long) {
        if (_runningApp.value?.id == appId) {
            _runningApp.value = null
        }
        containerPool.closeSession(appId)
        refreshCacheSize()
        emitToast("Sessão encerrada.")
    }

    fun closeAllSessions() {
        _runningApp.value = null
        containerPool.closeAllSessions()
        refreshCacheSize()
        emitToast("Todos os apps abertos foram encerrados.")
    }

    fun saveAppFromSheet(
        name: String,
        rawUrl: String,
        category: AppCategory,
        accentColorHex: Long,
        desktopMode: Boolean,
        lockToDomain: Boolean,
        onError: (String) -> Unit
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            onError("Digite um nome para o aplicativo.")
            return
        }

        when (val validation = UrlValidator.validateUserInput(rawUrl)) {
            is UrlValidationResult.Invalid -> {
                onError(validation.message)
                return
            }
            is UrlValidationResult.Valid -> {
                val editing = _editingApp.value
                viewModelScope.launch {
                    if (editing != null) {
                        repository.updateApp(
                            app = editing,
                            name = cleanName,
                            normalizedUrl = validation.normalizedUrl,
                            category = category,
                            accentColorHex = accentColorHex,
                            desktopMode = desktopMode,
                            lockToDomain = lockToDomain
                        )
                        emitToast("$cleanName atualizado.")
                    } else {
                        val id = repository.addCustomApp(
                            name = cleanName,
                            normalizedUrl = validation.normalizedUrl,
                            domain = validation.domain,
                            category = category,
                            accentColorHex = accentColorHex
                        )
                        if (id > 0 && (desktopMode || lockToDomain)) {
                            val created = allApps.value.firstOrNull { it.id == id }
                            if (created != null) {
                                repository.updateApp(
                                    app = created,
                                    name = cleanName,
                                    normalizedUrl = validation.normalizedUrl,
                                    category = category,
                                    accentColorHex = accentColorHex,
                                    desktopMode = desktopMode,
                                    lockToDomain = lockToDomain
                                )
                            }
                        }
                        val note = if (validation.upgradedFromHttp) {
                            "$cleanName adicionado usando HTTPS seguro."
                        } else {
                            "$cleanName adicionado ao NuvemHub."
                        }
                        emitToast(note)
                    }
                    dismissAddEditSheet()
                }
            }
        }
    }

    fun addOrOpenCatalogEntry(entry: CatalogEntry) {
        val existing = allApps.value.firstOrNull {
            it.url.equals(entry.url, ignoreCase = true) ||
                it.domain.equals(entry.domain, ignoreCase = true)
        }
        if (existing != null) {
            launchApp(existing)
        } else {
            viewModelScope.launch {
                repository.addFromCatalog(entry)
                emitToast("${entry.name} adicionado ao seu Hub.")
            }
        }
    }

    fun togglePinned(app: WebAppEntity) {
        viewModelScope.launch {
            repository.togglePinned(app.id, !app.isPinned)
            emitToast(if (!app.isPinned) "${app.name} fixado nos favoritos." else "${app.name} removido dos favoritos.")
        }
    }

    fun toggleAppDesktopMode(app: WebAppEntity) {
        val next = !app.desktopMode
        viewModelScope.launch {
            repository.setDesktopMode(app.id, next)
            containerPool.setDesktopMode(app.id, next)
            if (_runningApp.value?.id == app.id) {
                _runningApp.value = app.copy(desktopMode = next)
            }
            emitToast(if (next) "Modo desktop ativado para ${app.name}." else "Modo móvel ativado para ${app.name}.")
        }
    }

    fun clearAppData(app: WebAppEntity) {
        containerPool.clearAppCacheAndReload(app.id)
        refreshCacheSize()
        emitToast("Cache de ${app.name} limpo.")
    }

    fun removeApp(app: WebAppEntity) {
        viewModelScope.launch {
            containerPool.closeSession(app.id)
            if (_runningApp.value?.id == app.id) {
                _runningApp.value = null
            }
            repository.removeApp(app.id)
            emitToast("${app.name} removido do gerenciador.")
        }
    }

    fun setKeepAppsAlive(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(keepAppsAlive = enabled) }
            if (!enabled) {
                val runningId = _runningApp.value?.id
                activeSessions.value
                    .filter { it.appId != runningId }
                    .forEach { containerPool.closeSession(it.appId) }
            }
        }
    }

    fun setBlockPopups(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(blockPopups = enabled) }
        }
    }

    fun setDefaultDesktopMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(defaultDesktopMode = enabled) }
        }
    }

    fun setLockExternalLinks(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(lockExternalLinks = enabled) }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = repository.calculateCacheSizeBytes()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            containerPool.clearAllCachesInMemory()
            _cacheSizeBytes.value = repository.clearCacheOnly()
            emitToast("Cache temporário limpo com sucesso.")
        }
    }

    fun clearCookiesAndSessions() {
        viewModelScope.launch {
            containerPool.closeAllSessions()
            _runningApp.value = null
            _cacheSizeBytes.value = repository.clearAllSessionsAndCookies()
            emitToast("Todas as sessões, cookies e cache foram limpos.")
        }
    }

    private fun emitToast(message: String) {
        viewModelScope.launch {
            _snackbarMessage.emit(message)
        }
    }

    override fun onCleared() {
        super.onCleared()
        containerPool.destroyAll()
    }
}
