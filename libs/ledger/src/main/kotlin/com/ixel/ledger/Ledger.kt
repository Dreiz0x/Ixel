package com.ixel.ledger

import com.ixel.contracts.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory

// ─────────────────────────────────────────────────────────────────────────────
// Table definitions
// ─────────────────────────────────────────────────────────────────────────────

object Projects : Table("projects") {
    val id = varchar("id", 128).uniqueIndex()
    val name = varchar("name", 256)
    val rootPath = text("root_path")
    val status = varchar("status", 32)
    val createdAt = long("created_at")
    val lastIndexedAt = long("last_indexed_at").nullable()
    val latestSnapshotId = varchar("latest_snapshot_id", 128).nullable()
    val fileCount = integer("file_count").default(0)
    val symbolCount = integer("symbol_count").default(0)
    val issueCount = integer("issue_count").default(0)
    override val primaryKey = PrimaryKey(id)
}

object Snapshots : Table("snapshots") {
    val id = varchar("id", 128).uniqueIndex()
    val projectId = varchar("project_id", 128).references(Projects.id)
    val createdAt = long("created_at")
    val trigger = varchar("trigger", 32)
    val fileCount = integer("file_count")
    val symbolCount = integer("symbol_count")
    val relationCount = integer("relation_count")
    val durationMs = long("duration_ms")
    val commitHash = varchar("commit_hash", 64).nullable()
    override val primaryKey = PrimaryKey(id)
}

object Files : Table("files") {
    val id = varchar("id", 512).uniqueIndex()
    val projectId = varchar("project_id", 128).references(Projects.id)
    val absolutePath = text("absolute_path")
    val relativePath = text("relative_path")
    val packageName = varchar("package_name", 256)
    val lastModified = long("last_modified")
    val checksum = varchar("checksum", 64)
    val lineCount = integer("line_count")
    override val primaryKey = PrimaryKey(id)
}

object Symbols : Table("symbols") {
    val id = varchar("id", 512).uniqueIndex()
    val projectId = varchar("project_id", 128).references(Projects.id)
    val fileId = varchar("file_id", 512).references(Files.id)
    val qualifiedName = text("qualified_name")
    val simpleName = varchar("simple_name", 256)
    val kind = varchar("kind", 64)
    val visibility = varchar("visibility", 32)
    val startLine = integer("start_line")
    val endLine = integer("end_line")
    val parentSymbolId = varchar("parent_symbol_id", 512).nullable()
    val signature = text("signature").nullable()
    val isAbstract = bool("is_abstract").default(false)
    val isOverride = bool("is_override").default(false)
    val annotations = text("annotations").default("[]")
    override val primaryKey = PrimaryKey(id)
}

object Relations : Table("relations") {
    val id = varchar("id", 512).uniqueIndex()
    val projectId = varchar("project_id", 128).references(Projects.id)
    val fromSymbolId = varchar("from_symbol_id", 512)
    val toSymbolId = varchar("to_symbol_id", 512)
    val type = varchar("type", 64)
    val sourceLine = integer("source_line").nullable()
    val confidence = float("confidence").default(1.0f)
    val snapshotId = varchar("snapshot_id", 128).references(Snapshots.id)
    override val primaryKey = PrimaryKey(id)
}

object Imports : Table("imports") {
    val id = varchar("id", 512).uniqueIndex()
    val fileId = varchar("file_id", 512).references(Files.id)
    val projectId = varchar("project_id", 128).references(Projects.id)
    val importedName = text("imported_name")
    val isWildcard = bool("is_wildcard").default(false)
    val isAlias = bool("is_alias").default(false)
    val alias = varchar("alias", 128).nullable()
    val line = integer("line")
    override val primaryKey = PrimaryKey(id)
}

object Issues : Table("issues") {
    val id = varchar("id", 128).uniqueIndex()
    val projectId = varchar("project_id", 128).references(Projects.id)
    val snapshotId = varchar("snapshot_id", 128).references(Snapshots.id)
    val kind = varchar("kind", 64)
    val severity = varchar("severity", 32)
    val symbolId = varchar("symbol_id", 512).nullable()
    val symbolName = varchar("symbol_name", 256)
    val fileRelativePath = text("file_relative_path")
    val line = integer("line").nullable()
    val evidence = text("evidence")
    val suggestedAction = text("suggested_action")
    val detectedAt = long("detected_at")
    override val primaryKey = PrimaryKey(id)
}

// ─────────────────────────────────────────────────────────────────────────────
// Ledger — the single source of truth
// ─────────────────────────────────────────────────────────────────────────────

class Ledger(dbPath: String = "ixel.db") {

    private val log = LoggerFactory.getLogger(Ledger::class.java)
    private val json = Json { ignoreUnknownKeys = true }

    init {
        Database.connect("jdbc:sqlite:$dbPath", driver = "org.sqlite.JDBC")
        transaction {
            SchemaUtils.createMissingTablesAndColumns(
                Projects, Snapshots, Files, Symbols, Relations, Imports, Issues
            )
        }
        log.info("Ledger initialized at $dbPath")
    }

    // ── Projects ─────────────────────────────────────────────────────────────

    fun upsertProject(project: ProjectRecord) = transaction {
        Projects.upsert {
            it[id] = project.id
            it[name] = project.name
            it[rootPath] = project.rootPath
            it[status] = project.status.name
            it[createdAt] = project.createdAt
            it[lastIndexedAt] = project.lastIndexedAt
            it[latestSnapshotId] = project.latestSnapshotId
            it[fileCount] = project.fileCount
            it[symbolCount] = project.symbolCount
            it[issueCount] = project.issueCount
        }
    }

    fun getProject(id: ProjectId): ProjectRecord? = transaction {
        Projects.selectAll().where { Projects.id eq id }.firstOrNull()?.toProject()
    }

    fun getAllProjects(): List<ProjectRecord> = transaction {
        Projects.selectAll().map { it.toProject() }
    }

    // ── Snapshots ─────────────────────────────────────────────────────────────

    fun insertSnapshot(snap: SnapshotRecord) = transaction {
        Snapshots.insert {
            it[id] = snap.id
            it[projectId] = snap.projectId
            it[createdAt] = snap.createdAt
            it[trigger] = snap.trigger.name
            it[fileCount] = snap.fileCount
            it[symbolCount] = snap.symbolCount
            it[relationCount] = snap.relationCount
            it[durationMs] = snap.durationMs
            it[commitHash] = snap.commitHash
        }
    }

    fun getLatestSnapshot(projectId: ProjectId): SnapshotRecord? = transaction {
        Snapshots.selectAll()
            .where { Snapshots.projectId eq projectId }
            .orderBy(Snapshots.createdAt, SortOrder.DESC)
            .firstOrNull()?.toSnapshot()
    }

    fun getPreviousSnapshot(projectId: ProjectId, beforeSnapshotId: SnapshotId): SnapshotRecord? = transaction {
        val current = Snapshots.selectAll()
            .where { Snapshots.id eq beforeSnapshotId }
            .firstOrNull()?.get(Snapshots.createdAt) ?: return@transaction null

        Snapshots.selectAll()
            .where { (Snapshots.projectId eq projectId) and (Snapshots.createdAt less current) }
            .orderBy(Snapshots.createdAt, SortOrder.DESC)
            .firstOrNull()?.toSnapshot()
    }

    // ── Files ─────────────────────────────────────────────────────────────────

    fun upsertFile(file: FileRecord) = transaction {
        Files.upsert {
            it[id] = file.id
            it[projectId] = file.projectId
            it[absolutePath] = file.absolutePath
            it[relativePath] = file.relativePath
            it[packageName] = file.packageName
            it[lastModified] = file.lastModified
            it[checksum] = file.checksum
            it[lineCount] = file.lineCount
        }
    }

    fun getFilesByProject(projectId: ProjectId): List<FileRecord> = transaction {
        Files.selectAll().where { Files.projectId eq projectId }.map { it.toFile() }
    }

    fun deleteFilesByProject(projectId: ProjectId) = transaction {
        Files.deleteWhere { Files.projectId eq projectId }
    }

    // ── Symbols ───────────────────────────────────────────────────────────────

    fun upsertSymbol(symbol: SymbolRecord) = transaction {
        Symbols.upsert {
            it[id] = symbol.id
            it[projectId] = symbol.projectId
            it[fileId] = symbol.fileId
            it[qualifiedName] = symbol.qualifiedName
            it[simpleName] = symbol.simpleName
            it[kind] = symbol.kind.name
            it[visibility] = symbol.visibility.name
            it[startLine] = symbol.startLine
            it[endLine] = symbol.endLine
            it[parentSymbolId] = symbol.parentSymbolId
            it[signature] = symbol.signature
            it[isAbstract] = symbol.isAbstract
            it[isOverride] = symbol.isOverride
            it[annotations] = json.encodeToString(symbol.annotations)
        }
    }

    fun getSymbolsByProject(projectId: ProjectId): List<SymbolRecord> = transaction {
        Symbols.selectAll().where { Symbols.projectId eq projectId }.map { it.toSymbol(json) }
    }

    fun getSymbolsByFile(fileId: String): List<SymbolRecord> = transaction {
        Symbols.selectAll().where { Symbols.fileId eq fileId }.map { it.toSymbol(json) }
    }

    fun deleteSymbolsByFile(fileId: String) = transaction {
        Symbols.deleteWhere { Symbols.fileId eq fileId }
    }

    fun deleteSymbolsByProject(projectId: ProjectId) = transaction {
        Symbols.deleteWhere { Symbols.projectId eq projectId }
    }

    // ── Imports ───────────────────────────────────────────────────────────────

    fun upsertImport(import: ImportRecord) = transaction {
        Imports.upsert {
            it[id] = import.id
            it[fileId] = import.fileId
            it[projectId] = import.projectId
            it[importedName] = import.importedName
            it[isWildcard] = import.isWildcard
            it[isAlias] = import.isAlias
            it[alias] = import.alias
            it[line] = import.line
        }
    }

    fun deleteImportsByFile(fileId: String) = transaction {
        Imports.deleteWhere { Imports.fileId eq fileId }
    }

    // ── Relations ─────────────────────────────────────────────────────────────

    fun insertRelation(relation: RelationRecord) = transaction {
        Relations.insert {
            it[id] = relation.id
            it[projectId] = relation.projectId
            it[fromSymbolId] = relation.fromSymbolId
            it[toSymbolId] = relation.toSymbolId
            it[type] = relation.type.name
            it[sourceLine] = relation.sourceLine
            it[confidence] = relation.confidence
            it[snapshotId] = relation.snapshotId
        }
    }

    fun getRelationsByProject(projectId: ProjectId): List<RelationRecord> = transaction {
        Relations.selectAll().where { Relations.projectId eq projectId }.map { it.toRelation() }
    }

    fun deleteRelationsBySnapshot(snapshotId: SnapshotId) = transaction {
        Relations.deleteWhere { Relations.snapshotId eq snapshotId }
    }

    // ── Issues ────────────────────────────────────────────────────────────────

    fun insertIssue(issue: IssueRecord) = transaction {
        Issues.insert {
            it[id] = issue.id
            it[projectId] = issue.projectId
            it[snapshotId] = issue.snapshotId
            it[kind] = issue.kind.name
            it[severity] = issue.severity.name
            it[symbolId] = issue.symbolId
            it[symbolName] = issue.symbolName
            it[fileRelativePath] = issue.fileRelativePath
            it[line] = issue.line
            it[evidence] = issue.evidence
            it[suggestedAction] = issue.suggestedAction
            it[detectedAt] = issue.detectedAt
        }
    }

    fun getIssuesByProject(projectId: ProjectId): List<IssueRecord> = transaction {
        Issues.selectAll().where { Issues.projectId eq projectId }
            .orderBy(Issues.detectedAt, SortOrder.DESC)
            .map { it.toIssue() }
    }

    fun deleteIssuesBySnapshot(snapshotId: SnapshotId) = transaction {
        Issues.deleteWhere { Issues.snapshotId eq snapshotId }
    }

    // ── Counts ────────────────────────────────────────────────────────────────

    fun countSymbols(projectId: ProjectId): Int = transaction {
        Symbols.selectAll().where { Symbols.projectId eq projectId }.count().toInt()
    }

    fun countFiles(projectId: ProjectId): Int = transaction {
        Files.selectAll().where { Files.projectId eq projectId }.count().toInt()
    }

    fun countIssues(projectId: ProjectId): Int = transaction {
        Issues.selectAll().where { Issues.projectId eq projectId }.count().toInt()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Row mappers
// ─────────────────────────────────────────────────────────────────────────────

private fun ResultRow.toProject() = ProjectRecord(
    id = this[Projects.id],
    name = this[Projects.name],
    rootPath = this[Projects.rootPath],
    status = ProjectStatus.valueOf(this[Projects.status]),
    createdAt = this[Projects.createdAt],
    lastIndexedAt = this[Projects.lastIndexedAt],
    latestSnapshotId = this[Projects.latestSnapshotId],
    fileCount = this[Projects.fileCount],
    symbolCount = this[Projects.symbolCount],
    issueCount = this[Projects.issueCount]
)

private fun ResultRow.toSnapshot() = SnapshotRecord(
    id = this[Snapshots.id],
    projectId = this[Snapshots.projectId],
    createdAt = this[Snapshots.createdAt],
    trigger = SnapshotTrigger.valueOf(this[Snapshots.trigger]),
    fileCount = this[Snapshots.fileCount],
    symbolCount = this[Snapshots.symbolCount],
    relationCount = this[Snapshots.relationCount],
    durationMs = this[Snapshots.durationMs],
    commitHash = this[Snapshots.commitHash]
)

private fun ResultRow.toFile() = FileRecord(
    id = this[Files.id],
    projectId = this[Files.projectId],
    absolutePath = this[Files.absolutePath],
    relativePath = this[Files.relativePath],
    packageName = this[Files.packageName],
    lastModified = this[Files.lastModified],
    checksum = this[Files.checksum],
    lineCount = this[Files.lineCount]
)

private fun ResultRow.toSymbol(json: Json) = SymbolRecord(
    id = this[Symbols.id],
    projectId = this[Symbols.projectId],
    fileId = this[Symbols.fileId],
    qualifiedName = this[Symbols.qualifiedName],
    simpleName = this[Symbols.simpleName],
    kind = SymbolKind.valueOf(this[Symbols.kind]),
    visibility = Visibility.valueOf(this[Symbols.visibility]),
    startLine = this[Symbols.startLine],
    endLine = this[Symbols.endLine],
    parentSymbolId = this[Symbols.parentSymbolId],
    signature = this[Symbols.signature],
    isAbstract = this[Symbols.isAbstract],
    isOverride = this[Symbols.isOverride],
    annotations = json.decodeFromString(this[Symbols.annotations])
)

private fun ResultRow.toRelation() = RelationRecord(
    id = this[Relations.id],
    projectId = this[Relations.projectId],
    fromSymbolId = this[Relations.fromSymbolId],
    toSymbolId = this[Relations.toSymbolId],
    type = RelationType.valueOf(this[Relations.type]),
    sourceLine = this[Relations.sourceLine],
    confidence = this[Relations.confidence],
    snapshotId = this[Relations.snapshotId]
)

private fun ResultRow.toIssue() = IssueRecord(
    id = this[Issues.id],
    projectId = this[Issues.projectId],
    snapshotId = this[Issues.snapshotId],
    kind = IssueKind.valueOf(this[Issues.kind]),
    severity = IssueSeverity.valueOf(this[Issues.severity]),
    symbolId = this[Issues.symbolId],
    symbolName = this[Issues.symbolName],
    fileRelativePath = this[Issues.fileRelativePath],
    line = this[Issues.line],
    evidence = this[Issues.evidence],
    suggestedAction = this[Issues.suggestedAction],
    detectedAt = this[Issues.detectedAt]
)
