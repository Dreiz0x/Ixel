package com.demo.viewmodel

import com.demo.model.Document
import com.demo.model.SearchQuery
import com.demo.repository.DocumentRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class DocumentViewModel(
    private val repository: DocumentRepository
) {
    private val scope = CoroutineScope(Dispatchers.Default)

    private val _documents = MutableStateFlow<List<Document>>(emptyList())
    val documents: StateFlow<List<Document>> = _documents

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    fun loadAll() {
        scope.launch {
            _isLoading.value = true
            _documents.value = repository.findAll()
            _isLoading.value = false
        }
    }

    fun search(text: String) {
        scope.launch {
            _isLoading.value = true
            val results = repository.search(SearchQuery(text = text))
            _documents.value = results.map { it.document }
            _isLoading.value = false
        }
    }

    fun save(document: Document) {
        scope.launch {
            repository.save(document)
            loadAll()
        }
    }
}
