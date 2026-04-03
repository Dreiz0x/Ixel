package com.demo.repository

import com.demo.model.Document
import com.demo.model.SearchQuery
import com.demo.model.SearchResult

interface DocumentRepository {
    suspend fun findAll(): List<Document>
    suspend fun findById(id: String): Document?
    suspend fun save(document: Document): Document
    suspend fun delete(id: String): Boolean
    // Signature intentionally different from implementation — triggers API_SIGNATURE_CHANGED
    suspend fun search(query: SearchQuery): List<SearchResult>
}

class InMemoryDocumentRepository : DocumentRepository {

    private val store = mutableMapOf<String, Document>()

    override suspend fun findAll(): List<Document> = store.values.toList()

    override suspend fun findById(id: String): Document? = store[id]

    override suspend fun save(document: Document): Document {
        store[document.id] = document
        return document
    }

    override suspend fun delete(id: String): Boolean = store.remove(id) != null

    // Different return type than interface — intentional issue
    override suspend fun search(query: SearchQuery): List<SearchResult> {
        return store.values
            .filter { doc ->
                doc.title.contains(query.text, ignoreCase = true) ||
                    doc.content.contains(query.text, ignoreCase = true)
            }
            .map { doc ->
                SearchResult(
                    document = doc,
                    score = 1.0f,
                    matchedTerms = listOf(query.text)
                )
            }
    }

    // Unused private function — triggers DECLARED_UNUSED on private (filtered by rule, but visible in ledger)
    private fun normalize(text: String): String = text.trim().lowercase()
}

// Unresolved reference — MissingService does not exist — triggers UNRESOLVED_REFERENCE
// class BrokenRepository(private val service: MissingService) : DocumentRepository
