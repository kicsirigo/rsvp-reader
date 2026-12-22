package com.rsvpread.app

import com.rsvpread.app.data.EpubParser
import com.rsvpread.app.data.FileDocumentLibraryRepository
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderPreferences
import com.rsvpread.app.data.ReaderPreferencesRepository
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.data.TxtParser
import com.rsvpread.app.domain.DocumentSection
import com.rsvpread.app.domain.DocumentSourceType
import com.rsvpread.app.domain.RsvpTokenizer
import com.rsvpread.app.domain.StoredDocument
import com.rsvpread.app.ui.ReaderViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DocumentImportAndLibraryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun epubParserExtractsTitleChaptersAndSpineOrder() {
        val epubBytes = buildMinimalEpub(
            bookTitle = "Deep Focus",
            chapters = listOf(
                "ch1.xhtml" to "<html><head><title>Ignored</title></head><body><h1>Chapter One</h1><p>Focus begins with calm &amp; steady rhythm.</p></body></html>",
                "ch2.xhtml" to "<html><body><h2>Chapter Two</h2><p>Second chapter continues seamlessly.</p></body></html>"
            )
        )

        val imported = EpubParser.parse(ByteArrayInputStream(epubBytes), fallbackTitle = "fallback")

        assertEquals("Deep Focus", imported.title)
        assertEquals(DocumentSourceType.EPUB, imported.sourceType)
        assertEquals(2, imported.sections.size)
        assertEquals("Chapter One", imported.sections[0].title)
        assertEquals(0, imported.sections[0].startWordIndex)
        assertEquals("Chapter Two", imported.sections[1].title)

        val tokens = RsvpTokenizer.tokenize(imported.text)
        assertTrue(tokens.any { it.text == "&" })
        assertEquals("Chapter", tokens[imported.sections[1].startWordIndex].text)
    }

    @Test
    fun txtParserReadsPlainText() {
        val raw = "Hello world from a plain text file."
        val imported = TxtParser.parse(
            ByteArrayInputStream(raw.toByteArray(StandardCharsets.UTF_8)),
            fallbackTitle = "notes"
        )
        assertEquals("notes", imported.title)
        assertEquals(DocumentSourceType.TXT, imported.sourceType)
        assertEquals(raw, imported.text)
    }

    @Test
    fun libraryRepositoryPersistsProgressAndEnforcesMaxFiveRecent() = runTest {
        val repo = FileDocumentLibraryRepository(tempFolder.newFolder("lib"), maxRecentDocuments = 5)

        for (i in 1..6) {
            repo.saveDocument(
                StoredDocument(
                    id = "doc-$i",
                    title = "Book $i",
                    text = "Word one two three four five",
                    sourceType = DocumentSourceType.EPUB,
                    sections = listOf(DocumentSection("Intro", 0)),
                    wordCount = 6,
                    currentIndex = 0,
                    lastOpenedAt = i * 1000L
                )
            )
        }

        val summaries = repo.loadRecentSummaries()
        assertEquals(5, summaries.size)
        assertEquals("doc-6", summaries.first().id)
        assertTrue(summaries.none { it.id == "doc-1" })

        repo.updateProgress("doc-6", 4)
        val reloaded = repo.loadLastActiveDocument()
        assertNotNull(reloaded)
        assertEquals("doc-6", reloaded!!.id)
        assertEquals(4, reloaded.currentIndex)
        assertEquals(1, reloaded.sections.size)
    }

    @Test
    fun viewModelSeeksJumpsSectionsAndResumesSavedDocument() = runTest(testDispatcher) {
        val repo = FileDocumentLibraryRepository(
            rootDir = tempFolder.newFolder("vm_lib"),
            ioDispatcher = testDispatcher
        )
        val prefs = InMemoryPrefsRepository()

        val sections = listOf(
            DocumentSection("Chapter 1", 0),
            DocumentSection("Chapter 2", 5)
        )
        val vm1 = ReaderViewModel(
            preferencesRepository = prefs,
            initialSampleText = "sample",
            libraryRepository = repo,
            computeDispatcher = testDispatcher
        )
        advanceUntilIdle()

        vm1.loadText(
            raw = "one two three four five six seven eight nine ten",
            title = "Test Book",
            sourceType = DocumentSourceType.EPUB,
            sections = sections
        )
        advanceUntilIdle()

        vm1.jumpToSection(sections[1])
        advanceUntilIdle()
        assertEquals(5, vm1.uiState.value.currentIndex)
        assertEquals(1, vm1.uiState.value.currentSectionIndex)

        vm1.seekToProgress(1.0f)
        advanceUntilIdle()
        assertEquals(9, vm1.uiState.value.currentIndex)

        // New ViewModel instance should resume Test Book at index 9
        val vm2 = ReaderViewModel(
            preferencesRepository = prefs,
            initialSampleText = "sample",
            libraryRepository = repo,
            computeDispatcher = testDispatcher
        )
        advanceUntilIdle()
        assertEquals("Test Book", vm2.uiState.value.documentTitle)
        assertEquals(9, vm2.uiState.value.currentIndex)
        assertEquals(2, vm2.uiState.value.sections.size)
    }

    private fun buildMinimalEpub(
        bookTitle: String,
        chapters: List<Pair<String, String>>
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }

            addEntry(
                "META-INF/container.xml",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                  <rootfiles>
                    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                  </rootfiles>
                </container>
                """.trimIndent()
            )

            val manifestItems = chapters.mapIndexed { idx, (file, _) ->
                """<item id="ch$idx" href="$file" media-type="application/xhtml+xml"/>"""
            }.joinToString("\n")
            val spineItems = chapters.indices.joinToString("\n") { idx ->
                """<itemref idref="ch$idx"/>"""
            }

            addEntry(
                "OEBPS/content.opf",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>$bookTitle</dc:title>
                  </metadata>
                  <manifest>$manifestItems</manifest>
                  <spine>$spineItems</spine>
                </package>
                """.trimIndent()
            )

            chapters.forEach { (file, html) ->
                addEntry("OEBPS/$file", html)
            }
        }
        return baos.toByteArray()
    }

    private class InMemoryPrefsRepository : ReaderPreferencesRepository {
        private val flow = MutableStateFlow(ReaderPreferences())
        override val preferences: Flow<ReaderPreferences> = flow
        override suspend fun setWpm(wpm: Int) { flow.value = flow.value.copy(wpm = wpm) }
        override suspend fun setWarmupEnabled(enabled: Boolean) { flow.value = flow.value.copy(warmupEnabled = enabled) }
        override suspend fun setThemeStyle(style: ReaderThemeStyle) { flow.value = flow.value.copy(themeStyle = style) }
        override suspend fun setPureAmoled(enabled: Boolean) { flow.value = flow.value.copy(pureAmoled = enabled) }
        override suspend fun setFontSize(fontSize: ReaderFontSize) { flow.value = flow.value.copy(fontSize = fontSize) }
    }
}
