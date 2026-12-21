package com.tally.ui.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.TxnKind
import com.tally.data.repo.LedgerRepository
import com.tally.data.repo.LedgerSnapshot
import com.tally.domain.evaluateExpression
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecordUiState(
    val kind: TxnKind = TxnKind.EXPENSE,
    val expression: String = "",
    val amountMinor: Long = 0L,
    val fromId: Long? = null,
    val toId: Long? = null,
    val occurredAt: Long = System.currentTimeMillis(),
    val note: String = "",
    val accounts: List<AccountEntity> = emptyList(),
    val saved: Boolean = false,
    val error: String? = null,
) {
    val fromOptions: List<AccountEntity>
        get() = when (kind) {
            TxnKind.EXPENSE, TxnKind.TRANSFER -> accounts.filter { it.type.isAsset && !it.archived }
            TxnKind.INCOME -> accounts.filter { it.type == AccountType.INCOME }
            else -> emptyList()
        }

    val toOptions: List<AccountEntity>
        get() = when (kind) {
            TxnKind.EXPENSE -> accounts.filter { it.type == AccountType.EXPENSE }
            TxnKind.INCOME, TxnKind.TRANSFER -> accounts.filter { it.type.isAsset && !it.archived }
            else -> emptyList()
        }

    val canSave: Boolean
        get() = amountMinor > 0 && fromId != null && toId != null && fromId != toId
}

class RecordViewModel(private val repository: LedgerRepository) : ViewModel() {

    private val _state = MutableStateFlow(RecordUiState())
    val state: StateFlow<RecordUiState> = _state.asStateFlow()

    private var seeded = false

    init {
        viewModelScope.launch {
            repository.snapshot.collect { snapshot ->
                if (snapshot.accounts.isEmpty()) return@collect
                _state.update { current ->
                    if (!seeded) {
                        seeded = true
                        val (from, to) = defaultsFor(current.kind, snapshot)
                        current.copy(
                            accounts = snapshot.accounts,
                            fromId = current.fromId ?: from,
                            toId = current.toId ?: to,
                        )
                    } else {
                        current.copy(accounts = snapshot.accounts)
                    }
                }
            }
        }
    }

    /** 用最近一笔同类交易作为默认账户 / 分类，等于「记住上次」。 */
    private fun defaultsFor(kind: TxnKind, snapshot: LedgerSnapshot): Pair<Long?, Long?> {
        val last = snapshot.transactions.firstOrNull { it.kind == kind }
        if (last != null) {
            val postings = snapshot.postingsOf(last.id)
            val inflow = postings.firstOrNull { it.amountMinor > 0 } ?: postings.firstOrNull()
            val outflow = postings.firstOrNull { it.amountMinor < 0 } ?: postings.lastOrNull()
            if (inflow != null && outflow != null && inflow.id != outflow.id) {
                val inflowAccount = snapshot.account(inflow.accountId)
                val outflowAccount = snapshot.account(outflow.accountId)
                if (inflowAccount != null && outflowAccount != null &&
                    matchesKind(kind, inflowAccount, outflowAccount)
                ) {
                    return outflow.accountId to inflow.accountId
                }
            }
        }
        val assets = snapshot.accounts.filter { it.type.isAsset && !it.archived }
        return when (kind) {
            TxnKind.EXPENSE -> assets.firstOrNull()?.id to
                snapshot.accounts.firstOrNull { it.type == AccountType.EXPENSE }?.id
            TxnKind.INCOME -> snapshot.accounts.firstOrNull { it.type == AccountType.INCOME }?.id to
                assets.firstOrNull()?.id
            else -> assets.getOrNull(0)?.id to (assets.getOrNull(1) ?: assets.getOrNull(0))?.id
        }
    }

    private fun matchesKind(kind: TxnKind, inflow: AccountEntity, outflow: AccountEntity): Boolean =
        when (kind) {
            TxnKind.EXPENSE -> outflow.type.isAsset && inflow.type == AccountType.EXPENSE
            TxnKind.INCOME -> outflow.type == AccountType.INCOME && inflow.type.isAsset
            TxnKind.TRANSFER -> outflow.type.isAsset && inflow.type.isAsset
            else -> true
        }

    fun setKind(kind: TxnKind) {
        _state.update { it.copy(kind = kind, error = null) }
        viewModelScope.launch {
            val snapshot = repository.loadAll()
            if (snapshot.accounts.isEmpty()) return@launch
            val (from, to) = defaultsFor(kind, snapshot)
            _state.update { it.copy(fromId = from, toId = to) }
        }
    }

    fun setFrom(id: Long) = _state.update { it.copy(fromId = id, error = null) }
    fun setTo(id: Long) = _state.update { it.copy(toId = id, error = null) }
    fun setDate(millis: Long) = _state.update { it.copy(occurredAt = millis) }
    fun setNote(text: String) = _state.update { it.copy(note = text) }

    fun press(key: Char) {
        _state.update { current ->
            val expr = current.expression
            val next = when (key) {
                '.' -> when {
                    currentSegment(expr).contains('.') -> expr
                    expr.isEmpty() -> "0."
                    else -> "$expr."
                }
                '+', '-' -> when {
                    expr.isEmpty() -> expr
                    expr.last() == '+' || expr.last() == '-' -> expr.dropLast(1) + key
                    else -> "$expr$key"
                }
                else -> if (expr.length >= 12) expr else "$expr$key"
            }
            current.copy(
                expression = next,
                amountMinor = evaluateExpression(next) ?: 0L,
                error = null,
            )
        }
    }

    fun backspace() {
        _state.update { current ->
            val next = current.expression.dropLast(1)
            current.copy(expression = next, amountMinor = evaluateExpression(next) ?: 0L)
        }
    }

    fun clear() = _state.update { it.copy(expression = "", amountMinor = 0L) }

    fun save() {
        val current = _state.value
        val from = current.fromId
        val to = current.toId
        val amount = evaluateExpression(current.expression) ?: 0L
        when {
            amount <= 0 -> {
                _state.update { it.copy(error = "请输入金额") }
                return
            }
            from == null || to == null -> {
                _state.update { it.copy(error = "请选择账户") }
                return
            }
            from == to -> {
                _state.update { it.copy(error = "转出和转入不能相同") }
                return
            }
        }
        viewModelScope.launch {
            runCatching {
                repository.record(
                    kind = current.kind,
                    amountMinor = amount,
                    fromAccountId = from,
                    toAccountId = to,
                    occurredAt = current.occurredAt,
                    note = current.note,
                )
            }.onSuccess {
                _state.update { it.copy(saved = true) }
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "保存失败") }
            }
        }
    }

    private fun currentSegment(expr: String): String =
        expr.takeLastWhile { it != '+' && it != '-' }
}
