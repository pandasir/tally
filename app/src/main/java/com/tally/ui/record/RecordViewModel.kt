package com.tally.ui.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.TxnKind
import com.tally.data.repo.LedgerRepository
import com.tally.data.repo.LedgerSnapshot
import com.tally.domain.evaluateExpression
import com.tally.domain.plainMinor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

data class RecordUiState(
    val editingTxnId: Long? = null,
    val loadedEdit: Boolean = false,
    val kind: TxnKind = TxnKind.EXPENSE,
    val expression: String = "",
    val amountMinor: Long = 0L,
    val fromId: Long? = null,
    val toId: Long? = null,
    val occurredAt: Long = System.currentTimeMillis(),
    val payee: String = "",
    val note: String = "",
    val source: String? = null,
    val externalId: String? = null,
    val adjustTargetAccountName: String? = null,
    val adjustDeltaMinor: Long = 0L,
    val accounts: List<AccountEntity> = emptyList(),
    val saving: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val error: String? = null,
) {
    val isEditMode: Boolean get() = editingTxnId != null
    val isAdjustReadOnly: Boolean get() = isEditMode && kind == TxnKind.ADJUST

    private fun fundSelectable(account: AccountEntity): Boolean =
        account.type.isFundAccount &&
            (!account.archived || (isEditMode && (account.id == fromId || account.id == toId)))

    private fun categorySelectable(account: AccountEntity, expected: AccountType): Boolean =
        account.type == expected &&
            (!account.archived || (isEditMode && (account.id == fromId || account.id == toId)))

    val fromOptions: List<AccountEntity>
        get() = when (kind) {
            TxnKind.EXPENSE, TxnKind.TRANSFER -> accounts.filter(::fundSelectable)
            TxnKind.INCOME -> accounts.filter { categorySelectable(it, AccountType.INCOME) }
            else -> emptyList()
        }

    val toOptions: List<AccountEntity>
        get() = when (kind) {
            TxnKind.EXPENSE -> accounts.filter { categorySelectable(it, AccountType.EXPENSE) }
            TxnKind.INCOME, TxnKind.TRANSFER -> accounts.filter(::fundSelectable)
            else -> emptyList()
        }

    val canSave: Boolean
        get() = !saving && !deleted && !isAdjustReadOnly &&
            amountMinor > 0 && fromId != null && toId != null && fromId != toId
}

internal fun normalizeMetadata(raw: String): String? = raw.trim().takeIf { it.isNotEmpty() }

internal fun resolveTransferDefaultsForTarget(
    targetAccountId: Long,
    snapshot: LedgerSnapshot,
): Pair<Long?, Long> {
    val activeFunds = snapshot.accounts.filter { it.type.isFundAccount && !it.archived }
    val lastFrom = snapshot.transactions
        .asSequence()
        .filter { it.deletedAt == null && it.kind == TxnKind.TRANSFER }
        .mapNotNull { txn ->
            val postings = snapshot.postingsOf(txn.id)
            val inflow = postings.firstOrNull { it.amountMinor > 0 }
            val outflow = postings.firstOrNull { it.amountMinor < 0 }
            if (inflow?.accountId == targetAccountId && outflow != null) {
                val fromAcc = snapshot.account(outflow.accountId)
                if (fromAcc != null && fromAcc.type.isFundAccount && !fromAcc.archived && fromAcc.id != targetAccountId) {
                    fromAcc.id
                } else {
                    null
                }
            } else {
                null
            }
        }
        .firstOrNull()
    val fallbackFrom = activeFunds.firstOrNull { it.id != targetAccountId && it.type.isAsset }?.id
        ?: activeFunds.firstOrNull { it.id != targetAccountId }?.id
    return (lastFrom ?: fallbackFrom) to targetAccountId
}

internal fun resolveDefaultsFor(kind: TxnKind, snapshot: LedgerSnapshot): Pair<Long?, Long?> {
    val last = snapshot.transactions.firstOrNull { it.deletedAt == null && it.kind == kind }
    if (last != null) {
        val postings = snapshot.postingsOf(last.id)
        val inflow = postings.firstOrNull { it.amountMinor > 0 } ?: postings.firstOrNull()
        val outflow = postings.firstOrNull { it.amountMinor < 0 } ?: postings.lastOrNull()
        if (inflow != null && outflow != null && inflow.id != outflow.id) {
            val inflowAccount = snapshot.account(inflow.accountId)
            val outflowAccount = snapshot.account(outflow.accountId)
            if (inflowAccount != null && outflowAccount != null &&
                !inflowAccount.archived && !outflowAccount.archived &&
                matchesKind(kind, inflowAccount, outflowAccount)
            ) {
                return outflow.accountId to inflow.accountId
            }
        }
    }
    val funds = snapshot.accounts.filter { it.type.isFundAccount && !it.archived }
    return when (kind) {
        TxnKind.EXPENSE -> funds.firstOrNull()?.id to
            snapshot.accounts.firstOrNull { it.type == AccountType.EXPENSE && !it.archived }?.id
        TxnKind.INCOME -> snapshot.accounts.firstOrNull { it.type == AccountType.INCOME && !it.archived }?.id to
            funds.firstOrNull()?.id
        else -> funds.getOrNull(0)?.id to (funds.getOrNull(1) ?: funds.getOrNull(0))?.id
    }
}

private fun matchesKind(kind: TxnKind, inflow: AccountEntity, outflow: AccountEntity): Boolean =
    when (kind) {
        TxnKind.EXPENSE -> outflow.type.isFundAccount && inflow.type == AccountType.EXPENSE
        TxnKind.INCOME -> outflow.type == AccountType.INCOME && inflow.type.isFundAccount
        TxnKind.TRANSFER -> outflow.type.isFundAccount && inflow.type.isFundAccount
        else -> true
    }

class RecordViewModel(private val repository: LedgerRepository) : ViewModel() {

    private val _state = MutableStateFlow(RecordUiState())
    val state: StateFlow<RecordUiState> = _state.asStateFlow()

    private var latestSnapshot: LedgerSnapshot = LedgerSnapshot()
    private var seeded = false
    private var editingRequested = false
    private var pendingTransferTargetId: Long? = null

    init {
        viewModelScope.launch {
            repository.snapshot.collect { snapshot ->
                latestSnapshot = snapshot
                if (snapshot.accounts.isEmpty()) return@collect
                _state.update { current ->
                    val targetId = pendingTransferTargetId
                    if (!seeded && !editingRequested && targetId != null) {
                        seeded = true
                        pendingTransferTargetId = null
                        val (from, to) = resolveTransferDefaultsForTarget(targetId, snapshot)
                        current.copy(
                            kind = TxnKind.TRANSFER,
                            accounts = snapshot.accounts,
                            fromId = from,
                            toId = to,
                        )
                    } else if (!seeded && !editingRequested) {
                        seeded = true
                        val (from, to) = resolveDefaultsFor(current.kind, snapshot)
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

    fun setTransferTarget(toAccountId: Long) {
        if (toAccountId <= 0L || editingRequested) return
        if (latestSnapshot.accounts.isEmpty()) {
            pendingTransferTargetId = toAccountId
            _state.update { it.copy(kind = TxnKind.TRANSFER, toId = toAccountId, error = null) }
        } else {
            seeded = true
            pendingTransferTargetId = null
            val (from, to) = resolveTransferDefaultsForTarget(toAccountId, latestSnapshot)
            _state.update {
                it.copy(kind = TxnKind.TRANSFER, fromId = from, toId = to, error = null)
            }
        }
    }

    fun loadForEdit(txnId: Long) {
        if (txnId <= 0L) return
        if (editingRequested && _state.value.editingTxnId == txnId) return
        editingRequested = true
        seeded = true
        _state.update { it.copy(editingTxnId = txnId, loadedEdit = false, error = null) }
        viewModelScope.launch {
            val detail = repository.loadTransactionDetail(txnId)
            if (detail == null) {
                _state.update { it.copy(loadedEdit = true, error = "记录不存在或已删除") }
                return@launch
            }
            val txn = detail.transaction
            val postings = detail.postings
            val inflow = postings.firstOrNull { it.amountMinor > 0 }
            val outflow = postings.firstOrNull { it.amountMinor < 0 }
            val amountMinor = (inflow?.amountMinor ?: outflow?.amountMinor ?: 0L).absoluteValue
            val accountsNow = latestSnapshot.accounts.ifEmpty { _state.value.accounts }

            if (txn.kind == TxnKind.ADJUST) {
                val targetPosting = postings.firstOrNull { p ->
                    val t = accountsNow.firstOrNull { it.id == p.accountId }?.type
                    t != null && (t.isAsset || t.isLiability)
                } ?: postings.firstOrNull()
                val targetName = targetPosting?.let { p ->
                    accountsNow.firstOrNull { it.id == p.accountId }?.name
                }
                _state.update { current ->
                    current.copy(
                        loadedEdit = true,
                        kind = TxnKind.ADJUST,
                        expression = plainMinor(amountMinor),
                        amountMinor = amountMinor,
                        occurredAt = txn.occurredAt,
                        payee = txn.payee.orEmpty(),
                        note = txn.note.orEmpty(),
                        source = txn.source,
                        externalId = txn.externalId,
                        adjustTargetAccountName = targetName ?: "账户",
                        adjustDeltaMinor = targetPosting?.amountMinor ?: 0L,
                        error = null,
                    )
                }
            } else {
                _state.update { current ->
                    current.copy(
                        loadedEdit = true,
                        kind = txn.kind,
                        expression = plainMinor(amountMinor),
                        amountMinor = amountMinor,
                        fromId = outflow?.accountId,
                        toId = inflow?.accountId,
                        occurredAt = txn.occurredAt,
                        payee = txn.payee.orEmpty(),
                        note = txn.note.orEmpty(),
                        source = txn.source,
                        externalId = txn.externalId,
                        error = null,
                    )
                }
            }
        }
    }

    fun setKind(kind: TxnKind) {
        if (editingRequested || _state.value.isAdjustReadOnly) {
            if (!_state.value.isAdjustReadOnly && kind != TxnKind.ADJUST) {
                _state.update { current ->
                    if (current.kind == kind) current
                    else {
                        val (from, to) = if (latestSnapshot.accounts.isEmpty()) {
                            null to null
                        } else {
                            resolveDefaultsFor(kind, latestSnapshot)
                        }
                        current.copy(kind = kind, fromId = from, toId = to, error = null)
                    }
                }
            }
            return
        }
        _state.update { current ->
            if (latestSnapshot.accounts.isEmpty()) {
                current.copy(kind = kind, error = null)
            } else {
                val (from, to) = resolveDefaultsFor(kind, latestSnapshot)
                current.copy(kind = kind, fromId = from, toId = to, error = null)
            }
        }
    }

    fun setFrom(id: Long) = _state.update { it.copy(fromId = id, error = null) }
    fun setTo(id: Long) = _state.update { it.copy(toId = id, error = null) }
    fun setDate(millis: Long) = _state.update { it.copy(occurredAt = millis) }
    fun setPayee(text: String) = _state.update { it.copy(payee = text) }
    fun setNote(text: String) = _state.update { it.copy(note = text) }

    fun setMetadata(payee: String, note: String) {
        _state.update { it.copy(payee = payee, note = note) }
    }

    fun press(key: Char) {
        _state.update { current ->
            val expr = current.expression
            val next = when (key) {
                '.' -> when {
                    currentSegment(expr).contains('.') -> expr
                    expr.isEmpty() || expr.last() == '+' || expr.last() == '-' -> "${expr}0."
                    else -> "$expr."
                }
                '+', '-' -> when {
                    expr.isEmpty() -> expr
                    expr.last() == '+' || expr.last() == '-' -> expr.dropLast(1) + key
                    else -> "$expr$key"
                }
                else -> if (expr.length >= 20) expr else "$expr$key"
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
        if (current.saving || current.saved || current.deleted || current.isAdjustReadOnly) return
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
        val payee = normalizeMetadata(current.payee)
        val note = normalizeMetadata(current.note)
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val editId = current.editingTxnId
                if (editId != null) {
                    repository.updateTransaction(
                        txnId = editId,
                        kind = current.kind,
                        amountMinor = amount,
                        fromAccountId = from,
                        toAccountId = to,
                        occurredAt = current.occurredAt,
                        payee = payee,
                        note = note,
                    )
                } else {
                    repository.record(
                        kind = current.kind,
                        amountMinor = amount,
                        fromAccountId = from,
                        toAccountId = to,
                        occurredAt = current.occurredAt,
                        note = note,
                        payee = payee,
                    )
                }
            }.onSuccess {
                _state.update { it.copy(saving = false, saved = true) }
            }.onFailure { error ->
                _state.update { it.copy(saving = false, error = error.message ?: "保存失败") }
            }
        }
    }

    fun delete() {
        val current = _state.value
        val editId = current.editingTxnId ?: return
        if (current.saving || current.saved || current.deleted) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching {
                repository.softDelete(editId)
            }.onSuccess {
                _state.update { it.copy(saving = false, deleted = true) }
            }.onFailure { error ->
                _state.update { it.copy(saving = false, error = error.message ?: "删除失败") }
            }
        }
    }

    private fun currentSegment(expr: String): String =
        expr.takeLastWhile { it != '+' && it != '-' }
}
