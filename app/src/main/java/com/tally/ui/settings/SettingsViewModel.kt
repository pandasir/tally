package com.tally.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.backup.BackupFile
import com.tally.data.backup.BackupManager
import com.tally.data.db.ImportBatchEntity
import com.tally.data.repo.LedgerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class BackupItem(
    val file: File,
    val label: String,
    val sizeText: String,
)

data class SettingsUiState(
    val backups: List<BackupItem> = emptyList(),
    val importBatches: List<ImportBatchEntity> = emptyList(),
    val deletedCount: Int = 0,
    val mappingCount: Int = 0,
    val message: String? = null,
    val busy: Boolean = false,
)

class SettingsViewModel(
    private val backup: BackupManager,
    private val repository: LedgerRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private val fileStampFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US)
    private val displayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA)

    init {
        refresh()
        viewModelScope.launch {
            repository.importBatches.collect { batches ->
                _state.update { it.copy(importBatches = batches) }
            }
        }
        viewModelScope.launch {
            repository.deletedSnapshot.collect { snap ->
                _state.update { it.copy(deletedCount = snap.transactions.size) }
            }
        }
        viewModelScope.launch {
            repository.accountImportMappings.collect { mappings ->
                _state.update { it.copy(mappingCount = mappings.size) }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                backup.listBackups().map { file ->
                    val stamp = file.name
                        .removePrefix("tally-")
                        .removeSuffix(".json")
                    val label = runCatching {
                        LocalDateTime.parse(stamp, fileStampFormat).format(displayFormat)
                    }.getOrDefault(stamp)
                    val kb = maxOf(1L, (file.length() + 512L) / 1024L)
                    BackupItem(
                        file = file,
                        label = label,
                        sizeText = "$kb KB",
                    )
                }
            }
            _state.update { it.copy(backups = items) }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun undoImportBatch(batchId: Long) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val result = runCatching {
                withContext(Dispatchers.IO) { repository.undoImportBatch(batchId) }
            }
            _state.update {
                it.copy(
                    busy = false,
                    message = result.fold(
                        onSuccess = { count -> "已撤销本次导入（删除 $count 笔交易）" },
                        onFailure = { err -> "撤销失败：${err.message}" },
                    ),
                )
            }
        }
    }

    suspend fun exportNow(): File = withContext(Dispatchers.IO) {
        _state.update { it.copy(busy = true) }
        val file = backup.exportToLocalFile()
        _state.update { it.copy(busy = false, message = "已备份到应用目录") }
        refresh()
        file
    }

    suspend fun importFrom(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        _state.update { it.copy(busy = true) }
        val result = runCatching { backup.importFrom(uri) }
        _state.update {
            it.copy(
                busy = false,
                message = result.fold(
                    onSuccess = { file: BackupFile -> "已恢复 ${file.transactions.size} 笔记录" },
                    onFailure = { error -> "恢复失败：${error.message}" },
                ),
            )
        }
        refresh()
        result.isSuccess
    }

    suspend fun importFromFile(file: File): Boolean = withContext(Dispatchers.IO) {
        _state.update { it.copy(busy = true) }
        val result = runCatching { backup.importFromFile(file) }
        _state.update {
            it.copy(
                busy = false,
                message = result.fold(
                    onSuccess = { backupFile: BackupFile -> "已恢复 ${backupFile.transactions.size} 笔记录" },
                    onFailure = { error -> "恢复失败：${error.message}" },
                ),
            )
        }
        refresh()
        result.isSuccess
    }
}
