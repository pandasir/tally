package com.tally.data.importing

import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory

sealed class ExtractResult {
    data class Rows(val fileName: String, val rows: List<List<String>>) : ExtractResult()
    data class PasswordRequired(val fileName: String) : ExtractResult()
    data class WrongPassword(val fileName: String) : ExtractResult()
    data class Failure(val message: String) : ExtractResult()
}

/**
 * 离线账单文件提取器：
 * - `.csv`：自动探测 UTF-8 / GB18030，RFC-4180 引号感知解析
 * - `.xlsx`：基于 JDK ZipInputStream + SAXParser 轻量解析，无重型依赖
 * - `.zip`：基于 zip4j 支持明文与密码加密压缩包，临时文件用完即删
 */
object BillFileExtractor {

    fun extract(fileName: String, bytes: ByteArray, password: String? = null): ExtractResult {
        if (bytes.isEmpty()) return ExtractResult.Failure("所选文件为空")
        val lower = fileName.lowercase()
        val isZipMagic = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

        if (isZipMagic) {
            return if (lower.endsWith(".xlsx") || looksLikeXlsx(bytes)) {
                runCatching {
                    ExtractResult.Rows(fileName, parseXlsx(bytes))
                }.getOrElse { error ->
                    ExtractResult.Failure("解析 XLSX 失败：${error.message ?: "格式异常"}")
                }
            } else {
                extractZip(fileName, bytes, password)
            }
        }

        if (lower.endsWith(".csv") || lower.endsWith(".txt") || !lower.contains('.')) {
            return runCatching {
                val text = decodeCsvText(bytes)
                ExtractResult.Rows(fileName, parseCsv(text))
            }.getOrElse { error ->
                ExtractResult.Failure("解析 CSV 失败：${error.message ?: "格式异常"}")
            }
        }

        return ExtractResult.Failure("不支持的文件格式：$fileName（仅支持 .csv / .xlsx / .zip）")
    }

    private fun looksLikeXlsx(bytes: ByteArray): Boolean = runCatching {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name == "[Content_Types].xml" || name.startsWith("xl/worksheets/")) {
                    return@runCatching true
                }
                entry = zis.nextEntry
            }
            false
        }
    }.getOrDefault(false)

    private fun extractZip(fileName: String, bytes: ByteArray, password: String?): ExtractResult {
        val tempFile = File.createTempFile("tally-bill-", ".zip")
        return try {
            tempFile.writeBytes(bytes)
            val zip = ZipFile(tempFile)
            val headers = zip.fileHeaders.filter { header ->
                !header.isDirectory &&
                    !header.fileName.startsWith("__MACOSX/") &&
                    (header.fileName.lowercase().endsWith(".csv") || header.fileName.lowercase().endsWith(".xlsx"))
            }
            val target = headers.firstOrNull()
                ?: return ExtractResult.Failure("压缩包内未找到 .csv 或 .xlsx 账单文件")

            if (target.isEncrypted) {
                if (password.isNullOrEmpty()) {
                    return ExtractResult.PasswordRequired(fileName)
                }
                zip.setPassword(password.toCharArray())
            }

            val innerBytes = try {
                zip.getInputStream(target).use { it.readBytes() }
            } catch (e: ZipException) {
                if (e.type == ZipException.Type.WRONG_PASSWORD ||
                    e.message?.contains("password", ignoreCase = true) == true
                ) {
                    return ExtractResult.WrongPassword(fileName)
                }
                return ExtractResult.Failure("解压账单失败：${e.message ?: "压缩包损坏"}")
            } catch (e: Exception) {
                if (target.isEncrypted) {
                    return ExtractResult.WrongPassword(fileName)
                }
                return ExtractResult.Failure("解压账单失败：${e.message ?: "未知错误"}")
            }

            val innerName = target.fileName.substringAfterLast('/')
            extract(innerName, innerBytes, password = null)
        } catch (e: Exception) {
            ExtractResult.Failure("无法读取压缩包：${e.message ?: "格式异常"}")
        } finally {
            tempFile.delete()
        }
    }

    internal fun decodeCsvText(bytes: ByteArray): String {
        // UTF-8 BOM
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        // Strict UTF-8 check
        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val utf8 = runCatching { utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString() }.getOrNull()
        if (utf8 != null) return utf8

        // Fallback to GB18030 (superset of GBK, standard for Alipay CSV exports)
        return String(bytes, Charset.forName("GB18030"))
    }

    internal fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val len = text.length

        while (i < len) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < len && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> if (field.isEmpty()) inQuotes = true else field.append(ch)
                    ',' -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\r' -> {
                        if (i + 1 < len && text[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }

    internal fun parseXlsx(bytes: ByteArray): List<List<String>> {
        var sharedStringsBytes: ByteArray? = null
        var sheetBytes: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when {
                    entry.name == "xl/sharedStrings.xml" -> sharedStringsBytes = zis.readBytes()
                    entry.name == "xl/worksheets/sheet1.xml" -> sheetBytes = zis.readBytes()
                    sheetBytes == null &&
                        entry.name.startsWith("xl/worksheets/sheet") &&
                        entry.name.endsWith(".xml") -> sheetBytes = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        val targetSheet = sheetBytes ?: throw IllegalArgumentException("XLSX 中缺少工作表")
        val sharedStrings = sharedStringsBytes?.let(::parseSharedStrings).orEmpty()
        return parseWorksheet(targetSheet, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val factory = SAXParserFactory.newInstance()
        val parser = factory.newSAXParser()
        parser.parse(
            ByteArrayInputStream(xmlBytes),
            object : DefaultHandler() {
                private var inSi = false
                private var inText = false
                private val sb = StringBuilder()

                override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes?) {
                    when (qName.substringAfter(':')) {
                        "si" -> {
                            inSi = true
                            sb.clear()
                        }
                        "t" -> if (inSi) inText = true
                    }
                }

                override fun characters(ch: CharArray, start: Int, length: Int) {
                    if (inText) sb.append(ch, start, length)
                }

                override fun endElement(uri: String?, localName: String?, qName: String) {
                    when (qName.substringAfter(':')) {
                        "t" -> inText = false
                        "si" -> {
                            strings.add(sb.toString())
                            inSi = false
                        }
                    }
                }
            },
        )
        return strings
    }

    private fun parseWorksheet(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val factory = SAXParserFactory.newInstance()
        val parser = factory.newSAXParser()
        parser.parse(
            ByteArrayInputStream(xmlBytes),
            object : DefaultHandler() {
                private val currentRow = mutableListOf<String>()
                private var cellType: String? = null
                private var cellColIndex: Int = -1
                private var inValue = false
                private var inInlineText = false
                private val valueBuf = StringBuilder()

                override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes?) {
                    when (qName.substringAfter(':')) {
                        "row" -> currentRow.clear()
                        "c" -> {
                            cellType = attributes?.getValue("t")
                            val ref = attributes?.getValue("r")
                            cellColIndex = if (ref != null) columnIndexOf(ref) else currentRow.size
                            valueBuf.clear()
                        }
                        "v" -> inValue = true
                        "t" -> inInlineText = true
                    }
                }

                override fun characters(ch: CharArray, start: Int, length: Int) {
                    if (inValue || inInlineText) valueBuf.append(ch, start, length)
                }

                override fun endElement(uri: String?, localName: String?, qName: String) {
                    when (qName.substringAfter(':')) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            val raw = valueBuf.toString()
                            val resolved = when (cellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                else -> raw
                            }
                            if (cellColIndex >= 0) {
                                while (currentRow.size < cellColIndex) {
                                    currentRow.add("")
                                }
                                if (cellColIndex == currentRow.size) {
                                    currentRow.add(resolved)
                                } else {
                                    currentRow[cellColIndex] = resolved
                                }
                            }
                        }
                        "row" -> {
                            if (currentRow.any { it.isNotBlank() }) {
                                rows.add(currentRow.toList())
                            }
                        }
                    }
                }
            },
        )
        return rows
    }

    /** "A1" -> 0, "B12" -> 1, "AA5" -> 26 */
    internal fun columnIndexOf(cellRef: String): Int {
        var idx = 0
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (idx - 1).coerceAtLeast(0)
    }
}
