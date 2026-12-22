package com.rsvpread.app.data

import android.content.Context
import com.rsvpread.app.domain.DocumentSection
import com.rsvpread.app.domain.DocumentSourceType
import com.rsvpread.app.domain.RecentDocumentSummary
import com.rsvpread.app.domain.StoredDocument
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets

interface DocumentLibraryRepository {
    suspend fun loadRecentSummaries(): List<RecentDocumentSummary>
    suspend fun loadLastActiveDocument(): StoredDocument?
    suspend fun loadDocumentById(id: String): StoredDocument?
    suspend fun saveDocument(document: StoredDocument): List<RecentDocumentSummary>
    suspend fun updateProgress(id: String, currentIndex: Int): List<RecentDocumentSummary>
}

class FileDocumentLibraryRepository(
    private val rootDir: File,
    private val maxRecentDocuments: Int = MAX_RECENT_DOCUMENTS,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : DocumentLibraryRepository {

    constructor(context: Context) : this(File(context.filesDir, "rsvp_library"))

    private val mutex = Mutex()

    override suspend fun loadRecentSummaries(): List<RecentDocumentSummary> = withContext(ioDispatcher) {
        mutex.withLock {
            readIndex().documents.sortedByDescending { it.lastOpenedAt }
        }
    }

    override suspend fun loadLastActiveDocument(): StoredDocument? = withContext(ioDispatcher) {
        mutex.withLock {
            val index = readIndex()
            val targetId = index.lastActiveId
                ?: index.documents.maxByOrNull { it.lastOpenedAt }?.id
                ?: return@withLock null
            readStoredDocumentLocked(index, targetId)
        }
    }

    override suspend fun loadDocumentById(id: String): StoredDocument? = withContext(ioDispatcher) {
        mutex.withLock {
            val index = readIndex()
            readStoredDocumentLocked(index, id)
        }
    }

    override suspend fun saveDocument(document: StoredDocument): List<RecentDocumentSummary> =
        withContext(ioDispatcher) {
            mutex.withLock {
                ensureRootDir()
                val current = readIndex()
                val summary = RecentDocumentSummary(
                    id = document.id,
                    title = document.title,
                    sourceType = document.sourceType,
                    wordCount = document.wordCount,
                    currentIndex = document.currentIndex.coerceIn(0, (document.wordCount - 1).coerceAtLeast(0)),
                    lastOpenedAt = document.lastOpenedAt
                )

                val updatedList = (listOf(summary) + current.documents.filterNot { it.id == document.id })
                    .sortedByDescending { it.lastOpenedAt }
                val kept = updatedList.take(maxRecentDocuments)
                val evicted = updatedList.drop(maxRecentDocuments)

                textFileFor(document.id).writeText(document.text, StandardCharsets.UTF_8)
                writeSectionsFile(document.id, document.sections)
                writeIndex(LibraryIndex(lastActiveId = document.id, documents = kept))

                evicted.forEach { old ->
                    textFileFor(old.id).delete()
                    sectionsFileFor(old.id).delete()
                }
                kept
            }
        }

    override suspend fun updateProgress(id: String, currentIndex: Int): List<RecentDocumentSummary> =
        withContext(ioDispatcher) {
            mutex.withLock {
                val current = readIndex()
                if (current.documents.none { it.id == id }) {
                    return@withLock current.documents.sortedByDescending { it.lastOpenedAt }
                }
                val updated = current.documents.map { item ->
                    if (item.id == id) {
                        item.copy(
                            currentIndex = currentIndex.coerceIn(0, (item.wordCount - 1).coerceAtLeast(0)),
                            lastOpenedAt = System.currentTimeMillis()
                        )
                    } else {
                        item
                    }
                }.sortedByDescending { it.lastOpenedAt }

                writeIndex(LibraryIndex(lastActiveId = id, documents = updated))
                updated
            }
        }

    private fun readStoredDocumentLocked(index: LibraryIndex, id: String): StoredDocument? {
        val summary = index.documents.firstOrNull { it.id == id } ?: return null
        val textFile = textFileFor(id)
        if (!textFile.exists()) return null
        val text = textFile.readText(StandardCharsets.UTF_8)
        val sections = readSectionsFile(id)
        return StoredDocument(
            id = summary.id,
            title = summary.title,
            text = text,
            sourceType = summary.sourceType,
            sections = sections,
            wordCount = summary.wordCount,
            currentIndex = summary.currentIndex,
            lastOpenedAt = summary.lastOpenedAt
        )
    }

    private fun ensureRootDir() {
        if (!rootDir.exists()) {
            rootDir.mkdirs()
        }
    }

    private fun indexFile(): File = File(rootDir, "index.json")
    private fun textFileFor(id: String): File = File(rootDir, "doc_$id.txt")
    private fun sectionsFileFor(id: String): File = File(rootDir, "doc_${id}_sections.json")

    private fun readIndex(): LibraryIndex {
        val file = indexFile()
        if (!file.exists()) return LibraryIndex(lastActiveId = null, documents = emptyList())
        return runCatching {
            val root = JSONObject(file.readText(StandardCharsets.UTF_8))
            val lastActiveId = root.optString("lastActiveId").takeIf { it.isNotBlank() }
            val array = root.optJSONArray("documents") ?: JSONArray()
            val docs = buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("title").ifBlank { "Document" }
                    val sourceType = runCatching {
                        DocumentSourceType.valueOf(obj.optString("sourceType"))
                    }.getOrDefault(DocumentSourceType.PASTED)
                    val wordCount = obj.optInt("wordCount", 0)
                    val currentIndex = obj.optInt("currentIndex", 0)
                    val lastOpenedAt = obj.optLong("lastOpenedAt", 0L)
                    add(
                        RecentDocumentSummary(
                            id = id,
                            title = title,
                            sourceType = sourceType,
                            wordCount = wordCount,
                            currentIndex = currentIndex,
                            lastOpenedAt = lastOpenedAt
                        )
                    )
                }
            }
            LibraryIndex(lastActiveId = lastActiveId, documents = docs)
        }.getOrDefault(LibraryIndex(lastActiveId = null, documents = emptyList()))
    }

    private fun writeIndex(index: LibraryIndex) {
        ensureRootDir()
        val array = JSONArray()
        index.documents.forEach { doc ->
            array.put(
                JSONObject().apply {
                    put("id", doc.id)
                    put("title", doc.title)
                    put("sourceType", doc.sourceType.name)
                    put("wordCount", doc.wordCount)
                    put("currentIndex", doc.currentIndex)
                    put("lastOpenedAt", doc.lastOpenedAt)
                }
            )
        }
        val root = JSONObject().apply {
            if (index.lastActiveId != null) {
                put("lastActiveId", index.lastActiveId)
            }
            put("documents", array)
        }
        indexFile().writeText(root.toString(), StandardCharsets.UTF_8)
    }

    private fun writeSectionsFile(id: String, sections: List<DocumentSection>) {
        val array = JSONArray()
        sections.forEach { section ->
            array.put(
                JSONObject().apply {
                    put("title", section.title)
                    put("startWordIndex", section.startWordIndex)
                }
            )
        }
        sectionsFileFor(id).writeText(array.toString(), StandardCharsets.UTF_8)
    }

    private fun readSectionsFile(id: String): List<DocumentSection> {
        val file = sectionsFileFor(id)
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText(StandardCharsets.UTF_8))
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val startWordIndex = obj.optInt("startWordIndex", 0).coerceAtLeast(0)
                    add(DocumentSection(title = title, startWordIndex = startWordIndex))
                }
            }
        }.getOrDefault(emptyList())
    }

    private data class LibraryIndex(
        val lastActiveId: String?,
        val documents: List<RecentDocumentSummary>
    )

    companion object {
        const val MAX_RECENT_DOCUMENTS = 5
    }
}
