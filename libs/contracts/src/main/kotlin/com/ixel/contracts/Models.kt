package com.ixel.contracts

import kotlinx.serialization.Serializable

// ─────────────────────────────────────────────────────────────────────────────
// Core identifiers
// ─────────────────────────────────────────────────────────────────────────────

typealias SymbolId = String
typealias ProjectId = String
typealias SnapshotId = String

// ─────────────────────────────────────────────────────────────────────────────
// Symbol types
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
enum class SymbolKind {
    CLASS,
    INTERFACE,
    OBJECT,
    DATA_CLASS,
    ENUM_CLASS,
    SEALED_CLASS,
    FUNCTION,
    PROPERTY,
    TYPEALIAS,
    CONSTRUCTOR,
    EXTENSION_FUNCTION,
    EXTENSION_PROPERTY,
    COMPANION_OBJECT,
    UNKNOWN
}

@Serializable
enum class Visibility {
    PUBLIC, PRIVATE, PROTECTED, INTERNAL, UNKNOWN
}

// ─────────────────────────────────────────────────────────────────────────────
// File record
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
data class FileRecord(
    val id: String,
    val projectId: ProjectId,
    val absolutePath: String,
    val relativePath: String,
    val packageName: String,
    val lastModified: Long,
    val checksum: String,
    val lineCount: Int
)

// ─────────────────────────────────────────────────────────────────────────────
// Symbol record
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
data class SymbolRecord(
    val id: SymbolId,
    val projectId: ProjectId,
    val fileId: String,
    val qualifiedName: String,
    val simpleName: String,
    val kind: SymbolKind,
    val visibility: Visibility,
    val startLine: Int,
    val endLine: Int,
    val parentSymbolId: SymbolId? = null,
    val signature: String? = null,
    val isAbstract: Boolean = false,
    val isOverride: Boolean = false,
    val annotations: List<String> = emptyList()
)

// ─────────────────────────────────────────────────────────────────────────────
// Import record
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
data class ImportRecord(
    val id: String,
    val fileId: String,
    val projectId: ProjectId,
    val importedName: String,
    val isWildcard: Boolean = false,
    val isAlias: Boolean = false,
    val alias: String? = null,
    val line: Int
)

// ─────────────────────────────────────────────────────────────────────────────
// Relation types
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
enum class RelationType {
    DECLARES,
    IMPORTS,
    CONTAINS,
    USES_TYPE,
    CALLS,
    EXTENDS,
    IMPLEMENTS,
    OVERRIDES,
    REFERENCES
}

@Serializable
data class RelationRecord(
    val id: String,
    val projectId: ProjectId,
    val fromSymbolId: SymbolId,
    val toSymbolId: SymbolId,
    val type: RelationType,
    val sourceLine: Int? = null,
    val confidence: Float = 1.0f,
    val snapshotId: SnapshotId
)

// ─────────────────────────────────────────────────────────────────────────────
// Snapshot
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
enum class SnapshotTrigger {
    FULL_INDEX, INCREMENTAL, MANUAL
}

@Serializable
data class SnapshotRecord(
    val id: SnapshotId,
    val projectId: ProjectId,
    val createdAt: Long,
    val trigger: SnapshotTrigger,
    val fileCount: Int,
    val symbolCount: Int,
    val relationCount: Int,
    val durationMs: Long,
    val commitHash: String? = null
)

// ─────────────────────────────────────────────────────────────────────────────
// Index events (internal bus)
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
sealed class IndexEvent {
    abstract val projectId: ProjectId
    abstract val timestamp: Long

    @Serializable
    data class FileIndexed(
        override val projectId: ProjectId,
        override val timestamp: Long,
        val file: FileRecord
    ) : IndexEvent()

    @Serializable
    data class SymbolIndexed(
        override val projectId: ProjectId,
        override val timestamp: Long,
        val symbol: SymbolRecord
    ) : IndexEvent()

    @Serializable
    data class ImportFound(
        override val projectId: ProjectId,
        override val timestamp: Long,
        val import: ImportRecord
    ) : IndexEvent()

    @Serializable
    data class FileRemoved(
        override val projectId: ProjectId,
        override val timestamp: Long,
        val fileId: String
    ) : IndexEvent()

    @Serializable
    data class IndexCompleted(
        override val projectId: ProjectId,
        override val timestamp: Long,
        val snapshotId: SnapshotId,
        val trigger: SnapshotTrigger
    ) : IndexEvent()

    @Serializable
    data class IndexFailed(
        override val projectId: ProjectId,
        override val timestamp: Long,
        val reason: String
    ) : IndexEvent()
}

// ─────────────────────────────────────────────────────────────────────────────
// Issue record
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
enum class IssueKind {
    DECLARED_UNUSED,
    UNRESOLVED_REFERENCE,
    API_SIGNATURE_CHANGED,
    CYCLIC_DEPENDENCY,
    ORPHAN_FILE,
    MISSING_IMPORT_CANDIDATE
}

@Serializable
enum class IssueSeverity {
    CRITICAL, WARNING, INFO
}

@Serializable
data class IssueRecord(
    val id: String,
    val projectId: ProjectId,
    val snapshotId: SnapshotId,
    val kind: IssueKind,
    val severity: IssueSeverity,
    val symbolId: SymbolId? = null,
    val symbolName: String,
    val fileRelativePath: String,
    val line: Int? = null,
    val evidence: String,
    val suggestedAction: String,
    val detectedAt: Long
)

// ─────────────────────────────────────────────────────────────────────────────
// Diff records
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
enum class DiffEntryType {
    SYMBOL_ADDED,
    SYMBOL_REMOVED,
    SYMBOL_MODIFIED,
    RELATION_ADDED,
    RELATION_REMOVED,
    SIGNATURE_CHANGED
}

@Serializable
data class DiffEntry(
    val type: DiffEntryType,
    val symbolId: SymbolId,
    val symbolName: String,
    val fileRelativePath: String,
    val before: String? = null,
    val after: String? = null,
    val detail: String
)

@Serializable
data class DiffRecord(
    val id: String,
    val projectId: ProjectId,
    val fromSnapshotId: SnapshotId,
    val toSnapshotId: SnapshotId,
    val computedAt: Long,
    val entries: List<DiffEntry>
)

// ─────────────────────────────────────────────────────────────────────────────
// Project
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
enum class ProjectStatus {
    PENDING, INDEXING, INDEXED, ERROR
}

@Serializable
data class ProjectRecord(
    val id: ProjectId,
    val name: String,
    val rootPath: String,
    val status: ProjectStatus,
    val createdAt: Long,
    val lastIndexedAt: Long? = null,
    val latestSnapshotId: SnapshotId? = null,
    val fileCount: Int = 0,
    val symbolCount: Int = 0,
    val issueCount: Int = 0
)

// ─────────────────────────────────────────────────────────────────────────────
// API request / response DTOs
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
data class IngestRequest(
    val name: String,
    val rootPath: String
)

@Serializable
data class HealthResponse(
    val status: String = "ok",
    val version: String = "0.1.0",
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class ErrorResponse(
    val error: String,
    val detail: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class GraphResponse(
    val projectId: ProjectId,
    val snapshotId: SnapshotId,
    val symbols: List<SymbolRecord>,
    val relations: List<RelationRecord>
)

@Serializable
data class BalanceResponse(
    val projectId: ProjectId,
    val snapshotId: SnapshotId,
    val totalSymbols: Int,
    val totalRelations: Int,
    val issueCount: Int,
    val criticalCount: Int,
    val warningCount: Int,
    val infoCount: Int,
    val unusedSymbols: Int,
    val unresolvedRefs: Int
)
