package com.ixel.rules

import com.ixel.contracts.*
import com.ixel.ledger.Ledger
import org.slf4j.LoggerFactory
import java.util.UUID

// ─────────────────────────────────────────────────────────────────────────────
// Rule interface
// ─────────────────────────────────────────────────────────────────────────────

interface AuditRule {
    val kind: IssueKind
    fun evaluate(context: AuditContext): List<IssueRecord>
}

data class AuditContext(
    val projectId: ProjectId,
    val snapshotId: SnapshotId,
    val symbols: List<SymbolRecord>,
    val relations: List<RelationRecord>,
    val files: List<FileRecord>,
    val previousSymbols: List<SymbolRecord> = emptyList()
)

// ─────────────────────────────────────────────────────────────────────────────
// Rule: DECLARED_UNUSED
// Symbols that are public and never referenced by any relation
// ─────────────────────────────────────────────────────────────────────────────

class DeclaredUnusedRule : AuditRule {
    override val kind = IssueKind.DECLARED_UNUSED

    override fun evaluate(context: AuditContext): List<IssueRecord> {
        val referencedIds = context.relations
            .map { it.toSymbolId }
            .toSet()

        return context.symbols
            .filter { symbol ->
                symbol.visibility == Visibility.PUBLIC &&
                    symbol.kind in listOf(
                        SymbolKind.FUNCTION,
                        SymbolKind.PROPERTY,
                        SymbolKind.EXTENSION_FUNCTION,
                        SymbolKind.EXTENSION_PROPERTY
                    ) &&
                    symbol.id !in referencedIds &&
                    !symbol.isOverride &&
                    !symbol.annotations.any { it in listOf("Test", "JvmStatic", "Entry", "Composable") }
            }
            .map { symbol ->
                val file = context.files.find { it.id == symbol.fileId }
                IssueRecord(
                    id = UUID.randomUUID().toString(),
                    projectId = context.projectId,
                    snapshotId = context.snapshotId,
                    kind = IssueKind.DECLARED_UNUSED,
                    severity = IssueSeverity.INFO,
                    symbolId = symbol.id,
                    symbolName = symbol.simpleName,
                    fileRelativePath = file?.relativePath ?: "unknown",
                    line = symbol.startLine,
                    evidence = "${symbol.kind.name} '${symbol.qualifiedName}' declared but no references found in the project",
                    suggestedAction = "Review if '${symbol.simpleName}' is used externally or can be removed to reduce dead code",
                    detectedAt = System.currentTimeMillis()
                )
            }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Rule: UNRESOLVED_REFERENCE
// Relations pointing to symbols not found in the symbol table
// ─────────────────────────────────────────────────────────────────────────────

class UnresolvedReferenceRule : AuditRule {
    override val kind = IssueKind.UNRESOLVED_REFERENCE

    override fun evaluate(context: AuditContext): List<IssueRecord> {
        val knownIds = context.symbols.map { it.id }.toSet()
        val knownQualified = context.symbols.map { it.qualifiedName }.toSet()

        return context.relations
            .filter { rel ->
                rel.toSymbolId !in knownIds &&
                    rel.toSymbolId !in knownQualified &&
                    !rel.toSymbolId.startsWith("kotlin.") &&
                    !rel.toSymbolId.startsWith("java.") &&
                    !rel.toSymbolId.startsWith("android.")
            }
            .mapNotNull { rel ->
                val fromSymbol = context.symbols.find { it.id == rel.fromSymbolId } ?: return@mapNotNull null
                val file = context.files.find { it.id == fromSymbol.fileId }
                IssueRecord(
                    id = UUID.randomUUID().toString(),
                    projectId = context.projectId,
                    snapshotId = context.snapshotId,
                    kind = IssueKind.UNRESOLVED_REFERENCE,
                    severity = IssueSeverity.CRITICAL,
                    symbolId = rel.fromSymbolId,
                    symbolName = fromSymbol.simpleName,
                    fileRelativePath = file?.relativePath ?: "unknown",
                    line = rel.sourceLine,
                    evidence = "'${fromSymbol.simpleName}' references '${rel.toSymbolId}' which cannot be resolved in the project scope",
                    suggestedAction = "Verify '${rel.toSymbolId}' is declared, imported correctly, or add the missing dependency",
                    detectedAt = System.currentTimeMillis()
                )
            }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Rule: API_SIGNATURE_CHANGED
// Functions/properties that changed signature between snapshots
// ─────────────────────────────────────────────────────────────────────────────

class ApiSignatureChangedRule : AuditRule {
    override val kind = IssueKind.API_SIGNATURE_CHANGED

    override fun evaluate(context: AuditContext): List<IssueRecord> {
        if (context.previousSymbols.isEmpty()) return emptyList()

        val prevByQualified = context.previousSymbols
            .filter { it.signature != null }
            .associateBy { it.qualifiedName }

        return context.symbols
            .filter { it.signature != null && it.visibility == Visibility.PUBLIC }
            .mapNotNull { current ->
                val previous = prevByQualified[current.qualifiedName] ?: return@mapNotNull null
                if (previous.signature == current.signature) return@mapNotNull null

                val file = context.files.find { it.id == current.fileId }
                IssueRecord(
                    id = UUID.randomUUID().toString(),
                    projectId = context.projectId,
                    snapshotId = context.snapshotId,
                    kind = IssueKind.API_SIGNATURE_CHANGED,
                    severity = IssueSeverity.WARNING,
                    symbolId = current.id,
                    symbolName = current.simpleName,
                    fileRelativePath = file?.relativePath ?: "unknown",
                    line = current.startLine,
                    evidence = "Signature changed:\n  before: ${previous.signature}\n  after:  ${current.signature}",
                    suggestedAction = "Update all callers of '${current.simpleName}' to match the new signature",
                    detectedAt = System.currentTimeMillis()
                )
            }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Rule: ORPHAN_FILE
// Kotlin files with no symbols declared (likely empty or only comments)
// ─────────────────────────────────────────────────────────────────────────────

class OrphanFileRule : AuditRule {
    override val kind = IssueKind.ORPHAN_FILE

    override fun evaluate(context: AuditContext): List<IssueRecord> {
        val filesWithSymbols = context.symbols.map { it.fileId }.toSet()

        return context.files
            .filter { it.id !in filesWithSymbols }
            .map { file ->
                IssueRecord(
                    id = UUID.randomUUID().toString(),
                    projectId = context.projectId,
                    snapshotId = context.snapshotId,
                    kind = IssueKind.ORPHAN_FILE,
                    severity = IssueSeverity.INFO,
                    symbolId = null,
                    symbolName = file.relativePath,
                    fileRelativePath = file.relativePath,
                    line = null,
                    evidence = "File '${file.relativePath}' contains no declared symbols",
                    suggestedAction = "Remove the file if it is no longer needed or add its content",
                    detectedAt = System.currentTimeMillis()
                )
            }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Rule: CYCLIC_DEPENDENCY
// Files or packages that form import cycles
// ─────────────────────────────────────────────────────────────────────────────

class CyclicDependencyRule : AuditRule {
    override val kind = IssueKind.CYCLIC_DEPENDENCY

    override fun evaluate(context: AuditContext): List<IssueRecord> {
        // Build adjacency list by file
        val fileBySymbol = context.symbols.associateBy({ it.id }, { it.fileId })
        val adjacency = mutableMapOf<String, MutableSet<String>>()

        context.relations.forEach { rel ->
            val fromFile = fileBySymbol[rel.fromSymbolId] ?: return@forEach
            val toFile = fileBySymbol[rel.toSymbolId] ?: return@forEach
            if (fromFile != toFile) {
                adjacency.getOrPut(fromFile) { mutableSetOf() }.add(toFile)
            }
        }

        // Detect cycles using DFS
        val cycles = mutableListOf<Pair<String, String>>()
        val visited = mutableSetOf<String>()
        val stack = mutableSetOf<String>()

        fun dfs(node: String, path: List<String>) {
            if (node in stack) {
                val cycleStart = path.indexOf(node)
                if (cycleStart >= 0) {
                    cycles.add(path[cycleStart] to node)
                }
                return
            }
            if (node in visited) return
            visited.add(node)
            stack.add(node)
            adjacency[node]?.forEach { neighbor -> dfs(neighbor, path + node) }
            stack.remove(node)
        }

        adjacency.keys.forEach { node -> dfs(node, emptyList()) }

        return cycles.distinct().map { (fromFileId, toFileId) ->
            val fromFile = context.files.find { it.id == fromFileId }
            val toFile = context.files.find { it.id == toFileId }
            IssueRecord(
                id = UUID.randomUUID().toString(),
                projectId = context.projectId,
                snapshotId = context.snapshotId,
                kind = IssueKind.CYCLIC_DEPENDENCY,
                severity = IssueSeverity.WARNING,
                symbolId = null,
                symbolName = fromFile?.relativePath ?: fromFileId,
                fileRelativePath = fromFile?.relativePath ?: "unknown",
                line = null,
                evidence = "Cyclic dependency detected between '${fromFile?.relativePath}' and '${toFile?.relativePath}'",
                suggestedAction = "Extract shared logic to a separate module to break the cycle",
                detectedAt = System.currentTimeMillis()
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Audit engine — runs all rules
// ─────────────────────────────────────────────────────────────────────────────

class AuditEngine(private val ledger: Ledger) {

    private val log = LoggerFactory.getLogger(AuditEngine::class.java)

    private val rules: List<AuditRule> = listOf(
        DeclaredUnusedRule(),
        UnresolvedReferenceRule(),
        ApiSignatureChangedRule(),
        OrphanFileRule(),
        CyclicDependencyRule()
    )

    fun runAudit(projectId: ProjectId, snapshotId: SnapshotId): List<IssueRecord> {
        log.info("Running audit project=$projectId snapshot=$snapshotId")

        val symbols = ledger.getSymbolsByProject(projectId)
        val relations = ledger.getRelationsByProject(projectId)
        val files = ledger.getFilesByProject(projectId)

        val previousSnapshot = ledger.getPreviousSnapshot(projectId, snapshotId)
        val previousSymbols = if (previousSnapshot != null) {
            ledger.getSymbolsByProject(projectId)
        } else emptyList()

        val context = AuditContext(
            projectId = projectId,
            snapshotId = snapshotId,
            symbols = symbols,
            relations = relations,
            files = files,
            previousSymbols = previousSymbols
        )

        val allIssues = rules.flatMap { rule ->
            try {
                val issues = rule.evaluate(context)
                log.info("Rule ${rule.kind} found ${issues.size} issues")
                issues
            } catch (e: Exception) {
                log.error("Rule ${rule.kind} failed", e)
                emptyList()
            }
        }

        // Persist issues
        ledger.deleteIssuesBySnapshot(snapshotId)
        allIssues.forEach { ledger.insertIssue(it) }

        // Update project issue count
        val project = ledger.getProject(projectId)
        if (project != null) {
            ledger.upsertProject(project.copy(issueCount = allIssues.size))
        }

        log.info("Audit complete project=$projectId total=${allIssues.size} issues")
        return allIssues
    }
}
