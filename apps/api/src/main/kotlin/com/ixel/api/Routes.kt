package com.ixel.api

import com.ixel.contracts.*
import com.ixel.explain.ExplainContext
import com.ixel.explain.NoopExplainProvider
import com.ixel.indexer.IndexerEngine
import com.ixel.ledger.Ledger
import com.ixel.rules.AuditEngine
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach
import org.slf4j.LoggerFactory
import java.io.File
import java.util.UUID

private val log = LoggerFactory.getLogger("IxelRoutes")

fun Application.configureRoutes(dbPath: String) {
    val ledger = Ledger(dbPath)
    val indexer = IndexerEngine()
    val audit = AuditEngine(ledger)
    val explain = NoopExplainProvider()

    routing {

        // ── Health ────────────────────────────────────────────────────────────
        get("/health") {
            call.respond(HealthResponse())
        }

        // ── Projects ──────────────────────────────────────────────────────────
        route("/projects") {

            get {
                call.respond(ledger.getAllProjects())
            }

            // POST /projects/ingest
            post("/ingest") {
                val req = call.receive<IngestRequest>()
                require(req.name.isNotBlank()) { "Project name cannot be blank" }
                require(req.rootPath.isNotBlank()) { "Root path cannot be blank" }

                val rootDir = File(req.rootPath)
                require(rootDir.exists()) { "Root path does not exist: ${req.rootPath}" }
                require(rootDir.isDirectory) { "Root path is not a directory: ${req.rootPath}" }

                val projectId = UUID.randomUUID().toString()
                val project = ProjectRecord(
                    id = projectId,
                    name = req.name,
                    rootPath = req.rootPath,
                    status = ProjectStatus.PENDING,
                    createdAt = System.currentTimeMillis()
                )
                ledger.upsertProject(project)
                log.info("Project created id=$projectId name=${req.name}")
                call.respond(HttpStatusCode.Created, project)
            }

            route("/{id}") {

                get {
                    val id = call.parameters["id"]!!
                    val project = ledger.getProject(id)
                        ?: throw NoSuchElementException("Project not found: $id")
                    call.respond(project)
                }

                // POST /projects/{id}/index — full index
                post("/index") {
                    val projectId = call.parameters["id"]!!
                    val project = ledger.getProject(projectId)
                        ?: throw NoSuchElementException("Project not found: $projectId")

                    ledger.upsertProject(project.copy(status = ProjectStatus.INDEXING))

                    val startTime = System.currentTimeMillis()
                    val rootDir = File(project.rootPath)
                    var snapshotId = ""
                    var fileCount = 0
                    var symbolCount = 0

                    try {
                        // Clear existing data for full reindex
                        ledger.deleteSymbolsByProject(projectId)
                        ledger.deleteFilesByProject(projectId)

                        indexer.indexProject(projectId, rootDir, SnapshotTrigger.FULL_INDEX)
                            .onEach { event ->
                                when (event) {
                                    is IndexEvent.FileIndexed -> {
                                        ledger.upsertFile(event.file)
                                        fileCount++
                                    }
                                    is IndexEvent.SymbolIndexed -> {
                                        ledger.upsertSymbol(event.symbol)
                                        symbolCount++
                                    }
                                    is IndexEvent.ImportFound -> {
                                        ledger.upsertImport(event.import)
                                    }
                                    is IndexEvent.IndexCompleted -> {
                                        snapshotId = event.snapshotId
                                        val snap = SnapshotRecord(
                                            id = snapshotId,
                                            projectId = projectId,
                                            createdAt = System.currentTimeMillis(),
                                            trigger = SnapshotTrigger.FULL_INDEX,
                                            fileCount = fileCount,
                                            symbolCount = symbolCount,
                                            relationCount = 0,
                                            durationMs = System.currentTimeMillis() - startTime
                                        )
                                        ledger.insertSnapshot(snap)
                                    }
                                    is IndexEvent.IndexFailed -> {
                                        throw RuntimeException(event.reason)
                                    }
                                    else -> Unit
                                }
                            }.collect()

                        // Run audit after indexing
                        val issues = audit.runAudit(projectId, snapshotId)

                        ledger.upsertProject(
                            project.copy(
                                status = ProjectStatus.INDEXED,
                                lastIndexedAt = System.currentTimeMillis(),
                                latestSnapshotId = snapshotId,
                                fileCount = fileCount,
                                symbolCount = symbolCount,
                                issueCount = issues.size
                            )
                        )

                        call.respond(ledger.getProject(projectId)!!)
                    } catch (e: Exception) {
                        log.error("Indexing failed project=$projectId", e)
                        ledger.upsertProject(project.copy(status = ProjectStatus.ERROR))
                        throw e
                    }
                }

                // POST /projects/{id}/reindex — incremental
                post("/reindex") {
                    val projectId = call.parameters["id"]!!
                    val project = ledger.getProject(projectId)
                        ?: throw NoSuchElementException("Project not found: $projectId")

                    val rootDir = File(project.rootPath)
                    val startTime = System.currentTimeMillis()
                    var snapshotId = ""
                    var symbolCount = 0

                    indexer.indexProject(projectId, rootDir, SnapshotTrigger.INCREMENTAL)
                        .onEach { event ->
                            when (event) {
                                is IndexEvent.FileIndexed -> ledger.upsertFile(event.file)
                                is IndexEvent.SymbolIndexed -> {
                                    ledger.deleteSymbolsByFile(event.symbol.fileId)
                                    ledger.upsertSymbol(event.symbol)
                                    symbolCount++
                                }
                                is IndexEvent.ImportFound -> {
                                    ledger.deleteImportsByFile(event.import.fileId)
                                    ledger.upsertImport(event.import)
                                }
                                is IndexEvent.IndexCompleted -> {
                                    snapshotId = event.snapshotId
                                    val snap = SnapshotRecord(
                                        id = snapshotId,
                                        projectId = projectId,
                                        createdAt = System.currentTimeMillis(),
                                        trigger = SnapshotTrigger.INCREMENTAL,
                                        fileCount = ledger.countFiles(projectId),
                                        symbolCount = ledger.countSymbols(projectId),
                                        relationCount = 0,
                                        durationMs = System.currentTimeMillis() - startTime
                                    )
                                    ledger.insertSnapshot(snap)
                                }
                                else -> Unit
                            }
                        }.collect()

                    val issues = audit.runAudit(projectId, snapshotId)
                    ledger.upsertProject(
                        project.copy(
                            lastIndexedAt = System.currentTimeMillis(),
                            latestSnapshotId = snapshotId,
                            symbolCount = ledger.countSymbols(projectId),
                            issueCount = issues.size
                        )
                    )
                    call.respond(ledger.getProject(projectId)!!)
                }

                // GET /projects/{id}/graph
                get("/graph") {
                    val projectId = call.parameters["id"]!!
                    val project = ledger.getProject(projectId)
                        ?: throw NoSuchElementException("Project not found: $projectId")
                    val snapshotId = project.latestSnapshotId
                        ?: throw NoSuchElementException("Project not yet indexed: $projectId")

                    call.respond(
                        GraphResponse(
                            projectId = projectId,
                            snapshotId = snapshotId,
                            symbols = ledger.getSymbolsByProject(projectId),
                            relations = ledger.getRelationsByProject(projectId)
                        )
                    )
                }

                // GET /projects/{id}/tree
                get("/tree") {
                    val projectId = call.parameters["id"]!!
                    ledger.getProject(projectId)
                        ?: throw NoSuchElementException("Project not found: $projectId")

                    val files = ledger.getFilesByProject(projectId)
                    val symbols = ledger.getSymbolsByProject(projectId)
                    val symbolsByFile = symbols.groupBy { it.fileId }

                    val tree = files.map { file ->
                        mapOf(
                            "file" to file,
                            "symbols" to (symbolsByFile[file.id] ?: emptyList<SymbolRecord>())
                        )
                    }
                    call.respond(tree)
                }

                // GET /projects/{id}/issues
                get("/issues") {
                    val projectId = call.parameters["id"]!!
                    ledger.getProject(projectId)
                        ?: throw NoSuchElementException("Project not found: $projectId")
                    call.respond(ledger.getIssuesByProject(projectId))
                }

                // GET /projects/{id}/diff
                get("/diff") {
                    val projectId = call.parameters["id"]!!
                    val project = ledger.getProject(projectId)
                        ?: throw NoSuchElementException("Project not found: $projectId")
                    val currentSnapshotId = project.latestSnapshotId
                        ?: throw NoSuchElementException("Project not yet indexed: $projectId")

                    val previous = ledger.getPreviousSnapshot(projectId, currentSnapshotId)
                    if (previous == null) {
                        call.respond(
                            DiffRecord(
                                id = UUID.randomUUID().toString(),
                                projectId = projectId,
                                fromSnapshotId = "none",
                                toSnapshotId = currentSnapshotId,
                                computedAt = System.currentTimeMillis(),
                                entries = emptyList()
                            )
                        )
                        return@get
                    }

                    val currentSymbols = ledger.getSymbolsByProject(projectId)
                        .associateBy { it.qualifiedName }
                    val previousSymbols = ledger.getSymbolsByProject(projectId)
                        .associateBy { it.qualifiedName }

                    val entries = mutableListOf<DiffEntry>()

                    // Added
                    currentSymbols.keys.minus(previousSymbols.keys).forEach { name ->
                        val sym = currentSymbols[name]!!
                        entries += DiffEntry(
                            type = DiffEntryType.SYMBOL_ADDED,
                            symbolId = sym.id,
                            symbolName = sym.simpleName,
                            fileRelativePath = sym.fileId,
                            after = sym.signature,
                            detail = "New ${sym.kind.name.lowercase()} added"
                        )
                    }

                    // Removed
                    previousSymbols.keys.minus(currentSymbols.keys).forEach { name ->
                        val sym = previousSymbols[name]!!
                        entries += DiffEntry(
                            type = DiffEntryType.SYMBOL_REMOVED,
                            symbolId = sym.id,
                            symbolName = sym.simpleName,
                            fileRelativePath = sym.fileId,
                            before = sym.signature,
                            detail = "${sym.kind.name.lowercase()} removed"
                        )
                    }

                    // Signature changed
                    currentSymbols.keys.intersect(previousSymbols.keys).forEach { name ->
                        val curr = currentSymbols[name]!!
                        val prev = previousSymbols[name]!!
                        if (curr.signature != null && prev.signature != null && curr.signature != prev.signature) {
                            entries += DiffEntry(
                                type = DiffEntryType.SIGNATURE_CHANGED,
                                symbolId = curr.id,
                                symbolName = curr.simpleName,
                                fileRelativePath = curr.fileId,
                                before = prev.signature,
                                after = curr.signature,
                                detail = "Signature changed"
                            )
                        }
                    }

                    call.respond(
                        DiffRecord(
                            id = UUID.randomUUID().toString(),
                            projectId = projectId,
                            fromSnapshotId = previous.id,
                            toSnapshotId = currentSnapshotId,
                            computedAt = System.currentTimeMillis(),
                            entries = entries
                        )
                    )
                }

                // GET /projects/{id}/balance
                get("/balance") {
                    val projectId = call.parameters["id"]!!
                    val project = ledger.getProject(projectId)
                        ?: throw NoSuchElementException("Project not found: $projectId")
                    val snapshotId = project.latestSnapshotId
                        ?: throw NoSuchElementException("Project not yet indexed: $projectId")

                    val issues = ledger.getIssuesByProject(projectId)
                    call.respond(
                        BalanceResponse(
                            projectId = projectId,
                            snapshotId = snapshotId,
                            totalSymbols = ledger.countSymbols(projectId),
                            totalRelations = ledger.getRelationsByProject(projectId).size,
                            issueCount = issues.size,
                            criticalCount = issues.count { it.severity == IssueSeverity.CRITICAL },
                            warningCount = issues.count { it.severity == IssueSeverity.WARNING },
                            infoCount = issues.count { it.severity == IssueSeverity.INFO },
                            unusedSymbols = issues.count { it.kind == IssueKind.DECLARED_UNUSED },
                            unresolvedRefs = issues.count { it.kind == IssueKind.UNRESOLVED_REFERENCE }
                        )
                    )
                }
            }
        }
    }
}
