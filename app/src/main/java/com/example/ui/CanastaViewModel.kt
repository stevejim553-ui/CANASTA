package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.CanastaRepository
import com.example.data.backup.BackupSummary
import com.example.data.backup.CanastaBackupPayload
import com.example.data.local.CategoryEntity
import com.example.data.local.DeletedItemEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.ShoppingListEntity
import com.example.data.local.ShoppingListWithStats
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.data.update.ApkUpdateDownloader
import com.example.data.update.AppUpdateInfo
import com.example.data.update.GitHubUpdateChecker
import com.example.ui.theme.TextSizeOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val bytesDownloaded: Long, val totalBytes: Long) : UpdateDownloadState
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

class CanastaViewModel(
    private val repository: CanastaRepository,
    private val preferences: UserPreferencesRepository,
    private val apkDownloader: ApkUpdateDownloader,
    private val updateChecker: GitHubUpdateChecker = GitHubUpdateChecker()
) : ViewModel() {

    val settings: StateFlow<UserSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val listsWithStats: StateFlow<List<ShoppingListWithStats>> = repository.listsWithStatsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = repository.categoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deletedItems: StateFlow<List<DeletedItemEntity>> = repository.observeDeletedItemsLast30Days()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _autoBackupSummary = MutableStateFlow<BackupSummary?>(null)
    val autoBackupSummary: StateFlow<BackupSummary?> = _autoBackupSummary.asStateFlow()

    private val _pendingExternalRestore =
        MutableStateFlow<Pair<CanastaBackupPayload, BackupSummary>?>(null)
    val pendingExternalRestore: StateFlow<Pair<CanastaBackupPayload, BackupSummary>?> =
        _pendingExternalRestore.asStateFlow()

    private val _isCheckingUpdates = MutableStateFlow(false)
    val isCheckingUpdates: StateFlow<Boolean> = _isCheckingUpdates.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _showUpdateAvailableDialog = MutableStateFlow(false)
    val showUpdateAvailableDialog: StateFlow<Boolean> = _showUpdateAvailableDialog.asStateFlow()

    private val _updateDownloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val updateDownloadState: StateFlow<UpdateDownloadState> = _updateDownloadState.asStateFlow()

    private val _installApkEvents = MutableSharedFlow<File>(extraBufferCapacity = 1)
    val installApkEvents: SharedFlow<File> = _installApkEvents.asSharedFlow()

    private var downloadJob: Job? = null

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.initializeApp()
            _autoBackupSummary.value = repository.inspectAutoBackup()
            checkForUpdates(manual = false)
        }
    }

    fun observeList(listId: String): Flow<ShoppingListEntity?> = repository.observeList(listId)

    fun observeItemsForList(listId: String): Flow<List<ShoppingItemEntity>> =
        repository.observeItemsForList(listId)

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setTextSize(option: TextSizeOption) {
        viewModelScope.launch {
            preferences.setTextSize(option)
        }
    }

    fun createList(
        name: String,
        colorKey: String,
        iconKey: String,
        categoriesEnabled: Boolean,
        onCreated: (String) -> Unit = {}
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createList(name, colorKey, iconKey, categoriesEnabled)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            onCreated(id)
        }
    }

    fun updateList(
        list: ShoppingListEntity,
        name: String,
        colorKey: String,
        iconKey: String,
        categoriesEnabled: Boolean
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateList(list, name, colorKey, iconKey, categoriesEnabled)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            _messages.tryEmit("Lista actualizada")
        }
    }

    fun deleteList(listId: String) {
        viewModelScope.launch {
            repository.deleteList(listId)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            _messages.tryEmit("Lista eliminada (artículos movidos a la papelera)")
        }
    }

    fun addItem(listId: String, name: String, quantity: String = "", categoryId: String? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addItem(listId, name, quantity, categoryId)
            _autoBackupSummary.value = repository.inspectAutoBackup()
        }
    }

    fun addItemsFromVoice(listId: String, spokenText: String, categoryId: String? = null) {
        viewModelScope.launch {
            val count = repository.addItemsFromVoice(listId, spokenText, categoryId)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            if (count > 0) {
                val msg = if (count == 1) "1 artículo agregado por voz" else "$count artículos agregados por voz"
                _messages.tryEmit(msg)
            }
        }
    }

    fun toggleItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repository.toggleItemChecked(item)
            _autoBackupSummary.value = repository.inspectAutoBackup()
        }
    }

    fun updateItem(
        item: ShoppingItemEntity,
        name: String,
        quantity: String,
        categoryId: String?
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateItem(item, name, quantity, categoryId)
            _autoBackupSummary.value = repository.inspectAutoBackup()
        }
    }

    fun deleteItemToTrash(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repository.deleteItemToTrash(item)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            _messages.tryEmit("\"${item.name}\" movido a la papelera (30 días)")
        }
    }

    fun uncheckAllCompleted(listId: String) {
        viewModelScope.launch {
            val count = repository.uncheckCompletedItems(listId)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            if (count > 0) {
                val msg = if (count == 1) {
                    "1 artículo destildado en la lista"
                } else {
                    "$count artículos destildados en la lista"
                }
                _messages.tryEmit(msg)
            }
        }
    }

    fun restoreDeletedItems(ids: List<String>) {
        viewModelScope.launch {
            val count = repository.restoreDeletedItems(ids)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            if (count > 0) {
                val msg = if (count == 1) "1 artículo restaurado" else "$count artículos restaurados"
                _messages.tryEmit(msg)
            }
        }
    }

    fun permanentlyDeleteTrashItems(ids: List<String>) {
        viewModelScope.launch {
            repository.permanentlyDeleteTrashItems(ids)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            _messages.tryEmit("Artículos borrados definitivamente")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            _autoBackupSummary.value = repository.inspectAutoBackup()
            _messages.tryEmit("Papelera vaciada definitivamente")
        }
    }

    fun createCategory(name: String, colorKey: String, iconKey: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createCategory(name, colorKey, iconKey)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            _messages.tryEmit("Categoría creada")
        }
    }

    fun updateCategory(category: CategoryEntity, name: String, colorKey: String, iconKey: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateCategory(category, name, colorKey, iconKey)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            _messages.tryEmit("Categoría actualizada")
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            _messages.tryEmit("Categoría eliminada")
        }
    }

    fun refreshBackupSummary() {
        viewModelScope.launch {
            repository.purgeExpiredTrash()
            _autoBackupSummary.value = repository.inspectAutoBackup()
        }
    }

    fun exportManualBackup(uri: Uri) {
        viewModelScope.launch {
            repository.exportManualBackup(uri).fold(
                onSuccess = { summary ->
                    _messages.tryEmit("Copia guardada (${summary.listCount} listas, ${summary.itemCount} artículos)")
                },
                onFailure = { err ->
                    _messages.tryEmit("Error al guardar copia: ${err.localizedMessage ?: "desconocido"}")
                }
            )
        }
    }

    fun restoreFromAutoBackup() {
        viewModelScope.launch {
            repository.restoreFromAutoBackup().fold(
                onSuccess = { summary ->
                    _autoBackupSummary.value = repository.inspectAutoBackup()
                    _messages.tryEmit("Respaldo local restaurado (${summary.listCount} listas)")
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "No se pudo restaurar el respaldo local")
                }
            )
        }
    }

    fun inspectExternalBackup(uri: Uri) {
        viewModelScope.launch {
            repository.inspectExternalBackup(uri).fold(
                onSuccess = { pair ->
                    _pendingExternalRestore.value = pair
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Archivo de respaldo no válido")
                }
            )
        }
    }

    fun confirmExternalRestore() {
        val pending = _pendingExternalRestore.value ?: return
        _pendingExternalRestore.value = null
        viewModelScope.launch {
            val summary = repository.restoreFromPayload(pending.first)
            _autoBackupSummary.value = repository.inspectAutoBackup()
            _messages.tryEmit("Copia restaurada (${summary.listCount} listas, ${summary.itemCount} artículos)")
        }
    }

    fun dismissExternalRestore() {
        _pendingExternalRestore.value = null
    }

    fun notifyMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun onManualUpdateIconClick() {
        if (_isCheckingUpdates.value) return
        checkForUpdates(manual = true)
    }

    fun dismissUpdateAvailableDialog() {
        if (_updateDownloadState.value is UpdateDownloadState.Downloading) return
        _showUpdateAvailableDialog.value = false
        if (_updateDownloadState.value is UpdateDownloadState.Error) {
            _updateDownloadState.value = UpdateDownloadState.Idle
        }
    }

    fun startUpdateDownload() {
        val update = _availableUpdate.value ?: return
        if (_updateDownloadState.value is UpdateDownloadState.Downloading) return

        downloadJob?.cancel()
        val expectedTotal = update.apkSizeBytes ?: -1L
        _updateDownloadState.value = UpdateDownloadState.Downloading(0L, expectedTotal)

        downloadJob = viewModelScope.launch {
            val result = apkDownloader.downloadApk(update.downloadUrl) { downloaded, total ->
                val resolvedTotal = if (total > 0L) total else expectedTotal
                _updateDownloadState.value = UpdateDownloadState.Downloading(downloaded, resolvedTotal)
            }
            result.fold(
                onSuccess = { apkFile ->
                    _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(apkFile)
                    _installApkEvents.tryEmit(apkFile)
                },
                onFailure = { err ->
                    if (err is CancellationException) {
                        _updateDownloadState.value = UpdateDownloadState.Idle
                    } else {
                        _updateDownloadState.value = UpdateDownloadState.Error(
                            err.localizedMessage ?: "No se pudo descargar el paquete."
                        )
                    }
                }
            )
        }
    }

    fun cancelUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _updateDownloadState.value = UpdateDownloadState.Idle
    }

    private fun checkForUpdates(manual: Boolean) {
        viewModelScope.launch {
            _isCheckingUpdates.value = true
            updateChecker.checkLatestRelease().fold(
                onSuccess = { result ->
                    val previousTag = _availableUpdate.value?.tagName
                    _availableUpdate.value = result.availableUpdate
                    if (result.availableUpdate != null) {
                        val ready = _updateDownloadState.value as? UpdateDownloadState.ReadyToInstall
                        if (ready != null && (previousTag != result.availableUpdate.tagName || !ready.apkFile.exists())) {
                            _updateDownloadState.value = UpdateDownloadState.Idle
                        }
                        _showUpdateAvailableDialog.value = true
                    } else if (manual) {
                        _updateDownloadState.value = UpdateDownloadState.Idle
                        _messages.tryEmit(
                            "Tienes la última versión (instalada: v${BuildConfig.VERSION_NAME} · GitHub: v${result.remoteVersionName})"
                        )
                    }
                },
                onFailure = { err ->
                    if (manual) {
                        _messages.tryEmit(
                            err.localizedMessage ?: "No se pudo verificar actualizaciones en GitHub"
                        )
                    }
                }
            )
            _isCheckingUpdates.value = false
        }
    }
}

class CanastaViewModelFactory(
    private val repository: CanastaRepository,
    private val preferences: UserPreferencesRepository,
    private val apkDownloader: ApkUpdateDownloader
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CanastaViewModel::class.java)) {
            return CanastaViewModel(repository, preferences, apkDownloader) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
