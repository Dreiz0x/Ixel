package com.ixel.viewer.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ixel.contracts.*
import com.ixel.viewer.data.IxelApiClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// Projects ViewModel
// ─────────────────────────────────────────────────────────────────────────────

sealed class ProjectsUiState {
    object Loading : ProjectsUiState()
    data class Success(val projects: List<ProjectRecord>) : ProjectsUiState()
    data class Error(val message: String) : ProjectsUiState()
}

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val api: IxelApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProjectsUiState>(ProjectsUiState.Loading)
    val uiState: StateFlow<ProjectsUiState> = _uiState.asStateFlow()

    init { loadProjects() }

    fun loadProjects() {
        viewModelScope.launch {
            _uiState.value = ProjectsUiState.Loading
            try {
                _uiState.value = ProjectsUiState.Success(api.getProjects())
            } catch (e: Exception) {
                Timber.e(e, "Failed to load projects")
                _uiState.value = ProjectsUiState.Error(e.message ?: "Unknown error")
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Tree ViewModel
// ─────────────────────────────────────────────────────────────────────────────

sealed class TreeUiState {
    object Loading : TreeUiState()
    data class Success(
        val project: ProjectRecord,
        val graph: GraphResponse,
        val balance: BalanceResponse
    ) : TreeUiState()
    data class Error(val message: String) : TreeUiState()
}

@HiltViewModel
class TreeViewModel @Inject constructor(
    private val api: IxelApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow<TreeUiState>(TreeUiState.Loading)
    val uiState: StateFlow<TreeUiState> = _uiState.asStateFlow()

    fun load(projectId: String) {
        viewModelScope.launch {
            _uiState.value = TreeUiState.Loading
            try {
                val project = api.getProject(projectId)
                val graph = api.getGraph(projectId)
                val balance = api.getBalance(projectId)
                _uiState.value = TreeUiState.Success(project, graph, balance)
            } catch (e: Exception) {
                Timber.e(e, "Failed to load tree projectId=$projectId")
                _uiState.value = TreeUiState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun reindex(projectId: String) {
        viewModelScope.launch {
            try {
                api.reindexProject(projectId)
                load(projectId)
            } catch (e: Exception) {
                Timber.e(e, "Reindex failed projectId=$projectId")
                _uiState.value = TreeUiState.Error(e.message ?: "Reindex failed")
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Issues ViewModel
// ─────────────────────────────────────────────────────────────────────────────

sealed class IssuesUiState {
    object Loading : IssuesUiState()
    data class Success(val issues: List<IssueRecord>) : IssuesUiState()
    data class Error(val message: String) : IssuesUiState()
}

@HiltViewModel
class IssuesViewModel @Inject constructor(
    private val api: IxelApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow<IssuesUiState>(IssuesUiState.Loading)
    val uiState: StateFlow<IssuesUiState> = _uiState.asStateFlow()

    fun load(projectId: String) {
        viewModelScope.launch {
            _uiState.value = IssuesUiState.Loading
            try {
                _uiState.value = IssuesUiState.Success(api.getIssues(projectId))
            } catch (e: Exception) {
                Timber.e(e, "Failed to load issues")
                _uiState.value = IssuesUiState.Error(e.message ?: "Unknown error")
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Diff ViewModel
// ─────────────────────────────────────────────────────────────────────────────

sealed class DiffUiState {
    object Loading : DiffUiState()
    data class Success(val diff: DiffRecord) : DiffUiState()
    data class Error(val message: String) : DiffUiState()
}

@HiltViewModel
class DiffViewModel @Inject constructor(
    private val api: IxelApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow<DiffUiState>(DiffUiState.Loading)
    val uiState: StateFlow<DiffUiState> = _uiState.asStateFlow()

    fun load(projectId: String) {
        viewModelScope.launch {
            _uiState.value = DiffUiState.Loading
            try {
                _uiState.value = DiffUiState.Success(api.getDiff(projectId))
            } catch (e: Exception) {
                Timber.e(e, "Failed to load diff")
                _uiState.value = DiffUiState.Error(e.message ?: "Unknown error")
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Symbol Detail ViewModel
// ─────────────────────────────────────────────────────────────────────────────

sealed class SymbolDetailUiState {
    object Loading : SymbolDetailUiState()
    data class Success(
        val symbol: SymbolRecord,
        val referencedBy: List<SymbolRecord>,
        val dependsOn: List<SymbolRecord>,
        val issues: List<IssueRecord>
    ) : SymbolDetailUiState()
    data class Error(val message: String) : SymbolDetailUiState()
}

@HiltViewModel
class SymbolDetailViewModel @Inject constructor(
    private val api: IxelApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow<SymbolDetailUiState>(SymbolDetailUiState.Loading)
    val uiState: StateFlow<SymbolDetailUiState> = _uiState.asStateFlow()

    fun load(projectId: String, symbolId: String) {
        viewModelScope.launch {
            _uiState.value = SymbolDetailUiState.Loading
            try {
                val graph = api.getGraph(projectId)
                val symbol = graph.symbols.find { it.id == symbolId }
                    ?: throw NoSuchElementException("Symbol not found: $symbolId")

                val referencedBy = graph.relations
                    .filter { it.toSymbolId == symbolId }
                    .mapNotNull { rel -> graph.symbols.find { it.id == rel.fromSymbolId } }

                val dependsOn = graph.relations
                    .filter { it.fromSymbolId == symbolId }
                    .mapNotNull { rel -> graph.symbols.find { it.id == rel.toSymbolId } }

                val issues = api.getIssues(projectId).filter { it.symbolId == symbolId }

                _uiState.value = SymbolDetailUiState.Success(symbol, referencedBy, dependsOn, issues)
            } catch (e: Exception) {
                Timber.e(e, "Failed to load symbol detail")
                _uiState.value = SymbolDetailUiState.Error(e.message ?: "Unknown error")
            }
        }
    }
}
