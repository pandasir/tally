package com.tally.data.importing

import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BillFileExtractorTest {

    @Test
    fun `extracts GB18030 CSV with quoted commas`() {
        val csv = "交易时间,交易对方,商品说明,金额\r\n2026-12-01 12:00:00,瑞幸咖啡,\"拿铁,去冰\",19.90\r\n"
        val bytes = csv.toByteArray(Charset.forName("GB18030"))
        val result = BillFileExtractor.extract("alipay_record.csv", bytes)
        assertTrue(result is ExtractResult.Rows)
        val rows = (result as ExtractResult.Rows).rows
        assertEquals(2, rows.size)
        assertEquals("瑞幸咖啡", rows[1][1])
        assertEquals("拿铁,去冰", rows[1][2])
        assertEquals("19.90", rows[1][3])
    }

    @Test
    fun `extracts UTF-8 BOM CSV`() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val csv = "交易时间,交易单号\n2026-12-01 08:30:00,WX001\n"
        val result = BillFileExtractor.extract("wechat.csv", bom + csv.toByteArray(Charsets.UTF_8))
        assertTrue(result is ExtractResult.Rows)
        val rows = (result as ExtractResult.Rows).rows
        assertEquals("交易时间", rows[0][0])
        assertEquals("WX001", rows[1][1])
    }

    @Test
    fun `extracts minimal XLSX with sharedStrings and inline values`() {
        val xlsxBytes = buildMinimalXlsx(
            sharedStrings = listOf("交易时间", "交易单号", "瑞幸咖啡", "¥19.90"),
            sheetXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <sheetData>
                    <row r="1">
                      <c r="A1" t="s"><v>0</v></c>
                      <c r="B1" t="s"><v>1</v></c>
                    </row>
                    <row r="2">
                      <c r="A2" t="inlineStr"><is><t>2026-12-01 09:00:00</t></is></c>
                      <c r="C2" t="s"><v>2</v></c>
                      <c r="D2" t="s"><v>3</v></c>
                    </row>
                  </sheetData>
                </worksheet>
            """.trimIndent(),
        )
        val result = BillFileExtractor.extract("wechat_bill.xlsx", xlsxBytes)
        assertTrue(result is ExtractResult.Rows)
        val rows = (result as ExtractResult.Rows).rows
        assertEquals(2, rows.size)
        assertEquals(listOf("交易时间", "交易单号"), rows[0])
        assertEquals(listOf("2026-12-01 09:00:00", "", "瑞幸咖啡", "¥19.90"), rows[1])
    }

    @Test
    fun `handles password-protected ZIP requiring password, rejecting wrong password, and succeeding with correct password`() {
        val zipBytes = buildEncryptedZip(
            innerName = "alipay.csv",
            content = "交易时间,交易订单号\n2026-12-01 10:00:00,ALI123\n".toByteArray(Charset.forName("GB18030")),
            password = "123456",
        )

        val noPass = BillFileExtractor.extract("bill.zip", zipBytes, password = null)
        assertTrue(noPass is ExtractResult.PasswordRequired)

        val wrongPass = BillFileExtractor.extract("bill.zip", zipBytes, password = "000000")
        assertTrue(wrongPass is ExtractResult.WrongPassword)

        val ok = BillFileExtractor.extract("bill.zip", zipBytes, password = "123456")
        assertTrue(ok is ExtractResult.Rows)
        val rows = (ok as ExtractResult.Rows).rows
        assertEquals("ALI123", rows[1][1])
    }

    private fun buildMinimalXlsx(sharedStrings: List<String>, sheetXml: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("[Content_Types].xml"))
            zos.write("<Types/>".toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            val ssXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8"?><sst>""")
                sharedStrings.forEach { append("<si><t>").append(it).append("</t></si>") }
                append("</sst>")
            }
            zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
            zos.write(ssXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zos.write(sheetXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return out.toByteArray()
    }

    private fun buildEncryptedZip(innerName: String, content: ByteArray, password: String): ByteArray {
        val zipFile = File.createTempFile("test-enc-", ".zip")
        zipFile.delete()
        val innerFile = File.createTempFile("inner-", ".csv")
        return try {
            innerFile.writeBytes(content)
            val params = ZipParameters().apply {
                isEncryptFiles = true
                encryptionMethod = EncryptionMethod.ZIP_STANDARD
                fileNameInZip = innerName
            }
            ZipFile(zipFile, password.toCharArray()).addFile(innerFile, params)
            zipFile.readBytes()
        } finally {
            zipFile.delete()
            innerFile.delete()
        }
    }
}
