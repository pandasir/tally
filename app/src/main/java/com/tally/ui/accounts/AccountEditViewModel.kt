package com.tally.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.repo.LedgerRepository
import com.tally.domain.parseDecimalToMinor
import com.tally.domain.plainMinor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountEditUiState(
    val accountId: Long = 0L,
    val isNew: Boolean = true,
    val loaded: Boolean = false,
    val name: String = "",
    val type: AccountType = AccountType.BANK,
    val initialType: AccountType = AccountType.BANK,
    /** 编辑框里的金额，单位元：资产为余额，信用卡为欠款 */
    val balanceText: String = "0.00",
    val creditLimitText: String = "",
    val billDayText: String = "",
    val dueDayText: String = "",
    val hasRecords: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val error: String? = null,
) {
    val isCredit: Boolean get() = type == AccountType.CREDIT

    val allowedTypes: List<AccountType>
        get() = when {
            isNew -> listOf(
                AccountType.CASH,
                AccountType.BANK,
                AccountType.INVEST,
                AccountType.CREDIT,
                AccountType.RECEIVABLE,
            )
            initialType.isLiability -> listOf(AccountType.CREDIT)
            else -> listOf(
                AccountType.CASH,
                AccountType.BANK,
                AccountType.INVEST,
                AccountType.RECEIVABLE,
            )
        }
}

class AccountEditViewModel(private val repository: LedgerRepository) : ViewModel() {

    private val _state = MutableStateFlow(AccountEditUiState())
    val state: StateFlow<AccountEditUiState> = _state.asStateFlow()

    fun load(accountId: Long) {
        if (_state.value.loaded) return
        if (accountId <= 0L) {
            _state.value = AccountEditUiState(loaded = true, isNew = true)
            return
        }
        viewModelScope.launch {
            val result = repository.accountWithBalance(accountId)
            if (result == null) {
                _state.update { it.copy(loaded = true, error = "账户不存在") }
                return@launch
            }
            val (account, shown) = result
            val count = repository.transactionCountForAccount(accountId)
            _state.value = AccountEditUiState(
                accountId = accountId,
                isNew = false,
                loaded = true,
                name = account.name,
                type = account.type,
                initialType = account.type,
                balanceText = plainMinor(shown),
                creditLimitText = account.creditLimit?.let { plainMinor(it) }.orEmpty(),
                billDayText = account.billDay?.toString().orEmpty(),
                dueDayText = account.dueDay?.toString().orEmpty(),
                hasRecords = count > 0,
            )
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value, error = null) }
    fun setType(value: AccountType) = _state.update { current ->
        if (!current.isNew && value !in current.allowedTypes) current
        else current.copy(type = value, error = null)
    }
    fun setBalance(value: String) = _state.update { it.copy(balanceText = value, error = null) }
    fun setCreditLimit(value: String) = _state.update { it.copy(creditLimitText = value, error = null) }
    fun setBillDay(value: String) = _state.update { it.copy(billDayText = value, error = null) }
    fun setDueDay(value: String) = _state.update { it.copy(dueDayText = value, error = null) }

    fun save() {
        val s = _state.value
        if (s.saving || s.saved || s.deleted) return
        val name = s.name.trim()
        if (name.isEmpty()) return fail("请输入名称")

        val balance = parseDecimalToMinor(s.balanceText) ?: return fail("请输入正确的金额")

        val limit: Long?
        val billDay: Int?
        val dueDay: Int?
        if (s.type == AccountType.CREDIT) {
            limit = if (s.creditLimitText.isBlank()) {
                null
            } else {
                val parsed = parseDecimalToMinor(s.creditLimitText) ?: return fail("额度格式不对")
                if (parsed < 0) return fail("额度不能为负数")
                parsed
            }
            billDay = if (s.billDayText.isBlank()) null else (parseDay(s.billDayText) ?: return fail("账单日填 1-31"))
            dueDay = if (s.dueDayText.isBlank()) null else (parseDay(s.dueDayText) ?: return fail("还款日填 1-31"))
        } else {
            limit = null
            billDay = null
            dueDay = null
        }

        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching {
                if (s.isNew) {
                    val id = repository.createAccount(
                        AccountEntity(
                            name = name,
                            type = s.type,
                            creditLimit = limit,
                            billDay = billDay,
                            dueDay = dueDay,
                        ),
                    )
                    if (balance != 0L) repository.adjustBalance(id, balance, note = "期初余额")
                } else {
                    val existing = repository.findAccount(s.accountId)
                        ?: error("账户不存在")
                    require(existing.type.isLiability == s.type.isLiability) {
                        "不支持在资产与负债之间切换账户类型"
                    }
                    repository.updateAccount(
                        existing.copy(
                            name = name,
                            type = s.type,
                            creditLimit = limit,
                            billDay = billDay,
                            dueDay = dueDay,
                        ),
                    )
                    val shownNow = repository.accountWithBalance(s.accountId)?.second ?: 0L
                    if (shownNow != balance) {
                        repository.adjustBalance(s.accountId, balance, note = "余额调整")
                    }
                }
            }.onSuccess {
                _state.update { it.copy(saving = false, saved = true) }
            }.onFailure { error ->
                _state.update { it.copy(saving = false, error = error.message ?: "保存失败") }
            }
        }
    }

    fun delete() {
        val s = _state.value
        if (s.isNew || s.saving || s.deleted) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val removed = repository.deleteAccountIfUnused(s.accountId)
                if (!removed) {
                    repository.archiveAccount(s.accountId, true)
                }
            }.onSuccess {
                _state.update { it.copy(saving = false, deleted = true) }
            }.onFailure { error ->
                _state.update { it.copy(saving = false, error = error.message ?: "操作失败") }
            }
        }
    }

    private fun parseDay(text: String): Int? {
        val day = text.trim().toIntOrNull() ?: return null
        return if (day in 1..31) day else null
    }

    private fun fail(message: String) {
        _state.update { it.copy(error = message) }
    }
}
