package com.tally.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.repo.LedgerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoriesUiState(
    val direction: AccountType = AccountType.EXPENSE,
    val active: List<AccountEntity> = emptyList(),
    val archived: List<AccountEntity> = emptyList(),
    val busy: Boolean = false,
    val error: String? = null,
)

class CategoriesViewModel(private val repository: LedgerRepository) : ViewModel() {

    private val direction = MutableStateFlow(AccountType.EXPENSE)
    private val busy = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)

    val state: StateFlow<CategoriesUiState> = combine(
        repository.snapshot,
        direction,
        busy,
        error,
    ) { snapshot, dir, isBusy, err ->
        val allOfDir = snapshot.accounts.filter { it.type == dir }
        CategoriesUiState(
            direction = dir,
            active = allOfDir.filter { !it.archived },
            archived = allOfDir.filter { it.archived },
            busy = isBusy,
            error = err,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoriesUiState(),
    )

    fun setDirection(type: AccountType) {
        if (!type.isCategory) return
        direction.value = type
        error.value = null
    }

    fun clearError() {
        error.value = null
    }

    fun addCategory(name: String) {
        if (busy.value) return
        val dir = direction.value
        viewModelScope.launch {
            busy.value = true
            error.value = null
            runCatching {
                repository.createCategory(name, dir)
            }.onFailure { err ->
                error.value = err.message ?: "新增失败"
            }
            busy.value = false
        }
    }

    fun renameCategory(account: AccountEntity, newName: String) {
        if (busy.value) return
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            error.value = "请输入分类名称"
            return
        }
        val dup = state.value.active.any {
            it.id != account.id && it.name.equals(trimmed, ignoreCase = true)
        }
        if (dup) {
            error.value = "已存在同名分类"
            return
        }
        viewModelScope.launch {
            busy.value = true
            error.value = null
            runCatching {
                repository.updateAccount(account.copy(name = trimmed))
            }.onFailure { err ->
                error.value = err.message ?: "重命名失败"
            }
            busy.value = false
        }
    }

    fun move(categoryId: Long, delta: Int) {
        if (busy.value) return
        val current = state.value.active.map { it.id }.toMutableList()
        val idx = current.indexOf(categoryId)
        val target = idx + delta
        if (idx < 0 || target !in current.indices) return
        val item = current.removeAt(idx)
        current.add(target, item)
        viewModelScope.launch {
            busy.value = true
            error.value = null
            runCatching {
                repository.saveCategoryOrder(current)
            }.onFailure { err ->
                error.value = err.message ?: "排序保存失败"
            }
            busy.value = false
        }
    }

    fun archive(categoryId: Long) {
        if (busy.value) return
        if (state.value.active.size <= 1) {
            error.value = "至少保留一个启用中的分类"
            return
        }
        viewModelScope.launch {
            busy.value = true
            error.value = null
            runCatching {
                repository.archiveAccount(categoryId, true)
            }.onFailure { err ->
                error.value = err.message ?: "归档失败"
            }
            busy.value = false
        }
    }

    fun restore(categoryId: Long) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            error.value = null
            runCatching {
                repository.archiveAccount(categoryId, false)
            }.onFailure { err ->
                error.value = err.message ?: "恢复失败"
            }
            busy.value = false
        }
    }
}
