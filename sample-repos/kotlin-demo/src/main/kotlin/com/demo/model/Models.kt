package com.demo.model

data class Document(
    val id: String,
    val title: String,
    val content: String,
    val tags: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class SearchQuery(
    val text: String,
    val tags: List<String> = emptyList(),
    val maxResults: Int = 20
)

data class SearchResult(
    val document: Document,
    val score: Float,
    val matchedTerms: List<String>
)

// Intentionally unused — will trigger DECLARED_UNUSED
data class LegacyDocument(
    val id: String,
    val body: String
)
