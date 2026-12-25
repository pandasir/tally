package com.tally.ui.importing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountImportMappingEntity
import com.tally.data.db.AccountType
import com.tally.data.db.ImportBatchEntity
import com.tally.data.db.TxnKind
import com.tally.data.importing.BillFileExtractor
import com.tally.data.importing.BillMapper
import com.tally.data.importing.BillParserRegistry
import com.tally.data.importing.BillSource
import com.tally.data.importing.ExistingTxnFingerprint
import com.tally.data.importing.ExtractResult
import com.tally.data.importing.ImportPreviewItem
import com.tally.data.importing.ParsedBill
import com.tally.data.importing.PreviewStatus
import com.tally.data.repo.ImportedTxnInput
import com.tally.data.repo.LedgerRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PreviewFilter(val label: String) {
    ALL("全部"),
    READY("待导入"),
    REVIEW("需确认"),
    SKIPPED("已跳过"),
}

sealed class BillImportStep {
    data object PickFile : BillImportStep()

    data class PasswordPrompt(
        val fileName: String,
        val wrongPassword: Boolean = false,
    ) : BillImportStep()

    data class AccountMapping(
        val source: BillSource,
        val fileName: String,
        val unresolvedMethods: List<String>,
        val selections: Map<String, Long>,
    ) : BillImportStep() {
        val allMapped: Boolean
            get() = unresolvedMethods.all { selections[it] != null }
    }

    data class Preview(
        val source: BillSource,
        val fileName: String,
        val ignoredClosedCount: Int,
        val items: List<ImportPreviewItem>,
        val filter: PreviewFilter = PreviewFilter.ALL,
        val editingIndex: Int? = null,
    ) : BillImportStep() {
        val selectedCount: Int get() = items.count { it.isCommittable }
        val reviewCount: Int get() = items.count { it.status == PreviewStatus.NEEDS_REVIEW || it.status == PreviewStatus.SUSPECTED_DUPLICATE }
        val skippedCount: Int get() = items.count { !it.isCommittable } + ignoredClosedCount

        fun filteredItems(): List<ImportPreviewItem> = when (filter) {
            PreviewFilter.ALL -> items
            PreviewFilter.READY -> items.filter { it.isCommittable }
            PreviewFilter.REVIEW -> items.filter {
                it.status == PreviewStatus.NEEDS_REVIEW || it.status == PreviewStatus.SUSPECTED_DUPLICATE
            }
            PreviewFilter.SKIPPED -> items.filter { !it.isCommittable }
        }
    }

    data object Committing : BillImportStep()

    data class Result(
        val source: BillSource,
        val fileName: String,
        val importedCount: Int,
        val skippedCount: Int,
    ) : BillImportStep()
}

data class BillImportUiState(
    val step: BillImportStep = BillImportStep.PickFile,
    val busy: Boolean = false,
    val error: String? = null,
    val accounts: List<AccountEntity> = emptyList(),
) {
    val activeFundAccounts: List<AccountEntity>
        get() = accounts.filter { it.type.isFundAccount && !it.archived }

    fun categoriesFor(kind: TxnKind): List<AccountEntity> = when (kind) {
        TxnKind.EXPENSE -> accounts.filter { it.type == AccountType.EXPENSE && !it.archived }
        TxnKind.INCOME -> accounts.filter { it.type == AccountType.INCOME && !it.archived }
        else -> activeFundAccounts
    }

    fun accountName(id: Long?): String =
        if (id == null) "未选择" else accounts.firstOrNull { it.id == id }?.name ?: "未知账户"
}

interface BillImportGateway {
    suspend fun loadAccounts(): List<AccountEntity>
    suspend fun loadSavedMappings(source: String): Map<String, Long>
    suspend fun loadExistingExternalIds(source: String): Set<String>
    suspend fun loadExistingFingerprints(): List<ExistingTxnFingerprint>
    suspend fun createAccount(name: String, type: AccountType): Long
    suspend fun commitBillImport(
        source: String,
        fileName: String,
        skippedCount: Int,
        items: List<ImportedTxnInput>,
        newMappings: List<AccountImportMappingEntity>,
    ): ImportBatchEntity
}

class RepositoryBillImportGateway(
    private val repository: LedgerRepository,
) : BillImportGateway {
    override suspend fun loadAccounts(): List<AccountEntity> = repository.loadAll().accounts

    override suspend fun loadSavedMappings(source: String): Map<String, Long> =
        repository.loadAccountImportMappings(source).associate { it.rawMethodName to it.accountId }

    override suspend fun loadExistingExternalIds(source: String): Set<String> =
        repository.existingExternalIds(source)

    override suspend fun loadExistingFingerprints(): List<ExistingTxnFingerprint> {
        val snapshot = repository.loadAll()
        val liveTxns = snapshot.transactions.filter { it.deletedAt == null }.associateBy { it.id }
        val postingsByTxn = snapshot.postings.groupBy { it.txnId }
        return liveTxns.values.mapNotNull { txn ->
            val postings = postingsByTxn[txn.id].orEmpty()
            val amount = postings.firstOrNull { it.amountMinor > 0 }?.amountMinor ?: return@mapNotNull null
            ExistingTxnFingerprint(occurredAt = txn.occurredAt, amountMinor = amount)
        }
    }

    override suspend fun createAccount(name: String, type: AccountType): Long =
        repository.createAccount(AccountEntity(name = name.trim(), type = type))

    override suspend fun commitBillImport(
        source: String,
        fileName: String,
        skippedCount: Int,
        items: List<ImportedTxnInput>,
        newMappings: List<AccountImportMappingEntity>,
    ): ImportBatchEntity = repository.commitBillImport(
        source = source,
        fileName = fileName,
        skippedCount = skippedCount,
        items = items,
        newMappings = newMappings,
    )
}

class BillImportViewModel(
    private val gateway: BillImportGateway,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val externalScope: CoroutineScope? = null,
) : ViewModel() {

    private val workScope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _state = MutableStateFlow(BillImportUiState())
    val state: StateFlow<BillImportUiState> = _state.asStateFlow()

    private var pendingFileName: String? = null
    private var pendingBytes: ByteArray? = null
    private var parsedBill: ParsedBill? = null
    private var savedMappings: Map<String, Long> = emptyMap()
    private var existingExternalIds: Set<String> = emptySet()
    private var existingFingerprints: List<ExistingTxnFingerprint> = emptyList()
    private var userMappings: Map<String, Long> = emptyMap()

    fun onFileLoaded(fileName: String, bytes: ByteArray) {
        pendingFileName = fileName
        pendingBytes = bytes
        userMappings = emptyMap()
        extractAndAnalyze(fileName, bytes, password = null)
    }

    fun submitPassword(password: String) {
        val name = pendingFileName ?: return
        val bytes = pendingBytes ?: return
        extractAndAnalyze(name, bytes, password = password)
    }

    private fun extractAndAnalyze(fileName: String, bytes: ByteArray, password: String?) {
        workScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val extractResult = withContext(ioDispatcher) {
                BillFileExtractor.extract(fileName, bytes, password)
            }
            when (extractResult) {
                is ExtractResult.PasswordRequired -> {
                    _state.update {
                        it.copy(
                            busy = false,
                            error = null,
                            step = BillImportStep.PasswordPrompt(fileName, wrongPassword = false),
                        )
                    }
                }
                is ExtractResult.WrongPassword -> {
                    _state.update {
                        it.copy(
                            busy = false,
                            error = "压缩包密码不正确，请重试",
                            step = BillImportStep.PasswordPrompt(fileName, wrongPassword = true),
                        )
                    }
                }
                is ExtractResult.Failure -> {
                    _state.update {
                        it.copy(
                            busy = false,
                            error = extractResult.message,
                            step = BillImportStep.PickFile,
                        )
                    }
                }
                is ExtractResult.Rows -> {
                    val parsed = runCatching {
                        withContext(ioDispatcher) { BillParserRegistry.parse(extractResult.rows) }
                    }.getOrElse { err ->
                        _state.update {
                            it.copy(
                                busy = false,
                                error = err.message ?: "无法识别的账单格式",
                                step = BillImportStep.PickFile,
                            )
                        }
                        return@launch
                    }

                    if (parsed.rows.isEmpty()) {
                        _state.update {
                            it.copy(
                                busy = false,
                                error = "账单中没有可解析的交易记录",
                                step = BillImportStep.PickFile,
                            )
                        }
                        return@launch
                    }

                    val (accounts, mappings, extIds, fingerprints) = withContext(ioDispatcher) {
                        Quad(
                            gateway.loadAccounts(),
                            gateway.loadSavedMappings(parsed.source.name),
                            gateway.loadExistingExternalIds(parsed.source.name),
                            gateway.loadExistingFingerprints(),
                        )
                    }
                    parsedBill = parsed
                    savedMappings = mappings
                    existingExternalIds = extIds
                    existingFingerprints = fingerprints

                    val mapped = BillMapper.map(
                        bill = parsed,
                        accounts = accounts,
                        savedMappings = mappings,
                        userOverrides = userMappings,
                        existingExternalIds = extIds,
                        existingFingerprints = fingerprints,
                    )

                    val nextStep = if (mapped.unresolvedMethods.isNotEmpty()) {
                        BillImportStep.AccountMapping(
                            source = parsed.source,
                            fileName = extractResult.fileName,
                            unresolvedMethods = mapped.unresolvedMethods,
                            selections = emptyMap(),
                        )
                    } else {
                        BillImportStep.Preview(
                            source = parsed.source,
                            fileName = extractResult.fileName,
                            ignoredClosedCount = mapped.ignoredClosedCount,
                            items = mapped.items,
                        )
                    }
                    _state.update {
                        it.copy(
                            busy = false,
                            error = null,
                            accounts = accounts,
                            step = nextStep,
                        )
                    }
                }
            }
        }
    }

    fun selectAccountMapping(rawMethod: String, accountId: Long) {
        _state.update { current ->
            val step = current.step as? BillImportStep.AccountMapping ?: return@update current
            current.copy(
                step = step.copy(selections = step.selections + (rawMethod to accountId)),
                error = null,
            )
        }
    }

    fun createAccountAndBind(rawMethod: String, name: String, type: AccountType) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _state.update { it.copy(error = "账户名称不能为空") }
            return
        }
        workScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val result = runCatching {
                withContext(ioDispatcher) {
                    val newId = gateway.createAccount(trimmed, type)
                    val refreshed = gateway.loadAccounts()
                    newId to refreshed
                }
            }
            result.fold(
                onSuccess = { (newId, refreshed) ->
                    _state.update { current ->
                        val step = current.step as? BillImportStep.AccountMapping
                        current.copy(
                            busy = false,
                            accounts = refreshed,
                            step = step?.copy(selections = step.selections + (rawMethod to newId)) ?: current.step,
                        )
                    }
                },
                onFailure = { err ->
                    _state.update { it.copy(busy = false, error = "创建账户失败：${err.message}") }
                },
            )
        }
    }

    fun confirmAccountMappings() {
        val current = _state.value
        val step = current.step as? BillImportStep.AccountMapping ?: return
        if (!step.allMapped) {
            _state.update { it.copy(error = "请为所有未识别的支付方式选择对应账户") }
            return
        }
        val bill = parsedBill ?: return
        userMappings = step.selections
        val mapped = BillMapper.map(
            bill = bill,
            accounts = current.accounts,
            savedMappings = savedMappings,
            userOverrides = userMappings,
            existingExternalIds = existingExternalIds,
            existingFingerprints = existingFingerprints,
        )
        _state.update {
            it.copy(
                error = null,
                step = BillImportStep.Preview(
                    source = bill.source,
                    fileName = step.fileName,
                    ignoredClosedCount = mapped.ignoredClosedCount,
                    items = mapped.items,
                ),
            )
        }
    }

    fun setFilter(filter: PreviewFilter) {
        _state.update { current ->
            val step = current.step as? BillImportStep.Preview ?: return@update current
            current.copy(step = step.copy(filter = filter))
        }
    }

    fun toggleItemSelected(index: Int) {
        _state.update { current ->
            val step = current.step as? BillImportStep.Preview ?: return@update current
            val updated = step.items.map { item ->
                if (item.index == index && item.status != PreviewStatus.EXACT_DUPLICATE) {
                    item.copy(selected = !item.selected)
                } else {
                    item
                }
            }
            current.copy(step = step.copy(items = updated))
        }
    }

    fun openEditor(index: Int?) {
        _state.update { current ->
            val step = current.step as? BillImportStep.Preview ?: return@update current
            current.copy(step = step.copy(editingIndex = index))
        }
    }

    fun updateItem(index: Int, fromAccountId: Long?, toAccountId: Long?, selected: Boolean) {
        _state.update { current ->
            val step = current.step as? BillImportStep.Preview ?: return@update current
            val updated = step.items.map { item ->
                if (item.index == index) {
                    item.copy(
                        fromAccountId = fromAccountId,
                        toAccountId = toAccountId,
                        selected = if (item.status == PreviewStatus.EXACT_DUPLICATE) false else selected,
                    )
                } else {
                    item
                }
            }
            current.copy(step = step.copy(items = updated, editingIndex = null))
        }
    }

    fun commitImport() {
        val current = _state.value
        val preview = current.step as? BillImportStep.Preview ?: return
        val toCommit = preview.items.filter { it.isCommittable }
        if (toCommit.isEmpty()) {
            _state.update { it.copy(error = "没有可导入的记录") }
            return
        }

        workScope.launch {
            _state.update { it.copy(step = BillImportStep.Committing, busy = true, error = null) }
            val result = runCatching {
                withContext(ioDispatcher) {
                    val inputs = toCommit.map { item ->
                        ImportedTxnInput(
                            kind = item.kind,
                            amountMinor = item.raw.amountMinor,
                            fromAccountId = requireNotNull(item.fromAccountId),
                            toAccountId = requireNotNull(item.toAccountId),
                            occurredAt = item.raw.occurredAt,
                            payee = item.payee,
                            note = item.note,
                            externalId = item.raw.externalId,
                        )
                    }
                    val now = System.currentTimeMillis()
                    val newMappings = userMappings.map { (rawMethod, accId) ->
                        AccountImportMappingEntity(
                            source = preview.source.name,
                            rawMethodName = rawMethod,
                            accountId = accId,
                            updatedAt = now,
                        )
                    }
                    gateway.commitBillImport(
                        source = preview.source.name,
                        fileName = preview.fileName,
                        skippedCount = preview.skippedCount,
                        items = inputs,
                        newMappings = newMappings,
                    )
                }
            }
            result.fold(
                onSuccess = { batch ->
                    pendingBytes = null
                    _state.update {
                        it.copy(
                            busy = false,
                            error = null,
                            step = BillImportStep.Result(
                                source = preview.source,
                                fileName = batch.fileName,
                                importedCount = batch.importedCount,
                                skippedCount = batch.skippedCount,
                            ),
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            busy = false,
                            error = "导入失败，已回滚：${err.message ?: "未知错误"}",
                            step = preview,
                        )
                    }
                },
            )
        }
    }

    fun reset() {
        pendingFileName = null
        pendingBytes = null
        parsedBill = null
        userMappings = emptyMap()
        _state.update { BillImportUiState(accounts = it.accounts) }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
