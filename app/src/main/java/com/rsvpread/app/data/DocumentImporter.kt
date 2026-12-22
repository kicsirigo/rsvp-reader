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
import java.io.InputStream
import java.net.URLDecoder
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

    private fun extractHeading(html: String): String? {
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

    internal fun stripHtmlToPlainText(html: String): String {
        val withoutScripts = SCRIPT_OR_STYLE_REGEX.replace(html, " ")
        val withSpacing = BLOCK_TAG_REGEX.replace(withoutScripts, " ")
        val withoutTags = ANY_TAG_REGEX.replace(withSpacing, "")
        return decodeHtmlEntities(withoutTags)
            .replace(MULTI_WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun decodeHtmlEntities(text: String): String {
        val basic = text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
        return NUMERIC_ENTITY_REGEX.replace(basic) { match ->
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

private fun countWords(text: String): Int {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0
    return trimmed.split(WORD_SPLIT_REGEX).count { it.isNotBlank() }
}
