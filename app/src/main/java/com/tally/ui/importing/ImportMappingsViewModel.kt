package com.tally.ui.importing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountImportMappingEntity
import com.tally.data.repo.LedgerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ImportMappingItem(
    val mapping: AccountImportMappingEntity,
    val accountName: String,
    val accountArchived: Boolean,
)

data class ImportMappingsUiState(
    val items: List<ImportMappingItem> = emptyList(),
    val activeFundAccounts: List<AccountEntity> = emptyList(),
    val busy: Boolean = false,
)

class ImportMappingsViewModel(private val repository: LedgerRepository) : ViewModel() {

    private val busy = MutableStateFlow(false)

    val state: StateFlow<ImportMappingsUiState> = combine(
        repository.accountImportMappings,
        repository.snapshot,
        busy,
    ) { mappings, snapshot, isBusy ->
        val accountById = snapshot.accounts.associateBy { it.id }
        val items = mappings.map { mapping ->
            val account = accountById[mapping.accountId]
            ImportMappingItem(
                mapping = mapping,
                accountName = account?.name ?: "未知账户",
                accountArchived = account?.archived == true,
            )
        }
        ImportMappingsUiState(
            items = items,
            activeFundAccounts = snapshot.accounts.filter { it.type.isFundAccount && !it.archived },
            busy = isBusy,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ImportMappingsUiState(),
    )

    fun rebind(source: String, rawMethodName: String, accountId: Long) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                repository.rebindAccountImportMapping(source, rawMethodName, accountId)
            } finally {
                busy.value = false
            }
        }
    }

    fun delete(source: String, rawMethodName: String) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                repository.deleteAccountImportMapping(source, rawMethodName)
            } finally {
                busy.value = false
            }
        }
    }
}
