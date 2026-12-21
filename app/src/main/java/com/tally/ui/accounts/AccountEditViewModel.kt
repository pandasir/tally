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
    /** 编辑框里的金额，单位元：资产为余额，信用卡为欠款 */
    val balanceText: String = "0.00",
    val creditLimitText: String = "",
    val billDayText: String = "",
    val dueDayText: String = "",
    val hasRecords: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val error: String? = null,
) {
    val isCredit: Boolean get() = type == AccountType.CREDIT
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
                balanceText = plainMinor(shown),
                creditLimitText = account.creditLimit?.let { plainMinor(it) }.orEmpty(),
                billDayText = account.billDay?.toString().orEmpty(),
                dueDayText = account.dueDay?.toString().orEmpty(),
                hasRecords = count > 0,
            )
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value, error = null) }
    fun setType(value: AccountType) = _state.update { it.copy(type = value, error = null) }
    fun setBalance(value: String) = _state.update { it.copy(balanceText = value, error = null) }
    fun setCreditLimit(value: String) = _state.update { it.copy(creditLimitText = value, error = null) }
    fun setBillDay(value: String) = _state.update { it.copy(billDayText = value, error = null) }
    fun setDueDay(value: String) = _state.update { it.copy(dueDayText = value, error = null) }

    fun save() {
        val s = _state.value
        val name = s.name.trim()
        if (name.isEmpty()) return fail("请输入名称")

        val balance = parseDecimalToMinor(s.balanceText) ?: return fail("请输入正确的金额")
        if (balance < 0) return fail("金额不能为负数")

        val limit: Long?
        val billDay: Int?
        val dueDay: Int?
        if (s.type == AccountType.CREDIT) {
            limit = if (s.creditLimitText.isBlank()) {
                null
            } else {
                parseDecimalToMinor(s.creditLimitText) ?: return fail("额度格式不对")
            }
            billDay = if (s.billDayText.isBlank()) null else (parseDay(s.billDayText) ?: return fail("账单日填 1-31"))
            dueDay = if (s.dueDayText.isBlank()) null else (parseDay(s.dueDayText) ?: return fail("还款日填 1-31"))
        } else {
            limit = null
            billDay = null
            dueDay = null
        }

        viewModelScope.launch {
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
                if (balance > 0) repository.adjustBalance(id, balance, note = "期初余额")
            } else {
                val existing = repository.findAccount(s.accountId)
                if (existing == null) {
                    fail("账户不存在")
                    return@launch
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
            _state.update { it.copy(saved = true) }
        }
    }

    fun delete() {
        val s = _state.value
        if (s.isNew) return
        viewModelScope.launch {
            repository.deleteAccount(s.accountId)
            _state.update { it.copy(deleted = true) }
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
