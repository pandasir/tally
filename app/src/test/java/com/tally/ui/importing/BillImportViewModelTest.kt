package com.tally.ui.importing

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountImportMappingEntity
import com.tally.data.db.AccountType
import com.tally.data.db.ImportBatchEntity
import com.tally.data.db.SeedData
import com.tally.data.importing.ExistingTxnFingerprint
import com.tally.data.repo.ImportedTxnInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class BillImportViewModelTest {

    private class FakeGateway : BillImportGateway {
        val accounts = SeedData.accounts.toMutableList()
        val savedMappings = mutableMapOf<String, MutableMap<String, Long>>()
        val existingExternalIds = mutableMapOf<String, MutableSet<String>>()
        val fingerprints = mutableListOf<ExistingTxnFingerprint>()
        var committedItems: List<ImportedTxnInput> = emptyList()
        var committedMappings: List<AccountImportMappingEntity> = emptyList()
        var failOnCommit: Boolean = false

        override suspend fun loadAccounts(): List<AccountEntity> = accounts.toList()

        override suspend fun loadSavedMappings(source: String): Map<String, Long> =
            savedMappings[source].orEmpty()

        override suspend fun loadExistingExternalIds(source: String): Set<String> =
            existingExternalIds[source].orEmpty()

        override suspend fun loadExistingFingerprints(): List<ExistingTxnFingerprint> =
            fingerprints.toList()

        override suspend fun createAccount(name: String, type: AccountType): Long {
            val nextId = (accounts.maxOfOrNull { it.id } ?: 0L) + 1L
            accounts.add(AccountEntity(id = nextId, name = name, type = type))
            return nextId
        }

        override suspend fun commitBillImport(
            source: String,
            fileName: String,
            skippedCount: Int,
            items: List<ImportedTxnInput>,
            newMappings: List<AccountImportMappingEntity>,
        ): ImportBatchEntity {
            if (failOnCommit) error("disk full")
            committedItems = items
            committedMappings = newMappings
            return ImportBatchEntity(
                id = 1L,
                source = source,
                fileName = fileName,
                importedCount = items.size,
                skippedCount = skippedCount,
            )
        }
    }

    private fun sampleAlipayCsv(): ByteArray {
        val text = buildString {
            appendLine("交易时间,交易分类,交易对方,商品说明,收/支,金额,收/付款方式,交易状态,交易订单号,备注")
            appendLine("2026-12-01 12:00:00,餐饮美食,瑞幸咖啡,拿铁,支出,19.90,招商银行信用卡(1234),交易成功,ALI-1,")
            appendLine("2026-12-02 18:00:00,交通出行,滴滴出行,打车,支出,25.00,花呗,交易成功,ALI-2,")
        }
        return text.toByteArray(Charset.forName("GB18030"))
    }

    @Test
    fun `flows from file load through account mapping and preview to atomic commit`() = runBlocking {
        val gateway = FakeGateway()
        val vm = BillImportViewModel(gateway, ioDispatcher = Dispatchers.Unconfined, externalScope = this)

        vm.onFileLoaded("alipay.csv", sampleAlipayCsv())
        kotlinx.coroutines.yield()

        val mappingStep = vm.state.value.step as? BillImportStep.AccountMapping
        assertNotNull("Expected AccountMapping step", mappingStep)
        assertEquals(listOf("招商银行信用卡(1234)"), mappingStep!!.unresolvedMethods)

        vm.selectAccountMapping("招商银行信用卡(1234)", 10L)
        vm.confirmAccountMappings()

        val previewStep = vm.state.value.step as? BillImportStep.Preview
        assertNotNull("Expected Preview step", previewStep)
        assertEquals(2, previewStep!!.selectedCount)

        vm.commitImport()
        kotlinx.coroutines.yield()

        val resultStep = vm.state.value.step as? BillImportStep.Result
        assertNotNull("Expected Result step", resultStep)
        assertEquals(2, resultStep!!.importedCount)
        assertEquals(2, gateway.committedItems.size)
        assertEquals(1, gateway.committedMappings.size)
        assertEquals("招商银行信用卡(1234)", gateway.committedMappings.first().rawMethodName)
        assertEquals(10L, gateway.committedMappings.first().accountId)
    }

    @Test
    fun `rolls back to preview with error message when commit fails`() = runBlocking {
        val gateway = FakeGateway().apply {
            savedMappings["ALIPAY"] = mutableMapOf("招商银行信用卡(1234)" to 10L)
            failOnCommit = true
        }
        val vm = BillImportViewModel(gateway, ioDispatcher = Dispatchers.Unconfined, externalScope = this)

        vm.onFileLoaded("alipay.csv", sampleAlipayCsv())
        kotlinx.coroutines.yield()
        assertTrue(vm.state.value.step is BillImportStep.Preview)

        vm.commitImport()
        kotlinx.coroutines.yield()

        assertTrue(vm.state.value.step is BillImportStep.Preview)
        assertTrue(vm.state.value.error?.contains("已回滚") == true)
    }
}
