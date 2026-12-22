package com.rsvpread.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.rsvpread.app.domain.DocumentImportException
import com.rsvpread.app.domain.DocumentSection
import com.rsvpread.app.domain.DocumentSourceType
import com.rsvpread.app.domain.ImportErrorKind
import com.rsvpread.app.domain.ImportedDocument
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URLDecoder
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

interface DocumentImporter {
    suspend fun importUri(uri: Uri): Result<ImportedDocument>
}

class AndroidDocumentImporter(
    private val context: Context
) : DocumentImporter {

    override suspend fun importUri(uri: Uri): Result<ImportedDocument> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri)
            val mimeType = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
            val lowerName = displayName.lowercase(Locale.US)
            val fallbackTitle = stripExtension(displayName).ifBlank { "Document" }

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: throw DocumentImportException(ImportErrorKind.GENERIC, "Cannot open input stream")

            inputStream.use { stream ->
                when {
                    mimeType.contains("epub") || lowerName.endsWith(".epub") -> {
                        EpubParser.parse(stream, fallbackTitle)
                    }
                    mimeType.contains("pdf") || lowerName.endsWith(".pdf") -> {
                        PdfParser.parse(context.applicationContext, stream, fallbackTitle)
                    }
                    mimeType.contains("mobipocket") ||
                        mimeType.contains("palm") ||
                        lowerName.endsWith(".prc") ||
                        lowerName.endsWith(".mobi") -> {
                        PrcParser.parse(stream, fallbackTitle)
                    }
                    else -> {
                        TxtParser.parse(stream, fallbackTitle)
                    }
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Document"
    }

    private fun stripExtension(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot > 0) fileName.substring(0, dot) else fileName
    }
}

object TxtParser {
    fun parse(inputStream: InputStream, fallbackTitle: String): ImportedDocument {
        val raw = inputStream.bufferedReader(StandardCharsets.UTF_8).readText().trim()
        if (raw.isBlank()) {
            throw DocumentImportException(ImportErrorKind.GENERIC, "Empty text file")
        }
        return ImportedDocument(
            title = fallbackTitle,
            text = raw,
            sourceType = DocumentSourceType.TXT,
            sections = emptyList()
        )
    }
}

object PdfParser {
    @Volatile
    private var pdfBoxInitialized = false

    fun parse(context: Context, inputStream: InputStream, fallbackTitle: String): ImportedDocument {
        if (!pdfBoxInitialized) {
            PDFBoxResourceLoader.init(context.applicationContext)
            pdfBoxInitialized = true
        }

        val document = try {
            PDDocument.load(inputStream)
        } catch (e: Exception) {
            throw DocumentImportException(ImportErrorKind.EMPTY_PDF, "Failed to open PDF", e)
        }

        document.use { pdf ->
            if (pdf.isEncrypted) {
                throw DocumentImportException(ImportErrorKind.EMPTY_PDF, "PDF is encrypted")
            }

            val pageCount = pdf.numberOfPages
            val stripper = PDFTextStripper()
            val combinedText = StringBuilder()
            val sections = mutableListOf<DocumentSection>()
            var runningWordCount = 0

            for (page in 1..pageCount) {
                stripper.startPage = page
                stripper.endPage = page
                val pageText = stripper.getText(pdf).trim()
                val words = countWords(pageText)
                if (words > 0) {
                    sections.add(
                        DocumentSection(
                            title = "Page $page",
                            startWordIndex = runningWordCount
                        )
                    )
                    if (combinedText.isNotEmpty()) {
                        combinedText.append('\n')
                    }
                    combinedText.append(pageText)
                    runningWordCount += words
                }
            }

            if (runningWordCount == 0) {
                throw DocumentImportException(ImportErrorKind.EMPTY_PDF, "No extractable text")
            }

            val docTitle = pdf.documentInformation?.title?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: fallbackTitle

            return ImportedDocument(
                title = docTitle,
                text = combinedText.toString(),
                sourceType = DocumentSourceType.PDF,
                sections = if (sections.size > 1) sections else emptyList()
            )
        }
    }
}

object EpubParser {
    private val SCRIPT_OR_STYLE_REGEX = Regex(
        "<(script|style|head)[^>]*>.*?</\\1>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val HEADING_REGEX = Regex(
        "<(h1|h2|h3)[^>]*>(.*?)</\\1>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val TITLE_REGEX = Regex(
        "<title[^>]*>(.*?)</title>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val BLOCK_TAG_REGEX = Regex(
        "</?(p|div|br|li|h1|h2|h3|h4|h5|h6|blockquote|tr|section|article)[^>]*>",
        RegexOption.IGNORE_CASE
    )
    private val ANY_TAG_REGEX = Regex("<[^>]+>")
    private val MULTI_WHITESPACE_REGEX = Regex("\\s+")
    private val NUMERIC_ENTITY_REGEX = Regex("&#(x?[0-9a-fA-F]+);")

    fun parse(inputStream: InputStream, fallbackTitle: String): ImportedDocument {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[normalizeZipPath(entry.name)] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        if (entries.isEmpty()) {
            throw DocumentImportException(ImportErrorKind.EMPTY_EPUB, "Empty EPUB archive")
        }

        val opfPath = findOpfPath(entries)
            ?: entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
            ?: throw DocumentImportException(ImportErrorKind.EMPTY_EPUB, "Missing OPF metadata")

        val opfBytes = entries[opfPath]
            ?: throw DocumentImportException(ImportErrorKind.EMPTY_EPUB, "Missing OPF bytes")
        val opfDir = opfPath.substringBeforeLast('/', "")

        val parsedOpf = parseOpf(opfBytes)
        val bookTitle = parsedOpf.title?.takeIf { it.isNotBlank() } ?: fallbackTitle

        val orderedHtmlPaths = if (parsedOpf.spineHrefs.isNotEmpty()) {
            parsedOpf.spineHrefs.map { resolveRelativePath(opfDir, it) }
        } else {
            entries.keys
                .filter { it.endsWith(".xhtml", true) || it.endsWith(".html", true) || it.endsWith(".htm", true) }
                .sorted()
        }

        val combinedText = StringBuilder()
        val sections = mutableListOf<DocumentSection>()
        var runningWordCount = 0
        var chapterCounter = 1

        for (htmlPath in orderedHtmlPaths) {
            val rawBytes = entries[htmlPath] ?: entries[decodePath(htmlPath)] ?: continue
            val html = rawBytes.toString(StandardCharsets.UTF_8)
            val chapterTitle = extractHeading(html) ?: "Chapter $chapterCounter"
            val plainText = stripHtmlToPlainText(html)
            val words = countWords(plainText)
            if (words > 0) {
                sections.add(
                    DocumentSection(
                        title = chapterTitle.take(64),
                        startWordIndex = runningWordCount
                    )
                )
                if (combinedText.isNotEmpty()) {
                    combinedText.append('\n')
                }
                combinedText.append(plainText)
                runningWordCount += words
                chapterCounter++
            }
        }

        if (runningWordCount == 0) {
            throw DocumentImportException(ImportErrorKind.EMPTY_EPUB, "No readable text in EPUB")
        }

        return ImportedDocument(
            title = bookTitle,
            text = combinedText.toString(),
            sourceType = DocumentSourceType.EPUB,
            sections = sections
        )
    }

    private data class ParsedOpf(
        val title: String?,
        val spineHrefs: List<String>
    )

    private fun findOpfPath(entries: Map<String, ByteArray>): String? {
        val containerBytes = entries["META-INF/container.xml"]
            ?: entries.entries.firstOrNull { it.key.equals("META-INF/container.xml", ignoreCase = true) }?.value
            ?: return null

        return runCatching {
            val doc = safeXmlParse(containerBytes)
            val rootFiles = doc.getElementsByTagName("rootfile")
            for (i in 0 until rootFiles.length) {
                val el = rootFiles.item(i) as? Element ?: continue
                val fullPath = el.getAttribute("full-path")
                if (!fullPath.isNullOrBlank()) {
                    return@runCatching normalizeZipPath(fullPath)
                }
            }
            null
        }.getOrNull()
    }

    private fun parseOpf(opfBytes: ByteArray): ParsedOpf {
        val doc = safeXmlParse(opfBytes)

        var title: String? = null
        val titleNodes = doc.getElementsByTagNameNS("*", "title")
        if (titleNodes.length > 0) {
            title = titleNodes.item(0)?.textContent?.trim()
        }
        if (title.isNullOrBlank()) {
            val fallbackTitles = doc.getElementsByTagName("dc:title")
            if (fallbackTitles.length > 0) {
                title = fallbackTitles.item(0)?.textContent?.trim()
            }
        }

        val manifestById = mutableMapOf<String, String>()
        val items = doc.getElementsByTagNameNS("*", "item")
        for (i in 0 until items.length) {
            val el = items.item(i) as? Element ?: continue
            val id = el.getAttribute("id")
            val href = el.getAttribute("href")
            if (id.isNotBlank() && href.isNotBlank()) {
                manifestById[id] = href
            }
        }

        val spineHrefs = mutableListOf<String>()
        val itemRefs = doc.getElementsByTagNameNS("*", "itemref")
        for (i in 0 until itemRefs.length) {
            val el = itemRefs.item(i) as? Element ?: continue
            val idref = el.getAttribute("idref")
            val href = manifestById[idref]
            if (!href.isNullOrBlank()) {
                spineHrefs.add(href)
            }
        }

        return ParsedOpf(title = title, spineHrefs = spineHrefs)
    }

    private fun safeXmlParse(bytes: ByteArray) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }.newDocumentBuilder().parse(
        ByteArrayInputStream(
            bytes.toString(StandardCharsets.UTF_8)
                .removePrefix("\uFEFF")
                .trimStart()
                .toByteArray(StandardCharsets.UTF_8)
        )
    )

    private fun extractHeading(html: String): String? = HtmlTextCleaner.extractHeading(html)

    internal fun stripHtmlToPlainText(html: String): String = HtmlTextCleaner.stripHtmlToPlainText(html)

    private fun resolveRelativePath(baseDir: String, href: String): String {
        val cleanHref = href.substringBefore('#').substringBefore('?')
        val combined = if (baseDir.isBlank()) cleanHref else "$baseDir/$cleanHref"
        return normalizeZipPath(combined)
    }

    private fun decodePath(path: String): String =
        runCatching { URLDecoder.decode(path, "UTF-8") }.getOrDefault(path)

    private fun normalizeZipPath(path: String): String {
        val segments = ArrayDeque<String>()
        for (part in path.replace('\\', '/').split('/')) {
            when {
                part.isEmpty() || part == "." -> Unit
                part == ".." -> if (segments.isNotEmpty()) segments.removeLast()
                else -> segments.addLast(part)
            }
        }
        return segments.joinToString("/")
    }
}

private val WORD_SPLIT_REGEX = Regex("\\s+")

internal object HtmlTextCleaner {
    private val SCRIPT_OR_STYLE_REGEX = Regex(
        "<(script|style|head)[^>]*>.*?</\\1>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val HEADING_REGEX = Regex(
        "<(h1|h2|h3)[^>]*>(.*?)</\\1>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val TITLE_REGEX = Regex(
        "<title[^>]*>(.*?)</title>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val BLOCK_TAG_REGEX = Regex(
        "</?(p|div|br|li|h1|h2|h3|h4|h5|h6|blockquote|tr|section|article|mbp:pagebreak)[^>]*>",
        RegexOption.IGNORE_CASE
    )
    private val ANY_TAG_REGEX = Regex("<[^>]+>")
    private val MULTI_WHITESPACE_REGEX = Regex("\\s+")
    private val NUMERIC_ENTITY_REGEX = Regex("&#(x?[0-9a-fA-F]+);")

    private val NAMED_ENTITIES = mapOf(
        "&nbsp;" to " ",
        "&amp;" to "&",
        "&lt;" to "<",
        "&gt;" to ">",
        "&quot;" to "\"",
        "&#39;" to "'",
        "&apos;" to "'",
        "&mdash;" to "—",
        "&ndash;" to "–",
        "&hellip;" to "…",
        "&laquo;" to "«",
        "&raquo;" to "»",
        "&ldquo;" to "“",
        "&rdquo;" to "”",
        "&lsquo;" to "‘",
        "&rsquo;" to "’",
        "&aacute;" to "á", "&Aacute;" to "Á",
        "&eacute;" to "é", "&Eacute;" to "É",
        "&iacute;" to "í", "&Iacute;" to "Í",
        "&oacute;" to "ó", "&Oacute;" to "Ó",
        "&ouml;" to "ö", "&Ouml;" to "Ö",
        "&uacute;" to "ú", "&Uacute;" to "Ú",
        "&uuml;" to "ü", "&Uuml;" to "Ü"
    )

    fun extractHeading(html: String): String? {
        val bodyOnly = SCRIPT_OR_STYLE_REGEX.replace(html, " ")
        val headingMatch = HEADING_REGEX.find(bodyOnly)
        val raw = headingMatch?.groupValues?.get(2)
            ?: TITLE_REGEX.find(html)?.groupValues?.get(1)
            ?: return null
        val cleaned = decodeHtmlEntities(ANY_TAG_REGEX.replace(raw, " "))
            .replace(MULTI_WHITESPACE_REGEX, " ")
            .trim()
        return cleaned.takeIf { it.isNotBlank() }
    }

    fun stripHtmlToPlainText(html: String): String {
        val withoutScripts = SCRIPT_OR_STYLE_REGEX.replace(html, " ")
        val withSpacing = BLOCK_TAG_REGEX.replace(withoutScripts, " ")
        val withoutTags = ANY_TAG_REGEX.replace(withSpacing, "")
        return decodeHtmlEntities(withoutTags)
            .replace(MULTI_WHITESPACE_REGEX, " ")
            .trim()
    }

    fun decodeHtmlEntities(text: String): String {
        var result = text
        for ((entity, replacement) in NAMED_ENTITIES) {
            if (result.contains(entity)) {
                result = result.replace(entity, replacement)
            }
        }
        return NUMERIC_ENTITY_REGEX.replace(result) { match ->
            val raw = match.groupValues[1]
            val codePoint = if (raw.startsWith("x", ignoreCase = true)) {
                raw.substring(1).toIntOrNull(16)
            } else {
                raw.toIntOrNull(10)
            }
            if (codePoint != null && Character.isValidCodePoint(codePoint)) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
    }
}

object PrcParser {
    private const val PALMDB_HEADER_SIZE = 78
    private const val COMPRESSION_NONE = 1
    private const val COMPRESSION_PALMDOC = 2
    private const val ENCODING_UTF8 = 65001
    private const val ENCODING_CP1252 = 1252

    private val PAGEBREAK_REGEX = Regex(
        "<mbp:pagebreak[^>]*/?>",
        RegexOption.IGNORE_CASE
    )
    private val HTML_TAG_DETECT_REGEX = Regex(
        "<(html|body|p|div|h1|h2|h3|br|mbp:pagebreak)[\\s>/]",
        RegexOption.IGNORE_CASE
    )

    fun parse(inputStream: InputStream, fallbackTitle: String): ImportedDocument {
        val data = inputStream.readBytes()
        if (data.size < PALMDB_HEADER_SIZE + 8) {
            throw DocumentImportException(ImportErrorKind.EMPTY_PRC, "File too small to be a PRC archive")
        }

        val dbName = readNullTerminatedString(data, 0, 32)
        val numRecords = readUInt16BE(data, 76)
        val recordTableEnd = PALMDB_HEADER_SIZE + numRecords * 8
        if (numRecords < 2 || recordTableEnd > data.size) {
            throw DocumentImportException(ImportErrorKind.EMPTY_PRC, "Invalid PalmDB record table")
        }

        val offsets = IntArray(numRecords) { idx ->
            readUInt32BE(data, PALMDB_HEADER_SIZE + idx * 8).toInt()
        }

        val rec0Start = offsets[0]
        val rec0End = offsets[1].coerceAtMost(data.size)
        if (rec0Start < 0 || rec0End - rec0Start < 16 || rec0End > data.size) {
            throw DocumentImportException(ImportErrorKind.EMPTY_PRC, "Invalid PalmDOC header record")
        }

        val compression = readUInt16BE(data, rec0Start)
        val expectedTextLength = readUInt32BE(data, rec0Start + 4).toInt()
        val textRecordCount = readUInt16BE(data, rec0Start + 8)
            .coerceAtMost(numRecords - 1)
        val encryptionType = readUInt16BE(data, rec0Start + 12)

        if (encryptionType != 0) {
            throw DocumentImportException(ImportErrorKind.DRM_PROTECTED, "Encrypted PRC/MOBI file")
        }
        if (compression != COMPRESSION_NONE && compression != COMPRESSION_PALMDOC) {
            throw DocumentImportException(
                ImportErrorKind.EMPTY_PRC,
                "Unsupported PRC compression type: $compression"
            )
        }
        if (textRecordCount <= 0) {
            throw DocumentImportException(ImportErrorKind.EMPTY_PRC, "No text records found in PRC")
        }

        var charset: Charset = StandardCharsets.UTF_8
        var mobiTitle: String? = null
        var extraDataFlags = 0

        if (rec0End - rec0Start >= 24 &&
            data[rec0Start + 16] == 'M'.code.toByte() &&
            data[rec0Start + 17] == 'O'.code.toByte() &&
            data[rec0Start + 18] == 'B'.code.toByte() &&
            data[rec0Start + 19] == 'I'.code.toByte()
        ) {
            val mobiHeaderLen = readUInt32BE(data, rec0Start + 20).toInt()
            if (rec0End - rec0Start >= 32) {
                val encodingCode = readUInt32BE(data, rec0Start + 28).toInt()
                charset = when (encodingCode) {
                    ENCODING_UTF8 -> StandardCharsets.UTF_8
                    ENCODING_CP1252 -> runCatching { Charset.forName("windows-1252") }
                        .getOrDefault(StandardCharsets.ISO_8859_1)
                    else -> StandardCharsets.UTF_8
                }
            }
            if (rec0End - rec0Start >= 92) {
                val fullNameOffset = readUInt32BE(data, rec0Start + 84).toInt()
                val fullNameLength = readUInt32BE(data, rec0Start + 88).toInt()
                val absStart = rec0Start + fullNameOffset
                if (fullNameOffset > 0 && fullNameLength > 0 && absStart + fullNameLength <= rec0End) {
                    mobiTitle = String(data, absStart, fullNameLength, charset).trim()
                }
            }
            if (mobiHeaderLen >= 228 && rec0End - rec0Start >= 244) {
                extraDataFlags = readUInt16BE(data, rec0Start + 242)
            }
        }

        val rawOutput = ByteArrayOutputStream(expectedTextLength.coerceIn(1024, 4_194_304))
        for (recIdx in 1..textRecordCount) {
            val start = offsets[recIdx]
            val end = if (recIdx + 1 < numRecords) offsets[recIdx + 1] else data.size
            if (start < 0 || end <= start || end > data.size) continue

            val trimmedEnd = stripTrailingExtraData(data, start, end, extraDataFlags)
            if (trimmedEnd <= start) continue

            when (compression) {
                COMPRESSION_NONE -> rawOutput.write(data, start, trimmedEnd - start)
                COMPRESSION_PALMDOC -> decompressPalmDoc(data, start, trimmedEnd, rawOutput)
            }
        }

        val decompressedBytes = rawOutput.toByteArray()
        val effectiveLen = if (expectedTextLength in 1..decompressedBytes.size) {
            expectedTextLength
        } else {
            decompressedBytes.size
        }
        val decoded = String(decompressedBytes, 0, effectiveLen, charset)
            .replace("\u0000", "")
            .trim()

        if (decoded.isBlank()) {
            throw DocumentImportException(ImportErrorKind.EMPTY_PRC, "Decoded PRC text is empty")
        }

        val title = mobiTitle?.takeIf { it.isNotBlank() }
            ?: dbName.takeIf { it.isNotBlank() }
            ?: fallbackTitle

        val isHtml = HTML_TAG_DETECT_REGEX.containsMatchIn(decoded)
        if (!isHtml) {
            if (countWords(decoded) == 0) {
                throw DocumentImportException(ImportErrorKind.EMPTY_PRC, "No readable words in PRC")
            }
            return ImportedDocument(
                title = title,
                text = decoded,
                sourceType = DocumentSourceType.PRC,
                sections = emptyList()
            )
        }

        val chunks = PAGEBREAK_REGEX.split(decoded)
        val combinedText = StringBuilder()
        val sections = mutableListOf<DocumentSection>()
        var runningWordCount = 0
        var chapterCounter = 1

        for (chunk in chunks) {
            val plain = HtmlTextCleaner.stripHtmlToPlainText(chunk)
            val words = countWords(plain)
            if (words > 0) {
                val chapterTitle = HtmlTextCleaner.extractHeading(chunk) ?: "Chapter $chapterCounter"
                sections.add(
                    DocumentSection(
                        title = chapterTitle.take(64),
                        startWordIndex = runningWordCount
                    )
                )
                if (combinedText.isNotEmpty()) {
                    combinedText.append('\n')
                }
                combinedText.append(plain)
                runningWordCount += words
                chapterCounter++
            }
        }

        if (runningWordCount == 0) {
            throw DocumentImportException(ImportErrorKind.EMPTY_PRC, "No readable words in PRC HTML")
        }

        return ImportedDocument(
            title = title,
            text = combinedText.toString(),
            sourceType = DocumentSourceType.PRC,
            sections = if (sections.size > 1) sections else emptyList()
        )
    }

    internal fun decompressPalmDoc(
        src: ByteArray,
        start: Int,
        end: Int,
        out: ByteArrayOutputStream
    ) {
        val recordOut = ByteArrayOutputStream((end - start) * 2)
        var i = start
        while (i < end) {
            val b = src[i++].toInt() and 0xFF
            when {
                b == 0 || b in 0x09..0x7F -> {
                    recordOut.write(b)
                }
                b in 0x01..0x08 -> {
                    val count = b.coerceAtMost(end - i)
                    recordOut.write(src, i, count)
                    i += count
                }
                b in 0x80..0xBF -> {
                    if (i >= end) break
                    val next = src[i++].toInt() and 0xFF
                    val pair = ((b shl 8) or next) and 0x3FFF
                    val distance = pair ushr 3
                    val length = (pair and 0x07) + 3
                    val current = recordOut.toByteArray()
                    if (distance in 1..current.size) {
                        var copyPos = current.size - distance
                        repeat(length) {
                            val byteVal = if (copyPos < current.size) {
                                current[copyPos]
                            } else {
                                recordOut.toByteArray()[copyPos]
                            }
                            recordOut.write(byteVal.toInt() and 0xFF)
                            copyPos++
                        }
                    }
                }
                else -> { // 0xC0..0xFF -> space + (b xor 0x80)
                    recordOut.write(0x20)
                    recordOut.write(b xor 0x80)
                }
            }
        }
        out.write(recordOut.toByteArray())
    }

    private fun stripTrailingExtraData(
        data: ByteArray,
        start: Int,
        end: Int,
        extraDataFlags: Int
    ): Int {
        var trimmedEnd = end
        var flags = extraDataFlags ushr 1
        while (flags != 0 && trimmedEnd > start) {
            if ((flags and 1) != 0) {
                val trailingSize = readBackwardVarInt(data, start, trimmedEnd)
                if (trailingSize in 1..(trimmedEnd - start)) {
                    trimmedEnd -= trailingSize
                }
            }
            flags = flags ushr 1
        }
        if ((extraDataFlags and 1) != 0 && trimmedEnd > start) {
            val overlap = (data[trimmedEnd - 1].toInt() and 0x03) + 1
            if (overlap <= trimmedEnd - start) {
                trimmedEnd -= overlap
            }
        }
        return trimmedEnd
    }

    private fun readBackwardVarInt(data: ByteArray, start: Int, end: Int): Int {
        var value = 0
        var shift = 0
        var pos = end - 1
        var bytesRead = 0
        while (pos >= start && bytesRead < 4) {
            val b = data[pos].toInt() and 0xFF
            value = value or ((b and 0x7F) shl shift)
            shift += 7
            bytesRead++
            if ((b and 0x80) != 0) break
            pos--
        }
        return value
    }

    private fun readUInt16BE(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun readUInt32BE(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xFF) shl 24) or
            ((data[offset + 1].toLong() and 0xFF) shl 16) or
            ((data[offset + 2].toLong() and 0xFF) shl 8) or
            (data[offset + 3].toLong() and 0xFF)

    private fun readNullTerminatedString(data: ByteArray, offset: Int, maxLen: Int): String {
        val limit = (offset + maxLen).coerceAtMost(data.size)
        var end = offset
        while (end < limit && data[end] != 0.toByte()) {
            end++
        }
        return String(data, offset, end - offset, StandardCharsets.ISO_8859_1).trim()
    }
}

private fun countWords(text: String): Int {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0
    return trimmed.split(WORD_SPLIT_REGEX).count { it.isNotBlank() }
}
