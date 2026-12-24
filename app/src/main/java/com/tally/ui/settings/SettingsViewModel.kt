package com.tally.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.backup.BackupFile
import com.tally.data.backup.BackupManager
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
    val message: String? = null,
    val busy: Boolean = false,
)

class SettingsViewModel(private val backup: BackupManager) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private val fileStampFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US)
    private val displayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA)

    init {
        refresh()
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
                    BackupItem(
                        file = file,
                        label = label,
                        sizeText = "${file.length() / 1024} KB",
                    )
                }
            }
            _state.update { it.copy(backups = items) }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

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
}
